package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;

/** Always hatches where it lands, tamed to who threw it. */
public final class EntityHippogryphEgg extends EntityThrowable {

    private int variant;

    public EntityHippogryphEgg(World world) {
        super(world);
    }

    public EntityHippogryphEgg(World world, EntityLivingBase thrower, int variant) {
        super(world, thrower);
        this.variant = variant;
    }

    public EntityHippogryphEgg(World world, double x, double y, double z, int variant) {
        super(world, x, y, z);
        this.variant = variant;
    }

    @Override
    protected void onImpact(MovingObjectPosition hit) {
        if (worldObj.isRemote) return;
        if (hit.entityHit != null)
            hit.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, getThrower()), 0);
        EntityHippogryph baby = new EntityHippogryph(worldObj);
        baby.setGrowingAge(-24000);
        baby.setVariant(variant);
        baby.setLocationAndAngles(posX, posY, posZ, rotationYaw, 0);
        if (getThrower() instanceof EntityPlayer p) baby.tame(p);
        worldObj.spawnEntityInWorld(baby);
        worldObj.setEntityState(this, (byte) 3);
        setDead();
    }

    /** The crumbs of an egg that broke. */
    static void crack(EntityThrowable egg, Item item) {
        for (int i = 0; i < 8; i++) egg.worldObj.spawnParticle(
            "iconcrack_" + Item.getIdFromItem(item),
            egg.posX,
            egg.posY,
            egg.posZ,
            (egg.worldObj.rand.nextFloat() - .5) * .08,
            (egg.worldObj.rand.nextFloat() - .5) * .08,
            (egg.worldObj.rand.nextFloat() - .5) * .08);
    }

    @Override
    public void handleHealthUpdate(byte id) {
        if (id == 3) crack(this, CommonProxy.egg);
        else super.handleHealthUpdate(id);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Variant", variant);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        variant = n.getInteger("Variant");
    }
}
