package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

/** The banner a dragon carries and its barding, head to tail, as an inventory over its equipment slots. */
final class DragonGear implements IInventory {

    private final EntityIafDragon dragon;

    DragonGear(EntityIafDragon dragon) {
        this.dragon = dragon;
    }

    static int equipment(int slot) {
        return slot == 0 ? 0 : 5 - slot;
    }

    @Override
    public int getSizeInventory() {
        return 5;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return dragon.getEquipmentInSlot(equipment(slot));
    }

    @Override
    public ItemStack decrStackSize(int slot, int count) {
        return getStackInSlotOnClosing(slot);
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        ItemStack stack = getStackInSlot(slot);
        setInventorySlotContents(slot, null);
        return stack;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        dragon.setCurrentItemOrArmor(equipment(slot), stack);
        dragon.setEquipmentDropChance(equipment(slot), 2);
    }

    @Override
    public String getInventoryName() {
        return dragon.getCommandSenderName();
    }

    @Override
    public boolean hasCustomInventoryName() {
        return true;
    }

    @Override
    public int getInventoryStackLimit() {
        return 1;
    }

    @Override
    public void markDirty() {}

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return dragon.isEntityAlive() && dragon.owns(player) && dragon.getDistanceSqToEntity(player) < 64;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return dragon.fits(slot, stack);
    }
}
