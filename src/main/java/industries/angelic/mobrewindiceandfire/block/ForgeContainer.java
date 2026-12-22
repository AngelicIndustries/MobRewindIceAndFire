package industries.angelic.mobrewindiceandfire.block;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public final class ForgeContainer extends Container {

    private final DragonForge.Core core;
    private int progress = -1;

    public ForgeContainer(EntityPlayer p, DragonForge.Core tile) {
        core = tile;
        for (int i = 0; i < 3; i++) {
            addSlotToContainer(new Slot(tile, i, i == 2 ? 148 : 68 + i * 18, i == 2 ? 35 : 34) {

                @Override
                public boolean isItemValid(ItemStack s) {
                    return inventory.isItemValidForSlot(getSlotIndex(), s);
                }
            });
        }
        for (int i = 0; i < 27; i++) addSlotToContainer(new Slot(p.inventory, 9 + i, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(p.inventory, i, 8 + i * 18, 142));
    }

    @Override
    public boolean canInteractWith(EntityPlayer p) {
        return core.isUseableByPlayer(p);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer p, int index) {
        Slot slot = getSlot(index);
        if (slot == null || !slot.getHasStack()) return null;
        ItemStack stack = slot.getStack(), copy = stack.copy();
        if (index < 3) {
            if (!mergeItemStack(stack, 3, 39, true)) return null;
        } else {
            int target = core.isItemValidForSlot(0, stack) ? 0 : 1;
            if (!core.isItemValidForSlot(target, stack) || !mergeItemStack(stack, target, target + 1, false))
                return null;
        }
        if (stack.stackSize == 0) slot.putStack(null);
        else slot.onSlotChanged();
        slot.onPickupFromSlot(p, stack);
        return copy;
    }

    @Override
    public void addCraftingToCrafters(ICrafting c) {
        super.addCraftingToCrafters(c);
        c.sendProgressBarUpdate(this, 0, core.progress());
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (progress == core.progress()) return;
        progress = core.progress();
        for (Object c : crafters) ((ICrafting) c).sendProgressBarUpdate(this, 0, progress);
    }

    @Override
    public void updateProgressBar(int id, int value) {
        if (id == 0) progress = value;
    }

    public int pixels() {
        return Math.max(0, progress) * 126 / DragonForge.Core.DURATION;
    }
}
