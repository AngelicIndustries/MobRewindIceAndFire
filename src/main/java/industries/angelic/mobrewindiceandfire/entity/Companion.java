package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.entity.MobLocomotion;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Habitat;

public abstract class Companion extends EntityTameable implements HitPart.BoundedOwner {

    private final AirTravel air;
    private final String species;
    private final int variants;
    protected double goalX, goalY, goalZ;
    protected int goalTime;
    private int itemSearch;
    private EntityItem snack;

    protected Companion(World world, String name, float w, float h, int count) {
        super(world);
        targets = CreatureParts.create(this);
        wings = WingSpace.create(this);
        air = wings == null ? null : new AirTravel(this);
        species = name;
        variants = count;
        setSize(w, h);
        stepHeight = 1;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(40);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.3);
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    // EntityAnimal hardcodes vanilla grass. Keep its daylight and clearance checks on modded ground.
    @Override
    public boolean getCanSpawnHere() {
        if (!(this instanceof EntityCockatrice || this instanceof EntityHippogryph)) return super.getCanSpawnHere();
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(boundingBox.minY),
            z = MathHelper.floor_double(posZ);
        net.minecraft.block.Block ground = worldObj.getBlock(x, y - 1, z);
        return (Habitat.turf(ground) || this instanceof EntityHippogryph && Habitat.rock(ground))
            && worldObj.getFullBlockLightValue(x, y, z) > 8
            && worldObj.checkNoEntityCollision(boundingBox)
            && worldObj.getCollidingBoundingBoxes(this, boundingBox)
                .isEmpty()
            && !worldObj.isAnyLiquid(boundingBox);
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public boolean isBreedingItem(ItemStack food) {
        return false;
    }

    public int variant() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    public void setVariant(int index) {
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(index, 0, variants - 1));
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData data) {
        setVariant(rand.nextInt(variants));
        return super.onSpawnWithEgg(data);
    }

    public boolean owns(EntityPlayer p) {
        return isTamed() && p.getUniqueID()
            .toString()
            .equals(func_152113_b());
    }

    public void tame(EntityPlayer p) {
        func_152115_b(
            p.getUniqueID()
                .toString());
        setTamed(true);
        setAttackTarget(null);
        setRevengeTarget(null);
        getNavigator().clearPathEntity();
        worldObj.setEntityState(this, (byte) 7);
    }

    protected void stay(boolean value) {
        aiSit.setSitting(value);
        setSitting(value);
        getNavigator().clearPathEntity();
        goalTime = 0;
    }

    protected static void consume(EntityPlayer p) {
        if (!p.capabilities.isCreativeMode && --p.getHeldItem().stackSize <= 0)
            p.inventory.setInventorySlotContents(p.inventory.currentItem, null);
    }

    protected double limitAscent(double rise) {
        return boundingBox.maxY + 3 >= Habitat.ceiling(worldObj) ? Math.min(-.15, rise) : rise;
    }

    protected final void glide(double vx, double vy, double vz, double gain) {
        boolean flying = this instanceof EntityPixie || this instanceof Mount m && m.airborne();
        if (flying && !WingSpace.canFly(this)) {
            if (this instanceof Mount m) m.fly(false);
            motionY = Math.min(0, motionY);
            walk(0, 0);
            return;
        }
        if (flying) air.approach(vx, vy, vz, gain);
        else {
            motionX += (vx - motionX) * gain;
            motionY += (vy - motionY) * gain;
            motionZ += (vz - motionZ) * gain;
        }
        motionY = limitAscent(motionY);
        if (riddenByEntity == null && motionX * motionX + motionZ * motionZ > .0004) {
            float desired = (float) Math.toDegrees(Math.atan2(-motionX, motionZ));
            rotationYaw += MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(desired - rotationYaw), -14, 14);
            rotationYawHead = renderYawOffset = rotationYaw;
        }
        if (flying) air.move();
        else {
            moveEntity(motionX, motionY, motionZ);
            fallDistance = 0;
            MobLocomotion.updateHorizontalGait(this);
        }
    }

    protected final void seek(double x, double y, double z, double speed) {
        double dx = x - posX, dy = y - posY, dz = z - posZ;
        double scale = speed / Math.max(1, Math.sqrt(dx * dx + dy * dy + dz * dz));
        glide(dx * scale, dy * scale, dz * scale, .23);
    }

    protected void wander(double speed, boolean water) {
        if (--goalTime <= 0 || isCollidedHorizontally || getDistanceSq(goalX, goalY, goalZ) < 1) {
            goalTime = 25 + rand.nextInt(40);
            int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ);
            goalX = posX;
            goalY = posY;
            goalZ = posZ;
            for (int attempt = 0; attempt < 8; attempt++) {
                int a = x + rand.nextInt(15) - 7, b = y + rand.nextInt(7) - 3, c = z + rand.nextInt(15) - 7;
                if (!worldObj.blockExists(a, b, c)) continue;
                if (water) {
                    if (!waterAt(a, b, c) || !waterAt(a, b + 1, c)) continue;
                } else {
                    if (b < 1 || !worldObj.isAirBlock(a, b, c) || !worldObj.isAirBlock(a, b + 1, c)) continue;
                    int ground = b;
                    while (ground > b - 7 && worldObj.isAirBlock(a, ground - 1, c)) ground--;
                    if (b - ground >= 6) continue;
                }
                goalX = a + .5;
                goalY = b + .2;
                goalZ = c + .5;
                break;
            }
        }
        seek(goalX, goalY, goalZ, speed);
    }

    protected boolean waterAt(int x, int y, int z) {
        return worldObj.getBlock(x, y, z)
            .getMaterial() == net.minecraft.block.material.Material.water;
    }

    protected boolean accepts(ItemStack stack) {
        return false;
    }

    protected EntityItem food() {
        if (snack != null && (snack.isDead || getDistanceSqToEntity(snack) > 144
            || !accepts(snack.getEntityItem())
            || !canEntityBeSeen(snack))) snack = null;
        if (snack == null && --itemSearch <= 0) {
            itemSearch = 10;
            double best = 100;
            for (Object o : worldObj.getEntitiesWithinAABB(EntityItem.class, boundingBox.expand(10, 5, 10))) {
                EntityItem e = (EntityItem) o;
                double dist = getDistanceSqToEntity(e);
                if (!e.isDead && dist < best && accepts(e.getEntityItem()) && canEntityBeSeen(e)) {
                    snack = e;
                    best = dist;
                }
            }
        }
        return snack;
    }

    protected EntityPlayer eat(EntityItem food) {
        return eat(food, false);
    }

    protected EntityPlayer eat(EntityItem food, boolean keepStack) {
        String name = food.func_145800_j();
        EntityPlayer player = name == null ? null : worldObj.getPlayerEntityByName(name);
        ItemStack stack = food.getEntityItem();
        if (--stack.stackSize == 0) food.setDead();
        else food.setEntityItemStack(stack);
        snack = keepStack && !food.isDead ? food : null;
        playSound("random.eat", .8F, 1);
        return player;
    }

    protected String sound(String kind) {
        return CommonProxy.ID + ":" + species + "." + kind;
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
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Variant", variant());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setVariant(tag.getInteger("Variant"));
    }

    @Override
    public void moveEntityWithHeading(float side, float forward) {
        if (worldObj.isRemote) MobLocomotion.updateHorizontalGait(this);
        else {
            if (wings != null && this instanceof Mount m && m.airborne() && !WingSpace.canFly(this)) {
                m.fly(false);
                motionY = Math.min(motionY, 0);
                fallDistance = 0;
            }
            travel(side, forward);
        }
    }

    protected void dropRoll(net.minecraft.item.Item item, int max, int looting) {
        int count = rand.nextInt(max + 1) + rand.nextInt(looting + 1);
        if (count > 0) dropItem(item, count);
    }

    protected abstract void travel(float side, float forward);

    protected void walk(float side, float forward) {
        super.moveEntityWithHeading(side, forward);
    }

    final WingSpace wings;
    private final CreatureParts targets;

    @Override
    public net.minecraft.util.AxisAlignedBB partBounds() {
        return targets == null ? null : targets.bounds;
    }

    @Override
    public net.minecraft.entity.boss.EntityDragonPart[] getParts() {
        return targets == null ? null : targets.parts;
    }

    @Override
    public void moveEntity(double dx, double dy, double dz) {
        TerrainClearance.move(this, targets == null ? null : targets.clearance, dx, dy, dz, super::moveEntity);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (wings != null) wings.update(this);
        if (targets != null) targets.place(this);
    }
}
