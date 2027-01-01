package industries.angelic.mobrewindiceandfire.nei;

import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import codechicken.nei.NEIServerUtils;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.TemplateRecipeHandler;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.block.DragonForgeRecipe;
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

    private final class Forging extends CachedRecipe {

        private final List<PositionedStack> ingredients;
        private final PositionedStack result;
        private final int ticks;

        Forging(ItemStack[] input, ItemStack[] reagent, ItemStack output, int ticks) {
            this.ticks = ticks;
            ingredients = java.util.Arrays
                .asList(new PositionedStack(input, 63, 23), new PositionedStack(reagent, 81, 23));
            result = new PositionedStack(output, 143, 24);
        }

        @Override
        public List<PositionedStack> getIngredients() {
            return getCycledIngredients(cycleticks / 20, ingredients);
        }

        @Override
        public PositionedStack getResult() {
            return result;
        }

        @Override
        public List<PositionedStack> getOtherStacks() {
            return Collections.emptyList();
        }
    }

    private void add(ItemStack output, ItemStack used) {
        if (!Content.forge(element())) return;
        for (DragonForgeRecipe recipe : DragonForgeRecipe.recipes(element())) {
            ItemStack result = recipe.output();
            if (output != null && !NEIServerUtils.areStacksSameTypeCrafting(result, output)) continue;
            if (used != null && !recipe.input.accepts(used) && !recipe.reagent.accepts(used)) continue;
            ItemStack[] input = recipe.input.examples(), reagent = recipe.reagent.examples();
            if (input.length > 0 && reagent.length > 0) arecipes.add(new Forging(input, reagent, result, recipe.ticks));
        }
    }

    @Override
    public void loadCraftingRecipes(String id, Object... results) {
        if (id.equals(getOverlayIdentifier())) add(null, null);
        else super.loadCraftingRecipes(id, results);
    }

    @Override
    public void loadCraftingRecipes(ItemStack result) {
        add(result, null);
    }

    @Override
    public void loadUsageRecipes(ItemStack used) {
        add(null, used);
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
    public void drawBackground(int recipe) {
        super.drawBackground(recipe);
        // The breath texture includes empty slots. Draw it underneath the ingredients.
        drawProgressBar(7, 12, 0, 166, 128, 38, 200, 0);
    }

    @Override
    public void drawExtras(int recipe) {
        int ticks = ((Forging) arecipes.get(recipe)).ticks;
        String time = StatCollector.translateToLocalFormatted("nei." + CommonProxy.ID + ".dragonforge_time", ticks);
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        font.drawString(time, (166 - font.getStringWidth(time)) / 2, 53, 0x404040);
    }
}
