package industries.angelic.mobrewindiceandfire.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.OreDictionary;

import com.mitchej123.supernova.api.ColoredLightSource;
import com.mitchej123.supernova.api.PackedColorLight;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Dragonsteel;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

@cpw.mods.fml.common.Optional.Interface(modid = "supernova", iface = "com.mitchej123.supernova.api.ColoredLightSource")
public final class DragonForge extends Block implements ColoredLightSource {

    @Override
    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    public int getColoredLightEmission(int meta) {
        if (!Content.coloredLights || !Content.forge(element) || meta != 1) return 0;
        return switch (element) {
            case FIRE -> PackedColorLight.pack(13, 5, 1);
            case ICE -> PackedColorLight.pack(3, 10, 13);
            case LIGHTNING -> PackedColorLight.pack(10, 4, 13);
        };
    }

    private final Element element;
    private final boolean core;

    @SideOnly(Side.CLIENT)
    private IIcon lit;

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister icons) {
        super.registerBlockIcons(icons);
        String state = core ? "core" : this == Dragonsteel.input[element.ordinal()] ? "input_active" : "brick_grill";
        lit = icons.registerIcon(CommonProxy.ID + ":dragonforge_" + element.name + "_" + state);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return meta == 1 && side > 1 ? lit : blockIcon;
    }

    public DragonForge(Element e, boolean core) {
        super(Material.rock);
        element = e;
        this.core = core;
    }

    @Override
    public boolean hasComparatorInputOverride() {
        return core;
    }

    @Override
    public int getComparatorInputOverride(World w, int x, int y, int z, int side) {
        return net.minecraft.inventory.Container.calcRedstoneFromInventory((IInventory) w.getTileEntity(x, y, z));
    }

    @Override
    public boolean hasTileEntity(int meta) {
        return core || this == Dragonsteel.input[element.ordinal()];
    }

    @Override
    public TileEntity createTileEntity(World world, int meta) {
        return core ? new Core() : hasTileEntity(meta) ? new ForgePort() : null;
    }

    @Override
    public void breakBlock(World w, int x, int y, int z, Block old, int meta) {
        if (core && !w.isRemote && w.getTileEntity(x, y, z) instanceof Core tile) {
            tile.lights(false);
            for (int i = 0; i < 3; i++) {
                ItemStack stack = tile.getStackInSlotOnClosing(i);
                if (stack != null) w.spawnEntityInWorld(new EntityItem(w, x + .5, y + .5, z + .5, stack));
            }
        }
        super.breakBlock(w, x, y, z, old, meta);
    }

    @Override
    public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float a, float b, float c) {
        if (p.isSneaking() || p.getHeldItem() != null && p.getHeldItem()
            .getItem() instanceof net.minecraft.item.ItemBlock) return false;
        if (w.isRemote) return true;
        for (int i = x - 1; i <= x + 1; i++) for (int j = y - 1; j <= y + 1; j++) for (int k = z - 1; k <= z + 1; k++) {
            if (!w.blockExists(i, j, k) || w.getBlock(i, j, k) != Dragonsteel.core[element.ordinal()]) continue;
            if (w.getTileEntity(i, j, k) instanceof Core tile && (core || tile.port() != null)) {
                p.openGui(MobRewindIceAndFire.instance, 0, w, i, j, k);
                return true;
            }
        }
        p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".forge.incomplete"));
        return true;
    }

    public static boolean heat(World w, MovingObjectPosition hit, Element e) {
        if (!Content.forge(e) || w.isRemote
            || hit == null
            || w.getBlock(hit.blockX, hit.blockY, hit.blockZ) != Dragonsteel.input[e.ordinal()]) return false;
        for (ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
            if (d.offsetY != 0) continue;
            int x = hit.blockX - d.offsetX, z = hit.blockZ - d.offsetZ;
            if (w.blockExists(x, hit.blockY, z) && w.getTileEntity(x, hit.blockY, z) instanceof Core tile
                && tile.element() == e
                && tile.ready()
                && tile.port() == d) {
                tile.hot = 5;
                return true;
            }
        }
        return false;
    }

    public static final class Core extends TileEntity implements IInventory {

        public static final int DURATION = 1000;
        private final ItemStack[] slots = new ItemStack[3];
        private int progress, hot;

        public int progress() {
            return progress;
        }

        public Element element() {
            return ((DragonForge) getBlockType()).element;
        }

        public ForgeDirection port() {
            if (!worldObj.checkChunksExist(xCoord - 1, yCoord - 1, zCoord - 1, xCoord + 1, yCoord + 1, zCoord + 1))
                return null;
            int n = element().ordinal();
            ForgeDirection port = null;
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
                if (i == 0 && j == 0 && k == 0) continue;
                Block b = worldObj.getBlock(xCoord + i, yCoord + j, zCoord + k);
                if (j == 0 && Math.abs(i) + Math.abs(k) == 1 && b == Dragonsteel.input[n]) {
                    if (port != null) return null;
                    port = i == 1 ? ForgeDirection.EAST
                        : i == -1 ? ForgeDirection.WEST : k == 1 ? ForgeDirection.SOUTH : ForgeDirection.NORTH;
                } else if (b != (i * j * k != 0 ? Dragonsteel.bone : Dragonsteel.brick[n])) return null;
            }
            return port;
        }

        private boolean steel() {
            return iron(slots[0]) && isItemValidForSlot(1, slots[1]);
        }

        /** What comes out: dragonsteel, or what is left of anything else. */
        private ItemStack result() {
            if (steel()) return new ItemStack(Dragonsteel.ingot[element().ordinal()]);
            Block rest = element() == Element.ICE ? DragonBlocks.dragonIce : DragonBlocks.ash;
            return slots[0] != null && DragonConfig.forgeByproducts && Content.active(rest) ? new ItemStack(rest)
                : null;
        }

        private int duration() {
            return steel() ? DURATION : 100;
        }

        private boolean ready() {
            if (!Content.forge(element())) return false;
            ItemStack out = result();
            return out != null
                && (slots[2] == null || slots[2].isItemEqual(out) && slots[2].stackSize < slots[2].getMaxStackSize());
        }

        /** Out of {@link #DURATION}, for the arrow. */
        public int shown() {
            return progress * DURATION / duration();
        }

        private void lights(boolean on) {
            int meta = on ? 1 : 0;
            for (ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
                if (d.offsetY != 0) continue;
                int x = xCoord + d.offsetX, z = zCoord + d.offsetZ;
                if (worldObj.blockExists(x, yCoord, z) && worldObj.getBlock(x, yCoord, z) instanceof DragonForge b
                    && !b.core
                    && worldObj.getBlockMetadata(x, yCoord, z) != meta)
                    worldObj.setBlockMetadataWithNotify(x, yCoord, z, meta, 2);
            }
            if (!isInvalid() && worldObj.getBlock(xCoord, yCoord, zCoord) instanceof DragonForge b
                && b.core
                && getBlockMetadata() != meta) worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, meta, 2);
        }

        @Override
        public void updateEntity() {
            if (worldObj.isRemote) return;
            if (!Content.forge(element())) {
                hot = 0;
                if (getBlockMetadata() != 0) lights(false);
                return;
            }
            if (hot == 0 && getBlockMetadata() != 0) lights(false);
            if (!ready()) {
                hot = 0;
                if (progress > 0) {
                    progress = 0;
                    markDirty();
                }
                return;
            }
            boolean call = (worldObj.getTotalWorldTime() + xCoord + zCoord) % 10 == 0;
            if (!call && hot == 0) return;
            ForgeDirection side = port();
            if (side == null) {
                hot = 0;
                return;
            }
            if (call) {
                int x = xCoord + side.offsetX, z = zCoord + side.offsetZ;
                AxisAlignedBB area = AxisAlignedBB.getBoundingBox(x, yCoord, z, x + 1, yCoord + 1, z + 1)
                    .expand(18, 18, 18);
                for (Object o : worldObj.getEntitiesWithinAABB(EntityIafDragon.class, area)) {
                    EntityIafDragon d = (EntityIafDragon) o;
                    if (d.element == element() && d.powerForge(x, yCoord, z)) break;
                }
            }
            if (hot <= 0) return;
            if (getBlockMetadata() == 0) lights(true);
            hot--;
            if (++progress >= duration()) {
                progress = hot = 0;
                ItemStack out = result();
                decrStackSize(0, 1);
                decrStackSize(1, 1);
                if (slots[2] == null) slots[2] = out;
                else slots[2].stackSize++;
                worldObj.playSoundEffect(xCoord + .5, yCoord + .5, zCoord + .5, "random.anvil_use", .7F, 1);
            }
            markDirty();
        }

        @Override
        public void writeToNBT(NBTTagCompound n) {
            super.writeToNBT(n);
            n.setInteger("CookTime", progress);
            for (int i = 0; i < 3; i++)
                if (slots[i] != null) n.setTag("Slot" + i, slots[i].writeToNBT(new NBTTagCompound()));
        }

        @Override
        public void readFromNBT(NBTTagCompound n) {
            super.readFromNBT(n);
            hot = 0;
            progress = Math.max(0, Math.min(DURATION - 1, n.getInteger("CookTime")));
            for (int i = 0; i < 3; i++) slots[i] = ItemStack.loadItemStackFromNBT(n.getCompoundTag("Slot" + i));
        }

        @Override
        public int getSizeInventory() {
            return 3;
        }

        @Override
        public ItemStack getStackInSlot(int i) {
            return slots[i];
        }

        @Override
        public ItemStack decrStackSize(int i, int count) {
            if (slots[i] == null) return null;
            if (slots[i].stackSize <= count) return getStackInSlotOnClosing(i);
            ItemStack part = slots[i].splitStack(count);
            markDirty();
            return part;
        }

        @Override
        public ItemStack getStackInSlotOnClosing(int i) {
            ItemStack stack = slots[i];
            setInventorySlotContents(i, null);
            return stack;
        }

        @Override
        public void setInventorySlotContents(int i, ItemStack stack) {
            if (i == 0 && (stack == null || slots[0] == null || !stack.isItemEqual(slots[0]))) progress = 0;
            slots[i] = stack;
            if (stack != null) stack.stackSize = Math.min(stack.stackSize, getInventoryStackLimit());
            markDirty();
        }

        @Override
        public int getInventoryStackLimit() {
            return 64;
        }

        @Override
        public String getInventoryName() {
            return "container." + CommonProxy.ID + ".dragonforge";
        }

        @Override
        public boolean hasCustomInventoryName() {
            return false;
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

        @Override
        public boolean isItemValidForSlot(int i, ItemStack s) {
            if (!Content.forge(element()) || s == null || s.stackSize <= 0) return false;
            if (i == 1) return s.getItem() == DragonItems.blood[element().ordinal()];
            return i == 0 && (iron(s) || DragonConfig.forgeByproducts);
        }

        private static boolean iron(ItemStack s) {
            if (s == null) return false;
            if (s.getItem() == Items.iron_ingot) return true;
            for (int id : OreDictionary.getOreIDs(s)) if ("ingotIron".equals(OreDictionary.getOreName(id))) return true;
            return false;
        }
    }
}
