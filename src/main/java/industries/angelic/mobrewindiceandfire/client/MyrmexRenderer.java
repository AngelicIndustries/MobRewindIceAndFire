package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;

import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmexEgg;
import industries.angelic.mobrewindiceandfire.entity.Wingbeat;

public final class MyrmexRenderer extends RenderLiving {

    private final String skin;
    private final CitadelRig adult;
    private static final CitadelRig LARVA = new CompanionModel("MyrmexLarva", 10);
    private static final CitadelRig PUPA = new CompanionModel("MyrmexPupa", 32);

    private MyrmexRenderer(String name, int parts, float shadow) {
        super(name.equals("Egg") ? new CitadelRig("DragonEgg", 4) : new CompanionModel("Myrmex" + name, parts), shadow);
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
            GL11.glTranslatef(0, -Wingbeat.lift(m, partial), 0);
            GL11.glScalef(scale, scale, scale);
            // Workers carry larvae and pupae crosswise.
            if (m.ridingEntity != null && m.stage() < 2) GL11.glRotatef(90, 0, 1, 0);
        }
    }

    @Override
    protected void renderEquippedItems(EntityLivingBase e, float partial) {
        super.renderEquippedItems(e, partial);
        ItemStack stack = e instanceof EntityMyrmex.Worker m && m.stage() == 2 ? m.getHeldItem() : null;
        if (stack == null) return;
        GL11.glPushMatrix();
        // From the root down to the head, whatever joints the neck hangs on.
        for (AdvancedModelBox box : adult.chain("HeadBase")) {
            GL11.glTranslatef(box.rotationPointX / 16, box.rotationPointY / 16, box.rotationPointZ / 16);
            GL11.glRotatef((float) Math.toDegrees(box.rotateAngleZ), 0, 0, 1);
            GL11.glRotatef((float) Math.toDegrees(box.rotateAngleY), 0, 1, 0);
            GL11.glRotatef((float) Math.toDegrees(box.rotateAngleX), 1, 0, 0);
        }
        boolean block = stack.getItem() instanceof ItemBlock && RenderBlocks.renderItemIn3d(
            net.minecraft.block.Block.getBlockFromItem(stack.getItem())
                .getRenderType());
        GL11.glTranslatef(0, block ? .3F : .5F, block ? -1.15F : -1.3F);
        GL11.glRotatef(160, 1, 0, 0);
        GL11.glRotatef(180, 0, 1, 0);
        float size = block ? .5F : .6F;
        GL11.glScalef(size, size, size);
        // Flat items hang from their lower left corner.
        if (!block) GL11.glTranslatef(-.5F, -.4F, .03F);
        renderManager.itemRenderer.renderItem(e, stack, 0);
        GL11.glPopMatrix();
    }
}
