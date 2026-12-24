package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderLivingEvent;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.mobrewindiceandfire.Frozen;

/** The ice around a frozen creature, with more cracks the sooner it thaws. */
public final class FrozenShell {

    private static final ResourceLocation ICE = new ResourceLocation("textures/blocks/ice.png");
    // 1.7.10 has no frosted ice, so cracks come from the mining animation.
    private static final ResourceLocation[] CRACKS = { new ResourceLocation("textures/blocks/destroy_stage_8.png"),
        new ResourceLocation("textures/blocks/destroy_stage_5.png"),
        new ResourceLocation("textures/blocks/destroy_stage_2.png") };

    @SubscribeEvent
    @SuppressWarnings("rawtypes")
    public void draw(RenderLivingEvent.Post event) {
        EntityLivingBase e = event.entity;
        int ticks = e.worldObj == null || !e.worldObj.isRemote ? 0 : Frozen.ticks(e);
        if (ticks <= 0) return;
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glTranslated(event.x, event.y, event.z);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            box(ICE, e, 0);
            if (ticks < 100) box(CRACKS[ticks < 20 ? 0 : ticks < 50 ? 1 : 2], e, .002);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private static void box(ResourceLocation texture, EntityLivingBase e, double grow) {
        Minecraft.getMinecraft().renderEngine.bindTexture(texture);
        double w = e.width / 2 + .125 + grow, h = e.height + .325 + grow, u = w * 2 * .425, v = h * .425;
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        for (int side = 0; side < 4; side++) {
            int c = side == 0 ? 1 : side == 2 ? -1 : 0, s = side == 1 ? 1 : side == 3 ? -1 : 0;
            t.addVertexWithUV(w * c + w * s, 0, w * s - w * c, -u, v);
            t.addVertexWithUV(w * c + w * s, h, w * s - w * c, -u, -v);
            t.addVertexWithUV(w * c - w * s, h, w * s + w * c, u, -v);
            t.addVertexWithUV(w * c - w * s, 0, w * s + w * c, u, v);
        }
        t.addVertexWithUV(w, h, w, -u, -u);
        t.addVertexWithUV(w, h, -w, u, -u);
        t.addVertexWithUV(-w, h, -w, u, u);
        t.addVertexWithUV(-w, h, w, -u, u);
        t.addVertexWithUV(-w, 0, w, -u, -u);
        t.addVertexWithUV(-w, 0, -w, u, -u);
        t.addVertexWithUV(w, 0, -w, u, u);
        t.addVertexWithUV(w, 0, w, -u, u);
        t.draw();
    }
}
