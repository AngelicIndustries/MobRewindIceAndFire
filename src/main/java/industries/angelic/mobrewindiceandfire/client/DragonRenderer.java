package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.entity.EntityDragonRemains;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragonEgg;
import industries.angelic.mobrewindiceandfire.entity.Wingbeat;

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
        super(new TabulaPoses(type.name + "dragon"), 1);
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
        GL11.glTranslatef(0, -Wingbeat.lift(e, partial), 0);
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
}
