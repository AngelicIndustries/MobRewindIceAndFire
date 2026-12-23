package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

public final class EntitySerpentBubble extends EntityThrowable {

    public EntitySerpentBubble(World w) {
        super(w);
    }

    public EntitySerpentBubble(EntitySeaSerpent mob, Entity head, EntityLivingBase victim) {
        super(mob.worldObj, mob);
        setPosition(head.posX, head.posY + head.height * .5, head.posZ);
        setThrowableHeading(victim.posX - posX, victim.posY + victim.height * .5 - posY, victim.posZ - posZ, .85F, 1);
    }

    @Override
    protected float getGravityVelocity() {
        return 0;
    }

    @Override
    public void onUpdate() {
        if (!worldObj.isRemote && getThrower() instanceof EntitySeaSerpent serpent) {
            EntityLivingBase victim = serpent.getAttackTarget();
            if (victim != null && victim.isEntityAlive()) {
                double x = victim.posX - posX, y = victim.posY + victim.height * .5 - posY, z = victim.posZ - posZ;
                double speed = .27 / Math.max(.1, Math.sqrt(x * x + y * y + z * z));
                motionX = .85 * motionX + speed * x;
                motionY = .85 * motionY + speed * y;
                motionZ = .85 * motionZ + speed * z;
            }
        }
        super.onUpdate();
        if (ticksExisted > 140 || ticksExisted > 20 && !isInWater()) setDead();
    }

    @Override
    protected void onImpact(MovingObjectPosition hit) {
        if (worldObj.isRemote || HitPart.target(hit.entityHit) instanceof EntitySeaSerpent
            || hit.entityHit != null && hit.entityHit.isEntityEqual(getThrower())) return;
        if (hit.entityHit != null)
            hit.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, getThrower()), 6);
        setDead();
    }
}
