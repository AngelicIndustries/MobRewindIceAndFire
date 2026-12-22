package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;

import industries.angelic.mobrewindiceandfire.entity.Companion;
import industries.angelic.mobrewindiceandfire.entity.EntityAmphithere;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatrice;
import industries.angelic.mobrewindiceandfire.entity.EntityHippocampus;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianBird;
import industries.angelic.mobrewindiceandfire.entity.Mount;

final class CompanionModel extends CitadelRig {

    CompanionModel(String name, int size) {
        super(name, size);
    }

    @Override
    public void setupAnim(EntityLivingBase living, float stride, float amount, float age, float yaw, float pitch) {
        resetToDefaultPose();
        float partial = age - living.ticksExisted;
        if (living instanceof EntityStymphalianBird bird) {
            float flight = bird.flightPose(partial);
            wings(age, flight, .18F);
            faceTarget(yaw, pitch, 2, part("HeadPivot"));
            part("Body").rotationPointY += flight * MathHelper.sin(age * .45F);
            part("NeckPivot").rotateAngleX += .55F * flight + .7F * strike(bird, partial);
            part("Jaw").rotateAngleX += .5F * strike(bird, partial);
            for (int i = 0; i < 2; i++) {
                String leg = i == 0 ? "BackLegL1" : "BackLegR1";
                part(leg).rotateAngleX += flight * 1.1F
                    + (1 - flight) * (i == 0 ? 1 : -1) * amount * .8F * MathHelper.sin(stride * .7F);
            }
            return;
        }
        Companion mob = (Companion) living;
        if (mob instanceof EntityCockatrice cock) {
            float step = amount * .72F * MathHelper.sin(stride * .7F);
            part("leftThigh").rotateAngleX += step;
            part("rightThigh").rotateAngleX -= step;
            part("lowerBody").rotationPointY += cock.isSitting() ? 4 : Math.abs(step);
            if (cock.isSitting()) {
                part("leftThigh").rotateAngleX -= 1.1F;
                part("rightThigh").rotateAngleX -= 1.1F;
            }
            faceTarget(yaw, pitch, 1.5F, part("head"));
            part("tail1").rotateAngleY += .1F * MathHelper.sin(.12F * age);
            part("neck").rotateAngleX += .08F * MathHelper.sin(age * .12F) + .8F * strike(cock, partial);
            part("lowerJaw").rotateAngleX += cock.gazeTarget() != -1 ? .4F : .4F * strike(cock, partial);
            return;
        }
        if (mob instanceof EntityAmphithere snake) {
            float flight = snake.flightPose(partial), ground = 1 - flight;
            wings(age, flight, 1.13F);
            AdvancedModelBox body = part("BodyUpper");
            body.rotationPointY += 2.2F * ground;
            body.rotationPointZ += 10 * ground;
            part("Neck1").rotateAngleX -= .32F * ground;
            part("Neck2").rotateAngleX -= .36F * ground;
            part("Neck3").rotateAngleX += .36F * ground;
            part("Jaw").rotateAngleX += .7F * strike(snake, partial);
            if (snake.riddenByEntity == null) faceTarget(yaw, pitch, 2, part("Neck2"), part("Neck3"), part("Head"));
            for (int i = 0; i < 5; i++) {
                AdvancedModelBox section = part(i == 0 ? "BodyLower" : "Tail" + i);
                section.rotateAngleY += (.06F + amount * .18F) * MathHelper.sin(age * .18F - i * .8F);
                section.rotateAngleX += flight * .09F * MathHelper.sin(age * .22F - i * .65F);
                section.rotateAngleY += .51F * snake.sitPose(partial);
            }
            return;
        }
        // The rigid reins are children of the noseband. Looking around must not swing them through the rider.
        if (mob.riddenByEntity == null) faceTarget(
            MathHelper.clamp_float(yaw, -60, 60),
            MathHelper.clamp_float(pitch, -45, 45),
            1.5F,
            part("Head"));
        if (mob instanceof EntityPixie) {
            pixie(age, mob.isSitting(), mob.getHeldItem() != null);
            return;
        }
        Mount mount = (Mount) mob;
        if (mob instanceof EntityHippocampus) {
            float swim = mob.isInWater() ? amount : 0;
            float wave = stride * .66F;
            part("Tail_1").rotateAngleX += swim * .36F * MathHelper.sin(wave);
            part("Tail_2").rotateAngleX += swim * .48F * MathHelper.sin(wave - .8F);
            part("Tail_3").rotateAngleX += swim * .58F * MathHelper.sin(wave - 1.6F);
            part("FrontThighL").rotateAngleX += amount * .6F * MathHelper.sin(wave);
            part("FrontThighR").rotateAngleX -= amount * .6F * MathHelper.sin(wave);
            part("Body").rotationPointY += .5F * swim * MathHelper.sin(wave);
            if (!mob.isInWater()) {
                part("Body").rotationPointY = 20;
                part("Body").rotateAngleX = -.09F;
                part("FrontThighL").rotateAngleZ = -1.14F;
                part("FrontThighR").rotateAngleZ = 1.14F;
            }
            return;
        }
        float flight = mount.flightPose(age - mob.ticksExisted);
        float sit = mount.sitPose(age - mob.ticksExisted);
        float walk = (1 - flight) * (1 - sit) * amount * MathHelper.cos(stride * .63F);
        part("Body").rotationPointY += 4 * sit + flight * 1.4F * MathHelper.sin(age * .37F);
        part("Neck").rotateAngleX += .05F * MathHelper.sin(age * .09F);
        part("Tail1").rotateAngleY += .12F * MathHelper.sin(age * .11F);
        part("Head").rotateAngleX += .45F
            * MathHelper.sin(mob.getSwingProgress(age - mob.ticksExisted) * (float) Math.PI);
        for (int i = 0; i < 2; i++) {
            int sign = i == 0 ? 1 : -1;
            String side = i == 0 ? "L" : "R";
            AdvancedModelBox wing = part("Wing" + side);
            AdvancedModelBox elbow = part("Wing" + side + "2");
            wing.rotateAngleZ += flight * sign * (-.68F + .68F * MathHelper.sin(age * .37F));
            wing.rotateAngleY *= 1 - flight;
            elbow.rotateAngleX -= 1.89F * flight;
            elbow.rotateAngleZ += flight * sign * .46F * MathHelper.sin(age * .37F - .85F);
            part("Wing" + side + "3").rotateAngleX += flight * .52F;
            part("HindThigh" + side).rotateAngleX += sign * walk * .64F + flight * .9F - sit * .8F;
            part(i == 0 ? "BackLegR1_1" : "BackLegR1").rotateAngleX += -sign * walk * .62F + .68F * (flight + sit);
        }
    }

    private float strike(EntityLivingBase e, float partial) {
        return MathHelper.sin(e.getSwingProgress(partial) * (float) Math.PI);
    }

    private void wings(float age, float flight, float folded) {
        for (int i = 0; i < 2; i++) {
            String wing = i == 0 ? "WingL" : "WingR";
            int sign = i == 0 ? -1 : 1;
            part(wing).rotateAngleZ = sign * (folded + flight * (1.396F - folded + .57F * MathHelper.sin(age * .42F)));
            part(wing + "2").rotateAngleX = 1.483F - 1.832F * flight;
            part(wing + "2").rotateAngleZ = sign * (.17F + .38F * flight * MathHelper.sin(age * .42F - .8F));
            part(wing + "3").rotateAngleX = .122F + .4F * flight;
        }
    }

    void pixie(float age, boolean sitting, boolean holding) {
        float flap = sitting ? .05F : .6F * MathHelper.sin(age * 1.2F);
        part("Left_Wing").rotateAngleY += flap;
        part("Right_Wing").rotateAngleY -= flap;
        part("Left_Wing2").rotateAngleY += flap * .6F;
        part("Right_Wing2").rotateAngleY -= flap * .6F;
        part("Left_Leg").rotateAngleX += sitting ? -1.4F : .18F * MathHelper.sin(age * .19F);
        part("Right_Leg").rotateAngleX += sitting ? -1.4F : -.18F * MathHelper.sin(age * .19F);
        part("Body").rotationPointY += sitting ? 5 : .65F * MathHelper.cos(age * .13F);
        if (holding) {
            part("Left_Arm").rotateAngleX -= 1.2F;
            part("Right_Arm").rotateAngleX -= 1.2F;
        }
    }
}
