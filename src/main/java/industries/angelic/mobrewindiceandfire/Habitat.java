package industries.angelic.mobrewindiceandfire;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import cpw.mods.fml.common.Loader;
import industries.angelic.biomic.api.BiomicBiomeApi;
import industries.angelic.biomic.world.TallWorlds;

public final class Habitat {

    private static final boolean BIOMIC = Loader.isModLoaded("biomic")
        && Habitat.class.getResource("/industries/angelic/biomic/api/BiomicBiomeApi.class") != null;
    private static final boolean TALL = BIOMIC
        && Habitat.class.getResource("/industries/angelic/biomic/world/TallWorlds.class") != null;

    private Habitat() {}

    public static int ceiling(World world) {
        return Math.min(world.getHeight(), world.getActualHeight());
    }

    // Only tall Origen shifts sea level. Hohenangst also extends ordinary worlds.
    public static int terrainShift(World world) {
        return Content.biomic && TALL ? Biomic.shift(world) : 0;
    }

    public static BiomeGenBase surface(World world, int x, int y, int z) {
        return Content.biomic && BIOMIC && y > 0 && y <= ceiling(world) ? Biomic.at(world, x, y - 1, z)
            : world.getBiomeGenForCoords(x, z);
    }

    private static final class Biomic {

        static int shift(World w) {
            return -TallWorlds.climateY(w, 0);
        }

        static BiomeGenBase at(World w, int x, int y, int z) {
            return BiomicBiomeApi.getBiome(w, x, y, z);
        }
    }

    // Biomic registers its surface types with Forge. Salt Marsh has no reliable dictionary entry.
    public static boolean swamp(BiomeGenBase b) {
        return Content.saltyMod && b.getClass()
            .getName()
            .equals("darkbum.saltymod.world.biome.BiomeGenSaltMarsh") || BiomeDictionary.isBiomeOfType(b, Type.SWAMP);
    }

    public static boolean darkForest(BiomeGenBase biome) {
        return biome == BiomeGenBase.roofedForest || biome.biomeID == BiomeGenBase.roofedForest.biomeID + 128
            || Content.biomic && BIOMIC
                && BiomeDictionary.isBiomeOfType(biome, Type.FOREST)
                && BiomeDictionary.isBiomeOfType(biome, Type.DENSE)
                && BiomeDictionary.isBiomeOfType(biome, Type.SPOOKY);
    }

    /** Dark and magic forests, and dense ones that are neither hot, cold, wet, dry nor hilly. */
    public static boolean pixies(BiomeGenBase biome) {
        if (darkForest(biome) || BiomeDictionary.isBiomeOfType(biome, Type.MAGICAL)) return true;
        if (!BiomeDictionary.isBiomeOfType(biome, Type.FOREST) || !BiomeDictionary.isBiomeOfType(biome, Type.DENSE))
            return false;
        for (Type wrong : new Type[] { Type.MOUNTAIN, Type.HILLS, Type.WET, Type.HOT, Type.COLD, Type.DRY,
            Type.CONIFEROUS }) if (BiomeDictionary.isBiomeOfType(biome, wrong)) return false;
        return true;
    }

    /** Where hippogryphs live. */
    public static boolean hills(BiomeGenBase biome) {
        return BiomeDictionary.isBiomeOfType(biome, Type.MOUNTAIN) || BiomeDictionary.isBiomeOfType(biome, Type.HILLS)
            || BiomeDictionary.isBiomeOfType(biome, Type.MESA);
    }

    public static boolean badlands(Block b) {
        return b == Blocks.sand || b == Blocks.hardened_clay || b == Blocks.stained_hardened_clay;
    }

    // Allowlisted natural terrain only. A material check alone also matches player builds.
    public static boolean turf(Block b) {
        if (b == Blocks.grass) return true;
        String name = Block.blockRegistry.getNameForObject(b);
        return Content.biomic && "biomic:chalk_grass".equals(name) || "etfuturum:moss_block".equals(name)
            || Content.saltyMod && "saltymod:salt_grass".equals(name);
    }

    public static boolean soil(Block b) {
        if (b == Blocks.dirt || turf(b)) return true;
        String name = Block.blockRegistry.getNameForObject(b);
        return "etfuturum:mud".equals(name) || "etfuturum:coarse_dirt".equals(name)
            || Content.biomic && "biomic:rooted_dirt".equals(name)
            || Content.saltyMod && "saltymod:salt_dirt_lite".equals(name)
            || Content.saltyMod && "saltymod:salt_dirt".equals(name);
    }

    public static boolean rock(Block b) {
        if (b == Blocks.stone || b instanceof Materials.Ore) return true;
        String name = Block.blockRegistry.getNameForObject(b);
        return "etfuturum:deepslate".equals(name) || "etfuturum:tuff".equals(name)
            || Content.biomic && "biomic:chalk".equals(name);
    }

    public static boolean marshPlant(Block b) {
        if (b == Blocks.air || b == Blocks.tallgrass
            || b == Blocks.waterlily
            || b == Blocks.red_mushroom
            || b == Blocks.brown_mushroom
            || b == Blocks.reeds) return true;
        String name = Block.blockRegistry.getNameForObject(b);
        return Content.saltyMod && "saltymod:marsh_grass".equals(name)
            || Content.saltyMod && "saltymod:marsh_reeds".equals(name)
            || Content.saltyMod && "saltymod:marsh_reeds_b".equals(name)
            || Content.saltyMod && "saltymod:marsh_reeds_t".equals(name)
            || Content.saltyMod && "saltymod:saltworts".equals(name)
            || Content.biomic && "biomic:seagrass".equals(name);
    }
}
