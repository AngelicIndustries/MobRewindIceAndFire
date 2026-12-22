package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

final class RoyalFlight {

    private final EntityMyrmex royal;
    private EntityMyrmex partner;
    private int courtship, pursuit;
    private double centerX, centerZ;
    private boolean centered;
    int released;

    RoyalFlight(EntityMyrmex royal) {
        this.royal = royal;
    }

    void separate() {
        EntityMyrmex other = partner;
        partner = null;
        courtship = pursuit = 0;
        if (other != null && other.flight.partner == royal) other.flight.separate();
    }

    private boolean available() {
        Hive home = royal.hive();
        return royal.isEntityAlive() && !royal.isChild()
            && royal.getCustomer() == null
            && royal.getAttackTarget() == null
            && !royal.getLeashed()
            && (home == null || home.reproduces());
    }

    private boolean away() {
        Hive home = royal.hive();
        return home == null || home.distanceSq(royal.posX, home.y, royal.posZ) >= 2000;
    }

    private void findPartner() {
        if (released < 400 || !away() || royal.ticksExisted % 20 != 0) return;
        double closest = 10000;
        for (Object candidate : royal.worldObj
            .getEntitiesWithinAABB(EntityMyrmex.Royal.class, royal.boundingBox.expand(100, 32, 100))) {
            EntityMyrmex other = (EntityMyrmex) candidate;
            if (other == royal || other.flight.partner != null
                || other.flight.released < 400
                || !other.flight.available()
                || !other.flight.away()
                || !other.sky()
                || other.hive() != null && other.hive() == royal.hive()) continue;
            double dist = royal.getDistanceSqToEntity(other);
            if (dist < closest) {
                closest = dist;
                partner = other;
            }
        }
        if (partner != null) {
            partner.flight.partner = royal;
            royal.worldObj.setEntityState(royal, (byte) 77);
            royal.worldObj.setEntityState(partner, (byte) 77);
        }
    }

    boolean tick() {
        if (!available()) {
            separate();
            return false;
        }
        Hive home = royal.hive();
        World world = royal.worldObj;
        if (!royal.sky()) {
            separate();
            if (home != null && royal.ticksExisted % 60 == 0
                && royal.getNavigator()
                    .noPath())
                royal.getNavigator()
                    .tryMoveToXYZ(home.x + 5.5, home.y + 10, home.z + 5.5, 1);
            return false;
        }
        released = Math.min(400, released + 1);
        if (partner == null) findPartner();
        if (partner == null) return false;
        if (!partner.flight.available() || world.getEntityByID(partner.getEntityId()) != partner
            || ++pursuit > 600
            || royal.getDistanceSqToEntity(partner) > 14400) {
            separate();
            return false;
        }
        if (royal.getDistanceSqToEntity(partner) > 25 || royal.isInWater() || partner.isInWater()) {
            courtship = 0;
            return false;
        }
        royal.getNavigator()
            .clearPathEntity();
        royal.getLookHelper()
            .setLookPositionWithEntity(partner, 35, 30);
        royal.moveForward = 0;
        royal.motionX *= .65;
        royal.motionZ *= .65;
        if (royal.onGround && partner.onGround && royal.getEntityId() < partner.getEntityId()) {
            if (++courtship % 20 == 0) world.setEntityState(royal, (byte) 77);
            if (courtship > 100) {
                EntityMyrmex queen = new EntityMyrmex.Queen(world);
                queen.copyLocationAndAnglesFrom(royal);
                queen.initialize(royal.jungle(), null, 2);
                queen.founding = true;
                if (world.getCollidingBoundingBoxes(queen, queen.boundingBox)
                    .isEmpty() && world.spawnEntityInWorld(queen)) {
                    EntityMyrmex mate = partner;
                    separate();
                    mate.setDead();
                    royal.setDead();
                } else separate();
            }
        }
        return true;
    }

    void cruise() {
        if (partner != null) {
            steer(partner.posX, partner.posY, partner.posZ);
            return;
        }
        if (!centered) {
            centered = true;
            centerX = royal.posX;
            centerZ = royal.posZ;
        }
        Hive hive = royal.hive();
        double angle = royal.ticksExisted * .004 + royal.getEntityId();
        double radius = hive == null ? 8 : hive.reproduces() ? 58 : 9;
        double x = (hive == null ? centerX : hive.x) + Math.sin(angle) * radius;
        double z = (hive == null ? centerZ : hive.z) + Math.cos(angle) * radius;
        double y = royal.worldObj
            .getHeightValue(MathHelper.floor_double(royal.posX), MathHelper.floor_double(royal.posZ)) + 4;
        steer(x, y, z);
    }

    private void steer(double x, double y, double z) {
        double dx = x - royal.posX, dy = y - royal.posY, dz = z - royal.posZ;
        double force = .06 / Math.max(1, Math.sqrt(dx * dx + dy * dy + dz * dz));
        royal.motionX += dx * force;
        royal.motionY += dy * force;
        royal.motionZ += dz * force;
        royal.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
    }
}
