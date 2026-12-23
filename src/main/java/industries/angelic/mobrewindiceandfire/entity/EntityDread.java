package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;
import java.util.UUID;
import java.util.function.Function;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIBase;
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
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.MeleeAttackGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public abstract class EntityDread extends EntityMob implements HitPart.BoundedOwner {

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

    private static final NavProfile NAV = NavProfile.MODERN_WALKER;

    /** The dread's common goals, with how each kind fights. */
    static <E extends EntityDread> Behavior<E> behavior(Function<String, ? extends ModernGoal<E>> fight) {
        return Behavior.<E>builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<E>targetSelector()
                    .add(0, "orders", OrdersGoal::new)
                    .add(1, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, false))
                    .add(
                        2,
                        "players",
                        p -> new TargetGoals.NearestAttackable<>(p, NAV, EntityPlayer.class, 10, true, e -> true))
                    .add(
                        3,
                        "living",
                        p -> new TargetGoals.NearestAttackable<E, EntityLiving>(
                            p,
                            NAV,
                            EntityLiving.class,
                            20,
                            true,
                            e -> true) {

                            @Override
                            protected boolean canAttack(EntityLivingBase prey) {
                                return mob.hunts(prey) && super.canAttack(prey);
                            }
                        })
                    .build(),
                ModernGoals.<E>goalSelector()
                    .add(1, "float", p -> new FloatGoal<>(p, NAV))
                    .add(2, "fight", fight)
                    .add(4, "follow", FollowLeaderGoal::new)
                    .add(5, "wander", p -> new RandomStrollGoal<>(p, NAV, .8))
                    .add(6, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls(mob -> mob.ridingEntity != null)))
            .walk(WalkProfile.NATURAL)
            .rotationOwnedByMobWhile(mob -> mob.ridingEntity != null)
            .build();
    }

    /** Thralls, ghouls and beasts. */
    public static final Behavior<EntityDread> MELEE = behavior(p -> new MeleeAttackGoal<>(p, NAV, 1, true));

    boolean hunts(EntityLivingBase e) {
        return !allied(e) && !(e instanceof EntityTrollStatue) && !(kind == Kind.KNIGHT && e instanceof EntityHorse);
    }

    /** Goes for whatever its lich goes for. */
    private static final class OrdersGoal<E extends EntityDread> extends ModernGoal<E> {

        private EntityLivingBase enemy;
        private int next;

        OrdersGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.TARGET));
        }

        private EntityLivingBase order() {
            EntityDreadLich lich = mob.commander();
            EntityLivingBase found = lich == null ? null : lich.getAttackTarget();
            return found != null && found.isEntityAlive() ? found : null;
        }

        @Override
        public boolean canUse() {
            if (mob.leaderId == null || mob.ticksExisted < next) return false;
            next = mob.ticksExisted + 20;
            enemy = order();
            return enemy != null;
        }

        @Override
        public boolean canContinueToUse() {
            return enemy == mob.getAttackTarget() && enemy == order();
        }

        @Override
        public void start() {
            mob.setAttackTarget(enemy);
        }
    }

    private static final class FollowLeaderGoal<E extends EntityDread> extends ModernGoal<E> {

        private EntityDreadLich lich;
        private int next;

        FollowLeaderGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (mob.leaderId == null || mob.ticksExisted < next) return false;
            next = mob.ticksExisted + 20;
            lich = mob.commander();
            return lich != null && mob.getDistanceSqToEntity(lich) > 100;
        }

        @Override
        public boolean canContinueToUse() {
            return lich.isEntityAlive() && mob.getDistanceSqToEntity(lich) > 36 && mob.commander() == lich;
        }

        @Override
        public void stop() {
            lich = null;
            navigation().stop();
        }

        @Override
        public void tick() {
            navigation().moveTo(lich, 1);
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

    public static final class Scuttler extends EntityDread implements Nimble.Host {

        private final Nimble climbing;

        public Scuttler(World w) {
            super(w, Kind.SCUTTLER);
            climbing = Nimble.Host.attach(this, kind.speed);
            // Nimble Spiders walks walls with vanilla's AI helpers, which a brain would leave idle.
            tasks.addTask(1, new EntityAISwimming(this));
            tasks.addTask(2, climbing == null ? new EntityAIAttackOnCollide(this, 1, true) : new ClimbingMelee());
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
                    e -> e instanceof EntityLivingBase living && hunts(living)));
        }

        // Vanilla probes a complete path before starting and adds ten ticks of
        // backoff each time a queued route has no endpoint yet. A moving target
        // must not starve the current search or permanently slow down pursuit.
        private final class ClimbingMelee extends EntityAIBase {

            private EntityLivingBase pursuit;
            private int repath;

            ClimbingMelee() {
                setMutexBits(3);
            }

            @Override
            public boolean shouldExecute() {
                EntityLivingBase enemy = getAttackTarget();
                return enemy != null && enemy.isEntityAlive();
            }

            @Override
            public boolean continueExecuting() {
                if (!shouldExecute()) return false;
                EntityLivingBase enemy = getAttackTarget();
                return isWithinHomeDistance(
                    MathHelper.floor_double(enemy.posX),
                    MathHelper.floor_double(enemy.posY),
                    MathHelper.floor_double(enemy.posZ));
            }

            @Override
            public void resetTask() {
                pursuit = null;
                getNavigator().clearPathEntity();
            }

            @Override
            public void updateTask() {
                EntityLivingBase enemy = getAttackTarget();
                if (enemy == null) return;
                getLookHelper().setLookPositionWithEntity(enemy, 30, 30);
                if (pursuit != enemy
                    || (--repath <= 0 && (getNavigator().noPath() || getNavigator().getPath() != null))) {
                    pursuit = enemy;
                    repath = 10 + rand.nextInt(5);
                    getNavigator().tryMoveToEntityLiving(enemy, 1);
                }
                // EntityDread owns the strike animation, damage frame and cooldown.
                if (getDistanceSq(enemy.posX, enemy.boundingBox.minY, enemy.posZ) <= 4 * width * width + enemy.width)
                    attackEntityAsMob(enemy);
            }
        }

        @Override
        protected void updateAITasks() {
            super.updateAITasks();
            if (ticksExisted % 20 == 0) {
                EntityDreadLich owner = commander();
                if (owner != null) {
                    if (owner.getAttackTarget() != null) setAttackTarget(owner.getAttackTarget());
                    else if (getAttackTarget() == null && getDistanceSqToEntity(owner) > 100)
                        getNavigator().tryMoveToEntityLiving(owner, 1);
                }
            }
        }

        @Override
        public Nimble climbing() {
            return climbing;
        }

        @Override
        public void moveEntityWithHeading(float side, float forward) {
            if (climbing != null && climbing.travel(side, forward)) return;
            super.moveEntityWithHeading(side, forward);
            if (climbing != null) climbing.afterVanillaTravel();
        }

        @Override
        protected float func_110146_f(float yaw, float distance) {
            if (climbing != null && climbing.faceTravel()) return distance;
            return super.func_110146_f(yaw, distance);
        }

        @Override
        public boolean isOnLadder() {
            return climbing == null && isCollidedHorizontally;
        }

        @Override
        protected void fall(float distance) {}
    }

    public static final class Knight extends EntityDread {

        public static final Behavior<Knight> BEHAVIOR = behavior(ChargeGoal::new);

        public Knight(World w) {
            super(w, Kind.KNIGHT);
        }

        @Override
        public double getYOffset() {
            return ridingEntity instanceof EntityHorse ? -.6 : super.getYOffset();
        }

        private EntityHorse findHorse() {
            EntityHorse nearest = null;
            double best = getAttackTarget() == null ? 256 : 4;
            double radius = Math.sqrt(best);
            for (Object o : worldObj.getEntitiesWithinAABB(EntityHorse.class, boundingBox.expand(radius, 7, radius))) {
                EntityHorse horse = (EntityHorse) o;
                double distance = getDistanceSqToEntity(horse);
                if (distance >= best || !mountable(horse)) continue;
                nearest = horse;
                best = distance;
            }
            return nearest;
        }

        boolean reaches(EntityLivingBase enemy) {
            EntityLiving mover = ridingEntity instanceof EntityHorse mount ? mount : this;
            double reach = (mover == this ? 1.35 : 2) + enemy.width * .5;
            double dx = enemy.posX - mover.posX, dz = enemy.posZ - mover.posZ;
            // The rider's feet are above the ground, and plain melee takes that for distance.
            return dx * dx + dz * dz <= reach * reach && enemy.boundingBox.maxY >= mover.posY - .5
                && enemy.boundingBox.minY <= boundingBox.maxY + .5
                && canEntityBeSeen(enemy);
        }

        private boolean mountable(EntityHorse horse) {
            return horse.isEntityAlive() && !horse.isChild()
                && (!horse.isTame() || horse instanceof EntityDreadHorse)
                && !horse.isHorseSaddled()
                && horse.riddenByEntity == null
                && canEntityBeSeen(horse);
        }
    }

    /** Finds a horse, then fights from its back; mounted, the horse does the walking. */
    private static final class ChargeGoal extends ModernGoal<Knight> {

        private EntityHorse horse;
        private int nextSearch, nextHit;

        ChargeGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            // Check on the first thought, before pursuit can carry it past an adjacent mount.
            if (mob.ridingEntity == null && horse == null && mob.ticksExisted >= nextSearch) {
                nextSearch = mob.ticksExisted + 10;
                horse = mob.findHorse();
            }
            return horse != null || mob.ridingEntity != null || mob.getAttackTarget() != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            horse = null;
            navigation().stop();
        }

        @Override
        public void tick() {
            if (mob.ridingEntity == null && horse != null && approach()) return;
            horse = null;
            // A knight that was saved on its horse finds it with its own mind back.
            if (mob.ridingEntity instanceof EntityHorse mount) EntityDreadHorse.harness(mount);
            EntityLivingBase enemy = mob.getAttackTarget();
            if (enemy == null || !enemy.isEntityAlive()) {
                navigation().stop();
                return;
            }
            lookControl().setLookAt(enemy, 35, 30);
            if (!mob.reaches(enemy)) {
                if (mob.ridingEntity == null) navigation().moveTo(enemy, 1);
                return;
            }
            navigation().stop();
            if (mob.ticksExisted < nextHit) return;
            nextHit = mob.ticksExisted + 20;
            mob.attackEntityAsMob(enemy);
        }

        /** Whether it is still on its way to the horse. */
        private boolean approach() {
            if (!mob.mountable(horse)) return false;
            if (mob.getDistanceSqToEntity(horse) < 4) {
                navigation().stop();
                horse.setHorseTamed(true);
                mob.mountEntity(horse);
                return false;
            }
            if (mob.getAttackTarget() != null || navigation().failed()) return false;
            navigation().moveTo(horse, 1.25);
            return true;
        }
    }

    public final Kind kind;
    UUID leaderId;
    private EntityDreadLich leader;
    private int attack;
    private EntityLivingBase striking;
    public int animation;

    protected EntityDread(World world, Kind kind) {
        super(world);
        this.kind = kind;
        targets = CreatureParts.create(this);
        setSize(kind.width, kind.height);
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(kind.hp);
        setHealth(kind.hp);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(kind.damage);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(kind.speed);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(32);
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
    public boolean getCanSpawnHere() {
        // Some lighting engines leave full skylight beneath generated roofs. Keep torches,
        // peaceful difficulty, fluids and occupied blocks effective in the sealed room.
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(boundingBox.minY),
            z = MathHelper.floor_double(posZ);
        if (kind != Kind.LICH && industries.angelic.mobrewindiceandfire.block.Mausoleum.onFloor(worldObj, x, y, z))
            return worldObj.difficultySetting != net.minecraft.world.EnumDifficulty.PEACEFUL
                && worldObj.getSavedLightValue(net.minecraft.world.EnumSkyBlock.Block, x, y, z) <= 7
                && worldObj.checkNoEntityCollision(boundingBox)
                && worldObj.getCollidingBoundingBoxes(this, boundingBox)
                    .isEmpty()
                && !worldObj.isAnyLiquid(boundingBox);
        return super.getCanSpawnHere();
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
                setCurrentItemOrArmor(0, new ItemStack(Content.equipment ? CommonProxy.knightSword : Items.iron_sword));
                break;
            case LICH:
                if (Content.equipment) setCurrentItemOrArmor(0, new ItemStack(CommonProxy.lichStaff));
                break;
            case THRALL:
                int roll = rand.nextInt(20);
                setCurrentItemOrArmor(
                    0,
                    new ItemStack(
                        roll == 0 ? Items.diamond_sword
                            : roll < 4 ? Items.iron_sword
                                : roll < 12 && Content.equipment ? CommonProxy.dreadSword : Items.bone));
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

    EntityDreadLich commander() {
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

    // A dying player calls this but never onKillEntity.
    @Override
    public void addToPlayerScore(Entity victim, int score) {
        super.addToPlayerScore(victim, score);
        if (victim instanceof EntityPlayerMP player) onKillEntity(player);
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
        if (this instanceof Scuttler s && s.climbing != null) s.climbing.sync();
        if (targets != null) targets.place(this);
    }
}
