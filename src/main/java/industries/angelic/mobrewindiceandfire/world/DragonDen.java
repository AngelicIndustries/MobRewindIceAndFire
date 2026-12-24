package industries.angelic.mobrewindiceandfire.world;

import java.util.BitSet;
import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** A cavern of four or five joined balls lined with the element's stone and ore, its floor strewn with treasure. */
final class DragonDen {

    private static final int REACH = 50, DEPTH = 26;
    /** Chests face north, east or south. */
    static final int[] FACING = { 2, 5, 3 };

    private DragonDen() {}

    static Canvas draw(World w, Canvas.Ground ground, Random r, int x, int y, int z, Element type) {
        boolean male = r.nextBoolean();
        int age = 75 + r.nextInt(50), radius = (int) (age * .2F) + r.nextInt(4);
        Canvas c = new Canvas(w, ground, r, x, y, z, REACH, DEPTH, DEPTH);
        Terrain look = new Terrain(type);
        Shape shell = new Shape(), hollow = new Shape();
        shell.ball(0, 0, radius, radius / 2);
        hollow.rough(r, 0, 0, radius - 2);
        int lobes = 3 + r.nextInt(2);
        int[][] balls = new int[lobes + 1][];
        balls[0] = new int[] { 0, 0, radius };
        for (int i = 1; i <= lobes; i++) {
            int side = r.nextInt(3), size = 2 * (int) (radius / 3F) + r.nextInt(8);
            int a = side == 1 ? radius - 2 : 0, b = side == 0 ? 2 - radius : side == 2 ? radius - 2 : 0;
            shell.ball(a, b, size, size);
            hollow.rough(r, a, b, size - 2);
            balls[i] = new int[] { a, b, size };
        }
        shell.each(
            (i, j, k) -> { if (!hollow.has(i, j, k)) c.set(x + i, y + j, z + k, look.lining(r, Config.denOreRatio)); });
        hollow.each((i, j, k) -> c.set(x + i, y + j, z + k, Blocks.air));
        for (int[] ball : balls) for (int i = 0, n = 15 + r.nextInt(10); i < n; i++) stalactite(
            c,
            look,
            x + ball[0] + r.nextInt(ball[2]) - ball[2] / 2,
            y + ball[2] / 2 - 1,
            z + ball[1] + r.nextInt(ball[2]) - ball[2] / 2,
            (type == Element.LIGHTNING ? 6 : 3) + r.nextInt(3));
        String loot = type.name + "_dragon_" + (male ? "male" : "female") + "_cave";
        hollow.each((i, j, k) -> {
            int a = x + i, b = y + j, d = z + k;
            if (j >= 0 || !c.air(a, b, d) || !look.floor(c.get(a, b - 1, d))) return;
            int roll = r.nextInt(99) + 1;
            if (roll < 60) {
                if (r.nextInt(Config.denGold * (male ? 1 : 2)) == 0 && look.pile != null)
                    c.set(a, b, d, look.pile, r.nextInt(7));
            } else if (roll == 61) c.chest(a, b, d, FACING[r.nextInt(3)], loot);
        });
        int floor = y;
        while (floor > 2 && c.air(x, floor - 1, z)) floor--;
        int color = r.nextInt(4);
        c.spawn(x + .5, floor, z + .5, (world, a, b, d) -> {
            EntityIafDragon dragon = type.create(world);
            dragon.setLocationAndAngles(a + .5, b, d + .5, world.rand.nextFloat() * 360, 0);
            dragon.nest(male, color, age, true);
            world.spawnEntityInWorld(dragon);
        });
        return c;
    }

    private static void stalactite(Canvas c, Terrain look, int x, int y, int z, int length) {
        for (int i = 0; i < length; i++) {
            c.set(x, y - i, z, look.stone);
            if (i >= length / 2) continue;
            c.set(x - 1, y - i, z, look.stone);
            c.set(x + 1, y - i, z, look.stone);
            c.set(x, y - i, z - 1, look.stone);
            c.set(x, y - i, z + 1, look.stone);
        }
    }

    private interface Visit {

        void at(int x, int y, int z);
    }

    /** A set of positions around the center. */
    private static final class Shape {

        private static final int SIDE = 2 * REACH + 1, TALL = 2 * DEPTH + 1;
        private final BitSet cells = new BitSet(SIDE * SIDE * TALL);

        private void add(int x, int y, int z) {
            if (Math.abs(x) <= REACH && Math.abs(z) <= REACH && Math.abs(y) <= DEPTH)
                cells.set(((y + DEPTH) * SIDE + z + REACH) * SIDE + x + REACH);
        }

        boolean has(int x, int y, int z) {
            return cells.get(((y + DEPTH) * SIDE + z + REACH) * SIDE + x + REACH);
        }

        /** Bottom layer first. */
        void each(Visit visit) {
            for (int i = cells.nextSetBit(0); i >= 0; i = cells.nextSetBit(i + 1))
                visit.at(i % SIDE - REACH, i / SIDE / SIDE - DEPTH, i / SIDE % SIDE - REACH);
        }

        void ball(int x, int z, int radius, int cut) {
            for (int j = -cut; j <= cut; j++)
                for (int i = -radius; i <= radius; i++) for (int k = -radius; k <= radius; k++)
                    if (i * i + j * j + k * k <= radius * radius) add(x + i, j, z + k);
        }

        /** Ragged between three quarters of the radius and all of it, cut flat at half of it. */
        void rough(Random r, int x, int z, int radius) {
            int inner = (int) (radius * .75), most = radius * radius;
            float least = (float) inner / radius;
            for (int j = -radius / 2; j <= radius / 2; j++)
                for (int i = -radius; i <= radius; i++) for (int k = -radius; k <= radius; k++) {
                    int d = i * i + j * j + k * k;
                    if (d <= inner * inner || d <= most * Math.max(r.nextFloat(), least)) add(x + i, j, z + k);
                }
        }
    }
}
