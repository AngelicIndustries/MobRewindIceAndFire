package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;

/** The flowers that dragon mixtures are made of. */
public final class Lily extends BlockBush {

    /** Fire, Frost, Lightning, as in {@code Element}. */
    public static final Lily[] LILIES = new Lily[3];

    private Lily(String name) {
        super(Material.plants);
        setBlockBounds(.125F, 0, .125F, .875F, .8125F, .875F);
        setStepSound(soundTypeGrass);
        setBlockName(CommonProxy.ID + "." + name);
        setBlockTextureName(CommonProxy.ID + ":" + name);
    }

    public static void register() {
        String[] names = { "fire_lily", "frost_lily", "lightning_lily" };
        for (int i = 0; i < names.length; i++) {
            LILIES[i] = new Lily(names[i]);
            GameRegistry.registerBlock(LILIES[i], names[i]);
            Content.allowBlock(Content.lilies, LILIES[i]);
        }
    }

    @Override
    protected boolean canPlaceBlockOn(Block ground) {
        return super.canPlaceBlockOn(ground) || ground == Blocks.sand;
    }

    @Override
    public boolean isReplaceable(IBlockAccess w, int x, int y, int z) {
        return true;
    }

    void patch(World w, Random r, int x, int y, int z) {
        for (int i = 0; i < 8; i++) {
            int a = x + r.nextInt(8) - r.nextInt(8);
            int b = y + r.nextInt(4) - r.nextInt(4);
            int c = z + r.nextInt(8) - r.nextInt(8);
            // Snow has already fallen here. In the original it falls after the flowers.
            if ((w.isAirBlock(a, b, c) || w.getBlock(a, b, c) == Blocks.snow_layer) && canBlockStay(w, a, b, c))
                w.setBlock(a, b, c, this, 0, 2);
        }
    }
}
