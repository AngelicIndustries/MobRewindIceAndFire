package industries.angelic.mobrewindiceandfire.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

import com.google.common.collect.ImmutableSet;

import industries.angelic.mobrewindiceandfire.Content;

public final class CreaturePose extends JointTable {

    /** Built on a 1.20 class of vanilla's, so their moves are written out here. */
    private static final Set<String> BIPEDS = ImmutableSet.of("DreadThrall", "DreadLich", "DreadKnight");
    // Animation writes into the joints. The integrated server must keep its own copies.
    private static final ThreadLocal<Map<String, CreaturePose>> POSES = ThreadLocal.withInitial(HashMap::new);

    static CreaturePose hitboxes(String model) {
        return POSES.get()
            .computeIfAbsent(model, n -> new CreaturePose(n, 0));
    }

    /** Read joint tables and compile animations before the first movement tick on the server thread. */
    public static void prepareHitboxes() {
        for (Class<?> type : new Class<?>[] { CreatureParts.class, TerrainClearance.class, Actor.class, RestPose.class,
            ChainBuffer.class }) type.getDeclaredClasses();
        if (Content.hippocampi) hitboxes("Hippocampus");
        if (Content.hippogryphs) hitboxes("Hippogryph");
        if (Content.amphitheres) hitboxes("Amphithere");
        if (Content.cockatrices) {
            hitboxes("Cockatrice");
            hitboxes("CockatriceChick");
        }
        if (Content.birds) hitboxes("StymphalianBird");
        if (Content.trolls) hitboxes("Troll");
        if (Content.dread) {
            for (EntityDread.Kind kind : EntityDread.Kind.values()) hitboxes("Dread" + kind.model);
        }
        if (Content.myrmex) {
            for (String model : new String[] { "Worker", "Soldier", "Royal", "Sentinel", "Queen", "Larva", "Pupa" })
                hitboxes("Myrmex" + model);
        }
    }

    private final Choreography moves;
    private final Keyframes rise = new Keyframes();

    public CreaturePose(String name, int size) {
        super(name, size);
        moves = name.startsWith("Myrmex") || BIPEDS.contains(name) ? null : Choreography.of(name, this);
    }

    public void setupAnim(EntityLivingBase living, float stride, float amount, float age, float yaw, float pitch) {
        resetToDefaultPose();
        float partial = age - living.ticksExisted;
        if (living instanceof EntityMyrmex m) {
            myrmex(m, stride, amount, age, yaw, pitch);
            return;
        }
        Actor actor = ((Actor.Host) living).actor();
        actor.pose(partial);
        if (moves == null) {
            biped((EntityDread) living, actor, stride, amount, age, yaw, pitch);
            return;
        }
        // The rigid reins are children of the noseband. Looking around must not swing them through the rider.
        boolean ridden = living instanceof Mount && living.riddenByEntity != null;
        if (living instanceof EntityTrollStatue) {
            moves.perform(actor, null, 0, 0, 0, 0, 0);
            part("log1").showModel = false;
        } else moves.perform(actor, wings(living), stride, amount, age, ridden ? 0 : yaw, ridden ? 0 : pitch);
        tuck(living, partial);
    }

    /** The models of the mounts shrink themselves for a foal. */
    public static float scale(EntityLivingBase mob, float adult) {
        return mob.isChild() && !(mob instanceof Mount) ? adult * .5F : adult;
    }

    private static WingSpace wings(EntityLivingBase mob) {
        return mob instanceof Companion c ? c.wings : mob instanceof EntityStymphalianBird b ? b.wings : null;
    }

    /** Folds each wing as far as the walls around it ask for. */
    private void tuck(EntityLivingBase mob, float partial) {
        WingSpace space = wings(mob);
        if (space == null) return;
        if (mob instanceof EntityHippogryph) {
            // Fold both neck joints and dip the beak towards the breast. Nodding the head alone
            // leaves the crown above a two-block roof and the tip in the way of a turn.
            float duck = space.duck(partial);
            Joint neck = part("Neck");
            neck.rotationPointY += 2 * duck;
            neck.rotationPointZ += 3.5F * duck;
            blend(neck, duck, 1.57F, 0, 0);
            blend(part("Neck2"), duck, -2.31F, 0, 0);
            blend(part("HeadPivot"), duck, 2.02F, 0, 0);
        }
        for (int i = 0; i < 2; i++) {
            float fold = space.fold(i, partial);
            if (fold == 0) continue;
            if (mob instanceof EntityPixie) {
                String key = i == 0 ? "Left_Wing" : "Right_Wing";
                for (int n = 0; n < 2; n++)
                    blend(part(n == 0 ? key : key + "2"), fold, -.29F, 0, i == 0 ? -.16F : .16F);
                continue;
            }
            Joint wing = part(i == 0 ? "WingL" : "WingR"), elbow = part(wing.boxName + "2"),
                hand = part(wing.boxName + "3");
            if (mob instanceof EntityHippogryph) {
                blend(
                    wing,
                    fold,
                    wing.defaultRotationX,
                    wing.defaultRotationY * .25F,
                    wing.defaultRotationZ + (i == 0 ? .56F : -.56F));
                blend(elbow, fold, elbow.defaultRotationX, elbow.defaultRotationY, elbow.defaultRotationZ);
                blend(hand, fold, hand.defaultRotationX, hand.defaultRotationY, hand.defaultRotationZ);
            } else {
                int sign = i == 0 ? -1 : 1;
                blend(wing, fold, wing.defaultRotationX, wing.defaultRotationY, sign * .18F);
                blend(elbow, fold, 1.483F, elbow.defaultRotationY, sign * .17F);
                blend(hand, fold, .122F, hand.defaultRotationY, hand.defaultRotationZ);
            }
        }
    }

    private static void blend(Joint b, float by, float x, float y, float z) {
        b.rotateAngleX += by * (x - b.rotateAngleX);
        b.rotateAngleY += by * (y - b.rotateAngleY);
        b.rotateAngleZ += by * (z - b.rotateAngleZ);
    }

    private static float swing(EntityLivingBase mob, float partial) {
        float delta = mob.swingProgress - mob.prevSwingProgress;
        return mob.prevSwingProgress + partial * (delta < 0 ? delta + 1 : delta);
    }

    /** In its house or a jar. */
    public void pixie(float age, boolean sitting) {
        resetToDefaultPose();
        Joint left = part("Left_Wing"), right = part("Right_Wing"), left2 = part("Left_Wing2"),
            right2 = part("Right_Wing2");
        if (!sitting) {
            moves.chainWave(new Joint[] { left, left2 }, Wingbeat.PIXIE, .75F, 1, age, 1);
            moves.chainWave(new Joint[] { right, right2 }, Wingbeat.PIXIE, .75F, 1, age, 1);
            return;
        }
        part("Left_Arm").rotateAngleX -= .628F;
        part("Right_Arm").rotateAngleX -= .628F;
        for (int side = -1; side <= 1; side += 2) {
            Joint leg = part(side < 0 ? "Left_Leg" : "Right_Leg");
            leg.rotateAngleX = -1.4137F;
            leg.rotateAngleY = side * .314F;
            leg.rotateAngleZ = side * .0785F;
        }
        Joint dress = part("Dress");
        dress.rotateAngleX -= .873F;
        dress.rotationPointZ += .25F;
        dress.rotationPointY += .35F;
        left.rotateAngleZ = -.489F;
        right.rotateAngleZ = .489F;
        left2.rotateAngleZ = -.14F;
        right2.rotateAngleZ = .14F;
    }

    private final String[] legs = { "legTopR1", "legTopR2", "legTopR3", "legTopR1_1", "legTopR2_1", "legTopR3_1" };

    private void myrmex(EntityMyrmex m, float stride, float amount, float age, float yaw, float pitch) {
        MyrmexPose.apply(this, m, stride, amount, age, yaw, pitch);
        if (m.isChild()) return;
        if (m.flying() && m.wings != null) {
            float wave = .8F * MathHelper.sin(age * Wingbeat.MYRMEX);
            for (int i = 0; i < 2; i++) {
                float fold = m.wings.fold(i, age - m.ticksExisted);
                String key = i == 0 ? "wingL" : "wingR";
                for (int n = 0; n < 2; n++) {
                    Joint wing = part(n == 0 ? key : key + "2");
                    wing.rotateAngleZ += (i == 0 ? wave : -wave) * (1 - fold);
                    wing.rotateAngleY *= 1 - fold;
                    wing.rotateAngleX += fold * (.08F - wing.rotateAngleX);
                }
            }
        }
    }

    /** Vanilla's biped, clawing its way out of the ground first. */
    private void biped(EntityDread mob, Actor actor, float stride, float amount, float age, float yaw, float pitch) {
        Joint body = part("body"), right = part("armRight"), left = part("armLeft"), rightLeg = part("legRight"),
            leftLeg = part("legLeft");
        rise.update(actor);
        if (rise.setAnimation(Actor.ANIMATION_SPAWN)) {
            for (int ticks = 0, depth = 35; ticks <= 30; ticks += 30, depth = 0) {
                rise.startKeyframe(ticks);
                rise.move(body, 0, depth, 0);
                rise.rotate(right, -(float) Math.PI, 0, 0);
                rise.rotate(left, -(float) Math.PI, 0, 0);
                rise.endKeyframe();
            }
            rise.resetKeyframe(5);
        }
        faceTarget(yaw, pitch, 1, part("head"));
        float step = MathHelper.cos(stride * .6662F) * amount;
        right.rotateAngleX -= step;
        left.rotateAngleX += step;
        rightLeg.rotateAngleX = 1.4F * step;
        leftLeg.rotateAngleX = -1.4F * step;
        if (mob.ridingEntity != null && mob.ridingEntity.shouldRiderSit()) {
            right.rotateAngleX -= .628F;
            left.rotateAngleX -= .628F;
            for (int side = -1; side <= 1; side += 2) {
                Joint leg = side < 0 ? leftLeg : rightLeg;
                leg.rotateAngleX = -1.4137F;
                leg.rotateAngleY = side * .314F;
                leg.rotateAngleZ = side * .0785F;
            }
        }
        float swing = swing(mob, actor.partial);
        if (swing > 0) {
            float turn = MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI * 2) * .2F;
            body.rotateAngleY = turn;
            right.rotationPointZ = MathHelper.sin(turn) * 5;
            right.rotationPointX = -MathHelper.cos(turn) * 5;
            left.rotationPointZ = -MathHelper.sin(turn) * 5;
            left.rotationPointX = MathHelper.cos(turn) * 5;
            float fall = 1 - swing;
            fall = 1 - fall * fall * fall * fall;
            float arc = MathHelper.sin(swing * (float) Math.PI);
            right.rotateAngleX -= MathHelper.sin(fall * (float) Math.PI) * 1.2F
                - arc * (part("head").rotateAngleX - .7F) * .75F;
            right.rotateAngleY += 3 * turn;
            right.rotateAngleZ -= .4F * arc;
            left.rotateAngleY += turn;
        }
        float sway = MathHelper.cos(age * .09F) * .05F + .05F, nod = MathHelper.sin(age * .067F) * .05F;
        right.rotateAngleZ += sway;
        left.rotateAngleZ -= sway;
        right.rotateAngleX += nod;
        left.rotateAngleX -= nod;
        if (mob.kind == EntityDread.Kind.THRALL) body.rotateAngleZ += .15F * amount * MathHelper.cos(stride * .5F + 1);
        if (actor.getAnimation() == Actor.ANIMATION_SPAWN && actor.getAnimationTick() < 30) {
            float claw = MathHelper.cos(mob.ticksExisted * .5F + 1) * .5F,
                reach = MathHelper.cos(mob.ticksExisted * .5F + 2) * .5F - .7F;
            right.rotateAngleX -= claw;
            left.rotateAngleX -= claw;
            right.rotateAngleZ += reach;
            left.rotateAngleZ -= reach;
        } else if (actor.getAnimation() == Actor.ANIMATION_SUMMON) for (int side = -1; side <= 1; side += 2) {
            Joint arm = side < 0 ? right : left;
            arm.setPos(side * 5, arm.rotationPointY, 0);
            arm.rotateAngleX = MathHelper.cos(age * .6662F) * .25F;
            arm.rotateAngleY = 0;
            arm.rotateAngleZ = side * -2.356F;
        }
    }
}
