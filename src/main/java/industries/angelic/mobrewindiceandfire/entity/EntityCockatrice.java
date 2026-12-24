package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemSeeds;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.SitWhenOrderedToGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.Blindfold;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityCockatrice extends Companion {

    public static final Behavior<EntityCockatrice> BEHAVIOR = Behavior.builder(
        Nodes.parallel(
            "ai",
            ModernGoals.<EntityCockatrice>targetSelector()
                .add(1, "ownerHurtBy", p -> new TargetGoals.OwnerHurtBy<>(p, NavProfile.MODERN_WALKER))
                .add(2, "ownerHurt", p -> new TargetGoals.OwnerHurt<>(p, NavProfile.MODERN_WALKER))
                .add(3, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NavProfile.MODERN_WALKER, false))
                .add(
                    4,
                    "players",
                    p -> new MountGoals.Hunt<>(
                        p,
                        EntityPlayer.class,
                        15,
                        24,
                        c -> c.hunts() && !c.isTamed(),
                        e -> true))
                .add(
                    5,
                    "monsters",
                    p -> new MountGoals.Hunt<>(
                        p,
                        EntityLiving.class,
                        15,
                        16,
                        c -> c.hunts() && c.isTamed(),
                        EntityCockatrice::hostile))
                .build(),
            ModernGoals.<EntityCockatrice>goalSelector()
                .add(1, "sit", p -> new SitWhenOrderedToGoal<>(p, NavProfile.MODERN_WALKER))
                .add(2, "fight", FightGoal::new)
                .add(3, "snack", p -> new MountGoals.Snack<>(p, 8))
                .add(3, "follow", p -> new ReturnGoal(p, 1, 49) {

                    @Override
                    protected Vec3 where() {
                        EntityLivingBase owner = mob.orders.mode == PetOrders.FOLLOW ? mob.getOwner() : null;
                        return owner == null ? null
                            : Vec3.createVectorHelper(owner.posX, owner.boundingBox.minY, owner.posZ);
                    }

                    @Override
                    public void tick() {
                        EntityLivingBase owner = mob.getOwner();
                        if (owner == null || !mob.orders.rejoin(owner)) super.tick();
                    }
                })
                .add(4, "patrol", p -> new ReturnGoal(p, 1, 900) {

                    @Override
                    protected Vec3 where() {
                        ChunkCoordinates home = mob.orders.mode == PetOrders.PATROL ? mob.orders.home : null;
                        return home == null ? null : Vec3.createVectorHelper(home.posX, home.posY, home.posZ);
                    }
                })
                .add(5, "wander", p -> new RandomStrollGoal<>(p, NavProfile.MODERN_WALKER, .85))
                .add(
                    9,
                    "lookAtPlayer",
                    p -> new LookGoals.LookAtPlayer<>(p, NavProfile.MODERN_WALKER, EntityPlayer.class, 6))
                .add(9, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NavProfile.MODERN_WALKER))
                .build(),
            ModernGoals.controls(EntityCockatrice::isSitting)))
        .walk(WalkProfile.NATURAL)
        .build();

    private final PetOrders orders = new PetOrders(this, true);
    private int contact, friends, nextCount;
    private String trainer = "";
    private Entity prey;

    public EntityCockatrice(World world) {
        super(world, "cockatrice", 1.1F, 1, 2);
        experienceValue = 10;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(Config.cockatriceHealth);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(64);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.4);
    }

    @Override
    public int getTotalArmorValue() {
        return 2;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float damage) {
        return source != DamageSource.inWall && super.attackEntityFrom(source, damage);
    }

    @Override
    protected boolean accepts(ItemStack s) {
        return s.getItem() == Items.rotten_flesh || s.getItem() instanceof ItemSeeds
            || s.getItem() == Items.nether_wart;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(21, -1);
    }

    public int gazeTarget() {
        return dataWatcher.getWatchableObjectInt(21);
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        return null;
    }

    @Override
    public boolean interact(EntityPlayer player) {
        if (!owns(player)) return super.interact(player);
        ItemStack held = player.getHeldItem();
        if (held == null) {
            if (!worldObj.isRemote) {
                if (player.isSneaking()) orders.home(player);
                else orders.cycle(player);
            }
            return true;
        }
        if (accepts(held)) {
            if (!worldObj.isRemote && getHealth() < getMaxHealth()) {
                heal(8);
                consume(player);
                playSound("random.eat", 1, 1);
            }
            return true;
        }
        return super.interact(player);
    }

    private static boolean hostile(EntityLivingBase e) {
        return e instanceof IMob
            && !(e instanceof EntityCreeper || e instanceof EntityPigZombie || e instanceof EntityEnderman);
    }

    private boolean hunts() {
        return !isSitting() && !isChild() && worldObj.difficultySetting != EnumDifficulty.PEACEFUL;
    }

    private static boolean looking(EntityLivingBase from, EntityLivingBase to) {
        Vec3 dir = Vec3.createVectorHelper(
            to.posX - from.posX,
            to.posY + to.getEyeHeight() - from.posY - from.getEyeHeight(),
            to.posZ - from.posZ);
        double d = dir.lengthVector();
        return d > 0 && from.getLookVec()
            .dotProduct(dir.normalize()) > 1 - .6 * (1 + .1 * d) / d;
    }

    private void stare(EntityLivingBase victim) {
        if (gazeTarget() != victim.getEntityId() || ticksExisted >= nextCount) {
            nextCount = ticksExisted + 20;
            friends = 0;
            for (Object o : worldObj.getEntitiesWithinAABB(EntityCockatrice.class, boundingBox.expand(12, 8, 12))) {
                if (o != this && ((EntityCockatrice) o).gazeTarget() == victim.getEntityId()) friends++;
            }
            if (gazeTarget() == -1) playSound(sound("cry"), .8F, 1);
            dataWatcher.updateObject(21, victim.getEntityId());
        }
        int power = friends + (worldObj.difficultySetting == EnumDifficulty.HARD ? 1 : 0);
        victim.addPotionEffect(new PotionEffect(Potion.wither.id, 10, 2 + Math.min(power, 1)));
        victim.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 10, Math.min(power, 4)));
        victim.addPotionEffect(new PotionEffect(Potion.confusion.id, 200, 0));
        if (power >= 2 && victim.ticksExisted % 40 == 0) victim.attackEntityFrom(DamageSource.wither, power - 1);
        if (!isTamed() && victim instanceof EntityPlayer p) {
            String id = p.getUniqueID()
                .toString();
            if (!trainer.equals(id)) {
                trainer = id;
                contact = 0;
            }
            if (++contact >= Config.cockatriceGazeTime) {
                tame(p);
                trainer = "";
                contact = 0;
                dataWatcher.updateObject(21, -1);
            } else if (contact % 100 == 0) worldObj.setEntityState(this, (byte) 6);
        }
    }

    @Override
    protected void travel(float side, float forward) {
        if (getAttackTarget() == null && rand.nextInt(300) == 0) actor().offer(Actor.ANIMATION_WATTLESHAKE);
        walk(side, forward);
    }

    /** Stares down whoever looks back at it, and pecks who comes close or can't see. */
    private static final class FightGoal extends ModernGoal<EntityCockatrice> {

        private int nextHit, nextSpot;

        FightGoal(String path) {
            super(path, NavProfile.MODERN_WALKER);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            EntityLivingBase enemy = mob.getAttackTarget();
            if (enemy == null) return false;
            if (enemy.isEntityAlive() && !mob.isSitting()
                && !mob.isChild()
                && enemy != mob.getOwner()
                && !(enemy instanceof EntityChicken || enemy instanceof EntityCockatrice)
                && mob.getDistanceSqToEntity(enemy) <= 4096
                && !(enemy instanceof EntityPlayer player && (player.capabilities.disableDamage
                    || mob.worldObj.difficultySetting == EnumDifficulty.PEACEFUL)))
                return true;
            mob.setAttackTarget(null);
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            navigation().stop();
            mob.lookAway();
        }

        @Override
        public void tick() {
            EntityLivingBase enemy = mob.getAttackTarget();
            if (enemy == null) return;
            lookControl().setLookAt(enemy, 30, 30);
            double dist = mob.getDistanceSqToEntity(enemy);
            boolean melee = dist < 16 || mob.isPotionActive(Potion.blindness)
                || enemy.isPotionActive(Potion.blindness)
                || Blindfold.wornBy(enemy);
            boolean visible = mob.canEntityBeSeen(enemy);
            if (CreatureConfig.stareDown && !melee && visible && enemy instanceof EntityLiving prey)
                prey.getLookHelper()
                    .setLookPositionWithEntity(mob, 30, 30);
            if (!melee && visible && dist <= 24 * 24 && looking(enemy, mob)) {
                navigation().stop();
                moveControl().face(
                    (float) Math.toDegrees(Math.atan2(mob.posX - enemy.posX, enemy.posZ - mob.posZ)),
                    mob.rotationPitch);
                if (looking(mob, enemy)) {
                    mob.stare(enemy);
                    return;
                }
            } else if (melee) navigation().moveTo(enemy, 1.5);
            else if (dist > 225 || !visible) navigation().moveTo(enemy, 1);
            else if (CreatureConfig.stareDown) faceUp(enemy);
            mob.lookAway();
            double reach = 4 * mob.width * mob.width + enemy.width;
            if (melee && visible && dist < reach && mob.ticksExisted >= nextHit && mob.attackEntityAsMob(enemy))
                nextHit = mob.ticksExisted + 20;
        }

        /** Walks to where its enemy looks. */
        private void faceUp(EntityLivingBase enemy) {
            if (mob.ticksExisted < nextSpot) return;
            nextSpot = mob.ticksExisted + 20;
            double yaw = Math.toRadians(enemy.rotationYawHead), away = 5 + random().nextInt(6);
            navigation().moveTo(enemy.posX - away * Math.sin(yaw), enemy.posY, enemy.posZ + away * Math.cos(yaw), 1);
        }
    }

    @Override
    public boolean attackEntityAsMob(Entity victim) {
        Clip playing = actor().getAnimation();
        if (playing == Actor.ANIMATION_JUMPAT || playing == Actor.ANIMATION_BITE) return false;
        prey = victim;
        actor().play(rand.nextBoolean() ? Actor.ANIMATION_JUMPAT : Actor.ANIMATION_BITE);
        return true;
    }

    @Override
    public void act(Clip clip, int tick) {
        if (worldObj.isRemote || prey == null || prey.isDead) return;
        double distance = getDistanceSqToEntity(prey);
        DamageSource source = DamageSource.causeMobDamage(this);
        if (clip == Actor.ANIMATION_BITE && tick == 7 && distance < 8) prey.attackEntityFrom(source, 5);
        if (clip == Actor.ANIMATION_JUMPAT && tick > 10 && distance < 4 && prey.attackEntityFrom(source, 5))
            shove(prey, .8, 0);
    }

    private void lookAway() {
        if (gazeTarget() != -1) dataWatcher.updateObject(21, -1);
    }

    /** Walks back to a place it strayed from. */
    private abstract static class ReturnGoal extends ModernGoal<EntityCockatrice> {

        private final double speed, away;

        ReturnGoal(String path, double speed, double away) {
            super(path, NavProfile.MODERN_WALKER);
            this.speed = speed;
            this.away = away;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        protected abstract Vec3 where();

        @Override
        public boolean canUse() {
            Vec3 at = where();
            return at != null && mob.getDistanceSq(at.xCoord, at.yCoord, at.zCoord) > away;
        }

        @Override
        public void stop() {
            navigation().stop();
        }

        @Override
        public void tick() {
            Vec3 at = where();
            if (at != null) navigation().moveTo(at.xCoord, at.yCoord, at.zCoord, speed);
        }
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (isChild()) return;
        dropRoll(Items.feather, 3, looting);
        dropRoll(CommonProxy.witherbone, 2, looting);
        dropItem(isBurning() ? Items.cooked_chicken : Items.chicken, 1 + rand.nextInt(3 + looting));
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.cockatriceEye, 1);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.cockatriceSkull, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        orders.write(n);
        n.setString("Trainer", trainer);
        n.setInteger("TamingLevel", contact);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        orders.read(n);
        trainer = n.getString("Trainer");
        contact = n.getInteger("TamingLevel");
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
