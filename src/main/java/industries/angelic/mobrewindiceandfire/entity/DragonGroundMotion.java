package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.util.AxisAlignedBB;

// Project the rider's step onto nearby contact planes. Only the trunk and joint roots need
// turning room. DragonBends poses the articulated parts after vanilla resolves the actual step.
final class DragonGroundMotion {

    static boolean active(EntityIafDragon d) {
        return d.rider() != null && !d.airborne() && !d.isInWater();
    }

    static double[] project(EntityIafDragon d, double dx, double dy, double dz) {
        if (dx == 0 && dz == 0 && !d.bends.wedged()) return null;
        double radius = 1.1 * d.renderScale();
        double bottom = d.boundingBox.minY + d.stepHeight;
        AxisAlignedBB area = AxisAlignedBB.getBoundingBox(
            d.posX - radius,
            bottom,
            d.posZ - radius,
            d.posX + radius,
            d.boundingBox.maxY,
            d.posZ + radius);
        var blocks = d.worldObj.func_147461_a(area.addCoord(dx, 0, dz));
        double x = dx, z = dz;
        for (int pass = 0; pass < 5; pass++) {
            double worst = 1e-6, pushX = 0, pushZ = 0;
            for (AxisAlignedBB b : blocks) {
                double nx = separation(d.posX + x, b.minX, b.maxX);
                double nz = separation(d.posZ + z, b.minZ, b.maxZ);
                double length = Math.sqrt(nx * nx + nz * nz);
                if (length >= radius || length < 1e-6) continue;
                // Constrain only the inward component. Existing contacts permit tangential
                // motion and escape, even when the dragon loaded inside its turn radius.
                // If the actual rig is embedded, recover gradually from full-height walls.
                double escape = d.bends.wedged() && b.maxY >= d.posY + d.height * .8 ? .25 : 0;
                double correction = Math.min(radius - length, escape - (x * nx + z * nz) / length);
                if (correction <= worst) continue;
                worst = correction;
                pushX = nx * correction / length;
                pushZ = nz * correction / length;
            }
            if (pushX == 0 && pushZ == 0) break;
            x += pushX;
            z += pushZ;
        }
        return x == dx && z == dz ? null : new double[] { x, dy, z };
    }

    private static double separation(double p, double min, double max) {
        return p - Math.max(min, Math.min(max, p));
    }
}
