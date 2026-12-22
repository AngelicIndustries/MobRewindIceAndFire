package industries.angelic.mobrewindiceandfire.client;

import java.util.Locale;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.entity.EntityDread;
import industries.angelic.mobrewindiceandfire.entity.EntityDreadHorse;
import industries.angelic.mobrewindiceandfire.entity.EntityDreadLich;
import industries.angelic.mobrewindiceandfire.entity.EntityDreadSkull;

public final class DreadRenderer extends RenderLiving {

    private final String texture;

    public static void register() {
        RenderingRegistry
            .registerEntityRenderingHandler(EntityDread.Thrall.class, new DreadRenderer(EntityDread.Kind.THRALL, 7));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityDread.Ghoul.class, new DreadRenderer(EntityDread.Kind.GHOUL, 9));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityDread.Beast.class, new DreadRenderer(EntityDread.Kind.BEAST, 28));
        RenderingRegistry.registerEntityRenderingHandler(
            EntityDread.Scuttler.class,
            new DreadRenderer(EntityDread.Kind.SCUTTLER, 33));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityDreadLich.class, new DreadRenderer(EntityDread.Kind.LICH, 13));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityDread.Knight.class, new DreadRenderer(EntityDread.Kind.KNIGHT, 13));
        RenderingRegistry.registerEntityRenderingHandler(EntityDreadHorse.class, new DreadRenderer());
        RenderingRegistry.registerEntityRenderingHandler(EntityDreadSkull.class, new Skull());
    }

    private DreadRenderer(EntityDread.Kind kind, int parts) {
        super(new UndeadModel(kind.model, parts), .5F);
        texture = "dread/dread_" + kind.model.toLowerCase(Locale.ROOT);
        setRenderPassModel(mainModel);
    }

    private DreadRenderer() {
        super(new Horse(), .75F);
        texture = "dread/dread_knight_horse";
        setRenderPassModel(mainModel);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity e) {
        if (!(e instanceof EntityDread mob)) return CreatureRenderer.texture(texture);
        String suffix = switch (mob.kind) {
            case LICH -> "_" + mob.variant();
            case BEAST, KNIGHT -> "_" + (1 + mob.variant());
            case GHOUL -> (mob.animation > 0 ? "_open_" : mob.ticksExisted % 40 < 5 ? "_mid_" : "_closed_")
                + (1 + mob.variant());
            default -> "";
        };
        return CreatureRenderer.texture(texture + suffix);
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase e, int pass, float partial) {
        if (pass != 0 || e.isInvisible()) return -1;
        bindTexture(CreatureRenderer.texture(texture + "_eyes"));
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GL11.glColor4f(1, 1, 1, 1);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        return 1;
    }

    @Override
    protected void preRenderCallback(EntityLivingBase e, float partial) {
        if (e instanceof EntityDread mob) {
            float size = mob.size();
            if (mob.kind == EntityDread.Kind.THRALL || mob.kind == EntityDread.Kind.LICH
                || mob.kind == EntityDread.Kind.KNIGHT) size *= .95F;
            GL11.glScalef(size, size, size);
        }
    }

    @Override
    protected void renderEquippedItems(EntityLivingBase e, float partial) {
        int light = e.getBrightnessForRender(partial);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 65535, light >> 16);
        ItemStack held = e.getHeldItem();
        if (held == null || !(mainModel instanceof UndeadModel model)
            || !(e instanceof EntityDread mob)
            || mob.kind == EntityDread.Kind.BEAST
            || mob.kind == EntityDread.Kind.SCUTTLER) return;
        GL11.glPushMatrix();
        try {
            model.part("body")
                .postRender(.0625F);
            model.part("armRight")
                .postRender(.0625F);
            GL11.glTranslatef(-.0625F, .4375F, .0625F);
            GL11.glTranslatef(0, .1875F, 0);
            GL11.glScalef(.625F, -.625F, .625F);
            GL11.glRotatef(-100, 1, 0, 0);
            GL11.glRotatef(45, 0, 1, 0);
            renderManager.itemRenderer.renderItem(e, held, 0);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static final class UndeadModel extends CitadelRig {

        UndeadModel(String name, int parts) {
            super("Dread" + name, parts);
        }

        @Override
        public void setupAnim(EntityLivingBase e, float stride, float amount, float age, float yaw, float pitch) {
            resetToDefaultPose();
            EntityDread mob = (EntityDread) e;
            float step = MathHelper.cos(stride * .68F) * amount;
            float frame = mob.animation == 0 ? 0 : 20 - mob.animation + age - mob.ticksExisted;
            float bite = MathHelper.sin(Math.min(1, frame / 12) * (float) Math.PI);
            if (mob.kind == EntityDread.Kind.BEAST) {
                faceTarget(yaw, pitch, 2, part("Neck1"), part("HeadBase"));
                part("Jaw").rotateAngleX += .7F * bite;
                part("Neck1").rotateAngleX += .3F * bite;
                part("LegL1").rotateAngleX += step;
                part("LegR1").rotateAngleX -= step;
                part("BackLegL1").rotateAngleX -= step;
                part("BackLegR1").rotateAngleX += step;
                part("Tail").rotateAngleY += .17F * MathHelper.sin(age * .12F);
                return;
            }
            if (mob.kind == EntityDread.Kind.SCUTTLER) {
                faceTarget(yaw, pitch, 2, part("HeadBase"));
                part("Neck1").rotateAngleX += .38F * bite;
                part("palpTopL1").rotateAngleY += bite * .48F;
                part("palpTopR1").rotateAngleY -= bite * .48F;
                part("Tail1").rotateAngleX += .08F * MathHelper.sin(age * .14F);
                for (int i = 1; i <= 3; i++) {
                    float angle = stride * .81F + i * 2.1F;
                    float reach = .54F * amount * MathHelper.cos(angle);
                    float lift = .42F * amount * MathHelper.sin(angle);
                    part("legTopR" + i).rotateAngleY += reach;
                    part("legTopR" + i + "_1").rotateAngleY += reach;
                    part("legTopR" + i).rotateAngleZ += Math.max(0, lift);
                    part("legTopR" + i + "_1").rotateAngleZ += Math.min(0, lift);
                }
                return;
            }
            faceTarget(yaw, pitch, 1.25F, part("head"));
            part("legLeft").rotateAngleX += isRiding ? -1.35F : step * 1.35F;
            part("legRight").rotateAngleX += isRiding ? -1.35F : -step * 1.35F;
            if (isRiding) {
                part("legLeft").rotateAngleY -= .35F;
                part("legRight").rotateAngleY += .35F;
            }
            float swing = MathHelper.sin(e.getSwingProgress(age - e.ticksExisted) * (float) Math.PI);
            part("armLeft").rotateAngleX -= step;
            part("armRight").rotateAngleX += step * .6F - .32F - 1.65F * swing;
            if (mob.kind == EntityDread.Kind.GHOUL) {
                part("armLeft").rotateAngleX -= .9F + MathHelper.sin(Math.min(1, frame / 10) * (float) Math.PI) * 1.1F;
                part("armRight").rotateAngleX -= .65F + MathHelper.sin(Math.max(0, frame - 10) * .314F) * 1.1F;
            }
            if (mob.kind == EntityDread.Kind.LICH) part("armLeft").rotateAngleX -= 1.8F * swing;
        }
    }

    // The Dread horse uses a 64x64 skin. Legacy ModelHorse expects a 128x128 layout.
    private static final class Horse extends ModelBase {

        private final ModelRenderer body, neck, tail;
        private final ModelRenderer[] legs = new ModelRenderer[4];

        Horse() {
            textureWidth = textureHeight = 64;
            body = box(0, 32, -5, -8, -17, 10, 10, 22);
            body.setRotationPoint(0, 11, 5);
            neck = box(0, 35, -2.05F, -6, -2, 4, 12, 7);
            neck.setRotationPoint(0, 4, -12);
            neck.addChild(box(0, 13, -3, -11, -2, 6, 5, 7));
            neck.addChild(box(0, 25, -2, -9, -7, 4, 5, 5));
            neck.addChild(box(56, 36, -1, -7, 5, 2, 16, 2));
            for (int i = 0; i < 2; i++) neck.addChild(box(19, 16, i == 0 ? -2.5F : 1.5F, -13, 3, 1, 3, 1));
            tail = box(42, 36, -1.5F, 0, 0, 3, 14, 4);
            tail.setRotationPoint(0, -5, 4);
            body.addChild(tail);
            for (int i = 0; i < 4; i++) {
                legs[i] = box(48, 21, -2, -1, -2, 4, 11, 4);
                legs[i].setRotationPoint(i % 2 == 0 ? -3 : 3, 14, i < 2 ? -10 : 8);
            }
        }

        private ModelRenderer box(int u, int v, float x, float y, float z, int w, int h, int d) {
            ModelRenderer b = new ModelRenderer(this, u, v);
            b.addBox(x, y, z, w, h, d);
            return b;
        }

        @Override
        public void render(Entity e, float stride, float amount, float age, float yaw, float pitch, float scale) {
            float step = .8F * amount * MathHelper.cos(stride * .65F);
            neck.rotateAngleX = .52F + pitch * .01F + .045F * MathHelper.sin(age * .13F);
            neck.rotateAngleY = MathHelper.clamp_float(yaw, -40, 40) * .01745F;
            tail.rotateAngleX = .52F + amount * .45F;
            tail.rotateAngleY = MathHelper.sin(age * .12F) * .16F;
            body.render(scale);
            neck.render(scale);
            for (int i = 0; i < 4; i++) {
                legs[i].rotateAngleX = i == 1 || i == 2 ? step : -step;
                legs[i].render(scale);
            }
        }
    }

    private static final class Skull extends Render {

        private final CitadelRig head = new CitadelRig("DreadLichSkull", 2);

        @Override
        protected ResourceLocation getEntityTexture(Entity e) {
            return CreatureRenderer.texture("dread/dread_lich_skull");
        }

        @Override
        public void doRender(Entity e, double x, double y, double z, float yaw, float partial) {
            GL11.glPushMatrix();
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            try {
                GL11.glTranslated(x, y - .18, z);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glScalef(-.75F, -.75F, .75F);
                bindEntityTexture(e);
                GL11.glRotatef(180 - e.rotationYaw, 0, 1, 0);
                GL11.glRotatef(-e.rotationPitch, 1, 0, 0);
                head.part("bipedHead")
                    .render(.0625F);
                head.part("bipedHeadwear")
                    .render(.0625F);
            } finally {
                GL11.glPopAttrib();
                GL11.glPopMatrix();
            }
        }
    }
}
