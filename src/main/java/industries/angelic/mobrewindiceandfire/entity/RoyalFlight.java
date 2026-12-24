package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

final class RoyalFlight {

    private final EntityMyrmex royal;
    private EntityMyrmex partner;
    private int courtship, pursuit, nextSearch;
    private long daylight = -1;
    private double centerX, centerZ;
    private boolean centered, courting;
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
        if (released < 400 || !away() || royal.ticksExisted < nextSearch) return;
        nextSearch = royal.ticksExisted + 20
            + royal.getRNG()
                .nextInt(10);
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

    /** It basks for a while before it first takes off. */
    boolean mayFly() {
        return royal.flying() || daylight >= 0 && royal.worldObj.getTotalWorldTime() - daylight > 300 && available()
            || royal.getAttackTarget() != null && royal.getAttackTarget().posY > royal.posY + 2;
    }

    boolean courting() {
        return courting && partner != null;
    }

    EntityMyrmex partner() {
        return partner;
    }

    /** Whether it is down with its partner. */
    boolean tick() {
        courting = court();
        return courting;
    }

    private boolean court() {
        if (!royal.sky()) daylight = -1;
        else if (daylight < 0) daylight = royal.worldObj.getTotalWorldTime();
        if (!available()) {
            separate();
            return false;
        }
        World world = royal.worldObj;
        if (!royal.sky() || !WingSpace.canFly(royal)) {
            separate();
            return false;
        }
        if (royal.flying()) released = Math.min(400, released + 1);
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
        if (royal.onFloor() && partner.onFloor() && royal.getEntityId() < partner.getEntityId()) {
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

    Vec3 course() {
        if (partner != null) return Vec3.createVectorHelper(partner.posX, partner.posY, partner.posZ);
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
        return Vec3.createVectorHelper(x, y, z);
    }
}
