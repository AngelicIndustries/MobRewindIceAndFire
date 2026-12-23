package industries.angelic.mobrewindiceandfire.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.entity.Companion;
import industries.angelic.mobrewindiceandfire.entity.EntityAmphithere;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatrice;
import industries.angelic.mobrewindiceandfire.entity.EntityHippocampus;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianBird;
import industries.angelic.mobrewindiceandfire.entity.Mount;
import industries.angelic.mobrewindiceandfire.entity.Wingbeat;

public final class CreatureRenderer extends RenderLiving {

    private static final String[] COATS = { "black", "brown", "chestnut", "creamy", "dark_brown", "gray", "white",
        "dodo" };
    private static final String[] ARMOR = { "", "armor_iron", "armor_gold", "armor_diamond" };
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();
    private static final String[] SNAKES = { "blue", "green", "olive", "red", "yellow" };
    private final CompanionModel chick;
    private final net.minecraft.client.model.ModelBase adult;
    private final float scale;

    public CreatureRenderer(String model, int joints, float scale, float shadow) {
        super(new CompanionModel(model, joints), shadow);
        this.scale = scale;
        adult = mainModel;
        chick = model.equals("Cockatrice") ? new CompanionModel("CockatriceChick", 21) : null;
        setRenderPassModel(mainModel);
    }

    static ResourceLocation texture(String name) {
        return TEXTURES
            .computeIfAbsent(name, n -> new ResourceLocation(CommonProxy.ID, "textures/models/" + n + ".png"));
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        if (entity instanceof EntityStymphalianBird) return texture("stymphalianbird/stymphalian_bird");
        int v = ((Companion) entity).variant();
        boolean blink = entity.ticksExisted % 50 < 3;
        if (entity instanceof EntityAmphithere)
            return texture("amphithere/amphithere_" + SNAKES[v] + (blink ? "_blink" : ""));
        if (entity instanceof EntityCockatrice cock)
            return texture("cockatrice/cockatrice_" + v + (cock.isChild() ? "_chick" : ""));
        if (entity instanceof EntityPixie) return texture("pixie/pixie_" + v);
        if (entity instanceof EntityHippocampus)
            return texture("hippocampus/hippocampus_" + v + (blink ? "_blinking" : ""));
        return texture("hippogryph/" + COATS[v] + (blink ? "_blink" : ""));
    }

    @Override
    public void doRender(EntityLiving e, double x, double y, double z, float yaw, float partial) {
        if (chick != null) mainModel = e.isChild() ? chick : adult;
        super.doRender(e, x, y, z, yaw, partial);
        if (e instanceof EntityCockatrice cock && cock.gazeTarget() != -1
            && e.worldObj.getEntityByID(cock.gazeTarget()) instanceof EntityLivingBase target) {
            double dx = interpolatedX(target, partial) - interpolatedX(e, partial);
            double dz = interpolatedZ(target, partial) - interpolatedZ(e, partial);
            double dy = target.lastTickPosY + (target.posY - target.lastTickPosY) * partial
                + target.height * .5
                - target.yOffset
                - e.lastTickPosY
                - (e.posY - e.lastTickPosY) * partial
                - 1.35;
            GL11.glPushMatrix();
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
            try {
                GL11.glTranslated(x, y + 1.35, z);
                GL11.glRotated(Math.toDegrees(Math.atan2(dx, dz)), 0, 1, 0);
                GL11.glRotated(-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), 1, 0, 0);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                bindTexture(texture("cockatrice/beam"));
                double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double v = -((e.ticksExisted + partial) % 20) / 20.;
                Tessellator t = Tessellator.instance;
                GL11.glRotatef((e.ticksExisted + partial) * 6, 0, 0, 1);
                for (int i = 0; i < 2; i++) {
                    GL11.glRotatef(90, 0, 0, 1);
                    t.startDrawingQuads();
                    t.setBrightness(0xf000f0);
                    t.setColorRGBA(255, 222, 64, 210);
                    t.addVertexWithUV(-.16, 0, .6, 0, v);
                    t.addVertexWithUV(.16, 0, .6, .499, v);
                    t.addVertexWithUV(.16, 0, length, .499, v + length);
                    t.addVertexWithUV(-.16, 0, length, 0, v + length);
                    t.draw();
                }
            } finally {
                GL11.glPopAttrib();
                GL11.glPopMatrix();
            }
        }
    }

    private static double interpolatedX(Entity e, float p) {
        return e.lastTickPosX + (e.posX - e.lastTickPosX) * p;
    }

    private static double interpolatedZ(Entity e, float p) {
        return e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * p;
    }

    @Override
    protected void preRenderCallback(EntityLivingBase entity, float partial) {
        float size = entity.isChild() ? scale * .5F : scale;
        GL11.glTranslatef(0, -Wingbeat.lift(entity, partial), 0);
        GL11.glScalef(size, size, size);
    }

    @Override
    protected void renderEquippedItems(EntityLivingBase e, float partial) {
        if (!(e instanceof EntityPixie) || e.getHeldItem() == null) return;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(0, .76F, -.32F);
            GL11.glScalef(.36F, .36F, .36F);
            GL11.glRotatef(180, 0, 0, 1);
            renderManager.itemRenderer.renderItem(e, e.getHeldItem(), 0);
        } finally {
            GL11.glPopMatrix();
        }
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase e, int pass, float partial) {
        if (!(e instanceof Mount m)) return -1;
        String layer = null;
        if (pass == 0 && m.saddled()) layer = "saddle";
        if (pass == 1 && m.chested()) layer = "chest";
        if (pass == 2 && m.armor() != 0) layer = ARMOR[m.armor()];
        if (pass == 3 && m.saddled() && m.riddenByEntity != null) layer = "bridle";
        if (layer == null) return -1;
        bindTexture(texture((e instanceof EntityHippocampus ? "hippocampus/" : "hippogryph/") + layer));
        return 1;
    }
}
