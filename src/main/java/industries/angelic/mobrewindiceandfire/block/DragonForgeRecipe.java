package industries.angelic.mobrewindiceandfire.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Dragonsteel;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** The core, automation and NEI all read the same ordered recipes. */
public final class DragonForgeRecipe {

    private static final Map<Element, List<DragonForgeRecipe>> RECIPES = new EnumMap<>(Element.class);
    private static final Map<Element, DragonForgeRecipe> BYPRODUCTS = new EnumMap<>(Element.class);

    public final Ingredient input, reagent;
    public final int ticks;
    private final ItemStack output;

    public DragonForgeRecipe(Ingredient input, Ingredient reagent, ItemStack output, int ticks) {
        if (ticks < 1) throw new IllegalArgumentException("Forge time must be positive");
        if (output == null || output.getItem() == null
            || output.getItemDamage() == OreDictionary.WILDCARD_VALUE
            || output.stackSize < 1
            || output.stackSize > Math.min(64, output.getMaxStackSize()))
            throw new IllegalArgumentException("Expected a concrete output that fits in one stack");
        if (!Content.available(output)) throw new IllegalArgumentException("The output item is disabled");
        this.input = input;
        this.reagent = reagent;
        this.output = output.copy();
        this.ticks = ticks;
    }

    public ItemStack output() {
        return output.copy();
    }

    boolean fits(ItemStack stack) {
        return stack == null || stack.isItemEqual(output) && ItemStack.areItemStackTagsEqual(stack, output)
            && stack.stackSize <= Math.min(64, stack.getMaxStackSize()) - output.stackSize;
    }

    public static final class Ingredient {

        public final int count;
        private final Predicate<ItemStack> accepts;
        private final Supplier<ItemStack[]> examples;

        public Ingredient(int count, Predicate<ItemStack> accepts, Supplier<ItemStack[]> examples) {
            if (count < 1 || count > 64) throw new IllegalArgumentException("Expected 1 to 64 items per input");
            this.count = count;
            this.accepts = accepts;
            this.examples = examples;
        }

        public boolean accepts(ItemStack stack) {
            return stack != null && Content.available(stack) && count <= stack.getMaxStackSize() && accepts.test(stack);
        }

        public ItemStack[] examples() {
            ItemStack[] stacks = examples.get();
            for (int i = 0; i < stacks.length; i++) {
                stacks[i] = stacks[i].copy();
                stacks[i].stackSize = count;
            }
            return stacks;
        }
    }

    private static final Ingredient IRON = new Ingredient(1, DragonForgeRecipe::iron, () -> {
        List<ItemStack> ores = new ArrayList<>(OreDictionary.getOres("ingotIron"));
        if (ores.stream()
            .noneMatch(s -> s.getItem() == Items.iron_ingot)) ores.add(new ItemStack(Items.iron_ingot));
        return ores.toArray(new ItemStack[0]);
    });

    public static void registerDefaults() {
        for (Element e : Element.values()) {
            if (!Content.forge(e)) continue;
            int i = e.ordinal();
            Ingredient blood = new Ingredient(
                1,
                s -> s.getItem() == DragonItems.blood[i],
                () -> new ItemStack[] { new ItemStack(DragonItems.blood[i]) });
            if (Content.active(Dragonsteel.ingot[i]) && Content.active(DragonItems.blood[i])) {
                ItemStack ingot = new ItemStack(Dragonsteel.ingot[i]);
                RECIPES.put(
                    e,
                    Collections.singletonList(new DragonForgeRecipe(IRON, blood, ingot, DragonForge.Core.DURATION)));
            }
            Block rest = e == Element.ICE ? DragonBlocks.dragonIce : DragonBlocks.ash;
            if (Content.active(rest)) BYPRODUCTS.put(e, new DragonForgeRecipe(null, null, new ItemStack(rest), 100));
        }
    }

    private static boolean iron(ItemStack stack) {
        if (stack.getItem() == Items.iron_ingot) return true;
        for (int id : OreDictionary.getOreIDs(stack)) if ("ingotIron".equals(OreDictionary.getOreName(id))) return true;
        return false;
    }

    public static List<DragonForgeRecipe> recipes(Element element) {
        return RECIPES.getOrDefault(element, Collections.emptyList());
    }

    public static void replace(Element element, List<DragonForgeRecipe> recipes) {
        RECIPES.put(element, Collections.unmodifiableList(new ArrayList<>(recipes)));
    }

    static boolean accepts(Element element, int slot, ItemStack stack) {
        if (slot != 0 && slot != 1) return false;
        boolean burn = slot == 0 && DragonConfig.forgeByproducts;
        for (DragonForgeRecipe recipe : recipes(element)) {
            if ((slot == 0 ? recipe.input : recipe.reagent).accepts(stack)) return true;
            // Hoppers try the left slot first. Keep a reagent out of the byproduct recipe.
            if (burn && recipe.reagent.accepts(stack)) burn = false;
        }
        return burn;
    }

    static DragonForgeRecipe find(Element element, ItemStack input, ItemStack reagent) {
        if (input == null || input.stackSize <= 0 || !Content.forge(element)) return null;
        for (DragonForgeRecipe recipe : recipes(element)) {
            if (!recipe.input.accepts(input)) continue;
            // Preserve the original iron-only byproduct. Wait for the second slot on scripted recipes.
            if (reagent == null && recipe.input != IRON) return null;
            if (!recipe.reagent.accepts(reagent)) continue;
            // A hopper may still be filling either slot. Never burn a partial batch.
            return input.stackSize >= recipe.input.count && reagent.stackSize >= recipe.reagent.count ? recipe : null;
        }
        return DragonConfig.forgeByproducts ? BYPRODUCTS.get(element) : null;
    }
}
