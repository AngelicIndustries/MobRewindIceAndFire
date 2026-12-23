package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.AvoidEntityGoal;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Habitat;

public final class EntityAmphithere extends Mount {

    public static final Behavior<EntityAmphithere> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityAmphithere>targetSelector()
                    .add(1, "ownerHurtBy", p -> new TargetGoals.OwnerHurtBy<>(p, NAV))
                    .add(2, "ownerHurt", p -> new TargetGoals.OwnerHurt<>(p, NAV))
                    .add(3, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, false))
                    .build(),
                ModernGoals.<EntityAmphithere>goalSelector()
                    .add(0, "float", p -> new FloatGoal<>(p, NAV))
                    .add(0, "shotDown", ShotDownGoal::new)
                    .add(1, "stay", MountGoals.Stay::new)
                    .add(2, "court", MountGoals.Court::new)
                    .add(3, "attack", AttackGoal::new)
                    .add(
                        4,
                        "shy",
                        p -> ModernGoals.onlyWhen(
                            a -> !a.isTamed() && !a.airborne() && a.riddenByEntity == null,
                            new AvoidEntityGoal<>(p, NAV, EntityPlayer.class, 24, .8, 1.8)))
                    .add(5, "follow", FollowGoal::new)
                    .add(6, "fly", CircleGoal::new)
                    .add(7, "wander", p -> new RandomStrollGoal<>(p, NAV, .8))
                    .build(),
                ModernGoals.controls(a -> a.rider() != null, .2)))
        .walk(WalkProfile.NATURAL)
        .motor(SwitchMotor.flying(Mount::airborne, FLIGHT))
        .rotationOwnedByMobWhile(Mount::carried)
        .build();

    private final PetOrders orders = new PetOrders(this, false);
    private int ridingTime, cooldown, bite;
    private boolean falling;
    private String trainer = "";

    public EntityAmphithere(World world) {
        super(world, "amphithere", 2.5F, 1.25F, 5);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(50);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(32);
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
        if (!isTamed() && riddenByEntity instanceof EntityPlayer student) train(student);
        else if (ridingTime > 0) {
            ridingTime = bite = 0;
            trainer = "";
        }
        EntityPlayer p = rider();
        if (p == null || falling) {
            touchDown();
            cruise(side, forward);
            return;
        }
        if (climb() > 0) fly(true);
        else touchDown();
        if (airborne()) steer(p, .68);
        else {
            rotationYaw = rotationYawHead = renderYawOffset = p.rotationYaw;
            setAIMoveSpeed(.25F);
            walk(p.moveStrafing * .5F, p.moveForward);
        }
    }

    /** Shot out of the air, it drops and won't fly again for a while. */
    private static final class ShotDownGoal extends MountGoals.MountGoal<EntityAmphithere> {

        ShotDownGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return mob.falling;
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public void tick() {
            if (mob.airborne() && !mob.onGround && !mob.isInWater()) {
                moveControl().launch(mob.motionX, Math.max(-.8, mob.motionY - .25), mob.motionZ);
                return;
            }
            mob.falling = false;
            mob.cooldown = mob.isTamed() ? 50 : 12000;
            mob.fly(false);
        }
    }

    private static final class AttackGoal extends MountGoals.MountGoal<EntityAmphithere> {

        private int nextHit;

        AttackGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            EntityLivingBase target = mob.getAttackTarget();
            return target != null && target.isEntityAlive()
                && !mob.isChild()
                && target != mob.getOwner()
                && target != mob.riddenByEntity
                && mob.getDistanceSqToEntity(target) <= 1024
                && !(target instanceof EntityPlayer player && player.capabilities.disableDamage);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            EntityLivingBase target = mob.getAttackTarget();
            if (target == null) return;
            lookControl().setLookAt(target, 30, 30);
            if (mob.getDistanceSqToEntity(target) < 7 && mob.ticksExisted >= nextHit && mob.canEntityBeSeen(target)) {
                nextHit = mob.ticksExisted + 20;
                mob.swingItem();
                target.attackEntityFrom(DamageSource.causeMobDamage(mob), 7);
                if (random().nextInt(3) == 0) {
                    target.addVelocity((target.posX - mob.posX) * .38, .4, (target.posZ - mob.posZ) * .38);
                    mob.playSound(mob.sound("gust"), 1, 1);
                } else mob.playSound(mob.sound("bite"), 1, 1);
            }
            if (mob.airborne()) go(target.posX, target.posY + .5, target.posZ, .39);
            else navigation().moveTo(target, 1.25);
        }
    }

    private static final class FollowGoal extends MountGoals.MountGoal<EntityAmphithere> {

        FollowGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            if (mob.orders.mode != PetOrders.FOLLOW || mob.isChild()) return false;
            EntityLivingBase owner = mob.getOwner();
            return owner != null && mob.getDistanceSqToEntity(owner) > 16;
        }

        @Override
        public void tick() {
            EntityLivingBase owner = mob.getOwner();
            if (owner == null) return;
            lookControl().setLookAt(owner, 30, 30);
            if (!mob.airborne()) mob.fly(true);
            if (mob.airborne()) go(owner.posX, owner.posY + 2, owner.posZ, .45);
            else navigation().moveTo(owner, 1.2);
        }
    }

    /** Wanders the air, or circles over its home. */
    private static final class CircleGoal extends MountGoals.IdleFlight<EntityAmphithere> {

        CircleGoal(String path) {
            super(path, 200, 600, 600, .27, a -> a.cooldown == 0 && a.riddenByEntity == null);
        }

        @Override
        protected boolean orbits() {
            net.minecraft.util.ChunkCoordinates home = mob.orders.home;
            if (home == null || mob.orders.mode == PetOrders.FOLLOW && mob.getOwner() != null) return false;
            double phase = mob.ticksExisted * .022;
            go(home.posX + 9 * Math.cos(phase), home.posY + 6, home.posZ + 9 * Math.sin(phase), .27);
            return true;
        }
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
