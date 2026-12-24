package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/** How far below a large dragon's feet the ground is, so that each leg reaches it. Only for its looks. */
public final class Footing {

    // Back left, back right, front left, front right, in blocks at a scale of 1.
    private static final float[] FORWARD = { -.05F, -.05F, .65F, .65F }, SIDE = { .2F, -.2F, 1.45F, -1.45F };
    private static final float STEP = .25F;
    /** Between the back and the front feet. */
    public static final float LENGTH = .7F;
    private final float[] now = new float[4], before = new float[4];

    public float drop(int leg, float partial) {
        return before[leg] + (now[leg] - before[leg]) * partial;
    }

    void update(EntityIafDragon d) {
        float scale = d.renderScale(), yaw = (float) Math.toRadians(d.renderYawOffset);
        float cos = MathHelper.cos(yaw) * scale, sin = MathHelper.sin(yaw) * scale;
        for (int i = 0; i < 4; i++) {
            float height = before[i] = now[i];
            // Only a wide dragon shows it.
            if (d.airborne() || d.width < 2) {
                now[i] = height > 0 ? Math.max(0, height - STEP) : Math.min(0, height + STEP);
                continue;
            }
            float ground = ground(
                d,
                d.posX + cos * SIDE[i] - sin * FORWARD[i],
                d.posZ + sin * SIDE[i] + cos * FORWARD[i]);
            if (height <= ground) height = Math.min(height + STEP, ground);
            else if (height > 0) height = Math.max(height - STEP, ground);
            now[i] = MathHelper.clamp_float(height, -scale, scale);
        }
    }

    private static float ground(EntityIafDragon d, double x, double z) {
        int bx = MathHelper.floor_double(x), y = MathHelper.floor_double(d.posY + .001),
            bz = MathHelper.floor_double(z);
        float part = (float) (d.posY - y), gap = gap(d, bx, y, bz);
        return 1 - gap < .001F ? gap(d, bx, y - 1, bz) + part : gap - 1 + part;
    }

    /** What is free above the collision of a block. */
    private static float gap(EntityIafDragon d, int x, int y, int z) {
        AxisAlignedBB box = d.worldObj.getBlock(x, y, z)
            .getCollisionBoundingBoxFromPool(d.worldObj, x, y, z);
        return box == null ? 1 : 1 - (float) Math.min(box.maxY - y, 1);
    }
}
