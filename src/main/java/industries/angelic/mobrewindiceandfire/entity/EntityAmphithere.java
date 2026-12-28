package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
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
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.SpawnRules;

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
                            new AvoidEntityGoal<>(p, NAV, EntityPlayer.class, 32, .8, 1.8)))
                    .add(5, "snack", p -> new MountGoals.Snack<>(p, 5))
                    .add(5, "follow", FollowGoal::new)
                    .add(6, "fly", CircleGoal::new)
                    .add(7, "wander", p -> new RandomStrollGoal<>(p, NAV, .8))
                    .add(9, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 6))
                    .add(9, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls(a -> a.rider() != null, .2)))
        .walk(WalkProfile.NATURAL)
        .motor(SwitchMotor.flying(Mount::airborne, FLIGHT))
        .rotationOwnedByMobWhile(Mount::carried)
        .build();

    private final PetOrders orders = new PetOrders(this, false);
    private int ridingTime, cooldown;
    private Entity prey;
    private boolean falling;
    private String trainer = "";

    public EntityAmphithere(World world) {
        super(world, "amphithere", 2.5F, 1.25F, 5);
        experienceValue = 10;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(Config.amphithereHealth);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(32);
    }

    @Override
    public boolean getCanSpawnHere() {
        if (!SpawnRules.builtin(getClass())) return SpawnRules.accepts(this);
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
    protected boolean accepts(ItemStack s) {
        return s.getItem() == Items.dye && s.getItemDamage() == 3;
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
    protected float mostRoll() {
        return !CreatureConfig.roll ? 0 : riddenByEntity == null ? 70 : 40;
    }

    @Override
    protected double seatHeight() {
        return airborne() ? .7 : .56;
    }

    @Override
    public void land() {
        falling = true;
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
            if (accepts(held)) {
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

    @Override
    protected double riderReach() {
        return 2.5;
    }

    @Override
    public boolean attackEntityAsMob(Entity victim) {
        Clip playing = actor().getAnimation();
        if (victim == getOwner() || playing != null && playing != Actor.ANIMATION_SPEAK) return false;
        prey = victim;
        actor().play(
            rider() != null || rand.nextBoolean() ? Actor.ANIMATION_BITE
                : airborne() || rand.nextBoolean() ? Actor.ANIMATION_WING_BLAST : Actor.ANIMATION_TAIL_WHIP);
        return true;
    }

    @Override
    public void act(Clip clip, int tick) {
        if (worldObj.isRemote) return;
        DamageSource source = DamageSource.causeMobDamage(this);
        if (tick == 1 && (clip == Actor.ANIMATION_BITE || clip == Actor.ANIMATION_BITE_RIDER))
            playSound(sound("bite"), 1, 1);
        if (clip == Actor.ANIMATION_BITE_RIDER) {
            if (tick == 6 && !isTamed() && riddenByEntity != null) riddenByEntity.attackEntityFrom(source, 1);
            return;
        }
        if (tick == 5 && clip == Actor.ANIMATION_WING_BLAST) playSound(sound("gust"), 1, 1);
        if (prey == null || prey.isDead) return;
        double distance = getDistanceSqToEntity(prey);
        if (clip == Actor.ANIMATION_WING_BLAST) {
            if (tick > 5 && tick < 22 && distance < 25 && prey.attackEntityFrom(source, 3))
                shove(prey, .5, prey.onGround ? .4 : 0);
        } else if (tick == 7) {
            // A rider aims from the saddle.
            if (clip == Actor.ANIMATION_BITE && distance < (rider() == null ? 10 : 36)
                && prey.attackEntityFrom(source, Config.amphithereAttack)) shove(prey, .6, .1);
            if (clip == Actor.ANIMATION_TAIL_WHIP && distance < 10
                && prey.attackEntityFrom(source, Config.amphithereAttack)) shove(prey, .5, prey.onGround ? .4 : 0);
        }
    }

    // Its wings lie open while they beat at something on the ground.
    @Override
    protected boolean wingsOut() {
        return airborne() || actor().getAnimation() == Actor.ANIMATION_WING_BLAST;
    }

    @Override
    protected float foldingSpeed() {
        return .025F;
    }

    private void train(EntityPlayer p) {
        String id = p.getUniqueID()
            .toString();
        if (!trainer.equals(id)) {
            trainer = id;
            ridingTime = 0;
        }
        if (++ridingTime >= Config.amphithereTameTime) {
            tame(p);
            cooldown = ridingTime = 0;
            trainer = "";
        } else if (rand.nextInt(15) == 0) actor().offer(Actor.ANIMATION_BITE_RIDER);
    }

    @Override
    protected void travel(float side, float forward) {
        if (cooldown > 0) cooldown--;
        if (!isTamed() && riddenByEntity instanceof EntityPlayer student) train(student);
        else if (ridingTime > 0) {
            ridingTime = 0;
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
            double reach = 4 * mob.width * mob.width + target.width;
            if (mob.getDistanceSqToEntity(target) < reach && mob.ticksExisted >= nextHit
                && mob.canEntityBeSeen(target)
                && mob.attackEntityAsMob(target)) nextHit = mob.ticksExisted + 20;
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
            return owner != null && mob.getDistanceSqToEntity(owner) > (mob.airborne() ? 1024 : 100);
        }

        @Override
        public boolean canContinueToUse() {
            EntityLivingBase owner = mob.getOwner();
            return owner != null && mob.orders.mode == PetOrders.FOLLOW
                && mob.getDistanceSqToEntity(owner) > (mob.airborne() ? 225 : 4);
        }

        @Override
        public void tick() {
            EntityLivingBase owner = mob.getOwner();
            if (owner == null) return;
            if (mob.orders.rejoin(owner)) return;
            lookControl().setLookAt(owner, 30, 30);
            if (mob.airborne()) go(owner.posX, owner.posY + 7, owner.posZ, .45);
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
            EntityLivingBase owner = mob.orders.mode == PetOrders.FOLLOW ? mob.getOwner() : null;
            net.minecraft.util.ChunkCoordinates home = mob.orders.home;
            if (owner != null) circle(owner.posX, owner.posY + 7, owner.posZ, 5);
            else if (home != null) circle(home.posX, home.posY + 30, home.posZ, 30);
            else return false;
            return true;
        }

        private void circle(double x, double y, double z, double radius) {
            double phase = mob.ticksExisted * .2 / radius;
            go(x + radius * Math.cos(phase), y, z + radius * Math.sin(phase), .27);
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
