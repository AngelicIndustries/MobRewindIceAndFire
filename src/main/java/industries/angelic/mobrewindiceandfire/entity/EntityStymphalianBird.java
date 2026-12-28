package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;
import java.util.UUID;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.Flier;
import industries.angelic.behavioral.compat.alexsmobs.goal.AIFlyIdle;
import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.FlightMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.SpawnRules;

public final class EntityStymphalianBird extends Fiend implements Flier {

    private static final NavProfile NAV = NavProfile.MODERN_WALKER.whenever(
        EntityStymphalianBird::isFlying,
        NavProfile.of(Free.flyer())
            .direct());

    public static final Behavior<EntityStymphalianBird> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityStymphalianBird>targetSelector()
                    .add(1, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, true))
                    .add(2, "players", p -> new Prey<>(p, EntityPlayer.class, 10))
                    .add(3, "villagers", p -> new Prey<>(p, EntityVillager.class, 20))
                    .add(4, "golems", p -> new Prey<>(p, EntityGolem.class, 20))
                    .add(
                        5,
                        "animals",
                        p -> ModernGoals.onlyWhen(b -> Config.birdsHuntAnimals, new Prey<>(p, EntityAnimal.class, 20)))
                    .build(),
                ModernGoals.<EntityStymphalianBird>goalSelector()
                    .add(0, "flee", FleeVictorGoal::new)
                    .add(1, "leaveWater", LeaveWaterGoal::new)
                    .add(2, "attack", AttackGoal::new)
                    .add(3, "flock", FlockGoal::new)
                    .add(4, "flyIdle", FlyIdleGoal::new)
                    .add(5, "wander", p -> new RandomStrollGoal<>(p, NAV, .6))
                    .add(6, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 6))
                    .add(6, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls()))
        .walk(WalkProfile.NATURAL)
        .motor(
            SwitchMotor.flying(
                EntityStymphalianBird::isFlying,
                FlightMotor.Profile.thrust(.7F)
                    .brakingVertically()))
        .build();

    private String victor = "";
    private EntityLivingBase scare;
    private EntityStymphalianBird leader = this;
    private int timeFlying;
    private float flight, prevFlight;

    public EntityStymphalianBird(World w) {
        super(w);
        wings = WingSpace.create(this);
        setSize(1.3F, 1.2F);
        experienceValue = 10;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(24);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.3);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(Config.birdRange);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
    }

    @Override
    protected boolean isValidLightLevel() {
        return true;
    }

    @Override
    public float getBlockPathWeight(int x, int y, int z) {
        return 0;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    public int getTotalArmorValue() {
        return 4;
    }

    @Override
    public boolean isFlying() {
        return dataWatcher.getWatchableObjectByte(20) != 0;
    }

    @Override
    public void setFlying(boolean value) {
        dataWatcher.updateObject(20, (byte) (value && WingSpace.canFly(this) ? 1 : 0));
    }

    @Override
    public int getTimeFlying() {
        return timeFlying;
    }

    public float flightPose(float partial) {
        return prevFlight + (flight - prevFlight) * partial;
    }

    public boolean isVictor(EntityLivingBase e) {
        return !victor.isEmpty() && victor.equals(
            e.getUniqueID()
                .toString());
    }

    /** Whose moves it follows; itself when it leads or is alone. */
    EntityStymphalianBird leader() {
        if (leader != this && !leader.isEntityAlive()) leader = this;
        return leader;
    }

    /** Joins the flock of a bird nearby. */
    private void flock() {
        if (!CreatureConfig.flocks) return;
        double range = Config.birdFlockRange;
        for (Object o : worldObj
            .getEntitiesWithinAABB(EntityStymphalianBird.class, boundingBox.expand(range, 10, range))) {
            EntityStymphalianBird mate = (EntityStymphalianBird) o;
            // The lowest number leads, so that all birds agree.
            if (mate.isEntityAlive() && mate.leader()
                .getEntityId() < leader().getEntityId()) leader = mate.leader();
        }
    }

    @Override
    public void setAttackTarget(EntityLivingBase prey) {
        if (prey != null && isVictor(prey)) return;
        boolean fresh = prey != null && prey != getAttackTarget();
        super.setAttackTarget(prey);
        if (!fresh || leader() != this) return;
        double range = Config.birdFlockRange;
        for (Object o : worldObj
            .getEntitiesWithinAABB(EntityStymphalianBird.class, boundingBox.expand(range, 20, range))) {
            EntityStymphalianBird mate = (EntityStymphalianBird) o;
            if (mate != this && mate.leader() == this && mate.getAttackTarget() == null) mate.setAttackTarget(prey);
        }
    }

    @Override
    public void onDeath(DamageSource src) {
        super.onDeath(src);
        if (worldObj.isRemote || !dead || !(src.getEntity() instanceof EntityLivingBase killer)) return;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityStymphalianBird.class, boundingBox.expand(40, 20, 40))) {
            EntityStymphalianBird mate = (EntityStymphalianBird) o;
            if (mate == this) continue;
            mate.victor = killer.getUniqueID()
                .toString();
            mate.setAttackTarget(null);
            mate.scare = killer;
        }
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        timeFlying = isFlying() ? timeFlying + 1 : 0;
        prevFlight = flight;
        flight = MathHelper.clamp_float(flight + (isFlying() ? .05F : -.05F), 0, 1);
    }

    @Override
    public void moveEntityWithHeading(float side, float forward) {
        if (!worldObj.isRemote && isFlying() && !WingSpace.canFly(this)) setFlying(false);
        if (worldObj.isRemote || !isFlying()) super.moveEntityWithHeading(side, forward);
        else {
            FlightMotor.travel(this);
            fallDistance = 0;
        }
    }

    private static final class Prey<T extends EntityLivingBase>
        extends TargetGoals.NearestAttackable<EntityStymphalianBird, T> {

        Prey(String path, Class<T> type, int interval) {
            super(path, NAV, type, interval, true, prey -> true);
        }

        @Override
        protected boolean canAttack(EntityLivingBase prey) {
            return !mob.isVictor(prey) && super.canAttack(prey);
        }
    }

    /** Keeps up with the leader of its flock, and comes down where it has. */
    private static final class FlockGoal extends ModernGoal<EntityStymphalianBird> {

        private static final double STRAYED = 360, HOME = 60;
        private int nextLook;
        private double x, z;

        FlockGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (mob.ticksExisted >= nextLook) {
                nextLook = mob.ticksExisted + 60 + random().nextInt(40);
                mob.flock();
            }
            EntityStymphalianBird leader = mob.leader();
            return leader != mob
                && (mob.getDistanceSqToEntity(leader) > STRAYED || mob.isFlying() && !leader.isFlying());
        }

        @Override
        public boolean canContinueToUse() {
            EntityStymphalianBird leader = mob.leader();
            return leader != mob && (leader.isFlying() ? mob.getDistanceSqToEntity(leader) > HOME : mob.isFlying());
        }

        @Override
        public void start() {
            mob.setFlying(true);
            x = random().nextInt(9) - 4;
            z = random().nextInt(9) - 4;
        }

        @Override
        public void stop() {
            moveControl().stop();
        }

        @Override
        public void tick() {
            EntityStymphalianBird leader = mob.leader();
            boolean landed = !leader.isFlying();
            double dx = leader.posX + x - mob.posX, dz = leader.posZ + z - mob.posZ;
            if (landed && mob.onGround && dx * dx + dz * dz < HOME) {
                mob.setFlying(false);
                return;
            }
            boolean over = dx * dx + dz * dz < 9;
            moveControl()
                .setWantedPosition(leader.posX + x, leader.posY + (landed ? over ? -1 : 4 : 1), leader.posZ + z, 1);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    /** Only a leader takes off by itself. */
    private static final class FlyIdleGoal extends AIFlyIdle<EntityStymphalianBird> {

        FlyIdleGoal(String path) {
            super(path, NAV, 100, 500);
        }

        @Override
        public boolean canUse() {
            return (mob.isFlying() || mob.leader() == mob) && super.canUse();
        }

        @Override
        protected Vec3 spotInView() {
            Vec3 spot = super.spotInView();
            if (spot != null) spot.yCoord = Math.min(
                spot.yCoord,
                Math.max(
                    Config.birdHeight + Habitat.terrainShift(mob.worldObj),
                    mob.worldObj
                        .getHeightValue(MathHelper.floor_double(spot.xCoord), MathHelper.floor_double(spot.zCoord))
                        + 2));
            return spot;
        }
    }

    /** Birds that saw one of theirs killed fly off from whoever did it, then and whenever they meet again. */
    private static final class FleeVictorGoal extends ModernGoal<EntityStymphalianBird> {

        private int nextLook, until;
        private double x, y, z;

        FleeVictorGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (mob.scare == null && !mob.victor.isEmpty() && mob.ticksExisted >= nextLook) {
                nextLook = mob.ticksExisted + 20;
                EntityLivingBase victor = victor();
                if (victor != null && victor.isEntityAlive()
                    && mob.boundingBox.expand(14, 10, 14)
                        .intersectsWith(victor.boundingBox)
                    && mob.canEntityBeSeen(victor)) mob.scare = victor;
            }
            return mob.scare != null;
        }

        /** Nearly always a player, whom the world finds without a search. */
        private EntityLivingBase victor() {
            UUID id = UUID.fromString(mob.victor);
            EntityPlayer player = mob.worldObj.func_152378_a(id);
            if (player != null) return player;
            for (Object o : mob.worldObj
                .getEntitiesWithinAABB(EntityLiving.class, mob.boundingBox.expand(14, 10, 14))) {
                EntityLiving other = (EntityLiving) o;
                if (id.equals(other.getUniqueID())) return other;
            }
            return null;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.ticksExisted < until;
        }

        @Override
        public void start() {
            double away = Math.atan2(mob.posZ - mob.scare.posZ, mob.posX - mob.scare.posX) + random().nextDouble() - .5;
            mob.scare = null;
            mob.setAttackTarget(null);
            x = mob.posX + Math.cos(away) * 25;
            y = mob.posY + 5;
            z = mob.posZ + Math.sin(away) * 25;
            until = mob.ticksExisted + 75;
            mob.setFlying(true);
        }

        @Override
        public void stop() {
            navigation().stop();
            moveControl().stop();
        }

        @Override
        public void tick() {
            if (!mob.isFlying()) mob.setFlying(true);
            navigation().moveTo(x, y, z, 1);
        }
    }

    private static final class LeaveWaterGoal extends ModernGoal<EntityStymphalianBird> {

        LeaveWaterGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return mob.isInWater();
        }

        @Override
        public void tick() {
            if (!mob.isFlying()) mob.setFlying(true);
            if (mob.isFlying()) moveControl().setWantedPosition(mob.posX, mob.posY + 3, mob.posZ, .8);
            else jumpControl().jump();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    /** Hovers level with its prey to shed two volleys of feathers, closes in and pecks. */
    private static final class AttackGoal extends ModernGoal<EntityStymphalianBird> {

        private static final int VOLLEY = 30, PECK = 20;
        private static final double REACH = 3;
        private int volley, peck;
        private double x, z;

        AttackGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            EntityLivingBase prey = mob.getAttackTarget();
            return prey != null && prey.isEntityAlive() && !mob.isVictor(prey);
        }

        @Override
        public void start() {
            volley = peck = 0;
        }

        @Override
        public void stop() {
            navigation().stop();
            moveControl().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            EntityLivingBase prey = mob.getAttackTarget();
            if (prey == null) return;
            lookControl().setLookAt(prey, 60, 40);
            if (peck > 0) peck--;
            double distance = mob.getDistanceSqToEntity(prey);
            if (volley == 0 && distance >= REACH && distance < 225 && mob.canEntityBeSeen(prey)) {
                volley = VOLLEY;
                mob.actor()
                    .play(Actor.ANIMATION_SHOOT_ARROWS);
                x = mob.posX;
                z = mob.posZ;
            }
            if (volley > 0) {
                int tick = VOLLEY + 1 - volley--;
                if (!mob.isFlying()) mob.setFlying(true);
                if (mob.isFlying()) moveControl().setWantedPosition(x, prey.posY + 2.5, z, .4);
                if ((tick == 7 || tick == 14) && distance < 400 && mob.canEntityBeSeen(prey)) {
                    mob.playSound(mob.sound("attack"), 1, 1);
                    for (int i = 0; i < 4; i++) {
                        mob.playSound("random.bow", 1, 1 / (random().nextFloat() * .4F + .8F));
                        mob.worldObj.spawnEntityInWorld(new EntityStymphalianFeather(mob, prey, i % 2 == 0 ? 1 : -1));
                    }
                }
                return;
            }
            if (distance < REACH) {
                if (mob.onGround) mob.setFlying(false);
                if (peck == 0) {
                    mob.actor()
                        .play(Actor.ANIMATION_PECK);
                    peck = PECK;
                }
                if (peck == 13 && mob.canEntityBeSeen(prey)) mob.attackEntityAsMob(prey);
            } else if (!mob.isFlying()) mob.setFlying(true);
            navigation().moveTo(prey.posX, prey.posY + (mob.isFlying() ? .5 : 0), prey.posZ, 1);
        }
    }

    private String sound(String kind) {
        return CommonProxy.ID + ":stymphalian_bird." + kind;
    }

    @Override
    protected String getLivingSound() {
        return sound("idle");
    }

    @Override
    protected String getHurtSound() {
        return sound("hurt");
    }

    @Override
    protected String getDeathSound() {
        return sound("die");
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        roll(
            3,
            looting,
            "ingotCopper",
            1,
            3,
            Items.iron_ingot,
            -1,
            4,
            "nuggetCopper",
            -1,
            4,
            CommonProxy.birdFeather,
            2,
            6);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.birdSkull, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setBoolean("Flying", isFlying());
        n.setString("VictorUUID", victor);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        setFlying(n.getBoolean("Flying"));
        victor = n.getString("VictorUUID");
    }

    final WingSpace wings;

    @Override
    public void onUpdate() {
        if (wings != null) wings.update(this);
        super.onUpdate();
    }

    @Override
    public boolean getCanSpawnHere() {
        return SpawnRules.builtin(getClass()) ? super.getCanSpawnHere() : SpawnRules.accepts(this);
    }
}
