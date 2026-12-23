package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.entity.EntitySeaSerpent;

public final class SerpentRenderer extends RenderLiving {

    public SerpentRenderer() {
        super(new TabulaPoses("seaserpent"), 1);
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
}
