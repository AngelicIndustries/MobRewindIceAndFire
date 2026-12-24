package industries.angelic.mobrewindiceandfire.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** A nest dug into scorched ground, with heaps, boulders, arches, treasure and, for lightning, spires. */
final class DragonRoost {

    private final Canvas c;
    private final Random r;
    private final Terrain look;
    private final Element type;
    private final int x, y, z;

    private DragonRoost(Canvas c, Element type, int x, int y, int z) {
        this.c = c;
        this.type = type;
        this.x = x;
        this.y = y;
        this.z = z;
        r = c.rng;
        look = new Terrain(type);
    }

    static Canvas draw(World w, Canvas.Ground ground, Random r, int x, int y, int z, Element type) {
        // Boulders and spikes reach a little past the scorched ground.
        Canvas c = new Canvas(w, ground, r, x, y, z, 38, 20, 40);
        boolean male = r.nextBoolean();
        int radius = 12 + r.nextInt(8), color = r.nextInt(4);
        DragonRoost roost = new DragonRoost(c, type, x, y, z);
        roost.mound(radius);
        roost.shell(radius);
        roost.hollow(radius - 2);
        roost.decorate(radius + 13, male);
        c.spawn(x + .5, y, z + .5, (world, a, b, d) -> {
            EntityIafDragon dragon = type.create(world);
            dragon.setLocationAndAngles(a + .5, b + 1.5, d + .5, world.rand.nextFloat() * 360, 0);
            dragon.nest(male, color, 40 + radius, false);
            world.spawnEntityInWorld(dragon);
        });
        return c;
    }

    private static double area(int radius, int height) {
        return Math.floor(Canvas.square((2 * radius + height) * .333F + .5F));
    }

    private static int distance(int i, int j, int k) {
        return i * i + j * j + k * k;
    }

    private void mound(int radius) {
        double area = area(radius, 2);
        for (int k = -radius; k <= radius; k++) for (int j = 0; j <= 2; j++) for (int i = -radius; i <= radius; i++) {
            if (distance(i, j, k) > area || j >= 2 + r.nextInt(2) || c.air(x + i, y + j - 1, z + k)) continue;
            c.set(x + i, y + j, z + k, c.air(x + i, y + j + 1, z + k) ? look.grass : look.dirt);
        }
    }

    private void shell(int radius) {
        int height = radius / 5;
        double area = area(radius, height);
        for (int i = -radius; i <= radius; i++)
            for (int k = -radius; k <= radius; k++) for (int j = -height; j <= 1; j++) {
                int d = distance(i, j, k);
                if (d < area) c.set(x + i, y + j, z + k, r.nextBoolean() ? look.gravel : look.dirt);
                else if (d == area) c.set(x + i, y + j, z + k, look.cobble);
            }
    }

    private void hollow(int radius) {
        double area = area(radius, 2);
        for (int i = -radius; i <= radius; i++) for (int k = -radius; k <= radius; k++) {
            for (int j = 1; j <= 3; j++) if (distance(i, j, k) <= area) c.set(x + i, y + j, z + k, Blocks.air);
            // On a slope nothing may hang over the nest.
            if (distance(i, 1, k) <= area)
                for (int b = c.surface(x + i, z + k) - 1; b > y + 3; b--) c.set(x + i, b, z + k, Blocks.air);
        }
    }

    private void decorate(int radius, boolean male) {
        int height = radius / 5;
        double area = area(radius, height);
        String loot = type.name + "_dragon_roost";
        for (int k = -radius; k <= radius; k++)
            for (int j = -height; j <= height; j++) for (int i = -radius; i <= radius; i++) {
                int d = distance(i, j, k);
                if (d > area) continue;
                double far = d / area;
                int a = x + i, b = y + j, e = z + k;
                if (r.nextDouble() > far * .5) {
                    Block turned = look.transform(c.get(a, b, e));
                    if (turned != null && turned != c.get(a, b, e)) c.set(a, b, e, turned);
                }
                custom(a, e, far);
                if (far > .5 && r.nextInt(1000) == 0) boulder(a, c.surface(a, e), e, r.nextInt(3));
                if (far < .3 && r.nextInt(male ? 200 : 300) == 0) treasure(a, e);
                if (far < .3 && r.nextInt(male ? 500 : 700) == 0)
                    c.chest(a, c.top(a, e), e, DragonDen.FACING[r.nextInt(3)], loot);
                if (r.nextInt(5000) == 0) arch(a, c.surface(a, e), e);
            }
        c.scorch(x, y, z, height, area, look::burn);
    }

    private void custom(int a, int e, double far) {
        if (type != Element.LIGHTNING) {
            if (r.nextInt(1000) == 0) heap(a, c.surface(a, e), e);
            return;
        }
        if (far > .05 && r.nextInt(800) == 0) spire(a, c.surface(a, e), e);
        if (far > .05 && r.nextInt(1000) == 0) spike(a, c.surface(a, e), e, r.nextInt(3));
    }

    private void heap(int a, int b, int e) {
        int radius = r.nextInt(4);
        double area = area(radius, 0);
        for (int h = 0; h < radius; h++)
            for (int i = h - radius; i <= radius - h; i++) for (int k = h - radius; k <= radius - h; k++)
                if (distance(i, h, k) <= area) c.set(a + i, b + h, e + k, look.heap);
    }

    private void treasure(int a, int e) {
        int layers = r.nextInt(3);
        if (look.pile == null) return;
        for (int h = 0; h < layers; h++) {
            int radius = layers - h;
            double area = area(radius, 0);
            for (int i = -radius; i <= radius; i++) for (int k = -radius; k <= radius; k++) {
                if (distance(i, h, k) > area) continue;
                int top = c.top(a + i, e + k);
                c.set(a + i, top, e + k, look.pile, r.nextInt(7));
                if (c.get(a + i, top - 1, e + k) == look.pile) c.set(a + i, top - 1, e + k, look.pile, 7);
            }
        }
    }

    private void boulder(int a, int b, int e, int start) {
        while (b > 3) {
            Block below = c.get(a, b - 1, e);
            if (below == Blocks.dirt || industries.angelic.mobrewindiceandfire.Habitat.rock(below)) break;
            b--;
        }
        if (b <= 3) return;
        for (int n = 0; n < 3; n++) {
            int p = start + r.nextInt(2), q = start + r.nextInt(2), s = start + r.nextInt(2);
            double area = Canvas.square((p + q + s) * .333F + .5F);
            for (int i = -p; i <= p; i++) for (int j = -q; j <= q; j++)
                for (int k = -s; k <= s; k++) if (distance(i, j, k) <= area) c.set(a + i, b + j, e + k, look.cobble);
            a += r.nextInt(2 + start * 2) - start - 1;
            b -= r.nextInt(2);
            e += r.nextInt(2 + start * 2) - start - 1;
        }
    }

    private void arch(int a, int b, int e) {
        int height = 3 + r.nextInt(3), width = Math.min(3, height - 2), side = r.nextInt(3);
        boolean diagonal = r.nextBoolean();
        for (int j = 0; j < height; j++) c.set(a, b + j, e, look.cobble);
        int p = side == 1 ? 1 : 0, q = side == 0 ? -1 : side == 2 ? 1 : 0;
        int dx = p - (diagonal ? q : 0), dz = q + (diagonal ? p : 0);
        for (int i = 0; i < width; i++)
            if (i < width - 1 || r.nextBoolean()) c.set(a + dx * i, b + height, e + dz * i, look.cobble);
        a += dx * (width - 1);
        e += dz * (width - 1);
        for (int j = b + height - 1; j > 0 && c.air(a, j, e); j--) c.set(a, j, e, look.cobble);
    }

    private void spire(int a, int b, int e) {
        int height = 5 + r.nextInt(5), side = 0;
        int[] dx = { 0, 1, 0, -1 }, dz = { -1, 0, 1, 0 };
        for (int j = 0; j < height; j++) {
            c.set(a, b + j, e, look.stone);
            if (r.nextBoolean()) side = (side + 1) % 4;
            if (j < 4) for (int s = 0; s < 4; s++) c.set(a + dx[s], b + j, e + dz[s], look.gravel);
            int out = j < 4 ? 2 : 1;
            if (j < height - 2) c.set(a + dx[side] * out, b + j, e + dz[side] * out, look.cobble);
        }
    }

    private void spike(int a, int b, int e, int side) {
        for (int n = 0; n < 5; n++) {
            int j = Math.max(0, 5 - (int) (n * 1.75F)), l = 5 - n, k = Math.max(0, 5 - (int) (n * 1.5F));
            double area = Canvas.square((j + l) * .333F + .5F);
            boolean across = side == 1;
            int p = across ? 0 : j, q = across ? k : 0;
            int cx = across ? n : 0, cz = side == 0 ? -n : side == 2 ? n : 0;
            for (int u = -p; u <= p; u++) for (int v = -l; v <= l; v++) for (int t = -q; t <= q; t++) {
                if (distance(cx + u, 1 + v, cz + t) > area) continue;
                if (n > 0 || r.nextFloat() < Math.max(v, 0) * .3F) c.set(a + cx + u, b + 1 + v, e + cz + t, look.stone);
            }
        }
    }
}
