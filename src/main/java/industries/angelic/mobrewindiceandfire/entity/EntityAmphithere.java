package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAIOwnerHurtByTarget;
import net.minecraft.entity.ai.EntityAIOwnerHurtTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Habitat;

public final class EntityAmphithere extends Mount {

    private final PetOrders orders = new PetOrders(this, false);
    private int ridingTime, cooldown, bite, attackDelay;
    private boolean falling;
    private String trainer = "";

    public EntityAmphithere(World world) {
        super(world, "amphithere", 2.5F, 1.25F, 5);
        tasks.addTask(2, new EntityAIAvoidEntity(this, EntityPlayer.class, 24, .8, 1.8) {

            @Override
            public boolean shouldExecute() {
                return !isTamed() && !airborne() && riddenByEntity == null && super.shouldExecute();
            }
        });
        tasks.addTask(4, new EntityAIWander(this, .8));
        targetTasks.addTask(1, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new EntityAIHurtByTarget(this, false));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(50);
    }

    @Override
    public boolean getCanSpawnHere() {
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(boundingBox.minY) - 1,
            z = MathHelper.floor_double(posZ);
        Block b = worldObj.getBlock(x, y, z);
        return (Habitat.turf(b) || b.isLeaves(worldObj, x, y, z) || b.isWood(worldObj, x, y, z))
            && worldObj.checkNoEntityCollision(boundingBox)
            && worldObj.getCollidingBoundingBoxes(this, boundingBox)
                .isEmpty()
            && !worldObj.isAnyLiquid(boundingBox);
    }

    @Override
    public boolean isBreedingItem(ItemStack s) {
        return s != null && s.getItem() == Items.cookie;
    }

    @Override
    public boolean isTamingFood(ItemStack s) {
        return false;
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        EntityAmphithere baby = new EntityAmphithere(worldObj);
        baby.setVariant(rand.nextBoolean() ? variant() : ((EntityAmphithere) other).variant());
        return baby;
    }

    @Override
    protected void breed(Mount other) {
        EntityAgeable baby = createChild(other);
        baby.setGrowingAge(-24000);
        baby.setLocationAndAngles(posX, posY, posZ, rotationYaw, 0);
        worldObj.spawnEntityInWorld(baby);
    }

    @Override
    protected double seatHeight() {
        return airborne() ? .7 : .56;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    protected EntityPlayer rider() {
        return riddenByEntity instanceof EntityPlayer p && owns(p) ? p : null;
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack held = p.getHeldItem();
        if (isBreedingItem(held)) {
            if (getGrowingAge() == 0 && !isInLove()) {
                if (orders.mode == PetOrders.SIT && !worldObj.isRemote) orders.mode = PetOrders.WANDER;
                return super.interact(p);
            }
            return true;
        }
        if (held != null) {
            if (held.getItem() == Items.dye && held.getItemDamage() == 3) {
                if (!worldObj.isRemote && getHealth() < getMaxHealth()) {
                    heal(5);
                    consume(p);
                    playSound("random.eat", 1, 1);
                }
                return true;
            }
            if (held.getItem() == Items.stick && owns(p)) {
                if (!worldObj.isRemote) orders.home(p);
                return true;
            }
            return false;
        }
        if (p.isSneaking()) {
            if (!owns(p)) return false;
            if (!worldObj.isRemote) orders.cycle(p);
            return true;
        }
        if (isChild() || riddenByEntity != null || p.ridingEntity != null || (isTamed() && !owns(p))) return false;
        if (!worldObj.isRemote) {
            stay(false);
            if (orders.mode == PetOrders.SIT) orders.mode = PetOrders.WANDER;
            setAttackTarget(null);
            getNavigator().clearPathEntity();
            p.mountEntity(this);
        }
        return true;
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float damage) {
        boolean hit = super.attackEntityFrom(src, damage);
        if (hit && !worldObj.isRemote && !isTamed() && airborne() && src.isProjectile()) falling = true;
        return hit;
    }

    private void train(EntityPlayer p) {
        String id = p.getUniqueID()
            .toString();
        if (!trainer.equals(id)) {
            trainer = id;
            ridingTime = bite = 0;
        }
        if (++ridingTime >= Config.amphithereTameTime) {
            tame(p);
            cooldown = bite = ridingTime = 0;
            trainer = "";
        } else if (bite > 0) {
            if (--bite == 9) {
                p.attackEntityFrom(DamageSource.causeMobDamage(this), 1);
                swingItem();
                playSound(sound("bite"), 1, 1);
            }
        } else if (rand.nextInt(15) == 0) bite = 15;
    }

    @Override
    protected void travel(float side, float forward) {
        if (cooldown > 0) cooldown--;
        if (attackDelay > 0) attackDelay--;
        if (!isTamed() && riddenByEntity instanceof EntityPlayer student) train(student);
        else if (ridingTime > 0) {
            ridingTime = bite = 0;
            trainer = "";
        }
        if (falling) {
            if (!onGround && !isInWater()) {
                glide(motionX * .75, -.8, motionZ * .75, .4);
                return;
            }
            falling = false;
            cooldown = isTamed() ? 50 : 12000;
            fly(false);
        }
        if (onGround && motionY <= 0) fly(false);
        EntityPlayer p = rider();
        if (p != null) {
            if (climb() > 0) fly(true);
            if (airborne()) steer(p, .68);
            else {
                rotationYaw = rotationYawHead = renderYawOffset = p.rotationYaw;
                setAIMoveSpeed(.25F);
                walk(p.moveStrafing * .5F, p.moveForward);
            }
            return;
        }
        if (isSitting()) {
            getNavigator().clearPathEntity();
            setAttackTarget(null);
            if (airborne()) glide(0, -.2, 0, .35);
            else walk(0, 0);
            return;
        }
        if (isInLove() && airborne()) {
            glide(0, -.2, 0, .35);
            return;
        }
        if (courting()) return;
        EntityLivingBase target = getAttackTarget();
        if (target != null) {
            double distance = getDistanceSqToEntity(target);
            if (!target.isEntityAlive() || target == getOwner()
                || target == riddenByEntity
                || distance > 1024
                || isChild()
                || target instanceof EntityPlayer pl && pl.capabilities.disableDamage) setAttackTarget(null);
            else {
                if (distance < 7 && attackDelay == 0 && canEntityBeSeen(target)) {
                    swingItem();
                    target.attackEntityFrom(DamageSource.causeMobDamage(this), 7);
                    if (rand.nextInt(3) == 0) {
                        target.addVelocity((target.posX - posX) * .38, .4, (target.posZ - posZ) * .38);
                        playSound(sound("gust"), 1, 1);
                    } else playSound(sound("bite"), 1, 1);
                    attackDelay = 20;
                }
                if (airborne()) seek(target.posX, target.posY + .5, target.posZ, .39);
                else {
                    if (ticksExisted % 10 == 0) getNavigator().tryMoveToEntityLiving(target, 1.25);
                    walk(side, forward);
                }
                return;
            }
        }
        EntityLivingBase owner = orders.mode == PetOrders.FOLLOW ? getOwner() : null;
        if (owner != null && getDistanceSqToEntity(owner) > 16 && !isChild()) {
            fly(true);
            if (airborne()) seek(owner.posX, owner.posY + 2, owner.posZ, .45);
            else {
                if (ticksExisted % 10 == 0) getNavigator().tryMoveToEntityLiving(owner, 1.2);
                walk(side, forward);
            }
            return;
        }
        if (!airborne() && !isChild()
            && cooldown == 0
            && riddenByEntity == null
            && (isInWater() || onGround && rand.nextInt(200) == 0)) {
            fly(true);
            goalTime = 28;
            goalX = posX;
            goalZ = posZ;
            goalY = posY + 6;
            if (airborne()) motionY = .25;
        }
        if (airborne()) {
            if (orders.home != null && owner == null) {
                double phase = ticksExisted * .022;
                seek(
                    orders.home.posX + 9 * Math.cos(phase),
                    orders.home.posY + 6,
                    orders.home.posZ + 9 * Math.sin(phase),
                    .27);
            } else wander(.27, false);
        } else walk(side, forward);
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (isChild()) return;
        dropItem(CommonProxy.amphithereFeather, 1 + rand.nextInt(7 + looting));
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.amphithereSkull, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        orders.write(n);
        n.setBoolean("Flying", airborne());
        n.setBoolean("Falling", falling);
        n.setInteger("FlightCooldown", cooldown);
        n.setInteger("RidingTime", ridingTime);
        n.setString("Trainer", trainer);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        orders.read(n);
        fly(n.getBoolean("Flying"));
        falling = n.getBoolean("Falling");
        cooldown = n.getInteger("FlightCooldown");
        ridingTime = n.getInteger("RidingTime");
        trainer = n.getString("Trainer");
    }
}
