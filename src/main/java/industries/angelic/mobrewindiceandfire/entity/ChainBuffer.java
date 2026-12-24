package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

/** Lets a tail trail behind a turning body, or the body bank, and settle again. */
public final class ChainBuffer {

    private float angle, prev, partial;
    private int waited;

    /** Turning by so many degrees this tick adds that much bend. */
    void bend(float turned, float max, int delay, float settle) {
        prev = angle;
        if (Math.abs(turned) > .01F && Math.abs(angle) < max) angle += MathHelper.clamp_float(turned, -max, max);
        if (Math.abs(angle) <= settle) return;
        if (waited++ <= delay) return;
        angle -= Math.copySign(settle, angle);
        if (Math.abs(angle) < settle) {
            angle = 0;
            waited = 0;
        }
    }

    void turn(EntityLivingBase mob, float max, int delay, float settle, float divisor) {
        bend(
            MathHelper.wrapAngleTo180_float(mob.prevRenderYawOffset - mob.renderYawOffset) / divisor,
            max,
            delay,
            settle);
    }

    void follow(float now, float before) {
        prev = before;
        angle = now;
    }

    void at(float partialTick) {
        partial = partialTick;
    }

    private float share(int boxes) {
        return (float) Math.toRadians(prev + (angle - prev) * partial) / boxes;
    }

    public void applyChainSwingBuffer(JointTable.Joint... boxes) {
        for (JointTable.Joint b : boxes) b.rotateAngleY += share(boxes.length);
    }

    public void applyChainWaveBuffer(JointTable.Joint... boxes) {
        for (JointTable.Joint b : boxes) b.rotateAngleX += share(boxes.length);
    }

    public void applyChainFlapBuffer(JointTable.Joint... boxes) {
        for (JointTable.Joint b : boxes) b.rotateAngleZ += share(boxes.length);
    }
}
