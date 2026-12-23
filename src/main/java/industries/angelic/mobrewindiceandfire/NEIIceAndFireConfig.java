package industries.angelic.mobrewindiceandfire;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;

public final class NEIIceAndFireConfig implements IConfigureNEI {

    @Override
    public void loadConfig() {
        for (Item item : Content.disabledItems()) API.hideItem(new ItemStack(item, 1, OreDictionary.WILDCARD_VALUE));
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
