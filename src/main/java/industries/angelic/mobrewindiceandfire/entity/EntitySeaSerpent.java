package industries.angelic.mobrewindiceandfire.entity;

import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.IEntityMultiPart;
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

import industries.angelic.behavioral.entity.body.Tail;
import industries.angelic.mobrewindiceandfire.CommonProxy;

public final class EntitySeaSerpent extends EntityCreature implements IEntityMultiPart {

    public static final String[] COLORS = { "blue", "bronze", "deepblue", "green", "purple", "red", "teal" };
    private static final double[] LENGTHS = { 5.8, 7.7, 7.9, 8.6, 11, 14 };
    private static final int NECK = 6;
    private final Segment[] segments = new Segment[NECK + 2 * LENGTHS.length];
    private Tail tail;
    private float lastScale;
    private int jumpCooldown = 100, roarTime, swimTime, blocked, leap;
    private boolean leftWater;
    private float bearing;
    private double depth;
    private int bite, roar;
    public float swim, prevSwim, cycle, prevCycle;

    public EntitySeaSerpent(World world) {
        super(world);
        for (int i = 0; i < segments.length; i++) segments[i] = new Segment(this, i);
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
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(20 * strength);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(4 * strength);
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
        for (int i = 0; i < segments.length; i++) {
            float width = i < NECK ? .48F : Math.max(.40F, .48F - (i - NECK) * .01F);
            segments[i].resize(lastScale * width);
        }
    }

    private static final class Segment extends EntityDragonPart {

        Segment(EntitySeaSerpent mob, int i) {
            super(mob, (i < NECK ? "neck" : "tail") + i, .5F, .5F);
        }

        void resize(float width) {
            setSize(width, width);
        }

        void place(double x, double y, double z) {
            prevPosX = lastTickPosX = posX;
            prevPosY = lastTickPosY = posY;
            prevPosZ = lastTickPosZ = posZ;
            setPosition(x, y - height * .5, z);
        }
    }

    @Override
    public EntityDragonPart[] getParts() {
        return segments;
    }

    @Override
    public World func_82194_d() {
        return worldObj;
    }

    @Override
    public boolean attackEntityFromPart(EntityDragonPart part, DamageSource src, float amount) {
        return part.entityDragonObj == this && attackEntityFrom(src, amount);
    }

    private void positionBody() {
        double yaw = Math.toRadians(rotationYaw), pitch = Math.toRadians(rotationPitch);
        for (int i = 0; i < NECK; i++) {
            double d = (i + 1) * .39 * scale();
            segments[i].place(
                posX - d * Math.sin(yaw) * Math.cos(pitch),
                posY + height * .5 - d * Math.sin(pitch),
                posZ + d * Math.cos(yaw) * Math.cos(pitch));
        }
        tail.update(this);
        for (int i = 0; i < LENGTHS.length; i++) {
            for (int j = 0; j < 2; j++) {
                double f = .25 + .5 * j;
                segments[NECK + 2 * i + j].place(
                    tail.x(i) * (1 - f) + tail.x(i + 1) * f,
                    tail.y(i) * (1 - f) + tail.y(i + 1) * f,
                    tail.z(i) * (1 - f) + tail.z(i + 1) * f);
            }
        }
    }

    @Override
    public void onUpdate() {
        resize();
        double x = posX, y = posY, z = posZ;
        super.onUpdate();
        renderYawOffset = rotationYawHead = rotationYaw;
        positionBody();
        if (worldObj.isRemote) {
            if (bite > 0) bite--;
            if (roar > 0) roar--;
            double speed = Math.sqrt(getDistanceSq(x, y, z));
            prevCycle = cycle;
            prevSwim = swim;
            float wanted = isInWater() && speed > .01 && speed < 2 ? (float) Math.min(1, speed * 5) : 0;
            swim += MathHelper.clamp_float(wanted - swim, -.15F, .15F);
            cycle += swim * .14F;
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
        return src != DamageSource.inWall && src != DamageSource.drown
            && src != DamageSource.fall
            && src.getEntity() != this
            && super.attackEntityFrom(src, damage);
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
        if (ticksExisted % 15 != 0) return null;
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

    @Override
    protected void updateAITasks() {
        // Vanilla resets head pitch every tick. The whole serpent banks around the body.
        float pitch = rotationPitch;
        super.updateAITasks();
        rotationPitch = pitch;
        EntityLivingBase target = choose();
        if (target != getAttackTarget()) setAttackTarget(target);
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
        dataWatcher.updateObject(23, (byte) 0);
        if (!isInWater()) return;
        boolean surface = !water(posX, boundingBox.maxY + .2, posZ);
        roarTime++;
        if (surface && roarTime > 300 && bite == 0) {
            roar = 40;
            roarTime = 0;
            playSound(CommonProxy.ID + ":sea_serpent.roar", 4, 1);
            worldObj.setEntityState(this, (byte) 50);
        }
        if (roar > 0) {
            motionY *= .5;
            motionX *= .85;
            motionZ *= .85;
            return;
        }
        boolean visible = target != null && canEntityBeSeen(target);
        if (visible && hits(target)) {
            if (bite == 0) {
                bite = 15;
                playSound(CommonProxy.ID + ":sea_serpent.bite", 1, 1);
                worldObj.setEntityState(this, (byte) 49);
            }
        } else if (visible && target.isInWater() && getDistanceSqToEntity(target) > 900 * scale() * scale()) {
            dataWatcher.updateObject(23, (byte) 2);
            if (ticksExisted % 10 == 0) {
                playSound(CommonProxy.ID + ":sea_serpent.breath", 1, 1);
                worldObj.spawnEntityInWorld(new EntitySerpentBubble(this, segments[NECK - 1], target));
            }
        }
        swim(target, visible, surface);
    }

    private void swim(EntityLivingBase target, boolean visible, boolean surface) {
        double middle = posY + height * .5;
        if (blocked > 0) blocked--;
        if (isCollidedHorizontally && blocked == 0) {
            blocked = 30;
            bearing = rotationYaw + 130;
            depth = middle + 1;
        } else if (blocked == 0 && visible) {
            bearing = (float) Math.toDegrees(Math.atan2(posX - target.posX, target.posZ - posZ));
            depth = target.posY + target.height * .5;
            swimTime = 0;
        } else if (blocked == 0 && --swimTime <= 0) {
            bearing = rotationYaw + rand.nextFloat() * 120 - 60;
            depth = middle + rand.nextDouble() * 8 - 4;
            swimTime = 50 + rand.nextInt(65);
        }
        float limit = Math.min(7, 14 / scale());
        float turn = MathHelper.wrapAngleTo180_float(bearing - rotationYaw);
        rotationYaw += MathHelper.clamp_float(turn, -limit, limit);
        double yaw = Math.toRadians(rotationYaw), dx = -Math.sin(yaw), dz = Math.cos(yaw);
        double ahead = 1 + 2.45 * scale();
        if (blocked == 0 && ticksExisted % 4 == 0 && water(posX, middle, posZ) && !clear(dx, dz, ahead, middle)) {
            bearing = rotationYaw + (clear(dz, -dx, ahead, middle) ? -100 : 100);
            blocked = (int) Math.ceil(100 / limit) + 5;
        }
        boolean nearSurface = visible && !water(target.posX, target.boundingBox.maxY + .2, target.posZ);
        if (surface && blocked == 0
            && jumpCooldown == 0
            && Math.abs(turn) < 20
            && (nearSurface && getDistanceSqToEntity(target) < 144 || !visible && rand.nextInt(60) == 0)
            && water(posX, middle, posZ)
            && clear(dx, dz, 16, middle)
            && worldObj.isAirBlock(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(boundingBox.maxY + 1),
                MathHelper.floor_double(posZ))) {
            jumpCooldown = 100 + rand.nextInt(100);
            leap = 60;
            leftWater = false;
            dataWatcher.updateObject(23, (byte) 1);
            motionX = .52 * dx;
            motionZ = .52 * dz;
            motionY = .95 + rand.nextDouble() * .35;
            return;
        }
        double speed = getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue()
            * (visible ? 1.4 : .78);
        if (Math.abs(turn) > 55 || blocked > 0 || visible && hits(target)) speed *= .22;
        motionX += (dx * speed - motionX) * .2;
        motionZ += (dz * speed - motionZ) * .2;
        // Steer to a bounded depth. Reversing the vertical impulse at the surface makes the
        // serpent pitch back and forth whenever its original waypoint was above the water.
        boolean rising = nearSurface || !visible && roarTime > 285;
        double aim = rising ? middle + 2 : depth;
        int floor = MathHelper.floor_double(posY), ceiling = floor;
        if (!water(posX, floor, posZ) && water(posX, floor - 1, posZ)) {
            floor--;
            ceiling = floor;
        }
        while (ceiling < posY + height + 3 && water(posX, ceiling, posZ)) ceiling++;
        while (floor > posY - 3 && water(posX, floor - 1, posZ)) floor--;
        double low = floor + height * .5 + .12, high = ceiling - height * .5 - (rising ? .05 : .65);
        aim = Math.max(low, Math.min(aim, high));
        double vy = Math.max(-.22, Math.min(.18, (aim - middle) * .14));
        if (surface && !rising && posY > floor + .3 && boundingBox.maxY > ceiling) vy = -.22;
        motionY += (vy - motionY) * .48;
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
