package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.TabulaModel;

import industries.angelic.mobrewindiceandfire.entity.EntitySeaSerpent;

public final class SerpentRenderer extends RenderLiving {

    public SerpentRenderer() {
        super(new Model(), 1);
        setRenderPassModel(mainModel);
    }

    private static String blink(Entity e) {
        return e.ticksExisted % 50 >= 45 ? "_blink" : "";
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity e) {
        int color = ((EntitySeaSerpent) e).variant();
        String skin = color == 2 ? "darkblue" : EntitySeaSerpent.COLORS[color];
        return CreatureRenderer.texture("seaserpent/seaserpent_" + skin + blink(e));
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase e, int pass, float partial) {
        if (pass != 0 || !((EntitySeaSerpent) e).ancient()) return -1;
        bindTexture(CreatureRenderer.texture("seaserpent/ancient_overlay" + blink(e)));
        return 1;
    }

    @Override
    protected void preRenderCallback(EntityLivingBase mob, float partial) {
        EntitySeaSerpent s = (EntitySeaSerpent) mob;
        shadowSize = s.scale() * .5F;
        GL11.glScalef(s.scale(), s.scale(), s.scale());
        GL11.glTranslatef(0, -.25F, 0);
        GL11.glRotatef(s.prevRotationPitch + partial * (s.rotationPitch - s.prevRotationPitch), 1, 0, 0);
        GL11.glTranslatef(0, .25F, 0);
    }

    @Override
    protected float getDeathMaxRotation(EntityLivingBase mob) {
        return 0;
    }

    private static final class Model extends TabulaPoses {

        private final TabulaModel[] swim = poses("swim1", "swim3", "swim4", "swim6");
        private final TabulaModel[] bite = poses("bite1", "bite2", "bite3");
        private final TabulaModel[] roar = poses("roar1", "roar2", "roar3");
        private final TabulaModel[] jump = poses("jumping1", "jumping2");
        private final TabulaModel[] dead = poses("dead");

        Model() {
            super("seaserpent/seaserpent_", "base");
        }

        @Override
        public void setupAnim(Entity entity, float stride, float amount, float age, float yaw, float pitch) {
            EntitySeaSerpent s = (EntitySeaSerpent) entity;
            float partial = age - s.ticksExisted;
            resetToDefaultPose();
            float weight = s.prevSwim + partial * (s.swim - s.prevSwim);
            blend(swim, s.prevCycle + partial * (s.cycle - s.prevCycle), weight);
            if (s.breaching()) blend(jump, Math.min(1, Math.max(0, .5F + pitch / 90F)), .45F);
            if (s.biteTicks() > 0) action(bite, 15 - s.biteTicks() + partial, 15);
            if (s.roarTicks() > 0) action(roar, 40 - s.roarTicks() + partial, 40);
            if (s.breathing()) getCube("Jaw").rotateAngleX += .45F;
            blend(dead, 0, Math.min(1, s.deathTime * .1F));
            AdvancedModelBox root = getCube("BodyUpper");
            root.rotationPointY += 9;
            root.rotateAngleY = 0;
            float[] bends = s.bends(partial);
            float yawDrift = getCube("BodyLower").rotateAngleY;
            for (int i = 0; i < 6; i++) {
                AdvancedModelBox bone = getCube("Tail" + (i + 1));
                float wiggle = bone.rotateAngleY * .45F;
                bone.rotateAngleY = (float) Math.toRadians(bends[i * 2]) + wiggle - yawDrift;
                yawDrift = wiggle;
                bone.rotateAngleX += (float) Math.toRadians(bends[2 * i + 1]);
            }
        }

        private void action(TabulaModel[] poses, float elapsed, float time) {
            float t = elapsed / time;
            blend(poses, Math.min(2, Math.max(0, 3 * t - .5F)), Math.min(1, Math.min(t, 1 - t) * 6));
        }
    }
}
