package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;

public final class EntityCockatriceEgg extends EntityThrowable {

    public EntityCockatriceEgg(World world) {
        super(world);
    }

    public EntityCockatriceEgg(World world, EntityPlayer player) {
        super(world, player);
    }

    public EntityCockatriceEgg(World world, double x, double y, double z) {
        super(world, x, y, z);
    }

    @Override
    protected void onImpact(MovingObjectPosition hit) {
        if (worldObj.isRemote) return;
        if (rand.nextInt(4) == 0) {
            int count = rand.nextInt(32) == 0 ? 4 : 1;
            for (int i = 0; i < count; i++) {
                EntityCockatrice chick = new EntityCockatrice(worldObj);
                chick.setLocationAndAngles(posX, posY, posZ, rotationYaw, 0);
                chick.setGrowingAge(-24000);
                chick.setVariant(rand.nextInt(2));
                if (getThrower() instanceof EntityPlayer p) chick.tame(p);
                worldObj.spawnEntityInWorld(chick);
            }
        }
        worldObj.setEntityState(this, (byte) 3);
        setDead();
    }

    @Override
    public void handleHealthUpdate(byte id) {
        if (id == 3) EntityHippogryphEgg.crack(this, CommonProxy.rottenEgg);
        else super.handleHealthUpdate(id);
    }
}
