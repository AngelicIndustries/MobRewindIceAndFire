package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.compat.modern.goal.FollowOwnerGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.FlightMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityPixie extends Companion {

    private static final Potion[] GIFTS = { Potion.damageBoost, Potion.jump, Potion.moveSpeed, Potion.nightVision,
        Potion.digSpeed };
    private static final Potion[] CURSES = { Potion.weakness, Potion.confusion, Potion.moveSlowdown, Potion.blindness,
        Potion.digSlowdown };
    private int cooldown;
    /** For how long it has carried its loot. */
    private int laden;
    public int houseDelay;

    /** Its wings have no room here, so it goes on foot. */
    private boolean grounded;

    private static final NavProfile NAV = NavProfile.MODERN_WALKER
        .whenever(EntityPixie::flying, NavProfile.of(Free.flyer()));

    public static final Behavior<EntityPixie> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityPixie>goalSelector()
                    .add(1, "followOwner", p -> new FollowOwnerGoal<>(p, NAV, 1, 4, 2, true))
                    .add(2, "cake", CakeGoal::new)
                    .add(3, "escape", EscapeGoal::new)
                    .add(4, "steal", StealGoal::new)
                    .add(5, "shelter", ShelterGoal::new)
                    .add(6, "flutter", FlutterGoal::new)
                    .add(7, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 6))
                    .add(8, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls(EntityPixie::isSitting)))
        .walk(WalkProfile.NATURAL)
        .motor(
            SwitchMotor.flying(
                EntityPixie::flying,
                FlightMotor.Profile.thrust(.65F)
                    .brakingVertically()))
        .build();

    private boolean flying() {
        return !grounded && !isSitting();
    }

    public EntityPixie(World w) {
        super(w, "pixie", .4F, .8F, 5);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.25);
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        return null;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    protected int getExperiencePoints(EntityPlayer p) {
        return 3;
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return !isTamed() ? stack.getItem() == Items.cake
            : stack.getItem() == Items.sugar && getHealth() < getMaxHealth();
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack stack = p.getHeldItem();
        if (!isTamed() && stack != null && PixieHomes.jar.accepts(stack)) {
            if (!worldObj.isRemote) {
                boolean shared = PixieHomes.jar.sharedEmpty(stack);
                consume(p);
                surrender();
                ItemStack filled = new ItemStack(PixieHomes.jar, 1, 1 + variant());
                if (!shared) entityDropItem(filled, 0);
                else if (p.getHeldItem() == null) p.inventory.setInventorySlotContents(p.inventory.currentItem, filled);
                else if (!p.inventory.addItemStackToInventory(filled)) p.dropPlayerItemWithRandomChoice(filled, false);
                setDead();
            }
            return true;
        }
        if (owns(p)) {
            if (!worldObj.isRemote) {
                if (stack != null && accepts(stack)) {
                    heal(5);
                    consume(p);
                    playSound(sound("taunt"), 1, 1);
                } else stay(!isSitting());
            }
            return true;
        }
        return super.interact(p);
    }

    private boolean ownerClose() {
        EntityLivingBase owner = isTamed() ? getOwner() : null;
        return owner != null && getDistanceSqToEntity(owner) < 100;
    }

    private void surrender() {
        if (getHeldItem() == null) return;
        entityDropItem(getHeldItem(), 0);
        setCurrentItemOrArmor(0, null);
        cooldown = 3000;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (!worldObj.isRemote && getHeldItem() != null && rand.nextInt(3) == 0) {
            surrender();
            return true;
        }
        if (source.getEntity() instanceof EntityPlayer p && owns(p) || source == DamageSource.inWall && ownerClose())
            return false;
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!worldObj.isRemote && dead) surrender();
    }

    @Override
    protected void dropEquipment(boolean recent, int looting) {
        // A stolen stack is returned exactly once in onDeath, even when ordinary drops are disabled.
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        dropRoll(CommonProxy.dust, 2, looting);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.wings, 1);
    }

    @Override
    public void onLivingUpdate() {
        if (worldObj.isRemote) MobRewindIceAndFire.proxy.sparkle(
            worldObj,
            variant(),
            posX + (rand.nextFloat() * 2 - 1) * width,
            posY + rand.nextFloat() * height,
            posZ + (rand.nextFloat() * 2 - 1) * width);
        else {
            laden = getHeldItem() == null || isTamed() ? 0 : laden + 1;
            if (cooldown > 0) cooldown--;
            if (houseDelay > 0) houseDelay--;
            // Without an owner the game parses an empty id and catches the exception.
            if (ticksExisted % 80 == 0 && ownerClose())
                getOwner().addPotionEffect(new PotionEffect(GIFTS[variant()].id, 100, 0, true));
        }
        super.onLivingUpdate();
    }

    @Override
    protected void travel(float side, float forward) {
        grounded = !WingSpace.canFly(this);
        if (!flying()) {
            walk(side, forward);
            return;
        }
        motionY = limitAscent(motionY);
        FlightMotor.travel(this);
        fallDistance = 0;
    }

    private abstract static class PixieGoal extends ModernGoal<EntityPixie> {

        PixieGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public void stop() {
            navigation().stop();
            moveControl().stop();
        }
    }

    private static final class CakeGoal extends PixieGoal {

        CakeGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return !mob.isSitting() && mob.food() != null;
        }

        @Override
        public void tick() {
            EntityItem cake = mob.food();
            if (cake == null) return;
            if (mob.getDistanceSqToEntity(cake) >= 1.2) {
                navigation().moveTo(cake, .6);
                return;
            }
            EntityPlayer giver = mob.eat(cake);
            if (!mob.isTamed() && giver != null) {
                mob.surrender();
                mob.tame(giver);
                mob.stay(true);
            }
            mob.heal(5);
        }
    }

    private abstract static class PlayerGoal extends PixieGoal {

        protected EntityPlayer player;

        PlayerGoal(String path) {
            super(path);
        }

        protected abstract boolean minded();

        @Override
        public boolean canUse() {
            player = mob.isTamed() || !minded() ? null : mob.worldObj.getClosestPlayerToEntity(mob, 10);
            return player != null && !player.capabilities.isCreativeMode && mob.canEntityBeSeen(player);
        }
    }

    /** Off with its loot, slower the longer it carries it. */
    private static final class EscapeGoal extends PlayerGoal {

        EscapeGoal(String path) {
            super(path);
        }

        @Override
        protected boolean minded() {
            return mob.getHeldItem() != null;
        }

        @Override
        public void tick() {
            double dx = mob.posX - player.posX, dz = mob.posZ - player.posZ,
                away = 6 / Math.max(.1, Math.hypot(dx, dz));
            moveControl().setWantedPosition(
                mob.posX + dx * away,
                Math.max(mob.posY, player.boundingBox.minY + 3),
                mob.posZ + dz * away,
                mob.laden > 6000 ? .14 : mob.laden > 600 ? .35 : .75);
        }
    }

    private static final class StealGoal extends PlayerGoal {

        StealGoal(String path) {
            super(path);
        }

        @Override
        protected boolean minded() {
            return mob.getHeldItem() == null && Config.steal && mob.cooldown == 0;
        }

        @Override
        public void tick() {
            if (mob.getDistanceSqToEntity(player) < 3) mob.steal(player);
            else navigation().moveTo(player.posX, player.boundingBox.minY + 1.15, player.posZ, .5);
        }
    }

    /** Moves into an empty house nearby, unless its owner is around. */
    private static final class ShelterGoal extends PixieGoal {

        private PixieHomes.Home home;
        private int next, patience;

        ShelterGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            if (!CreatureConfig.homes || mob.ticksExisted < next
                || mob.houseDelay > 0
                || mob.isSitting()
                || mob.ownerClose()) return false;
            next = mob.ticksExisted + 40;
            home = null;
            double best = 300;
            int x = MathHelper.floor_double(mob.posX), z = MathHelper.floor_double(mob.posZ);
            for (int i = x - 10 >> 4; i <= x + 10 >> 4; i++) for (int k = z - 10 >> 4; k <= z + 10 >> 4; k++) {
                if (!mob.worldObj.blockExists(i << 4, 64, k << 4)) continue;
                for (Object o : mob.worldObj.getChunkFromChunkCoords(i, k).chunkTileEntityMap.values()) {
                    if (!(o instanceof PixieHomes.Home house) || !house.vacant()
                        || Math.abs(house.xCoord - mob.posX) > 10
                        || Math.abs(house.yCoord - mob.posY) > 10
                        || Math.abs(house.zCoord - mob.posZ) > 10) continue;
                    double d = mob.getDistanceSq(house.xCoord + .5, house.yCoord + .5, house.zCoord + .5);
                    if (d < best) {
                        best = d;
                        home = house;
                    }
                }
            }
            patience = 200;
            return home != null;
        }

        @Override
        public boolean canContinueToUse() {
            return patience > 0 && home.vacant();
        }

        @Override
        public void stop() {
            super.stop();
            // It can't get in, so it looks elsewhere for a while.
            if (patience <= 0) mob.houseDelay = 500;
        }

        @Override
        public void tick() {
            double x = home.xCoord + .5, y = home.yCoord + .5, z = home.zCoord + .5;
            patience -= 2;
            lookControl().setLookAt(x, y, z, 180, 20);
            if (mob.getDistanceSq(x, y, z) < 1.5) {
                if (home.welcome(mob)) mob.setDead();
            } else if (mob.grounded) navigation().moveTo(x, y, z, 1);
            else moveControl().setWantedPosition(x, y, z, .35);
        }
    }

    /** From one spot to the next, straight through the air or on foot. */
    private static final class FlutterGoal extends PixieGoal {

        FlutterGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return !mob.isSitting() && random().nextInt(5) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.grounded ? navigation().isInProgress()
                : moveControl().hasWanted() && !mob.isCollidedHorizontally;
        }

        @Override
        public void start() {
            if (mob.grounded) {
                Vec3 spot = RandomPos.find(mob, NAV, 7, 3, RandomPos.Where.LAND);
                if (spot != null) navigation().moveTo(spot.xCoord, spot.yCoord, spot.zCoord, 1);
                return;
            }
            int x = MathHelper.floor_double(mob.posX) + random().nextInt(15) - 7,
                z = MathHelper.floor_double(mob.posZ) + random().nextInt(15) - 7, y = MathHelper.floor_double(mob.posY);
            // Close over the ground it rises, higher up it keeps its height.
            for (int down = 0; down < 3; down++) if (!mob.worldObj.isAirBlock(x, y - down, z)) {
                y += down;
                break;
            }
            if (mob.worldObj.isAirBlock(x, y, z) && mob.worldObj.rayTraceBlocks(
                Vec3.createVectorHelper(mob.posX, mob.posY + .5, mob.posZ),
                Vec3.createVectorHelper(x + .5, y + .5, z + .5)) == null)
                moveControl().setWantedPosition(x + .5, y + .5, z + .5, .35);
        }
    }

    private void steal(EntityPlayer p) {
        int slot = -1, count = 0;
        for (int i = 9; i < p.inventory.mainInventory.length; i++) {
            ItemStack stack = p.inventory.mainInventory[i];
            if (stack != null && stack.isStackable() && rand.nextInt(++count) == 0) slot = i;
        }
        if (slot < 0) {
            cooldown = 200;
            return;
        }
        setCurrentItemOrArmor(0, p.inventory.getStackInSlotOnClosing(slot));
        p.inventory.markDirty();
        playSound(sound("taunt"), 1, 1);
        p.addPotionEffect(new PotionEffect(CURSES[variant()].id, 100));
        for (Object o : worldObj.getEntitiesWithinAABB(EntityPixie.class, boundingBox.expand(40, 40, 40)))
            ((EntityPixie) o).cooldown = 1000 + rand.nextInt(3000);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("StealCooldown", cooldown);
        n.setInteger("HoldingTicks", laden);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        cooldown = n.getInteger("StealCooldown");
        laden = n.getInteger("HoldingTicks");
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
        return .18F;
    }
}
