package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CreatureArmor;
import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** A ball of fire, ice or lightning. It speeds up as it flies and bursts on what it hits. */
public final class EntityDragonCharge extends Entity {

    private EntityLivingBase shooter;
    private int stage = 1;
    private double ax, ay, az;

    public EntityDragonCharge(World w) {
        super(w);
        setSize(.9F, .9F);
    }

    /**
     * Launches a charge from a point along a direction. The strength is that of a dragon of this stage, 1 to 5.
     *
     * @return the charge, or null if charges are off in the config
     */
    public static EntityDragonCharge launch(EntityLivingBase shooter, Element element, int stage, Vec3 from, double x,
        double y, double z) {
        if (!DragonConfig.charges || shooter.worldObj.isRemote) return null;
        EntityDragonCharge charge = new EntityDragonCharge(shooter.worldObj);
        double length = Math.max(1e-4, Math.sqrt(x * x + y * y + z * z)), spread = .0075;
        charge.shooter = shooter;
        charge.stage = stage;
        charge.ax = (x / length + shooter.getRNG()
            .nextGaussian() * spread) * .07;
        charge.ay = (y / length + shooter.getRNG()
            .nextGaussian() * spread) * .07;
        charge.az = (z / length + shooter.getRNG()
            .nextGaussian() * spread) * .07;
        charge.dataWatcher.updateObject(12, (byte) element.ordinal());
        charge.setLocationAndAngles(from.xCoord, from.yCoord - .45, from.zCoord, 0, 0);
        charge.aim();
        // The client works out the rest of the flight from its direction.
        charge.motionX = charge.ax;
        charge.motionY = charge.ay;
        charge.motionZ = charge.az;
        shooter.worldObj.spawnEntityInWorld(charge);
        return charge;
    }

    public Element element() {
        return Element.values()[MathHelper.clamp_int(dataWatcher.getWatchableObjectByte(12), 0, 2)];
    }

    @Override
    protected void entityInit() {
        dataWatcher.addObject(12, (byte) 0);
    }

    private void aim() {
        rotationYaw = (float) Math.toDegrees(Math.atan2(-ax, az));
        rotationPitch = (float) -Math.toDegrees(Math.atan2(ay, Math.sqrt(ax * ax + az * az)));
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        Element element = element();
        boolean remote = worldObj.isRemote;
        if (!remote && (shooter == null || !shooter.isEntityAlive() || ticksExisted > 600 || posY > 400)
            || element == Element.FIRE && isInWater()) {
            setDead();
            return;
        }
        if (remote) {
            double speed = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
            if (speed > 1e-3) {
                ax = motionX / speed * .07;
                ay = motionY / speed * .07;
                az = motionZ / speed * .07;
                aim();
            }
            trail(element);
        } else {
            MovingObjectPosition hit = contact();
            if (hit != null) {
                strike(hit, element);
                return;
            }
        }
        setPosition(posX + motionX, posY + motionY, posZ + motionZ);
        double drag = isInWater() ? .8 : .95;
        motionX = (motionX + ax) * drag;
        motionY = (motionY + ay) * drag;
        motionZ = (motionZ + az) * drag;
    }

    private MovingObjectPosition contact() {
        double y = posY + height * .5;
        Vec3 from = Vec3.createVectorHelper(posX, y, posZ);
        Vec3 to = Vec3.createVectorHelper(posX + motionX, y + motionY, posZ + motionZ);
        MovingObjectPosition hit = worldObj.func_147447_a(from.addVector(0, 0, 0), to, false, true, false);
        if (hit != null) to = hit.hitVec;
        double best = Double.MAX_VALUE;
        for (Object o : worldObj.getEntitiesWithinAABBExcludingEntity(
            this,
            boundingBox.addCoord(motionX, motionY, motionZ)
                .expand(1, 1, 1))) {
            Entity e = (Entity) o;
            if (!e.canBeCollidedWith() || e instanceof EntityDragonCharge || spared(HitPart.target(e))) continue;
            AxisAlignedBB box = e.boundingBox.expand(.45, .45, .45);
            MovingObjectPosition at = box.calculateIntercept(from, to);
            boolean inside = box.isVecInside(from);
            if (at == null && !inside) continue;
            double d = inside ? 0 : from.squareDistanceTo(at.hitVec);
            if (d < best) {
                best = d;
                hit = new MovingObjectPosition(e);
            }
        }
        return hit;
    }

    private boolean spared(Entity e) {
        return e == shooter || e == shooter.riddenByEntity
            || (shooter instanceof EntityIafDragon dragon ? dragon.allied(e)
                : e instanceof EntityLivingBase living && shooter.isOnSameTeam(living));
    }

    private void strike(MovingObjectPosition hit, Element element) {
        double y = posY;
        if (hit.entityHit != null) {
            float damage = (float) (DragonConfig.elementDamage[element.ordinal()] * stage);
            DamageSource source = DragonBreath.source(shooter, element)
                .setProjectile();
            if (HitPart.target(hit.entityHit) instanceof EntityLivingBase victim)
                damage = CreatureArmor.breathDamage(victim, damage);
            hit.entityHit.attackEntityFrom(source, damage);
        }
        setDead();
        DragonBreath.blast(shooter, element, stage, posX, y, posZ);
        if (shooter instanceof EntityIafDragon dragon) dragon.combat.shuffle();
    }

    private void trail(Element element) {
        switch (element) {
            case FIRE -> {
                for (int i = 0; i < 4; i++) worldObj.spawnParticle(
                    "flame",
                    posX + (rand.nextDouble() - .5) * width,
                    posY + rand.nextDouble() * height,
                    posZ + (rand.nextDouble() - .5) * width,
                    0,
                    0,
                    0);
            }
            case ICE -> {
                for (int i = 0; i < 10; i++) MobRewindIceAndFire.proxy.breath(
                    null,
                    element,
                    posX + (rand.nextDouble() - .5) * width,
                    posY + rand.nextDouble() * height,
                    posZ + (rand.nextDouble() - .5) * width);
            }
            case LIGHTNING -> {}
        }
        if (isInWater()) for (int i = 0; i < 4; i++) worldObj.spawnParticle(
            "bubble",
            posX - motionX * .25,
            posY - motionY * .25,
            posZ - motionZ * .25,
            motionX,
            motionY,
            motionZ);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return false;
    }

    @Override
    public float getBrightness(float partial) {
        return 1;
    }

    @Override
    public int getBrightnessForRender(float partial) {
        return 0xf000f0;
    }

    // It is nothing without its dragon.
    @Override
    public boolean writeToNBTOptional(NBTTagCompound tag) {
        return false;
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {}

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {}
}
