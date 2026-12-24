package industries.angelic.mobrewindiceandfire.block;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;

/** A stand that shows one stack of anything. */
public final class Podium extends BlockContainer {

    public static final int GUI = 10;
    public static final String[] WOODS = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak" };
    public static final Podium[] PODIUMS = new Podium[WOODS.length];
    /** Set by the client, which draws the legs. */
    public static int renderId;

    private final int wood;

    private Podium(int wood) {
        super(Material.wood);
        this.wood = wood;
        setHardness(2);
        setStepSound(soundTypeWood);
        setLightOpacity(0);
        setCreativeTab(CreativeTabs.tabDecorations);
        setBlockName(CommonProxy.ID + ".podium_" + WOODS[wood]);
        setBlockBounds(.125F, 0, .125F, .875F, 23 / 16F, .875F);
    }

    public static void register() {
        GameRegistry.registerTileEntity(Stand.class, CommonProxy.ID + ":podium");
        for (int i = 0; i < WOODS.length; i++) {
            Podium podium = PODIUMS[i] = new Podium(i);
            GameRegistry.registerBlock(podium, "podium_" + WOODS[i]);
            if (Content.allowBlock(Content.podiums, podium) && Content.recipes) GameRegistry.addRecipe(
                new ItemStack(podium),
                "SPS",
                " P ",
                "SPS",
                'S',
                new ItemStack(Blocks.wooden_slab, 1, i),
                'P',
                new ItemStack(Blocks.planks, 1, i));
        }
    }

    @Override
    public TileEntity createNewTileEntity(World w, int meta) {
        return new Stand();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(net.minecraft.client.renderer.texture.IIconRegister icons) {}

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return Blocks.planks.getIcon(side, wood);
    }

    @Override
    public int getRenderType() {
        return renderId;
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    // The renderer changes the bounds while it draws. Collision and selection always get the whole podium.
    @Override
    public void setBlockBoundsBasedOnState(IBlockAccess w, int x, int y, int z) {
        setBlockBounds(.125F, 0, .125F, .875F, 23 / 16F, .875F);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void addCollisionBoxesToList(World w, int x, int y, int z, AxisAlignedBB mask,
        @SuppressWarnings("rawtypes") List list, Entity e) {
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x + .125, y, z + .125, x + .875, y + 23 / 16D, z + .875);
        if (mask.intersectsWith(box)) list.add(box);
    }

    @Override
    public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float dx, float dy,
        float dz) {
        if (p.isSneaking()) return false;
        if (!w.isRemote) p.openGui(MobRewindIceAndFire.instance, GUI, w, x, y, z);
        return true;
    }

    @Override
    public void breakBlock(World w, int x, int y, int z, Block old, int meta) {
        if (!w.isRemote && w.getTileEntity(x, y, z) instanceof Stand stand && stand.item != null) {
            w.spawnEntityInWorld(new EntityItem(w, x + .5, y + 1, z + .5, stand.item));
            stand.item = null;
        }
        super.breakBlock(w, x, y, z, old, meta);
    }

    public static final class Stand extends TileEntity implements ISidedInventory {

        private ItemStack item;

        @Override
        public boolean canUpdate() {
            return false;
        }

        public ItemStack shown() {
            return item;
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            item = tag.hasKey("Item") ? ItemStack.loadItemStackFromNBT(tag.getCompoundTag("Item")) : null;
        }

        @Override
        public void writeToNBT(NBTTagCompound tag) {
            super.writeToNBT(tag);
            if (item != null) tag.setTag("Item", item.writeToNBT(new NBTTagCompound()));
        }

        @Override
        public Packet getDescriptionPacket() {
            NBTTagCompound tag = new NBTTagCompound();
            writeToNBT(tag);
            return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
        }

        @Override
        public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
            readFromNBT(packet.func_148857_g());
        }

        @Override
        public void markDirty() {
            super.markDirty();
            if (worldObj != null && !worldObj.isRemote) worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
        }

        @Override
        public AxisAlignedBB getRenderBoundingBox() {
            return AxisAlignedBB.getBoundingBox(xCoord, yCoord, zCoord, xCoord + 1, yCoord + 3, zCoord + 1);
        }

        @Override
        public int getSizeInventory() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return item;
        }

        @Override
        public ItemStack decrStackSize(int slot, int count) {
            if (item == null) return null;
            ItemStack taken = item.splitStack(Math.min(count, item.stackSize));
            if (item.stackSize <= 0) item = null;
            markDirty();
            return taken;
        }

        @Override
        public ItemStack getStackInSlotOnClosing(int slot) {
            return null;
        }

        @Override
        public void setInventorySlotContents(int slot, ItemStack stack) {
            item = stack;
            markDirty();
        }

        @Override
        public String getInventoryName() {
            return "container." + CommonProxy.ID + ".podium";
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
        public boolean isUseableByPlayer(EntityPlayer p) {
            return worldObj.getTileEntity(xCoord, yCoord, zCoord) == this
                && p.getDistanceSq(xCoord + .5, yCoord + .5, zCoord + .5) <= 64;
        }

        @Override
        public void openInventory() {}

        @Override
        public void closeInventory() {}

        // Hoppers leave the exhibit alone.
        @Override
        public boolean isItemValidForSlot(int slot, ItemStack stack) {
            return false;
        }

        @Override
        public int[] getAccessibleSlotsFromSide(int side) {
            return new int[1];
        }

        @Override
        public boolean canInsertItem(int slot, ItemStack stack, int side) {
            return false;
        }

        @Override
        public boolean canExtractItem(int slot, ItemStack stack, int side) {
            return false;
        }
    }

    public static final class Menu extends Container {

        private final Stand stand;

        public Menu(InventoryPlayer inventory, Stand stand) {
            this.stand = stand;
            addSlotToContainer(new Slot(stand, 0, 80, 20));
            for (int i = 0; i < 27; i++)
                addSlotToContainer(new Slot(inventory, 9 + i, 8 + i % 9 * 18, 51 + i / 9 * 18));
            for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(inventory, i, 8 + i * 18, 109));
        }

        @Override
        public boolean canInteractWith(EntityPlayer p) {
            return stand.isUseableByPlayer(p);
        }

        @Override
        public ItemStack transferStackInSlot(EntityPlayer p, int index) {
            Slot slot = getSlot(index);
            if (slot == null || !slot.getHasStack()) return null;
            ItemStack stack = slot.getStack(), copy = stack.copy();
            if (index == 0 ? !mergeItemStack(stack, 1, 37, true) : !mergeItemStack(stack, 0, 1, false)) return null;
            if (stack.stackSize == 0) slot.putStack(null);
            else slot.onSlotChanged();
            return copy;
        }
    }
}
