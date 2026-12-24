package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;
import java.util.UUID;
import java.util.function.Function;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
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
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public abstract class EntityDread extends Fiend {

    public enum Kind {

        THRALL("Thrall", 20, .2, 2, 2, 8, .6F, 1.8F),
        GHOUL("Ghoul", 30, .35, 5, 4, 3, .6F, 1.8F),
        BEAST("Beast", 30, .45, 4, 1, 2, 1.2F, .9F),
        SCUTTLER("Scuttler", 40, .34, 7, 10, 1, 1.5F, 1.3F),
        LICH("Lich", 50, .3, 1, 2, 5, .6F, 1.8F),
        KNIGHT("Knight", 40, .25, 2, 20, 3, .6F, 1.8F);

        public final String model;
        final int hp, damage, armor, variants;
        final double speed;
        final float width, height;
        /** How it attacks when not with its hands. */
        final Clip claws;

        Kind(String model, int hp, double speed, int damage, int armor, int variants, float width, float height) {
            this.model = model;
            this.hp = hp;
            this.speed = speed;
            this.damage = damage;
            this.armor = armor;
            this.variants = variants;
            this.width = width;
            this.height = height;
            claws = model.equals("Ghoul") ? Actor.ANIMATION_SLASH
                : model.equals("Beast") || model.equals("Scuttler") ? Actor.ANIMATION_BITE : null;
        }
    }

    private static final NavProfile NAV = NavProfile.MODERN_WALKER;

    /** The dread's common goals, with how each kind fights. */
    static <E extends EntityDread> Behavior<E> behavior(double stroll,
        Function<String, ? extends ModernGoal<E>> fight) {
        return Nimble.Host.climbs(
            Behavior.<E>builder(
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

                                // The crowd in 64 blocks around would be too much to go through.
                                @Override
                                protected double getFollowDistance() {
                                    return Math.min(32, super.getFollowDistance());
                                }

                                @Override
                                protected boolean canAttack(EntityLivingBase prey) {
                                    return mob.hunts(prey) && super.canAttack(prey);
                                }
                            })
                        .build(),
                    ModernGoals.<E>goalSelector()
                        .add(0, "rise", RiseGoal::new)
                        .add(1, "float", p -> new FloatGoal<>(p, NAV))
                        .add(2, "fight", fight)
                        .add(4, "follow", FollowLeaderGoal::new)
                        .add(5, "wander", p -> new RandomStrollGoal<>(p, NAV, stroll))
                        .add(6, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 8))
                        .add(7, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                        .build(),
                    ModernGoals.controls(mob -> mob.ridingEntity != null))))
            .walk(WalkProfile.NATURAL)
            .rotationOwnedByMobWhile(mob -> mob.ridingEntity != null)
            .build();
    }

    /** Thralls, beasts and scuttlers. */
    public static final Behavior<EntityDread> MELEE = behavior(1, FightGoal::new);
    public static final Behavior<EntityDread> GHOUL = behavior(.5, FightGoal::new);

    /** Claws and teeth reach four blocks. */
    private static final class FightGoal extends MeleeAttackGoal<EntityDread> {

        FightGoal(String path) {
            super(path, NAV, 1, true);
        }

        @Override
        protected double getAttackReachSqr(EntityLivingBase target) {
            return mob.kind.claws == null ? super.getAttackReachSqr(target) : 12.25;
        }
    }

    private static final class RiseGoal<E extends EntityDread> extends ModernGoal<E> {

        RiseGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return mob.rising();
        }

        @Override
        public void start() {
            navigation().stop();
        }
    }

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

        public static final Behavior<Knight> BEHAVIOR = behavior(1, ChargeGoal::new);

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

    private static final Item[] CHAIN = { Items.chainmail_boots, Items.chainmail_leggings, Items.chainmail_chestplate,
        Items.chainmail_helmet };
    public final Kind kind;
    UUID leaderId;
    private EntityDreadLich leader;
    private int hostile;
    private EntityLivingBase striking;

    protected EntityDread(World world, Kind kind) {
        super(world);
        this.kind = kind;
        setSize(kind.width, kind.height);
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(kind.hp);
        setHealth(kind.hp);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(kind.damage);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(kind.speed);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(kind == Kind.SCUTTLER ? 12 : 64);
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
        return dataWatcher.getWatchableObjectByte(20) & 15;
    }

    /** For a ghoul how wide its mouth is, for a thrall a bit for each piece of armor that looks like dread work. */
    public int mark() {
        return dataWatcher.getWatchableObjectByte(20) >> 4 & 15;
    }

    private void mark(int mark) {
        dataWatcher.updateObject(20, (byte) (mark << 4 | variant()));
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
    public EnumCreatureAttribute getCreatureAttribute() {
        return kind == Kind.SCUTTLER ? EnumCreatureAttribute.ARTHROPOD : EnumCreatureAttribute.UNDEAD;
    }

    @Override
    public int getTotalArmorValue() {
        return kind == null ? 0 : Math.min(20, kind.armor + super.getTotalArmorValue());
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData group) {
        IEntityLivingData result = super.onSpawnWithEgg(group);
        dataWatcher.updateObject(20, (byte) rand.nextInt(kind.variants));
        actor().enter(Actor.ANIMATION_SPAWN);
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
                float luck = rand.nextFloat() / .75F;
                if (luck < .75F)
                    setCurrentItemOrArmor(0, new ItemStack(Content.loot(CommonProxy.dreadSword, Items.iron_sword)));
                int dread = 0;
                for (int slot = 0; CreatureConfig.thrallArmor && slot < CHAIN.length; slot++) {
                    if (rand.nextInt(4) == 0) continue;
                    setCurrentItemOrArmor(slot + 1, new ItemStack(CHAIN[slot]));
                    if (rand.nextInt(8) != 0) dread |= 1 << slot;
                }
                mark(dread);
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

    /** Still digging itself out of the ground. */
    final boolean rising() {
        return actor().getAnimation() == Actor.ANIMATION_SPAWN;
    }

    public boolean arriving() {
        return rising() && actor().getAnimationTick() <= 30;
    }

    private boolean reaches(EntityLivingBase enemy) {
        return enemy != null && enemy.isEntityAlive() && getDistanceSqToEntity(enemy) < 16 && canEntityBeSeen(enemy);
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        if (allied(target) || !(target instanceof EntityLivingBase living) || rising()) return false;
        if (kind.claws == null) {
            swingItem();
            return super.attackEntityAsMob(target);
        }
        if (!actor().offer(kind.claws)) return false;
        striking = living;
        return true;
    }

    @Override
    public void act(Clip clip, int tick) {
        if (worldObj.isRemote) {
            if (clip == Actor.ANIMATION_SPAWN && tick < 30) dig();
        } else
            if (clip == kind.claws && (kind == Kind.GHOUL ? tick == 9 || tick == 19 : tick == 6) && reaches(striking))
                super.attackEntityAsMob(striking);
    }

    private void dig() {
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(boundingBox.minY) - 1,
            z = MathHelper.floor_double(posZ);
        Block ground = worldObj.getBlock(x, y, z);
        if (ground.getMaterial() == Material.air) return;
        String name = "blockcrack_" + Block.getIdFromBlock(ground) + "_" + worldObj.getBlockMetadata(x, y, z);
        for (int i = 0; i < 5; i++) worldObj.spawnParticle(
            name,
            posX + (rand.nextFloat() * 2 - 1) * width,
            boundingBox.minY,
            posZ + (rand.nextFloat() * 2 - 1) * width,
            rand.nextGaussian() * .02,
            rand.nextGaussian() * .02,
            rand.nextGaussian() * .02);
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (kind == Kind.GHOUL && !worldObj.isRemote) {
            hostile = getAttackTarget() == null ? 0 : hostile + 1;
            mark(hostile <= 20 ? 0 : 1 + hostile / 10 % 2);
        }
    }

    @Override
    protected float getSoundPitch() {
        float pitch = super.getSoundPitch();
        return kind == Kind.KNIGHT ? pitch * .75F : kind.claws != null ? pitch * .7F : pitch;
    }

    @Override
    protected void func_145780_a(int x, int y, int z, Block block) {
        if (kind == Kind.SCUTTLER) playSound(CommonProxy.ID + ":myrmex.walk", .25F, 1);
        else playSound(
            kind == Kind.GHOUL ? "mob.zombie.step" : kind == Kind.BEAST ? "mob.wolf.step" : "mob.skeleton.step",
            .15F,
            1);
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
        return switch (kind) {
            case GHOUL -> "mob.zombie.hurt";
            case BEAST -> "mob.wolf.hurt";
            case SCUTTLER -> "mob.spider.say";
            default -> "mob.skeleton.hurt";
        };
    }

    @Override
    protected String getDeathSound() {
        return switch (kind) {
            case GHOUL -> "mob.zombie.death";
            case BEAST -> "mob.wolf.death";
            case SCUTTLER -> "mob.spider.death";
            default -> "mob.skeleton.death";
        };
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        Item bone = Items.bone, flesh = Items.rotten_flesh, shard = CommonProxy.dreadShard;
        switch (kind) {
            case SCUTTLER -> roll(2, looting, flesh, 0, 1, Items.spider_eye, 0, 1);
            case GHOUL, BEAST -> roll(2, looting, bone, 0, 2, flesh, 0, 2, shard, 0, 2);
            case KNIGHT -> roll(2, looting, bone, 0, 2, Items.iron_ingot, 0, 1, shard, 0, 2);
            default -> roll(2, looting, bone, 0, 2, shard, 0, 2);
        }
        if (kind == Kind.LICH && player && rand.nextFloat() < .1F + .05F * looting) dropItem(CommonProxy.dreadKey, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        if (leaderId != null) n.setString("CommanderUUID", leaderId.toString());
        n.setInteger("Variant", variant());
        n.setFloat("DreadScale", size());
        if (kind == Kind.THRALL) n.setInteger("DreadArmor", mark());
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
        if (kind == Kind.THRALL) mark(n.getInteger("DreadArmor"));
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

    @Override
    public void moveEntity(double dx, double dy, double dz) {
        TerrainClearance.move(this, kind == null ? null : targets().clearance, dx, dy, dz, super::moveEntity);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (this instanceof Scuttler s && s.climbing != null) s.climbing.sync();
    }
}
