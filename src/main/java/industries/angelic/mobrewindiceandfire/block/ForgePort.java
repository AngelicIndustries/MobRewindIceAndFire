package industries.angelic.mobrewindiceandfire.block;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import industries.angelic.mobrewindiceandfire.Dragonsteel;

// The port exposes the core inventory to hoppers without storing a second copy of the items.
public final class ForgePort extends TileEntity implements ISidedInventory {

    private static final int[] SLOTS = { 0, 1, 2 };

    @Override
    public boolean canUpdate() {
        return false;
    }

    private DragonForge.Core core() {
        for (ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
            if (d.offsetY != 0) continue;
            int x = xCoord - d.offsetX, z = zCoord - d.offsetZ;
            if (worldObj.blockExists(x, yCoord, z)
                && worldObj.getTileEntity(x, yCoord, z) instanceof DragonForge.Core tile
                && getBlockType() == Dragonsteel.input[tile.element()
                    .ordinal()]
                && tile.port() == d) return tile;
        }
        return null;
    }

    @Override
    public int[] getAccessibleSlotsFromSide(int side) {
        return SLOTS;
    }

    @Override
    public boolean canInsertItem(int i, ItemStack s, int side) {
        return isItemValidForSlot(i, s);
    }

    @Override
    public boolean canExtractItem(int i, ItemStack s, int side) {
        return i == 2;
    }

    @Override
    public int getSizeInventory() {
        return 3;
    }

    @Override
    public ItemStack getStackInSlot(int i) {
        DragonForge.Core c = core();
        return c == null ? null : c.getStackInSlot(i);
    }

    @Override
    public ItemStack decrStackSize(int i, int amount) {
        DragonForge.Core c = core();
        return c == null ? null : c.decrStackSize(i, amount);
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int i) {
        DragonForge.Core c = core();
        return c == null ? null : c.getStackInSlotOnClosing(i);
    }

    @Override
    public void setInventorySlotContents(int i, ItemStack s) {
        DragonForge.Core c = core();
        if (c != null) c.setInventorySlotContents(i, s);
    }

    @Override
    public void markDirty() {
        super.markDirty();
        DragonForge.Core c = core();
        if (c != null) c.markDirty();
    }

    @Override
    public String getInventoryName() {
        return "container.mobrewindiceandfire.dragonforge";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return false;
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return false;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int i, ItemStack s) {
        DragonForge.Core c = core();
        return c != null && c.isItemValidForSlot(i, s);
    }
}
