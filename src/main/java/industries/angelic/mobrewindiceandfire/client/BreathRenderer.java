package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.CommonProxy;

public final class BreathRenderer extends Render {

    private final ResourceLocation texture;

    public BreathRenderer(String name) {
        texture = new ResourceLocation(CommonProxy.ID, "textures/particles/" + name + ".png");
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return texture;
    }

    @Override
    public void doRender(Entity e, double x, double y, double z, float yaw, float partial) {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glTranslated(x, y, z);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            bindEntityTexture(e);
            GL11.glRotatef(180 - renderManager.playerViewY, 0, 1, 0);
            GL11.glRotatef(-renderManager.playerViewX, 1, 0, 0);
            GL11.glRotatef(13 * (e.ticksExisted + partial), 0, 0, 1);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            t.addVertexWithUV(-.26, -.26, 0, 0, 1);
            t.addVertexWithUV(.26, -.26, 0, 1, 1);
            t.addVertexWithUV(.26, .26, 0, 1, 0);
            t.addVertexWithUV(-.26, .26, 0, 0, 0);
            t.draw();
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }
}
