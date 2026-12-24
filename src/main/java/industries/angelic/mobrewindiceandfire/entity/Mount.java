package industries.angelic.mobrewindiceandfire.entity;

import java.util.Locale;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;

import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.entity.FlightMotor;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.MountContainer;
import industries.angelic.mobrewindiceandfire.Reactions;

public abstract class Mount extends Companion {

    static final NavProfile NAV = NavProfile.MODERN_WALKER.whenever(
        Mount::airborne,
        NavProfile.of(Free.flyer())
            .direct());
    /** Brakes onto its course, for bodies that need every block of the room they were promised. */
    static final SteerMotor.Profile FLIGHT = SteerMotor.Profile.FLYER.withTurnRate(14)
        .drifting();

    private final MountGear gear = new MountGear(this);
    /** From saves with three more saddlebag slots than there are now. */
    private java.util.List<ItemStack> spill;
    private boolean loading;
    private int verticalTicks;
    private int verticalInput;
    // Network updates are consumed on the next world tick. Zero means no new input.
    private final java.util.concurrent.atomic.AtomicInteger pending = new java.util.concurrent.atomic.AtomicInteger();
    private volatile boolean struck;
    private int nextStrike;
    int tookOff;
    private float flight, prevFlight, sitting, prevSitting;

    private final Roll roll = new Roll();

    /** Radians its body leans into a turn in the air. */
    public float roll(float partial) {
        return (float) Math.toRadians(roll.at(partial)) * flightPose(partial);
    }

    /** The furthest it rolls, in degrees. */
    protected float mostRoll() {
        return 0;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (worldObj.isRemote) roll.update(airborne() ? prevRotationYaw - rotationYaw : 0, mostRoll());
    }

    public float flightPose(float partial) {
        return prevFlight + (flight - prevFlight) * partial;
    }

    public float sitPose(float partial) {
        return prevSitting + (sitting - prevSitting) * partial;
    }

    protected Mount(World world, String species, float width, float height, int variants) {
        super(world, species, width, height, variants);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(21, (byte) 0);
    }

    public boolean saddled() {
        return (flags() & 1) != 0;
    }

    public boolean chested() {
        return (flags() & 2) != 0;
    }

    public int armor() {
        return (flags() >> 2) & 3;
    }

    public boolean airborne() {
        return (flags() & 16) != 0;
    }

    private int flags() {
        return dataWatcher.getWatchableObjectByte(21);
    }

    protected void fly(boolean enabled) {
        if (enabled && wings != null && !WingSpace.canFly(this)) enabled = false;
        if (enabled && !airborne()) tookOff = ticksExisted;
        dataWatcher.updateObject(21, (byte) (enabled ? flags() | 16 : flags() & ~16));
    }

    /** Comes down from the air, as told with a flute. */
    public void land() {
        fly(false);
    }

    private int armorType(Item item) {
        if (!Content.equipment) return 0;
        if (item == null) return 0;
        if (this instanceof EntityHippogryph) {
            for (int i = 0; i < CommonProxy.GRYPH_ARMOR.length; i++)
                if (item == CommonProxy.GRYPH_ARMOR[i]) return i + 1;
            return 0;
        }
        return item == Items.iron_horse_armor ? 1
            : item == Items.golden_horse_armor ? 2 : item == Items.diamond_horse_armor ? 3 : 0;
    }

    @Override
    public int getTotalArmorValue() {
        // Golden and diamond armor were 20 and 30, but a hit was never cut by more than 20 there.
        return armor() == 0 ? 0 : armor() == 1 ? 10 : armor() == 2 ? 17 : 20;
    }

    void syncGear() {
        if (worldObj.isRemote || loading) return;
        boolean had = chested();
        ItemStack armor = gear.getStackInSlot(MountGear.ARMOR);
        int flags = (airborne() ? 16 : 0) + (gear.getStackInSlot(MountGear.SADDLE) != null ? 1 : 0)
            + (gear.getStackInSlot(MountGear.CHEST) != null ? 2 : 0)
            + (armor != null ? 4 * armorType(armor.getItem()) : 0);
        dataWatcher.updateObject(21, (byte) flags);
        if (had && !chested()) gear.drop(MountGear.BAGS);
    }

    /** What its equipment screen shows. */
    public IInventory gear() {
        return gear;
    }

    /** Whether a stack belongs in a slot of its equipment screen. */
    public boolean fits(int slot, ItemStack stack) {
        if (stack == null) return false;
        Item item = stack.getItem();
        return switch (slot) {
            case MountGear.SADDLE -> item == Items.saddle;
            case MountGear.CHEST -> item == Item.getItemFromBlock(Blocks.chest);
            case MountGear.ARMOR -> armorType(item) > 0;
            default -> chested();
        };
    }

    protected static boolean matches(ItemStack s, Item fallback, String name, String ore) {
        if (s == null) return false;
        if (s.getItem() == fallback) return true;
        String id = String.valueOf(Item.itemRegistry.getNameForObject(s.getItem()))
            .toLowerCase(Locale.ROOT);
        if (id.endsWith(":" + name) || id.endsWith(":" + name.replace("_", ""))) return true;
        for (int tag : OreDictionary.getOreIDs(s)) if (OreDictionary.getOreName(tag)
            .equals(ore)) return true;
        return false;
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack s = p.getHeldItem();
        Item item = s == null ? null : s.getItem();
        if (isBreedingItem(s) && getGrowingAge() == 0 && !isInLove()) {
            if (!worldObj.isRemote) {
                stay(false);
                func_146082_f(p);
                consume(p);
                if (item == Items.mushroom_stew && !p.capabilities.isCreativeMode
                    && !p.inventory.addItemStackToInventory(new ItemStack(Items.bowl)))
                    p.dropPlayerItemWithRandomChoice(new ItemStack(Items.bowl), false);
            }
            return true;
        }
        if (!owns(p)) return super.interact(p);
        if (item == Items.stick) {
            if (!worldObj.isRemote) command(p);
            return true;
        }
        if (s == null && p.isSneaking()) {
            MountContainer.open(p, this);
            return true;
        }
        if (isChild() || riddenByEntity != null) return false;
        int slot = fits(MountGear.SADDLE, s) ? MountGear.SADDLE
            : fits(MountGear.CHEST, s) ? MountGear.CHEST : fits(MountGear.ARMOR, s) ? MountGear.ARMOR : -1;
        if (slot >= 0 && gear.getStackInSlot(slot) == null) {
            if (!worldObj.isRemote) {
                ItemStack worn = s.copy();
                worn.stackSize = 1;
                consume(p);
                gear.setInventorySlotContents(slot, worn);
                playSound("mob.horse.leather", 1, 1);
            }
            return true;
        }
        if (p.isSneaking() && item == Items.shears) {
            if (!worldObj.isRemote) unpack();
            return true;
        }
        if (s == null && !p.isSneaking() && saddled() && p.ridingEntity == null) {
            if (!worldObj.isRemote) {
                stay(false);
                setAttackTarget(null);
                p.mountEntity(this);
            }
            return true;
        }
        return false;
    }

    /** Whether a held item makes it follow. */
    protected boolean likes(ItemStack held) {
        return isTamingFood(held) || isBreedingItem(held);
    }

    /** Brings down what a player tamed, at the sound of a dragon flute. */
    public static void call(World world, EntityPlayer p, double range) {
        for (Object o : world.getEntitiesWithinAABB(Mount.class, p.boundingBox.expand(range, 256, range))) {
            Mount mount = (Mount) o;
            if (mount.airborne() && mount.riddenByEntity == null
                && (mount.owns(p) || mount instanceof EntityAmphithere && mount.isTamed())) mount.land();
        }
    }

    protected void command(EntityPlayer p) {
        stay(!isSitting());
        tell(p, isSitting() ? "stay.true" : "stay.false");
    }

    private void unpack() {
        gear.drop(0);
        syncGear();
    }

    @Override
    public boolean attackEntityFrom(net.minecraft.util.DamageSource source, float damage) {
        return (source.getEntity() == null || source.getEntity() != riddenByEntity || rider() == null)
            && super.attackEntityFrom(source, damage);
    }

    @Override
    public void onDeath(net.minecraft.util.DamageSource source) {
        super.onDeath(source);
        // Player-supplied equipment must survive doMobLoot=false. A canceled death leaves it equipped.
        if (!worldObj.isRemote && dead) unpack();
    }

    public void verticalCommand(int direction) {
        if (direction >= -1 && direction <= 1) pending.set(direction + 2);
    }

    /** From the network thread: bit 2 is a strike. */
    public void attackCommand(int keys) {
        if ((keys & 2) != 0) struck = true;
    }

    /** How far a rider can have it strike, 0 when it doesn't. */
    protected double riderReach() {
        return 0;
    }

    /** What a rider looks at, with the original's generous aim. */
    final EntityLivingBase faced(EntityPlayer p, double reach) {
        Vec3 eyes = Vec3.createVectorHelper(p.posX, p.posY + p.getEyeHeight(), p.posZ), look = p.getLookVec();
        Vec3 end = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        EntityLivingBase nearest = null;
        double best = Double.MAX_VALUE;
        for (Object o : worldObj.getEntitiesWithinAABB(
            EntityLivingBase.class,
            p.boundingBox.addCoord(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)
                .expand(3, 3, 3))) {
            EntityLivingBase e = (EntityLivingBase) o;
            if (e == this || e == p || !e.isEntityAlive() || e instanceof Companion pet && pet.owns(p)) continue;
            AxisAlignedBB box = e.boundingBox.expand(2, 2, 2);
            if (!box.isVecInside(eyes) && box.calculateIntercept(eyes, end) == null) continue;
            double d = p.getDistanceSqToEntity(e);
            if (d < best && canEntityBeSeen(e)) {
                best = d;
                nearest = e;
            }
        }
        return nearest;
    }

    @Override
    public boolean canBeSteered() {
        return rider() != null;
    }

    public abstract boolean isTamingFood(ItemStack stack);

    protected abstract double seatHeight();

    @Override
    public final double getMountedYOffset() {
        // 1.7 adds EntityPlayer.getYOffset() (yOffset - 0.5) when positioning the rider.
        // The original mounts already specify the player's feet relative to the mount.
        // The client interpolates the rider from the previous tick to this one.
        // Sample the end of the same interval the mount renderer uses.
        return seatHeight() + .5 + (worldObj.isRemote ? Wingbeat.lift(this, 1) : 0);
    }

    /** How far ahead of its middle the rider sits. */
    protected double seatForward() {
        return 0;
    }

    @Override
    public void updateRiderPosition() {
        if (riddenByEntity == null) return;
        double yaw = Math.toRadians(renderYawOffset), ahead = seatForward();
        riddenByEntity.setPosition(
            posX - Math.sin(yaw) * ahead,
            posY + getMountedYOffset() + riddenByEntity.getYOffset(),
            posZ + Math.cos(yaw) * ahead);
    }

    protected EntityPlayer rider() {
        return riddenByEntity instanceof EntityPlayer && saddled() && owns((EntityPlayer) riddenByEntity)
            ? (EntityPlayer) riddenByEntity
            : null;
    }

    @Override
    public void onLivingUpdate() {
        if (!worldObj.isRemote) {
            if (spill != null) {
                for (ItemStack stack : spill) entityDropItem(stack, 0);
                spill = null;
            }
            if (riddenByEntity instanceof EntityPlayer passenger) Reactions.riding(passenger, airborne());
            EntityPlayer striker = struck ? rider() : null;
            struck = false;
            if (striker != null && riderReach() > 0 && ticksExisted >= nextStrike) {
                nextStrike = ticksExisted + 15;
                EntityLivingBase target = faced(striker, riderReach());
                if (target != null) attackEntityAsMob(target);
            }
            int input = pending.getAndSet(0);
            if (rider() == null) {
                verticalTicks = 0;
            } else if (input != 0) {
                verticalInput = input - 2;
                verticalTicks = 10;
            } else if (verticalTicks > 0) verticalTicks--;
        }
        super.onLivingUpdate();
        prevFlight = flight;
        prevSitting = sitting;
        float open = openingSpeed(), fold = foldingSpeed();
        flight = MathHelper.clamp_float(flight + (wingsOut() ? open : -open), 0, 1);
        sitting = MathHelper.clamp_float(sitting + (isSitting() && !airborne() ? fold : -fold), 0, 1);
    }

    protected boolean wingsOut() {
        return airborne();
    }

    /** The share of its flying pose it takes up in a tick. */
    protected float openingSpeed() {
        return .1F;
    }

    /** The share of its sitting pose it takes up in a tick. */
    protected float foldingSpeed() {
        return .1F;
    }

    protected int climb() {
        return verticalTicks > 0 ? verticalInput : 0;
    }

    protected void steer(EntityPlayer p, double speed) {
        double f = MathHelper.clamp_float(p.moveForward, -1, 1), s = MathHelper.clamp_float(p.moveStrafing, -1, 1) * .6;
        double rise = climb() != 0 ? climb() : -Math.sin(Math.toRadians(p.rotationPitch)) * f;
        steer(p, f, s, rise * .8, speed, .35);
    }

    /** Ahead, aside and up as parts of the speed, reached by this much of the difference each tick. */
    protected final void steer(EntityPlayer p, double f, double s, double rise, double speed, double gain) {
        double yaw = Math.toRadians(p.rotationYaw);
        double factor = speed / Math.max(1, Math.sqrt(f * f + s * s + rise * rise));
        // Check the stroke at the heading the dragon can actually reach this tick.
        float heading = this instanceof EntityIafDragon && airborne()
            ? renderYawOffset
                + MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(p.rotationYaw - renderYawOffset), -18, 18)
            : p.rotationYaw;
        rotationYaw = rotationYawHead = renderYawOffset = heading;
        glide(
            (s * Math.cos(yaw) - f * Math.sin(yaw)) * factor,
            rise * factor,
            (f * Math.cos(yaw) + s * Math.sin(yaw)) * factor,
            gain);
    }

    protected double matingReach() {
        return 3;
    }

    /** Ridden, its rider turns and moves it. */
    static boolean carried(Mount mount) {
        return mount.riddenByEntity != null || mount.ridingEntity != null;
    }

    /** Moves an unridden body as its motor has it. */
    protected final void cruise(float side, float forward) {
        if (!airborne()) {
            walk(side, forward);
            return;
        }
        motionY = limitAscent(motionY);
        FlightMotor.travel(this);
        fallDistance = 0;
    }

    /** Lands once it stands, though not on the ground it is just taking off from. */
    protected final void touchDown() {
        if (airborne() && onGround && motionY <= 0 && ticksExisted - tookOff > 5) fly(false);
    }

    protected abstract void breed(Mount other);

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        NBTTagList list = new NBTTagList();
        for (int slot = 0; slot < gear.getSizeInventory(); slot++) {
            ItemStack s = gear.getStackInSlot(slot);
            if (s != null) {
                NBTTagCompound t = new NBTTagCompound();
                t.setInteger("Slot", slot);
                s.writeToNBT(t);
                list.appendTag(t);
            }
        }
        // Not dropped yet: keep them where the old slots were.
        if (spill != null) for (int i = 0; i < spill.size(); i++) {
            NBTTagCompound t = new NBTTagCompound();
            t.setInteger("Slot", MountGear.SIZE + i);
            spill.get(i)
                .writeToNBT(t);
            list.appendTag(t);
        }
        n.setTag("Pack", list);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        NBTTagList list = n.getTagList("Pack", 10);
        java.util.List<ItemStack> over = new java.util.ArrayList<>();
        loading = true;
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound t = list.getCompoundTagAt(i);
            int slot = t.getInteger("Slot");
            ItemStack stack = ItemStack.loadItemStackFromNBT(t);
            if (slot < 0 || stack == null) continue;
            if (slot < gear.getSizeInventory()) gear.setInventorySlotContents(slot, stack);
            else over.add(stack);
        }
        over.removeIf(gear::stow);
        spill = over.isEmpty() ? null : over;
        loading = false;
        syncGear();
    }
}
