package industries.angelic.mobrewindiceandfire.entity;

import java.util.Locale;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;

public abstract class Mount extends Companion {

    private final ItemStack[] gear = new ItemStack[3];
    private final InventoryBasic bags = new InventoryBasic("container.mobrewindiceandfire.bags", false, 18) {

        @Override
        public boolean isUseableByPlayer(EntityPlayer player) {
            return isEntityAlive() && owns(player) && chested() && getDistanceSqToEntity(player) < 64;
        }
    };
    private int verticalTicks;
    private int verticalInput;
    // Network updates are consumed on the next world tick. Zero means no new input.
    private final java.util.concurrent.atomic.AtomicInteger pending = new java.util.concurrent.atomic.AtomicInteger();
    private int courtship;
    private float flight, prevFlight, sitting, prevSitting;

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
        dataWatcher.updateObject(21, (byte) (enabled ? flags() | 16 : flags() & ~16));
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
        return armor() == 3 ? 20 : armor() * 7;
    }

    private void syncGear() {
        int flags = (airborne() ? 16 : 0) + (gear[0] != null ? 1 : 0)
            + (gear[1] != null ? 2 : 0)
            + (gear[2] != null ? 4 * armorType(gear[2].getItem()) : 0);
        dataWatcher.updateObject(21, (byte) flags);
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
        if (isChild() || riddenByEntity != null) return false;
        int slot = item == Items.saddle ? 0
            : item == Item.getItemFromBlock(Blocks.chest) ? 1 : armorType(item) > 0 ? 2 : -1;
        if (slot >= 0 && gear[slot] == null) {
            if (!worldObj.isRemote) {
                gear[slot] = s.copy();
                gear[slot].stackSize = 1;
                consume(p);
                syncGear();
                playSound("mob.horse.leather", 1, 1);
            }
            return true;
        }
        if (p.isSneaking() && item == Items.shears) {
            if (!worldObj.isRemote) unpack();
            return true;
        }
        if (s == null && p.isSneaking() && chested()) {
            if (!worldObj.isRemote) p.displayGUIChest(bags);
            return true;
        }
        if (s == null && !p.isSneaking() && saddled() && p.ridingEntity == null) {
            if (!worldObj.isRemote) {
                stay(false);
                setAttackTarget(null);
                getNavigator().clearPathEntity();
                p.mountEntity(this);
            }
            return true;
        }
        return false;
    }

    protected void command(EntityPlayer p) {
        stay(!isSitting());
    }

    private void unpack() {
        for (int i = 0; i < bags.getSizeInventory(); i++) {
            ItemStack s = bags.getStackInSlotOnClosing(i);
            if (s != null) entityDropItem(s, 0);
        }
        for (int i = 0; i < gear.length; i++) {
            if (gear[i] != null) entityDropItem(gear[i], 0);
            gear[i] = null;
        }
        syncGear();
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

    protected EntityPlayer rider() {
        return riddenByEntity instanceof EntityPlayer && saddled() && owns((EntityPlayer) riddenByEntity)
            ? (EntityPlayer) riddenByEntity
            : null;
    }

    @Override
    public void onLivingUpdate() {
        if (!worldObj.isRemote) {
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
        flight = MathHelper.clamp_float(flight + (airborne() ? .1F : -.1F), 0, 1);
        sitting = MathHelper.clamp_float(sitting + (isSitting() ? .1F : -.1F), 0, 1);
    }

    protected int climb() {
        return verticalTicks > 0 ? verticalInput : 0;
    }

    protected void steer(EntityPlayer p, double speed) {
        double yaw = Math.toRadians(p.rotationYaw);
        double f = MathHelper.clamp_float(p.moveForward, -1, 1), s = MathHelper.clamp_float(p.moveStrafing, -1, 1) * .6;
        double rise = climb() != 0 ? climb() : -Math.sin(Math.toRadians(p.rotationPitch)) * f;
        double factor = speed / Math.max(1, Math.sqrt(f * f + s * s + rise * rise));
        // Check the stroke at the heading the dragon can actually reach this tick.
        float heading = this instanceof EntityIafDragon && airborne()
            ? renderYawOffset
                + MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(p.rotationYaw - renderYawOffset), -18, 18)
            : p.rotationYaw;
        rotationYaw = rotationYawHead = renderYawOffset = heading;
        glide(
            (s * Math.cos(yaw) - f * Math.sin(yaw)) * factor,
            rise * factor * .8,
            (f * Math.cos(yaw) + s * Math.sin(yaw)) * factor,
            .35);
    }

    protected double matingReach() {
        return 3;
    }

    protected boolean courting() {
        if (!isInLove()) {
            courtship = 0;
            return false;
        }
        double reach = matingReach();
        double horizontal = Math.max(8, reach);
        for (Object o : worldObj
            .getEntitiesWithinAABB(getClass(), boundingBox.expand(horizontal, Math.max(4, reach), horizontal))) {
            Mount other = (Mount) o;
            if (!canMateWith(other) || other.riddenByEntity != null || !canEntityBeSeen(other)) continue;
            double distance = getDistanceSqToEntity(other);
            if (distance < reach * reach && ++courtship >= 60) {
                breed(other);
                setGrowingAge(6000);
                other.setGrowingAge(6000);
                resetInLove();
                other.resetInLove();
                worldObj.setEntityState(this, (byte) 18);
            }
            if (isInWater()) seek(other.posX, other.posY, other.posZ, .12);
            else {
                double spacing = (width + other.width) * .5 + 1;
                if (distance < spacing * spacing) getNavigator().clearPathEntity();
                else if (ticksExisted % 10 == 0 || getNavigator().noPath())
                    getNavigator().tryMoveToEntityLiving(other, 1);
                walk(moveStrafing, moveForward);
            }
            return true;
        }
        courtship = 0;
        return false;
    }

    protected abstract void breed(Mount other);

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        NBTTagList list = new NBTTagList();
        for (int slot = 0; slot < gear.length + bags.getSizeInventory(); slot++) {
            ItemStack s = slot < 3 ? gear[slot] : bags.getStackInSlot(slot - 3);
            if (s != null) {
                NBTTagCompound t = new NBTTagCompound();
                t.setInteger("Slot", slot);
                s.writeToNBT(t);
                list.appendTag(t);
            }
        }
        n.setTag("Pack", list);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        NBTTagList list = n.getTagList("Pack", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound t = list.getCompoundTagAt(i);
            int slot = t.getInteger("Slot");
            if (slot < 0 || slot >= gear.length + bags.getSizeInventory()) continue;
            ItemStack stack = ItemStack.loadItemStackFromNBT(t);
            if (slot < 3) gear[slot] = stack;
            else bags.setInventorySlotContents(slot - 3, stack);
        }
        syncGear();
    }
}
