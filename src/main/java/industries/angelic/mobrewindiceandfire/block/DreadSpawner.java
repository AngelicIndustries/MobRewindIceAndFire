package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.BlockMobSpawner;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.MobSpawnerBaseLogic;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;

/** A spawner of the dread, with blue flames. */
public final class DreadSpawner extends BlockMobSpawner {

    static void register() {
        DreadSpawner spawner = new DreadSpawner();
        spawner.setBlockName(CommonProxy.ID + ".dread_spawner");
        spawner.setBlockTextureName(CommonProxy.ID + ":dread_spawner");
        spawner.setCreativeTab(CreativeTabs.tabBlock);
        spawner.setHardness(10);
        spawner.setResistance(16666);
        spawner.setStepSound(soundTypeMetal);
        GameRegistry.registerBlock(spawner, "dread_spawner");
        GameRegistry.registerTileEntity(Cage.class, CommonProxy.ID + ":dread_spawner");
        Content.allowBlock(Content.dread, spawner);
    }

    /** One of the dread, as the original weighs them. */
    public static String random(Random r) {
        float roll = r.nextFloat();
        return "dread_" + (roll < .3F ? "thrall"
            : roll < .5F ? "ghoul" : roll < .7F ? "beast" : roll < .85F ? "scuttler" : "knight");
    }

    /** Sets what a spawner makes. */
    public static void fill(TileEntity tile, String mob) {
        if (!(tile instanceof TileEntityMobSpawner cage)) return;
        NBTTagCompound data = new NBTTagCompound();
        cage.writeToNBT(data);
        data.setString("EntityId", CommonProxy.ID + "." + mob);
        data.setShort("Delay", (short) 0);
        cage.readFromNBT(data);
        cage.markDirty();
    }

    @Override
    public TileEntity createNewTileEntity(World w, int meta) {
        return new Cage();
    }

    @Override
    public boolean canEntityDestroy(IBlockAccess w, int x, int y, int z, Entity by) {
        return false;
    }

    public static final class Cage extends TileEntityMobSpawner {

        private final MobSpawnerBaseLogic logic = new MobSpawnerBaseLogic() {

            @Override
            public void func_98267_a(int event) {
                worldObj.addBlockEvent(xCoord, yCoord, zCoord, getBlockType(), event, 0);
            }

            @Override
            public World getSpawnerWorld() {
                return worldObj;
            }

            @Override
            public int getSpawnerX() {
                return xCoord;
            }

            @Override
            public int getSpawnerY() {
                return yCoord;
            }

            @Override
            public int getSpawnerZ() {
                return zCoord;
            }

            @Override
            public void setRandomEntity(WeightedRandomMinecart next) {
                super.setRandomEntity(next);
                if (worldObj != null) worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
            }

            // On the client the usual logic would add an orange flame.
            @Override
            public void updateSpawner() {
                if (!worldObj.isRemote) super.updateSpawner();
                else if (isActivated()) {
                    double x = xCoord + worldObj.rand.nextFloat(), y = yCoord + worldObj.rand.nextFloat(),
                        z = zCoord + worldObj.rand.nextFloat();
                    worldObj.spawnParticle("smoke", x, y, z, 0, 0, 0);
                    MobRewindIceAndFire.proxy.dreadFlame(worldObj, x, y, z);
                    if (spawnDelay > 0) spawnDelay--;
                    field_98284_d = field_98287_c;
                    field_98287_c = (field_98287_c + 1000 / (spawnDelay + 200F)) % 360;
                }
            }
        };

        @Override
        public void readFromNBT(NBTTagCompound data) {
            super.readFromNBT(data);
            logic.readFromNBT(data);
        }

        @Override
        public void writeToNBT(NBTTagCompound data) {
            super.writeToNBT(data);
            logic.writeToNBT(data);
        }

        @Override
        public void updateEntity() {
            logic.updateSpawner();
        }

        @Override
        public boolean receiveClientEvent(int id, int type) {
            return logic.setDelayToMin(id) || super.receiveClientEvent(id, type);
        }

        @Override
        public MobSpawnerBaseLogic func_145881_a() {
            return logic;
        }
    }
}
