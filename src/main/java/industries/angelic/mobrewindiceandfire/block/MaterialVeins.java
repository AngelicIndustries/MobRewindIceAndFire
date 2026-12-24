package industries.angelic.mobrewindiceandfire.block;

import static net.minecraftforge.common.BiomeDictionary.Type;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.BiomeDictionary;

import cpw.mods.fml.common.IWorldGenerator;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.Materials;

/** Silver, copper and sapphire ore, and patches of lilies. */
public final class MaterialVeins implements IWorldGenerator {

    @Override
    public void generate(Random r, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (w.provider.dimensionId != 0) return;
        int x = cx * 16 + 8, z = cz * 16 + 8;
        ore(w, r, x, z, Materials.silverOre, Config.silverVeins, 4, 0);
        ore(w, r, x, z, Materials.copperOre, Config.copperVeins, 10, 0);
        BiomeGenBase biome = Habitat.surface(w, x + 8, w.getTopSolidOrLiquidBlock(x + 8, z + 8), z + 8);
        if (snowy(biome)) ore(w, r, x, z, Materials.sapphireOre, Config.sapphireVeins, 4, .5F);
        if (Config.lilyChance == 0) return;
        for (int i = 0; i < 3; i++) {
            if (r.nextInt(Config.lilyChance) != 0 || !Content.active(Lily.LILIES[i])) continue;
            int a = x + r.nextInt(16), c = z + r.nextInt(16);
            int y = w.getTopSolidOrLiquidBlock(a, c);
            BiomeGenBase b = Habitat.surface(w, a, y, c);
            boolean home = switch (i) {
                case 0 -> is(b, Type.HOT) && !is(b, Type.NETHER);
                case 1 -> snowy(b);
                default -> is(b, Type.SAVANNA);
            };
            if (home) Lily.LILIES[i].patch(w, r, a, y, c);
        }
    }

    private static boolean is(BiomeGenBase b, Type type) {
        return BiomeDictionary.isBiomeOfType(b, type);
    }

    private static boolean snowy(BiomeGenBase b) {
        return is(b, Type.SNOWY) && !is(b, Type.WET) && !is(b, Type.WATER);
    }

    // Most common at 48, none above 112, as in the original.
    private static void ore(World w, Random r, int x, int z, Block ore, int veins, int size, float hidden) {
        if (!Content.active(ore)) return;
        int shift = Habitat.terrainShift(w);
        for (int i = 0; i < veins; i++) vein(
            w,
            r,
            x + r.nextInt(16),
            shift - 16 + r.nextInt(65) + r.nextInt(65),
            z + r.nextInt(16),
            ore,
            size,
            hidden);
    }

    /** A vanilla vein. Blocks that would show in a cave are left out with the given chance. */
    public static void vein(World w, Random r, int x, int y, int z, Block ore, int size, float hidden) {
        float angle = r.nextFloat() * (float) Math.PI;
        double dx = MathHelper.sin(angle) * size / 8, dz = MathHelper.cos(angle) * size / 8;
        double y0 = y + r.nextInt(3) - 2, y1 = y + r.nextInt(3) - 2;
        for (int i = 0; i < size; i++) {
            double f = i / (double) size;
            double px = x + dx * (1 - 2 * f), py = y0 + (y1 - y0) * f, pz = z + dz * (1 - 2 * f);
            double radius = ((MathHelper.sin((float) (Math.PI * f)) + 1) * r.nextDouble() * size / 16 + 1) / 2;
            int bottom = Math.max(1, MathHelper.floor_double(py - radius));
            for (int a = MathHelper.floor_double(px - radius); a <= px + radius; a++)
                for (int b = bottom; b <= py + radius; b++)
                    for (int c = MathHelper.floor_double(pz - radius); c <= pz + radius; c++) {
                        double u = a + .5 - px, v = b + .5 - py, t = c + .5 - pz;
                        if (u * u + v * v + t * t >= radius * radius) continue;
                        Block rock = w.getBlock(a, b, c);
                        if (!Habitat.rock(rock) || rock instanceof Materials.Ore) continue;
                        if (hidden > 0 && r.nextFloat() < hidden && exposed(w, a, b, c)) continue;
                        w.setBlock(a, b, c, ore, 0, 2);
                    }
        }
    }

    private static boolean exposed(World w, int x, int y, int z) {
        return w.isAirBlock(x, y + 1, z) || w.isAirBlock(x, y - 1, z)
            || w.isAirBlock(x + 1, y, z)
            || w.isAirBlock(x - 1, y, z)
            || w.isAirBlock(x, y, z + 1)
            || w.isAirBlock(x, y, z - 1);
    }
}
