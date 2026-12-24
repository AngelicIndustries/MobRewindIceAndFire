package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;

public final class EntityStymphalianFeather extends EntityThrowable {

    private boolean bundled;

    public EntityStymphalianFeather(World w) {
        super(w);
    }

    public EntityStymphalianFeather(EntityStymphalianBird bird, EntityLivingBase target, int side) {
        super(bird.worldObj, bird);
        double a = Math.toRadians(bird.rotationYaw);
        setPosition(bird.posX + side * .9 * Math.cos(a), bird.posY + 1, bird.posZ + side * .9 * Math.sin(a));
        double x = target.posX - posX, z = target.posZ - posZ;
        double y = target.boundingBox.minY - posY + .1 * Math.sqrt(x * x + z * z);
        setThrowableHeading(x, y, z, 1.6F, 14 - 4 * worldObj.difficultySetting.getDifficultyId());
    }

    /** Falls as an arrow does. */
    @Override
    protected float getGravityVelocity() {
        return .05F;
    }

    /** One of the feathers of a bundle, which all leave level. */
    public EntityStymphalianFeather(net.minecraft.entity.player.EntityPlayer thrower, float yaw) {
        super(thrower.worldObj, thrower);
        bundled = true;
        double a = Math.toRadians(yaw);
        setThrowableHeading(-Math.sin(a), 0, Math.cos(a), 1.5F, 1);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (ticksExisted > 100) setDead();
    }

    @Override
    protected void onImpact(MovingObjectPosition hit) {
        if (worldObj.isRemote || HitPart.target(hit.entityHit) instanceof EntityStymphalianBird) return;
        if (hit.entityHit != null) hit.entityHit.attackEntityFrom(
            DamageSource.causeThrownDamage(this, getThrower()),
            bundled ? Config.featherDamage : MathHelper.ceiling_float_int(1.6F * Config.birdFeatherDamage));
        if (Config.birdFeatherDrop > 0 && rand.nextInt(Config.birdFeatherDrop) == 0
            && worldObj.getGameRules()
                .getGameRuleBooleanValue("doMobLoot"))
            dropItem(CommonProxy.birdFeather, 1);
        setDead();
    }
}
