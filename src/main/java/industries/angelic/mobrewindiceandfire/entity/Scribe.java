package industries.angelic.mobrewindiceandfire.entity;

import java.util.Random;

import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;

import cpw.mods.fml.common.registry.VillagerRegistry;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.block.ScribeHouse;

/** A villager profession. He adds two trades a level, as in the original, and never repeats one. */
public final class Scribe implements VillagerRegistry.IVillageTradeHandler {

    public static final ResourceLocation SKIN = new ResourceLocation(
        CommonProxy.ID,
        "textures/entity/villager/scribe.png");
    private static final String TOLD = "IafScribeTrades";

    /** Level, what he takes, how many, what he gives, how many, how often. Other items may not exist here. */
    private static final Object[][] TRADES = { { 1, "emerald", 1, "manuscript", 4, 25 },
        { 1, "bookshelf", 3, "emerald", 1, 8 }, { 1, "paper", 15, "emerald", 2, 4 }, { 1, "ash", 10, "emerald", 1, 8 },
        { 2, "silver_ingot", 5, "emerald", 1, 3 }, { 2, "fire_lily", 8, "emerald", 1, 3 },
        { 2, "lightning_lily", 7, "emerald", 3, 2 }, { 2, "emerald", 3, "frost_lily", 4, 3 },
        { 2, "emerald", 2, "dragon_ice_spikes", 7, 2 }, { 2, "sapphire_gem", 1, "emerald", 2, 30 },
        { 2, "emerald", 2, "pixie_jar", 1, 3 }, { 2, "emerald", 2, "myrmex_desert_resin", 1, 40 },
        { 2, "emerald", 2, "myrmex_jungle_resin", 1, 40 }, { 2, "etfuturum:amethyst_shard", 1, "emerald", 3, 20 },
        { 3, "dragonbone", 6, "emerald", 1, 7 }, { 3, "chain", 2, "emerald", 3, 4 },
        { 3, "emerald", 6, "pixie_dust", 2, 8 }, { 3, "emerald", 6, "fire_dragon_flesh", 2, 8 },
        { 3, "emerald", 7, "ice_dragon_flesh", 1, 8 }, { 3, "emerald", 8, "lightning_dragon_flesh", 1, 8 },
        { 4, "emerald", 10, "dragonbone", 2, 20 }, { 4, "emerald", 4, "shiny_scales", 1, 5 },
        { 4, "dread_shard", 5, "emerald", 1, 10 }, { 4, "emerald", 8, "stymphalian_bird_feather", 12, 3 },
        { 4, "emerald", 4, "troll_tusk", 12, 7 }, { 5, "emerald", 15, "sea_serpent_tooth", 3, 20 },
        { 5, "emerald", 12, "hydra_fang", 1, 20 }, { 5, "ectoplasm", 6, "emerald", 1, 7 } };

    public static void register() {
        if (!Content.scribes) return;
        VillagerRegistry registry = VillagerRegistry.instance();
        registry.registerVillagerId(Config.scribeId);
        registry.registerVillageTradeHandler(Config.scribeId, new Scribe());
        ScribeHouse.register();
    }

    private static ItemStack stack(Object name, Object count) {
        String id = (String) name;
        Object item = id.contains(":") ? null : Item.itemRegistry.getObject(CommonProxy.ID + ":" + id);
        if (item == null) item = Item.itemRegistry.getObject(id);
        return item instanceof Item found && Content.active(found) ? new ItemStack(found, (int) count) : null;
    }

    private static MerchantRecipe trade(int i) {
        Object[] t = TRADES[i];
        ItemStack buy = stack(t[1], t[2]), sell = stack(t[3], t[4]);
        if (buy == null || sell == null) return null;
        MerchantRecipe recipe = new MerchantRecipe(buy, null, sell);
        // A recipe starts with seven uses.
        recipe.func_82783_a((int) t[5] - 7);
        return recipe;
    }

    @Override
    public void manipulateTradesForVillager(EntityVillager villager, MerchantRecipeList list, Random random) {
        int told = villager.getEntityData()
            .getInteger(TOLD);
        int level = 1 + Integer.bitCount(told) / 2;
        int chosen = -1, seen = 0;
        // Go on to the next level when this one has nothing left to offer.
        for (; level <= 5 && chosen < 0; level++) for (int i = 0; i < TRADES.length; i++)
            if ((int) TRADES[i][0] == level && (told & 1 << i) == 0 && trade(i) != null && random.nextInt(++seen) == 0)
                chosen = i;
        for (int i = 0; i < TRADES.length && chosen < 0; i++)
            if ((told & 1 << i) == 0 && trade(i) != null && random.nextInt(++seen) == 0) chosen = i;
        if (chosen < 0) {
            list.add(new MerchantRecipe(new ItemStack(Items.paper, 15), new ItemStack(Items.emerald, 2)));
            return;
        }
        villager.getEntityData()
            .setInteger(TOLD, told | 1 << chosen);
        list.add(trade(chosen));
    }
}
