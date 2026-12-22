package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.github.alexthe666.citadel.client.model.TabulaModel;

import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.entity.EntityDragonRemains;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragonEgg;

public final class DragonRenderer extends EyeRenderer {

    private final String path;

    public static void register() {
        RenderingRegistry.registerEntityRenderingHandler(EntityDragonRemains.class, new RemainsRenderer());
        RenderingRegistry
            .registerEntityRenderingHandler(EntityIafDragon.FireDragon.class, new DragonRenderer(Element.FIRE));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityIafDragon.IceDragon.class, new DragonRenderer(Element.ICE));
        RenderingRegistry.registerEntityRenderingHandler(
            EntityIafDragon.LightningDragon.class,
            new DragonRenderer(Element.LIGHTNING));
        RenderingRegistry.registerEntityRenderingHandler(EntityIafDragonEgg.class, new Egg());
    }

    private DragonRenderer(Element type) {
        super(new Model(type.name + "dragon"), 1);
        path = type.name + "dragon/";
        setRenderPassModel(mainModel);
    }

    @Override
    protected void renderModel(EntityLivingBase mob, float stride, float amount, float age, float yaw, float pitch,
        float unit) {
        super.renderModel(mob, stride, amount, age, yaw, pitch, unit);
        if (mob.isInvisible()) return;
        for (int i = 4; i >= 1; i--) {
            net.minecraft.item.ItemStack stack = mob.getEquipmentInSlot(i);
            if (stack == null
                || !(stack.getItem() instanceof industries.angelic.mobrewindiceandfire.Dragonsteel.Barding plate))
                continue;
            bindTexture(CreatureRenderer.texture(path + plate.layer));
            mainModel.render(mob, stride, amount, age, yaw, pitch, unit);
        }
    }

    @Override
    public void doRender(net.minecraft.entity.EntityLiving dragon, double x, double y, double z, float yaw,
        float partial) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
        if (dragon.ridingEntity != null && dragon.ridingEntity == mc.renderViewEntity
            && mc.gameSettings.thirdPersonView == 0) return;
        super.doRender(dragon, x, y, z, yaw, partial);
    }

    private String skin(EntityIafDragon d) {
        return d.element.colors[d.variant()] + "_" + d.stage();
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity e) {
        EntityIafDragon d = (EntityIafDragon) e;
        return CreatureRenderer.texture(path + skin(d) + (d.asleep() || e.ticksExisted % 95 > 91 ? "_sleeping" : ""));
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase e, int pass, float partial) {
        EntityIafDragon d = (EntityIafDragon) e;
        if (pass == 0 && d.male() && d.stage() >= 3) {
            bindTexture(CreatureRenderer.texture(path + "male_" + d.element.colors[d.variant()]));
            return 1;
        }
        if (pass == 1 && !d.asleep() && d.deathTime == 0 && e.ticksExisted % 95 <= 91) {
            bindTexture(CreatureRenderer.texture(path + skin(d) + "_eyes"));
            return eyes(e);
        }
        return -1;
    }

    @Override
    protected void preRenderCallback(EntityLivingBase e, float partial) {
        float size = ((EntityIafDragon) e).renderScale();
        shadowSize = size;
        GL11.glScalef(size, size, size);
    }

    @Override
    protected float getDeathMaxRotation(EntityLivingBase e) {
        return 0;
    }

    private static final class Egg extends RenderLiving {

        Egg() {
            super(new CitadelRig("DragonEgg", 4), .25F);
        }

        @Override
        protected ResourceLocation getEntityTexture(Entity entity) {
            EntityIafDragonEgg egg = (EntityIafDragonEgg) entity;
            return CreatureRenderer.texture(egg.element().name + "dragon/egg_" + egg.element().colors[egg.type() % 4]);
        }
    }

    private static final class Model extends TabulaPoses {

        private final TabulaModel[] shoulder = poses("sitting_shoulder");
        private final TabulaModel[] swim;
        private final TabulaModel[] walk = poses("walk1", "walk2", "walk3", "walk4");
        private final TabulaModel[] fly = poses("flight1", "flight2", "flight3", "flight4", "flight5", "flight6");
        private final TabulaModel[] bite = poses("bite1", "bite2", "bite3");
        private final TabulaModel[] roar = poses("roar1", "roar2", "roar3");
        private final TabulaModel[] sleep = poses("sleeping"), sit = poses("sitting"),
            breath = poses("attack_stream_breath"), dead = poses("dead");

        Model(String type) {
            super(type + "/" + type + "_", "ground");
            swim = type.equals("icedragon") ? poses("swim1", "swim2", "swim3", "swim4") : null;
        }

        @Override
        public void setupAnim(Entity entity, float stride, float amount, float age, float yaw, float pitch) {
            EntityIafDragon dragon = (EntityIafDragon) entity;
            float partial = age - dragon.ticksExisted;
            resetToDefaultPose();
            float air = dragon.flightPose(partial), sitting = dragon.sitPose(partial), rest = dragon.sleeping(partial);
            blend(walk, Math.max(0, stride * .32F), Math.min(1, amount * 1.4F));
            blend(fly, age * 6 / 22F, air);
            if (swim != null) blend(swim, dragon.stroke(partial), dragon.swimPose(partial));
            blend(sit, 0, sitting);
            if (dragon.bite > 0) animate(bite, (15 - dragon.bite + partial) / 15);
            if (dragon.roarTicks() > 0) animate(roar, (40 - dragon.roarTicks() + partial) / 40);
            if (dragon.breathing()) blend(breath, 0, 1);
            blend(sleep, 0, rest);
            if (dragon.ridingEntity instanceof net.minecraft.entity.player.EntityPlayer) blend(shoulder, 0, 1);
            blend(dead, 0, Math.min(1, dragon.deathTime * .1F));
            float turn = MathHelper.clamp_float(yaw, -45, 45) * .004F * (1 - rest);
            for (int i = 1; i <= 3; i++) {
                getCube("Neck" + i).rotateAngleY += turn;
                getCube("Neck" + i).rotateAngleX += MathHelper.clamp_float(pitch, -35, 35) * .003F * (1 - rest);
            }
            getCube("BodyUpper").rotationPointY += MathHelper.sin(age * .09F) * .14F;
            getCube("Tail1").rotateAngleY += .05F * MathHelper.sin(age * .057F) * (1 - rest);
        }

        private void animate(TabulaModel[] frames, float t) {
            blend(frames, MathHelper.clamp_float(t * 3 - .5F, 0, 2), Math.min(1, Math.min(t, 1 - t) * 5));
        }
    }
}
