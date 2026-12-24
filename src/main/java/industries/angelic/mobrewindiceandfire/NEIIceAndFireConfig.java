package industries.angelic.mobrewindiceandfire;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.nei.ForgeRecipes;
import industries.angelic.mobrewindiceandfire.nei.InfoPages;

public final class NEIIceAndFireConfig implements IConfigureNEI {

    @Override
    public void loadConfig() {
        for (Item item : Content.disabledItems()) API.hideItem(new ItemStack(item, 1, OreDictionary.WILDCARD_VALUE));
        ForgeRecipes[] forges = { new ForgeRecipes.Fire(), new ForgeRecipes.Ice(), new ForgeRecipes.Lightning() };
        for (Element e : Element.values()) {
            if (!Content.forge(e)) continue;
            ForgeRecipes forge = forges[e.ordinal()];
            API.registerRecipeHandler(forge);
            API.registerUsageHandler(forge);
            API.addRecipeCatalyst(new ItemStack(Dragonsteel.core[e.ordinal()]), forge);
        }
        InfoPages info = new InfoPages();
        API.registerRecipeHandler(info);
        API.registerUsageHandler(info);
    }

    @Override
    public String getName() {
        return "Mob Rewind: Ice and Fire";
    }

    @Override
    public String getVersion() {
        return Tags.VERSION;
    }
}
