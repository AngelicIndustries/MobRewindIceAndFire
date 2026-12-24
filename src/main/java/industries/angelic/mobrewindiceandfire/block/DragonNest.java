package industries.angelic.mobrewindiceandfire.block;

import static net.minecraftforge.common.BiomeDictionary.Type.*;
import static net.minecraftforge.common.BiomeDictionary.isBiomeOfType;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityDragonRemains;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.world.Structures;

public final class DragonNest implements IWorldGenerator {

    static final Block[] stone = new Block[3];

    public static void register() {
        for (Element e : Element.values()) stone[e.ordinal()] = DragonBlocks.get(e, DragonBlocks.Kind.STONE);
        GameRegistry.registerWorldGenerator(new DragonNest(), 21);
        Structures.register();
    }

    /** Leaves the bones of a dragon lying about. */
    @Override
    public void generate(Random r, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (!Content.dragonSkeletons || Config.skeletonChance == 0
            || w.provider.dimensionId != 0
            || !w.getWorldInfo()
                .isMapFeaturesEnabled()
            || r.nextInt(Config.skeletonChance + 1) != 0) return;
        int x = cx * 16 + 8 + r.nextInt(16), z = cz * 16 + 8 + r.nextInt(16);
        int y = w.getTopSolidOrLiquidBlock(x, z);
        Element type = remains(Habitat.surface(w, x, y, z));
        if (type == null || !Content.dragon(type)
            || y < 2
            || !w.getBlock(x, y - 1, z)
                .isOpaqueCube())
            return;
        EntityDragonRemains.bones(w, r, type, x + .5, y, z + .5);
    }

    private static Element remains(BiomeGenBase b) {
        if (isBiomeOfType(b, HOT) && isBiomeOfType(b, DRY) && isBiomeOfType(b, SANDY) && !isBiomeOfType(b, MESA))
            return Element.FIRE;
        if (isBiomeOfType(b, SNOWY) && !isBiomeOfType(b, WET)) return Element.ICE;
        return isBiomeOfType(b, SAVANNA) ? Element.LIGHTNING : null;
    }

    public static boolean den(World w, Random r, int x, int y, int z, Element type) {
        return Content.dragonDens && Content.dragon(type)
            && y >= 5
            && Structures.place(w, r, Structures.Kind.DEN, type, x, y, z);
    }

    public static boolean roost(World w, Random r, int x, int y, int z, Element type) {
        return Content.dragonRoosts && Content.dragon(type)
            && y >= 3
            && Structures.place(w, r, Structures.Kind.ROOST, type, x, y, z);
    }
}
