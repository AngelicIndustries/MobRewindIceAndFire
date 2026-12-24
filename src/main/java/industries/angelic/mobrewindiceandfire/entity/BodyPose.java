package industries.angelic.mobrewindiceandfire.entity;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.util.MathHelper;

import com.github.alexthe666.citadel.client.model.container.TabulaCubeContainer;
import com.github.alexthe666.citadel.client.model.container.TabulaModelContainer;
import com.google.gson.Gson;

import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;

/** Share pose interpolation between the renderer and the server without loading client model classes. */
@SuppressWarnings("deprecation")
public final class BodyPose {

    private static final String[] SERPENT = { "Neck1", "Neck2", "Neck3", "Head", "Jaw", "HeadFront", "BodyUpper",
        "BodyLower", "Tail1", "Tail2", "Tail3", "Tail4", "Tail5", "Tail6", "BodyFinUpper", "BodyFinLower", "NeckFin1",
        "NeckFin2", "NeckFin3", "HeadFinL", "HeadFinR", "TailFin1", "TailFin2", "TailFin3", "TailFin4", "TailFinT1",
        "TailFinT2", "TailFinT3", "TailFinT4", "TailFinB1", "TailFinB2", "TailFinB3" };
    static final int DRAGON_SPINE = 14; // Neck1 through Club
    private static final String[] DRAGON = { "Neck1", "Neck2", "Neck3", "HeadFront", "Head", "Jaw", "BodyUpper",
        "BodyLower", "Tail1", "Tail2", "Tail3", "Tail4", "Tail5", "Club", "ThighR", "ThighL", "LegR", "LegL", "armR1",
        "armR2", "armL1", "armL2", "ToeR1", "ToeR2", "ToeR3", "ToeL1", "ToeL2", "ToeL3", "fingerL1.1", "fingerL1.2",
        "fingerL2.1", "fingerL2.2", "fingerL3.1", "fingerL3.2", "fingerL4.1", "fingerL4.2", "fingerR1.1", "fingerR.2",
        "fingerR2.1", "fingerR2.2", "fingerR3.1", "fingerR3.2", "fingerR4.1", "fingerR4.2" };

    // Vanilla checks player distance to a part's position. Split long bones along their local axis
    // so an in-reach tip is not rejected because its center is too far away.
    private static int sections(String name, boolean serpent) {
        if (serpent) return name.equals("Tail5") || name.equals("Tail6") || name.equals("Neck1") ? 2 : 1;
        if (name.startsWith("arm")) return name.endsWith("2") ? 3 : 2;
        return name.startsWith("finger") ? 2 : 1;
    }

    // The integrated server and renderer must never overwrite one another's working pose.
    private static final ThreadLocal<Map<String, BodyPose>> MODELS = ThreadLocal.withInitial(LinkedHashMap::new);
    private static final Gson JSON = new Gson();
    private final String prefix;
    private final TabulaModelContainer model;
    private final Map<String, Bone> bones = new LinkedHashMap<>();
    private final JointFrame root = new JointFrame();
    private final Bone[] targets;
    final Bone[] neckChain, tailChain;
    /** All bones, those that carry a hit part or meet terrain, and whichever of the two is being posed. */
    private final Bone[] all, rig;
    private Bone[] live;
    private final float[][] base;
    private final float[][][] swim, bite, roar, dead, jump, walk, fly, sit, sleep, breath, shoulder, charge, tackle,
        hover, grab, tail, wings, epic;

    public static BodyPose of(String type) {
        return MODELS.get()
            .computeIfAbsent(type, BodyPose::new);
    }

    public TabulaModelContainer model() {
        return model;
    }

    private BodyPose(String type) {
        boolean serpent = type.equals("seaserpent");
        prefix = type + "/" + type + "_";
        model = load(serpent ? "base" : "ground");
        for (TabulaCubeContainer c : model.getCubes()) add(c, null);
        String[] names = serpent ? SERPENT : DRAGON;
        targets = new Bone[names.length];
        for (int i = 0; i < names.length; i++) targets[i] = bone(names[i]);
        neckChain = serpent ? null : chain("Neck1", "Neck2", "Neck3", "Head", "HeadFront", "Jaw");
        tailChain = serpent ? null : chain("Tail1", "Tail2", "Tail3", "Tail4", "Tail5", "Club");
        java.util.Set<Bone> carrying = new java.util.HashSet<>();
        for (Bone[] some : serpent ? new Bone[][] { targets } : new Bone[][] { targets, neckChain, tailChain })
            for (Bone b : some) for (Bone up = b; up != null; up = up.parent) carrying.add(up);
        all = live = bones.values()
            .toArray(new Bone[0]);
        rig = bones.values()
            .stream()
            .filter(carrying::contains)
            .toArray(Bone[]::new);
        base = frame(model);
        bite = poses("bite1", "bite2", "bite3");
        roar = poses("roar1", "roar2", "roar3");
        dead = poses("dead");
        if (serpent) {
            swim = poses("swim1", "swim3", "swim4", "swim6");
            jump = poses("jumping1", "jumping2");
            walk = fly = sit = sleep = breath = shoulder = charge = tackle = hover = grab = tail = wings = epic = null;
        } else {
            swim = type.equals("icedragon") ? poses("swim1", "swim2", "swim3", "swim4") : null;
            jump = null;
            walk = poses("walk1", "walk2", "walk3", "walk4");
            fly = poses("flight1", "flight2", "flight3", "flight4", "flight5", "flight6");
            sit = poses("sitting");
            sleep = poses("sleeping");
            breath = poses("attack_stream_breath");
            charge = poses("attack_blast_charge1", "attack_blast_charge2", "attack_blast_charge3");
            tackle = poses("attack_tackle");
            hover = poses("hovering");
            grab = poses("grab1", "grab2", "grab_shake1", "grab_shake2", "grab_shake3");
            tail = poses("tail1", "tail2", "tail3");
            wings = poses(
                "wing_blast1",
                "wing_blast2",
                "wing_blast3",
                "wing_blast4",
                "wing_blast5",
                "wing_blast6",
                "wing_blast7");
            epic = poses("epic_roar1", "epic_roar2", "epic_roar3", "epic_roar2", "epic_roar3");
            shoulder = poses("sitting_shoulder");
        }
    }

    // Test the major joints first, then all their attached geometry in parent-first order.
    // Ice tail fins and lightning spikes extend past the club's hit target.
    private Bone[] chain(String... joints) {
        java.util.List<Bone> result = new java.util.ArrayList<>();
        for (String name : joints) result.add(bone(name));
        for (Bone b : bones.values()) {
            if (result.contains(b.parent) && !result.contains(b)) result.add(b);
        }
        return result.toArray(new Bone[0]);
    }

    private TabulaModelContainer load(String name) {
        String path = "assets/iceandfire/models/tabula/" + prefix + name + ".tbl";
        try (InputStream source = DepEnsurerAPI.open(CommonProxy.ID, "dragons", path)) {
            if (source == null) throw new IOException("Missing " + path);
            try (ZipInputStream zip = new ZipInputStream(source)) {
                for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                    if ("model.json".equals(entry.getName())) return JSON
                        .fromJson(new InputStreamReader(zip, StandardCharsets.UTF_8), TabulaModelContainer.class);
                }
            }
            throw new IOException("Missing model.json");
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read " + path, ex);
        }
    }

    private void add(TabulaCubeContainer c, Bone parent) {
        Bone b = new Bone(c, parent, bones.size());
        bones.put(c.getName(), b);
        for (TabulaCubeContainer child : c.getChildren()) add(child, b);
    }

    public Bone bone(String name) {
        Bone b = bones.get(name);
        if (b == null) throw new IllegalStateException("Missing " + prefix + name);
        return b;
    }

    private float[][][] poses(String... names) {
        float[][][] result = new float[names.length][][];
        for (int i = 0; i < names.length; i++) result[i] = frame(load(names[i]));
        return result;
    }

    private float[][] frame(TabulaModelContainer m) {
        float[][] result = new float[bones.size()][];
        for (TabulaCubeContainer c : m.getCubes()) read(c, result);
        return result;
    }

    private void read(TabulaCubeContainer c, float[][] frame) {
        Bone b = bones.get(c.getName());
        if (b != null) {
            float[] v = frame[b.index] = new float[6];
            for (int i = 0; i < 3; i++) {
                v[i] = (float) c.getPosition()[i];
                v[i + 3] = (float) Math.toRadians(c.getRotation()[i]);
            }
        }
        for (TabulaCubeContainer child : c.getChildren()) read(child, frame);
    }

    public static final class Bone {

        private final Bone parent;
        private final JointFrame frame = new JointFrame();
        private final int index;
        private final boolean neck, tail;
        private final int wing;
        private final double[] origin;
        private final int[] size;
        public final float[] pose = new float[6];

        void frame(JointFrame root, float pitch, float yaw) {
            frame.joint(
                parent == null ? root : parent.frame,
                pose[0],
                pose[1],
                pose[2],
                pose[3] + pitch,
                pose[4] + yaw,
                pose[5]);
        }

        void bounds(JointFrame.Box sink) {
            double x = size[0] * .5, y = size[1] * .5, z = size[2] * .5;
            frame.box(sink, origin[0] + x, origin[1] + y, origin[2] + z, x + .25, y + .25, z + .25);
        }

        private Bone(TabulaCubeContainer c, Bone parent, int index) {
            this.parent = parent;
            wing = c.getName()
                .equals("armL1") ? 0
                    : c.getName()
                        .equals("armR1") ? 1 : parent == null ? -1 : parent.wing;
            neck = c.getName()
                .equals("Neck1") || parent != null && parent.neck;
            tail = c.getName()
                .startsWith("Tail") || parent != null && parent.tail;
            this.index = index;
            origin = c.getOffset();
            size = c.getDimensions();
        }
    }

    private void blend(float[][][] poses, float phase, float strength) {
        blend(poses, phase, strength, 0);
    }

    private void blend(float[][][] poses, float phase, float strength, float keepFlight) {
        if (strength <= 0) return;
        int frame = (int) phase;
        float partial = phase - frame;
        float[][] a = poses[frame % poses.length], b = poses[(frame + 1) % poses.length];
        for (Bone bone : live) {
            float[] v = bone.pose, from = a[bone.index], to = b[bone.index];
            if (from == null || to == null) continue;
            // Attack files are full grounded poses. Keep the flying body and animate the neck subtree.
            float weight = bone.neck ? strength : strength * (1 - keepFlight);
            for (int i = 0; i < 3; i++) v[i] += weight * (from[i] + partial * (to[i] - from[i]) - v[i]);
            for (int i = 3; i < 6; i++) v[i] += weight * delta(from[i] + partial * delta(to[i] - from[i]) - v[i]);
        }
    }

    private static float delta(float d) {
        if (d > Math.PI || d < -Math.PI)
            return (float) Math.toRadians(MathHelper.wrapAngleTo180_double(Math.toDegrees(d)));
        return d;
    }

    public void animate(Entity mob, float stride, float amount, float age, float yaw, float pitch) {
        live = all;
        animate(mob, stride, amount, age, yaw, pitch, false);
    }

    void unbent(EntityIafDragon d, float head, float pitch) {
        live = rig;
        reset();
        dragon(d, d.limbSwing, d.limbSwingAmount, d.ticksExisted + 1, head, pitch);
    }

    private void reset() {
        for (Bone b : live) System.arraycopy(base[b.index], 0, b.pose, 0, 6);
    }

    private void animate(Entity mob, float stride, float amount, float age, float yaw, float pitch, boolean resolve) {
        reset();
        if (mob instanceof EntitySeaSerpent s) serpent(s, age - s.ticksExisted, pitch);
        else if (mob instanceof EntityIafDragon d) {
            dragon(d, stride, amount, age, yaw, pitch);
            if (resolve) d.bends.update(d, this);
            d.bends.apply(this, MathHelper.clamp_float(age - d.ticksExisted, 0, 1));
        } else blend(dead, 0, 1);
    }

    private void serpent(EntitySeaSerpent s, float partial, float pitch) {
        float weight = s.prevSwim + partial * (s.swim - s.prevSwim);
        blend(swim, s.prevCycle + partial * (s.cycle - s.prevCycle), weight);
        if (s.breaching()) blend(jump, MathHelper.clamp_float(.5F + pitch / 90F, 0, 1), .45F);
        action(bite, s.biteTicks(), 15, partial, 6, 0);
        action(roar, s.roarTicks(), 40, partial, 6, 0);
        if (s.breathing()) bone("Jaw").pose[3] += .45F;
        bone("Jaw").pose[3] += .4363F * s.speech(partial);
        blend(dead, 0, Math.min(1, s.deathTime * .1F));
        float[] body = bone("BodyUpper").pose;
        body[1] += 9;
        body[4] = 0;
        float[] bends = s.bends(partial);
        float drift = bone("BodyLower").pose[4];
        for (int i = 0; i < 6; i++) {
            float[] tail = bone("Tail" + (i + 1)).pose;
            float wiggle = tail[4] * .45F;
            tail[4] = (float) Math.toRadians(bends[i * 2]) + wiggle - drift;
            drift = wiggle;
            tail[3] += (float) Math.toRadians(bends[i * 2 + 1]);
        }
    }

    private void dragon(EntityIafDragon dragon, float stride, float amount, float age, float yaw, float pitch) {
        float partial = age - dragon.ticksExisted;

        float air = dragon.flightPose(partial), sitting = dragon.sitPose(partial), rest = dragon.sleeping(partial);
        blend(walk, Math.max(0, stride * .32F), Math.min(1, amount * 1.4F));
        blend(fly, (Wingbeat.dragonTick(dragon) + partial) * fly.length / Wingbeat.DRAGON_TICKS, air);
        if (swim != null) {
            blend(swim, dragon.stroke(partial), dragon.swimPose(partial));
            // A floating dragon lets its tail settle instead of holding the last swimming stroke.
            float restTail = dragon.swimPose(partial) * (1 - dragon.paddling(partial));
            if (restTail > 0) for (int i = 0; i < 6; i++) {
                Bone tail = tailChain[i];
                for (int axis = 3; axis < 6; axis++)
                    tail.pose[axis] += restTail * delta(base[tail.index][axis] - tail.pose[axis]);
            }
        }
        blend(sit, 0, sitting);
        if (dragon.hovering()) hover(air);
        float dive = dragon.tackle(partial);
        if (dive > 0) blendBody(tackle, air * dive);
        act(dragon.combat, partial, air);
        float mouth = dragon.combat.gape(partial);
        blend(charge, 2, Math.min(1, mouth * 2), air);
        blend(breath, 0, MathHelper.clamp_float(mouth * 2 - 1, 0, 1), air);
        blend(sleep, 0, rest);
        tuck(dragon, partial, air);
        if (dragon.ridingEntity instanceof net.minecraft.entity.player.EntityPlayer) blend(shoulder, 0, 1);
        blend(dead, 0, Math.min(1, dragon.deathTime * .1F));
        float turn = MathHelper.clamp_float(yaw, -45, 45) * .004F * (1 - rest);
        for (int i = 1; i <= 3; i++) {
            bone("Neck" + i).pose[4] += turn;
            bone("Neck" + i).pose[3] += MathHelper.clamp_float(pitch, -35, 35) * .003F * (1 - rest);
        }
        bone("BodyUpper").pose[1] += MathHelper.sin(age * .09F) * .14F;
        bone("Tail1").pose[4] += .05F * MathHelper.sin(age * .057F) * (1 - rest);
    }

    // The wings and tail keep beating while the rest of it hangs in the air.
    private void hover(float strength) {
        for (Bone b : live) if (b.wing < 0 && !b.tail) lerp(b, hover[0][b.index], strength);
    }

    private void blendBody(float[][][] pose, float strength) {
        for (Bone b : live) if (b.wing < 0) lerp(b, pose[0][b.index], strength);
    }

    private static void lerp(Bone b, float[] to, float strength) {
        if (to == null) return;
        float[] v = b.pose;
        for (int i = 0; i < 3; i++) v[i] += strength * (to[i] - v[i]);
        for (int i = 3; i < 6; i++) v[i] += strength * delta(to[i] - v[i]);
    }

    /** The move it is in, with the original's keyframes. */
    private void act(DragonCombat c, float partial, float air) {
        float t = c.tick + partial;
        switch (c.act) {
            case BITE -> keys(bite, t, air, 10, 10, 15, 20, 35);
            case ROAR -> keys(roar, t, air, 10, 10, 20, 30, 40);
            case SHAKE -> keys(grab, t, air, 15, 15, 25, 35, 45, 55, 65);
            case TAIL -> keys(tail, t, air, 10, 10, 20, 30, 40);
            case CHARGE -> keys(charge, t, air, 10, 10, 20, 25, 30);
            case WINGS -> keys(wings, t, air, 5, 5, 10, 15, 20, 25, 30, 35, 45);
            case EPIC -> keys(epic, t, air, 10, 10, 20, 30, 40, 50, 60);
            case EAT -> {
                float dip = 18 * DEG * MathHelper.clamp_float(Math.min(t, 20 - t) / 5, 0, 1);
                bone("Neck1").pose[3] += dip;
                bone("Neck2").pose[3] += dip;
                jaw(t, 5, 20);
            }
            case SPEAK -> jaw(t, 0, 15);
            case NONE -> {}
        }
    }

    private static final float DEG = (float) Math.PI / 180;

    private void jaw(float t, float from, float to) {
        bone("Jaw").pose[3] += 18 * DEG * MathHelper.clamp_float(Math.min(t - from, to - t) / 5, 0, 1);
    }

    /** Eases in to the first pose, through the others at the given ticks, and out until the last one. */
    private void keys(float[][][] frames, float t, float air, int in, int... at) {
        int last = frames.length - 1, end = at[at.length - 1];
        float fade = Math.min(1, t / in);
        if (t > at[last]) fade = Math.max(0, (end - t) / (end - at[last]));
        float phase = 0;
        for (int i = 0; i < last; i++) phase += MathHelper.clamp_float((t - at[i]) / (at[i + 1] - at[i]), 0, 1);
        blend(frames, Math.min(last, phase), fade, air);
    }

    private void tuck(EntityIafDragon dragon, float partial, float air) {
        for (int side = 0; side < 2; side++) {
            float nearFloor = air * dragon.wings.ground(side, partial);
            if (nearFloor > 0) {
                // The first two flight poses are raised and level. Keep the original cycle timing.
                float f = .5F - .5F * MathHelper
                    .cos((Wingbeat.dragonTick(dragon) + partial) * (float) (2 * Math.PI / Wingbeat.DRAGON_TICKS));
                for (Bone bone : live) {
                    if (bone.wing != side) continue;
                    float[] v = bone.pose, a = fly[0][bone.index], b = fly[1][bone.index];
                    if (a == null || b == null) continue;
                    for (int i = 0; i < 3; i++) v[i] += nearFloor * (a[i] + f * (b[i] - a[i]) - v[i]);
                    for (int i = 3; i < 6; i++) v[i] += nearFloor * delta(a[i] + f * delta(b[i] - a[i]) - v[i]);
                }
            }
            float sweep = dragon.wings.sweep(side, partial);
            if (sweep > 0 && air > 0) shortStroke(dragon, side, partial, air, sweep, nearFloor);
            float weight = dragon.wings.fold(side, partial) * (1 - air);
            if (weight <= 0) continue;
            // Return the membranes, claws and fingers to their resting spread, then draw
            // the elbow back and flex the wrist. Leave the torso and neck animation alone.
            for (Bone b : live) {
                if (b.wing != side) continue;
                float[] v = b.pose, target = base[b.index];
                for (int i = 0; i < 3; i++) v[i] += weight * (target[i] - v[i]);
                for (int i = 3; i < 6; i++) v[i] += weight * delta(target[i] - v[i]);
            }
            int sign = side == 0 ? 1 : -1;
            String arm = side == 0 ? "armL" : "armR";
            float[] upper = bone(arm + "1").pose;
            upper[3] += weight * (float) Math.toRadians(47);
            upper[4] -= sign * weight * (float) Math.toRadians(30);
            upper[5] += sign * weight * (float) Math.toRadians(57);
            float[] elbow = bone(arm + "2").pose;
            elbow[3] -= weight * (float) Math.toRadians(61);
            elbow[5] -= sign * weight * (float) Math.toRadians(25);
            for (int finger = 1; finger <= 4; finger++) {
                Bone joint = bone((side == 0 ? "fingerL" : "fingerR") + finger + ".1");
                joint.pose[3] += weight * ((float) Math.toRadians(139 + 5 * finger) - base[joint.index][3]);
            }
        }
    }

    // Keep the shoulder beating. A close wall bends the elbow and sweeps the fingers
    // aft, while an obstruction near the tip only narrows the fan.
    private void shortStroke(EntityIafDragon dragon, int side, float partial, float air, float sweep, float low) {
        float weight = air * Math.min(1, sweep / .55F);
        float phase = (Wingbeat.dragonTick(dragon) + partial) * (float) (2 * Math.PI / Wingbeat.DRAGON_TICKS);
        float beat = MathHelper.cos(phase);
        beat += low * .52F * (1 - beat) * MathHelper.clamp_float((1 - sweep) * 3, 0, 1);
        float narrow = Math.max(0, (sweep - 1) * 5);
        // At the shoulder, raise the whole stroke so it still has room to move vertically.
        float stroke = 92 + 37 * beat + narrow * (34 + 11 * beat);

        int sign = side == 0 ? 1 : -1;
        String arm = side == 0 ? "armL" : "armR", finger = side == 0 ? "fingerL" : "fingerR";
        for (Bone b : live) {
            if (b.wing != side) continue;
            float[] v = b.pose, level = fly[1][b.index];
            if (level == null) continue;
            for (int i = 0; i < 3; i++) v[i] += weight * (level[i] - v[i]);
            for (int i = 3; i < 6; i++) v[i] += weight * delta(level[i] - v[i]);
        }
        // All angles below are relative to the level flight pose, never the walking rig.
        strokeJoint(bone(arm + "1"), weight, 12 + 56 * sweep, 0, -sign * stroke);
        strokeJoint(bone(arm + "2"), weight, -47 - 84 * sweep - 12 * narrow, 0, 0);
        for (int i = 0; i < 4; i++) {
            float extended = 33 + 33 * i;
            float angle = extended + sweep * (140 + 8 * i - extended);
            strokeJoint(bone(finger + (i + 1) + ".1"), weight, angle, 0, 0);
        }
    }

    private void strokeJoint(Bone b, float weight, float x, float y, float z) {
        float[] level = fly[1][b.index];
        b.pose[3] += weight * delta((float) Math.toRadians(x) - level[3]);
        b.pose[4] += weight * delta((float) Math.toRadians(y) - level[4]);
        b.pose[5] += weight * delta((float) Math.toRadians(z) - level[5]);
    }

    private void action(float[][][] frames, int remaining, int duration, float partial, float fade, float keepFlight) {
        if (remaining <= 0) return;
        float t = (duration - remaining + partial) / duration;
        blend(frames, MathHelper.clamp_float(t * 3 - .5F, 0, 2), Math.min(1, Math.min(t, 1 - t) * fade), keepFlight);
    }

    static HitPart[] parts(IEntityMultiPart owner) {
        String[] names = owner instanceof EntitySeaSerpent ? SERPENT : DRAGON;
        int count = 0;
        for (String name : names) count += sections(name, names == SERPENT);
        HitPart[] result = new HitPart[count];
        int index = 0;
        for (String name : names) {
            int countForBone = sections(name, names == SERPENT);
            for (int k = 0; k < countForBone; k++) result[index++] = new HitPart(owner, name);
        }
        return result;
    }

    void place(Entity mob, HitPart[] parts, float scale) {
        float heading = mob instanceof EntityLivingBase living ? living.renderYawOffset : mob.rotationYaw;
        float head = mob instanceof EntityLivingBase living
            ? MathHelper.wrapAngleTo180_float(living.rotationYawHead - heading)
            : 0;
        project(mob, parts, scale, heading, head, mob.rotationPitch, null);
    }

    void spine(EntityLivingBase mob, float heading, float head, float pitch, JointFrame.Box sink) {
        project(
            mob,
            null,
            mob instanceof EntityIafDragon dragon ? dragon.renderScale() : ((EntitySeaSerpent) mob).scale(),
            heading,
            head,
            pitch,
            sink);
    }

    private void project(Entity mob, HitPart[] parts, float scale, float heading, float head, float pitch,
        JointFrame.Box sink) {
        boolean serpent = mob instanceof EntitySeaSerpent;
        live = rig;
        if (mob instanceof EntityLivingBase living) {
            animate(mob, living.limbSwing, living.limbSwingAmount, mob.ticksExisted + 1, head, pitch, sink == null);
        } else animate(mob, 0, 0, 0, 0, 0);
        if (sink == null && mob instanceof EntityIafDragon d) heading = d.renderYawOffset;
        root.root(
            mob,
            heading,
            scale,
            Math.toRadians(serpent ? pitch : mob instanceof EntityIafDragon d ? d.lean(1) : 0),
            serpent ? 4 : 0);
        for (Bone b : live) b.frame(root, 0, 0);
        int index = 0;
        for (int i = 0; i < (sink == null ? targets.length : serpent ? 8 : DRAGON_SPINE); i++) {
            Bone b = targets[i];
            double dx = b.size[0] * .5, dy = b.size[1] * .5, dz = b.size[2] * .5;
            int count = sink == null ? sections(parts[index].field_146032_b, serpent)
                : serpent ? sections(SERPENT[i], true) : 1;
            if (serpent) dz /= count;
            else dy /= count;
            for (int k = 0; k < count; k++) {
                b.frame.box(
                    sink == null ? parts[index++] : sink,
                    b.origin[0] + dx,
                    b.origin[1] + dy * (serpent ? 1 : 2 * k + 1),
                    b.origin[2] + dz * (serpent ? 2 * k + 1 : 1),
                    dx + .25,
                    dy + .25,
                    dz + .25);
            }
        }
    }
}
