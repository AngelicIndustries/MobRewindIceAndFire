package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

/** Model pixels to world blocks. Compose the same Z, Y, X rotations as ModelRenderer. */
final class JointFrame {

    private double x, y, z, xx, xy, xz, yx, yy, yz, zx, zy, zz;

    void root(Entity owner, float yaw, float scale, double pitch, double pivot) {
        if (owner instanceof Nimble.Host host && host.climbing() != null) {
            surface(host.nimblespiders$getClimber(), scale);
            return;
        }
        double a = Math.toRadians(yaw), c = Math.cos(a), s = Math.sin(a);
        double u = scale / 16, cp = Math.cos(pitch), sp = Math.sin(pitch);
        xx = c * u;
        xy = s * sp * u;
        xz = s * cp * u;
        yx = 0;
        yy = -cp * u;
        yz = sp * u;
        zx = s * u;
        zy = -c * sp * u;
        zz = -c * cp * u;
        x = owner.posX - xy * (24 - pivot);
        y = owner.posY + u * pivot - yy * (24 - pivot);
        if (owner instanceof EntityLivingBase living) y += Wingbeat.lift(living, 1);
        z = owner.posZ - zy * (24 - pivot);
    }

    void translate(double dx, double dy, double dz) {
        x += dx;
        y += dy;
        z += dz;
    }

    // Same basis as Nimble Spiders' render hook. Model Y and Z point down and backwards.
    @cpw.mods.fml.common.Optional.Method(modid = "nimble-spiders")
    private void surface(industries.angelic.nimblespiders.common.entity.mob.SpiderClimber state, float scale) {
        var frame = state.getRenderFrame(1);
        var offset = state.getRenderOffset(1);
        double u = scale / 16;
        xx = frame.right.x * u;
        yx = frame.right.y * u;
        zx = frame.right.z * u;
        xy = -frame.up.x * u;
        yy = -frame.up.y * u;
        zy = -frame.up.z * u;
        xz = -frame.forward.x * u;
        yz = -frame.forward.y * u;
        zz = -frame.forward.z * u;
        x = state.entity.posX + offset.x - xy * 24;
        y = state.entity.posY + offset.y - yy * 24;
        z = state.entity.posZ + offset.z - zy * 24;
    }

    void joint(JointFrame p, double px, double py, double pz, double ax, double ay, double az) {
        x = p.x + p.xx * px + p.xy * py + p.xz * pz;
        y = p.y + p.yx * px + p.yy * py + p.yz * pz;
        z = p.z + p.zx * px + p.zy * py + p.zz * pz;
        double a = Math.sin(ax), b = Math.sin(ay), c = Math.sin(az);
        double d = Math.cos(ax), e = Math.cos(ay), f = Math.cos(az);
        double a1 = e * f, a2 = a * b * f - d * c, a3 = d * b * f + a * c;
        double b1 = e * c, b2 = a * b * c + d * f, b3 = d * b * c - a * f;
        double c1 = -b, c2 = a * e, c3 = d * e;
        xx = p.xx * a1 + p.xy * b1 + p.xz * c1;
        xy = p.xx * a2 + p.xy * b2 + p.xz * c2;
        xz = p.xx * a3 + p.xy * b3 + p.xz * c3;
        yx = p.yx * a1 + p.yy * b1 + p.yz * c1;
        yy = p.yx * a2 + p.yy * b2 + p.yz * c2;
        yz = p.yx * a3 + p.yy * b3 + p.yz * c3;
        zx = p.zx * a1 + p.zy * b1 + p.zz * c1;
        zy = p.zx * a2 + p.zy * b2 + p.zz * c2;
        zz = p.zx * a3 + p.zy * b3 + p.zz * c3;
    }

    void scale(JointFrame p, double sx, double sy, double sz) {
        x = p.x;
        y = p.y;
        z = p.z;
        xx = p.xx * sx;
        yx = p.yx * sx;
        zx = p.zx * sx;
        xy = p.xy * sy;
        yy = p.yy * sy;
        zy = p.zy * sy;
        xz = p.xz * sz;
        yz = p.yz * sz;
        zz = p.zz * sz;
    }

    interface Box {

        void bounds(double x, double y, double z, double rx, double ry, double rz);
    }

    void box(Box part, double cx, double cy, double cz, double dx, double dy, double dz) {
        part.bounds(
            x + xx * cx + xy * cy + xz * cz,
            y + yx * cx + yy * cy + yz * cz,
            z + zx * cx + zy * cy + zz * cz,
            Math.abs(xx) * dx + Math.abs(xy) * dy + Math.abs(xz) * dz,
            Math.abs(yx) * dx + Math.abs(yy) * dy + Math.abs(yz) * dz,
            Math.abs(zx) * dx + Math.abs(zy) * dy + Math.abs(zz) * dz);
    }
}
