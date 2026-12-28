package industries.angelic.mobrewindiceandfire.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.GryphEgg;

public final class EntityHippogryph extends Mount {

    public static final Behavior<EntityHippogryph> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityHippogryph>targetSelector()
                    .add(1, "ownerHurtBy", p -> new TargetGoals.OwnerHurtBy<>(p, NAV))
                    .add(2, "ownerHurt", p -> new TargetGoals.OwnerHurt<>(p, NAV))
                    .add(3, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, false))
                    .add(
                        4,
                        "players",
                        p -> new MountGoals.Hunt<>(p, EntityPlayer.class, 350, 18, EntityHippogryph::hunts, e -> true))
                    .add(
                        5,
                        "animals",
                        p -> new MountGoals.Hunt<>(
                            p,
                            EntityAnimal.class,
                            20,
                            12,
                            h -> h.hunts() || h.owned(),
                            EntityHippogryph::livestock))
                    .build(),
                ModernGoals.<EntityHippogryph>goalSelector()
                    .add(0, "float", p -> new FloatGoal<>(p, NAV))
                    .add(1, "stay", MountGoals.Stay::new)
                    .add(2, "court", MountGoals.Court::new)
                    .add(3, "treat", TreatGoal::new)
                    .add(4, "attack", AttackGoal::new)
                    .add(5, "tempt", p -> new MountGoals.Tempt<>(p, NAV, 1))
                    .add(
                        5,
                        "fly",
                        p -> new MountGoals.IdleFlight<>(p, 450, 140, 180, .24, h -> !h.isInWater() && h.openSky()))
                    .add(6, "home", p -> new HomeGoal<>(p, NAV))
                    .add(7, "wander", p -> new RandomStrollGoal<>(p, NAV, 1))
                    .add(9, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 6))
                    .add(9, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls(h -> h.rider() != null, .2)))
        .walk(WalkProfile.NATURAL)
        .motor(SwitchMotor.flying(Mount::airborne, FLIGHT))
        .rotationOwnedByMobWhile(Mount::carried)
        .build();

    public static final int DODO = 7;
    private int feedings;
    private Entity prey;

    public EntityHippogryph(World world) {
        super(world, "hippogryph", 1.7F, 1.6F, 8);
        experienceValue = 10;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(32);
    }

    @Override
    public net.minecraft.entity.IEntityLivingData onSpawnWithEgg(net.minecraft.entity.IEntityLivingData data) {
        net.minecraft.entity.IEntityLivingData result = super.onSpawnWithEgg(data);
        setVariant(
            coat(worldObj.getBiomeGenForCoords(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)), rand));
        return result;
    }

    private static boolean is(BiomeGenBase biome, Type... types) {
        for (Type type : types) if (!BiomeDictionary.isBiomeOfType(biome, type)) return false;
        return true;
    }

    /** One of the coats at home in a biome. White ones only live on snowy peaks. */
    static int coat(BiomeGenBase biome, Random rand) {
        List<Integer> coats = new ArrayList<>();
        boolean high = is(biome, Type.MOUNTAIN), wooded = is(biome, Type.FOREST);
        if (is(biome, Type.MESA)) {
            coats.add(0);
            if (high || is(biome, Type.HILLS)) coats.add(2);
        } else if (high && !is(biome, Type.SNOWY)) coats.add(1);
        if (is(biome, Type.SAVANNA)) coats.add(3);
        if (is(biome, Type.SNOWY) && (high || is(biome, Type.HILLS))) coats.add(wooded ? 4 : 6);
        return coats.isEmpty() ? rand.nextInt(6) : coats.get(rand.nextInt(coats.size()));
    }

    @Override
    protected boolean likes(ItemStack held) {
        return matches(held, Items.chicken, "rabbit", "foodRabbitraw")
            || matches(held, Items.cooked_chicken, "cooked_rabbit", "foodRabbitcooked");
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return isTamed() && matches(stack, Items.mushroom_stew, "rabbit_stew", "foodRabbitStew");
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return !isTamed() && isTamingFood(stack);
    }

    @Override
    public boolean isTamingFood(ItemStack stack) {
        return matches(stack, Items.chicken, "rabbit_foot", "rabbitFoot");
    }

    private void feed(EntityPlayer player) {
        heal(4);
        feedings++;
        if (player != null && feedings >= 4 && (feedings >= 8 || rand.nextInt(3) == 0)) {
            tame(player);
            stay(true);
            fly(false);
        }
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        EntityHippogryph baby = new EntityHippogryph(worldObj);
        baby.setVariant(rand.nextBoolean() ? variant() : ((EntityHippogryph) other).variant());
        return baby;
    }

    @Override
    protected void breed(Mount mate) {
        entityDropItem(GryphEgg.make(rand.nextBoolean() ? variant() : mate.variant()), .3F);
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack food = p.getHeldItem();
        if (accepts(food)) {
            if (!worldObj.isRemote) {
                consume(p);
                playSound("random.eat", 1, 1);
                feed(p);
            }
            return true;
        }
        if (owns(p) && food != null) {
            if (food.getItem() == Items.speckled_melon && variant() != DODO) {
                if (!worldObj.isRemote) {
                    setVariant(DODO);
                    consume(p);
                    playSound("mob.zombie.infect", 1, 1);
                }
                return true;
            }
            if (food.getItem() instanceof ItemFood meat && meat.isWolfsFavoriteMeat()) {
                // Keep a held use key from switching to player eating on the last bite.
                if (!worldObj.isRemote && getHealth() < getMaxHealth()) {
                    heal(5);
                    consume(p);
                    playSound("random.eat", 1, 1);
                }
                return true;
            }
        }
        return super.interact(p);
    }

    @Override
    protected void command(EntityPlayer p) {
        if (p.isSneaking()) {
            if (hasHome()) {
                detachHome();
                tell(p, "home.false");
                return;
            }
            int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ);
            setHomeArea(x, y, z, 16);
            tell(p, "home.true", x, y, z);
        } else super.command(p);
    }

    @Override
    protected double seatHeight() {
        return 1.05;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    public boolean attackEntityAsMob(Entity victim) {
        Clip playing = actor().getAnimation();
        if (victim == getOwner() || playing == Actor.ANIMATION_BITE || playing == Actor.ANIMATION_SCRATCH) return false;
        prey = victim;
        actor().play(rand.nextBoolean() ? Actor.ANIMATION_SCRATCH : Actor.ANIMATION_BITE);
        return true;
    }

    @Override
    public void act(Clip clip, int tick) {
        if (worldObj.isRemote || tick != 6 || clip != Actor.ANIMATION_BITE && clip != Actor.ANIMATION_SCRATCH) return;
        Entity victim = prey;
        prey = null;
        // A rider aims from the saddle.
        if (victim == null || victim.isDead || getDistanceSqToEntity(victim) >= (rider() == null ? 8 : 36)) return;
        if (victim.attackEntityFrom(DamageSource.causeMobDamage(this), 5) && clip == Actor.ANIMATION_SCRATCH)
            shove(victim, .35, victim.onGround ? 1.3 : 1);
    }

    @Override
    protected float openingSpeed() {
        return .025F;
    }

    @Override
    protected float foldingSpeed() {
        return .025F;
    }

    @Override
    protected double riderReach() {
        return 3;
    }

    private boolean owned() {
        return isTamed() && Config.hippogryphsHunt
            && !isChild()
            && !isSitting()
            && !isInLove()
            && riddenByEntity == null;
    }

    private static boolean livestock(EntityAnimal e) {
        return e.width <= 1.7F && !(e instanceof EntityHippogryph)
            && !(e instanceof EntityTameable pet && pet.isTamed())
            && !(e instanceof EntityHorse horse && horse.isTame());
    }

    private boolean hunts() {
        return !isTamed() && !isChild() && !isInLove();
    }

    private boolean openSky() {
        return worldObj.canBlockSeeTheSky(
            MathHelper.floor_double(posX),
            MathHelper.floor_double(posY + height),
            MathHelper.floor_double(posZ));
    }

    @Override
    protected void walk(float side, float forward) {
        // 1.7.10 steps down by the full stepHeight even when leaves cut the upward step short.
        // Cap both halves of the step so we cannot sink through a bank or lily pad.
        float step = stepHeight;
        if (step > 0 && (onGround || motionY < 0)) {
            AxisAlignedBB b = boundingBox;
            AxisAlignedBB roof = AxisAlignedBB.getBoundingBox(b.minX, b.maxY, b.minZ, b.maxX, b.maxY + step, b.maxZ);
            for (AxisAlignedBB hit : worldObj.func_147461_a(roof)) {
                // Rounding up by even one ulp puts the feet inside the pad, where it no longer supports them.
                double room = hit.calculateYOffset(b, stepHeight);
                stepHeight = (float) room;
                if (stepHeight > room) stepHeight = Math.nextDown(stepHeight);
            }
        }
        try {
            super.walk(side, forward);
        } finally {
            stepHeight = step;
        }
    }

    @Override
    protected void travel(float side, float forward) {
        mend();
        if (airborne() && !onGround && ticksExisted % 20 == 0)
            playSound("mob.enderdragon.wings", 2, .6F + rand.nextFloat() * .6F);
        EntityPlayer p = rider();
        if (p != null) {
            if (climb() > 0) fly(true);
            else touchDown();
            if (airborne()) {
                steer(p, .57);
                return;
            }
            rotationYaw = prevRotationYaw = rotationYawHead = renderYawOffset = p.rotationYaw;
            setAIMoveSpeed(.29F);
            walk(p.moveStrafing * .5F, p.moveForward);
            return;
        }
        touchDown();
        cruise(side, forward);
    }

    /** Goes after something on foot, and over what stands in the way where its wings have room. */
    private abstract static class PursueGoal extends MountGoals.MountGoal<EntityHippogryph> {

        private int bypassId, approachUntil, crossUntil;
        private double launchX, launchZ;
        private double crossingY, landX, landZ;
        private int nextSurvey;

        // A ground path only accounts for the torso. Survey the approach before
        // walking the beak under a branch where there is no room to unfold.
        private double crossingHeight(Entity target) {
            double dx = target.posX - mob.posX, dz = target.posZ - mob.posZ;
            double length = Math.hypot(dx, dz);
            if (length < 2 || length > 32) return mob.posY;
            int x0 = MathHelper.floor_double(Math.min(mob.posX, target.posX)) - 9;
            int z0 = MathHelper.floor_double(Math.min(mob.posZ, target.posZ)) - 9;
            int x1 = MathHelper.floor_double(Math.max(mob.posX, target.posX)) + 9;
            int z1 = MathHelper.floor_double(Math.max(mob.posZ, target.posZ)) + 9;
            if (!mob.worldObj.checkChunksExist(x0, 0, z0, x1, 255, z1)) return mob.posY;
            boolean blocked = false;
            double top = mob.posY;
            double rx = 1 + 2.1 * Math.abs(dz / length), rz = 1 + 2.1 * Math.abs(dx / length);
            int steps = (int) Math.ceil(length);
            for (int i = 1; i <= steps; i++) {
                double x = mob.posX + dx * i / steps, z = mob.posZ + dz * i / steps;

                AxisAlignedBB column = AxisAlignedBB
                    .getBoundingBox(x - rx, mob.posY + .1, z - rz, x + rx, mob.posY + 8, z + rz);
                for (AxisAlignedBB hit : mob.worldObj.func_147461_a(column)) {
                    if (hit.minY < mob.posY + mob.height + 1 && hit.maxY > mob.posY + mob.stepHeight
                        && hit.minX < x + mob.width * .5
                        && hit.maxX > x - mob.width * .5
                        && hit.minZ < z + mob.width * .5
                        && hit.maxZ > z - mob.width * .5) blocked = true;
                    top = Math.max(top, hit.maxY);
                }
            }
            if (!blocked || top > mob.posY + 7) return mob.posY;
            if (!landing(target, top + 1, dx / length, dz / length)) return mob.posY;
            // Leave room for the neck and for both open wings throughout the climb.
            double x = dx / length, z = dz / length, rise = top + 1 - mob.posY;
            for (double back = 0; back <= 4; back += .5) {
                double bx = -back * x, bz = -back * z;
                if (!mob.worldObj.func_147461_a(mob.boundingBox.addCoord(bx, 0, bz))
                    .isEmpty()) break;
                AxisAlignedBB lift = mob.boundingBox.getOffsetBoundingBox(bx, 0, bz)
                    .expand(1.1 * Math.abs(x) + 2.3 * Math.abs(z), 0, 1.1 * Math.abs(z) + 2.3 * Math.abs(x))
                    .addCoord(x * .6, rise + .75, z * .6);
                lift.minY += .1;
                if (mob.worldObj.func_147461_a(lift)
                    .isEmpty()) {
                    launchX = mob.posX + bx;
                    launchZ = mob.posZ + bz;
                    return top + 1.5;
                }
            }
            return mob.posY;
        }

        // A target under a canopy needs a landing beside it. Check the approach
        // first so a blocked descent does not leave us hovering over the leaves.
        private boolean landing(Entity target, double top, double x, double z) {
            for (int distance = 0; distance <= 5; distance++) {
                for (int i = 0; i < (distance == 0 ? 1 : 8); i++) {
                    double angle = Math.toRadians(45 * i);
                    double dx = distance * Math.cos(angle), dz = distance * Math.sin(angle);
                    double px = target.posX + x * dx - z * dz, pz = target.posZ + z * dx + x * dz;

                    AxisAlignedBB descent = AxisAlignedBB
                        .getBoundingBox(px - 1.55, target.posY + .2, pz - 1.55, px + 1.55, top + mob.height, pz + 1.55);
                    if (mob.worldObj.func_147461_a(descent)
                        .isEmpty()) {
                        landX = px;
                        landZ = pz;
                        return true;
                    }
                }
            }
            return false;
        }

        PursueGoal(String path) {
            super(path);
        }

        @Override
        public void start() {
            approachUntil = crossUntil = 0;
        }

        protected final void pursue(Entity target, double speed) {
            if (bypassId != target.getEntityId()) approachUntil = 0;
            int now = mob.ticksExisted;
            if (!mob.airborne() && !mob.isChild() && now >= nextSurvey && (mob.onGround || mob.isInWater())) {
                nextSurvey = now + 16;
                double y = crossingHeight(target);
                if (y > mob.posY) {
                    bypassId = target.getEntityId();
                    crossingY = y;
                    approachUntil = now + 30;
                    nextSurvey = approachUntil + 30;
                }
            }
            if (!mob.airborne() && now < approachUntil && !lineUp(target)) return;
            if (!mob.airborne()) {
                navigation().moveTo(target, 1.15);
                return;
            }
            if (bypassId != target.getEntityId() || now >= crossUntil
                || Math.hypot(target.posX - landX, target.posZ - landZ) >= 7) {
                bypassId = 0;
                go(target.posX, target.posY + .2, target.posZ, speed);
            } else if (Math.hypot(landX - mob.posX, landZ - mob.posZ) < 1.3 && mob.posY > target.posY) {
                mob.fly(false);
                bypassId = 0;
                nextSurvey = now + 60;
                moveControl().launch(mob.motionX * .5, mob.motionY, mob.motionZ * .5);
            } else if (mob.posY < crossingY - .6) go(mob.posX, crossingY, mob.posZ, speed);
            else go(landX, crossingY, landZ, speed);
        }

        /** Backs onto the spot it can rise from, facing its target, and takes off; true once that is over. */
        private boolean lineUp(Entity target) {
            navigation().stop();
            double dx = launchX - mob.posX, dz = launchZ - mob.posZ, away = Math.hypot(dx, dz);
            float facing = (float) Math.toDegrees(Math.atan2(mob.posX - target.posX, target.posZ - mob.posZ));
            float turn = MathHelper.wrapAngleTo180_float(facing - mob.rotationYaw);
            if (away > .17 || Math.abs(turn) > 5) {
                double a = Math.toRadians(facing), push = Math.min(1, away * 3) / Math.max(.01, away);
                moveControl().strafe(
                    (float) ((dz * Math.cos(a) - dx * Math.sin(a)) * push),
                    (float) ((dx * Math.cos(a) + dz * Math.sin(a)) * push),
                    target);
                return false;
            }
            mob.fly(true);
            if (mob.airborne()) crossUntil = mob.ticksExisted + 120;
            else bypassId = 0;
            approachUntil = 0;
            return true;
        }
    }

    /** Eats what it is thrown, a bite at a time, and minds nothing else meanwhile. */
    private static final class TreatGoal extends PursueGoal {

        private int nextBite;

        TreatGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return !mob.isTamed() && mob.food() != null;
        }

        @Override
        public void tick() {
            EntityItem treat = mob.food();
            if (treat == null) return;
            mob.setAttackTarget(null);
            if (mob.getDistanceSqToEntity(treat) > 4) {
                pursue(treat, .3);
                return;
            }
            halt();
            if (mob.ticksExisted < nextBite) return;
            nextBite = mob.ticksExisted + 10;
            mob.feed(mob.eat(treat, true));
        }
    }

    private static final class AttackGoal extends PursueGoal {

        private int nextHit;

        AttackGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            EntityLivingBase prey = mob.getAttackTarget();
            return prey != null && prey.isEntityAlive()
                && prey != mob.getOwner()
                && mob.getDistanceSqToEntity(prey) <= 1024
                && !(prey instanceof EntityPlayer player && player.capabilities.disableDamage);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            EntityLivingBase prey = mob.getAttackTarget();
            if (prey == null) return;
            lookControl().setLookAt(prey, 30, 30);
            if (mob.getDistanceSqToEntity(prey) < 5 && mob.ticksExisted >= nextHit && mob.canEntityBeSeen(prey)) {
                mob.attackEntityAsMob(prey);
                nextHit = mob.ticksExisted + 20;
            }
            if (prey.posY > mob.posY + 2 && !mob.isChild()) mob.fly(true);
            pursue(prey, .38);
        }
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (isChild()) return;
        dropRoll(Items.feather, 5, looting);
        dropRoll(Items.leather, 5, looting);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.talon, 1);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.skull, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Feedings", feedings);
        if (hasHome()) {
            net.minecraft.util.ChunkCoordinates h = getHomePosition();
            n.setIntArray("Home", new int[] { h.posX, h.posY, h.posZ });
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        feedings = n.getInteger("Feedings");
        int[] h = n.getIntArray("Home");
        if (h.length == 3) setHomeArea(h[0], h[1], h[2], 16);
    }
}
