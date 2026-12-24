package industries.angelic.mobrewindiceandfire.block;

import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.mitchej123.supernova.api.ColoredLightSource;
import com.mitchej123.supernova.api.PackedColorLight;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmexEgg;

/** What hives are built of. Index 0 is desert, 1 is jungle. */
public final class MyrmexBlocks {

    public static final Block[] resin = new Block[2], sticky = new Block[2], hard = new Block[2], glass = new Block[2],
        light = new Block[2], cocoon = new Block[2];
    public static int connectedRender, cocoonRender;

    private static final Block.SoundType SLIME = new Block.SoundType("slime", 1, 1) {

        @Override
        public String getBreakSound() {
            return "mob.slime.big";
        }

        @Override
        public String getStepResourcePath() {
            return "mob.slime.small";
        }
    };

    private MyrmexBlocks() {}

    public static void register() {
        GameRegistry.registerTileEntity(Cocoon.class, CommonProxy.ID + ":myrmex_cocoon");
        for (int i = 0; i < 2; i++) {
            String variant = i == 1 ? "jungle" : "desert", name = "myrmex_" + variant + "_";
            resin[i] = add(name + "resin_block", new Resin(false), variant + "_myrmex_resin");
            sticky[i] = add(name + "resin_sticky", new Resin(true), variant + "_myrmex_resin_sticky");
            hard[i] = add(name + "resin_hardened", new Connected(false), name + "resin");
            glass[i] = add(name + "resin_glass", new Connected(true), name + "resin_glass");
            light[i] = add(name + "biolight", new Biolight(), name + "biolight");
            cocoon[i] = add(variant + "_myrmex_cocoon", new CocoonBlock(), variant + "_myrmex_resin_sticky");
            MyrmexItems.shell[i] = resin[i];
            MyrmexItems.light[i] = light[i];
        }
    }

    public static void recipes(int i, Item chunk) {
        GameRegistry.addRecipe(new ItemStack(resin[i]), "RR", "RR", 'R', chunk);
        GameRegistry.addShapelessRecipe(new ItemStack(sticky[i]), chunk, resin[i]);
        GameRegistry.addRecipe(new ItemStack(cocoon[i]), "RSR", "S S", "RSR", 'R', resin[i], 'S', sticky[i]);
        // The original has no way to make hardened resin, though its glass and swarms need it.
        GameRegistry.addSmelting(resin[i], new ItemStack(hard[i]), .1F);
        GameRegistry.addSmelting(hard[i], new ItemStack(glass[i]), .35F);
    }

    private static Block add(String name, Block block, String texture) {
        block.setBlockName(CommonProxy.ID + "." + name)
            .setBlockTextureName(CommonProxy.ID + ":" + texture)
            .setCreativeTab(CreativeTabs.tabBlock);
        GameRegistry.registerBlock(block, name);
        Content.allowBlock(Content.myrmex, block);
        return block;
    }

    /** Whether myrmex would call this block their nest. */
    public static boolean nest(Block block) {
        return block instanceof Resin || block instanceof Connected;
    }

    private static boolean myrmex(Entity e) {
        return e instanceof EntityMyrmex || e instanceof EntityMyrmexEgg;
    }

    private static final class Resin extends Block {

        private final boolean slows;

        Resin(boolean slows) {
            super(Material.clay);
            this.slows = slows;
            setHardness(2.5F);
            setStepSound(slows ? SLIME : soundTypeGravel);
        }

        // Strangers sink in a little, which is what makes the block see them.
        @Override
        @SuppressWarnings("unchecked")
        public void addCollisionBoxesToList(World w, int x, int y, int z, AxisAlignedBB mask, List list, Entity e) {
            if (!slows || e == null || myrmex(e)) {
                super.addCollisionBoxesToList(w, x, y, z, mask, list, e);
                return;
            }
            AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + .9375, z + 1);
            if (mask.intersectsWith(box)) list.add(box);
        }

        @Override
        public void onEntityCollidedWithBlock(World w, int x, int y, int z, Entity e) {
            if (!slows || myrmex(e)) return;
            e.motionX *= .4;
            e.motionZ *= .4;
        }

        @Override
        public boolean canCreatureSpawn(EnumCreatureType type, IBlockAccess w, int x, int y, int z) {
            return false;
        }
    }

    /** Joins up with its own kind and shows a frame along the edges only. */
    public static final class Connected extends Block {

        private static final String[] EDGES = { "up", "down", "left", "right" };
        @SideOnly(Side.CLIENT)
        private IIcon framed;
        @SideOnly(Side.CLIENT)
        private IIcon[] edges;

        Connected(boolean clear) {
            super(clear ? Material.glass : Material.rock);
            setHardness(clear ? 1.5F : 3.5F);
            setStepSound(clear ? soundTypeGlass : soundTypeStone);
            setLightOpacity(clear ? 0 : 3);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister atlas) {
            blockIcon = atlas.registerIcon(getTextureName());
            framed = atlas.registerIcon(getTextureName() + "_all");
            edges = new IIcon[4];
            for (int i = 0; i < 4; i++) edges[i] = atlas.registerIcon(getTextureName() + "_" + EDGES[i]);
        }

        @SideOnly(Side.CLIENT)
        public IIcon edge(int i) {
            return edges[i];
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(int side, int meta) {
            return framed;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(IBlockAccess w, int x, int y, int z, int side) {
            return blockIcon;
        }

        @Override
        public boolean shouldSideBeRendered(IBlockAccess w, int x, int y, int z, int side) {
            return w.getBlock(x, y, z) != this && super.shouldSideBeRendered(w, x, y, z, side);
        }

        @Override
        public boolean isOpaqueCube() {
            return false;
        }

        @Override
        public boolean renderAsNormalBlock() {
            return false;
        }

        @Override
        public int getRenderBlockPass() {
            return 1;
        }

        @Override
        public int getRenderType() {
            return connectedRender;
        }

        @Override
        public boolean isSideSolid(IBlockAccess w, int x, int y, int z, ForgeDirection side) {
            return true;
        }

        @Override
        public boolean canCreatureSpawn(EnumCreatureType type, IBlockAccess w, int x, int y, int z) {
            return false;
        }
    }

    /** Glowing strands that hang from a ceiling or from each other. */
    @cpw.mods.fml.common.Optional.Interface(
        modid = "supernova",
        iface = "com.mitchej123.supernova.api.ColoredLightSource")
    private static final class Biolight extends Block implements ColoredLightSource {

        @SideOnly(Side.CLIENT)
        private IIcon bottom;

        Biolight() {
            super(Material.plants);
            setHardness(0);
            setLightLevel(7 / 15F);
            setStepSound(soundTypeGrass);
        }

        @Override
        @cpw.mods.fml.common.Optional.Method(modid = "supernova")
        public int getColoredLightEmission(int meta) {
            if (!Content.coloredLights || !Content.myrmex) return 0;
            return this == light[1] ? PackedColorLight.pack(4, 7, 5) : PackedColorLight.pack(7, 6, 3);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister atlas) {
            blockIcon = atlas.registerIcon(getTextureName() + "_top");
            bottom = atlas.registerIcon(getTextureName() + "_bottom");
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(int side, int meta) {
            return bottom;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(IBlockAccess w, int x, int y, int z, int side) {
            return w.getBlock(x, y - 1, z) == this ? blockIcon : bottom;
        }

        @Override
        public AxisAlignedBB getCollisionBoundingBoxFromPool(World w, int x, int y, int z) {
            return null;
        }

        @Override
        public boolean isOpaqueCube() {
            return false;
        }

        @Override
        public boolean renderAsNormalBlock() {
            return false;
        }

        @Override
        public int getRenderType() {
            return 1;
        }

        @Override
        public boolean canBlockStay(World w, int x, int y, int z) {
            Block above = w.getBlock(x, y + 1, z);
            return above == this || above.isOpaqueCube();
        }

        @Override
        public boolean canPlaceBlockAt(World w, int x, int y, int z) {
            return super.canPlaceBlockAt(w, x, y, z) && canBlockStay(w, x, y, z);
        }

        @Override
        public void onNeighborBlockChange(World w, int x, int y, int z, Block other) {
            if (!w.isRemote && !canBlockStay(w, x, y, z)) w.scheduleBlockUpdate(x, y, z, this, 1);
        }

        @Override
        public void updateTick(World w, int x, int y, int z, Random rand) {
            if (canBlockStay(w, x, y, z)) return;
            dropBlockAsItem(w, x, y, z, 0, 0);
            w.setBlockToAir(x, y, z);
        }
    }

    private static final class CocoonBlock extends BlockContainer {

        CocoonBlock() {
            super(Material.ground);
            setHardness(2.5F);
            setStepSound(SLIME);
            setLightOpacity(0);
        }

        @Override
        public boolean isOpaqueCube() {
            return false;
        }

        @Override
        public boolean renderAsNormalBlock() {
            return false;
        }

        @Override
        public int getRenderType() {
            return cocoonRender;
        }

        @Override
        public TileEntity createNewTileEntity(World w, int meta) {
            return new Cocoon();
        }

        @Override
        public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float a, float b,
            float c) {
            if (p.isSneaking()) return false;
            if (!w.isRemote && w.getTileEntity(x, y, z) instanceof Cocoon store) p.displayGUIChest(store);
            return true;
        }

        @Override
        public void onBlockPlacedBy(World w, int x, int y, int z, net.minecraft.entity.EntityLivingBase e,
            ItemStack stack) {
            if (stack.hasDisplayName() && w.getTileEntity(x, y, z) instanceof Cocoon store)
                store.name = stack.getDisplayName();
        }

        @Override
        public void breakBlock(World w, int x, int y, int z, Block old, int meta) {
            if (w.getTileEntity(x, y, z) instanceof Cocoon store) for (int i = 0; i < store.items.length; i++) {
                ItemStack stack = store.items[i];
                store.items[i] = null;
                if (stack == null) continue;
                EntityItem drop = new EntityItem(w, x + .5, y + .5, z + .5, stack);
                drop.delayBeforeCanPickup = 10;
                w.spawnEntityInWorld(drop);
            }
            super.breakBlock(w, x, y, z, old, meta);
        }

        @Override
        public boolean hasComparatorInputOverride() {
            return true;
        }

        @Override
        public int getComparatorInputOverride(World w, int x, int y, int z, int side) {
            return net.minecraft.inventory.Container.calcRedstoneFromInventory((IInventory) w.getTileEntity(x, y, z));
        }
    }

    public static final class Cocoon extends TileEntity implements IInventory {

        final ItemStack[] items = new ItemStack[18];
        private String name;

        /** Takes what fits and leaves the rest in the stack. */
        public void take(ItemStack stack) {
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < items.length && stack.stackSize > 0; i++) {
                ItemStack held = items[i];
                if (pass == 0 && held != null && same(held, stack)) {
                    int room = Math.min(stack.stackSize, held.getMaxStackSize() - held.stackSize);
                    if (room > 0) {
                        held.stackSize += room;
                        stack.stackSize -= room;
                    }
                } else if (pass == 1 && held == null) items[i] = stack.splitStack(stack.stackSize);
            }
            markDirty();
        }

        private static boolean same(ItemStack a, ItemStack b) {
            return a.isItemEqual(b) && ItemStack.areItemStackTagsEqual(a, b);
        }

        public boolean hasRoom(ItemStack stack) {
            for (ItemStack held : items)
                if (held == null || same(held, stack) && held.stackSize < held.getMaxStackSize()) return true;
            return false;
        }

        @Override
        public int getSizeInventory() {
            return items.length;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items[slot];
        }

        @Override
        public ItemStack decrStackSize(int slot, int count) {
            if (items[slot] == null) return null;
            ItemStack out = items[slot].splitStack(Math.min(count, items[slot].stackSize));
            if (items[slot].stackSize == 0) items[slot] = null;
            markDirty();
            return out;
        }

        @Override
        public ItemStack getStackInSlotOnClosing(int slot) {
            ItemStack out = items[slot];
            items[slot] = null;
            return out;
        }

        @Override
        public void setInventorySlotContents(int slot, ItemStack stack) {
            items[slot] = stack;
            markDirty();
        }

        @Override
        public String getInventoryName() {
            return name == null ? "container." + CommonProxy.ID + ".myrmex_cocoon" : name;
        }

        @Override
        public boolean hasCustomInventoryName() {
            return name != null;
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
        public void openInventory() {
            sound("mob.slime.small");
        }

        @Override
        public void closeInventory() {
            sound("mob.slime.big");
        }

        private void sound(String sound) {
            if (worldObj != null && !worldObj.isRemote)
                worldObj.playSoundEffect(xCoord + .5, yCoord + .5, zCoord + .5, sound, 1, 1);
        }

        @Override
        public boolean isItemValidForSlot(int slot, ItemStack stack) {
            return true;
        }

        @Override
        public void writeToNBT(NBTTagCompound n) {
            super.writeToNBT(n);
            NBTTagList list = new NBTTagList();
            for (int i = 0; i < items.length; i++) if (items[i] != null) {
                NBTTagCompound row = items[i].writeToNBT(new NBTTagCompound());
                row.setByte("Slot", (byte) i);
                list.appendTag(row);
            }
            n.setTag("Items", list);
            if (name != null) n.setString("CustomName", name);
        }

        @Override
        public void readFromNBT(NBTTagCompound n) {
            super.readFromNBT(n);
            NBTTagList list = n.getTagList("Items", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound row = list.getCompoundTagAt(i);
                int slot = row.getByte("Slot");
                if (slot >= 0 && slot < items.length) items[slot] = ItemStack.loadItemStackFromNBT(row);
            }
            name = n.hasKey("CustomName") ? n.getString("CustomName") : null;
        }
    }
}
