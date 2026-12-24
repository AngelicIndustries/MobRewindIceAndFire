package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityDreadSkull extends EntityThrowable {

    private EntityLivingBase target;

    public EntityDreadSkull(World w) {
        super(w);
    }

    public EntityDreadSkull(World w, EntityLivingBase shooter, EntityLivingBase target) {
        super(w, shooter);
        this.target = target;
        if (target != null) setThrowableHeading(
            target.posX - posX,
            target.posY + target.height * .5 - posY,
            target.posZ - posZ,
            .6F,
            1);
    }

    @Override
    protected float getGravityVelocity() {
        return 0;
    }

    @Override
    protected float func_70182_d() {
        return 1;
    }

    @Override
    public void onUpdate() {
        if (ticksExisted > 150) {
            setDead();
            return;
        }
        if (!worldObj.isRemote) {
            if (target != null
                && (!target.isEntityAlive() || target instanceof EntityPlayer p && p.capabilities.disableDamage))
                target = null;
            // The player's last foe comes first, then the nearest monster.
            if (target == null && getThrower() instanceof EntityPlayer p) {
                EntityLivingBase foe = p.func_94060_bK();
                if (foe != null && foe != p && foe.isEntityAlive()) target = foe;
            }
            if (target == null && getThrower() instanceof EntityPlayer && ticksExisted % 4 == 0) {
                double best = 100;
                for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(10, 6, 10))) {
                    EntityLivingBase e = (EntityLivingBase) o;
                    double d = getDistanceSqToEntity(e);
                    if (e instanceof IMob && d < best && e.isEntityAlive() && e.canEntityBeSeen(this)) {
                        target = e;
                        best = d;
                    }
                }
            }
            if (target != null) {
                double f = .95 / Math.max(.01, getDistanceToEntity(target));
                motionX += ((target.posX - posX) * f - motionX) * .29;
                motionY += ((target.posY + target.height * .5 - posY) * f - motionY) * .29;
                motionZ += ((target.posZ - posZ) * f - motionZ) * .29;
            }
        } else for (int i = 0; i < 2; i++) MobRewindIceAndFire.proxy.effect(
            CommonProxy.Effect.FROST,
            this,
            posX + (rand.nextDouble() - .5) * width,
            posY + rand.nextDouble() * height,
            posZ + (rand.nextDouble() - .5) * width);
        super.onUpdate();
    }

    @Override
    protected void onImpact(MovingObjectPosition hit) {
        if (worldObj.isRemote) return;
        EntityLivingBase source = getThrower();
        if (hit.entityHit != null) {
            if (source == HitPart.target(hit.entityHit)
                || EntityDread.allied(source) && EntityDread.allied(HitPart.target(hit.entityHit))) return;
            if (!(source instanceof EntityPlayer p && hit.entityHit instanceof EntityPlayer other
                && !p.canAttackPlayer(other)))
                hit.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, source), 6);
        }
        setDead();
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
}
