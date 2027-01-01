package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.block.DragonForge;
import industries.angelic.mobrewindiceandfire.block.DragonForgeRecipe;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import minetweaker.MineTweakerImplementationAPI;

/** The real scripts/dragonforge.zs fixture, loaded with -PwithModTweaker. */
public final class DragonForgeGameTests {

    private DragonForgeGameTests() {}

    private static void checkScripts(TestContext t) {
        t.check(
            DragonForgeRecipe.recipes(Element.ICE)
                .isEmpty(),
            "removeAll missed the ice recipe");
        t.check(
            DragonForgeRecipe.recipes(Element.FIRE)
                .size() == 1,
            "expected one replacement fire recipe");
        t.check(
            DragonForgeRecipe.recipes(Element.LIGHTNING)
                .size() == 2,
            "lightning defaults or reload are broken");
        DragonForgeRecipe recipe = DragonForgeRecipe.recipes(Element.LIGHTNING)
            .get(0);
        t.check(recipe.ticks == 1000, "wrong default duration");
        t.check(
            !recipe.input.accepts(new ItemStack(Items.coal)) && recipe.input.accepts(new ItemStack(Items.coal, 1, 1)),
            "lost ingredient metadata");
    }

    @GameTest
    public static void scriptedBatch(TestContext t) {
        checkScripts(t);
        MineTweakerImplementationAPI.reload();
        checkScripts(t);
        DragonForge.Core core = DragonsGameTests.forge(t, Element.FIRE);
        MovingObjectPosition port = new MovingObjectPosition(
            core.xCoord,
            core.yCoord,
            core.zCoord - 1,
            2,
            net.minecraft.util.Vec3.createVectorHelper(0, 0, 0));
        java.util.function.BooleanSupplier heat = () -> DragonForge.heat(t.world(), port, Element.FIRE);
        t.check(!core.isItemValidForSlot(1, new ItemStack(DragonItems.blood[0])), "removed blood recipe accepted");
        t.check(core.isItemValidForSlot(1, new ItemStack(Items.redstone)), "single hopper item rejected");
        t.check(!core.isItemValidForSlot(0, new ItemStack(Items.redstone)), "hopper would burn reagent in first slot");
        core.setInventorySlotContents(0, new ItemStack(Items.gold_ingot));
        t.check(!heat.getAsBoolean(), "burned input while waiting for reagent");
        core.setInventorySlotContents(1, new ItemStack(Items.redstone, 4));
        t.check(!heat.getAsBoolean(), "burned partial input");
        core.setInventorySlotContents(0, new ItemStack(Items.gold_ingot, 5));
        core.setInventorySlotContents(2, new ItemStack(Items.diamond));
        t.check(!heat.getAsBoolean(), "merged with different NBT");
        ItemStack result = DragonForgeRecipe.recipes(Element.FIRE)
            .get(0)
            .output();
        result.stackSize = 61;
        core.setInventorySlotContents(2, result);
        t.check(!heat.getAsBoolean(), "output overflow");
        result.stackSize = 60;
        for (int i = 0; i < 10; i++) {
            t.check(heat.getAsBoolean(), "rejected valid batch");
            core.updateEntity();
            if (i < 9) t.check(core.shown() == (i + 1) * 100, "wrong progress");
        }
        t.check(core.getStackInSlot(0).stackSize == 3 && core.getStackInSlot(1).stackSize == 1, "wrong input counts");
        t.check(
            result.stackSize == 64 && result.getTagCompound()
                .getInteger("forged") == 1,
            "wrong output");
        t.sequence()
            .succeed();
    }
}
