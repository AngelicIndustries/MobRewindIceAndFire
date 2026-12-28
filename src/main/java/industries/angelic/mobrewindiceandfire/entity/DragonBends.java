package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import industries.angelic.mobrewindiceandfire.entity.BodyPose.Bone;

/** Correct the actual pose, even if a dragon loaded across a wall or never took a step. */
final class DragonBends implements JointFrame.Box {

    private static final int BENDS = 29, HEADING = 30;
    private static final float DEG = (float) Math.PI / 180;
    // Spread the turn from the base out. Keep the jaws together and the club aligned with the last link.
    private static final float[] NECK = { .46F, .31F, .18F, .05F };
    private static final float[] TAIL = { .34F, .28F, .2F, .12F, .06F };
    private final JointFrame root = new JointFrame();
    private int previous, current;
    private float start = Float.NaN;
    private boolean wedged;

    private EntityIafDragon dragon;
    private boolean blocked, probing;
    private AxisAlignedBB obstacle, around;
    private final JointFrame.Box surround = this::surround;
    private int nextRecovery, nextTailCheck, restYaw;

    boolean wedged() {
        return wedged;
    }

    boolean settled() {
        return previous == current;
    }

    void steerFrom(float heading) {
        start = heading;
    }

    static void watch(EntityIafDragon d) {
        d.getDataWatcher()
            .addObject(BENDS, 0);
        d.getDataWatcher()
            .addObject(HEADING, (short) 0);
    }

    void update(EntityIafDragon d, BodyPose model) {
        previous = current;
        wedged = false;
        if (d.worldObj.isRemote) {
            current = d.getDataWatcher()
                .getWatchableObjectInt(BENDS);
            if (d.ticksExisted <= 1) previous = current;
            return;
        }
        if (d.ridingEntity != null || d.noClip || !d.isEntityAlive()) current = 0;
        else {
            dragon = d;
            try {
                float yaw = d.renderYawOffset;
                // At very short range the wall can cross the neck socket itself.
                // On the ground, turn along the wall if bending either way is impossible.
                // In flight a late turn here would bypass this tick's open-wing checks.
                if (!Float.isNaN(start)) steer(model, yaw);
                else if (!fitAt(model, yaw, true) && !d.airborne()
                    && d.riddenByEntity == null
                    && d.ticksExisted >= nextRecovery) {
                        nextRecovery = d.ticksExisted + 10;
                        for (int angle = 24; angle <= 96; angle += 24) {
                            if (fitAt(model, yaw + angle, false)) {
                                nextRecovery = 0;
                                turn(d, angle);
                                break;
                            }
                            if (fitAt(model, yaw - angle, false)) {
                                nextRecovery = 0;
                                turn(d, -angle);
                                break;
                            }
                        }
                    }
            } finally {
                obstacle = null;
                dragon = null;
            }
        }
        start = Float.NaN;
        d.getDataWatcher()
            .updateObject(HEADING, (short) Math.round(MathHelper.wrapAngleTo180_float(d.renderYawOffset) * 32));
        d.getDataWatcher()
            .updateObject(BENDS, current);
    }

    // Carry the feasible bend through the arc. Each link can unwind as well as curl,
    // including when the rider reverses while a tip is already against a wall.
    private void steer(BodyPose model, float target) {
        float turn = MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(target - start), -60, 60);
        int steps = Math.max(1, (int) Math.ceil(Math.abs(turn) * dragon.renderScale() / 24));
        float accepted = start;
        boolean found = false;
        for (int i = 1; i <= steps; i++) {
            float heading = start + turn * i / steps;
            root.root(dragon, heading, dragon.renderScale(), Math.toRadians(dragon.lean(1)), 0);
            body(model);
            blocked = false;
            model.bone("BodyUpper")
                .bounds(this);
            model.bone("BodyLower")
                .bounds(this);
            if (blocked) break;
            int neck = solve(model.neckChain, NECK, current);
            if (neck < 0) break;
            int tail = solve(model.tailChain, TAIL, current >>> 16);
            if (tail < 0) break;
            current = neck | tail << 16;
            accepted = heading;
            found = true;
        }
        if (!found) {
            wedged = !fitAt(model, start, true);
            blocked = false;
            model.bone("BodyUpper")
                .bounds(this);
            model.bone("BodyLower")
                .bounds(this);
            wedged |= blocked;
        }
        dragon.rotationYaw = dragon.renderYawOffset = dragon.rotationYawHead = MathHelper
            .wrapAngleTo180_float(accepted - target) + target;
    }

    private int solve(Bone[] chain, float[] weights, int last) {
        int yaw = (byte) last * 2, pitch = (byte) (last >> 8);
        int y = relax(yaw, 6), p = relax(pitch, 6);
        if (clear(chain, weights, y, p)) return pack(y, p);
        if (clear(chain, weights, yaw, pitch)) return pack(yaw, pitch);
        int sign = yaw < 0 ? -1 : 1;
        // Visit discrete joint angles in order of weighted distance from the last pose.
        // Prefer curling along a wall over lifting the head or tail.
        for (int step = 6; step <= 120; step += 6) {
            for (int lift = 0; lift <= Math.min(48, step / 2); lift += 6) {
                int tilt = p + (weights == NECK ? -lift : lift);
                if (Math.abs(tilt) > 60) continue;
                int delta = (step - 2 * lift) * sign;
                if (Math.abs(yaw - delta) <= 162 && clear(chain, weights, yaw - delta, tilt))
                    return pack(yaw - delta, tilt);
                if (delta != 0 && Math.abs(yaw + delta) <= 162 && clear(chain, weights, yaw + delta, tilt))
                    return pack(yaw + delta, tilt);
            }
        }
        return fit(chain, weights, last, false);
    }

    private static void turn(EntityIafDragon d, int angle) {
        d.renderYawOffset += angle;
        d.rotationYaw = d.renderYawOffset;
        d.rotationYawHead += angle;
    }

    // Probe a proposed step or turn without changing the live bend, hitboxes or interpolation.
    boolean canFit(EntityIafDragon d, industries.angelic.behavioral.entity.body.BodyPose pose) {
        BodyPose model = BodyPose.of(d.element.name + "dragon");
        model.unbent(d, pose.headYaw, pose.pitch);
        probing = true;
        dragon = d;
        try {
            root.root(d, pose.yaw, d.renderScale(), Math.toRadians(d.lean(1)), 0);
            root.translate(pose.x - d.posX, pose.y - d.posY, pose.z - d.posZ);
            body(model);
            blocked = false;
            model.bone("BodyUpper")
                .bounds(this);
            model.bone("BodyLower")
                .bounds(this);
            return !blocked && canBend(model.neckChain, NECK, current)
                && canBend(model.tailChain, TAIL, current >>> 16);
        } finally {
            probing = false;
            obstacle = null;
            dragon = null;
        }
    }

    private boolean canBend(Bone[] chain, float[] weights, int last) {
        int yaw = (byte) last * 2, pitch = (byte) (last >> 8);
        return clear(chain, weights, yaw, pitch) || sideways(chain, weights, yaw, pitch) >= 0;
    }

    // Keep each step local. A valid pose on the far side of a wall is not a path through it.
    private int sideways(Bone[] chain, float[] weights, int yaw, int pitch) {
        int limit = weights == NECK ? 108 : 144;
        for (int step = 6; step <= 36; step += 6) {
            if (yaw >= 0 && yaw + step <= limit && clear(chain, weights, yaw + step, pitch))
                return pack(yaw + step, pitch);
            if (yaw <= 0 && yaw - step >= -limit && clear(chain, weights, yaw - step, pitch))
                return pack(yaw - step, pitch);
        }
        return -1;
    }

    private void body(BodyPose model) {
        model.bone("BodyUpper")
            .frame(root, 0, 0);
        model.bone("BodyLower")
            .frame(root, 0, 0);
    }

    private boolean fitAt(BodyPose model, float heading, boolean actual) {
        root.root(dragon, heading, dragon.renderScale(), Math.toRadians(dragon.lean(1)), 0);
        body(model);
        int front = fit(model.neckChain, NECK, previous, actual);
        if (front < 0 && !actual) return false;
        int back = fit(model.tailChain, TAIL, previous >>> 16, actual);
        if (front < 0 || back < 0) {
            // An immovable neck must not lock the tail, or vice versa.
            if (actual) current = (front < 0 ? previous & 65535 : front) | (back < 0 ? previous >>> 16 : back) << 16;
            return false;
        }
        current = front | back << 16;
        return true;
    }

    static void align(EntityIafDragon d) {
        // Vanilla reconstructs body yaw locally from movement. For a long neck even a small
        // difference can put the visible snout on the other side of a wall from its hit target.
        if (!d.worldObj.isRemote || d.ridingEntity != null) return;
        float yaw = d.getDataWatcher()
            .getWatchableObjectShort(HEADING) / 32F;
        d.renderYawOffset = d.prevRenderYawOffset + MathHelper.wrapAngleTo180_float(yaw - d.prevRenderYawOffset);
        if (d.ticksExisted <= 1) d.prevRenderYawOffset = d.renderYawOffset;
    }

    private static int pack(int yaw, int pitch) {
        return (yaw / 2 & 255) | (pitch & 255) << 8;
    }

    private static int relax(int angle, int amount) {
        return angle > 0 ? Math.max(0, angle - amount) : Math.min(0, angle + amount);
    }

    private int fit(Bone[] chain, float[] weights, int last, boolean actual) {
        int yaw = (byte) last * 2, pitch = (byte) (last >> 8);
        int y = relax(yaw, 6), p = relax(pitch, 6);
        boolean floatingTail = weights == TAIL && dragon.swimPose(1) >= .9F && dragon.paddling(1) == 0;
        if (actual && weights == TAIL) {
            if (!floatingTail || pitch == 0) restYaw = 0;
            else if (Math.abs(pitch) >= 18 && restYaw == 0 && dragon.ticksExisted >= nextTailCheck) {
                // Once the stroke has settled, look for room to curl along the bank.
                nextTailCheck = dragon.ticksExisted + 20;
                restYaw = restingCurve(chain, yaw < 0 ? -1 : 1, 0);
            }
            if (restYaw != 0) {
                int next = restYaw + relax(yaw - restYaw, 6);
                if (next != yaw && clear(chain, weights, next, pitch)) return pack(next, pitch);
                if (clear(chain, weights, next, p)) return pack(next, p);
                if (next == yaw && Math.abs(next) < 144
                    && clear(chain, weights, next + Integer.signum(next) * 6, pitch)) {
                    restYaw += Integer.signum(next) * 6;
                    return pack(restYaw, pitch);
                }
                restYaw = 0;
            }
        }
        if (clear(chain, weights, y, p)) {
            // Leave slack for idle sway at a bank, but never hold a pose that is already obstructed.
            if ((y != 0 || p != 0) && dragon.swimPose(1) > .9F
                && dragon.getDistanceSq(dragon.prevPosX, dragon.prevPosY, dragon.prevPosZ) < .0001
                && !clear(chain, weights, relax(y, 18), relax(p, 18))
                && clear(chain, weights, yaw, pitch)) return pack(yaw, pitch);
            return pack(y, p);
        }
        if ((yaw != y || pitch != p) && clear(chain, weights, yaw, pitch)) return pack(yaw, pitch);
        if (dragon.riddenByEntity != null) {
            int bend = sideways(chain, weights, yaw, pitch);
            if (bend >= 0) return bend;
        }
        int sign = yaw < 0 ? -1 : 1;
        if (floatingTail) {
            for (int lift = 0; lift <= 6; lift += 6) {
                int curve = restingCurve(chain, sign, lift);
                if (curve != 0) return pack(curve, lift);
            }
        }
        // Continue an existing bend before changing plane. Switching from a deep
        // sideways curve to a nod in one tick would whip the tip across the wall.
        if (yaw != 0 || pitch != 0) {
            for (int step = 6; step <= 36; step += 6) {
                int more = yaw + sign * step;
                if (yaw != 0 && Math.abs(more) <= 162 && clear(chain, weights, more, pitch)) return pack(more, pitch);
                int tilt = pitch + Integer.signum(pitch) * step;
                if (pitch != 0 && Math.abs(tilt) <= 60 && clear(chain, weights, yaw, tilt)) return pack(yaw, tilt);
            }
        }
        for (int angle = 6; angle <= 162; angle += 6) {
            if (clear(chain, weights, sign * angle, 0)) return pack(sign * angle, 0);
            if (yaw == 0 && clear(chain, weights, -sign * angle, 0)) return pack(-sign * angle, 0);
            if (angle <= 60 && yaw == 0) {
                if (clear(chain, weights, 0, -angle)) return pack(0, -angle);
                if (clear(chain, weights, 0, angle)) return pack(0, angle);
            }
        }
        for (int angle = 12; angle <= 156; angle += 12) {
            if (yaw != 0 && clear(chain, weights, -sign * angle, 0)) return pack(-sign * angle, 0);
            for (int tilt = -36; tilt <= 36; tilt += 72) {
                if (clear(chain, weights, sign * angle, tilt)) return pack(sign * angle, tilt);
                if (clear(chain, weights, -sign * angle, tilt)) return pack(-sign * angle, tilt);
            }
        }
        return -1;
    }

    private int restingCurve(Bone[] chain, int side, int lift) {
        for (int angle = 6; angle <= 144; angle += 6) {
            if (clear(chain, TAIL, side * angle, lift)) return side * angle;
            if (clear(chain, TAIL, -side * angle, lift)) return -side * angle;
        }
        return 0;
    }

    private boolean clear(Bone[] chain, float[] weights, int yaw, int pitch) {
        blocked = false;
        // One look around a small dragon's whole neck or tail mostly finds nothing in its way.
        boolean small = dragon.renderScale() < 1;
        if (small) {
            around = null;
            for (int i = 0; i < chain.length; i++) {
                frame(chain[i], i, weights, yaw, pitch);
                chain[i].bounds(surround);
            }
            if (!blocked && dragon.worldObj.func_147461_a(around)
                .isEmpty()) return true;
            blocked = false;
        }
        for (int i = 0; i < chain.length; i++) {
            Bone b = chain[i];
            if (!small) frame(b, i, weights, yaw, pitch);
            b.bounds(this);
            if (blocked) return false;
        }
        return true;
    }

    private void frame(Bone b, int i, float[] weights, int yaw, int pitch) {
        float weight = i < weights.length ? weights[i] * DEG : 0;
        b.frame(root, pitch * weight, yaw * weight);
    }

    private void surround(double x, double y, double z, double rx, double ry, double rz) {
        AxisAlignedBB box = room(x, y, z, rx, ry, rz);
        if (box == null) blocked = true;
        else around = around == null ? box : around.func_111270_a(box);
    }

    /** What a part takes up, or null if the floor hides it. */
    private AxisAlignedBB room(double x, double y, double z, double rx, double ry, double rz) {
        // Test actual collision shapes, including thin panes. Leave a margin for interpolation.
        double margin = probing ? .2 : .12;
        // In flight, check below the feet too. A low tail can sweep over a ledge.
        double bottom = y - ry - margin;
        if (dragon.onGround && Float.isNaN(start)) bottom = Math.max(bottom, dragon.posY + .01);
        if (bottom >= y + ry) return null;
        return AxisAlignedBB.getBoundingBox(
            x - rx - margin,
            bottom,
            z - rz - margin,
            x + rx + margin,
            y + ry + margin,
            z + rz + margin);
    }

    @Override
    public void bounds(double x, double y, double z, double rx, double ry, double rz) {
        AxisAlignedBB box = room(x, y, z, rx, ry, rz);
        if (box == null) {
            blocked = true;
            return;
        }
        // Nearby trial angles often hit the same block. Reuse its shape for this pose only.
        if (obstacle != null && obstacle.intersectsWith(box)) {
            blocked = true;
            return;
        }
        var collisions = dragon.worldObj.func_147461_a(box);
        if (!collisions.isEmpty()) {
            obstacle = (AxisAlignedBB) collisions.get(0);
            blocked = true;
        }
    }

    void apply(BodyPose model, float partial) {
        if ((previous | current) == 0) return;
        apply(model.neckChain, NECK, previous, current, partial);
        apply(model.tailChain, TAIL, previous >>> 16, current >>> 16, partial);
    }

    private static void apply(Bone[] chain, float[] weights, int from, int to, float f) {
        float yaw = ((byte) from + f * ((byte) to - (byte) from)) * 2 * DEG;
        float pitch = ((byte) (from >> 8) + f * ((byte) (to >> 8) - (byte) (from >> 8))) * DEG;
        for (int i = 0; i < weights.length; i++) {
            chain[i].pose[3] += pitch * weights[i];
            chain[i].pose[4] += yaw * weights[i];
        }
    }
}
