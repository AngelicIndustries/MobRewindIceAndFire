package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Levitation;

/** A short burst of pixie magic. It gathers speed as it goes and pays walls no heed. */
public final class EntityPixieCharge extends EntityGearShot {

    private static final float[][] COLORS = { { 1, .752F, .792F }, { .831F, .662F, 1 }, { .513F, .843F, 1 },
        { .654F, .909F, .615F }, { .996F, .788F, .407F } };
    private double pushX, pushY, pushZ;
    private int color;

    public EntityPixieCharge(World w) {
        super(w);
        noClip = true;
        color = rand.nextInt(COLORS.length);
    }

    public EntityPixieCharge(EntityLivingBase shooter) {
        this(shooter.worldObj);
        leave(shooter, shooter.posY + 1, .07F, 1);
        pushX = motionX;
        pushY = motionY;
        pushZ = motionZ;
        motionX = motionY = motionZ = 0;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (ticksExisted > 30) {
            if (!worldObj.isRemote) setDead();
            return;
        }
        if (worldObj.isRemote) {
            float[] c = COLORS[color];
            for (int i = 0; i < 5; i++) worldObj.spawnParticle(
                "reddust",
                posX + (rand.nextFloat() - .5) * .3,
                posY + (rand.nextFloat() - .5) * .3,
                posZ + (rand.nextFloat() - .5) * .3,
                c[0],
                c[1],
                c[2]);
        }
        advance();
        if (worldObj.isRemote) return;
        motionX = (motionX + pushX) * .95 + pushX * .95;
        motionY = (motionY + pushY) * .95 + pushY * .95;
        motionZ = (motionZ + pushZ) * .95 + pushZ * .95;
        pushX *= .95;
        pushY *= .95;
        pushZ *= .95;
    }

    @Override
    protected void strike(Entity target) {
        if (!(HitPart.target(target) instanceof EntityLivingBase victim)) return;
        Levitation.lift(victim, 100, 0);
        target.attackEntityFrom(
            shooter == null ? DamageSource.magic : DamageSource.causeIndirectMagicDamage(this, shooter),
            5);
        if (!(shooter instanceof EntityPlayer p && p.capabilities.isCreativeMode) && rand.nextInt(3) == 0)
            dropItem(CommonProxy.dust, 1);
        if (worldObj instanceof net.minecraft.world.WorldServer w)
            w.func_147487_a("fireworksSpark", posX, posY, posZ, 20, .5, .5, .5, .02);
        setDead();
    }
}
