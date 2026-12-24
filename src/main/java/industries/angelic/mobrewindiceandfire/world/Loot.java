package industries.angelic.mobrewindiceandfire.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraft.world.World;
import net.minecraftforge.common.ChestGenHooks;
import net.minecraftforge.oredict.OreDictionary;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;

/**
 * The original's chest tables, read from its jar and registered with Forge as mobrewindiceandfire:(table), so that
 * other mods and scripts can change them. Items that don't exist here or are switched off are left out.
 */
public final class Loot {

    private static final String[] TABLES = { "fire_dragon_female_cave", "fire_dragon_male_cave", "fire_dragon_roost",
        "ice_dragon_female_cave", "ice_dragon_male_cave", "ice_dragon_roost", "lightning_dragon_female_cave",
        "lightning_dragon_male_cave", "lightning_dragon_roost", "graveyard", "mausoleum_chest", "hydra_cave" };
    private static final Map<String, ItemStack> NAMES = new HashMap<>();

    private Loot() {}

    /** Enchanted when the chest is filled, so that no two are the same. */
    private static final class Enchanted extends WeightedRandomChestContent {

        private final int levels;

        Enchanted(ItemStack stack, int weight, int levels) {
            super(stack, 1, 1, weight);
            this.levels = levels;
        }

        @Override
        protected ItemStack[] generateChestContent(Random r, IInventory chest) {
            return new ItemStack[] { EnchantmentHelper.addRandomEnchantment(r, theItemId.copy(), levels) };
        }
    }

    /** Call once every item is registered. */
    public static void register() {
        String[] same = { "bone", "book", "coal", "diamond", "emerald", "flint", "iron_ingot", "gold_ingot",
            "gold_nugget", "iron_sword", "iron_helmet", "iron_chestplate", "iron_leggings", "iron_boots",
            "diamond_sword", "diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots",
            "chainmail_helmet", "chainmail_chestplate", "chainmail_leggings", "chainmail_boots", "experience_bottle",
            "golden_apple", "obsidian", "packed_ice", "paper", "redstone", "rotten_flesh", "apple", "beef", "chicken",
            "porkchop", "carrot", "potato", "egg", "melon_seeds", "pumpkin_seeds", "wheat_seeds", "brown_mushroom",
            "red_mushroom", "pumpkin", "cobblestone", "mossy_cobblestone", "dirt", "sand", "gold_ore", "iron_ore" };
        for (String name : same) name(name, (Item) Item.itemRegistry.getObject(name), 0);
        name("cobweb", Item.getItemFromBlock(Blocks.web), 0);
        name("dead_bush", Item.getItemFromBlock(Blocks.deadbush), 0);
        name("sugar_cane", Items.reeds, 0);
        name("melon", Items.melon, 0);
        name("skeleton_skull", Items.skull, 0);
        name("enchanted_golden_apple", Items.golden_apple, 1);
        name("bone_meal", Items.dye, 15);
        name("green_dye", Items.dye, 2);
        name("jungle_sapling", Item.getItemFromBlock(Blocks.sapling), 3);
        name("acacia_sapling", Item.getItemFromBlock(Blocks.sapling), 4);
        for (String table : TABLES) read(table);
    }

    private static void name(String name, Item item, int meta) {
        if (item != null) NAMES.put("minecraft:" + name, new ItemStack(item, 1, meta));
    }

    private static ItemStack item(String name) {
        ItemStack known = NAMES.get(name);
        if (known != null) return known.copy();
        String plain = name.substring(name.indexOf(':') + 1);
        plain = switch (plain) {
            case "sea_serpent_fang" -> "sea_serpent_tooth";
            default -> plain;
        };
        Item own = (Item) Item.itemRegistry.getObject(CommonProxy.ID + ":" + plain);
        if (own == null && plain.startsWith("dragon"))
            own = (Item) Item.itemRegistry.getObject(CommonProxy.ID + ":" + plain.replaceFirst("^dragon_?", "dragon_"));
        if (own != null) return Content.active(own) ? new ItemStack(own) : null;
        // Later vanilla items, where another mod has them, then the closest thing 1.7.10 has.
        Item later = (Item) Item.itemRegistry.getObject("etfuturum:" + plain);
        if (later != null) return new ItemStack(later);
        String ore = switch (plain) {
            case "silver_ingot" -> "ingotSilver";
            case "silver_nugget" -> "nuggetSilver";
            case "copper_ingot" -> "ingotCopper";
            case "copper_nugget" -> "nuggetCopper";
            case "sapphire_gem" -> "gemSapphire";
            case "silver_ore" -> "oreSilver";
            default -> "";
        };
        List<ItemStack> ores = OreDictionary.getOres(ore, false);
        if (!ores.isEmpty()) {
            ItemStack stack = ores.get(0)
                .copy();
            if (stack.getItemDamage() == OreDictionary.WILDCARD_VALUE) stack.setItemDamage(0);
            stack.stackSize = 1;
            return stack;
        }
        return switch (plain) {
            case "chain" -> new ItemStack(Blocks.iron_bars);
            case "amethyst_shard" -> new ItemStack(Items.quartz);
            default -> null;
        };
    }

    private static void read(String table) {
        String path = "data/iceandfire/loot_tables/chest/" + table + ".json";
        try (InputStream in = DepEnsurerAPI.open(CommonProxy.ID, "dragons", path)) {
            if (in == null) return;
            JsonObject pool = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                .getAsJsonObject()
                .getAsJsonArray("pools")
                .get(0)
                .getAsJsonObject();
            List<WeightedRandomChestContent> contents = new ArrayList<>();
            for (JsonElement e : pool.getAsJsonArray("entries")) {
                WeightedRandomChestContent content = content(e.getAsJsonObject());
                if (content != null) contents.add(content);
            }
            int[] rolls = range(pool.get("rolls"));
            ChestGenHooks hooks = ChestGenHooks.getInfo(CommonProxy.ID + ":" + table);
            // The upper end is exclusive.
            hooks.setMin(rolls[0]);
            hooks.setMax(rolls[1] + 1);
            for (WeightedRandomChestContent content : contents) hooks.addItem(content);
        } catch (IOException | RuntimeException e) {
            MobRewindIceAndFire.LOG.error("Could not read {}", path, e);
        }
    }

    private static int[] range(JsonElement e) {
        if (e.isJsonPrimitive()) return new int[] { e.getAsInt(), e.getAsInt() };
        JsonObject o = e.getAsJsonObject();
        return new int[] { o.get("min")
            .getAsInt(),
            o.get("max")
                .getAsInt() };
    }

    private static WeightedRandomChestContent content(JsonObject entry) {
        if (!entry.has("name")) return null;
        ItemStack stack = item(
            entry.get("name")
                .getAsString());
        if (stack == null) return null;
        int weight = entry.has("weight") ? entry.get("weight")
            .getAsInt() : 1, levels = 0;
        int[] count = { 1, 1 };
        if (entry.has("functions")) for (JsonElement f : entry.getAsJsonArray("functions")) {
            JsonObject function = f.getAsJsonObject();
            if (function.has("count")) count = range(function.get("count"));
            if (function.has("levels")) levels = range(function.get("levels"))[1];
        }
        return levels > 0 ? new Enchanted(stack, weight, levels)
            : new WeightedRandomChestContent(stack, count[0], count[1], weight);
    }

    /** Fills the container at this place. */
    public static void fill(World w, int x, int y, int z, String table, Random r) {
        if (!(w.getTileEntity(x, y, z) instanceof IInventory chest)) return;
        ChestGenHooks hooks = ChestGenHooks.getInfo(CommonProxy.ID + ":" + table);
        WeightedRandomChestContent[] items = hooks.getItems(r);
        if (items.length > 0) WeightedRandomChestContent.generateChestContents(r, items, chest, hooks.getCount(r));
    }
}
