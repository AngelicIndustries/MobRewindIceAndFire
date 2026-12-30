package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.entity.EntityGhost;
import industries.angelic.mobrewindiceandfire.entity.EntityTroll;
import industries.angelic.mobrewindiceandfire.entity.EntityTrollStatue;

public final class MonsterRenderer extends EyeRenderer {

    private static final String[] COLORS = { "white", "blue", "green" };

    private static final ResourceLocation[] CRACKS = new ResourceLocation[10];
    static {
        for (int i = 0; i < 10; i++) CRACKS[i] = new ResourceLocation("textures/blocks/destroy_stage_" + i + ".png");
    }

    public MonsterRenderer(boolean ghost) {
        super(ghost ? new CompanionModel("Ghost", 14) : new CompanionModel("Troll", 33), ghost ? 0 : .9F);
    }

    static ResourceLocation skin(EntityGhost ghost) {
        return CreatureRenderer
            .texture(ghost.color() == -1 ? "ghost/haunted_shopping_list" : "ghost/ghost_" + COLORS[ghost.color()]);
    }

    static ResourceLocation weapon(int index) {
        return CreatureRenderer.texture("troll/weapon/weapon_" + EntityTroll.WEAPONS[index]);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        if (entity instanceof EntityGhost ghost) return skin(ghost);
        if (entity instanceof EntityTroll troll)
            return CreatureRenderer.texture("troll/troll_" + EntityTroll.TYPES[troll.variant()]);
        return CreatureRenderer
            .texture("troll/troll_" + EntityTroll.TYPES[((EntityTrollStatue) entity).variant()] + "_stone");
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase mob, int pass, float partial) {
        if (pass == 0) setRenderPassModel(mainModel);
        if (mob instanceof EntityTrollStatue statue) {
            if (pass == 1) {
                GL11.glDisable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            }
            if (pass != 0 || statue.cracks() == 0) return -1;
            bindTexture(CRACKS[Math.min(statue.cracks(), CRACKS.length) - 1]);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_DST_COLOR, GL11.GL_SRC_COLOR);
            return 1;
        }
        if (!(mob instanceof EntityTroll troll) || pass > 1) return -1;
        bindTexture(
            pass == 0 ? weapon(troll.weapon())
                : CreatureRenderer.texture("troll/troll_" + EntityTroll.TYPES[troll.variant()] + "_eyes"));
        return pass == 1 ? eyes(mob) : 1;
    }

    @Override
    protected void renderModel(EntityLivingBase e, float stride, float amount, float age, float yaw, float pitch,
        float scale) {
        if (!(e instanceof EntityGhost ghost)) {
            super.renderModel(e, stride, amount, age, yaw, pitch, scale);
            return;
        }
        if (ghost.isInvisible()) return;
        GL11.glPushAttrib(
            GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_LIGHTING);
            float pulse = MathHelper.clamp_float(MathHelper.sin(age * .1F) * .5F + .6F, 0, 1);
            GL11.glColor4f(1, 1, 1, ghost.fade() > 0 ? 1.01F - ghost.fade() / 100F : pulse);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            if (ghost.color() != -1) super.renderModel(e, stride, amount, age, yaw, pitch, scale);
            else {
                // Each half of the texture is one side of the paper.
                bindEntityTexture(e);
                GL11.glTranslatef(0, .8F + MathHelper.sin(age * .15F) * .1F, 0);
                GL11.glScalef(.6F, .6F, .6F);
                GL11.glEnable(GL11.GL_CULL_FACE);
                Tessellator t = Tessellator.instance;
                for (int side = 0; side < 2; side++) {
                    GL11.glRotatef(180, 0, 1, 0);
                    double edge = side == 0 ? 1 : 0;
                    t.startDrawingQuads();
                    t.addVertexWithUV(-1, 2, 0, edge, 1);
                    t.addVertexWithUV(1, 2, 0, .5, 1);
                    t.addVertexWithUV(1, -2, 0, .5, 0);
                    t.addVertexWithUV(-1, -2, 0, edge, 0);
                    t.draw();
                }
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }
}
