package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.Block;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;

/** A thrown Tide Trident. It goes through the first body it hits and is spent on the second. */
public final class EntityTideTrident extends EntityGearShot {

    private static final int BODIES = 2;
    private int bodies, stuckTicks;
    private int tileX, tileY, tileZ;
    private boolean creative;

    public EntityTideTrident(World w) {
        super(w);
        setSize(.85F, .5F);
    }

    public EntityTideTrident(EntityPlayer thrower, ItemStack stack) {
        this(thrower.worldObj);
        dataWatcher.updateObject(10, stack);
        creative = thrower.capabilities.isCreativeMode;
        leave(thrower, thrower.posY + thrower.getEyeHeight() - .1, 2.5F, 1);
    }

    @Override
    protected void entityInit() {
        dataWatcher.addObjectByDataType(10, 5);
        dataWatcher.addObject(11, (byte) 0);
    }

    public ItemStack stack() {
        return dataWatcher.getWatchableObjectItemStack(10);
    }

    public boolean stuck() {
        return dataWatcher.getWatchableObjectByte(11) != 0;
    }

    @Override
    protected boolean harmless() {
        return bodies >= BODIES;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (stuck()) {
            if (worldObj.isRemote) return;
            Block block = worldObj.getBlock(tileX, tileY, tileZ);
            if (block.getCollisionBoundingBoxFromPool(worldObj, tileX, tileY, tileZ) == null) {
                dataWatcher.updateObject(11, (byte) 0);
                motionX = motionY = motionZ = 0;
                stuckTicks = 0;
            } else if (++stuckTicks >= 1200) setDead();
            return;
        }
        advance();
        if (isDead || stuck()) return;
        face();
        motionX *= .99;
        motionY = motionY * .99 - .05;
        motionZ *= .99;
        if (posY < -64) setDead();
    }

    @Override
    protected boolean stopped(MovingObjectPosition block) {
        tileX = block.blockX;
        tileY = block.blockY;
        tileZ = block.blockZ;
        if (!worldObj.isRemote) {
            dataWatcher.updateObject(11, (byte) 1);
            playSound("random.bowhit", 1, .7F);
        }
        // Leaves the point just outside the block, where the light is.
        double speed = Math.max(1e-4, speed(this));
        block.hitVec.xCoord -= motionX / speed * .05;
        block.hitVec.yCoord -= motionY / speed * .05;
        block.hitVec.zCoord -= motionZ / speed * .05;
        return true;
    }

    @Override
    protected void strike(Entity target) {
        bodies++;
        Entity body = HitPart.target(target);
        float damage = 12;
        ItemStack stack = stack();
        // Without the modern trident enchantments, the ones for swords count.
        if (stack != null && body instanceof EntityLivingBase living)
            damage += EnchantmentHelper.func_152377_a(stack, living.getCreatureAttribute());
        if (target.attackEntityFrom(
            new EntityDamageSourceIndirect(CommonProxy.ID + ".trident", this, shooter == null ? this : shooter)
                .setProjectile(),
            damage) && stack != null && body instanceof EntityLivingBase living) {
            int fire = EnchantmentHelper
                .getEnchantmentLevel(net.minecraft.enchantment.Enchantment.fireAspect.effectId, stack);
            if (fire > 0) living.setFire(fire * 4);
            if (shooter instanceof EntityLivingBase thrower) {
                EnchantmentHelper.func_151384_a(living, thrower);
                EnchantmentHelper.func_151385_b(thrower, living);
            }
        }
        playSound("random.bowhit", 1, .8F);
    }

    @Override
    public void onCollideWithPlayer(EntityPlayer p) {
        if (worldObj.isRemote || isDead || !stuck() || stuckTicks < 7 || stack() == null) return;
        if (creative ? !p.capabilities.isCreativeMode : !p.inventory.addItemStackToInventory(stack().copy())) return;
        playSound("random.pop", .2F, ((rand.nextFloat() - rand.nextFloat()) * .7F + 1) * 2);
        p.onItemPickup(this, 1);
        setDead();
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        if (stack() != null) n.setTag("Trident", stack().writeToNBT(new NBTTagCompound()));
        n.setBoolean("Creative", creative);
        n.setInteger("Bodies", bodies);
        n.setBoolean("Stuck", stuck());
        n.setInteger("StuckTicks", stuckTicks);
        n.setIntArray("Tile", new int[] { tileX, tileY, tileZ });
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        ItemStack stack = ItemStack.loadItemStackFromNBT(n.getCompoundTag("Trident"));
        if (stack != null) dataWatcher.updateObject(10, stack);
        creative = n.getBoolean("Creative");
        bodies = n.getInteger("Bodies");
        dataWatcher.updateObject(11, (byte) (n.getBoolean("Stuck") ? 1 : 0));
        stuckTicks = n.getInteger("StuckTicks");
        int[] tile = n.getIntArray("Tile");
        if (tile.length == 3) {
            tileX = tile[0];
            tileY = tile[1];
            tileZ = tile[2];
        } else {
            tileX = MathHelper.floor_double(posX);
            tileY = MathHelper.floor_double(posY);
            tileZ = MathHelper.floor_double(posZ);
        }
    }
}
