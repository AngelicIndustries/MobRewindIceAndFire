package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;

import cpw.mods.fml.common.IWorldGenerator;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;

/**
 * The original's winding dirt roads with a pixie and its house every few blocks. A village is wider than what one chunk
 * may touch, so each chunk works out the villages around it and draws its own part of them.
 */
public final class PixieVillage implements IWorldGenerator {

    private static final int REACH = 9;

    @Override
    public void generate(Random random, int cx, int cz, World w, IChunkProvider gen, IChunkProvider provider) {
        if (!Content.pixieVillages || Config.villageChance == 0
            || w.provider.dimensionId != 0
            || !w.getWorldInfo()
                .isMapFeaturesEnabled())
            return;
        int left = cx * 16 + 8, top = cz * 16 + 8;
        for (int i = cx - REACH; i <= cx + REACH; i++) for (int k = cz - REACH; k <= cz + REACH; k++) {
            Random rand = new Random(w.getSeed() ^ i * 341873128712L ^ k * 132897987541L ^ 0x71781E);
            if (rand.nextInt(Config.villageChance) != 0) continue;
            int x = i * 16 + 8, z = k * 16 + 8;
            if (OceanEncounter.nearSpawn(w, x, z)
                || !Habitat.pixies(Habitat.surface(w, x, w.provider.getAverageGroundLevel(), z))) continue;
            build(w, x, z, rand, left, top, left + 15, top + 15);
        }
    }

    /** Draws what lies between the corners. */
    public static void build(World w, int x, int z, Random rand, int minX, int minZ, int maxX, int maxZ) {
        for (int roads = Config.villageSize + rand.nextInt(5); roads > 0; roads--) {
            int length = 10 + rand.nextInt(15), way = rand.nextInt(3), dx = way == 1 ? -1 : 0, dz = 1 - way;
            for (int i = 0; i < length; i++) {
                int a = x + dx * i, c = z + dz * i, side = rand.nextInt(8) != 0 ? 0 : rand.nextBoolean() ? 1 : -1;
                int look = side == 0 ? 0 : rand.nextInt(5), color = side == 0 ? 0 : rand.nextInt(5);
                if (a < minX || a > maxX || c < minZ || c > maxZ) continue;
                int y = pave(w, a, c);
                if (y > 0 && side != 0) settle(w, a, y, c, dz * side, dx * side, look, color);
            }
            int on = rand.nextInt(length);
            x += dx * on;
            z += dz * on;
        }
    }

    /** Turns the ground into road and tells its height, or 0 where there is none to turn. */
    private static int pave(World w, int x, int z) {
        int y = w.getTopSolidOrLiquidBlock(x, z) - 1;
        // Trees grow before this does.
        while (y > 1 && (w.getBlock(x, y, z)
            .isWood(w, x, y, z)
            || w.getBlock(x, y, z)
                .isLeaves(w, x, y, z)
            || w.getBlock(x, y, z) == Blocks.brown_mushroom_block
            || w.getBlock(x, y, z) == Blocks.red_mushroom_block
            || w.isAirBlock(x, y, z))) y--;
        // Over water it is a boardwalk.
        while (y > 1 && w.getBlock(x, y + 1, z)
            .getMaterial() == Material.water) y++;
        if (y <= 1 || y + 3 >= Habitat.ceiling(w)) return 0;
        Block ground = w.getBlock(x, y, z);
        if (w.getBlock(x, y + 1, z)
            .getMaterial()
            .isLiquid()) return 0;
        if (ground.getMaterial() == Material.water) w.setBlock(x, y, z, Blocks.planks, 1, 2);
        else if (Habitat.soil(ground) || Habitat.rock(ground) || ground == Blocks.sand || ground == Blocks.gravel) {
            Block path = (Block) Block.blockRegistry.getObject("etfuturum:grass_path");
            boolean trunk = w.getBlock(x, y + 1, z)
                .isWood(w, x, y + 1, z);
            w.setBlock(x, y, z, path == Blocks.air || trunk ? Blocks.gravel : path, 0, 2);
            if (!trunk && w.getBlock(x, y + 1, z)
                .getMaterial()
                .isReplaceable()
                || w.getBlock(x, y + 1, z)
                    .getMaterial() == Material.plants)
                w.setBlock(x, y + 1, z, Blocks.air, 0, 2);
        } else return 0;
        return y;
    }

    private static void settle(World w, int x, int y, int z, int dx, int dz, int look, int color) {
        int a = x + dx, c = z + dz;
        if (w.getTileEntity(a, y + 1, c) != null || w.getBlock(a, y + 1, c) == Blocks.bedrock) return;
        // Its door is on the road.
        PixieHomes.build(w, a, y + 1, c, look, dz < 0 ? 0 : dx > 0 ? 1 : dz > 0 ? 2 : 3);
        if (!w.getBlock(a, y, c)
            .isOpaqueCube()) for (int down = 0; down < 2; down++) w.setBlock(a, y - down, c, Blocks.dirt, 1, 2);
        EntityPixie pixie = new EntityPixie(w);
        pixie.setLocationAndAngles(x + .5, y + 2, z + .5, 0, 0);
        pixie.setVariant(color);
        w.spawnEntityInWorld(pixie);
    }
}
