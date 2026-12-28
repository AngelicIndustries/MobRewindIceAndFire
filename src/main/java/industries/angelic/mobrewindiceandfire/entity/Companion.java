package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.behavioral.entity.MobLocomotion;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.SpawnRules;

public abstract class Companion extends EntityTameable implements HitPart.BoundedOwner, Actor.Host {

    private final Actor actor = Actor.of(this);
    private final AirTravel air;
    private final String species;
    private final int variants;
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
        if (!SpawnRules.builtin(getClass())) return SpawnRules.accepts(this);
        if (!(this instanceof EntityCockatrice || this instanceof EntityHippogryph)) return super.getCanSpawnHere();
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(boundingBox.minY),
            z = MathHelper.floor_double(posZ);
        net.minecraft.block.Block ground = worldObj.getBlock(x, y - 1, z);
        return (Habitat.turf(ground)
            || this instanceof EntityHippogryph && (Habitat.rock(ground) || Habitat.badlands(ground)))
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
        worldObj.setEntityState(this, (byte) 7);
        industries.angelic.mobrewindiceandfire.Achievements.tamed(p, this);
    }

    protected void stay(boolean value) {
        aiSit.setSitting(value);
        setSitting(value);
    }

    /** Says something about itself to a player. */
    final void tell(EntityPlayer p, String key, Object... more) {
        Object[] words = new Object[more.length + 1];
        words[0] = new ChatComponentTranslation("entity." + CommonProxy.ID + "." + species + ".name");
        System.arraycopy(more, 0, words, 1, more.length);
        p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + "." + key, words));
    }

    /** Whether something is another pet of its owner. */
    protected final boolean kin(Entity e) {
        return isTamed() && e instanceof EntityTameable pet
            && pet.isTamed()
            && func_152113_b().equals(pet.func_152113_b());
    }

    @Override
    public boolean isOnSameTeam(EntityLivingBase other) {
        return kin(other) || super.isOnSameTeam(other);
    }

    @Override
    protected int getExperiencePoints(EntityPlayer p) {
        return experienceValue > 0 ? experienceValue : super.getExperiencePoints(p);
    }

    /** Heals by itself, half a heart in about 45 seconds. */
    protected final void mend() {
        if (CreatureConfig.heals && rand.nextInt(900) == 0) heal(1);
    }

    protected static void consume(EntityPlayer p) {
        if (!p.capabilities.isCreativeMode && --p.getHeldItem().stackSize <= 0)
            p.inventory.setInventorySlotContents(p.inventory.currentItem, null);
    }

    protected double limitAscent(double rise) {
        return boundingBox.maxY + 3 >= Habitat.ceiling(worldObj) ? Math.min(-.15, rise) : rise;
    }

    /** The speed modifier for so many blocks a tick, for motors that scale it by the movement attribute. */
    final double pace(double blocks) {
        // Slowness VII leaves no speed at all, and dividing by it would lose the mob in NaN.
        return blocks / Math.max(.01, getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue());
    }

    /** Moves a swimmer as its motor or rider has it, without sinking. */
    protected final void swim() {
        motionY = limitAscent(motionY);
        moveEntity(motionX, motionY, motionZ);
        motionX *= .9;
        motionY *= .9;
        motionZ *= .9;
        fallDistance = 0;
        MobLocomotion.updateHorizontalGait(this);
    }

    /** Under a rider. */
    protected final void glide(double vx, double vy, double vz, double gain) {
        boolean flying = this instanceof Mount m && m.airborne();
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
    public final Actor actor() {
        return actor;
    }

    @Override
    public void playLivingSound() {
        super.playLivingSound();
        if (!worldObj.isRemote) actor.offer(Actor.ANIMATION_SPEAK);
    }

    @Override
    protected void damageEntity(DamageSource source, float damage) {
        super.damageEntity(source, damage);
        if (!worldObj.isRemote && isEntityAlive()) actor.offer(Actor.ANIMATION_SPEAK);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleHealthUpdate(byte status) {
        if (!actor.hear(status)) super.handleHealthUpdate(status);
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

    /** Throws something back from itself, whatever hit it. */
    protected final void shove(Entity victim, double force, double lift) {
        double dx = victim.posX - posX, dz = victim.posZ - posZ, length = Math.max(.01, Math.hypot(dx, dz));
        victim.addVelocity(force * dx / length, lift, force * dz / length);
        victim.velocityChanged = true;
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
        actor.update();
        if (wings != null) wings.update(this);
        if (targets != null) targets.place(this);
    }
}
