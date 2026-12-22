package industries.angelic.mobrewindiceandfire.client;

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

    public MonsterRenderer(boolean ghost) {
        super(ghost ? new GhostModel() : new TrollModel(), ghost ? 0 : .9F);
        setRenderPassModel(mainModel);
    }

    static ResourceLocation weapon(int index) {
        return CreatureRenderer.texture("troll/weapon/weapon_" + EntityTroll.WEAPONS[index]);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        if (entity instanceof EntityGhost ghost) return CreatureRenderer
            .texture(ghost.color() == -1 ? "ghost/haunted_shopping_list" : "ghost/ghost_" + COLORS[ghost.color()]);
        if (entity instanceof EntityTroll troll)
            return CreatureRenderer.texture("troll/troll_" + EntityTroll.TYPES[troll.variant()]);
        return CreatureRenderer
            .texture("troll/troll_" + EntityTroll.TYPES[((EntityTrollStatue) entity).variant()] + "_stone");
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase mob, int pass, float partial) {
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
            GL11.glColor4f(1, 1, 1, (.66F + .12F * MathHelper.sin(age * .12F)) * (1 - ghost.fade() / 100F));
            GL11.glTranslatef(0, -.2F + .08F * MathHelper.sin(age * .09F), 0);
            if (ghost.color() != -1) super.renderModel(e, stride, amount, age, yaw, pitch, scale);
            else {
                bindEntityTexture(e);
                GL11.glDisable(GL11.GL_CULL_FACE);
                Tessellator t = Tessellator.instance;
                t.startDrawingQuads();
                t.addVertexWithUV(-.5, 0, 0, 0, 0);
                t.addVertexWithUV(.5, 0, 0, 1, 0);
                t.addVertexWithUV(.5, 1, 0, 1, 1);
                t.addVertexWithUV(-.5, 1, 0, 0, 1);
                t.draw();
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static final class GhostModel extends CitadelRig {

        GhostModel() {
            super("Ghost", 14);
        }

        @Override
        public void setupAnim(EntityLivingBase e, float stride, float amount, float age, float yaw, float pitch) {
            resetToDefaultPose();
            faceTarget(yaw, pitch, 1.5F, part("head"));
            float swipe = MathHelper.sin(e.getSwingProgress(age - e.ticksExisted) * (float) Math.PI);
            part("armLeft").rotateAngleX += .13F * MathHelper.sin(age * .12F) + .6F * swipe;
            part("armRight").rotateAngleX += .13F * MathHelper.cos(age * .12F) + .6F * swipe;
            part("jaw").rotateAngleX += .14F * MathHelper.sin(age * .16F) + .4F * swipe;
            part("legLeft").rotateAngleX += .24F + .1F * MathHelper.sin(age * .13F);
            part("legRight").rotateAngleX += .24F + .1F * MathHelper.cos(age * .13F);
        }
    }

    private static final class TrollModel extends CitadelRig {

        TrollModel() {
            super("Troll", 33);
        }

        @Override
        public void setupAnim(EntityLivingBase e, float stride, float amount, float age, float yaw, float pitch) {
            resetToDefaultPose();
            part("log1").showModel = e instanceof EntityTroll;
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
}
