package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAIOwnerHurtByTarget;
import net.minecraft.entity.ai.EntityAIOwnerHurtTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.GryphEgg;

public final class EntityHippogryph extends Mount {

    private int feedings, flightTicks, attackDelay, chewTicks;

    public EntityHippogryph(World world) {
        super(world, "hippogryph", 1.7F, 1.6F, 8);
        tasks.addTask(6, new EntityAIWander(this, 1));
        targetTasks.addTask(1, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new EntityAIHurtByTarget(this, false));
    }

    @Override
    public net.minecraft.entity.IEntityLivingData onSpawnWithEgg(net.minecraft.entity.IEntityLivingData data) {
        net.minecraft.entity.IEntityLivingData result = super.onSpawnWithEgg(data);
        if (variant() == 7) setVariant(rand.nextInt(7));
        return result;
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return isTamed() && matches(stack, Items.mushroom_stew, "rabbit_stew", "foodRabbitStew");
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return !isTamed() && isTamingFood(stack);
    }

    @Override
    public boolean isTamingFood(ItemStack stack) {
        return matches(stack, Items.chicken, "rabbit_foot", "rabbitFoot");
    }

    private void feed(EntityPlayer player) {
        heal(4);
        feedings++;
        if (player != null && feedings >= 4 && (feedings >= 8 || rand.nextInt(3) == 0)) {
            tame(player);
            stay(true);
            fly(false);
        }
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        EntityHippogryph baby = new EntityHippogryph(worldObj);
        baby.setVariant(rand.nextBoolean() ? variant() : ((EntityHippogryph) other).variant());
        return baby;
    }

    @Override
    protected void breed(Mount mate) {
        entityDropItem(GryphEgg.make(rand.nextBoolean() ? variant() : mate.variant()), .3F);
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack food = p.getHeldItem();
        if (accepts(food)) {
            if (!worldObj.isRemote) {
                consume(p);
                playSound("random.eat", 1, 1);
                feed(p);
            }
            return true;
        }
        if (owns(p) && food != null) {
            if (food.getItem() == Items.speckled_melon && variant() != 7) {
                if (!worldObj.isRemote) {
                    setVariant(7);
                    consume(p);
                    playSound("mob.zombie.infect", 1, 1);
                }
                return true;
            }
            if (food.getItem() instanceof ItemFood meat && meat.isWolfsFavoriteMeat()) {
                // Keep a held use key from switching to player eating on the last bite.
                if (!worldObj.isRemote && getHealth() < getMaxHealth()) {
                    heal(5);
                    consume(p);
                    playSound("random.eat", 1, 1);
                }
                return true;
            }
        }
        return super.interact(p);
    }

    @Override
    protected void command(EntityPlayer p) {
        if (p.isSneaking()) {
            if (hasHome()) detachHome();
            else setHomeArea(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY),
                MathHelper.floor_double(posZ),
                16);
        } else super.command(p);
    }

    @Override
    protected double seatHeight() {
        return 1.05;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    public boolean attackEntityAsMob(Entity victim) {
        if (victim == getOwner()) return false;
        swingItem();
        return victim.attackEntityFrom(DamageSource.causeMobDamage(this), 5);
    }

    private void hunt() {
        if (isTamed() || isChild() || getAttackTarget() != null || isInLove()) return;
        if (rand.nextInt(350) == 0) {
            EntityPlayer p = worldObj.getClosestVulnerablePlayerToEntity(this, 18);
            if (p != null && canEntityBeSeen(p)) {
                setAttackTarget(p);
                return;
            }
        }
        if (rand.nextInt(20) != 0) return;
        for (Object e : worldObj.getEntitiesWithinAABB(EntityAnimal.class, boundingBox.expand(12, 5, 12))) {
            EntityAnimal prey = (EntityAnimal) e;
            if (!(prey instanceof EntityTameable) && prey.width <= width
                && prey.isEntityAlive()
                && canEntityBeSeen(prey)) {
                setAttackTarget(prey);
                return;
            }
        }
    }

    private void pursue(Entity target, double speed) {
        if (airborne()) seek(target.posX, target.posY + .2, target.posZ, speed);
        else {
            if (ticksExisted % 8 == 0) getNavigator().tryMoveToXYZ(target.posX, target.posY, target.posZ, 1.15);
            walk(moveStrafing, moveForward);
        }
    }

    @Override
    protected void travel(float side, float forward) {
        if (attackDelay > 0) attackDelay--;
        if (chewTicks > 0) chewTicks--;
        if (onGround && motionY <= 0) fly(false);
        EntityPlayer p = rider();
        if (p != null) {
            if (climb() > 0) fly(true);
            if (airborne()) {
                steer(p, .57);
                return;
            }
            rotationYaw = prevRotationYaw = rotationYawHead = renderYawOffset = p.rotationYaw;
            setAIMoveSpeed(.29F);
            walk(p.moveStrafing * .5F, p.moveForward);
            return;
        }
        if (isSitting()) {
            getNavigator().clearPathEntity();
            setAttackTarget(null);
            fly(false);
            walk(0, 0);
            return;
        }
        if (courting()) return;
        EntityItem treat = food();
        if (treat != null) {
            setAttackTarget(null);
            if (getDistanceSqToEntity(treat) <= 4) {
                // Hold the food goal between bites so a wander path or random takeoff cannot interrupt a stack.
                getNavigator().clearPathEntity();
                if (chewTicks == 0) {
                    feed(eat(treat, true));
                    chewTicks = 10;
                }
                walk(0, 0);
            } else pursue(treat, .3);
            return;
        }
        hunt();
        EntityLivingBase prey = getAttackTarget();
        if (prey != null) {
            double d = getDistanceSqToEntity(prey);
            if (!prey.isEntityAlive() || prey == getOwner()
                || d > 1024
                || prey instanceof EntityPlayer && ((EntityPlayer) prey).capabilities.disableDamage)
                setAttackTarget(null);
            else {
                if (d < 5 && attackDelay == 0 && canEntityBeSeen(prey)) {
                    attackEntityAsMob(prey);
                    attackDelay = 20;
                }
                if (prey.posY > posY + 2 && !isChild()) fly(true);
                pursue(prey, .38);
                return;
            }
        }
        if (!isChild() && onGround
            && rand.nextInt(450) == 0
            && worldObj.canBlockSeeTheSky(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY + height),
                MathHelper.floor_double(posZ))) {
            fly(true);
            goalTime = 24;
            goalX = posX;
            goalY = posY + 6;
            goalZ = posZ;
            flightTicks = 140 + rand.nextInt(180);
        }
        if (airborne()) {
            if (--flightTicks > 0 && !isInWater()) wander(.24, false);
            else glide(0, -.18, 0, .3);
        } else {
            if (isInWater()) motionY = .12;
            if (hasHome() && !isWithinHomeDistanceCurrentPosition() && ticksExisted % 20 == 0) {
                net.minecraft.util.ChunkCoordinates h = getHomePosition();
                getNavigator().tryMoveToXYZ(h.posX, h.posY, h.posZ, 1);
            }
            walk(side, forward);
        }
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (isChild()) return;
        dropRoll(Items.feather, 5, looting);
        dropRoll(Items.leather, 5, looting);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.talon, 1);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.skull, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Feedings", feedings);
        if (hasHome()) {
            net.minecraft.util.ChunkCoordinates h = getHomePosition();
            n.setIntArray("Home", new int[] { h.posX, h.posY, h.posZ });
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        feedings = n.getInteger("Feedings");
        int[] h = n.getIntArray("Home");
        if (h.length == 3) setHomeArea(h[0], h[1], h[2], 16);
    }
}
