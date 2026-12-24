package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Draws a thrown feather with the shape of an arrow. */
public final class FeatherRenderer extends Render {

    @Override
    protected ResourceLocation getEntityTexture(Entity e) {
        return CreatureRenderer.texture("stymphalianbird/feather");
    }

    @Override
    public void doRender(Entity e, double x, double y, double z, float yaw, float partial) {
        bindEntityTexture(e);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        GL11.glRotatef(e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * partial - 90, 0, 1, 0);
        GL11.glRotatef(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * partial, 0, 0, 1);
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        GL11.glRotatef(45, 1, 0, 0);
        GL11.glScalef(.05625F, .05625F, .05625F);
        GL11.glTranslatef(-4, 0, 0);
        double u = .15625, top = .15625, end = .3125;
        for (int side = -1; side <= 1; side += 2) {
            GL11.glNormal3f(.05625F * side, 0, 0);
            quad(-7, -2 * side, -2, -7, -2 * side, 2, -7, 2 * side, 2, -7, 2 * side, -2, 0, u, top, end);
        }
        for (int i = 0; i < 4; i++) {
            GL11.glRotatef(90, 1, 0, 0);
            GL11.glNormal3f(0, 0, .05625F);
            quad(-8, -2, 0, 8, -2, 0, 8, 2, 0, -8, 2, 0, 0, .5, 0, .15625);
        }
        GL11.glDisable(GL12.GL_RESCALE_NORMAL);
        GL11.glPopMatrix();
    }

    private static void quad(double ax, double ay, double az, double bx, double by, double bz, double cx, double cy,
        double cz, double dx, double dy, double dz, double u0, double u1, double v0, double v1) {
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.addVertexWithUV(ax, ay, az, u0, v0);
        t.addVertexWithUV(bx, by, bz, u1, v0);
        t.addVertexWithUV(cx, cy, cz, u1, v1);
        t.addVertexWithUV(dx, dy, dz, u0, v1);
        t.draw();
    }
}
