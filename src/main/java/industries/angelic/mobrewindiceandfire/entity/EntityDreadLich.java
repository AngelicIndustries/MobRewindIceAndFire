package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;

public final class EntityDreadLich extends EntityDread {

    private int summonDelay, shotDelay;

    public EntityDreadLich(World w) {
        super(w, Kind.LICH);
    }

    @Override
    public boolean getCanSpawnHere() {
        return Config.lichChance > 0 && rand.nextInt(Config.lichChance) == 0 && super.getCanSpawnHere();
    }

    public int minions() {
        int count = 0;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityDread.class, boundingBox.expand(48, 24, 48))) {
            EntityDread mob = (EntityDread) o;
            if (mob.isEntityAlive() && mob.serves(this)) count++;
        }
        return count;
    }

    private boolean summon() {
        float roll = rand.nextFloat();
        EntityDread minion = roll > .5F ? new Thrall(worldObj)
            : roll > .35F ? new Ghoul(worldObj) : roll > .15F ? new Beast(worldObj) : new Scuttler(worldObj);
        minion.setLocationAndAngles(posX, posY, posZ, rotationYaw, 0);
        minion.onSpawnWithEgg(null);
        for (int attempt = 0; attempt < 12; attempt++) {
            int x = MathHelper.floor_double(posX) + rand.nextInt(11) - 5,
                z = MathHelper.floor_double(posZ) + rand.nextInt(11) - 5;
            int base = MathHelper.floor_double(boundingBox.minY);
            if (!worldObj.blockExists(x, base, z)) continue;
            for (int y = base + 2; y >= base - 3 && y >= 1; y--) {
                if (!World.doesBlockHaveSolidTopSurface(worldObj, x, y - 1, z)) continue;
                minion.setLocationAndAngles(x + .5, y, z + .5, rotationYaw, 0);
                if (!worldObj.checkNoEntityCollision(minion.boundingBox)
                    || !worldObj.getCollidingBoundingBoxes(minion, minion.boundingBox)
                        .isEmpty()
                    || worldObj.isAnyLiquid(minion.boundingBox)
                    || !canEntityBeSeen(minion)) continue;
                minion.follow(this);
                if (!worldObj.spawnEntityInWorld(minion)) return false;
                playSound(CommonProxy.ID + ":dread.lich_summon", 1, 1);
                swingItem();
                return true;
            }
        }
        return false;
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        if (summonDelay > 0) summonDelay--;
        if (shotDelay > 0) shotDelay--;
        EntityLivingBase e = getAttackTarget();
        if (e == null || !e.isEntityAlive() || allied(e)) return;
        getLookHelper().setLookPositionWithEntity(e, 30, 30);
        if (!canEntityBeSeen(e) || getDistanceSqToEntity(e) > 400) {
            if (ticksExisted % 10 == 0) getNavigator().tryMoveToEntityLiving(e, 1);
            return;
        }
        getNavigator().clearPathEntity();
        if (summonDelay == 0) {
            summonDelay = 100;
            if (minions() < 5 && summon()) return;
        }
        if (shotDelay == 0) {
            shotDelay = 100;
            worldObj.spawnEntityInWorld(new EntityDreadSkull(worldObj, this, e));
            swingItem();
            playSound("mob.wither.shoot", .45F, 1.3F);
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("SummonDelay", summonDelay);
        n.setInteger("ShotDelay", shotDelay);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        summonDelay = MathHelper.clamp_int(n.getInteger("SummonDelay"), 0, 100);
        shotDelay = MathHelper.clamp_int(n.getInteger("ShotDelay"), 0, 100);
    }
}
