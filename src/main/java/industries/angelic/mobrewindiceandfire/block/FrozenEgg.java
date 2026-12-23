package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragonEgg;

public final class FrozenEgg extends BlockContainer {

    private static FrozenEgg block;

    private FrozenEgg() {
        super(Material.ice);
        setBlockName(CommonProxy.ID + ".egg_in_ice");
        setBlockTextureName("ice");
        setStepSound(soundTypeGlass);
        setHardness(.5F);
        setLightOpacity(3);
        slipperiness = .98F;
    }

    public static void register() {
        block = new FrozenEgg();
        GameRegistry.registerBlock(block, "egg_in_ice");
        Content.allowBlock(Content.ice, block);
        GameRegistry.registerTileEntity(Incubator.class, CommonProxy.ID + ":egg_in_ice");
    }

    public static boolean freeze(World w, int x, int y, int z, int type, String owner) {
        if (!Content.ice) return false;
        Block water = w.getBlock(x, y, z);
        if (w.isRemote || water != Blocks.water && water != Blocks.flowing_water || w.getTileEntity(x, y, z) != null)
            return false;
        if (!w.setBlock(x, y, z, block, type % 4, 3)) return false;
        if (!(w.getTileEntity(x, y, z) instanceof Incubator ice)) return false;
        ice.owner = owner;
        ice.active = true;
        ice.markDirty();
        w.playSoundEffect(x + .5, y + .5, z + .5, "dig.glass", 1, .8F);
        return true;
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
    protected boolean canSilkHarvest() {
        return false;
    }

    @Override
    public Item getItemDropped(int meta, Random r, int fortune) {
        return null;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new Incubator();
    }

    @Override
    public void breakBlock(World w, int x, int y, int z, Block old, int meta) {
        if (!w.isRemote && w.getTileEntity(x, y, z) instanceof Incubator ice && ice.active) {
            ice.active = false;
            EntityIafDragonEgg egg = new EntityIafDragonEgg(w);
            egg.initialize(4 + (meta & 3), ice.owner);
            egg.setLocationAndAngles(x + .5, y + .5, z + .5, 0, 0);
            if (!w.spawnEntityInWorld(egg)) dropBlockAsItem(
                w,
                x,
                y,
                z,
                new net.minecraft.item.ItemStack(
                    industries.angelic.mobrewindiceandfire.DragonItems.egg[4 + (meta & 3)]));
        }
        super.breakBlock(w, x, y, z, old, meta);
    }

    public static final class Incubator extends TileEntity {

        private String owner = "";
        private boolean active;
        private int age;

        @Override
        public void updateEntity() {
            if (!Content.ice || worldObj.isRemote || !active || isInvalid()) return;
            if (++age < Config.dragonEggTime) {
                if (age % 20 == 0) markDirty();
                return;
            }
            if (worldObj.getBlock(xCoord, yCoord, zCoord) != block
                || worldObj.getTileEntity(xCoord, yCoord, zCoord) != this) return;
            EntityIafDragon baby = new EntityIafDragon.IceDragon(worldObj);
            baby.hatch(getBlockMetadata() & 3, owner);
            baby.setLocationAndAngles(xCoord + .5, yCoord + 1, zCoord + .5, 0, 0);
            if (!worldObj.getCollidingBoundingBoxes(baby, baby.boundingBox)
                .isEmpty()) {
                age = Config.dragonEggTime - 20;
                return;
            }
            active = false;
            if (!worldObj.spawnEntityInWorld(baby)) {
                active = true;
                age = Config.dragonEggTime - 20;
                return;
            }
            markDirty();
            if (worldObj.getTileEntity(xCoord, yCoord, zCoord) == this)
                worldObj.setBlock(xCoord, yCoord, zCoord, Blocks.water);
            baby.playSound("dig.glass", 1, 1);
        }

        @Override
        public void writeToNBT(NBTTagCompound n) {
            super.writeToNBT(n);
            n.setBoolean("Active", active);
            n.setInteger("Age", age);
            n.setString("OwnerUUID", owner);
        }

        @Override
        public void readFromNBT(NBTTagCompound n) {
            super.readFromNBT(n);
            active = n.getBoolean("Active");
            age = n.getInteger("Age");
            owner = n.getString("OwnerUUID");
        }
    }
}
