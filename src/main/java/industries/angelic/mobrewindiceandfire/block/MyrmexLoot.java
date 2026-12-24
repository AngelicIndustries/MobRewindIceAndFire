package industries.angelic.mobrewindiceandfire.block;

import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;

/** The original's hive loot, without what 1.7.10 has no item for: mutton, rabbit and beetroot. */
public final class MyrmexLoot {

    private MyrmexLoot() {}

    /** One of this mod's items by name, or whatever else goes by its ore name, or null. */
    public static ItemStack find(String name, String ore, int count) {
        Item item = (Item) Item.itemRegistry.getObject(CommonProxy.ID + ":" + name);
        if (item != null && Content.active(item)) return new ItemStack(item, count);
        List<ItemStack> others = OreDictionary.getOres(ore);
        if (others.isEmpty()) return null;
        ItemStack stack = others.get(0)
            .copy();
        if (stack.getItemDamage() == OreDictionary.WILDCARD_VALUE) stack.setItemDamage(0);
        stack.stackSize = count;
        return stack;
    }

    private static final class Table {

        private final Object[][] rows;

        /** Rows of an item, block or stack, its weight, and the least and most of it. */
        Table(Object[]... rows) {
            this.rows = rows;
        }

        void fill(IInventory chest, Random rand) {
            int total = 0;
            for (Object[] row : rows) if (row[0] != null) total += (int) row[1];
            for (int rolls = 1 + rand.nextInt(4); rolls > 0; rolls--) {
                int pick = rand.nextInt(total);
                for (Object[] row : rows) {
                    if (row[0] == null || (pick -= (int) row[1]) >= 0) continue;
                    ItemStack stack = row[0] instanceof ItemStack s ? s.copy()
                        : row[0] instanceof Block b ? new ItemStack(b) : new ItemStack((Item) row[0]);
                    stack.stackSize = Math
                        .min(stack.getMaxStackSize(), (int) row[2] + rand.nextInt((int) row[3] - (int) row[2] + 1));
                    if (Content.available(stack))
                        chest.setInventorySlotContents(rand.nextInt(chest.getSizeInventory()), stack);
                    break;
                }
            }
        }
    }

    private static Object[] row(Object item, int weight, int least, int most) {
        return new Object[] { item, weight, least, most };
    }

    private static Object[] row(Object item, int weight) {
        return row(item, weight, 1, 1);
    }

    static void food(IInventory chest, Random rand, boolean jungle) {
        (jungle
            ? new Table(
                row(Items.apple, 30),
                row(Blocks.web, 15),
                row(Items.porkchop, 5),
                row(Items.beef, 5),
                row(Items.chicken, 5),
                row(Items.rotten_flesh, 60),
                row(Items.melon, 46, 1, 7),
                row(Items.wheat_seeds, 45),
                row(Items.melon_seeds, 25, 1, 5),
                row(Items.potato, 10, 1, 4),
                row(Items.carrot, 10, 1, 4),
                row(Blocks.deadbush, 5),
                row(Items.reeds, 45),
                row(Items.egg, 15),
                row(new ItemStack(Blocks.sapling, 1, 3), 55),
                row(new ItemStack(Items.dye, 1, 2), 60, 1, 5),
                row(Items.bone, 20),
                row(new ItemStack(Items.skull), 3))
            : new Table(
                row(Items.apple, 10, 1, 2),
                row(Blocks.web, 15, 1, 6),
                row(Items.porkchop, 5, 1, 3),
                row(Items.beef, 5, 1, 3),
                row(Items.chicken, 5, 1, 3),
                row(Items.rotten_flesh, 60, 1, 10),
                row(Blocks.pumpkin, 25, 1, 3),
                row(Items.wheat_seeds, 35, 1, 10),
                row(Items.pumpkin_seeds, 15, 1, 5),
                row(Items.potato, 5, 1, 2),
                row(Items.carrot, 5, 1, 2),
                row(Blocks.deadbush, 55, 1, 3),
                row(Items.reeds, 25, 1, 3),
                row(Items.egg, 5),
                row(new ItemStack(Blocks.sapling, 1, 4), 5),
                row(Items.bone, 20, 1, 9),
                row(new ItemStack(Items.skull), 3),
                row(Blocks.red_mushroom, 35, 1, 5),
                row(Blocks.brown_mushroom, 35, 1, 5))).fill(chest, rand);
    }

    static void treasure(IInventory chest, Random rand) {
        new Table(
            row(CommonProxy.manuscript, 20, 1, 6),
            row(Blocks.web, 15, 1, 6),
            row(Items.gold_nugget, 12, 1, 16),
            row(find("silver_nugget", "nuggetSilver", 1), 12, 1, 16),
            row(find("silver_ingot", "ingotSilver", 1), 4, 1, 3),
            row(Items.gold_ingot, 4, 1, 3),
            row(Items.book, 12, 1, 3),
            row(Items.bone, 20, 1, 9),
            row(Items.diamond, 2),
            row(new ItemStack(Items.skull), 3)).fill(chest, rand);
    }

    static void trash(IInventory chest, Random rand) {
        new Table(
            row(CommonProxy.manuscript, 5),
            row(Blocks.web, 45, 1, 6),
            row(Items.book, 5),
            row(Items.bone, 30, 1, 9),
            row(Items.diamond, 5),
            row(Items.emerald, 5),
            row(find("sapphire_gem", "gemSapphire", 1), 5),
            row(Items.coal, 5),
            row(Items.redstone, 7, 1, 5),
            row(Blocks.gold_ore, 5),
            row(Blocks.iron_ore, 5),
            row(find("silver_ore", "oreSilver", 1), 5),
            row(new ItemStack(Items.dye, 1, 15), 7, 1, 5),
            row(Blocks.cobblestone, 60, 1, 32),
            row(Blocks.dirt, 60, 1, 32),
            row(Blocks.sand, 60, 1, 32),
            row(Blocks.mossy_cobblestone, 30, 1, 16)).fill(chest, rand);
    }
}
