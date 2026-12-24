package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/** The spinning blade a Phantasmal Blade sends through walls. */
public final class EntityGhostSword extends EntityGearShot {

    private float damage = 9;

    public EntityGhostSword(World w) {
        super(w);
        noClip = true;
    }

    public EntityGhostSword(EntityLivingBase shooter, float damage) {
        this(shooter.worldObj);
        this.damage = damage;
        leave(shooter, shooter.posY + shooter.getEyeHeight() - .1, 1, .5F);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        advance();
        if (isDead) return;
        face();
        motionX *= .99;
        motionY *= .99;
        motionZ *= .99;
        if (!worldObj.isRemote) {
            if (ticksExisted > 200 && motionX * motionX + motionZ * motionZ < .01 || ticksExisted > 1200) setDead();
        } else worldObj.spawnParticle(
            "slime",
            posX + (rand.nextFloat() * 2 - 1) * width,
            posY + rand.nextFloat() * height,
            posZ + (rand.nextFloat() * 2 - 1) * width,
            0,
            0,
            .01);
    }

    @Override
    protected void strike(Entity target) {
        if (target.attackEntityFrom(
            shooter == null ? DamageSource.magic : DamageSource.causeIndirectMagicDamage(this, shooter),
            MathHelper.ceiling_float_int((float) speed(this) * damage))) {
            if (shooter instanceof EntityLivingBase living) living.setLastAttacker(HitPart.target(target));
            setDead();
        }
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setFloat("Damage", damage);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        damage = n.getFloat("Damage");
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int getBrightnessForRender(float partial) {
        return 0xf000f0;
    }
}
