package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;

public final class EntityDreadLich extends EntityDread {

    public static final Behavior<EntityDreadLich> BEHAVIOR = behavior(CastGoal::new);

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
    public void onLivingUpdate() {
        if (summonDelay > 0) summonDelay--;
        if (shotDelay > 0) shotDelay--;
        super.onLivingUpdate();
    }

    /** Stands where it can see its enemy and sends skulls and minions at it. */
    private static final class CastGoal extends ModernGoal<EntityDreadLich> {

        CastGoal(String path) {
            super(path, NavProfile.MODERN_WALKER);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            EntityLivingBase enemy = mob.getAttackTarget();
            return enemy != null && enemy.isEntityAlive();
        }

        @Override
        public void stop() {
            navigation().stop();
        }

        @Override
        public void tick() {
            EntityLivingBase enemy = mob.getAttackTarget();
            if (enemy == null) return;
            lookControl().setLookAt(enemy, 30, 30);
            if (!mob.canEntityBeSeen(enemy) || mob.getDistanceSqToEntity(enemy) > 400) {
                navigation().moveTo(enemy, 1);
                return;
            }
            navigation().stop();
            if (mob.summonDelay == 0) {
                mob.summonDelay = 100;
                if (mob.minions() < 5 && mob.summon()) return;
            }
            if (mob.shotDelay == 0) {
                mob.shotDelay = 100;
                mob.worldObj.spawnEntityInWorld(new EntityDreadSkull(mob.worldObj, mob, enemy));
                mob.swingItem();
                mob.playSound("mob.wither.shoot", .45F, 1.3F);
            }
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
