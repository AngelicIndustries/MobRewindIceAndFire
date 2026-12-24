package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;

import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.host.Hosts;

/** Notices when a body stands exactly as it did when its parts were last placed, so its rig need not be posed again. */
final class RestPose {

    private double x = Double.NaN, y, z;
    private float yaw, head, pitch, stride, gait;
    private int state;

    /** State is whatever else shapes the rig, such as its age. */
    boolean kept(Entity e, int now) {
        if (x != e.posX || y != e.posY || z != e.posZ || pitch != e.rotationPitch || state != now) return false;
        if (!(e instanceof EntityLivingBase living)) return yaw == e.rotationYaw;
        // The gait fades out for seconds after the last step.
        return yaw == living.renderYawOffset && head == living.rotationYawHead
            && Math.abs(stride - living.limbSwing) < .02F
            && Math.abs(gait - living.limbSwingAmount) < .02F;
    }

    /** To call whenever the parts are placed, and only then: a move on a skipped tick must still count later. */
    void placed(Entity e, int now) {
        x = e.posX;
        y = e.posY;
        z = e.posZ;
        yaw = e.rotationYaw;
        pitch = e.rotationPitch;
        state = now;
        if (!(e instanceof EntityLivingBase living)) return;
        yaw = living.renderYawOffset;
        head = living.rotationYawHead;
        stride = living.limbSwing;
        gait = living.limbSwingAmount;
    }

    /**
     * Whether the server leaves the parts where they are this tick. Idle sway moves them by a few centimeters, so it is
     * followed every fourth tick, a stroll every other one, and a mob far from every player is posed as often as it
     * thinks.
     */
    static boolean skips(EntityLiving mob, boolean resting) {
        if (mob.worldObj.isRemote) return false;
        Brain<?> brain = Hosts.brainOf(mob);
        int every = brain == null ? 1 : brain.detail().interval;
        if (mob.getAttackTarget() == null && mob.riddenByEntity == null) every = Math.max(every, resting ? 4 : 2);
        return (mob.ticksExisted + mob.getEntityId()) % every != 0;
    }
}
