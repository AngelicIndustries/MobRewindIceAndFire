package industries.angelic.mobrewindiceandfire;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.Mount;

/** A mount's saddle, chest, armor and saddlebags, or a dragon's banner and barding, laid out as in the original. */
public final class MountContainer extends Container {

    public static final int GUI = 30;
    private static final int[][] DRAGON = { { 8, 54 }, { 8, 18 }, { 8, 36 }, { 153, 18 }, { 153, 36 } };
    private static final int[] SADDLERY = { 18, 36, 52 };
    public final Mount mount;
    private final IInventory gear;
    private final int size;

    public static void open(EntityPlayer p, Mount mount) {
        if (!mount.worldObj.isRemote)
            p.openGui(MobRewindIceAndFire.instance, GUI, mount.worldObj, mount.getEntityId(), 0, 0);
    }

    static MountContainer of(EntityPlayer p, World world, int entity) {
        return world.getEntityByID(entity) instanceof Mount mount ? new MountContainer(p, mount) : null;
    }

    public MountContainer(EntityPlayer p, Mount mount) {
        this.mount = mount;
        boolean dragon = mount instanceof EntityIafDragon;
        size = dragon ? DRAGON.length : 18;
        // The server sends the contents to a screen's own copy.
        gear = mount.worldObj.isRemote ? new InventoryBasic("", false, size) : mount.gear();
        for (int i = 0; i < size; i++) {
            int x = dragon ? DRAGON[i][0] : i < 3 ? 8 : 80 + (i - 3) % 5 * 18;
            int y = dragon ? DRAGON[i][1] : i < 3 ? SADDLERY[i] : 18 + (i - 3) / 5 * 18;
            addSlotToContainer(new GearSlot(gear, i, x, y));
        }
        int top = dragon ? 132 : 84;
        for (int i = 0; i < 27; i++) addSlotToContainer(new Slot(p.inventory, 9 + i, 8 + i % 9 * 18, top + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(p.inventory, i, 8 + i * 18, top + 58));
    }

    private final class GearSlot extends Slot {

        GearSlot(IInventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            return mount.fits(getSlotIndex(), stack);
        }

        @Override
        public int getSlotStackLimit() {
            return size != 18 || getSlotIndex() < 3 ? 1 : super.getSlotStackLimit();
        }

        @Override
        @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
        public boolean func_111238_b() {
            return size != 18 || getSlotIndex() < 3 || mount.chested();
        }
    }

    @Override
    public boolean canInteractWith(EntityPlayer p) {
        return mount.isEntityAlive() && mount.owns(p) && mount.getDistanceSqToEntity(p) < 64;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer p, int index) {
        Slot slot = getSlot(index);
        if (slot == null || !slot.getHasStack()) return null;
        ItemStack stack = slot.getStack(), copy = stack.copy();
        if (index < size) {
            if (!mergeItemStack(stack, size, size + 36, true)) return null;
        } else {
            int single = size == 18 ? 3 : size, target = -1;
            for (int i = 0; i < single && target < 0; i++)
                if (!getSlot(i).getHasStack() && getSlot(i).isItemValid(stack)) target = i;
            if (target >= 0) getSlot(target).putStack(stack.splitStack(1));
            else if (size != 18 || !mount.chested() || !mergeItemStack(stack, 3, size, false)) return null;
        }
        if (stack.stackSize == 0) slot.putStack(null);
        else slot.onSlotChanged();
        slot.onPickupFromSlot(p, stack);
        return copy;
    }
}
