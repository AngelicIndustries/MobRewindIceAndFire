package industries.angelic.mobrewindiceandfire.nei;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.TemplateRecipeHandler;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;

/** A few words on things no recipe explains. An item has a page if the language file has a text for it. */
public final class InfoPages extends TemplateRecipeHandler {

    private final class Page extends CachedRecipe {

        final PositionedStack stack;
        final String text;

        Page(ItemStack stack, String text) {
            this.stack = new PositionedStack(new ItemStack(stack.getItem(), 1, stack.getItemDamage()), 75, 4, false);
            this.text = text;
        }

        @Override
        public PositionedStack getResult() {
            return stack;
        }
    }

    private void add(ItemStack stack) {
        Item item = stack.getItem();
        String name = Item.itemRegistry.getNameForObject(item);
        if (name == null || !name.startsWith(CommonProxy.ID + ":") || !Content.active(item)) return;
        name = name.substring(name.indexOf(':') + 1);
        String key = "nei." + CommonProxy.ID + ".info.";
        for (String kind : new String[] { "dragonegg", "blood", "skull", "stew" }) if (name.contains(kind)) name = kind;
        if (StatCollector.canTranslate(key + name))
            arecipes.add(new Page(stack, StatCollector.translateToLocal(key + name)));
    }

    @Override
    public void loadCraftingRecipes(ItemStack result) {
        add(result);
    }

    @Override
    public void loadUsageRecipes(ItemStack used) {
        add(used);
    }

    @Override
    public String getOverlayIdentifier() {
        return CommonProxy.ID + ".info";
    }

    @Override
    public String getRecipeName() {
        return StatCollector.translateToLocal("nei." + CommonProxy.ID + ".info");
    }

    @Override
    public String getGuiTexture() {
        return "nei:textures/gui/recipebg.png";
    }

    @Override
    public int recipiesPerPage() {
        return 1;
    }

    @Override
    public void drawBackground(int recipe) {}

    @Override
    public void drawExtras(int recipe) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int y = 28;
        for (Object line : (List<?>) font.listFormattedStringToWidth(((Page) arecipes.get(recipe)).text, 148)) {
            font.drawString((String) line, 3, y, 0x404040);
            y += font.FONT_HEIGHT + 1;
        }
    }
}
