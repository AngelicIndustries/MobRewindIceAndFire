package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;

/** What a mount wears and carries: saddle, chest, armor, then what is in the chest. */
final class MountGear extends InventoryBasic {

    static final int SADDLE = 0, CHEST = 1, ARMOR = 2, BAGS = 3, SIZE = 18;
    private final Mount mount;

    MountGear(Mount mount) {
        super("container.mobrewindiceandfire.bags", false, SIZE);
        this.mount = mount;
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return mount.isEntityAlive() && mount.owns(player) && mount.getDistanceSqToEntity(player) < 64;
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return mount.fits(slot, stack);
    }

    @Override
    public void markDirty() {
        super.markDirty();
        mount.syncGear();
    }

    /** Puts a stack anywhere in the bags and returns whether all of it fitted in one empty slot. */
    boolean stow(ItemStack stack) {
        for (int i = BAGS; i < SIZE; i++) if (getStackInSlot(i) == null) {
            setInventorySlotContents(i, stack);
            return true;
        }
        return false;
    }

    void drop(int from) {
        for (int i = from; i < SIZE; i++) {
            ItemStack stack = getStackInSlotOnClosing(i);
            if (stack != null) mount.entityDropItem(stack, 0);
        }
    }
}
