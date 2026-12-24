package industries.angelic.mobrewindiceandfire.client;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.mobrewindiceandfire.CockatriceScepter;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Dragonsteel;
import industries.angelic.mobrewindiceandfire.Gear;
import industries.angelic.mobrewindiceandfire.GearTools;
import industries.angelic.mobrewindiceandfire.Levitation;
import industries.angelic.mobrewindiceandfire.SkullItem;
import industries.angelic.mobrewindiceandfire.Swing;
import industries.angelic.mobrewindiceandfire.entity.EntityGearArrow;
import industries.angelic.mobrewindiceandfire.entity.EntityGhostSword;
import industries.angelic.mobrewindiceandfire.entity.EntityPixieCharge;
import industries.angelic.mobrewindiceandfire.entity.EntityPlacedSkull;
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianFeather;
import industries.angelic.mobrewindiceandfire.entity.EntityTideTrident;

/** Everything about the gear that only a client needs. */
public final class GearView {

    private GearView() {}

    public static void register() {
        Flying flying = new Flying();
        RenderingRegistry.registerEntityRenderingHandler(EntityGearArrow.class, flying);
        RenderingRegistry.registerEntityRenderingHandler(EntityStymphalianFeather.class, flying);
        RenderingRegistry.registerEntityRenderingHandler(EntityTideTrident.class, flying);
        RenderingRegistry.registerEntityRenderingHandler(EntityGhostSword.class, flying);
        // A charge is all particles.
        RenderingRegistry.registerEntityRenderingHandler(EntityPixieCharge.class, flying);
        RenderingRegistry.registerEntityRenderingHandler(EntityPlacedSkull.class, new Skulls());
        MinecraftForgeClient.registerItemRenderer(Gear.trident, new TridentItem());
        GearView view = new GearView();
        MinecraftForge.EVENT_BUS.register(view);
        FMLCommonHandler.instance()
            .bus()
            .register(view);
        if (Content.creativeTabs) tabs();
    }

    /** Moves everything of ours that is in some tab to one of two of its own. */
    private static void tabs() {
        CreativeTabs items = new CreativeTabs(CommonProxy.ID + ".items") {

            @Override
            public Item getTabIconItem() {
                return DragonItems.skull[0];
            }
        };
        CreativeTabs blocks = new CreativeTabs(CommonProxy.ID + ".blocks") {

            @Override
            public Item getTabIconItem() {
                return Item.getItemFromBlock(Dragonsteel.scales[0]);
            }
        };
        for (Object o : Item.itemRegistry) {
            Item item = (Item) o;
            if (item.getCreativeTab() == null || !Item.itemRegistry.getNameForObject(item)
                .startsWith(CommonProxy.ID + ":")) continue;
            if (item instanceof ItemBlock block) block.field_150939_a.setCreativeTab(blocks);
            else item.setCreativeTab(items);
        }
    }

    /** A Phantasmal Blade swung at nothing sends out its double. Only a client knows that nothing was hit. */
    public static void swing(EntityLivingBase holder) {
        Minecraft mc = Minecraft.getMinecraft();
        if (holder == mc.thePlayer && (mc.objectMouseOver == null
            || mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.MISS)) Swing.send();
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !Minecraft.getMinecraft()
            .isGamePaused()) Levitation.Handler.rise(Minecraft.getMinecraft().thePlayer);
    }

    /** Adds the lines a language file has for an item, right under its name. */
    @SubscribeEvent
    public void describe(ItemTooltipEvent event) {
        Item item = event.itemStack.getItem();
        String key = item.getUnlocalizedName();
        if (!key.startsWith("item." + CommonProxy.ID + ".")) return;
        int at = Math.min(1, event.toolTip.size());
        for (int i = 0; StatCollector.canTranslate(key + ".desc_" + i); i++) event.toolTip.add(
            at++,
            "\u00a77" + StatCollector.translateToLocal(key + ".desc_" + i)
                .replace('&', '\u00a7'));
        if (item instanceof GearTools.Perked tool) {
            java.util.List<String> lines = new java.util.ArrayList<>();
            tool.perk()
                .describe(lines);
            event.toolTip.addAll(at, lines);
        }
    }

    @SubscribeEvent
    public void beams(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        for (Object o : mc.theWorld.playerEntities) {
            EntityPlayer p = (EntityPlayer) o;
            Set<EntityLivingBase> targets = CockatriceScepter.targets(p);
            if (targets.isEmpty()) continue;
            float partial = event.partialTicks;
            double x = lerp(p.lastTickPosX, p.posX, partial), z = lerp(p.lastTickPosZ, p.posZ, partial);
            // The holder's own height is that of the eyes, and only on its own client.
            double y = lerp(p.lastTickPosY, p.posY, partial) - p.yOffset + p.height * .7;
            // From the hand, which the first person sees low and to the right.
            double yaw = Math.toRadians(p.rotationYaw);
            x -= Math.cos(yaw) * .35;
            z -= Math.sin(yaw) * .35;
            for (EntityLivingBase target : targets) {
                double height = lerp(target.lastTickPosY, target.posY, partial) - target.yOffset + target.height * .5;
                GL11.glPushMatrix();
                GL11.glTranslated(
                    x - RenderManager.renderPosX,
                    y - RenderManager.renderPosY,
                    z - RenderManager.renderPosZ);
                CreatureRenderer.beam(
                    p.ticksExisted + partial,
                    lerp(target.lastTickPosX, target.posX, partial) - x,
                    height - y,
                    lerp(target.lastTickPosZ, target.posZ, partial) - z);
                GL11.glPopMatrix();
                if (!mc.isGamePaused() && p.getRNG()
                    .nextInt(4) == 0) mc.theWorld.spawnParticle(
                        "mobSpell",
                        target.posX + (p.getRNG()
                            .nextDouble() - .5) * target.width,
                        target.boundingBox.minY + p.getRNG()
                            .nextDouble() * target.height,
                        target.posZ + (p.getRNG()
                            .nextDouble() - .5) * target.width,
                        0,
                        0,
                        0);
            }
        }
    }

    private static double lerp(double from, double to, float partial) {
        return from + (to - from) * partial;
    }

    private static final class Models {

        static final CitadelRig TRIDENT = new CitadelRig("TideTrident", 8);
    }

    private static void trident(ItemStack stack, float age) {
        Minecraft mc = Minecraft.getMinecraft();
        AdvancedModelBox shaft = Models.TRIDENT.part("shaft");
        mc.getTextureManager()
            .bindTexture(CreatureRenderer.texture("misc/tide_trident"));
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        GL11.glDisable(GL11.GL_CULL_FACE);
        shaft.render(.0625F);
        if (stack != null && stack.isItemEnchanted()) glint(shaft, age);
        GL11.glPopAttrib();
    }

    private static void glint(AdvancedModelBox model, float age) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(new ResourceLocation("textures/misc/enchanted_item_glint.png"));
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDepthFunc(GL11.GL_EQUAL);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glBlendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);
        GL11.glColor4f(.38F, .19F, .61F, 1);
        for (int i = 0; i < 2; i++) {
            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glLoadIdentity();
            GL11.glScalef(1 / 3F, 1 / 3F, 1 / 3F);
            GL11.glRotatef(30 - i * 60, 0, 0, 1);
            GL11.glTranslatef(0, age * (.001F + i * .003F) * 20, 0);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            model.render(.0625F);
        }
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
    }

    /** Arrows, the trident and the ghost sword, all of which point where they fly. */
    private static final class Flying extends Render {

        private final RenderItem items = new RenderItem();

        @Override
        protected ResourceLocation getEntityTexture(Entity e) {
            if (e instanceof EntityGearArrow arrow) return CreatureRenderer.texture("misc/" + arrow.kind().name);
            if (e instanceof EntityStymphalianFeather) return CreatureRenderer.texture("stymphalianbird/feather");
            return TextureMap.locationItemsTexture;
        }

        @Override
        public void doRender(Entity e, double x, double y, double z, float unused, float partial) {
            if (e instanceof EntityPixieCharge) return;
            float yaw = e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * partial;
            float pitch = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * partial;
            GL11.glPushMatrix();
            GL11.glTranslated(x, y, z);
            GL11.glRotatef(yaw - 90, 0, 1, 0);
            GL11.glRotatef(pitch, 0, 0, 1);
            if (e instanceof EntityTideTrident t) {
                GL11.glRotatef(90, 0, 0, 1);
                trident(t.stack(), t.ticksExisted + partial);
            } else if (e instanceof EntityGhostSword) sword(e.ticksExisted + partial);
            else arrow(e, partial);
            GL11.glPopMatrix();
        }

        private void sword(float age) {
            GL11.glTranslatef(0, .5F, 0);
            GL11.glRotatef(-age * 30, 0, 0, 1);
            bindTexture(TextureMap.locationItemsTexture);
            IIcon icon = Gear.ghostSword.getIconFromDamage(0);
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glTranslatef(-.5F, -.5F, .03F);
            net.minecraft.client.renderer.ItemRenderer.renderItemIn2D(
                Tessellator.instance,
                icon.getMaxU(),
                icon.getMinV(),
                icon.getMinU(),
                icon.getMaxV(),
                icon.getIconWidth(),
                icon.getIconHeight(),
                .0625F);
            GL11.glPopAttrib();
        }

        private void arrow(Entity e, float partial) {
            bindEntityTexture(e);
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT);
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            float shake = e instanceof EntityArrow a ? a.arrowShake - partial : 0;
            if (shake > 0) GL11.glRotatef(-MathHelper.sin(shake * 3) * shake, 0, 0, 1);
            GL11.glRotatef(45, 1, 0, 0);
            GL11.glScalef(.05625F, .05625F, .05625F);
            GL11.glTranslatef(-4, 0, 0);
            for (int side = 1; side >= -1; side -= 2) {
                GL11.glNormal3f(side * .05625F, 0, 0);
                quad(-7, -7, 2 * side, true);
            }
            for (int i = 0; i < 4; i++) {
                GL11.glRotatef(90, 1, 0, 0);
                GL11.glNormal3f(0, 0, .05625F);
                quad(-8, 8, 2, false);
            }
            GL11.glPopAttrib();
        }

        /** The fletching seen from behind, or one side of the shaft. */
        private static void quad(double x0, double x1, double half, boolean end) {
            Tessellator t = Tessellator.instance;
            double u = end ? .15625 : .5, v0 = end ? .15625 : 0, v1 = v0 + .15625;
            t.startDrawingQuads();
            t.addVertexWithUV(x0, -half, end ? -2 : 0, 0, v0);
            t.addVertexWithUV(x1, -half, end ? 2 : 0, u, v0);
            t.addVertexWithUV(x1, half, end ? 2 : 0, u, v1);
            t.addVertexWithUV(x0, half, end ? -2 : 0, 0, v1);
            t.draw();
        }
    }

    private static final class TridentItem implements IItemRenderer {

        // Slots and dropped tridents show the flat icon.
        @Override
        public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
            return type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON;
        }

        @Override
        public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
            return false;
        }

        @Override
        public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
            GL11.glPushMatrix();
            boolean aiming = data[1] instanceof EntityPlayer p && p.isUsingItem();
            GL11.glTranslatef(.5F, .5F, 0);
            if (type == ItemRenderType.EQUIPPED) {
                // The held item's frame has the grip at the lower right and the tip at the upper left.
                GL11.glRotatef(aiming ? -55 : 45, 0, 0, 1);
                GL11.glTranslatef(0, .5F, 0);
            } else {
                GL11.glRotatef(-45, 0, 0, 1);
                GL11.glTranslatef(0, .2F, 0);
            }
            GL11.glRotatef(180, 1, 0, 0);
            trident(stack, (Minecraft.getSystemTime() % 100000) / 50F);
            GL11.glPopMatrix();
        }
    }

    private static final class Skulls extends Render {

        private static final float[] SIZES = { 1, 3, 7, 12.5F, 20, 30 };
        private final java.util.Map<String, AdvancedModelBox> heads = new java.util.HashMap<>();

        @Override
        protected ResourceLocation getEntityTexture(Entity entity) {
            ItemStack stack = ((EntityPlacedSkull) entity).stack();
            SkullItem item = (SkullItem) stack.getItem();
            return CreatureRenderer.texture(
                item.mob != null ? "skulls/skull_" + item.mob
                    : item.element.name + "dragon/" + item.element.name + "_skeleton_" + SkullItem.stage(stack));
        }

        private static AdvancedModelBox load(SkullItem item) {
            if (item.mob == null) return new TabulaPoses(item.element.name + "dragon").getCube("Head");
            return switch (item.mob) {
                case "hippogryph" -> new CitadelRig("Hippogryph", 62).part("Head");
                case "cockatrice" -> new CitadelRig("Cockatrice", 32).part("head");
                case "stymphalian" -> new CitadelRig("StymphalianBird", 46).part("HeadBase");
                case "troll" -> new CitadelRig("Troll", 33).part("head");
                case "amphithere" -> new CitadelRig("Amphithere", 44).part("Head");
                case "hydra" -> new CitadelRig("HydraHead", 14).part("Head1");
                default -> new TabulaPoses("seaserpent").getCube("Head");
            };
        }

        @Override
        public void doRender(Entity entity, double x, double y, double z, float unused, float partial) {
            EntityPlacedSkull skull = (EntityPlacedSkull) entity;
            if (skull.stack() == null || !(skull.stack()
                .getItem() instanceof SkullItem item)) return;
            AdvancedModelBox head = heads
                .computeIfAbsent(item.mob == null ? item.element.name : item.mob, k -> load(item));
            boolean wall = skull.onWall();
            GL11.glPushMatrix();
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
            GL11.glTranslated(x, y, z);
            GL11.glRotatef(180, 1, 0, 0);
            GL11.glRotatef(skull.yaw() - 180, 0, 1, 0);
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1, 1, 1, 1);
            float tilt = wall ? 50 : 0;
            if (item.mob == null) {
                int stage = SkullItem.stage(skull.stack());
                float grown = MathHelper.clamp_float((SkullItem.age(skull.stack()) - 25 * (stage - 1)) / 25F, 0, 1);
                float size = (SIZES[stage - 1] + (SIZES[stage] - SIZES[stage - 1]) * grown) / 3;
                GL11.glScalef(size, size, size);
                GL11.glTranslatef(0, wall ? -.24F : -.12F, wall ? .4F : .5F);
            } else {
                GL11.glTranslatef(0, wall ? -.24F : -.12F, .5F);
                switch (item.mob) {
                    case "hippogryph" -> {
                        place(0, 0, -.2F, 1.2F);
                        if (!wall) tilt = -5;
                    }
                    case "cockatrice" -> place(0, 0, wall ? .35F : 0, 1);
                    case "stymphalian" -> place(0, 0, wall ? 0 : -.35F, 1);
                    case "troll" -> {
                        place(0, 1, wall ? 0 : -.35F, 1);
                        if (!wall) tilt = -20;
                    }
                    case "amphithere" -> place(0, -.2F, .7F, 2);
                    case "hydra" -> place(0, -.2F, -.1F, 2);
                    default -> place(0, -.35F, .8F, 2.5F);
                }
            }
            head.rotateAngleX = (float) Math.toRadians(tilt);
            head.rotateAngleY = head.rotateAngleZ = 0;
            bindEntityTexture(entity);
            head.render(.0625F);
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }

        private static void place(float x, float y, float z, float scale) {
            GL11.glTranslatef(x, y, z);
            GL11.glScalef(scale, scale, scale);
        }
    }
}
