package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.FlightMotor;
import industries.angelic.behavioral.entity.MobLocomotion;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityGhost extends Fiend {

    /** Through walls and straight at things: it has nothing to find a way around. */
    private static final NavProfile NAV = NavProfile.of(Free.flyer())
        .direct();

    public static final Behavior<EntityGhost> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityGhost>targetSelector()
                    .add(1, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, false))
                    .add(
                        2,
                        "players",
                        p -> new TargetGoals.NearestAttackable<>(p, NAV, EntityPlayer.class, 10, false, e -> true))
                    .add(
                        3,
                        "villagers",
                        p -> new TargetGoals.NearestAttackable<>(p, NAV, EntityVillager.class, 20, false, e -> true))
                    .build(),
                ModernGoals.<EntityGhost>goalSelector()
                    .add(1, "haunt", HauntGoal::new)
                    .add(2, "drift", DriftGoal::new)
                    .build(),
                ModernGoals.controls(ghost -> ghost.fade() > 0, .3)))
        .motor(
            FlightMotor.of(
                FlightMotor.Profile.thrust(.75F)
                    .brakingVertically()
                    .withTurnRate(45)))
        .build();

    private boolean fromChest;

    /** Lets out the ghost of a chest, which goes for whoever opened it. */
    public static void haunt(World w, int x, int y, int z, EntityPlayer opener) {
        EntityGhost ghost = new EntityGhost(w);
        ghost.setLocationAndAngles(x + .5, y + .5, z + .5, w.rand.nextFloat() * 360, 0);
        ghost.onSpawnWithEgg(null);
        ghost.fromChest = true;
        ghost.setHomeArea(x, y, z, 4);
        if (opener != null && !opener.capabilities.isCreativeMode) ghost.setAttackTarget(opener);
        ghost.func_110163_bv();
        w.spawnEntityInWorld(ghost);
        ghost.playSound(ghost.sound("jumpscare"), .8F, 1);
    }

    public EntityGhost(World w) {
        super(w);
        setSize(.8F, 1.9F);
        isImmuneToFire = true;
        noClip = true;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(Config.ghostHealth);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(Config.ghostAttack);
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
    public net.minecraft.entity.EnumCreatureAttribute getCreatureAttribute() {
        return net.minecraft.entity.EnumCreatureAttribute.UNDEAD;
    }

    // Projectiles look for something to hit with this, and pass through. A player's own click is sent by the client,
    // where only a projectile about to reach it has it let go of the crosshair.
    @Override
    public boolean canBeCollidedWith() {
        return worldObj.isRemote && super.canBeCollidedWith()
            && worldObj.getEntitiesWithinAABB(net.minecraft.entity.IProjectile.class, boundingBox.expand(3, 3, 3))
                .isEmpty();
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (src == DamageSource.inWall || src == DamageSource.cactus
            || src == DamageSource.drown
            || src == DamageSource.fallingBlock
            || src == DamageSource.anvil
            || src.isProjectile()
            || src.isFireDamage()) return false;
        return super.attackEntityFrom(src, amount);
    }

    @Override
    public void onLivingUpdate() {
        if (!worldObj.isRemote) fadeByDay();
        super.onLivingUpdate();
    }

    /** Daylight on open ground has it fade away and stand still until dusk. */
    private void fadeByDay() {
        if (CreatureConfig.fades && !fromChest
            && worldObj.isDaytime()
            && worldObj.canBlockSeeTheSky(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY) + 4,
                MathHelper.floor_double(posZ))) {
            dataWatcher.updateObject(21, (byte) Math.min(100, fade() + 1));
            if (fade() == 100) setInvisible(true);
            if (fade() == 1) actor().play(Actor.ANIMATION_SCARE);
            setAttackTarget(null);
        } else if (fade() > 0) {
            dataWatcher.updateObject(21, (byte) 0);
            setInvisible(isPotionActive(Potion.invisibility));
        }
    }

    @Override
    public void moveEntityWithHeading(float side, float forward) {
        if (worldObj.isRemote) MobLocomotion.updateHorizontalGait(this);
        else FlightMotor.travel(this);
    }

    @Override
    public void act(Clip clip, int tick) {
        if (!worldObj.isRemote || clip != Actor.ANIMATION_SCARE
            || tick != 3
            || color() == -1
            || !Config.ghostJumpscares
            || worldObj.getClosestPlayerToEntity(this, 16) == null
            || rand.nextInt(3) != 0) return;
        worldObj.playSound(posX, posY, posZ, sound("jumpscare"), .8F, 1, false);
        MobRewindIceAndFire.proxy.effect(CommonProxy.Effect.JUMPSCARE, this, posX, posY, posZ);
    }

    /** One let out of a ghost chest: day doesn't bother it, and it leaves nothing behind. */
    public void setFromChest() {
        fromChest = true;
    }

    private static final class DriftGoal extends ModernGoal<EntityGhost> {

        private int until;
        private double x, y, z;

        DriftGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return mob.getAttackTarget() == null && mob.fade() == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && mob.ticksExisted < until;
        }

        @Override
        public void start() {
            until = mob.ticksExisted + 40 + random().nextInt(40);
            boolean home = mob.hasHome();
            ChunkCoordinates at = home ? mob.getHomePosition() : null;
            x = (home ? at.posX : mob.posX) + random().nextInt(13) - 6;
            z = (home ? at.posZ : mob.posZ) + random().nextInt(13) - 6;
            double ground = mob.worldObj
                .getHeightValue(MathHelper.floor_double(mob.posX), MathHelper.floor_double(mob.posZ)) + 2;
            y = Math.min((home ? at.posY + 1 : mob.posY) + random().nextDouble() * 2, Math.max(mob.posY, ground));
            moveControl().setWantedPosition(x, y, z, .25);
        }
    }

    /** Appears before its victim's eyes, howls and charges, over and over. */
    private static final class HauntGoal extends ModernGoal<EntityGhost> {

        private static final int APPROACH = 45, CHARGE = 54;
        private EntityLivingBase victim;
        private boolean charging;
        private int left;
        private double x, y, z;

        HauntGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            EntityLivingBase target = mob.getAttackTarget();
            return target != null && target.isEntityAlive() && mob.fade() == 0;
        }

        @Override
        public void start() {
            victim = null;
        }

        @Override
        public void stop() {
            victim = null;
            moveControl().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        private void approach() {
            Vec3 look = victim.getLookVec();
            x = victim.posX + look.xCoord * 5;
            y = victim.posY + 1;
            z = victim.posZ + look.zCoord * 5;
            left = APPROACH;
            charging = false;
        }

        @Override
        public void tick() {
            EntityLivingBase target = mob.getAttackTarget();
            if (target == null) return;
            if (victim != target) {
                victim = target;
                approach();
            }
            lookControl().setLookAt(victim, 45, 25);
            if (!charging && (--left <= 0 || mob.getDistanceSq(x, y, z) <= 4)) {
                charging = true;
                left = CHARGE;
                mob.actor()
                    .offer(Actor.ANIMATION_SCARE);
            }
            if (!charging) {
                moveControl().setWantedPosition(x, y, z, .85);
                return;
            }
            moveControl().setWantedPosition(victim.posX, victim.posY + .25, victim.posZ, 1);
            boolean near = mob.getDistanceSqToEntity(victim) < 1.96;
            Actor actor = mob.actor();
            if (near && actor.getAnimation() != Actor.ANIMATION_HIT) actor.play(Actor.ANIMATION_HIT);
            else if (actor.getAnimation() == Actor.ANIMATION_HIT && actor.getAnimationTick() == 4) {
                if (near) {
                    mob.playSound(mob.sound("attack"), 1, 1);
                    mob.attackEntityAsMob(victim);
                }
                left = 0;
            }
            if (--left <= 0) approach();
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
        if (home.length == 3) setHomeArea(home[0], home[1], home[2], fromChest ? 4 : 16);
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (fromChest) return;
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
