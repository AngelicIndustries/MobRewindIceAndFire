package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import industries.angelic.mobrewindiceandfire.entity.EntityDragonRemains;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

public final class RemainsRenderer extends Render {

    private final TabulaPoses[] models = new TabulaPoses[3];

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        EntityDragonRemains body = (EntityDragonRemains) entity;
        Element e = body.element();
        String name = body.skeleton() ? e.name + "_skeleton_" + body.stage()
            : e.colors[body.color() % 4] + "_" + body.stage() + "_sleeping";
        return CreatureRenderer.texture(e.name + "dragon/" + name);
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partial) {
        EntityDragonRemains body = (EntityDragonRemains) entity;
        Element e = body.element();
        int i = e.ordinal();
        if (models[i] == null) models[i] = new TabulaPoses(e.name + "dragon");
        float scale = body.scale();
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glTranslated(x, y, z);
            GL11.glRotatef(180 - yaw, 0, 1, 0);
            GL11.glScalef(-scale, -scale, scale);
            GL11.glTranslatef(0, -1.5F, 0);
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glDisable(GL11.GL_CULL_FACE);
            bindEntityTexture(entity);
            models[i].render(entity, 0, 0, 0, 0, 0, 1 / 16F);
            if (body.male() && !body.skeleton()) {
                // As the living one: the same shape again, drawn over itself.
                bindTexture(CreatureRenderer.texture(e.name + "dragon/male_" + e.colors[body.color() % 4]));
                GL11.glDepthFunc(GL11.GL_LEQUAL);
                models[i].render(entity, 0, 0, 0, 0, 0, 1 / 16F);
            }
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }
}
