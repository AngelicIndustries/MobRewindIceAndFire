package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.entity.MobLocomotion;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityGhost extends EntityMob {

    private final AirTravel air = new AirTravel(this);

    private int phase, windup;
    private EntityLivingBase quarry;
    private double x, y, z;
    private boolean fromChest;

    public EntityGhost(World w) {
        super(w);
        setSize(.8F, 1.9F);
        isImmuneToFire = true;
        noClip = true;
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 10, false));
        targetTasks.addTask(3, new EntityAINearestAttackableTarget(this, EntityVillager.class, 20, false));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(30);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(64);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
        dataWatcher.addObject(21, (byte) 0);
    }

    public int color() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    public int fade() {
        return dataWatcher.getWatchableObjectByte(21);
    }

    private void setColor(int v) {
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(v, -1, 2));
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData data) {
        setColor(rand.nextInt(200) == 0 ? -1 : rand.nextInt(3));
        return super.onSpawnWithEgg(data);
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack stack = p.getHeldItem();
        if (color() == -1 || stack == null || stack.getItem() != CommonProxy.manuscript) return super.interact(p);
        if (!worldObj.isRemote) {
            setColor(-1);
            Companion.consume(p);
            playSound("random.orb", .5F, 1);
        }
        return true;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public void applyEntityCollision(Entity other) {}

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    public int getTotalArmorValue() {
        return 1;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        return effect.getPotionID() != Potion.poison.id && effect.getPotionID() != Potion.wither.id
            && super.isPotionApplicable(effect);
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (src == DamageSource.inWall || src == DamageSource.cactus
            || src == DamageSource.drown
            || src == DamageSource.fallingBlock
            || src == DamageSource.anvil
            || src.isFireDamage()) return false;
        return super.attackEntityFrom(src, amount);
    }

    private void glide(double tx, double ty, double tz, double speed) {
        double dx = tx - posX, dy = ty - posY, dz = tz - posZ;
        double factor = speed / Math.max(1, Math.sqrt(dx * dx + dy * dy + dz * dz));
        air.approach(dx * factor, dy * factor, dz * factor, .25);
        air.move();
    }

    @Override
    public void moveEntityWithHeading(float side, float forward) {
        if (worldObj.isRemote) {
            MobLocomotion.updateHorizontalGait(this);
            return;
        }
        if (!fromChest && worldObj.isDaytime()
            && worldObj.canBlockSeeTheSky(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY) + 4,
                MathHelper.floor_double(posZ))) {
            dataWatcher.updateObject(21, (byte) Math.min(100, fade() + 1));
            if (fade() == 100) setInvisible(true);
            setAttackTarget(null);
            quarry = null;
            motionX = motionY = motionZ = 0;
            return;
        }
        if (fade() > 0) {
            dataWatcher.updateObject(21, (byte) 0);
            setInvisible(isPotionActive(Potion.invisibility));
        }
        EntityLivingBase target = getAttackTarget();
        if (target != null
            && (!target.isEntityAlive() || target instanceof EntityPlayer p && p.capabilities.disableDamage
                || getDistanceSqToEntity(target) > 4096)) {
            setAttackTarget(null);
            target = null;
        }
        if (quarry != target) {
            quarry = target;
            phase = windup = 0;
        }
        if (target == null) {
            if (phase-- <= 0) {
                phase = 40 + rand.nextInt(40);
                x = (hasHome() ? getHomePosition().posX : posX) + rand.nextInt(13) - 6;
                z = (hasHome() ? getHomePosition().posZ : posZ) + rand.nextInt(13) - 6;
                y = (hasHome() ? getHomePosition().posY + 1 : posY) + rand.nextDouble() * 2;
                y = Math.min(
                    y,
                    Math.max(
                        posY,
                        worldObj.getHeightValue(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)) + 2));
            }
            glide(x, y, z, .095);
            return;
        }
        faceEntity(target, 45, 25);
        rotationYawHead = renderYawOffset = rotationYaw;
        if (phase <= 0) {
            Vec3 look = target.getLookVec();
            x = target.posX + look.xCoord * 5;
            y = target.posY + 1;
            z = target.posZ + look.zCoord * 5;
            phase = 100;
        }
        if (phase > 55 && getDistanceSq(x, y, z) > 4) {
            phase--;
            glide(x, y, z, .35);
            return;
        }
        if (phase >= 55) {
            phase = 54;
            if (color() != -1 && rand.nextInt(3) == 0) playSound(sound("jumpscare"), .8F, 1);
        }
        phase--;
        glide(target.posX, target.posY + .25, target.posZ, .4);
        if (windup == 0 && getDistanceSqToEntity(target) < 1.96) {
            swingItem();
            windup = 4;
        }
        if (windup > 0 && --windup == 0) {
            if (getDistanceSqToEntity(target) < 1.96) {
                playSound(sound("attack"), 1, 1);
                attackEntityAsMob(target);
            }
            phase = 0;
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Color", color());
        n.setInteger("DaytimeCounter", fade());
        n.setBoolean("FromChest", fromChest);
        if (hasHome())
            n.setIntArray("Home", new int[] { getHomePosition().posX, getHomePosition().posY, getHomePosition().posZ });
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        setColor(n.getInteger("Color"));
        dataWatcher.updateObject(21, (byte) MathHelper.clamp_int(n.getInteger("DaytimeCounter"), 0, 100));
        fromChest = n.getBoolean("FromChest");
        int[] home = n.getIntArray("Home");
        if (home.length == 3) setHomeArea(home[0], home[1], home[2], 16);
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        int drops = rand.nextInt(2 + looting);
        if (drops > 0) dropItem(CommonProxy.ectoplasm, drops);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.ghostIngot, 1);
    }

    private String sound(String key) {
        return CommonProxy.ID + ":ghost." + key;
    }

    @Override
    protected String getLivingSound() {
        return fade() > 0 ? null : sound("idle");
    }

    @Override
    protected String getHurtSound() {
        return sound("hurt");
    }

    @Override
    protected String getDeathSound() {
        return sound("hurt");
    }

    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int angelica$getLuminance() {
        return CreatureLights.level(angelica$getLuminanceRGB());
    }

    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int angelica$getLuminanceRGB() {
        return CreatureLights.color(this);
    }

    @Override
    public float getCollisionBorderSize() {
        // Include the floating head at the top of the hover cycle.
        return .36F;
    }
}
