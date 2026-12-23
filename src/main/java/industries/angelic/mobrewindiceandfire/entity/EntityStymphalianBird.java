package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;

import industries.angelic.behavioral.entity.MobLocomotion;
import industries.angelic.mobrewindiceandfire.CommonProxy;

public final class EntityStymphalianBird extends EntityMob implements HitPart.BoundedOwner {

    private final AirTravel air = new AirTravel(this);

    private String victor = "";
    private int attackTime, peck, cruise;
    private double goalX, goalY, goalZ;
    private float flight, prevFlight;

    public EntityStymphalianBird(World w) {
        super(w);
        targets = CreatureParts.create(this);
        wings = WingSpace.create(this);
        setSize(1.3F, 1.2F);
        experienceValue = 10;
        tasks.addTask(3, new EntityAIWander(this, .8));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        targetTasks.addTask(
            2,
            new EntityAINearestAttackableTarget(
                this,
                EntityPlayer.class,
                10,
                true,
                false,
                entity -> !isVictor((EntityLivingBase) entity)));
        targetTasks.addTask(3, new EntityAINearestAttackableTarget(this, EntityVillager.class, 20, true));
        targetTasks.addTask(4, new EntityAINearestAttackableTarget(this, EntityGolem.class, 20, true));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(24);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(48);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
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
    protected void fall(float distance) {}

    @Override
    public int getTotalArmorValue() {
        return 4;
    }

    public boolean flying() {
        return dataWatcher.getWatchableObjectByte(20) != 0;
    }

    private void fly(boolean value) {
        if (value && !WingSpace.canFly(this)) value = false;
        dataWatcher.updateObject(20, (byte) (value ? 1 : 0));
    }

    public float flightPose(float partial) {
        return prevFlight + (flight - prevFlight) * partial;
    }

    public boolean isVictor(EntityLivingBase e) {
        return !victor.isEmpty() && victor.equals(
            e.getUniqueID()
                .toString());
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
            mate.flee(killer);
        }
    }

    private void flee(EntityLivingBase threat) {
        double dx = posX - threat.posX, dz = posZ - threat.posZ;
        double a = Math.atan2(dz, dx) + rand.nextDouble() - .5;
        goalX = posX + Math.cos(a) * 18;
        goalY = posY + 5;
        goalZ = posZ + Math.sin(a) * 18;
        cruise = 75;
        fly(true);
        attackTime = peck = 0;
    }

    private void flight(double x, double y, double z, double speed, boolean turn) {
        if (!WingSpace.canFly(this)) {
            fly(false);
            cruise = 0;
            attackTime = 0;
            motionY = Math.min(0, motionY);
            if (onGround && ticksExisted % 10 == 0) getNavigator().tryMoveToXYZ(x, posY, z, 1);
            super.moveEntityWithHeading(moveStrafing, moveForward);
            return;
        }
        double dx = x - posX, dy = y - posY, dz = z - posZ;
        double factor = speed / Math.max(1, Math.sqrt(dx * dx + dy * dy + dz * dz));
        air.approach(dx * factor, dy * factor, dz * factor, .25);
        if (turn && dx * dx + dz * dz > .04) {
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            rotationYaw += MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(yaw - rotationYaw), -15, 15);
        }
        rotationYawHead = renderYawOffset = rotationYaw;
        air.move();
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        prevFlight = flight;
        flight = MathHelper.clamp_float(flight + (flying() ? .1F : -.1F), 0, 1);
    }

    @Override
    public void moveEntityWithHeading(float side, float forward) {
        if (worldObj.isRemote) {
            MobLocomotion.updateHorizontalGait(this);
            return;
        }
        if (!victor.isEmpty() && ticksExisted % 20 == 0) {
            for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(14, 10, 14))) {
                EntityLivingBase v = (EntityLivingBase) o;
                if (isVictor(v) && v.isEntityAlive() && canEntityBeSeen(v)) {
                    flee(v);
                    break;
                }
            }
        }
        EntityLivingBase prey = getAttackTarget();
        if (prey != null && (!prey.isEntityAlive() || prey instanceof EntityStymphalianBird
            || isVictor(prey)
            || prey instanceof EntityPlayer p && p.capabilities.disableDamage)) {
            setAttackTarget(null);
            prey = null;
        }
        if (peck > 0) peck--;
        if (cruise > 0) {
            cruise--;
            flight(goalX, goalY, goalZ, .37, true);
            return;
        }
        if (prey != null) {
            double d = getDistanceSqToEntity(prey);
            faceEntity(prey, 60, 40);
            if (attackTime == 0 && d > 3 && d < 225 && canEntityBeSeen(prey)) attackTime = 30;
            if (attackTime > 0) {
                fly(true);
                int tick = 31 - attackTime--;
                if ((tick == 7 || tick == 14) && canEntityBeSeen(prey) && d < 400) {
                    playSound(sound("attack"), 1, 1);
                    swingItem();
                    for (int i = 0; i < 4; i++)
                        worldObj.spawnEntityInWorld(new EntityStymphalianFeather(this, prey, i % 2 == 0 ? 1 : -1));
                }
                flight(posX, prey.posY + 2.5, posZ, .15, false);
                return;
            }
            if (d < 3) {
                if (peck == 0) {
                    swingItem();
                    peck = 20;
                }
                if (peck == 13 && canEntityBeSeen(prey)) attackEntityAsMob(prey);
            } else {
                fly(true);
                flight(prey.posX, prey.posY + 1, prey.posZ, .35, false);
                return;
            }
        } else {
            attackTime = 0;
            if (onGround && rand.nextInt(150) == 0) {
                goalX = posX + rand.nextInt(25) - 12;
                goalY = posY + 4 + rand.nextInt(5);
                goalZ = posZ + rand.nextInt(25) - 12;
                cruise = 50;
                fly(true);
                if (flying()) motionY = .25;
                else cruise = 0;
            }
        }
        if (isInWater()) {
            fly(true);
            flight(posX, posY + 2, posZ, .3, false);
            return;
        }
        if (flying() && !onGround) {
            flight(posX, posY - 1, posZ, .18, false);
            return;
        }
        if (onGround) fly(false);
        super.moveEntityWithHeading(side, forward);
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
        dropItem(CommonProxy.birdFeather, 2 + rand.nextInt(5 + looting));
        int iron = rand.nextInt(6 + looting) - 1;
        if (iron > 0) dropItem(Items.iron_ingot, iron);
        for (net.minecraft.item.ItemStack copper : OreDictionary.getOres("ingotCopper")) {
            if (copper.getItemDamage() == OreDictionary.WILDCARD_VALUE) continue;
            net.minecraft.item.ItemStack stack = copper.copy();
            stack.stackSize = 1 + rand.nextInt(3 + looting);
            entityDropItem(stack, 0);
            break;
        }
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.birdSkull, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setBoolean("Flying", flying());
        n.setString("VictorUUID", victor);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        fly(n.getBoolean("Flying"));
        victor = n.getString("VictorUUID");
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
    public void onUpdate() {
        super.onUpdate();
        if (wings != null) wings.update(this);
        if (targets != null) targets.place(this);
    }
}
