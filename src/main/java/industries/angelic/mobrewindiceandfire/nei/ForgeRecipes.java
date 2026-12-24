package industries.angelic.mobrewindiceandfire.nei;

import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import codechicken.nei.NEIServerUtils;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.TemplateRecipeHandler;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Dragonsteel;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** What each element's Dragonforge makes. */
public abstract class ForgeRecipes extends TemplateRecipeHandler {

    public static final class Fire extends ForgeRecipes {

        @Override
        Element element() {
            return Element.FIRE;
        }
    }

    public static final class Ice extends ForgeRecipes {

        @Override
        Element element() {
            return Element.ICE;
        }
    }

    public static final class Lightning extends ForgeRecipes {

        @Override
        Element element() {
            return Element.LIGHTNING;
        }
    }

    /** A method, as NEI's constructor already asks for the identifier. */
    abstract Element element();

    private final class Steel extends CachedRecipe {

        @Override
        public List<PositionedStack> getIngredients() {
            return java.util.Arrays.asList(
                new PositionedStack(new ItemStack(Items.iron_ingot), 63, 23),
                new PositionedStack(new ItemStack(DragonItems.blood[element().ordinal()]), 81, 23));
        }

        @Override
        public PositionedStack getResult() {
            return new PositionedStack(new ItemStack(ingot()), 143, 24);
        }

        @Override
        public List<PositionedStack> getOtherStacks() {
            return Collections.emptyList();
        }
    }

    private Item ingot() {
        return Dragonsteel.ingot[element().ordinal()];
    }

    private void add() {
        if (Content.forge(element()) && Content.active(ingot())) arecipes.add(new Steel());
    }

    @Override
    public void loadCraftingRecipes(String id, Object... results) {
        if (id.equals(getOverlayIdentifier())) add();
        else super.loadCraftingRecipes(id, results);
    }

    @Override
    public void loadCraftingRecipes(ItemStack result) {
        if (result.getItem() == ingot()) add();
    }

    @Override
    public void loadUsageRecipes(ItemStack used) {
        if (NEIServerUtils.areStacksSameTypeCrafting(new ItemStack(Items.iron_ingot), used)
            || used.getItem() == DragonItems.blood[element().ordinal()]) add();
    }

    @Override
    public void loadTransferRects() {
        transferRects.add(new RecipeTransferRect(new Rectangle(102, 22, 34, 18), getOverlayIdentifier()));
    }

    @Override
    public String getOverlayIdentifier() {
        return CommonProxy.ID + ".dragonforge_" + element().name;
    }

    @Override
    public String getRecipeName() {
        return StatCollector.translateToLocal("nei." + CommonProxy.ID + ".dragonforge_" + element().name);
    }

    @Override
    public String getGuiTexture() {
        return CommonProxy.ID + ":textures/gui/dragonforge_" + element().name + ".png";
    }

    @Override
    public int recipiesPerPage() {
        return 1;
    }

    @Override
    public void drawExtras(int recipe) {
        // The breath crosses the forge from the left.
        drawProgressBar(7, 12, 0, 166, 128, 38, 200, 0);
    }
}
