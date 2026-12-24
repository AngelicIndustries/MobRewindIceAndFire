package industries.angelic.mobrewindiceandfire.entity;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.util.MathHelper;

/** Citadel's ModelAnimator on plain joints, so the server can pose hit boxes with it too. */
public final class Keyframes {

    private Map<JointTable.Joint, float[]> now = new LinkedHashMap<>(), before = new LinkedHashMap<>();
    private Actor actor;
    private boolean playing;
    private int start, end;

    public static Keyframes create() {
        return new Keyframes();
    }

    public void update(Actor actor) {
        this.actor = actor;
        playing = false;
        now.clear();
        before.clear();
    }

    public boolean setAnimation(Clip clip) {
        start = end = 0;
        return playing = actor.getAnimation() == clip;
    }

    public void startKeyframe(int ticks) {
        if (!playing) return;
        start = end;
        end += ticks;
    }

    public void setStaticKeyframe(int ticks) {
        startKeyframe(ticks);
        if (playing && inside()) apply(before, 1);
    }

    public void resetKeyframe(int ticks) {
        startKeyframe(ticks);
        endKeyframe();
    }

    public void rotate(JointTable.Joint box, float x, float y, float z) {
        add(box, 3, x, y, z);
    }

    public void move(JointTable.Joint box, float x, float y, float z) {
        add(box, 0, x, y, z);
    }

    private void add(JointTable.Joint box, int at, float x, float y, float z) {
        if (!playing) return;
        float[] v = now.computeIfAbsent(box, b -> new float[6]);
        v[at] += x;
        v[at + 1] += y;
        v[at + 2] += z;
    }

    public void endKeyframe() {
        if (!playing) return;
        if (inside()) {
            float in = MathHelper
                .sin((actor.getAnimationTick() - start + actor.partial) / (end - start) * (float) Math.PI / 2);
            apply(before, 1 - in);
            apply(now, in);
        }
        Map<JointTable.Joint, float[]> old = before;
        before = now;
        now = old;
        now.clear();
    }

    private boolean inside() {
        return actor.getAnimationTick() >= start && actor.getAnimationTick() < end;
    }

    private static void apply(Map<JointTable.Joint, float[]> moves, float weight) {
        for (Map.Entry<JointTable.Joint, float[]> e : moves.entrySet()) {
            JointTable.Joint b = e.getKey();
            float[] v = e.getValue();
            b.rotationPointX += weight * v[0];
            b.rotationPointY += weight * v[1];
            b.rotationPointZ += weight * v[2];
            b.rotateAngleX += weight * v[3];
            b.rotateAngleY += weight * v[4];
            b.rotateAngleZ += weight * v[5];
        }
    }
}
