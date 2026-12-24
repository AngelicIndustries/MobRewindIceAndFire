package industries.angelic.mobrewindiceandfire.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.entity.EntityHydra;

/** A hollow grass mound with four doorways, swamp oaks on top and bones and chests on its floor. */
final class HydraCave {

    private HydraCave() {}

    static Canvas draw(World w, Canvas.Ground ground, Random r, int x, int y, int z) {
        Canvas c = new Canvas(w, ground, r, x, y, z, 15, 10, 24);
        for (int i = -2; i <= 2; i += 4) for (int k = -2; k <= 2; k += 4) if (c.air(x + i, y - 3, z + k)) return null;
        int p = 8 + r.nextInt(2), q = 5 + r.nextInt(2), s = 8 + r.nextInt(2);
        double area = Canvas.square((p + q + s) * .333F + .5F);
        for (int j = -q; j <= q; j++) for (int i = -p; i <= p; i++) for (int k = -s; k <= s; k++) {
            if (i * i + j * j + k * k > area) continue;
            boolean door = i >= r.nextInt(2) - 2 && i <= 2 + r.nextInt(2)
                || k >= r.nextInt(2) - 2 && k <= 2 + r.nextInt(2);
            int a = x + i, b = y + j, d = z + k;
            if (!door && j > 0 || j > q - 1 - r.nextInt(2)) {
                c.set(a, b, d, Blocks.grass);
                if (c.get(a, b - 1, d) == Blocks.grass) c.set(a, b - 1, d, Blocks.dirt);
            } else if (j == 0) c.set(a, b, d, Blocks.grass);
            else if (j < 0 && !c.get(a, b, d)
                .isOpaqueCube()) c.set(a, b, d, Blocks.stone);
        }
        p = 6 + r.nextInt(2);
        q = 4 + r.nextInt(2);
        s = 6 + r.nextInt(2);
        area = Canvas.square((p + q + s) * .333F + .5F);
        for (int j = 1; j <= q; j++) for (int i = -p; i <= p; i++)
            for (int k = -s; k <= s; k++) if (i * i + j * j + k * k <= area) c.set(x + i, y + j, z + k, Blocks.air);
        for (int i = -9; i <= 9; i++) for (int k = -9; k <= 9; k++) {
            if (i * i + k * k > 81) continue;
            c.fell(x + i, y + 1, z + k);
            int top = y + 9;
            while (top > y && c.get(x + i, top, z + k) != Blocks.grass) top--;
            if (top == y) continue;
            if (r.nextInt(9) == 0) tree(c, r, x + i, top + 1, z + k);
            else if (r.nextInt(4) == 0 && c.air(x + i, top + 1, z + k))
                c.set(x + i, top + 1, z + k, Blocks.tallgrass, 1);
        }
        for (int i = -p; i <= p; i++)
            for (int k = -s; k <= s; k++) if (i * i + k * k <= area) litter(c, r, x + i, y + 1, z + k);
        c.spawn(x + .5, y + 1, z + .5, (world, a, b, d) -> {
            EntityHydra hydra = new EntityHydra(world);
            hydra.setLocationAndAngles(a + .5, b, d + .5, world.rand.nextFloat() * 360, 0);
            hydra.onSpawnWithEgg(null);
            hydra.setHomeArea(a, b, d, 15);
            world.spawnEntityInWorld(hydra);
        });
        return c;
    }

    private static void litter(Canvas c, Random r, int x, int y, int z) {
        boolean chest = r.nextInt(30) == 0, skull = r.nextInt(45) == 0, bush = r.nextInt(35) == 0,
            grass = r.nextInt(15) == 0, mushroom = r.nextInt(15) == 0;
        if (!c.air(x, y, z) || !c.air(x - 1, y, z) || !c.air(x + 1, y, z) || !c.air(x, y, z - 1) || !c.air(x, y, z + 1))
            return;
        if (chest) c.chest(x, y, z, DragonDen.FACING[r.nextInt(3)], "hydra_cave");
        else if (skull) {
            int rotation = r.nextInt(15);
            c.set(
                x,
                y,
                z,
                Blocks.skull,
                1,
                (w, a, b, d) -> {
                    if (w.getTileEntity(a, b, d) instanceof TileEntitySkull head) head.func_145903_a(rotation);
                });
        } else if (bush) {
            c.set(x, y, z, Blocks.leaves, 4);
            if (r.nextFloat() < .3F) c.set(x, y + 1, z, Blocks.leaves, 4);
            if (r.nextFloat() < .3F) c.set(x - 1, y, z, Blocks.leaves, 4);
            if (r.nextFloat() < .3F) c.set(x + 1, y, z, Blocks.leaves, 4);
            if (r.nextFloat() < .3F) c.set(x, y, z - 1, Blocks.leaves, 4);
            if (r.nextFloat() < .3F) c.set(x, y, z + 1, Blocks.leaves, 4);
        } else if (grass) c.set(x, y, z, Blocks.tallgrass, 1);
        else if (mushroom) c.set(x, y, z, r.nextBoolean() ? Blocks.brown_mushroom : Blocks.red_mushroom);
    }

    private static boolean open(Canvas c, int x, int y, int z) {
        Material m = c.get(x, y, z)
            .getMaterial();
        return m == Material.air || m == Material.leaves || m == Material.vine || m == Material.plants;
    }

    /** A swamp oak: a wide flat crown hung with vines. */
    private static void tree(Canvas c, Random r, int x, int y, int z) {
        int tall = 5 + r.nextInt(4);
        for (int j = 0; j <= tall; j++) for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++)
            if ((i == 0 && k == 0 || j >= tall - 1) && !open(c, x + i, y + j, z + k)) return;
        c.set(x, y - 1, z, Blocks.dirt);
        for (int j = tall - 3; j <= tall; j++) {
            int up = j - tall, wide = 2 - up / 2;
            for (int i = -wide; i <= wide; i++) for (int k = -wide; k <= wide; k++) {
                if (Math.abs(i) == wide && Math.abs(k) == wide && (up == 0 || r.nextInt(2) == 0)) continue;
                if (c.air(x + i, y + j, z + k)) c.set(x + i, y + j, z + k, Blocks.leaves);
            }
        }
        for (int j = 0; j < tall; j++) c.set(x, y + j, z, Blocks.log);
        // A vine bit names the side it clings to: south, west, north, east.
        int[] dx = { 0, -1, 0, 1 }, dz = { 1, 0, -1, 0 };
        for (int j = tall - 3; j <= tall; j++) for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) {
            if (!c.air(x + i, y + j, z + k)) continue;
            for (int side = 0; side < 4; side++) {
                Block leaf = c.get(x + i + dx[side], y + j, z + k + dz[side]);
                if (leaf != Blocks.leaves || r.nextInt(4) != 0) continue;
                for (int h = 0; h < 5 && c.air(x + i, y + j - h, z + k); h++)
                    c.set(x + i, y + j - h, z + k, Blocks.vine, 1 << side);
                break;
            }
        }
    }
}
