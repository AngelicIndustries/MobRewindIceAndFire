package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;

public final class EntityStymphalianFeather extends EntityThrowable {

    public EntityStymphalianFeather(World w) {
        super(w);
    }

    public EntityStymphalianFeather(EntityStymphalianBird bird, EntityLivingBase target, int side) {
        super(bird.worldObj, bird);
        double a = Math.toRadians(bird.rotationYaw);
        setPosition(
            bird.posX + side * .9 * Math.cos(a),
            bird.posY + bird.height * .8,
            bird.posZ + side * .9 * Math.sin(a));
        double x = target.posX - posX, z = target.posZ - posZ;
        double y = target.posY + target.height * .5 - posY + .09 * Math.sqrt(x * x + z * z);
        setThrowableHeading(x, y, z, 1.45F, 5);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (ticksExisted > 100) setDead();
    }

    @Override
    protected void onImpact(MovingObjectPosition hit) {
        if (worldObj.isRemote || HitPart.target(hit.entityHit) instanceof EntityStymphalianBird) return;
        if (hit.entityHit != null)
            hit.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, getThrower()), 2);
        if (rand.nextInt(25) == 0 && worldObj.getGameRules()
            .getGameRuleBooleanValue("doMobLoot")) dropItem(CommonProxy.birdFeather, 1);
        setDead();
    }
}
