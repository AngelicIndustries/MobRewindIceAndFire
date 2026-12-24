package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraftforge.common.IPlantable;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Motor;
import industries.angelic.behavioral.entity.body.Tail;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.CreatureConfig;

public final class EntitySeaSerpent extends EntityCreature implements HitPart.Owner {

    /** It has no path to find: it steers by its bearing and what is ahead. */
    private static final NavProfile NAV = NavProfile.of(Free.swimmer())
        .direct();

    public static final Behavior<EntitySeaSerpent> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntitySeaSerpent>targetSelector()
                    .add(1, "prey", PreyGoal::new)
                    .build(),
                ModernGoals.<EntitySeaSerpent>goalSelector()
                    .add(1, "swim", SwimGoal::new)
                    .add(1, "beached", BeachedGoal::new)
                    .build(),
                ModernGoals.controls(serpent -> false, 0)))
        .motor((serpent, behavior) -> new Swim(serpent))
        // Its body banks as one, and turns only as far as the walls let it.
        .rotationOwnedByMob()
        .headOwnedByMob()
        .build();

    public static final String[] COLORS = { "blue", "bronze", "deepblue", "green", "purple", "red", "teal" };
    private static final double[] LENGTHS = { 5.8, 7.7, 7.9, 8.6, 11, 14 };
    // Neck1 has two sections. HeadFront is the last biting part and emits the bubbles.
    private static final int NECK = 7;
    private final HitPart[] segments = BodyPose.parts(this);
    // Two Neck1 targets through BodyLower. The tail already follows the path around blocks.
    private final TerrainClearance clearance = new TerrainClearance(segments, 9);
    private Tail tail;
    private float lastScale;
    private int jumpCooldown = 100, roarTime, nextLook, leap;
    private boolean leftWater;
    private int bite, roar, speech;
    public float swim, prevSwim, cycle, prevCycle;

    public EntitySeaSerpent(World world) {
        super(world);
        resize();
        ignoreFrustumCheck = true;
        isImmuneToFire = true;
        experienceValue = 15;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
        dataWatcher.addObject(21, 2F);
        dataWatcher.addObject(22, (byte) 0);
        dataWatcher.addObject(23, (byte) 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(40);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.25);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(64);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(8);
    }

    public int variant() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    public float scale() {
        return dataWatcher.getWatchableObjectFloat(21);
    }

    public boolean ancient() {
        return dataWatcher.getWatchableObjectByte(22) != 0;
    }

    public boolean breaching() {
        return dataWatcher.getWatchableObjectByte(23) == 1;
    }

    public boolean breathing() {
        return dataWatcher.getWatchableObjectByte(23) == 2;
    }

    public int biteTicks() {
        return bite;
    }

    public int roarTicks() {
        return roar;
    }

    /** How far a call opens its jaw. */
    public float speech(float partial) {
        return speech == 0 || bite > 0 || roar > 0 ? 0
            : Math.min(1, Math.min(speech - partial, 15 - speech + partial) / 5);
    }

    private void speak() {
        if (!worldObj.isRemote && bite == 0 && roar == 0) worldObj.setEntityState(this, (byte) 48);
    }

    @Override
    public void playLivingSound() {
        super.playLivingSound();
        speak();
    }

    @Override
    public int getTotalArmorValue() {
        return 3;
    }

    public float[] bends(float partial) {
        return tail.bends(partial);
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData group) {
        randomize(rand, 16);
        return group;
    }

    public void randomize(Random random, int chance) {
        boolean elder = random.nextInt(chance) == 0;
        configure(
            random.nextInt(COLORS.length),
            elder ? 6 + random.nextFloat() * 3 : 1.5F + random.nextFloat() * 4,
            elder);
        setHealth(getMaxHealth());
    }

    private void configure(int color, float size, boolean elder) {
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(color, 0, COLORS.length - 1));
        dataWatcher.updateObject(21, Float.isFinite(size) ? MathHelper.clamp_float(size, 1.5F, 9) : 2F);
        dataWatcher.updateObject(22, (byte) (elder ? 1 : 0));
        float strength = scale() * (elder ? 1.5F : 1);
        getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(Math.max(10, Config.serpentHealth * strength));
        getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(Math.max(4, Config.serpentAttack * strength));
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(Math.min(.25, .15 * strength));
        experienceValue = elder ? 30 : 15;
        resize();
    }

    private void resize() {
        if (lastScale == scale()) return;
        lastScale = scale();
        double x = posX, y = posY, z = posZ;
        setSize(lastScale * .5F, lastScale * .5F);
        setPosition(x, y, z);
        double[] lengths = new double[LENGTHS.length], radius = new double[LENGTHS.length];
        for (int i = 0; i < LENGTHS.length; i++) {
            lengths[i] = LENGTHS[i] * lastScale / 16;
            radius[i] = lastScale * (.18 - .015 * i);
        }
        tail = new Tail(.14 * lastScale, height * .5, lengths, radius, 30);
    }

    @Override
    public EntityDragonPart[] getParts() {
        return segments;
    }

    @Override
    public void moveEntity(double dx, double dy, double dz) {
        TerrainClearance.move(this, clearance, dx, dy, dz, super::moveEntity);
    }

    @Override
    public void onUpdate() {
        resize();
        double x = posX, y = posY, z = posZ;
        super.onUpdate();
        renderYawOffset = rotationYawHead = rotationYaw;
        clearance.turn(this);
        tail.update(this);
        if (worldObj.isRemote) {
            if (bite > 0) bite--;
            if (roar > 0) roar--;
            if (speech > 0) speech--;
            if (isInWater()) bubble();
        }
        double speed = Math.sqrt(getDistanceSq(x, y, z));
        prevCycle = cycle;
        prevSwim = swim;
        float wanted = isInWater() && speed > .01 && speed < 2 ? (float) Math.min(1, speed * 5) : 0;
        swim += MathHelper.clamp_float(wanted - swim, -.15F, .15F);
        cycle += swim * .14F;
        BodyPose.of("seaserpent")
            .place(this, segments, scale());
        clearance.remember(this);
    }

    private void bubble() {
        for (int i = (int) scale(); i > 0; i--) {
            double x = posX + (rand.nextFloat() * 2 - 1) * width, y = posY + .5 + rand.nextFloat() * height,
                z = posZ + (rand.nextFloat() * 2 - 1) * width;
            if (water(x, y, z)) worldObj.spawnParticle("bubble", x, y, z, 0, 0, 0);
        }
    }

    /** Clears plants and leaves that stand around it. */
    private void clearPlants() {
        if (!Config.serpentGriefing || !worldObj.getGameRules()
            .getGameRuleBooleanValue("mobGriefing")) return;
        int x0 = MathHelper.floor_double(boundingBox.minX) - 2, x1 = MathHelper.floor_double(boundingBox.maxX) + 2;
        int y0 = MathHelper.floor_double(boundingBox.minY) - 1, y1 = MathHelper.floor_double(boundingBox.maxY) + 2;
        int z0 = MathHelper.floor_double(boundingBox.minZ) - 2, z1 = MathHelper.floor_double(boundingBox.maxZ) + 2;
        if (!worldObj.checkChunksExist(x0, y0, z0, x1, y1, z1)) return;
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
            Block b = worldObj.getBlock(x, y, z);
            if ((b instanceof IPlantable || b.isLeaves(worldObj, x, y, z)) && !b.getMaterial()
                .isLiquid() && industries.angelic.mobrewindiceandfire.api.GriefEvent.allows(this, x, y, z))
                worldObj.func_147480_a(x, y, z, true);
        }
    }

    @Override
    public boolean handleWaterMovement() {
        inWater = worldObj.isMaterialInBB(boundingBox.contract(.001, .001, .001), Material.water);
        if (inWater) {
            fallDistance = 0;
            extinguish();
        }
        return inWater;
    }

    @Override
    public boolean isPushedByWater() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    public boolean attackEntityFrom(DamageSource src, float damage) {
        if (src == DamageSource.inWall || src == DamageSource.drown
            || src == DamageSource.fall
            || src.getEntity() == this
            || !super.attackEntityFrom(src, damage)) return false;
        speak();
        if (CreatureConfig.alarm && !worldObj.isRemote
            && src.getEntity() instanceof EntityLivingBase attacker
            && targetable(attacker))
            for (Object o : worldObj.getEntitiesWithinAABB(EntitySeaSerpent.class, boundingBox.expand(64, 10, 64))) {
                EntitySeaSerpent mate = (EntitySeaSerpent) o;
                if (mate != this && mate.getAttackTarget() == null) mate.setRevengeTarget(attacker);
            }
        return true;
    }

    private boolean water(double x, double y, double z) {
        int a = MathHelper.floor_double(x), b = MathHelper.floor_double(y), c = MathHelper.floor_double(z);
        return worldObj.blockExists(a, b, c) && worldObj.getBlock(a, b, c)
            .getMaterial() == Material.water;
    }

    private boolean targetable(EntityLivingBase e) {
        return e != null && e.isEntityAlive()
            && !(e instanceof EntitySeaSerpent)
            && !(e instanceof EntityPlayer p
                && (p.capabilities.disableDamage || worldObj.difficultySetting == EnumDifficulty.PEACEFUL));
    }

    private EntityLivingBase choose() {
        EntityLivingBase target = getAttackTarget();
        if (targetable(target) && getDistanceSqToEntity(target) < 96 * 96
            && (target.isInWater() || target instanceof EntityPlayer || target == getAITarget())) return target;
        if (targetable(getAITarget()) && getDistanceSqToEntity(getAITarget()) < 4096) return getAITarget();
        if (ticksExisted < nextLook) return null;
        nextLook = ticksExisted + 12 + rand.nextInt(6);
        double range = 64 * 64;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(64, 20, 64))) {
            EntityLivingBase e = (EntityLivingBase) o;
            if (!targetable(e) || !e.isInWater() && !(e instanceof EntityPlayer)) continue;
            double d = getDistanceSqToEntity(e);
            if (d < range && canEntityBeSeen(e)) {
                target = e;
                range = d;
            }
        }
        return range < 64 * 64 ? target : null;
    }

    private boolean hits(EntityLivingBase prey) {
        if (boundingBox.expand(1, 1, 1)
            .intersectsWith(prey.boundingBox)) return true;
        for (int i = 0; i < NECK; i++) if (segments[i].boundingBox.expand(.8, .8, .8)
            .intersectsWith(prey.boundingBox)) return true;
        return false;
    }

    private void hurt(EntityLivingBase e) {
        e.attackEntityFrom(
            DamageSource.causeMobDamage(this),
            (float) getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue());
        if (e.ridingEntity instanceof EntityBoat boat) boat.attackEntityFrom(DamageSource.causeMobDamage(this), 10);
    }

    private void splash() {
        playSound(CommonProxy.ID + ":sea_serpent.splash", 5, .75F);
        double radius = 2 * scale();
        for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(radius, 2, radius))) {
            EntityLivingBase e = (EntityLivingBase) o;
            if (!targetable(e) || !canEntityBeSeen(e)) continue;
            hurt(e);
            double angle = Math.atan2(e.posZ - posZ, e.posX - posX);
            e.addVelocity(.3 * scale() * Math.cos(angle), .45, .3 * scale() * Math.sin(angle));
        }
        worldObj.setEntityState(this, (byte) 51);
    }

    @Override
    public void handleHealthUpdate(byte status) {
        if (status == 49) bite = 15;
        else if (status == 50) roar = 40;
        else if (status == 48) speech = 15;
        else if (status == 51) {
            for (int i = 0; i < 35 * scale(); i++) worldObj.spawnParticle(
                "splash",
                posX + rand.nextGaussian() * width,
                posY + height,
                posZ + rand.nextGaussian() * width,
                0,
                .4,
                0);
        } else super.handleHealthUpdate(status);
    }

    /** What it does in the water besides swimming: bites, leaps and roars run their course every tick. */
    private void act() {
        EntityLivingBase target = getAttackTarget();
        if (jumpCooldown > 0) jumpCooldown--;
        if (roar > 0) roar--;
        if (bite > 0 && --bite == 9 && target != null && hits(target) && canEntityBeSeen(target)) hurt(target);
        if (leap > 0) {
            if (!isInWater()) leftWater = true;
            if (leftWater && isInWater() && motionY < 0) {
                splash();
                leap = 0;
            } else if (--leap > 0 && !onGround) return;
            leap = 0;
        }
        if (breaching() || !isInWater()) dataWatcher.updateObject(23, (byte) 0);
        if (isInWater()) roarTime++;
    }

    @Override
    public void onLivingUpdate() {
        if (!worldObj.isRemote && isEntityAlive()) {
            if (worldObj.difficultySetting == EnumDifficulty.PEACEFUL) {
                setDead();
                return;
            }
            act();
            if (ticksExisted % 5 == 0) clearPlants();
        }
        super.onLivingUpdate();
    }

    private boolean surfaced() {
        return !water(posX, boundingBox.maxY + .2, posZ);
    }

    /** Turns toward where it is sent as fast as its length allows, and swims the way it faces. */
    private static final class Swim implements Motor {

        private final EntitySeaSerpent body;

        Swim(EntitySeaSerpent body) {
            this.body = body;
        }

        @Override
        public void rest() {
            body.moveForward = body.moveStrafing = 0;
            body.setJumping(false);
        }

        @Override
        public void commit(Move move) {
            rest();
            if (move != null && move.isLaunch()) {
                body.motionX = move.launchX();
                body.motionY = move.launchY();
                body.motionZ = move.launchZ();
                return;
            }
            if (body.leap > 0) return;
            if (move == null) {
                if (!body.isInWater()) return;
                body.motionX *= .85;
                body.motionY *= .5;
                body.motionZ *= .85;
                return;
            }
            body.rotationYaw = Angles.approach(body.rotationYaw, move.yawFrom(body.posX, body.posZ), body.turnLimit());
            double yaw = Math.toRadians(body.rotationYaw),
                speed = move.speed() * body.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                    .getAttributeValue();
            body.motionX += (-Math.sin(yaw) * speed - body.motionX) * .2;
            body.motionZ += (Math.cos(yaw) * speed - body.motionZ) * .2;
            double rise = MathHelper.clamp_double((move.y() - body.posY) * .14, -.22, .18);
            body.motionY += (rise - body.motionY) * .48;
        }
    }

    private float turnLimit() {
        return Math.min(7, 14 / scale());
    }

    private static final class PreyGoal extends ModernGoal<EntitySeaSerpent> {

        private EntityLivingBase prey;

        PreyGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            prey = mob.choose();
            return prey != null;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.getAttackTarget() == prey && canUse();
        }

        @Override
        public void start() {
            mob.setAttackTarget(prey);
        }

        @Override
        public void stop() {
            mob.setAttackTarget(null);
        }
    }

    private static final class SwimGoal extends ModernGoal<EntitySeaSerpent> {

        private int turn, turned, nextProbe, nextBubble;
        private float bearing;
        private double depth;

        SwimGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return mob.isInWater() && mob.leap == 0;
        }

        @Override
        public void start() {
            bearing = mob.rotationYaw;
            turn = turned = 0;
        }

        @Override
        public void stop() {
            moveControl().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            EntityLivingBase target = mob.getAttackTarget();
            boolean surface = mob.surfaced();
            if (surface && mob.roarTime > 300 && mob.bite == 0) {
                mob.roar = 40;
                mob.roarTime = 0;
                mob.playSound(CommonProxy.ID + ":sea_serpent.roar", 4, 1);
                mob.worldObj.setEntityState(mob, (byte) 50);
            }
            boolean visible = target != null && mob.canEntityBeSeen(target);
            boolean breathes = false;
            if (mob.roar == 0 && visible) {
                if (mob.hits(target)) {
                    if (mob.bite == 0) {
                        mob.bite = 15;
                        mob.playSound(CommonProxy.ID + ":sea_serpent.bite", 1, 1);
                        mob.worldObj.setEntityState(mob, (byte) 49);
                    }
                } else if (target.isInWater() && mob.getDistanceSqToEntity(target) > 900 * mob.scale() * mob.scale()) {
                    breathes = true;
                    if (mob.ticksExisted >= nextBubble) {
                        nextBubble = mob.ticksExisted + 10;
                        mob.playSound(CommonProxy.ID + ":sea_serpent.breath", 1, 1);
                        mob.worldObj.spawnEntityInWorld(new EntitySerpentBubble(mob, mob.segments[NECK - 1], target));
                    }
                }
            }
            mob.dataWatcher.updateObject(23, (byte) (breathes ? 2 : 0));
            if (mob.roar > 0) moveControl().stop();
            else swim(target, visible, surface);
        }

        private void swim(EntityLivingBase target, boolean visible, boolean surface) {
            int now = mob.ticksExisted;
            double middle = mob.posY + mob.height * .5;
            if (mob.isCollidedHorizontally && now >= turned) {
                turned = now + 30;
                bearing = mob.rotationYaw + 130;
                depth = middle + 1;
            } else if (now >= turned && visible) {
                bearing = (float) Math.toDegrees(Math.atan2(mob.posX - target.posX, target.posZ - mob.posZ));
                depth = target.posY + target.height * .5;
                turn = 0;
            } else if (now >= turned && now >= turn) {
                bearing = mob.rotationYaw + random().nextFloat() * 120 - 60;
                depth = middle + random().nextDouble() * 8 - 4;
                turn = now + 50 + random().nextInt(65);
            }
            double yaw = Math.toRadians(mob.rotationYaw), dx = -Math.sin(yaw), dz = Math.cos(yaw);
            double ahead = 1 + 2.45 * mob.scale();
            boolean wet = mob.water(mob.posX, middle, mob.posZ);
            if (now >= turned && now >= nextProbe && wet) {
                nextProbe = now + 4;
                if (!mob.clear(dx, dz, ahead, middle)) {
                    bearing = mob.rotationYaw + (mob.clear(dz, -dx, ahead, middle) ? -100 : 100);
                    turned = now + (int) Math.ceil(100 / mob.turnLimit()) + 5;
                }
            }
            boolean turning = now < turned;
            float off = Math.abs(MathHelper.wrapAngleTo180_float(bearing - mob.rotationYaw));
            boolean nearSurface = visible && !mob.water(target.posX, target.boundingBox.maxY + .2, target.posZ);
            if (surface && !turning
                && mob.jumpCooldown == 0
                && off < 20
                && (nearSurface && mob.getDistanceSqToEntity(target) < 300 || !visible && random().nextInt(60) == 0)
                && wet
                && mob.clear(dx, dz, 16, middle)
                && mob.worldObj.isAirBlock(
                    MathHelper.floor_double(mob.posX),
                    MathHelper.floor_double(mob.boundingBox.maxY + 1),
                    MathHelper.floor_double(mob.posZ))) {
                breach(dx, dz);
                return;
            }
            double speed = visible ? 1.4 : .78;
            if (off > 55 || turning || visible && mob.hits(target)) speed *= .22;
            double a = Math.toRadians(bearing);
            moveControl().setWantedPosition(
                mob.posX - Math.sin(a) * 16,
                mob.posY + level(middle, surface, nearSurface || !visible && mob.roarTime > 285),
                mob.posZ + Math.cos(a) * 16,
                speed);
        }

        private void breach(double dx, double dz) {
            mob.jumpCooldown = mob.getAttackTarget() == null ? 100 + random().nextInt(100) : 32 + random().nextInt(32);
            mob.leap = 60;
            mob.leftWater = false;
            mob.dataWatcher.updateObject(23, (byte) 1);
            moveControl().launch(.52 * dx, .95 + random().nextDouble() * .35, .52 * dz);
        }

        /**
         * How far to rise to a bounded depth. Reversing the vertical impulse at the surface makes the serpent pitch
         * back and forth whenever its original waypoint was above the water.
         */
        private double level(double middle, boolean surface, boolean rising) {
            int floor = MathHelper.floor_double(mob.posY), ceiling = floor;
            if (!mob.water(mob.posX, floor, mob.posZ) && mob.water(mob.posX, floor - 1, mob.posZ)) {
                floor--;
                ceiling = floor;
            }
            while (ceiling < mob.posY + mob.height + 3 && mob.water(mob.posX, ceiling, mob.posZ)) ceiling++;
            while (floor > mob.posY - 3 && mob.water(mob.posX, floor - 1, mob.posZ)) floor--;
            if (surface && !rising && mob.posY > floor + .3 && mob.boundingBox.maxY > ceiling) return -2;
            double low = floor + mob.height * .5 + .12, high = ceiling - mob.height * .5 - (rising ? .05 : .65);
            return Math.max(low, Math.min(rising ? middle + 2 : depth, high)) - middle;
        }
    }

    /** Stranded, it throws itself toward water nearby. */
    private static final class BeachedGoal extends ModernGoal<EntitySeaSerpent> {

        private int nextLook, nextFlop;
        private double x, z;

        BeachedGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (mob.isInWater() || mob.leap > 0 || !mob.onGround || mob.ticksExisted < nextLook) return false;
            nextLook = mob.ticksExisted + 10;
            for (int i = 0; i < 15; i++) {
                double a = mob.posX + random().nextInt(33) - 16, c = mob.posZ + random().nextInt(33) - 16;
                for (int down = -2; down < 6; down++) if (mob.water(a, mob.posY - down, c)) {
                    x = a;
                    z = c;
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.isInWater() && mob.ticksExisted < nextLook + 100;
        }

        @Override
        public void stop() {
            moveControl().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (!mob.onGround || mob.ticksExisted < nextFlop) return;
            nextFlop = mob.ticksExisted + 12;
            double dx = x - mob.posX, dz = z - mob.posZ, far = Math.max(1, Math.hypot(dx, dz));
            mob.rotationYaw = Angles
                .approach(mob.rotationYaw, (float) Math.toDegrees(Math.atan2(-dx, dz)), 5 * mob.turnLimit());
            moveControl().launch(.6 * dx / far, .42, .6 * dz / far);
        }
    }

    private boolean clear(double dx, double dz, double reach, double middle) {
        double x = posX + dx * reach, z = posZ + dz * reach;
        return water(x, middle, z) && water(posX + dx * reach * .5, middle, posZ + dz * reach * .5)
            && worldObj
                .rayTraceBlocks(Vec3.createVectorHelper(posX, middle, posZ), Vec3.createVectorHelper(x, middle, z))
                == null;
    }

    @Override
    public void moveEntityWithHeading(float side, float forward) {
        if (worldObj.isRemote) return;
        if (isInWater() || leap > 0) {
            moveEntity(motionX, motionY, motionZ);
            if (leap > 0) {
                motionY -= .08;
                motionX *= .99;
                motionZ *= .99;
            } else {
                motionX *= .96;
                motionY *= .94;
                motionZ *= .96;
            }
        } else super.moveEntityWithHeading(side, forward);
        float desired = leap > 0 ? (float) Math.toDegrees(-Math.atan2(motionY, .55)) : (float) (-motionY * 140);
        if (Math.abs(motionY) < .018 || !isInWater() && leap <= 0) desired = 0;
        rotationPitch += MathHelper.clamp_float(desired - rotationPitch, -4, 4);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Variant", variant());
        tag.setFloat("Scale", scale());
        tag.setBoolean("Ancient", ancient());
        tag.setInteger("JumpCooldown", jumpCooldown);
        tag.setInteger("RoarTime", roarTime);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        configure(
            tag.getInteger("Variant"),
            tag.hasKey("Scale") ? tag.getFloat("Scale") : 2,
            tag.getBoolean("Ancient"));
        if (!tag.hasKey("Health") && !tag.hasKey("HealF")) setHealth(getMaxHealth());
        if (tag.hasKey("JumpCooldown")) jumpCooldown = MathHelper.clamp_int(tag.getInteger("JumpCooldown"), 0, 200);
        roarTime = MathHelper.clamp_int(tag.getInteger("RoarTime"), 0, 301);
    }

    @Override
    protected String getLivingSound() {
        return CommonProxy.ID + ":sea_serpent.idle";
    }

    @Override
    protected String getHurtSound() {
        return CommonProxy.ID + ":sea_serpent.hurt";
    }

    @Override
    protected String getDeathSound() {
        return CommonProxy.ID + ":sea_serpent.die";
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        float size = scale() * (ancient() ? 2 : 1);
        dropItem(CommonProxy.serpentScales[variant()], 1 + rand.nextInt(1 + (int) Math.ceil(size * 3)));
        dropItem(CommonProxy.serpentTooth, 1 + rand.nextInt(1 + (int) Math.ceil(size * 2)));
        if (player && rand.nextFloat() < .025 + .01 * looting) dropItem(CommonProxy.serpentSkull, 1);
    }
}
