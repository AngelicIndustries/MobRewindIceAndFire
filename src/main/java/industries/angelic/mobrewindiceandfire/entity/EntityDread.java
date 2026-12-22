package industries.angelic.mobrewindiceandfire.entity;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public abstract class EntityDread extends EntityMob {

    public enum Kind {

        THRALL("Thrall", 20, .2, 2, 2, 1, .6F, 1.8F),
        GHOUL("Ghoul", 30, .35, 5, 4, 3, .6F, 1.8F),
        BEAST("Beast", 30, .45, 4, 1, 2, 1.2F, .9F),
        SCUTTLER("Scuttler", 40, .34, 7, 10, 1, 1.5F, 1.3F),
        LICH("Lich", 50, .3, 1, 2, 5, .6F, 1.8F),
        KNIGHT("Knight", 40, .25, 2, 20, 3, .6F, 1.8F);

        public final String model;
        final int hp, damage, armor, variants;
        final double speed;
        final float width, height;

        Kind(String model, int hp, double speed, int damage, int armor, int variants, float width, float height) {
            this.model = model;
            this.hp = hp;
            this.speed = speed;
            this.damage = damage;
            this.armor = armor;
            this.variants = variants;
            this.width = width;
            this.height = height;
        }
    }

    public static final class Thrall extends EntityDread {

        public Thrall(World w) {
            super(w, Kind.THRALL);
        }
    }

    public static final class Ghoul extends EntityDread {

        public Ghoul(World w) {
            super(w, Kind.GHOUL);
        }
    }

    public static final class Beast extends EntityDread {

        public Beast(World w) {
            super(w, Kind.BEAST);
        }
    }

    public static final class Scuttler extends EntityDread {

        public Scuttler(World w) {
            super(w, Kind.SCUTTLER);
        }

        @Override
        public boolean isOnLadder() {
            return isCollidedHorizontally;
        }

        @Override
        protected void fall(float distance) {}
    }

    public static final class Knight extends EntityDread {

        public Knight(World w) {
            super(w, Kind.KNIGHT);
        }

        @Override
        protected void updateAITasks() {
            super.updateAITasks();
            if (ridingEntity != null || ticksExisted % 10 != 0) return;
            for (Object o : worldObj.getEntitiesWithinAABB(EntityHorse.class, boundingBox.expand(16, 7, 16))) {
                EntityHorse horse = (EntityHorse) o;
                if (horse.isChild() || horse.isTame()
                    || horse.riddenByEntity != null
                    || !horse.isEntityAlive()
                    || !canEntityBeSeen(horse)) continue;
                if (getDistanceSqToEntity(horse) < 4) {
                    mountEntity(horse);
                    getNavigator().clearPathEntity();
                } else getNavigator().tryMoveToEntityLiving(horse, 1.25);
                break;
            }
        }
    }

    public final Kind kind;
    private UUID leaderId;
    private EntityDreadLich leader;
    private int attack;
    private EntityLivingBase striking;
    public int animation;

    protected EntityDread(World world, Kind kind) {
        super(world);
        this.kind = kind;
        setSize(kind.width, kind.height);
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(kind.hp);
        setHealth(kind.hp);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(kind.damage);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(kind.speed);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(32);
        tasks.addTask(1, new EntityAISwimming(this));
        if (kind != Kind.LICH) tasks.addTask(2, new EntityAIAttackOnCollide(this, 1, true));
        tasks.addTask(5, new EntityAIWander(this, .8));
        tasks.addTask(6, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 10, true));
        targetTasks.addTask(
            3,
            new EntityAINearestAttackableTarget(
                this,
                EntityLiving.class,
                20,
                true,
                false,
                e -> !allied(e) && !(e instanceof EntityTrollStatue)
                    && !(kind == Kind.KNIGHT && e instanceof EntityHorse)));
    }

    static boolean allied(Entity e) {
        return e instanceof EntityDread || e instanceof EntityDreadHorse;
    }

    @Override
    public boolean isOnSameTeam(EntityLivingBase other) {
        return allied(other) || super.isOnSameTeam(other);
    }

    @Override
    public void setAttackTarget(EntityLivingBase e) {
        super.setAttackTarget(allied(e) ? null : e);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float damage) {
        return !allied(source.getEntity()) && super.attackEntityFrom(source, damage);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
        dataWatcher.addObject(21, 1F);
    }

    public int variant() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    public float size() {
        return dataWatcher.getWatchableObjectFloat(21);
    }

    void resize(float scale) {
        float bounded = MathHelper.clamp_float(scale, .45F, 1.65F);
        dataWatcher.updateObject(21, bounded);
        setSize(kind.width * bounded, kind.height * bounded);
        setPosition(posX, posY, posZ);
    }

    @Override
    public void func_145781_i(int id) {
        super.func_145781_i(id);
        if (id == 21 && kind != null && worldObj.isRemote) {
            setSize(kind.width * size(), kind.height * size());
            setPosition(posX, posY, posZ);
        }
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    public EnumCreatureAttribute getCreatureAttribute() {
        return EnumCreatureAttribute.UNDEAD;
    }

    @Override
    public int getTotalArmorValue() {
        return kind == null ? 0 : Math.min(20, kind.armor + super.getTotalArmorValue());
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData group) {
        IEntityLivingData result = super.onSpawnWithEgg(group);
        dataWatcher.updateObject(20, (byte) rand.nextInt(kind.variants));
        switch (kind) {
            case BEAST:
                resize(.85F + rand.nextFloat() * .5F);
                break;
            case SCUTTLER:
                resize(.5F + rand.nextFloat() * 1.15F);
                break;
            case KNIGHT:
                setCurrentItemOrArmor(0, new ItemStack(CommonProxy.knightSword));
                break;
            case LICH:
                setCurrentItemOrArmor(0, new ItemStack(CommonProxy.lichStaff));
                break;
            case THRALL:
                int roll = rand.nextInt(20);
                setCurrentItemOrArmor(
                    0,
                    new ItemStack(
                        roll == 0 ? Items.diamond_sword
                            : roll < 4 ? Items.iron_sword : roll < 12 ? CommonProxy.dreadSword : Items.bone));
                break;
            default:
                break;
        }
        return result;
    }

    public boolean serves(EntityDreadLich lich) {
        return lich.getUniqueID()
            .equals(leaderId);
    }

    void follow(EntityDreadLich lich) {
        leader = lich;
        leaderId = lich.getUniqueID();
        setAttackTarget(lich.getAttackTarget());
    }

    private EntityDreadLich commander() {
        if (leaderId == null) return null;
        if (leader != null && leader.isEntityAlive() && leader.worldObj == worldObj) return leader;
        leader = null;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityDreadLich.class, boundingBox.expand(48, 24, 48))) {
            EntityDreadLich lich = (EntityDreadLich) o;
            if (lich.isEntityAlive() && serves(lich)) {
                leader = lich;
                break;
            }
        }
        return leader;
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        if (leaderId != null && ticksExisted % 20 == 0) {
            EntityDreadLich owner = commander();
            if (owner != null) {
                if (owner.getAttackTarget() != null) setAttackTarget(owner.getAttackTarget());
                else if (getAttackTarget() == null && getDistanceSqToEntity(owner) > 100)
                    getNavigator().tryMoveToEntityLiving(owner, 1);
            }
        }
    }

    @Override
    public void onKillEntity(EntityLivingBase victim) {
        super.onKillEntity(victim);
        if (worldObj.isRemote || allied(victim) || victim instanceof EntityTrollStatue) return;
        EntityDreadLich caster = this instanceof EntityDreadLich lich ? lich : commander();
        if (caster == null || !caster.isEntityAlive()) return;
        EntityLiving raised;
        if (victim.getCreatureAttribute() == EnumCreatureAttribute.ARTHROPOD) raised = new Scuttler(worldObj);
        else if (victim instanceof EntityZombie) raised = new Ghoul(worldObj);
        else if (victim instanceof EntityHorse) raised = new EntityDreadHorse(worldObj);
        else if (victim.isEntityUndead() || victim instanceof EntityPlayer) raised = new Thrall(worldObj);
        else if (victim instanceof EntityAnimal) raised = new Beast(worldObj);
        else return;
        raised.copyLocationAndAnglesFrom(victim);
        raised.onSpawnWithEgg(null);
        if (raised instanceof EntityDread undead) {
            undead.follow(caster);
            if (undead.kind == Kind.BEAST || undead.kind == Kind.SCUTTLER)
                undead.resize(victim.width / undead.kind.width);
        }
        raised.setPosition(victim.posX, victim.posY, victim.posZ);
        if (worldObj.getCollidingBoundingBoxes(raised, raised.boundingBox)
            .isEmpty()) worldObj.spawnEntityInWorld(raised);
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        if (allied(target) || !(target instanceof EntityLivingBase living)) return false;
        if (attack > 0) return false;
        if (kind == Kind.BEAST || kind == Kind.GHOUL || kind == Kind.SCUTTLER) {
            striking = living;
            attack = 20;
            worldObj.setEntityState(this, (byte) 40);
            return true;
        }
        swingItem();
        return super.attackEntityAsMob(target);
    }

    @Override
    public void handleHealthUpdate(byte code) {
        if (code == 40) animation = 20;
        else super.handleHealthUpdate(code);
    }

    @Override
    public void onLivingUpdate() {
        if (animation > 0) animation--;
        if (!worldObj.isRemote && attack > 0) {
            int tick = 21 - attack--;
            boolean hit = kind == Kind.GHOUL ? tick == 9 || tick == 19 : tick == 6;
            if (hit && striking != null
                && striking.isEntityAlive()
                && isEntityAlive()
                && getDistanceSqToEntity(striking) < Math.max(4, width * width * 4)
                && canEntityBeSeen(striking)) super.attackEntityAsMob(striking);
            if (attack == 0) striking = null;
        }
        super.onLivingUpdate();
    }

    @Override
    protected String getLivingSound() {
        return switch (kind) {
            case GHOUL -> CommonProxy.ID + ":dread.ghoul_idle";
            case BEAST -> "mob.wolf.growl";
            case SCUTTLER -> "mob.spider.say";
            default -> "mob.skeleton.say";
        };
    }

    @Override
    protected String getHurtSound() {
        return kind == Kind.BEAST ? "mob.wolf.hurt" : kind == Kind.SCUTTLER ? "mob.spider.say" : "mob.skeleton.hurt";
    }

    @Override
    protected String getDeathSound() {
        return kind == Kind.BEAST ? "mob.wolf.death"
            : kind == Kind.SCUTTLER ? "mob.spider.death" : "mob.skeleton.death";
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        int count = rand.nextInt(3 + looting);
        if (count > 0) dropItem(kind == Kind.SCUTTLER ? Items.rotten_flesh : Items.bone, count);
        if (kind == Kind.SCUTTLER) {
            if (rand.nextInt(3) == 0) dropItem(Items.spider_eye, 1);
            return;
        }
        if (kind == Kind.KNIGHT && rand.nextBoolean()) dropItem(Items.iron_ingot, 1);
        if (kind == Kind.GHOUL || kind == Kind.BEAST) dropItem(Items.rotten_flesh, 1 + rand.nextInt(2));
        if (kind == Kind.LICH || rand.nextInt(5) == 0) dropItem(CommonProxy.dreadShard, 1 + rand.nextInt(1 + looting));
        if (kind == Kind.LICH && player && rand.nextInt(3) == 0) dropItem(CommonProxy.dreadKey, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        if (leaderId != null) n.setString("CommanderUUID", leaderId.toString());
        n.setInteger("Variant", variant());
        n.setFloat("DreadScale", size());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        leader = null;
        leaderId = null;
        if (n.hasKey("CommanderUUID")) {
            try {
                leaderId = UUID.fromString(n.getString("CommanderUUID"));
            } catch (IllegalArgumentException ignored) {
                leaderId = null;
            }
        }
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(n.getInteger("Variant"), 0, kind.variants - 1));
        if (n.hasKey("DreadScale")) resize(n.getFloat("DreadScale"));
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
}
