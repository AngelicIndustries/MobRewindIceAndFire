package industries.angelic.mobrewindiceandfire;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import org.lwjgl.input.Keyboard;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;
import industries.angelic.mobrewindiceandfire.client.CreatureRenderer;
import industries.angelic.mobrewindiceandfire.client.HomeRenderer;
import industries.angelic.mobrewindiceandfire.client.MonsterRenderer;
import industries.angelic.mobrewindiceandfire.client.TrollWeaponRenderer;
import industries.angelic.mobrewindiceandfire.entity.EntityAmphithere;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatrice;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatriceEgg;
import industries.angelic.mobrewindiceandfire.entity.EntityGhost;
import industries.angelic.mobrewindiceandfire.entity.EntityHippocampus;
import industries.angelic.mobrewindiceandfire.entity.EntityHippogryph;
import industries.angelic.mobrewindiceandfire.entity.EntityHydra;
import industries.angelic.mobrewindiceandfire.entity.EntityHydraBreath;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;
import industries.angelic.mobrewindiceandfire.entity.EntitySeaSerpent;
import industries.angelic.mobrewindiceandfire.entity.EntitySerpentBubble;
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianBird;
import industries.angelic.mobrewindiceandfire.entity.EntityTroll;
import industries.angelic.mobrewindiceandfire.entity.EntityTrollStatue;
import industries.angelic.mobrewindiceandfire.entity.Mount;

public final class ClientProxy extends CommonProxy {

    private final KeyBinding down = new KeyBinding(
        "key.mobrewindiceandfire.descend",
        Keyboard.KEY_X,
        "key.categories.movement");
    private final KeyBinding breath = new KeyBinding(
        "key.mobrewindiceandfire.breath",
        Keyboard.KEY_R,
        "key.categories.movement");
    private final KeyBinding strike = new KeyBinding(
        "key.mobrewindiceandfire.strike",
        Keyboard.KEY_G,
        "key.categories.movement");
    private int last, lastAttack;
    private ItemStack feeding;
    private int feedingSlot;
    private Mount saddleTarget;
    private int saddleTicks;

    @Override
    public void preInit() {
        super.preInit();
        MinecraftForge.EVENT_BUS.register(new industries.angelic.mobrewindiceandfire.client.BreathMote.Icons());
        MinecraftForge.EVENT_BUS.register(new industries.angelic.mobrewindiceandfire.client.DragonMenu.Opener());
    }

    @Override
    public void effect(Effect kind, net.minecraft.entity.Entity source, double x, double y, double z) {
        industries.angelic.mobrewindiceandfire.client.Effects.spawn(kind, source, x, y, z);
    }

    @Override
    public void sparkle(net.minecraft.world.World w, int color, double x, double y, double z) {
        industries.angelic.mobrewindiceandfire.client.Effects.sparkle(w, color, x, y, z);
    }

    /** The icon on the tab of a NEI page. NEI reads these messages, nobody does without it. */
    private static void tab(String handler, String icon) {
        net.minecraft.nbt.NBTTagCompound n = new net.minecraft.nbt.NBTTagCompound();
        n.setString("handler", CommonProxy.ID + "." + handler);
        n.setString("modName", "Mob Rewind: Ice and Fire");
        n.setString("modId", CommonProxy.ID);
        n.setBoolean("modRequired", true);
        n.setString("itemName", icon);
        // Leave room below the output slot for NEI's favorite and recipe overlay buttons.
        if (handler.startsWith("dragonforge_")) n.setInteger("handlerHeight", 80);
        cpw.mods.fml.common.event.FMLInterModComms.sendMessage("NotEnoughItems", "registerHandlerInfo", n);
    }

    @Override
    public void init() {
        super.init();
        for (EntityIafDragon.Element e : EntityIafDragon.Element.values())
            tab("dragonforge_" + e.name, CommonProxy.ID + ":dragonforge_" + e.name + "_core_disabled");
        tab("info", "minecraft:book");
        if ((Content.cameraShakes || Content.mountCamera) && cpw.mods.fml.common.Loader.isModLoaded("anextratouch"))
            new industries.angelic.mobrewindiceandfire.client.ExtraTouch(breath);
        ClientRegistry.bindTileEntitySpecialRenderer(
            industries.angelic.mobrewindiceandfire.block.FrozenEgg.Incubator.class,
            new industries.angelic.mobrewindiceandfire.client.FrozenEggRenderer());
        industries.angelic.mobrewindiceandfire.client.MyrmexRenderer.register();
        industries.angelic.mobrewindiceandfire.client.MyrmexBlockRenderer.register();
        MyrmexNet.client = industries.angelic.mobrewindiceandfire.client.MyrmexStaffScreen::receive;
        RenderingRegistry.registerEntityRenderingHandler(
            EntitySeaSerpent.class,
            new industries.angelic.mobrewindiceandfire.client.SerpentRenderer());
        RenderingRegistry.registerEntityRenderingHandler(
            EntitySerpentBubble.class,
            new industries.angelic.mobrewindiceandfire.client.BreathRenderer("sea_serpent_bubble"));
        RenderingRegistry.registerEntityRenderingHandler(
            EntityHydra.class,
            new industries.angelic.mobrewindiceandfire.client.HydraRenderer());
        RenderingRegistry.registerEntityRenderingHandler(
            EntityHydraBreath.class,
            new industries.angelic.mobrewindiceandfire.client.BreathRenderer("hydra_poison"));
        if (Content.hippocampi || Content.hippogryphs || Content.amphitheres || Content.dragons)
            ClientRegistry.registerKeyBinding(down);
        if (Content.dragons) {
            ClientRegistry.registerKeyBinding(breath);
            if (Config.dragonCamera || Config.dragonThirdPerson)
                new industries.angelic.mobrewindiceandfire.client.RideView();
        }
        if (Content.dragons || Content.hippogryphs || Content.amphitheres) ClientRegistry.registerKeyBinding(strike);
        industries.angelic.mobrewindiceandfire.client.DragonRenderer.register();
        industries.angelic.mobrewindiceandfire.client.DreadRenderer.register();
        RenderingRegistry.registerEntityRenderingHandler(
            industries.angelic.mobrewindiceandfire.entity.EntityDragonCharge.class,
            new industries.angelic.mobrewindiceandfire.client.ChargeRenderer());
        MinecraftForge.EVENT_BUS.register(new industries.angelic.mobrewindiceandfire.client.FrozenShell());
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        RenderingRegistry
            .registerEntityRenderingHandler(EntityPixie.class, new CreatureRenderer("Pixie", 12, .55F, .18F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityHippocampus.class, new CreatureRenderer("Hippocampus", 34, 1F, .8F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityHippogryph.class, new CreatureRenderer("Hippogryph", 62, 1.2F, .8F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityAmphithere.class, new CreatureRenderer("Amphithere", 44, 2F, 1.6F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityCockatrice.class, new CreatureRenderer("Cockatrice", 32, 1F, .6F));
        RenderingRegistry.registerEntityRenderingHandler(
            EntityStymphalianBird.class,
            new CreatureRenderer("StymphalianBird", 46, .75F, .6F));
        RenderingRegistry.registerEntityRenderingHandler(
            EntityCockatriceEgg.class,
            new net.minecraft.client.renderer.entity.RenderSnowball(rottenEgg));
        RenderingRegistry.registerEntityRenderingHandler(
            industries.angelic.mobrewindiceandfire.entity.EntityHippogryphEgg.class,
            new net.minecraft.client.renderer.entity.RenderSnowball(egg));
        RenderingRegistry.registerEntityRenderingHandler(
            industries.angelic.mobrewindiceandfire.entity.EntityStymphalianFeather.class,
            new industries.angelic.mobrewindiceandfire.client.FeatherRenderer());
        RenderingRegistry.registerEntityRenderingHandler(EntityGhost.class, new MonsterRenderer(true));
        MonsterRenderer troll = new MonsterRenderer(false);
        RenderingRegistry.registerEntityRenderingHandler(EntityTroll.class, troll);
        RenderingRegistry.registerEntityRenderingHandler(EntityTrollStatue.class, troll);
        TrollWeaponRenderer weapons = new TrollWeaponRenderer();
        for (net.minecraft.item.Item item : trollWeapons)
            net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(item, weapons);
        industries.angelic.mobrewindiceandfire.client.FaceBlockRenderer.register();
        industries.angelic.mobrewindiceandfire.client.GhostChestRenderer chest = new industries.angelic.mobrewindiceandfire.client.GhostChestRenderer();
        ClientRegistry.bindTileEntitySpecialRenderer(
            industries.angelic.mobrewindiceandfire.block.GhostChest.Haunted.class,
            chest);
        net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(
            net.minecraft.item.Item.getItemFromBlock(industries.angelic.mobrewindiceandfire.block.GhostChest.chest),
            chest);
        HomeRenderer homes = new HomeRenderer();
        ClientRegistry.bindTileEntitySpecialRenderer(PixieHomes.Home.class, homes);
        net.minecraftforge.client.MinecraftForgeClient
            .registerItemRenderer(net.minecraft.item.Item.getItemFromBlock(PixieHomes.house), homes);
        industries.angelic.mobrewindiceandfire.client.GearView.register();
        if (Content.scribes) {
            // The original paints a robe and a cap over a villager.
            net.minecraft.util.ResourceLocation scribe = industries.angelic.mobrewindiceandfire.entity.Scribe.SKIN;
            Minecraft.getMinecraft()
                .getTextureManager()
                .loadTexture(
                    scribe,
                    new net.minecraft.client.renderer.texture.LayeredTexture(
                        "textures/entity/villager/farmer.png",
                        ID + ":textures/entity/villager/profession/scribe.png"));
            cpw.mods.fml.common.registry.VillagerRegistry.instance()
                .registerVillagerSkin(Config.scribeId, scribe);
        }
        industries.angelic.mobrewindiceandfire.client.ChainRenderer.register();
        industries.angelic.mobrewindiceandfire.client.PodiumRenderer.register();
    }

    @Override
    public void dreadFlame(net.minecraft.world.World w, double x, double y, double z) {
        Minecraft.getMinecraft().effectRenderer
            .addEffect(new industries.angelic.mobrewindiceandfire.client.DreadFlame(w, x, y, z));
    }

    @Override
    public void frozen(int id, int ticks) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.func_152344_a(() -> { if (mc.theWorld != null) Frozen.show(mc.theWorld, id, ticks); });
    }

    @Override
    public void breath(EntityIafDragon dragon, EntityIafDragon.Element element, double x, double y, double z) {
        industries.angelic.mobrewindiceandfire.client.BreathMote.spawn(dragon, element, x, y, z);
    }

    @Override
    public void dust(net.minecraft.world.World w, double x, int y, double z, int count) {
        Minecraft mc = Minecraft.getMinecraft();
        // The game drops its own block particles beyond 16 blocks, which a grown dragon spans.
        if (mc.renderViewEntity == null || mc.renderViewEntity.getDistanceSq(x, y, z) > 4096) return;
        int bx = net.minecraft.util.MathHelper.floor_double(x), bz = net.minecraft.util.MathHelper.floor_double(z);
        net.minecraft.block.Block ground = w.getBlock(bx, y, bz);
        if (ground.getMaterial()
            .isLiquid()) return;
        for (int i = 0; i < count >> mc.gameSettings.particleSetting; i++) mc.effectRenderer.addEffect(
            new net.minecraft.client.particle.EntityDiggingFX(
                w,
                x,
                y + 1.1,
                z,
                w.rand.nextGaussian() * .07,
                w.rand.nextGaussian() * .07,
                w.rand.nextGaussian() * .07,
                ground,
                w.getBlockMetadata(bx, y, bz)).applyColourMultiplier(bx, y, bz));
    }

    @SubscribeEvent
    public void useMount(EntityInteractEvent event) {
        net.minecraft.entity.Entity target = event.target instanceof industries.angelic.mobrewindiceandfire.entity.HitPart part
            ? part.parent()
            : event.target;
        if (!event.entityPlayer.worldObj.isRemote || !(target instanceof Mount mount)) return;
        ItemStack stack = event.entityPlayer.getHeldItem();
        if (stack == null) return;
        if (stack.getItem() == Items.saddle) {
            if (mount instanceof EntityAmphithere || mount instanceof EntityIafDragon) {
                Minecraft.getMinecraft().ingameGUI
                    .func_110326_a(I18n.format("message.mobrewindiceandfire.saddle.bareback"), false);
                return;
            }
            saddleTarget = mount;
            saddleTicks = 40;
        } else if (stack.getItem() instanceof ItemFood
            && (mount instanceof EntityIafDragon || mount.isTamingFood(stack) || mount.isBreedingItem(stack))) {
                feeding = stack.copy();
                feedingSlot = event.entityPlayer.inventory.currentItem;
            }
    }

    // Wait for the server's equipment flag before confirming a saddle, including in Creative.
    private void saddleFeedback(Minecraft mc) {
        if (mc.thePlayer == null || saddleTarget.worldObj != mc.theWorld || saddleTarget.isDead) {
            saddleTarget = null;
            return;
        }
        String key;
        if (!saddleTarget.isTamed()) key = "wild";
        else if (!saddleTarget.owns(mc.thePlayer)) key = "owner";
        else if (saddleTarget.isChild()) key = "young";
        else if (saddleTarget.saddled()) key = "ready";
        else if (--saddleTicks > 0) return;
        else key = "failed";
        mc.ingameGUI.func_110326_a(I18n.format("message.mobrewindiceandfire.saddle." + key), false);
        saddleTarget = null;
    }

    // The next repeat of the same press can hit air when the mount swims or turns away.
    @SubscribeEvent
    public void preventEating(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR || !event.entityPlayer.worldObj.isRemote
            || feeding == null) return;
        ItemStack held = event.entityPlayer.getHeldItem();
        if (held != null && event.entityPlayer.inventory.currentItem == feedingSlot && feeding.isItemEqual(held))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public void input(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (saddleTarget != null) saddleFeedback(mc);
        if (mc.thePlayer == null || mc.currentScreen != null
            || !mc.gameSettings.keyBindUseItem.getIsKeyPressed()
            || mc.thePlayer.inventory.currentItem != feedingSlot) feeding = null;
        if (mc.thePlayer != null && mc.currentScreen == null
            && mc.thePlayer.riddenByEntity instanceof EntityIafDragon
            && down.getIsKeyPressed()
            && mc.thePlayer.ticksExisted % 4 == 0) RideKeys.send(8);
        if (mc.thePlayer == null || !(mc.thePlayer.ridingEntity instanceof Mount)) {
            lastAttack = 0;
            last = 0;
            return;
        }
        int direction = mc.currentScreen != null ? 0
            : down.getIsKeyPressed() ? -1 : mc.gameSettings.keyBindJump.getIsKeyPressed() ? 1 : 0;
        if (last != direction || direction != 0 && mc.thePlayer.ticksExisted % 4 == 0) RideKeys.send(direction);
        last = direction;
        if (!(mc.thePlayer.ridingEntity instanceof EntityHippocampus)) {
            int keys = mc.currentScreen != null ? 0
                : (breath.getIsKeyPressed() ? 1 : 0) | (strike.getIsKeyPressed() ? 2 : 0);
            if (mc.currentScreen == null && mc.thePlayer.ridingEntity instanceof EntityIafDragon
                && (mc.gameSettings.keyBindSprint.getIsKeyPressed() || mc.thePlayer.isSprinting())) keys |= 4;
            if (lastAttack != keys || keys != 0 && mc.thePlayer.ticksExisted % 4 == 0)
                RideKeys.send((mc.thePlayer.ridingEntity instanceof EntityIafDragon ? 16 : 4) + keys);
            lastAttack = keys;
        }
    }

    @Override
    public Object getClientGuiElement(int id, net.minecraft.entity.player.EntityPlayer p, net.minecraft.world.World w,
        int x, int y, int z) {
        if (id == industries.angelic.mobrewindiceandfire.block.Podium.GUI
            && w.getTileEntity(x, y, z) instanceof industries.angelic.mobrewindiceandfire.block.Podium.Stand stand)
            return new industries.angelic.mobrewindiceandfire.client.PodiumRenderer.Screen(p.inventory, stand);
        if (id == MountContainer.GUI) {
            MountContainer container = MountContainer.of(p, w, x);
            return container == null ? null : new industries.angelic.mobrewindiceandfire.client.MountScreen(container);
        }
        return id == 0
            && w.getTileEntity(x, y, z) instanceof industries.angelic.mobrewindiceandfire.block.DragonForge.Core tile
                ? new industries.angelic.mobrewindiceandfire.client.ForgeScreen(p, tile)
                : null;
    }
}
