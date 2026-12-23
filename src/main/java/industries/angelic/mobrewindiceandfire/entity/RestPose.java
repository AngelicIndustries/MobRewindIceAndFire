package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;

import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.host.Hosts;

/** Notices when a body stands exactly as it last did, so its rig need not be posed again. */
final class RestPose {

    private double x = Double.NaN, y, z;
    private float yaw, head, pitch, stride, gait;
    private int state;

    /** Remembers the new pose if it differs. State is whatever else shapes the rig, such as its age. */
    boolean kept(Entity e, int now) {
        float body = e.rotationYaw, look = 0, swing = 0, amount = 0;
        if (e instanceof EntityLivingBase living) {
            body = living.renderYawOffset;
            look = living.rotationYawHead;
            swing = living.limbSwing;
            amount = living.limbSwingAmount;
        }
        // The gait fades out for seconds after the last step.
        if (x == e.posX && y == e.posY
            && z == e.posZ
            && yaw == body
            && head == look
            && pitch == e.rotationPitch
            && state == now
            && Math.abs(stride - swing) < .02F
            && Math.abs(gait - amount) < .02F) return true;
        x = e.posX;
        y = e.posY;
        z = e.posZ;
        yaw = body;
        head = look;
        pitch = e.rotationPitch;
        stride = swing;
        gait = amount;
        state = now;
        return false;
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
