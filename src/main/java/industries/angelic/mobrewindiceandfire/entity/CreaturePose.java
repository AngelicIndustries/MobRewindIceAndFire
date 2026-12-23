package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

public final class CreaturePose extends JointTable {

    public CreaturePose(String name, int size) {
        super(name, size);
    }

    public void setupAnim(EntityLivingBase living, float stride, float amount, float age, float yaw, float pitch) {
        resetToDefaultPose();
        float partial = age - living.ticksExisted;
        if (living instanceof EntityDread) {
            dread(living, stride, amount, age, yaw, pitch);
            return;
        }
        if (living instanceof EntityTroll || living instanceof EntityTrollStatue) {
            troll(living, stride, amount, age, yaw, pitch);
            return;
        }
        if (living instanceof EntityMyrmex m) {
            myrmex(m, stride, amount, age, yaw, pitch);
            return;
        }
        if (living instanceof EntityStymphalianBird bird) {
            float flight = bird.flightPose(partial);
            wings(age, flight, .18F, bird.wings, partial);
            faceTarget(yaw, pitch, 2, part("HeadPivot"));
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
            wings(age, flight, 1.13F, snake.wings, partial);
            Joint body = part("BodyUpper");
            body.rotationPointY += 2.2F * ground;
            body.rotationPointZ += 10 * ground;
            part("Neck1").rotateAngleX -= .32F * ground;
            part("Neck2").rotateAngleX -= .36F * ground;
            part("Neck3").rotateAngleX += .36F * ground;
            part("Jaw").rotateAngleX += .7F * strike(snake, partial);
            if (snake.riddenByEntity == null) faceTarget(yaw, pitch, 2, part("Neck2"), part("Neck3"), part("Head"));
            for (int i = 0; i < 5; i++) {
                Joint section = part(i == 0 ? "BodyLower" : "Tail" + i);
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
            for (int i = 0; i < 2; i++) {
                float fold = mob.wings.fold(i, partial);
                String key = i == 0 ? "Left_Wing" : "Right_Wing";
                for (int n = 0; n < 2; n++) {
                    Joint wing = part(n == 0 ? key : key + "2");
                    wing.rotateAngleY *= 1 - fold;
                    wing.rotateAngleZ += fold * ((i == 0 ? -.16F : .16F) - wing.rotateAngleZ);
                    wing.rotateAngleX -= fold * .29F;
                }
            }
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
        part("Body").rotationPointY += 4 * sit;
        part("Neck").rotateAngleX += .05F * MathHelper.sin(age * .09F);
        part("Tail1").rotateAngleY += .12F * MathHelper.sin(age * .11F);
        part("Head").rotateAngleX += .45F * MathHelper.sin(swing(mob, partial) * (float) Math.PI);
        for (int i = 0; i < 2; i++) {
            int sign = i == 0 ? 1 : -1;
            String side = i == 0 ? "L" : "R";
            Joint wing = part("Wing" + side);
            Joint elbow = part("Wing" + side + "2");
            float tuck = mount.wings.fold(i, partial);
            float spread = flight * (1 - tuck);
            wing.rotateAngleY *= 1 - spread - .75F * tuck;
            wing.rotateAngleZ += sign * .56F * tuck;
            wing.rotateAngleZ += spread * sign
                * (-.68F + .68F * mount.wings.flap(i, partial, age * Wingbeat.HIPPOGRYPH, -1));
            elbow.rotateAngleX -= 1.89F * spread;
            elbow.rotateAngleZ += spread * sign
                * .46F
                * mount.wings.flap(i, partial, age * Wingbeat.HIPPOGRYPH - .85F, -1);
            part("Wing" + side + "3").rotateAngleX += spread * .52F;
            part("HindThigh" + side).rotateAngleX += sign * walk * .64F + flight * .9F - sit * .8F;
            part(i == 0 ? "BackLegR1_1" : "BackLegR1").rotateAngleX += -sign * walk * .62F + .68F * (flight + sit);
        }
    }

    private static float swing(EntityLivingBase mob, float partial) {
        float delta = mob.swingProgress - mob.prevSwingProgress;
        return mob.prevSwingProgress + partial * (delta < 0 ? delta + 1 : delta);
    }

    private float strike(EntityLivingBase e, float partial) {
        return MathHelper.sin(swing(e, partial) * (float) Math.PI);
    }

    private void wings(float age, float extended, float folded, WingSpace space, float partial) {
        for (int i = 0; i < 2; i++) {
            float tuck = space.fold(i, partial);
            float flight = extended * (1 - tuck);
            String wing = i == 0 ? "WingL" : "WingR";
            int sign = i == 0 ? -1 : 1;
            part(wing).rotateAngleZ = sign * (folded + tuck * (.18F - folded)
                + flight * (1.396F - folded + .57F * space.flap(i, partial, age * Wingbeat.FEATHERED, 1)));
            part(wing + "2").rotateAngleX = 1.483F - 1.832F * flight;
            part(wing + "2").rotateAngleZ = sign
                * (.17F + .38F * flight * space.flap(i, partial, age * Wingbeat.FEATHERED - .8F, 1));
            part(wing + "3").rotateAngleX = .122F + .4F * flight;
        }
    }

    public void pixie(float age, boolean sitting, boolean holding) {
        float flap = sitting ? .05F : .6F * MathHelper.sin(age * Wingbeat.PIXIE);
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

    private final String[] legs = { "legTopR1", "legTopR2", "legTopR3", "legTopR1_1", "legTopR2_1", "legTopR3_1" };

    private void myrmex(EntityMyrmex m, float stride, float amount, float age, float yaw, float pitch) {
        if (m.isChild()) {
            part("Body2").rotateAngleY += .07F * MathHelper.sin(age * .16F);
            part("Body3").rotateAngleY -= .1F * MathHelper.sin(age * .16F - .5F);
            return;
        }
        float attack = Math.max(0, MathHelper.sin(m.animation * (float) Math.PI / 14));
        if (m.hidden()) {
            part("Body2").rotationPointY += 7;
            part("Body1").rotateAngleX += .55F;
            part("Tail1").rotateAngleX -= .45F;
        } else {
            part("HeadBase").rotateAngleY += yaw * .009F;
            part("HeadBase").rotateAngleX += pitch * .012F;
            part("Body2").rotationPointY += .25F * MathHelper.sin(age * .08F);
            if (m.sting) part("Tail1").rotateAngleX += attack;
            else part("Neck1").rotateAngleX += attack * .45F;
            float spread = .05F * MathHelper.sin(age * .13F) + attack * .48F;
            part("MandibleL").rotateAngleY += spread;
            part("MandibleR").rotateAngleY -= spread;
        }
        for (int i = 0; i < legs.length; i++) {
            float step = stride * .73F + (i % 2 == 0 ? 0 : (float) Math.PI);
            float side = i < 3 ? 1 : -1;
            if (m.hidden() || m.flying()) part(legs[i]).rotateAngleZ -= side * .58F;
            else {
                part(legs[i]).rotateAngleY += side * amount * .53F * MathHelper.sin(step);
                part(legs[i]).rotateAngleZ += side * amount * .42F * Math.max(0, MathHelper.cos(step));
            }
        }
        if (m.flying() && m.wings != null) {
            float wave = .8F * MathHelper.sin(age * Wingbeat.MYRMEX);
            for (int i = 0; i < 2; i++) {
                float fold = m.wings.fold(i, age - m.ticksExisted);
                String key = i == 0 ? "wingL" : "wingR";
                for (int n = 0; n < 2; n++) {
                    Joint wing = part(n == 0 ? key : key + "2");
                    wing.rotateAngleZ += (i == 0 ? wave : -wave) * (1 - fold);
                    wing.rotateAngleY *= 1 - fold;
                    wing.rotateAngleX += fold * (.08F - wing.rotateAngleX);
                }
            }
        }
    }

    private void dread(EntityLivingBase e, float stride, float amount, float age, float yaw, float pitch) {

        boolean isRiding = e.ridingEntity != null && e.ridingEntity.shouldRiderSit();
        EntityDread mob = (EntityDread) e;
        float step = MathHelper.cos(stride * .68F) * amount;
        float frame = mob.animation == 0 ? 0 : 20 - mob.animation + age - mob.ticksExisted;
        float bite = MathHelper.sin(Math.min(1, frame / 12) * (float) Math.PI);
        if (mob.kind == EntityDread.Kind.BEAST) {
            faceTarget(yaw, pitch, 2, part("Neck1"), part("HeadBase"));
            part("Jaw").rotateAngleX += .7F * bite;
            part("Neck1").rotateAngleX += .3F * bite;
            part("LegL1").rotateAngleX += step;
            part("LegR1").rotateAngleX -= step;
            part("BackLegL1").rotateAngleX -= step;
            part("BackLegR1").rotateAngleX += step;
            part("Tail").rotateAngleY += .17F * MathHelper.sin(age * .12F);
            return;
        }
        if (mob.kind == EntityDread.Kind.SCUTTLER) {
            faceTarget(yaw, pitch, 2, part("HeadBase"));
            part("Neck1").rotateAngleX += .38F * bite;
            part("palpTopL1").rotateAngleY += bite * .48F;
            part("palpTopR1").rotateAngleY -= bite * .48F;
            part("Tail1").rotateAngleX += .08F * MathHelper.sin(age * .14F);
            for (int i = 1; i <= 3; i++) {
                float angle = stride * .81F + i * 2.1F;
                float reach = .54F * amount * MathHelper.cos(angle);
                float lift = .42F * amount * MathHelper.sin(angle);
                part("legTopR" + i).rotateAngleY += reach;
                part("legTopR" + i + "_1").rotateAngleY += reach;
                part("legTopR" + i).rotateAngleZ += Math.max(0, lift);
                part("legTopR" + i + "_1").rotateAngleZ += Math.min(0, lift);
            }
            return;
        }
        faceTarget(yaw, pitch, 1.25F, part("head"));
        part("legLeft").rotateAngleX += isRiding ? -1.35F : step * 1.35F;
        part("legRight").rotateAngleX += isRiding ? -1.35F : -step * 1.35F;
        if (isRiding) {
            part("legLeft").rotateAngleY -= .35F;
            part("legRight").rotateAngleY += .35F;
        }
        float swing = MathHelper.sin(swing(e, age - e.ticksExisted) * (float) Math.PI);
        part("armLeft").rotateAngleX -= step;
        part("armRight").rotateAngleX += step * .6F - .32F - 1.65F * swing;
        if (mob.kind == EntityDread.Kind.GHOUL) {
            part("armLeft").rotateAngleX -= .9F + MathHelper.sin(Math.min(1, frame / 10) * (float) Math.PI) * 1.1F;
            part("armRight").rotateAngleX -= .65F + MathHelper.sin(Math.max(0, frame - 10) * .314F) * 1.1F;
        }
        if (mob.kind == EntityDread.Kind.LICH) part("armLeft").rotateAngleX -= 1.8F * swing;
    }

    private void troll(EntityLivingBase e, float stride, float amount, float age, float yaw, float pitch) {

        if (!(e instanceof EntityTroll troll)) {
            part("upperBody").rotateAngleX += .32F;
            part("leftarm").rotateAngleX -= 1.65F;
            part("rightarm").rotateAngleX -= 1.8F;
            part("jaw").rotateAngleX += .48F;
            return;
        }
        faceTarget(yaw, pitch, 2, part("head"));
        float gait = amount * MathHelper.sin(stride * .42F);
        part("leftleg").rotateAngleX += gait;
        part("rightleg").rotateAngleX -= gait;
        part("leftarm").rotateAngleX -= gait * .7F;
        part("upperBody").rotateAngleY += gait * .18F;
        part("jaw").rotateAngleX += .07F * MathHelper.sin(age * .08F);
        if (troll.animation > 0) {
            float frame = 20 - troll.animation + age - e.ticksExisted;
            float raise = Math.min(1, frame / 7);
            float slam = MathHelper.clamp_float((frame - 7) / 3, 0, 1);
            float blend = Math.min(1, (20 - frame) / 8);
            part("rightarm").rotateAngleX += (-1.9F * raise + 1.7F * slam) * blend;
            part("rightarm2").rotateAngleX += 1.45F * slam * blend;
            if (troll.horizontal) part("upperBody").rotateAngleY += (-1.2F * raise + 2.4F * slam) * blend;
            else part("upperBody").rotateAngleX += (-.5F * raise + 1.15F * slam) * blend;
            part("jaw").rotateAngleX += .45F * blend;
        }
    }
}
