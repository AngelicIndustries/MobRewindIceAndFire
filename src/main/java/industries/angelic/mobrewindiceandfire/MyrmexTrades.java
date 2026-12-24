package industries.angelic.mobrewindiceandfire;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;

import industries.angelic.mobrewindiceandfire.block.MyrmexLoot;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;

/** What each caste deals in. Resin of the colony's own kind is the money. */
public final class MyrmexTrades {

    private final Item resin;
    private final List<MerchantRecipe> list = new ArrayList<>();

    private MyrmexTrades(Item resin) {
        this.resin = resin;
    }

    private static ItemStack stack(Object what, int count) {
        if (what instanceof ItemStack s) {
            ItemStack copy = s.copy();
            copy.stackSize = count;
            return copy;
        }
        return what instanceof Block b ? new ItemStack(b, count) : new ItemStack((Item) what, count);
    }

    private void add(ItemStack in, ItemStack out, int uses) {
        if (!Content.available(in) || !Content.available(out)) return;
        // Only NBT sets a trade's own limit.
        NBTTagCompound n = new MerchantRecipe(in, out).writeToTags();
        n.setInteger("maxUses", uses);
        list.add(new MerchantRecipe(n));
    }

    /** It takes goods for one resin. */
    private MyrmexTrades buys(Object what, int count, int uses) {
        if (what != null) add(stack(what, count), new ItemStack(resin), uses);
        return this;
    }

    /** It gives goods for resin. */
    private MyrmexTrades sells(Object what, int count, int price, int uses) {
        if (what != null) add(new ItemStack(resin, price), stack(what, count), uses);
        return this;
    }

    /** Every trade of the first level, five at most, and three of the second. */
    @SuppressWarnings("unchecked")
    public static MerchantRecipeList offers(EntityMyrmex mob, Random rand) {
        MerchantRecipeList all = new MerchantRecipeList();
        for (int level = 0; level < 2; level++) {
            List<MerchantRecipe> list = new MyrmexTrades(MyrmexItems.resin[mob.jungle() ? 1 : 0])
                .fill(mob.caste, level, mob.jungle());
            int most = level == 0 ? 5 : 3;
            while (list.size() > most) list.remove(rand.nextInt(list.size()));
            all.addAll(list);
        }
        return all;
    }

    private List<MerchantRecipe> fill(EntityMyrmex.Caste caste, int level, boolean jungle) {
        ItemStack silverNugget = MyrmexLoot.find("silver_nugget", "nuggetSilver", 1),
            silver = MyrmexLoot.find("silver_ingot", "ingotSilver", 1),
            copper = MyrmexLoot.find("copper_ingot", "ingotCopper", 1),
            copperNugget = MyrmexLoot.find("copper_nugget", "nuggetCopper", 1);
        switch (caste) {
            case WORKER -> {
                if (level == 0) {
                    buys(Blocks.dirt, 64, 1);
                    if (jungle) sells(Items.melon, 20, 1, 3).sells(new ItemStack(Blocks.leaves, 1, 3), 64, 1, 5);
                    else buys(Blocks.sand, 64, 1).sells(Blocks.deadbush, 8, 2, 5);
                    buys(Items.bone, 10, 1);
                } else {
                    if (jungle) sells(Blocks.gold_ore, 15, 2, 3);
                    else sells(Blocks.iron_ore, 6, 1, 3);
                    buys(Items.sugar, 15, 2).sells(Items.stick, 64, 1, 5)
                        .sells(copperNugget, 4, 1, 12);
                }
            }
            case SOLDIER -> {
                if (level == 0) {
                    buys(Items.bone, 7, 1).buys(Items.feather, 16, 3)
                        .buys(Items.gunpowder, 5, 1)
                        .sells(Items.chicken, 2, 2, 12);
                    if (jungle) sells(Items.egg, 4, 1, 6).sells(silverNugget, 4, 1, 12);
                    else sells(silverNugget, 1, 4, 12);
                } else {
                    if (jungle) sells(Items.rotten_flesh, 15, 1, 6);
                    else sells(Blocks.cactus, 15, 1, 6);
                    sells(Items.gold_nugget, 4, 1, 6).sells(CommonProxy.trollTusk, 1, 6, 4)
                        .buys(DragonItems.bone, 6, 2);
                }
            }
            case SENTINEL -> {
                if (level == 0) buys(Items.spider_eye, 10, 2).buys(Items.poisonous_potato, 2, 1)
                    .buys(new ItemStack(Items.fish, 1, 3), 4, 2);
                else sells(Items.redstone, 5, 2, 5).sells(jungle ? Items.beef : Items.porkchop, 3, 2, 12)
                    .sells(new ItemStack(Items.skull), 1, 15, 2);
            }
            case ROYAL -> {
                if (level == 0) sells(CommonProxy.manuscript, 3, 1, 5).sells(CommonProxy.witherbone, 1, 3, 3)
                    .sells(Items.emerald, 1, 10, 3)
                    .sells(Items.quartz, 4, 2, 3);
                else sells(Items.golden_carrot, 1, 3, 2).sells(Items.magma_cream, 1, 5, 3)
                    .sells(Items.gold_ingot, 1, 3, 5)
                    .sells(silver, 1, 3, 5)
                    .sells(copper, 2, 2, 3)
                    .sells(Items.ender_pearl, 1, 8, 5);
            }
            case QUEEN -> {
                if (level == 0) sells(MyrmexItems.egg(jungle, 0), 1, 10, 10).sells(MyrmexItems.egg(jungle, 1), 1, 20, 8)
                    .sells(MyrmexItems.egg(jungle, 2), 1, 30, 5)
                    .sells(MyrmexItems.egg(jungle, 3), 1, 40, 3);
                else sells(MyrmexItems.egg(jungle, 4), 1, 60, 2).sells(Items.emerald, 1, 15, 9)
                    .sells(Items.diamond, 1, 25, 9);
            }
            default -> {}
        }
        return list;
    }
}
