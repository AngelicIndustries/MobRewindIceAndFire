package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

public final class EntityHydraBreath extends EntityThrowable {

    public EntityHydraBreath(World w) {
        super(w);
    }

    public EntityHydraBreath(EntityHydra hydra, Entity head, EntityLivingBase target) {
        super(hydra.worldObj, hydra);
        setPosition(head.posX, head.posY + .45, head.posZ);
        setThrowableHeading(
            target.posX - posX,
            target.posY + target.getEyeHeight() - posY,
            target.posZ - posZ,
            .85F,
            3);
    }

    @Override
    protected float getGravityVelocity() {
        return 0;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (ticksExisted > 30) setDead();
        else if (worldObj.isRemote) worldObj.spawnParticle("mobSpell", posX, posY, posZ, .25, .77, .12);
    }

    @Override
    protected void onImpact(MovingObjectPosition hit) {
        if (worldObj.isRemote || HitPart.target(hit.entityHit) instanceof EntityHydra
            || hit.entityHit != null && hit.entityHit.isEntityEqual(getThrower())) return;
        if (HitPart.target(hit.entityHit) instanceof EntityLivingBase living) {
            hit.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, getThrower()), 2);
            living.addPotionEffect(new PotionEffect(Potion.poison.id, 60, 0));
        }
        setDead();
    }
}
