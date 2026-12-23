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
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianFeather;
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
    public void init() {
        super.init();
        if ((Content.cameraShakes || Content.mountCamera) && cpw.mods.fml.common.Loader.isModLoaded("anextratouch"))
            new industries.angelic.mobrewindiceandfire.client.ExtraTouch(breath);
        ClientRegistry.bindTileEntitySpecialRenderer(
            industries.angelic.mobrewindiceandfire.block.FrozenEgg.Incubator.class,
            new industries.angelic.mobrewindiceandfire.client.FrozenEggRenderer());
        industries.angelic.mobrewindiceandfire.client.MyrmexRenderer.register();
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
            ClientRegistry.registerKeyBinding(strike);
        }
        industries.angelic.mobrewindiceandfire.client.DragonRenderer.register();
        industries.angelic.mobrewindiceandfire.client.DreadRenderer.register();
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
            EntityStymphalianFeather.class,
            new net.minecraft.client.renderer.entity.RenderSnowball(birdFeather));
        RenderingRegistry.registerEntityRenderingHandler(EntityGhost.class, new MonsterRenderer(true));
        MonsterRenderer troll = new MonsterRenderer(false);
        RenderingRegistry.registerEntityRenderingHandler(EntityTroll.class, troll);
        RenderingRegistry.registerEntityRenderingHandler(EntityTrollStatue.class, troll);
        TrollWeaponRenderer weapons = new TrollWeaponRenderer();
        for (net.minecraft.item.Item item : trollWeapons)
            net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(item, weapons);
        ClientRegistry.bindTileEntitySpecialRenderer(PixieHomes.Home.class, new HomeRenderer());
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
        if (mc.thePlayer.ridingEntity instanceof EntityIafDragon) {
            int keys = mc.currentScreen != null ? 0
                : (breath.getIsKeyPressed() ? 1 : 0) | (strike.getIsKeyPressed() ? 2 : 0);
            if (lastAttack != keys || keys != 0 && mc.thePlayer.ticksExisted % 4 == 0) RideKeys.send(4 + keys);
            lastAttack = keys;
        }
    }

    @Override
    public Object getClientGuiElement(int id, net.minecraft.entity.player.EntityPlayer p, net.minecraft.world.World w,
        int x, int y, int z) {
        return id == 0
            && w.getTileEntity(x, y, z) instanceof industries.angelic.mobrewindiceandfire.block.DragonForge.Core tile
                ? new industries.angelic.mobrewindiceandfire.client.ForgeScreen(p, tile)
                : null;
    }
}
