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
    public static boolean pixieVillages, graveyards, mausoleums, hydraLairs, myrmexHives, dragonDens, dragonRoosts,
        dragonSkeletons;
    public static boolean cameraShakes, mountCamera, coloredLights, biomic, saltyMod, plantMegaPack, critterJars,
        nimbleSpiders;
    public static boolean silver, copper, sapphire, coinPiles, lilies, podiums, chains, scribes, scribeHouses,
        achievements;
    public static boolean weaponFire, weaponIce, weaponLightning, weaponLightningFire, levitation, skeletonWitherbones,
        creativeTabs;
    public static boolean myrmexHunting, myrmexGathering, myrmexHarvest;
    private static final Set<Item> disabled = new HashSet<>();
    private static Configuration config;

    static void load(Configuration c) {
        config = c;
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
        pixieVillages = structure("pixieVillages", pixies);
        graveyards = structure("graveyards", ghosts);
        mausoleums = structure("mausoleums", dread);
        hydraLairs = structure("hydraLairs", hydras);
        myrmexHives = structure("myrmexHives", myrmex);
        dragonDens = structure("dragonDens", dragons);
        dragonRoosts = structure("dragonRoosts", dragons);
        dragonSkeletons = structure("dragonSkeletons", dragons);
        silver = feature("silver", true, "Silver ore, metal, tools and armor.");
        copper = feature("copper", true, "Copper ore, metal, tools and armor.");
        sapphire = feature("sapphire", true, "Sapphire ore, gems and blocks.");
        coinPiles = feature("coinPiles", true, "Layered piles of gold, silver and copper coins.");
        lilies = feature(
            "lilies",
            true,
            "Fire, Frost and Lightning Lilies. Mixtures use vanilla flowers without them.");
        podiums = feature("podiums", true, "Podiums that display an item.");
        chains = feature("chains", true, "Chains that tie mobs to walls, players and each other.");
        scribes = feature("scribes", true, "The scribe villager, his trades and his house.");
        scribeHouses = structure("scribeHouses", scribes);
        achievements = feature("achievements", true, "The achievement page.");
        weaponFire = feature("dragonWeaponFireAbility", fire, "Flamed Dragonbone and Fire Dragonsteel weapons ignite.");
        weaponIce = feature("dragonWeaponIceAbility", ice, "Iced Dragonbone and Ice Dragonsteel weapons freeze.");
        weaponLightning = feature(
            "dragonWeaponLightningAbility",
            lightning,
            "Lightning Dragonbone and Lightning Dragonsteel weapons call down lightning.");
        weaponLightningFire = feature(
            "dragonWeaponLightningFire",
            weaponLightning,
            "That lightning sets blocks on fire. Needs mobGriefing.");
        levitation = feature("levitation", pixies, "Pixie dust and the Pixie Wand lift their target into the air.");
        skeletonWitherbones = feature("skeletonWitherbones", true, "Wither skeletons may drop a Witherbone.");
        creativeTabs = feature("creativeTabs", true, "Keep items and blocks in creative tabs of their own.");
        myrmexHunting = feature(
            "myrmexHunting",
            myrmex,
            "Myrmex attack animals, villagers, other colonies and strangers' pets, not only players.");
        myrmexGathering = feature(
            "myrmexGathering",
            myrmex,
            "Myrmex workers carry off any item they find on the ground.");
        myrmexHarvest = feature(
            "myrmexHarvest",
            myrmex,
            "Myrmex workers break plants, leaves and crops around their hive when mobGriefing is on.");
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

    /** A switch for one kind of structure, off with the family it belongs to. */
    private static boolean structure(String name, boolean family) {
        return config.getBoolean(name, "structures", true, "Generate these in new chunks.") && structures && family;
    }

    /** A switch for one piece of content that is neither a mob, an item nor a structure. */
    static boolean feature(String name, boolean parent, String description) {
        return config.getBoolean(name, "features", true, description) && enabled && parent;
    }

    /** Gives every registered item and block its own switch. Call it once they all are. */
    static void settle() {
        java.util.TreeSet<String> names = new java.util.TreeSet<>();
        for (Object key : Item.itemRegistry.getKeys()) if (key.toString()
            .startsWith(CommonProxy.ID + ":")) names.add(key.toString());
        for (String name : names) {
            boolean on = config.getBoolean(
                name.substring(CommonProxy.ID.length() + 1),
                "items",
                true,
                "Allow this item: its use, recipes, drops, loot and place in the creative menu.");
            Item item = (Item) Item.itemRegistry.getObject(name);
            if (item instanceof net.minecraft.item.ItemBlock) allowBlock(on, Block.getBlockFromItem(item));
            else allow(on, item);
        }
        if (config.hasChanged()) config.save();
        if (!disabled.isEmpty()) net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Content());
    }

    /** Takes out the recipes for disabled items. */
    static void prune() {
        if (disabled.isEmpty()) return;
        net.minecraft.item.crafting.CraftingManager.getInstance()
            .getRecipeList()
            .removeIf(r -> !available(((net.minecraft.item.crafting.IRecipe) r).getRecipeOutput()));
        java.util.Map<?, ?> smelting = net.minecraft.item.crafting.FurnaceRecipes.smelting()
            .getSmeltingList();
        smelting.entrySet()
            .removeIf(e -> !available((ItemStack) e.getKey()) || !available((ItemStack) e.getValue()));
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

    /** Whether a block may still be generated. */
    public static boolean active(Block block) {
        return active(Item.getItemFromBlock(block));
    }

    public static boolean active(Item item) {
        return !disabled.contains(item);
    }

    public static boolean available(ItemStack stack) {
        return stack == null || active(stack.getItem());
    }

    public static Item loot(Item item, Item fallback) {
        return disabled.contains(item) ? fallback : item;
    }

    // What a player or a pet carried stays theirs.
    @SubscribeEvent
    public void drop(net.minecraftforge.event.entity.living.LivingDropsEvent event) {
        if (event.entityLiving instanceof net.minecraft.entity.player.EntityPlayer
            || event.entityLiving instanceof net.minecraft.entity.passive.EntityTameable pet && pet.isTamed()) return;
        event.drops.removeIf(drop -> !available(drop.getEntityItem()));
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
