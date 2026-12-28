package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.entity.body.BodyClearance;
import industries.angelic.behavioral.entity.body.BodyPose;
import industries.angelic.behavioral.entity.body.BodyShape;

/** Project the last animated spine through a proposed move or turn without moving the real hit targets. */
final class TerrainClearance implements BodyShape<EntityLiving> {

    private final BodyClearance<EntityLiving> clearance = new BodyClearance<>(
        this,
        EnumSet.of(BodyClearance.Guard.MOVES, BodyClearance.Guard.TURNS));
    private final HitPart[] parts;
    private final int count;
    private boolean ready;
    private double x, y, z;
    private float heading, head, pitch;

    TerrainClearance(HitPart[] parts, int count) {
        this.parts = parts;
        this.count = count;
    }

    void remember(EntityLiving mob) {
        ready = true;
        x = mob.posX;
        y = mob.posY;
        z = mob.posZ;
        heading = mob.renderYawOffset;
        head = headTurn(mob);
        pitch = mob.rotationPitch;
    }

    private static float headTurn(EntityLiving mob) {
        return MathHelper
            .clamp_float(MathHelper.wrapAngleTo180_float(mob.rotationYawHead - mob.renderYawOffset), -45, 45);
    }

    @Override
    public void parts(EntityLiving mob, BodyPose pose, Parts out) {
        // Moving translates the previous boxes. A turn must also account for the head's
        // independent look angle, which swings the tip several blocks on a large mob.
        if ((mob instanceof EntityIafDragon || mob instanceof EntitySeaSerpent)
            && (pose.yaw != heading || pose.headYaw != head || pose.pitch != pitch)) {
            String type = mob instanceof EntityIafDragon d ? d.element.name + "dragon" : "seaserpent";
            industries.angelic.mobrewindiceandfire.entity.BodyPose.of(type)
                .spine(
                    mob,
                    pose.yaw,
                    pose.headYaw,
                    pose.pitch,
                    (cx, cy, cz, rx, ry, rz) -> add(mob, out, cx - mob.posX, cy - mob.posY, cz - mob.posZ, rx, ry, rz));
            return;
        }
        // Shorter rigs use the previous animated centers. Exclude legs, wings and flexible fins.
        double turn = Math.toRadians(pose.yaw - heading), c = Math.cos(turn), s = Math.sin(turn);
        for (int i = 0; i < count; i++) {
            if (!parts[i].active) {
                out.none();
                continue;
            }
            double dx = parts[i].posX - x, dz = parts[i].posZ - z;
            AxisAlignedBB b = parts[i].boundingBox;
            add(
                mob,
                out,
                c * dx - s * dz,
                (b.minY + b.maxY) * .5 - y,
                s * dx + c * dz,
                (b.maxX - b.minX) * .5,
                (b.maxY - b.minY) * .5,
                (b.maxZ - b.minZ) * .5);
        }
    }

    private static void add(EntityLiving d, Parts out, double x, double y, double z, double rx, double ry, double rz) {
        double floor = Math.max(y - ry, d.onGround ? d.stepHeight : 0);
        if (floor >= y + ry - .03) out.none();
        else {
            // Reserve the next walking frame's sway. The overlap test still lets the rider back out.
            if (d instanceof EntityIafDragon && d.riddenByEntity != null && d.onGround) {
                rx += .25;
                rz += .25;
            }
            out.add(x - rx, floor, z - rz, x + rx, y + ry, z + rz);
        }
    }

    private boolean enabled(EntityLiving d) {
        if (!ready || d.worldObj.isRemote || d.ridingEntity != null || !d.isEntityAlive() || d.noClip) return false;
        if (d instanceof EntityIafDragon dragon) return dragon.renderScale() >= 1;
        if (d instanceof EntityMyrmex m && m.climbing() != null) return false;
        return !d.isChild();
    }

    private BodyPose current(EntityLiving d) {
        return new BodyPose(d.posX, d.posY, d.posZ, heading, pitch, head, 0);
    }

    private boolean fits(EntityLiving mob, BodyPose pose, BodyClearance.Fit before) {
        // A rigid projection can pin the rider until idle sway happens to free the nose or tail.
        return clearance.fits(mob, pose, before)
            || mob instanceof EntityIafDragon d && d.rider() != null && d.bends.canFit(d, pose);
    }

    // Test the short arc in steps. An unobstructed endpoint alone can swing the head through a wall.
    void turn(EntityLiving d) {
        if (!enabled(d)) return;
        if (d instanceof EntityIafDragon mount && DragonGroundMotion.active(mount)) {
            mount.bends.steerFrom(heading);
            return;
        }
        float diff = MathHelper.wrapAngleTo180_float(d.renderYawOffset - heading);
        boolean dragon = d instanceof EntityIafDragon;
        float look = dragon ? headTurn(d) - head : 0;
        float tilt = dragon || d instanceof EntitySeaSerpent ? d.rotationPitch - pitch : 0;
        float limit = dragon ? MathHelper.clamp_float(diff, -18, 18) : diff;
        float sweep = Math.abs(limit) + .6F * Math.abs(look) + .45F * Math.abs(tilt);
        if (sweep < .01F) return;
        BodyPose now = current(d);
        BodyClearance.Fit before = clearance.measure(d, now);
        double scale = d instanceof EntityIafDragon fire ? fire.renderScale()
            : d instanceof EntitySeaSerpent serpent ? serpent.scale() : 2;
        int steps = Math.min(12, (int) Math.ceil(sweep * scale / 28));
        float allowed = 0;
        for (int i = 1; i <= steps; i++) {
            float f = i / (float) steps;
            BodyPose next = new BodyPose(
                d.posX,
                d.posY,
                d.posZ,
                heading + limit * f,
                pitch + tilt * f,
                head + look * f,
                0);
            if (!fits(d, next, before)) break;
            allowed = f;
        }
        if (allowed < 1 || limit != diff) {
            // A walking hippogryph can step sideways to clear its beak. Steering it back to the
            // blocked pose every tick would drive it past the opening and into the next corner.
            d.renderYawOffset = heading + limit * allowed;
            if (!(d instanceof EntityHippogryph h) || h.airborne()) d.rotationYaw = d.renderYawOffset;
            if (dragon) d.rotationYawHead = d.rotationYaw + head + look * allowed;
            if (d instanceof EntitySeaSerpent) d.rotationYawHead = d.rotationYaw;
            if (tilt != 0) d.rotationPitch = pitch + tilt * allowed;
        }
    }

    interface Move {

        void apply(double x, double y, double z);
    }

    static void move(EntityLiving d, TerrainClearance guard, double dx, double dy, double dz, Move vanilla) {
        double[] allowed = guard == null ? null : guard.allowed(d, dx, dy, dz);
        if (allowed == null) {
            vanilla.apply(dx, dy, dz);
            return;
        }
        if (dx != allowed[0]) d.motionX = allowed[0];
        if (dy != allowed[1]) d.motionY = allowed[1];
        if (dz != allowed[2]) d.motionZ = allowed[2];
        vanilla.apply(allowed[0], allowed[1], allowed[2]);
        if ((allowed[0] != dx || allowed[2] != dz) && !(d instanceof EntityIafDragon dragon && dragon.airborne()))
            d.isCollidedHorizontally = true;
    }

    private double[] allowed(EntityLiving d, double dx, double dy, double dz) {
        if (!enabled(d)) return null;
        boolean swimming = (d instanceof EntitySeaSerpent || d instanceof EntityHippocampus) && d.isInWater();

        if (d instanceof EntityIafDragon mount && DragonGroundMotion.active(mount) && dy <= 0)
            return DragonGroundMotion.project(mount, dx, dy, dz);
        if (dx == 0 && dz == 0 && (dy == 0 || dy < 0 && !swimming)) return null;
        BodyPose now = current(d);
        // A tail above a ledge must never suspend the animal in mid-air.
        double rise = swimming ? dy : Math.max(0, dy);
        if (clearance.fitsAt(d, now.moved(dx, rise, dz))) return null;
        BodyClearance.Fit before = clearance.measure(d, now);
        if (fits(d, now.moved(dx, rise, dz), before)) return null;
        if (rise != 0 && !fits(d, now.moved(0, rise, 0), before)) {
            // A lily pad caught on the tail mustn't pin a wading hippogryph underwater.
            // Let vanilla handle the torso's rise and still guard the horizontal move.
            rise = 0;
            if (!(d instanceof EntityHippogryph h && !h.airborne() && h.isInWater())) dy = 0;
            if (fits(d, now.moved(dx, 0, dz), before)) return new double[] { dx, dy, dz };
        }
        if (dx != 0 && dz != 0) {
            if (fits(d, now.moved(dx, rise, 0), before)) return new double[] { dx, dy, 0 };
            if (fits(d, now.moved(0, rise, dz), before)) return new double[] { 0, dy, dz };
        }
        if (fits(d, now.moved(dx * .5, rise, dz * .5), before)) return new double[] { dx * .5, dy, dz * .5 };
        if (d instanceof EntityIafDragon dragon && dragon.airborne()
            && d.riddenByEntity == null
            && dy >= 0
            && fits(d, now.moved(0, .25, 0), before)) return new double[] { 0, .25, 0 };
        return new double[] { 0, dy, 0 };
    }
}
