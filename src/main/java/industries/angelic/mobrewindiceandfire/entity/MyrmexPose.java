package industries.angelic.mobrewindiceandfire.entity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.util.MathHelper;

import com.github.bsideup.jabel.Desugar;

import industries.angelic.mobrewindiceandfire.entity.JointTable.Joint;

/** How myrmex move. Poses are degrees per joint: "a" adds to the resting angle, "t" turns to an angle, "m" moves. */
final class MyrmexPose {

    @Desugar
    private record Turn(char how, String joint, float x, float y, float z) {}

    /** Reached after so many ticks. An empty one is the resting pose. */
    @Desugar
    private record Frame(int ticks, List<Turn> turns) {}

    private static final String BITE = "5 a Neck1 -50 0 0,a HeadBase 50 0 0,a MandibleR 0 J 0,a MandibleL 0 -J 0;"
        + "5 a Neck1 30 0 0,a HeadBase -30 0 0,a MandibleR 0 -K 0,a MandibleL 0 K 0";
    private static final String HIND = mirrored(
        "t legTopR3 44 -7 44,t legMidR3 0 0 50,t legMidR2 0 0 -45,t legMidR1 0 0 45");
    private static final String DIG_LEGS = mirrored(
        "t legTopR1 -28 -13 36,t legTopR2 -7 15 -24,t legTopR3 -2 31 13,t legMidR1 0 0 80,t legMidR2 0 0 -83,"
            + "t legMidR3 0 0 65,t legBottomR1 0 0 -75,t legBottomR2 0 0 75,t legBottomR3 0 0 -54");
    private static final String DIG_BODY = ",t Neck1 -5 0 0,t Body4 -8 0 0,t Body5 -2 0 0,t Tail1 -13 0 0,t Tail2 -18 0 0,"
        + "t Tail3 -13 0 0,"
        + DIG_LEGS;
    private static final String CURL = "t Tail4 18 0 0,t Tail5 23 0 0,t Tail6 5 0 0,t Tail7 23 0 0,t Tail8 0 0 0,"
        + "t Tail9 10 0 0,t Stinger 107 0 0";
    private static final String REAR = "t Body1 -65 0 0,t Neck1 0 0 0,";
    private static final String CUT = REAR + "t legTopR1 24 20 30,t legMidR1 -98 0 0,t legBottomR1 70 20 0",
        CUT_LEFT = REAR + mirror("t legTopR1 24 20 30,t legMidR1 -98 0 0,t legBottomR1 70 20 0");

    private static final List<Frame> WORKER_BITE = frames(
        BITE.replace("J", "25")
            .replace("K", "45") + ";5"),
        BITES = frames(
            BITE.replace("J", "35")
                .replace("K", "50") + ";5"),
        NIBBLES = frames(
            BITE.replace("J", "35")
                .replace("K", "50")),
        STING = frames(
            "5 m Body2 0 -4 0,a Body3 -35 0 0,a Body4 -49 0 0,a Body5 -5 0 0,a Tail1 -57 0 0,a Tail2 -40 0 0,"
                + "a Stinger 90 0 0,"
                + HIND
                + ";10"),
        QUEEN_STING = frames(
            "5 m Body2 0 -10 0,a Body3 -35 0 0,a Body4 -49 0 0,a Body5 -25 0 0,a Tail1 -25 0 0,a Tail2 -40 0 0,"
                + "a Tail3 -40 0 0,a Stinger 90 0 0,"
                + mirrored("t legTopR3 64 -7 44,t legMidR3 0 0 30,t legMidR2 0 0 -25,t legMidR1 0 0 25")
                + ";10"),
        DIG = frames(
            "15 t Body2 26 0 0" + DIG_BODY
                + ";10 m Body2 0 5 0,t Body2 45 0 0"
                + DIG_BODY
                + ";5 m Body2 0 30 0,t Body2 78 0 0,"
                + DIG_LEGS
                + ";5 m Body2 0 80 0,t Body2 90 0 0,"
                + DIG_LEGS
                + ";10 m Body2 0 80 0,t Body2 90 0 0,"
                + DIG_LEGS
                + ";5"),
        SENTINEL_STING = frames(
            "5 t Body1 -36 -15 0,t Body2 0 -31 0,t Body3 0 -13 0,t Tail1 20 31 0,t Tail2 52 15 0,t Tail3 57 2 0," + CURL
                + ";5 t Body1 -36 0 0;5 t Body1 -36 15 0,t Body2 0 31 0,t Body3 0 13 0,t Tail1 20 -31 0,"
                + "t Tail2 52 -15 0,t Tail3 57 -2 0,"
                + CURL
                + ";10"),
        SLASH = frames("5 " + CUT + ";5 " + CUT_LEFT + ";5 " + CUT + ";5 " + CUT_LEFT + ";5"),
        GRAB = frames("5 " + REAR + mirrored("t legTopR1 -14 5 10,t legMidR1 -41 0 0,t legBottomR1 67 20 0") + ";5");

    private static final List<Turn> HOLD = turns(
        mirrored("t legTopR1 35 30 10,t legMidR1 -133 0 0,t legBottomR1 140 20 0")),
        HIDE = turns(
            "t Body1 -2 0 0,p Body1 0 1.7 -4,p Body2 0 17 0,t Body2 5 0 0,"
                + mirrored(
                    "t legTopR1 70 0 70,t legTopR2 55 30 -7,t legTopR3 45 10 40,t legMidR2 0 0 -140,t legMidR3 0 0 146,"
                        + "t legBottomR2 0 0 146,t legBottomR3 0 0 -156")
                + ",t HeadBase -15 0 0,p HeadBase 0 0 -4.4,t Tail1 -20 0 -46,t Tail2 26 0 0,t Tail3 40 0 -30,"
                + "t Tail4 25 0 -18,t Tail5 23 0 0,t Tail6 10 -15 33,t Tail7 23 0 0,t Tail8 -20 -45 85"),
        SOAR = turns(
            "t HeadBase 52 0 0,p Body2 0 -8 0,t Body4 -18 0 0,t Body5 -2 0 0,t Tail1 -5 0 0,t Tail2 -13 0 0,"
                + "t Stinger 36 0 0,"
                + mirrored(
                    "t legTopR1 -28 -13 40,t legTopR2 0 0 -40,t legTopR3 28 13 44,t legMidR1 0 0 -30,t legMidR2 0 0 30,"
                        + "t legMidR3 0 0 -30,t legBottomR1 0 0 -15,t legBottomR2 0 0 15,t legBottomR3 0 0 -15"));

    private MyrmexPose() {}

    /** The same for the other side's legs: turns about y and z go the other way. */
    private static String mirror(String text) {
        StringBuilder out = new StringBuilder();
        for (String part : text.split(",")) {
            String[] p = part.split(" ");
            if (out.length() > 0) out.append(',');
            out.append(
                p[0] + " " + p[1] + "_1 " + p[2] + " " + -Float.parseFloat(p[3]) + " " + -Float.parseFloat(p[4]));
        }
        return out.toString();
    }

    private static String mirrored(String text) {
        return text + "," + mirror(text);
    }

    private static List<Turn> turns(String text) {
        List<Turn> list = new ArrayList<>();
        for (String part : text.split(",")) {
            String[] p = part.split(" ");
            list.add(
                new Turn(p[0].charAt(0), p[1], Float.parseFloat(p[2]), Float.parseFloat(p[3]), Float.parseFloat(p[4])));
        }
        return list;
    }

    private static List<Frame> frames(String text) {
        List<Frame> list = new ArrayList<>();
        for (String part : text.split(";")) {
            int space = part.indexOf(' ');
            list.add(
                space < 0 ? new Frame(Integer.parseInt(part), java.util.Collections.emptyList())
                    : new Frame(Integer.parseInt(part.substring(0, space)), turns(part.substring(space + 1))));
        }
        return list;
    }

    private static void pose(CreaturePose rig, List<Turn> turns, float part) {
        if (part <= 0) return;
        for (Turn t : turns) {
            Joint j = rig.part(t.joint);
            if (t.how == 'm') j.rotationPointY += t.y * part;
            else if (t.how == 'p') {
                j.rotationPointX += (t.x - j.rest(0)) * part;
                j.rotationPointY += (t.y - j.rest(1)) * part;
                j.rotationPointZ += (t.z - j.rest(2)) * part;
            } else {
                boolean to = t.how == 't';
                j.rotateAngleX += ((float) Math.toRadians(t.x) - (to ? j.rest(3) : 0)) * part;
                j.rotateAngleY += ((float) Math.toRadians(t.y) - (to ? j.rest(4) : 0)) * part;
                j.rotateAngleZ += ((float) Math.toRadians(t.z) - (to ? j.rest(5) : 0)) * part;
            }
        }
    }

    private static void play(CreaturePose rig, List<Frame> frames, float time) {
        List<Turn> before = java.util.Collections.emptyList();
        for (Frame f : frames) {
            if (time < f.ticks) {
                float part = MathHelper.sin(Math.max(0, time) / f.ticks * (float) Math.PI / 2);
                pose(rig, before, 1 - part);
                pose(rig, f.turns, part);
                return;
            }
            time -= f.ticks;
            before = f.turns;
        }
    }

    private static List<Frame> frames(EntityMyrmex m) {
        boolean sentinel = m.caste == EntityMyrmex.Caste.SENTINEL, queen = m.caste == EntityMyrmex.Caste.QUEEN;
        return switch (m.move) {
            case EntityMyrmex.BITE -> m.caste == EntityMyrmex.Caste.WORKER ? WORKER_BITE : BITES;
            case EntityMyrmex.STING -> sentinel ? SENTINEL_STING : queen ? QUEEN_STING : STING;
            case EntityMyrmex.SLASH -> sentinel ? SLASH : null;
            case EntityMyrmex.GRAB -> sentinel ? GRAB : null;
            case EntityMyrmex.NIBBLE -> NIBBLES;
            case EntityMyrmex.DIG -> queen ? DIG : null;
            default -> null;
        };
    }

    private static final String[] GASTER = { "Body4", "Body5", "Tail1", "Tail2", "Stinger" },
        QUEEN_GASTER = { "Body4", "Body5", "Tail1", "Tail2", "Tail3", "Stinger" },
        TAIL = { "Tail1", "Tail2", "Tail3", "Tail4", "Tail5", "Tail6", "Tail7", "Tail8", "Tail9", "Stinger" },
        BROOD = { "Body1", "Body2", "Body3", "Body4", "Body5" },
        LARVA = { "Body1", "Body2", "Body3", "Body4", "Body4_1", "Body4_2", "Body5", "Body5_1" };

    private static void brood(CreaturePose rig, String[] parts, float age) {
        rig.part("Body2").rotationPointY -= Math.abs(MathHelper.sin(age * .025F) * .625F);
        for (int i = 0; i < parts.length; i++) {
            float wave = MathHelper.cos(age * .025F + (float) Math.PI / (2 * parts.length) * i) * .0375F;
            rig.part(parts[i]).rotateAngleY += wave;
            rig.part(parts[i]).rotateAngleZ += wave;
        }
    }

    static void apply(CreaturePose rig, EntityMyrmex m, float stride, float amount, float age, float yaw, float pitch) {
        if (m.isChild()) {
            brood(rig, m.stage() == 0 ? LARVA : BROOD, age);
            return;
        }
        float partial = age - m.ticksExisted;
        boolean sentinel = m.caste == EntityMyrmex.Caste.SENTINEL, queen = m.caste == EntityMyrmex.Caste.QUEEN,
            worker = m.caste == EntityMyrmex.Caste.WORKER;
        List<Frame> frames = frames(m);
        if (frames != null) play(rig, frames, m.frame + partial);
        float hide = m.hiding(partial), idle = sentinel ? .035F - .02F * hide : .05F,
            sway = sentinel ? .25F - .15F * hide : queen ? .15F : .25F;
        if (queen) swell(rig, m, partial);
        if (m.riddenByEntity == null) rig.faceTarget(yaw, pitch, 2, rig.part("Neck1"), rig.part("HeadBase"));
        String[] tail = sentinel ? TAIL : queen ? QUEEN_GASTER : GASTER;
        float depth = sway * (worker || queen || sentinel ? .15F : .25F);
        for (String name : tail) rig.part(name).rotateAngleX += MathHelper.cos(age * idle) * depth;
        for (int i = 0; i < 2; i++)
            rig.part(i == 0 ? "Neck1" : "HeadBase").rotateAngleX -= MathHelper.cos(age * idle + (float) Math.PI / 2 * i)
                * sway
                * .15F;
        float jaw = MathHelper.cos(age * idle * (worker ? 1 : 2) + 1) * sway * (worker ? -.5F : -.75F) + .2F;
        rig.part("MandibleR").rotateAngleY += jaw;
        rig.part("MandibleL").rotateAngleY -= jaw;

        float speed = queen ? 1.8F : .9F, reach = queen ? .7F : sentinel ? .5F : .3F, soar = m.soaring(partial);
        for (int leg = 1; leg <= 3; leg++) {
            if (sentinel && leg == 1) continue;
            if (soar < 1) step(rig, leg, speed, reach, stride, amount * (1 - soar));
            if (queen && m.move == EntityMyrmex.DIG) step(rig, leg, speed * .5F, reach * .5F, age, 1);
        }
        if (sentinel) {
            rig.part("Body2").rotationPointY += (MathHelper.sin(stride * speed) - 1) * amount * reach;
            float arm = MathHelper.cos(age * idle) * sway * -.25F;
            for (String name : new String[] { "legTopR1", "legMidR1", "legBottomR1" }) {
                rig.part(name).rotateAngleX += arm;
                rig.part(name + "_1").rotateAngleX += arm;
            }
            pose(rig, HOLD, m.holding(partial));
            pose(rig, HIDE, hide);
        }
        pose(rig, SOAR, soar);
    }

    private static void step(CreaturePose rig, int leg, float speed, float reach, float at, float amount) {
        for (int side = 0; side < 2; side++) {
            String end = "R" + leg + (side == 0 ? "" : "_1");
            // Both sides lift outwards, the middle legs against the others.
            float turn = leg == 2 ? -1 : 1, out = side == 0 ? 1 : -1, wave = MathHelper.cos(at * speed + side);
            Joint top = rig.part("legTop" + end), mid = rig.part("legMid" + end);
            top.rotateAngleZ += turn * (wave * reach * .4F + out * .2F) * amount;
            mid.rotateAngleZ += turn * (wave * reach * .8F + out * .1F) * amount;
            top.rotateAngleX += turn * wave * reach * amount;
        }
    }

    /** A queen's gaster pulses, and more so to push an egg out. */
    private static void swell(CreaturePose rig, EntityMyrmex m, float partial) {
        if (m.move == EntityMyrmex.EGG) {
            float push = Math.min(20, m.frame + partial) / 20 * (float) Math.PI;
            size(rig, "Body5", .5F * Math.abs(MathHelper.sin(push + .5F)));
            for (int i = 1; i <= 3; i++) size(rig, "Tail" + i, .75F * Math.abs(MathHelper.sin(push - .5F * (i - 1))));
            rig.part("Stinger").rotationPointZ += 10 * Math.abs(MathHelper.sin(push - 1));
            return;
        }
        size(rig, "Body5", 0);
        float at = (m.ticksExisted + partial) * .15F;
        for (int i = 1; i <= 3; i++) {
            float more = -.05F + .2F * Math.abs(MathHelper.sin(at + 1 - .5F * (i - 1)));
            size(rig, "Tail" + i, more);
            if (i == 3) rig.part("Stinger").rotationPointZ += 20 * more;
        }
    }

    private static void size(CreaturePose rig, String part, float more) {
        rig.part(part)
            .setScale(1 + more, 1 + more, 1 + more);
    }

    /** Every joint the tables name, to check them against the models. */
    static Set<String> named(EntityMyrmex m) {
        Set<String> names = new LinkedHashSet<>();
        for (int move = 1; move <= EntityMyrmex.EGG; move++) {
            m.move = move;
            List<Frame> frames = frames(m);
            if (frames != null) for (Frame f : frames) for (Turn t : f.turns) names.add(t.joint);
        }
        m.move = 0;
        return names;
    }
}
