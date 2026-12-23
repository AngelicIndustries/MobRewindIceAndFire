package industries.angelic.mobrewindiceandfire;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** Restart-only switches. Never change registry IDs when a pack changes its selection. */
public final class Content {

    public static boolean enabled, naturalSpawns, structures, spawnEggs, recipes, equipment, dragonsteel;
    public static boolean pixies, hippocampi, hippogryphs, amphitheres, cockatrices, birds, ghosts, trolls, dread,
        hydras, serpents, myrmex, dragons, fire, ice, lightning;
    public static boolean cameraShakes, mountCamera, coloredLights, biomic, saltyMod, plantMegaPack, critterJars,
        nimbleSpiders;
    private static final Set<Item> disabled = new HashSet<>();

    static void load(Configuration c) {
        enabled = c.getBoolean(
            "enabled",
            "content",
            true,
            "Enable gameplay. Keeps saved mobs, inventories and block IDs when off.");
        naturalSpawns = c.getBoolean(
            "naturalSpawns",
            "content",
            true,
            "Biome spawns and open ocean serpent encounters. External spawners use the mob switches.") && enabled;
        structures = c.getBoolean("structures", "content", true, "Generate structures and allow new Royal nests.")
            && enabled;
        spawnEggs = c.getBoolean(
            "spawnEggs",
            "content",
            true,
            "Creative spawn eggs, spawner changes and dispensers. Does not affect breeding.") && enabled;
        recipes = c.getBoolean("recipes", "content", true, "Register crafting recipes.") && enabled;
        equipment = c.getBoolean("equipment", "content", true, "Armor, barding, weapons, tools and the blindfold.")
            && enabled;
        pixies = family(c, "pixies");
        hippocampi = family(c, "hippocampi");
        hippogryphs = family(c, "hippogryphs");
        amphitheres = family(c, "amphitheres");
        cockatrices = family(c, "cockatrices");
        birds = family(c, "stymphalianBirds");
        ghosts = family(c, "ghosts");
        trolls = family(c, "trolls");
        dread = family(c, "dread");
        hydras = family(c, "hydras");
        serpents = family(c, "seaSerpents");
        myrmex = family(c, "myrmex");
        fire = family(c, "fireDragons");
        ice = family(c, "iceDragons");
        lightning = family(c, "lightningDragons");
        dragons = fire || ice || lightning;
        dragonsteel = c.getBoolean(
            "dragonsteel",
            "content",
            true,
            "Dragonforges and Dragonsteel for enabled dragon elements. Gear also requires equipment.") && dragons;
        cameraShakes = integration(
            c,
            "cameraShakes",
            "Camera shake for dragon calls, hurt and death sounds, and Sea Serpent and Troll roars with An Extra Touch.");
        mountCamera = integration(c, "mountCamera", "Mount steering and breath aiming with An Extra Touch.");
        coloredLights = integration(c, "coloredLights", "Colored block and entity lights with Supernova and Angelica.");
        biomic = integration(c, "biomic", "Biomic terrain, height offsets, biome lookup and kelp.");
        saltyMod = integration(c, "saltyMod", "Recognize Salt Marsh and SaltyMod terrain.");
        plantMegaPack = integration(c, "plantMegaPack", "Use Plant Mega Pack kelp to tame hippocampi.");
        nimbleSpiders = integration(c, "nimbleSpiders", "Wall and ceiling climbing for Myrmex and Dread Scuttlers.");
        critterJars = integration(c, "critterJars", "Allow Adventura Arcana Core to share and restyle pixie jars.")
            && pixies;
    }

    private static boolean family(Configuration c, String name) {
        return c.getBoolean(
            name,
            "mobs",
            true,
            "Enable this family, its spawn sources and related content. Saved mobs return when re-enabled.") && enabled;
    }

    private static boolean integration(Configuration c, String name, String description) {
        return c.getBoolean(name, "integrations", true, description) && enabled;
    }

    public static boolean dragon(Element element) {
        return switch (element) {
            case FIRE -> fire;
            case ICE -> ice;
            case LIGHTNING -> lightning;
        };
    }

    public static boolean forge(Element element) {
        return dragonsteel && dragon(element);
    }

    public static boolean allow(boolean active, Item... items) {
        if (!active) for (Item item : items) {
            item.setCreativeTab(null);
            disabled.add(item);
        }
        return active;
    }

    public static boolean allowBlock(boolean active, Block block) {
        if (!active) {
            block.setCreativeTab(null);
            allow(false, Item.getItemFromBlock(block));
        }
        return active;
    }

    static Iterable<Item> disabledItems() {
        return java.util.Collections.unmodifiableSet(disabled);
    }

    static boolean active(Item item) {
        return !disabled.contains(item);
    }

    public static boolean available(ItemStack stack) {
        return stack == null || active(stack.getItem());
    }

    public static Item loot(Item item, Item fallback) {
        return disabled.contains(item) ? fallback : item;
    }

    static void install() {
        if (!disabled.isEmpty()) net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Content());
    }

    @SubscribeEvent
    public void use(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.LEFT_CLICK_BLOCK && !available(event.entityPlayer.getHeldItem()))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public void interact(EntityInteractEvent event) {
        if (!available(event.entityPlayer.getHeldItem())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void attack(AttackEntityEvent event) {
        if (!available(event.entityPlayer.getHeldItem())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void mine(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed event) {
        if (!available(event.entityPlayer.getHeldItem())) event.setCanceled(true);
    }

    private Content() {}
}
