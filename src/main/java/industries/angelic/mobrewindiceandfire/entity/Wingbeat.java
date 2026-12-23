package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

import industries.angelic.mobrewindiceandfire.Config;

/** Wing phases in radians per tick. Lift is in blocks, independent of model scale. */
public final class Wingbeat {

    public static final float FEATHERED = .42F, HIPPOGRYPH = .37F, PIXIE = 1.2F, MYRMEX = 1.25F;
    public static final int DRAGON_TICKS = 22;

    private Wingbeat() {}

    // A client may start tracking a fully grown dragon halfway through its wing stroke.
    static int dragonTick(EntityIafDragon dragon) {
        return (int) Math.floorMod(dragon.worldObj.getTotalWorldTime() + dragon.getEntityId(), DRAGON_TICKS);
    }

    public static float lift(EntityLivingBase mob, float partial) {
        if (!Config.flightBobbing || !mob.isEntityAlive()) return 0;
        float age = mob.ticksExisted + partial;
        // The body crests just after the downstroke. Hippogryph wings rotate the other way.
        if (mob instanceof EntityAmphithere snake)
            return -.16F * snake.flightPose(partial) * MathHelper.sin(age * FEATHERED - .55F);
        if (mob instanceof EntityHippogryph gryph)
            return .13F * gryph.flightPose(partial) * MathHelper.sin(age * HIPPOGRYPH - .55F);
        if (mob instanceof EntityIafDragon dragon) {
            if (dragon.ridingEntity != null) return 0;
            // The six flight poses start with raised wings and bottom out between poses 3 and 4.
            float amplitude = Math.min(.26F, dragon.renderScale() * .065F);
            return -amplitude * dragon.flightPose(partial)
                * (1 - dragon.swimPose(partial))
                * (1 - dragon.sleeping(partial))
                * MathHelper.cos((dragonTick(dragon) + partial) * (float) (2 * Math.PI / DRAGON_TICKS));
        }
        if (mob instanceof EntityStymphalianBird bird)
            return -.075F * bird.flightPose(partial) * MathHelper.sin(age * FEATHERED - .55F);
        if (mob instanceof EntityMyrmex ant && ant.flying() && !ant.isChild())
            return -.025F * MathHelper.sin(age * MYRMEX - .55F);
        if (mob instanceof EntityPixie pixie && !pixie.isSitting() && !pixie.onGround)
            return .012F * MathHelper.sin(age * PIXIE - .55F);
        return 0;
    }
}
