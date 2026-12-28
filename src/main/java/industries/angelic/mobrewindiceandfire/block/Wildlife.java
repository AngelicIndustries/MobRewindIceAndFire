package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.BiomeDictionary;

import cpw.mods.fml.common.IWorldGenerator;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.SpawnRules;
import industries.angelic.mobrewindiceandfire.entity.EntityHippocampus;
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianBird;

/** Herds and flocks that come with new land and stay there. */
public final class Wildlife implements IWorldGenerator {

    @Override
    public void generate(Random rng, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (!Content.naturalSpawns || w.provider.dimensionId != 0) return;
        boolean herd = Content.hippocampi && Config.hippocampusChance > 0
            && rng.nextInt(Config.hippocampusChance + 1) == 0;
        boolean flock = Content.birds && Config.stymphalianBirdChance > 0
            && rng.nextInt(Config.stymphalianBirdChance + 1) == 0;
        if (!herd && !flock) return;
        int x = cx * 16 + 16, z = cz * 16 + 16, floor = w.getTopSolidOrLiquidBlock(x, z);
        BiomeGenBase biome = Habitat.surface(w, x, floor + 1, z);
        if (herd && BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.OCEAN)) herd(w, rng, x, floor, z);
        if (flock && Habitat.swamp(biome) && !OceanEncounter.nearSpawn(w, x, z)) flock(w, rng, x, z);
    }

    private static void herd(World w, Random rng, int x, int floor, int z) {
        for (int i = rng.nextInt(5); i > 0; i--) {
            int a = x + rng.nextInt(10) - 5, b = floor + rng.nextInt(30), c = z + rng.nextInt(10) - 5;
            if (w.getBlock(a, b, c)
                .getMaterial() != Material.water) continue;
            put(new EntityHippocampus(w), rng, a + .5, b + .5, c + .5);
        }
    }

    public static void flock(World w, Random rng, int x, int z) {
        for (int i = 4 + rng.nextInt(4); i > 0; i--) {
            int a = x + rng.nextInt(10) - 5, c = z + rng.nextInt(10) - 5, b = w.getTopSolidOrLiquidBlock(a, c);
            if (w.getBlock(a, b - 1, c)
                .isOpaqueCube()
                && !w.isAnyLiquid(net.minecraft.util.AxisAlignedBB.getBoundingBox(a, b, c, a + 1, b + 1, c + 1)))
                put(new EntityStymphalianBird(w), rng, a + .5, b + 1.5, c + .5);
        }
    }

    private static void put(EntityLiving mob, Random rng, double x, double y, double z) {
        if (!SpawnRules.permitsPlacement(mob.getClass(), net.minecraft.util.MathHelper.floor_double(y))) return;
        mob.setLocationAndAngles(x, y, z, rng.nextFloat() * 360, 0);
        if (!mob.worldObj.getCollidingBoundingBoxes(mob, mob.boundingBox)
            .isEmpty()) return;
        mob.onSpawnWithEgg(null);
        mob.worldObj.spawnEntityInWorld(mob);
    }
}
