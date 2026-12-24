package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.BiomeDictionary;

import cpw.mods.fml.common.IWorldGenerator;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntitySeaSerpent;

public final class OceanEncounter implements IWorldGenerator {

    public static boolean nearSpawn(World w, int x, int z) {
        ChunkCoordinates spawn = w.getSpawnPoint();
        double dx = x - spawn.posX, dz = z - spawn.posZ;
        return dx * dx + dz * dz < (double) Config.dangerDistance * Config.dangerDistance;
    }

    @Override
    public void generate(Random rng, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (!(Content.naturalSpawns && Content.serpents)) return;
        if (Config.serpentChance == 0 || w.provider.dimensionId != 0 || rng.nextInt(Config.serpentChance) != 0) return;
        int x = cx * 16 + 8, z = cz * 16 + 8;
        if (nearSpawn(w, x, z)) return;
        int floor = w.getTopSolidOrLiquidBlock(x, z);
        if (!BiomeDictionary.isBiomeOfType(Habitat.surface(w, x, floor + 1, z), BiomeDictionary.Type.OCEAN)) return;
        int y = floor + rng.nextInt(30);
        if (floor < 1 || y >= Habitat.ceiling(w)
            || w.getBlock(x, y, z)
                .getMaterial() != Material.water)
            return;
        EntitySeaSerpent mob = new EntitySeaSerpent(w);
        mob.randomize(rng, 15);
        if (y + mob.height >= Habitat.ceiling(w)) return;
        int r = (int) Math.ceil(mob.width * .5);
        for (int i = -r; i <= r; i++)
            for (int j = -r; j <= r; j++) for (int h = 0; h <= mob.height; h++) if (w.getBlock(x + i, y + h, z + j)
                .getMaterial() != Material.water) return;
        mob.setLocationAndAngles(x + .5, y, z + .5, rng.nextFloat() * 360, 0);
        w.spawnEntityInWorld(mob);
    }
}
