package industries.angelic.mobrewindiceandfire;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.Achievement;
import net.minecraft.stats.StatisticsFile;
import net.minecraftforge.common.AchievementPage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AchievementEvent;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * The original's advancements. Everything is looked up by registry name, so whatever isn't there, or is turned off,
 * has no achievement, and what hung below it moves up to the next one.
 */
public final class Achievements implements ICrafting {

    /** Name, parent, column, row, icon, then what earns it: "kill", "tame", "throw" or items by name or prefix*. */
    private static final Object[][] TREE = { { "root", null, 0, 0, "dragon_skull_fire", "enter" },
        { "kill_if_dragon", "root", 2, 0, "dragonbone", "kill", "fire_dragon", "ice_dragon", "lightning_dragon" },
        { "dragon_egg", "kill_if_dragon", 4, -5, "dragonegg_red", "item", "dragonegg_*" },
        { "dragon_flute", "dragon_egg", 6, -9, "dragon_flute", "item", "dragon_flute" },
        { "dragon_horn", "dragon_egg", 6, -7, "dragon_horn", "item", "dragon_horn" },
        { "dragon_meal", "dragon_egg", 6, -5, "dragon_meal", "item", "dragon_meal" },
        { "dragon_staff", "dragon_egg", 6, -3, "dragon_stick", "item", "dragon_stick" },
        { "dragonarmor", "dragon_egg", 6, -1, "dragonarmor_iron_body", "item", "dragonarmor_*" },
        { "dragon_forge_brick", "kill_if_dragon", 4, 1, "dragonforge_fire_brick", "item", "dragonforge_fire_brick",
            "dragonforge_ice_brick", "dragonforge_lightning_brick" },
        { "dragon_forge_core", "dragon_forge_brick", 6, 1, "dragonforge_fire_core_disabled", "item",
            "dragonforge_fire_core_disabled", "dragonforge_ice_core_disabled", "dragonforge_lightning_core_disabled" },
        { "dragonsteel", "dragon_forge_core", 8, 1, "dragonsteel_fire_ingot", "item", "dragonsteel_fire_ingot",
            "dragonsteel_ice_ingot", "dragonsteel_lightning_ingot" },
        { "dragonsteel_weapon", "dragonsteel", 10, 1, "dragonsteel_ice_sword", "item", "dragonsteel_fire_sword",
            "dragonsteel_ice_sword", "dragonsteel_lightning_sword", "dragonsteel_fire_axe", "dragonsteel_ice_axe",
            "dragonsteel_lightning_axe" },
        { "dragonbone_tool", "kill_if_dragon", 4, 3, "dragonbone_pickaxe", "item", "dragonbone_sword", "dragonbone_axe",
            "dragonbone_pickaxe", "dragonbone_shovel", "dragonbone_hoe" },
        { "dragonbone_flaming_sword", "dragonbone_tool", 6, 3, "dragonbone_sword_fire", "item", "dragonbone_sword_fire",
            "dragonbone_sword_ice", "dragonbone_sword_lightning" },
        { "tame_pixie", "root", -2, -8, "pixie_dust", "tame", "pixie" },
        { "jar_pixie", "tame_pixie", -4, -9, "pixie_jar@1", "item", "pixie_jar" },
        { "pixie_wand", "tame_pixie", -4, -7, "pixie_wand", "item", "pixie_wand" },
        { "tame_hippogryph", "root", -2, -6, "hippogryph_talon", "tame", "hippogryph" },
        { "tame_hippocampus", "root", -2, -4, "hippocampus_fin", "tame", "hippocampus" },
        { "tame_amphithere", "root", -2, -2, "amphithere_feather", "tame", "amphithere" },
        { "rotten_egg", "root", -2, 0, "rotten_egg", "item", "rotten_egg" },
        { "tame_cockatrice", "rotten_egg", -4, 0, "cockatrice_eye", "tame", "cockatrice" },
        { "kill_troll", "root", -2, 2, "troll_tusk", "kill", "troll" },
        { "kill_stymphalian_bird", "root", -2, 4, "stymphalian_bird_feather", "kill", "stymphalian_bird" },
        { "stymphalian_arrow", "kill_stymphalian_bird", -4, 4, "stymphalian_arrow", "item", "stymphalian_arrow" },
        { "kill_sea_serpent", "root", -2, 6, "sea_serpent_tooth", "kill", "sea_serpent" },
        { "use_tide_trident", "kill_sea_serpent", -4, 6, "tide_trident", "throw", "tide_trident" },
        { "kill_myrmex", "root", -2, 8, "myrmex_desert_chitin", "item", "myrmex_desert_chitin",
            "myrmex_jungle_chitin" },
        { "myrmex_resin", "kill_myrmex", -4, 8, "myrmex_desert_resin", "item", "myrmex_desert_resin",
            "myrmex_jungle_resin" },
        { "kill_hydra", "root", -2, 10, "hydra_fang", "kill", "hydra" },
        { "kill_ghost", "root", -2, 12, "ectoplasm", "kill", "ghost" } };

    private static final Map<String, Achievement> ALL = new LinkedHashMap<>();
    private static final Map<Item, Achievement> ITEMS = new HashMap<>();
    /** By "kill", "tame" or "throw" and the entity's name. */
    private static final Map<String, Achievement> DEEDS = new HashMap<>();

    private final EntityPlayerMP player;

    private Achievements(EntityPlayerMP player) {
        this.player = player;
    }

    /** Called when every item is registered and the switched off ones are known. */
    static void register() {
        if (!Content.achievements) return;
        for (Object[] row : TREE) {
            ItemStack icon = icon((String) row[4]);
            if (icon == null) continue;
            String name = (String) row[0], id = CommonProxy.ID + "." + name;
            Achievement a = new Achievement(
                "achievement." + id,
                id,
                (int) row[2],
                (int) row[3],
                icon,
                ancestor((String) row[1]));
            if (row[1] == null) a.initIndependentStat();
            a.registerStat();
            ALL.put(name, a);
            for (int i = 6; i < row.length; i++) if (row[5].equals("item")) items((String) row[i], a);
            else DEEDS.put(row[5] + " " + CommonProxy.ID + "." + row[i], a);
        }
        AchievementPage.registerAchievementPage(
            new AchievementPage(
                "Ice and Fire",
                ALL.values()
                    .toArray(new Achievement[0])));
        Achievements events = new Achievements(null);
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance()
            .bus()
            .register(events);
    }

    private static ItemStack icon(String name) {
        int at = name.indexOf('@');
        Item item = GameRegistry.findItem(CommonProxy.ID, at < 0 ? name : name.substring(0, at));
        return item == null || !Content.active(item) ? null
            : new ItemStack(item, 1, at < 0 ? 0 : Integer.parseInt(name.substring(at + 1)));
    }

    private static Achievement ancestor(String name) {
        while (name != null && !ALL.containsKey(name)) {
            String missing = name;
            name = null;
            for (Object[] row : TREE) if (row[0].equals(missing)) name = (String) row[1];
        }
        return ALL.get(name);
    }

    private static void items(String name, Achievement a) {
        String id = CommonProxy.ID + ":" + name;
        if (!id.endsWith("*")) {
            Item item = GameRegistry.findItem(CommonProxy.ID, name);
            if (item != null) ITEMS.put(item, a);
            return;
        }
        String start = id.substring(0, id.length() - 1);
        for (Object key : Item.itemRegistry.getKeys()) if (((String) key).startsWith(start)) {
            Object item = Item.itemRegistry.getObject(key);
            if (item != null) ITEMS.put((Item) item, a);
        }
    }

    public static Achievement get(String name) {
        return ALL.get(name);
    }

    /** Unlike the game's own, an achievement here doesn't wait for its parent, as advancements never did. */
    private static void earn(EntityPlayer p, Achievement a) {
        if (a == null || !(p instanceof EntityPlayerMP mp) || p instanceof FakePlayer) return;
        StatisticsFile stats = mp.func_147099_x();
        if (stats.hasAchievementUnlocked(a) || MinecraftForge.EVENT_BUS.post(new AchievementEvent(mp, a))) return;
        stats.func_150873_a(mp, a, 1);
        if (mp.playerNetServerHandler != null && stats.func_150879_e()) stats.func_150876_a(mp);
    }

    private static void deed(EntityPlayer p, String deed, Entity e) {
        String name = e == null ? null : EntityList.getEntityString(e);
        if (name != null) earn(p, DEEDS.get(deed + " " + name));
    }

    public static void tamed(EntityPlayer p, Entity pet) {
        deed(p, "tame", pet);
    }

    @SubscribeEvent
    public void enter(PlayerEvent.PlayerLoggedInEvent event) {
        follow(event.player);
    }

    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent event) {
        follow(event.player);
    }

    /** Watches the slots of an inventory, which only costs something when one changes. */
    public static void follow(EntityPlayer p) {
        if (!Content.achievements || !(p instanceof EntityPlayerMP mp)) return;
        earn(p, ALL.get("root"));
        mp.inventoryContainer.addCraftingToCrafters(new Achievements(mp));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void kill(LivingDeathEvent event) {
        if (event.entityLiving.worldObj.isRemote) return;
        Entity killer = event.entityLiving.func_94060_bK();
        if (!(killer instanceof EntityPlayer)) killer = event.source.getEntity();
        if (killer instanceof EntityPlayer p) deed(p, "kill", event.entityLiving);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void hurt(LivingHurtEvent event) {
        if (event.source.isProjectile() && event.source.getEntity() instanceof EntityPlayerMP p)
            deed(p, "throw", event.source.getSourceOfDamage());
    }

    private void check(ItemStack stack) {
        if (stack == null) return;
        Achievement a = ITEMS.get(stack.getItem());
        // An empty jar is no catch.
        if (a != null && (a != ALL.get("jar_pixie") || stack.getItemDamage() > 0)) earn(player, a);
    }

    @Override
    public void sendContainerAndContentsToPlayer(Container container, @SuppressWarnings("rawtypes") List contents) {
        for (Object stack : contents) check((ItemStack) stack);
    }

    @Override
    public void sendSlotContents(Container container, int slot, ItemStack stack) {
        // The first five are the crafting grid and its result, which isn't made yet.
        if (slot > 4) check(stack);
    }

    @Override
    public void sendProgressBarUpdate(Container container, int id, int value) {}
}
