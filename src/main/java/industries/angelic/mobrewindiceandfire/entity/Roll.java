package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.util.MathHelper;

/** How far a flier leans into its turns, in degrees, as the original has it. */
final class Roll {

    private static final float BACK = 2;
    private float now, prev;
    private int held;

    /** A tick on the client. {@code turned} is how many degrees it just turned to its left. */
    void update(float turned, float most) {
        prev = now;
        now = MathHelper.clamp_float(now + MathHelper.wrapAngleTo180_float(turned) * 2, -most, most);
        if (Math.abs(now) <= BACK) now *= .8F;
        if (Math.abs(now) <= BACK || ++held <= 2) return;
        now -= Math.copySign(BACK, now);
        if (Math.abs(now) < BACK) now = held = 0;
    }

    float at(float partial) {
        return prev + partial * (now - prev);
    }
}
