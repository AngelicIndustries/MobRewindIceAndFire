package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmexEgg;

public final class MyrmexRenderer extends RenderLiving {

    private final String skin;
    private final CitadelRig adult;
    private static final CitadelRig LARVA = new Model("Larva", 10);
    private static final CitadelRig PUPA = new Model("Pupa", 32);

    private MyrmexRenderer(String name, int parts, float shadow) {
        super(name.equals("Egg") ? new CitadelRig("DragonEgg", 4) : new Model(name, parts), shadow);
        adult = (CitadelRig) mainModel;
        skin = name.toLowerCase(java.util.Locale.ROOT);
    }

    public static void register() {
        RenderingRegistry
            .registerEntityRenderingHandler(EntityMyrmex.Worker.class, new MyrmexRenderer("Worker", 32, .5F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityMyrmex.Soldier.class, new MyrmexRenderer("Soldier", 32, .6F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityMyrmex.Sentinel.class, new MyrmexRenderer("Sentinel", 37, .65F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityMyrmex.Queen.class, new MyrmexRenderer("Queen", 36, 1.5F));
        MyrmexRenderer royal = new MyrmexRenderer("Royal", 37, .7F);
        RenderingRegistry.registerEntityRenderingHandler(EntityMyrmex.Royal.class, royal);
        RenderingRegistry.registerEntityRenderingHandler(EntityMyrmex.Swarmer.class, royal);
        RenderingRegistry.registerEntityRenderingHandler(EntityMyrmexEgg.class, new MyrmexRenderer("Egg", 4, .25F));
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity e) {
        boolean jungle;
        String type = skin;
        if (e instanceof EntityMyrmexEgg egg) jungle = egg.jungle();
        else {
            EntityMyrmex m = (EntityMyrmex) e;
            jungle = m.jungle();
            if (m.stage() == 0) type = "larva";
            else if (m.stage() == 1) type = "pupa";
            else if (m.hidden()) type += "_hidden";
        }
        return CreatureRenderer.texture("myrmex/myrmex_" + (jungle ? "jungle_" : "desert_") + type);
    }

    @Override
    protected void preRenderCallback(EntityLivingBase e, float partial) {
        if (e instanceof EntityMyrmex m) {
            mainModel = m.stage() == 0 ? LARVA : m.stage() == 1 ? PUPA : adult;
            float scale = m.caste.scale * (m.stage() == 0 ? .5F : m.stage() == 1 ? 2F / 3 : 1);
            shadowSize = m.width * .5F;
            GL11.glScalef(scale, scale, scale);
        }
    }

    private static final class Model extends CitadelRig {

        private final String[] legs = { "legTopR1", "legTopR2", "legTopR3", "legTopR1_1", "legTopR2_1", "legTopR3_1" };

        Model(String name, int size) {
            super("Myrmex" + name, size);
        }

        @Override
        public void setupAnim(EntityLivingBase entity, float stride, float amount, float age, float yaw, float pitch) {
            resetToDefaultPose();
            EntityMyrmex m = (EntityMyrmex) entity;
            if (m.isChild()) {
                part("Body2").rotateAngleY += .07F * MathHelper.sin(age * .16F);
                part("Body3").rotateAngleY -= .1F * MathHelper.sin(age * .16F - .5F);
                return;
            }
            float attack = Math.max(0, MathHelper.sin(m.animation * (float) Math.PI / 14));
            if (m.hidden()) {
                part("Body2").rotationPointY += 7;
                part("Body1").rotateAngleX += .55F;
                part("Tail1").rotateAngleX -= .45F;
            } else {
                part("HeadBase").rotateAngleY += yaw * .009F;
                part("HeadBase").rotateAngleX += pitch * .012F;
                part("Body2").rotationPointY += .25F * MathHelper.sin(age * .08F);
                if (m.sting) part("Tail1").rotateAngleX += attack;
                else part("Neck1").rotateAngleX += attack * .45F;
                float spread = .05F * MathHelper.sin(age * .13F) + attack * .48F;
                part("MandibleL").rotateAngleY += spread;
                part("MandibleR").rotateAngleY -= spread;
            }
            for (int i = 0; i < legs.length; i++) {
                float step = stride * .73F + (i % 2 == 0 ? 0 : (float) Math.PI);
                float side = i < 3 ? 1 : -1;
                if (m.hidden() || m.flying()) part(legs[i]).rotateAngleZ -= side * .58F;
                else {
                    part(legs[i]).rotateAngleY += side * amount * .53F * MathHelper.sin(step);
                    part(legs[i]).rotateAngleZ += side * amount * .42F * Math.max(0, MathHelper.cos(step));
                }
            }
            if (m.flying()) {
                float wave = .8F * MathHelper.sin(age * 1.25F);
                part("wingL").rotateAngleZ += wave;
                part("wingL2").rotateAngleZ += wave;
                part("wingR").rotateAngleZ -= wave;
                part("wingR2").rotateAngleZ -= wave;
            }
        }
    }
}
