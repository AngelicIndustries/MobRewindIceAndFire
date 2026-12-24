package industries.angelic.mobrewindiceandfire.entity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import cpw.mods.fml.common.registry.IThrowableEntity;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Something thrown or conjured that flies straight on through what it hits, unless its kind stops it. */
public abstract class EntityGearShot extends Entity implements IProjectile, IThrowableEntity {

    protected Entity shooter;
    private String owner = "";
    private final Set<Entity> hit = new HashSet<>();

    protected EntityGearShot(World w) {
        super(w);
        setSize(.5F, .5F);
        renderDistanceWeight = 10;
    }

    protected final void leave(Entity shooter, double height, float speed, float spread) {
        this.shooter = shooter;
        owner = shooter.getUniqueID()
            .toString();
        setLocationAndAngles(shooter.posX, height, shooter.posZ, 0, 0);
        Vec3 look = shooter.getLookVec();
        setThrowableHeading(look.xCoord, look.yCoord, look.zCoord, speed, spread);
    }

    @Override
    protected void entityInit() {}

    @Override
    public void setThrowableHeading(double x, double y, double z, float speed, float spread) {
        double length = Math.sqrt(x * x + y * y + z * z);
        double error = .0075 * spread;
        motionX = (x / length + rand.nextGaussian() * error) * speed;
        motionY = (y / length + rand.nextGaussian() * error) * speed;
        motionZ = (z / length + rand.nextGaussian() * error) * speed;
        face();
        prevRotationYaw = rotationYaw;
        prevRotationPitch = rotationPitch;
    }

    protected final void face() {
        rotationYaw = (float) Math.toDegrees(Math.atan2(motionX, motionZ));
        rotationPitch = (float) Math.toDegrees(Math.atan2(motionY, Math.sqrt(motionX * motionX + motionZ * motionZ)));
        while (rotationYaw - prevRotationYaw < -180) prevRotationYaw -= 360;
        while (rotationYaw - prevRotationYaw >= 180) prevRotationYaw += 360;
    }

    /** Hits something in the way. */
    protected abstract void strike(Entity target);

    /** Meets a block. Most pass through. */
    protected boolean stopped(MovingObjectPosition block) {
        return false;
    }

    protected boolean harmless() {
        return false;
    }

    /** Hits what lies ahead in this tick, then moves there. */
    protected final void advance() {
        Vec3 from = Vec3.createVectorHelper(posX, posY, posZ);
        Vec3 to = Vec3.createVectorHelper(posX + motionX, posY + motionY, posZ + motionZ);
        MovingObjectPosition block = worldObj.func_147447_a(
            Vec3.createVectorHelper(posX, posY, posZ),
            Vec3.createVectorHelper(to.xCoord, to.yCoord, to.zCoord),
            false,
            true,
            false);
        if (block != null && !stopped(block)) block = null;
        if (block != null) to = block.hitVec;
        if (!worldObj.isRemote && !harmless()) {
            List<?> near = worldObj.getEntitiesWithinAABBExcludingEntity(
                this,
                boundingBox.addCoord(motionX, motionY, motionZ)
                    .expand(1, 1, 1));
            for (Object o : near) {
                Entity e = (Entity) o;
                Entity body = HitPart.target(e);
                if (!e.canBeCollidedWith() || body == shooter
                    || shooter != null && body == shooter.ridingEntity
                    || hit.contains(body)
                    || e.boundingBox.expand(.3, .3, .3)
                        .calculateIntercept(from, to) == null
                        && !e.boundingBox.expand(.3, .3, .3)
                            .isVecInside(from)
                    || body instanceof EntityPlayer p && (p.capabilities.disableDamage
                        || shooter instanceof EntityPlayer thrower && !thrower.canAttackPlayer(p)))
                    continue;
                hit.add(body);
                strike(e);
                if (isDead || harmless()) break;
            }
        }
        setPosition(to.xCoord, to.yCoord, to.zCoord);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (shooter == null && !owner.isEmpty() && !worldObj.isRemote) {
            shooter = worldObj.func_152378_a(java.util.UUID.fromString(owner));
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void setVelocity(double x, double y, double z) {
        motionX = x;
        motionY = y;
        motionZ = z;
        if (prevRotationPitch == 0 && prevRotationYaw == 0) {
            face();
            prevRotationYaw = rotationYaw;
            prevRotationPitch = rotationPitch;
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int steps) {
        setPosition(x, y, z);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound n) {
        n.setString("Owner", owner);
        n.setInteger("Age", ticksExisted);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound n) {
        owner = n.getString("Owner");
        ticksExisted = n.getInteger("Age");
    }

    @Override
    public Entity getThrower() {
        return shooter;
    }

    @Override
    public void setThrower(Entity entity) {
        shooter = entity;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public float getShadowSize() {
        return 0;
    }

    static double speed(Entity e) {
        return MathHelper.sqrt_double(e.motionX * e.motionX + e.motionY * e.motionY + e.motionZ * e.motionZ);
    }
}
