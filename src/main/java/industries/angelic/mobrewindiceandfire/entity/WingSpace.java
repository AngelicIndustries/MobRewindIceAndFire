package industries.angelic.mobrewindiceandfire.entity;

import java.lang.reflect.Constructor;
import java.util.Collections;
import java.util.function.Predicate;
import java.util.function.ToLongBiFunction;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.entity.body.BodyClearance;
import industries.angelic.behavioral.entity.body.BodyShape;

/** The server checks the whole stroke, including the area a tucked wing would sweep when it reopens. */
final class WingSpace {

    // Beyond this joint the fingers can sweep back while the shoulder still beats.
    private static final double DRAGON_TIP = 3.35;
    private static final Predicate<EntityLiving> LIFT = register(
        WingSpace::open,
        EntityIafDragon.class,
        EntityAmphithere.class,
        EntityHippogryph.class,
        EntityStymphalianBird.class,
        EntityMyrmex.Royal.class,
        EntityMyrmex.Swarmer.class,
        EntityPixie.class);

    static boolean canFly(EntityLiving mob) {
        return LIFT.test(mob);
    }

    // The pinned Behavioral release has BodyClearance but predates the shared flight policy.
    @SuppressWarnings("unchecked")
    private static Predicate<EntityLiving> register(BodyShape<EntityLiving> open, Class<?>... types) {
        try {
            return (Predicate<EntityLiving>) Class.forName("industries.angelic.behavioral.entity.body.WingFlight")
                .getMethod("register", BodyShape.class, Class[].class)
                .invoke(null, open, types);
        } catch (ClassNotFoundException | NoSuchMethodException older) {
            BodyClearance<EntityLiving> clearance = new BodyClearance<>(open, Collections.emptySet());
            return mob -> mob.worldObj == null || mob.worldObj.isRemote
                || mob.noClip
                || clearance.fitsAt(
                    mob,
                    new industries.angelic.behavioral.entity.body.BodyPose(
                        mob.posX,
                        mob.posY,
                        mob.posZ,
                        mob.renderYawOffset,
                        mob.rotationPitch,
                        0,
                        0));
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot register wing clearance", ex);
        }
    }

    // Test open wings even while standing. Leave space for the raised stroke above a flat floor.
    private static void open(EntityLiving mob, industries.angelic.behavioral.entity.body.BodyPose pose,
        BodyShape.Parts out) {
        double yaw = Math.toRadians(pose.yaw), c = Math.cos(yaw), s = Math.sin(yaw);
        for (int side = 1; side >= -1; side -= 2) {
            if (mob instanceof EntityIafDragon d)
                sweep(out, c, s, side, d.renderScale(), .32, DRAGON_TIP, .52, 2.3, -1.15, 1.05);
            else if (mob instanceof EntityAmphithere) sweep(out, c, s, side, 1, .7, 4.35, .35, 2.4, -2.55, 1.32);
            else if (mob instanceof EntityHippogryph) sweep(out, c, s, side, 1, .48, 3.1, .5, 2.25, -.98, 1.24);
            else if (mob instanceof EntityStymphalianBird) sweep(out, c, s, side, 1, .3, 1.72, .4, 1.8, -.68, .76);
            else if (mob instanceof EntityMyrmex m)
                sweep(out, c, s, side, m.caste.scale, .14, 1.04, .65, 1.76, -2.22, .34);
            else if (mob instanceof EntityPixie) sweep(out, c, s, side, 1, .16, .46, .2, .69, -.42, .08);
        }
    }

    private static final int WATCHER = 28;
    // The hippogryph only uses four wing bits. Its fifth probe covers the upright head.
    private static final int DUCK = 1 << 4;
    private final ToLongBiFunction<EntityLiving, industries.angelic.behavioral.entity.body.BodyPose> check;
    private float left, right, prevLeft, prevRight;
    private float lowLeft, lowRight, prevLowLeft, prevLowRight;
    private float sweepLeft, sweepRight, prevSweepLeft, prevSweepRight;
    private float duck, prevDuck;
    private int nextCheck;
    private final RestPose rest = new RestPose();

    static WingSpace create(EntityLiving mob) {
        if (mob instanceof EntityMyrmex m && m.caste != EntityMyrmex.Caste.ROYAL
            && m.caste != EntityMyrmex.Caste.SWARMER) return null;
        if (mob instanceof EntityHippocampus || mob instanceof EntityCockatrice) return null;
        return new WingSpace(mob);
    }

    private WingSpace(EntityLiving mob) {
        mob.getDataWatcher()
            .addObject(WATCHER, (byte) 0);
        check = mob.worldObj == null || !mob.worldObj.isRemote ? checker(WingSpace::stroke) : null;
    }

    // Use the published multipart API too, until Behavioral ships FoldingParts.
    private static Constructor<?> foldingParts() {
        try {
            return Class.forName("industries.angelic.behavioral.entity.body.FoldingParts")
                .getConstructor(BodyShape.class, int.class);
        } catch (ClassNotFoundException | NoSuchMethodException olderBuild) {
            return null;
        }
    }

    private static final Constructor<?> FOLDING = foldingParts();

    @SuppressWarnings("unchecked")
    private static ToLongBiFunction<EntityLiving, industries.angelic.behavioral.entity.body.BodyPose> checker(
        BodyShape<EntityLiving> shape) {
        if (FOLDING == null) return new BodyClearance<>(shape, Collections.emptySet())::blocked;
        try {
            return (ToLongBiFunction<EntityLiving, industries.angelic.behavioral.entity.body.BodyPose>) FOLDING
                .newInstance(shape, 6);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot create Behavioral wing clearance", ex);
        }
    }

    void update(EntityLiving mob) {
        // At rest only a new block can change the result.
        if (!mob.worldObj.isRemote && mob.ticksExisted >= nextCheck
            && (!rest.kept(mob, 0) || mob.ticksExisted >= nextCheck + 7)) {
            nextCheck = mob.ticksExisted + 3;
            rest.placed(mob, 0);
            byte mask = 0;
            if (mob.isEntityAlive() && mob.ridingEntity == null) {
                var pose = new industries.angelic.behavioral.entity.body.BodyPose(
                    mob.posX,
                    mob.posY,
                    mob.posZ,
                    mob.renderYawOffset,
                    0,
                    0,
                    0);
                int blocked = (int) check.applyAsLong(mob, pose);
                if (mob instanceof EntityIafDragon) {
                    // Pack the closest obstructed band per side into two bits.
                    int middle = (blocked >> 4) & 3, inner = (blocked >> 6) & 3, shoulder = (blocked >> 8) & 3;
                    mask = (byte) ((blocked & 15) | middle
                        | inner
                        | shoulder
                        | ((middle & ~inner | shoulder) << 4)
                        | ((inner | shoulder) << 6));
                } else mask = (byte) blocked;
            }
            mob.getDataWatcher()
                .updateObject(WATCHER, mask);
        }
        int mask = mob.getDataWatcher()
            .getWatchableObjectByte(WATCHER);
        if (mob instanceof EntityHippogryph) {
            prevDuck = duck;
            duck = approach(duck, (mask & DUCK) != 0);
        }
        prevLeft = left;
        prevRight = right;
        left = approach(left, (mask & 1) != 0);
        right = approach(right, (mask & 2) != 0);
        prevSweepLeft = sweepLeft;
        prevSweepRight = sweepRight;
        sweepLeft = reach(sweepLeft, mask);
        sweepRight = reach(sweepRight, mask >> 1);
        prevLowLeft = lowLeft;
        prevLowRight = lowRight;
        lowLeft = approach(lowLeft, (mask & 4) != 0);
        lowRight = approach(lowRight, (mask & 8) != 0);
    }

    private static float reach(float previous, int bits) {
        float target = switch (bits & 80) {
            case 80 -> 1.2F;
            case 64 -> 1F;
            case 16 -> .8F;
            default -> (bits & 1) != 0 ? .55F : 0F;
        };
        return previous + MathHelper.clamp_float(target - previous, -.1F, .25F);
    }

    float sweep(int side, float partial) {
        return side == 0 ? prevSweepLeft + partial * (sweepLeft - prevSweepLeft)
            : prevSweepRight + partial * (sweepRight - prevSweepRight);
    }

    private static float approach(float amount, boolean fold) {
        return MathHelper.clamp_float(amount + (fold ? .25F : -.1F), 0, 1);
    }

    float fold(int side, float partial) {
        return side == 0 ? prevLeft + partial * (left - prevLeft) : prevRight + partial * (right - prevRight);
    }

    float duck(float partial) {
        return prevDuck + partial * (duck - prevDuck);
    }

    // A floor under the downstroke calls for a shallower beat, not a folded wing.
    float ground(int side, float partial) {
        return side == 0 ? prevLowLeft + partial * (lowLeft - prevLowLeft)
            : prevLowRight + partial * (lowRight - prevLowRight);
    }

    float flap(int side, float partial, float phase, float up) {
        float wave = MathHelper.sin(phase);
        return wave + ground(side, partial) * .56F * (up - wave);
    }

    private static void stroke(EntityLiving mob, industries.angelic.behavioral.entity.body.BodyPose pose,
        BodyShape.Parts out) {
        double yaw = Math.toRadians(pose.yaw), c = Math.cos(yaw), s = Math.sin(yaw);
        if (mob instanceof EntityIafDragon dragon) {
            double scale = dragon.renderScale();
            boolean flying = dragon.airborne() || dragon.flightPose(1) > .1F;
            for (int side = 1; side >= -1; side -= 2) {
                if (flying) sweep(out, c, s, side, scale, DRAGON_TIP, 4.05, .09, 3.5, -1.35, 1.25);
                else sweep(out, c, s, side, scale, .32, 2.05, .09, 1.45, -1.35, 1.15);
            }
            if (flying) {
                for (int side = 1; side >= -1; side -= 2)
                    sweep(out, c, s, side, scale, .32, 1.35, -2.8, .09, -1.35, 1.25);
                for (int side = 1; side >= -1; side -= 2)
                    sweep(out, c, s, side, scale, 2.5, DRAGON_TIP, .09, 3.5, -1.35, 1.25);
                for (int side = 1; side >= -1; side -= 2)
                    sweep(out, c, s, side, scale, 1.5, 2.5, .09, 3.5, -1.35, 1.25);
                for (int side = 1; side >= -1; side -= 2)
                    sweep(out, c, s, side, scale, .32, 1.5, .09, 3.5, -1.35, 1.25);
            }
            return;
        }
        double size = mob.isChild() ? .5 : 1;
        for (int side = 1; side >= -1; side -= 2) stroke(mob, out, c, s, size, side, false);
        for (int side = 1; side >= -1; side -= 2) stroke(mob, out, c, s, size, side, true);
        if (mob instanceof EntityHippogryph h && !h.airborne() && !h.isSitting() && !h.isChild()) {
            // Check the extended neck even while tucked, including the swing of the beak in a corner.
            double x = -.8 * s, z = .8 * c;
            out.add(x - 1, h.height, z - 1, x + 1, 2.8, z + 1);
        }
    }

    private static void stroke(EntityLiving mob, BodyShape.Parts out, double c, double s, double size, int side,
        boolean below) {
        if (mob instanceof EntityAmphithere a) {
            boolean flying = a.airborne() || a.flightPose(1) > .1F;
            if (below && !flying) {
                out.none();
                return;
            }
            sweep(
                out,
                c,
                s,
                side,
                size,
                .7,
                flying ? 4.35 : 2.05,
                below ? -1.82 : .08,
                below ? .08 : flying ? 3.2 : 1.4,
                -2.55,
                1.32);
        } else if (mob instanceof EntityHippogryph h) {
            boolean flying = h.airborne() || h.flightPose(1) > .1F;
            if (below && !flying) {
                out.none();
                return;
            }
            sweep(
                out,
                c,
                s,
                side,
                size,
                .48,
                flying ? 3.1 : 1.24,
                below ? -1.27 : .16,
                below ? .16 : flying ? 2.55 : 1.54,
                -.98,
                1.24);
        } else if (mob instanceof EntityStymphalianBird bird) {
            if (!bird.isFlying() && bird.flightPose(1) <= .1F) out.none();
            else sweep(out, c, s, side, 1, .3, 1.72, below ? -.27 : .08, below ? .08 : 1.8, -.68, .76);
        } else if (mob instanceof EntityMyrmex m) {
            if (below || m.isChild() || !m.flying()) out.none();
            else sweep(out, c, s, -side, m.caste.scale, .14, 1.04, .65, 1.76, -2.22, .34);
        } else if (mob instanceof EntityPixie && !below) {
            sweep(out, c, s, side, 1, .16, .46, .2, .69, -.42, .08);
        }
    }

    private static void sweep(BodyShape.Parts out, double c, double s, int side, double scale, double inner,
        double outer, double low, double high, double back, double front) {
        // Split along the span to keep a wall on one side out of the opposite wing's boxes at diagonal headings.
        int slices = Math.max(1, (int) Math.ceil((outer - inner) * 2));
        double half = (outer - inner) * scale / (2 * slices), depth = (front - back) * scale * .5;
        double z = (front + back) * scale * .5;
        double rx = Math.abs(c) * half + Math.abs(s) * depth;
        double rz = Math.abs(s) * half + Math.abs(c) * depth;
        out.none();
        for (int i = 0; i < slices; i++) {
            double x = side * (inner * scale + (2 * i + 1) * half);
            double cx = c * x - s * z, cz = s * x + c * z;
            out.also(cx - rx, low * scale, cz - rz, cx + rx, high * scale, cz + rz);
        }
    }
}
