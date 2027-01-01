package industries.angelic.mobrewindiceandfire.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.item.ItemStack;

import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.block.DragonForge;
import industries.angelic.mobrewindiceandfire.block.DragonForgeRecipe;
import industries.angelic.mobrewindiceandfire.block.DragonForgeRecipe.Ingredient;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import minetweaker.IUndoableAction;
import minetweaker.MineTweakerAPI;
import minetweaker.api.item.IIngredient;
import minetweaker.api.item.IItemStack;
import minetweaker.api.minecraft.MineTweakerMC;
import stanhebben.zenscript.annotations.Optional;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenClass("mods.iceandfire.DragonForge")
public final class DragonForgeZen {

    private DragonForgeZen() {}

    public static void register() {
        MineTweakerAPI.registerClass(DragonForgeZen.class);
    }

    private static Ingredient ingredient(IIngredient value) {
        if (value == null || value.hasTransformers()
            || value.getItems() == null
            || value.getItems()
                .isEmpty())
            throw new IllegalArgumentException("Expected an item or nonempty ore entry without transformations");
        int count = value.getAmount();
        Ingredient ingredient = new Ingredient(count, stack -> {
            // IngredientStack checks equality, even when a hopper is inserting one item or the slot has surplus.
            ItemStack sample = stack.copy();
            sample.stackSize = count;
            return value.matches(MineTweakerMC.getIItemStack(sample));
        }, () -> MineTweakerMC.getExamples(value));
        for (ItemStack example : ingredient.examples()) if (count <= example.getMaxStackSize()) return ingredient;
        throw new IllegalArgumentException("Input does not fit in one stack");
    }

    @ZenMethod
    public static void addRecipe(String element, IItemStack output, IIngredient input, IIngredient reagent,
        @Optional(valueLong = DragonForge.Core.DURATION) int ticks) {
        change(element, "add " + output, recipes -> {
            if (output == null || output.hasTransformers())
                throw new IllegalArgumentException("Expected an output item");
            recipes.add(
                0,
                new DragonForgeRecipe(
                    ingredient(input),
                    ingredient(reagent),
                    MineTweakerMC.getItemStack(output),
                    ticks));
        });
    }

    @ZenMethod
    public static void removeRecipe(String element, IIngredient output) {
        change(element, "remove " + output, recipes -> {
            Ingredient filter = ingredient(output);
            recipes.removeIf(recipe -> filter.accepts(recipe.output()));
        });
    }

    @ZenMethod
    public static void removeAll(String element) {
        change(element, "remove all recipes", List::clear);
    }

    private static void change(String name, String operation, Consumer<List<DragonForgeRecipe>> edit) {
        for (Element element : Element.values()) {
            if (!element.name.equalsIgnoreCase(name)) continue;
            if (!Content.forge(element)) {
                MineTweakerAPI.logError("The " + name + " Dragonforge is disabled");
                return;
            }
            MineTweakerAPI.apply(new IUndoableAction() {

                private List<DragonForgeRecipe> previous;

                @Override
                public void apply() {
                    List<DragonForgeRecipe> old = DragonForgeRecipe.recipes(element);
                    List<DragonForgeRecipe> next = new ArrayList<>(old);
                    try {
                        edit.accept(next);
                        DragonForgeRecipe.replace(element, next);
                        previous = old;
                    } catch (IllegalArgumentException error) {
                        MineTweakerAPI.logError(describe() + " failed: " + error.getMessage());
                    }
                }

                @Override
                public boolean canUndo() {
                    return previous != null;
                }

                @Override
                public void undo() {
                    if (previous != null) DragonForgeRecipe.replace(element, previous);
                    previous = null;
                }

                @Override
                public String describe() {
                    return element.name + " Dragonforge: " + operation;
                }

                @Override
                public String describeUndo() {
                    return "Undo " + describe();
                }

                @Override
                public Object getOverrideKey() {
                    return null;
                }
            });
            return;
        }
        MineTweakerAPI.logError("Unknown Dragonforge element '" + name + "'. Expected fire, ice or lightning");
    }
}
