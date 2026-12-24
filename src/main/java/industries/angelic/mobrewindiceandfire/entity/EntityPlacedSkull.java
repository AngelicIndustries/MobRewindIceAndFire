package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** A trophy skull on a floor or a wall. A blow picks it up, a sneaking click turns it to face like the player. */
public final class EntityPlacedSkull extends Entity {

    public EntityPlacedSkull(World w) {
        super(w);
        setSize(.85F, .75F);
        preventEntitySpawning = true;
    }

    public EntityPlacedSkull(World w, ItemStack stack) {
        this(w);
        dataWatcher.updateObject(10, stack);
    }

    @Override
    protected void entityInit() {
        dataWatcher.addObjectByDataType(10, 5);
        dataWatcher.addObject(11, 0F);
    }

    /** The skull as an item. It holds a dragon's stage and age. */
    public ItemStack stack() {
        return dataWatcher.getWatchableObjectItemStack(10);
    }

    public float yaw() {
        return dataWatcher.getWatchableObjectFloat(11);
    }

    public void turn(float yaw) {
        dataWatcher.updateObject(11, MathHelper.wrapAngleTo180_float(yaw));
    }

    public boolean onWall() {
        return worldObj.isAirBlock(
            MathHelper.floor_double(posX),
            MathHelper.floor_double(posY + .01) - 1,
            MathHelper.floor_double(posZ));
    }

    // It never moves, so there is nothing else to do in a tick.
    @Override
    public void onUpdate() {
        if (posY < -64) setDead();
    }

    @Override
    public boolean canBeCollidedWith() {
        return !isDead;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (isDead || worldObj.isRemote) return false;
        setDead();
        if (stack() != null) entityDropItem(stack().copy(), 0);
        return true;
    }

    @Override
    public boolean interactFirst(EntityPlayer p) {
        if (!p.isSneaking() || !p.capabilities.allowEdit) return false;
        if (!worldObj.isRemote) turn(p.rotationYaw);
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int steps) {
        setPosition(x, y, z);
    }

    @Override
    public ItemStack getPickedResult(net.minecraft.util.MovingObjectPosition target) {
        return stack() == null ? null : stack().copy();
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound n) {
        n.setFloat("SkullYaw", yaw());
        if (stack() != null) n.setTag("Skull", stack().writeToNBT(new NBTTagCompound()));
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound n) {
        turn(n.getFloat("SkullYaw"));
        ItemStack stack = ItemStack.loadItemStackFromNBT(n.getCompoundTag("Skull"));
        if (stack == null) setDead();
        else dataWatcher.updateObject(10, stack);
    }
}
