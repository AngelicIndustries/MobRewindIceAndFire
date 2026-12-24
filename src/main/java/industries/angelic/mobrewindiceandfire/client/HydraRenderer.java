package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.entity.EntityHydra;

public final class HydraRenderer extends EyeRenderer {

    public HydraRenderer() {
        super(new Body(), 1.2F);
        setRenderPassModel(mainModel);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity mob) {
        return CreatureRenderer.texture("hydra/hydra_" + ((EntityHydra) mob).variant());
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase mob, int pass, float partial) {
        if (pass != 0) return -1;
        bindTexture(CreatureRenderer.texture("hydra/hydra_eyes"));
        return eyes(mob);
    }

    @Override
    protected void preRenderCallback(EntityLivingBase mob, float partial) {
        GL11.glScalef(1.75F, 1.75F, 1.75F);
    }

    private static final class Body extends CitadelRig {

        private final CitadelRig head = new CitadelRig("HydraHead", 14);

        Body() {
            super("HydraBody", 13);
        }

        @Override
        public void setupAnim(EntityLivingBase mob, float step, float amount, float age, float yaw, float pitch) {
            resetToDefaultPose();
            for (int i = 1; i <= 5; i++) {
                part("Tail" + i).rotateAngleY += MathHelper.sin(age * .075F - i * .75F) * .048F
                    + MathHelper.sin(step * .6F - i * .7F) * amount * .2F;
            }
        }

        @Override
        public void render(Entity entity, float step, float amount, float age, float yaw, float pitch, float scale) {
            super.render(entity, step, amount, age, yaw, pitch, scale);
            EntityHydra h = (EntityHydra) entity;
            for (int i = 0; i < h.heads(); i++) {
                head.resetToDefaultPose();
                head.part("Neck2").showModel = i != h.stump() && h.isEntityAlive();
                float bite = h.bite(i, age - h.ticksExisted);
                float spit = h.spitting(i) ? 1 : 0;
                float call = h.speech(i, age - h.ticksExisted);
                float phase = age * .075F + i * 2.1F;
                head.part("Neck1").rotateAngleX += .13F * bite + .035F * MathHelper.sin(phase);
                head.part("Neck2").rotateAngleX += .22F * bite - .1F * spit;
                head.part("Neck3").rotateAngleY += .07F * MathHelper.cos(phase);
                head.part("Neck4").rotateAngleX -= .18F * bite;
                head.part("Head1").rotateAngleY += MathHelper.clamp_float(yaw, -40, 40) * .012F - h.spread(i) * .013F;
                head.part("Head1").rotateAngleX += pitch * .012F - .14F * bite - .11F * spit;
                head.part("LowerJaw1").rotateAngleX += call * .436F + bite * .7F
                    + spit * .55F
                    + .05F * (1 + MathHelper.cos(phase));
                GL11.glPushMatrix();
                try {
                    GL11.glTranslatef(h.offset(i) * .15F, 19.1F * scale, -9.7F * scale);
                    GL11.glRotatef(h.spread(i), 0, 1, 0);
                    head.part("Neck1")
                        .render(scale);
                } finally {
                    GL11.glPopMatrix();
                }
            }
        }
    }
}
