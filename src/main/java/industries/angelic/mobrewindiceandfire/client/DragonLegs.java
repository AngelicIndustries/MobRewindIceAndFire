package industries.angelic.mobrewindiceandfire.client;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.TabulaModel;

import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.Footing;

/** Bends the legs of a dragon on uneven ground and tilts its body to them. */
final class DragonLegs {

    private DragonLegs() {}

    static void apply(TabulaModel model, EntityIafDragon d, float partial) {
        Footing f = d.footing;
        float bl = f.drop(0, partial), br = f.drop(1, partial), fl = f.drop(2, partial), fr = f.drop(3, partial);
        if (bl <= 0 && br <= 0 && fl <= 0 && fr <= 0) return;
        float scale = d.renderScale() * .99F, back = (bl + br) / 2, front = (fl + fr) / 2;
        float tilt = (float) (Math.atan2(Footing.LENGTH * scale, back - front) - Math.PI / 2);
        AdvancedModelBox body = model.getCube("BodyUpper");
        body.rotationPointY += 16 / scale * back;
        body.rotateAngleX += tilt;
        model.getCube("BodyLower").rotateAngleX -= tilt;
        model.getCube("Neck1").rotateAngleX -= tilt;
        model.getCube("ThighL").rotationPointY += 16 / scale * tilt;
        model.getCube("ThighR").rotationPointY += 16 / scale * tilt;
        model.getCube("armL1").rotateAngleX -= tilt;
        model.getCube("armR1").rotateAngleX -= tilt;
        leg(model, scale, bl, br, back, 1, .5F, .5F, "ThighL", "LegL", "ToeL1", "ToeL2", "ToeL3");
        leg(model, scale, br, bl, back, 1, .5F, .5F, "ThighR", "LegR", "ToeR1", "ToeR2", "ToeR3");
        leg(model, scale, fl, fr, front, -.15F, -.15F, 0, "armL1", "armL2");
        leg(model, scale, fr, fl, front, -.15F, -.15F, 0, "armR1", "armR2");
    }

    private static void leg(TabulaModel model, float scale, float drop, float other, float average, float thigh,
        float calf, float foot, String upper, String lower, String... toes) {
        float bent = Math.max(0, other - drop);
        model.getCube(upper).rotationPointY += 16 / scale * (Math.max(drop, average) - average);
        model.getCube(upper).rotateAngleX -= thigh * bent;
        model.getCube(lower).rotateAngleX += calf * bent;
        for (String toe : toes) model.getCube(toe).rotateAngleX += foot * bent;
    }
}
