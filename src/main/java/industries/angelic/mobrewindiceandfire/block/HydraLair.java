package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;

import cpw.mods.fml.common.IWorldGenerator;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityHydra;

public final class HydraLair implements IWorldGenerator {

    @Override
    public void generate(Random random, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (!(Content.structures && Content.hydras)) return;
        if (Config.hydraChance == 0 || w.provider.dimensionId != 0
            || !w.getWorldInfo()
                .isMapFeaturesEnabled()
            || random.nextInt(Config.hydraChance) != 0) return;
        int x = cx * 16 + 8, z = cz * 16 + 8;
        if (OceanEncounter.nearSpawn(w, x, z)) return;
        int y = w.getTopSolidOrLiquidBlock(x, z);
        if (Habitat.swamp(Habitat.surface(w, x, y, z))) place(w, random, x, y, z);
    }

    // Keep the mound inside one chunk. Check the whole footprint before changing any block.
    public static boolean place(World w, Random random, int x, int y, int z) {
        if (!(Content.structures && Content.hydras)) return false;
        if (w.isRemote || y < 3
            || y + 6 >= Habitat.ceiling(w)
            || !Habitat.soil(w.getBlock(x, y - 1, z))
            || !Habitat.marshPlant(w.getBlock(x, y, z))) return false;
        for (int i = -7; i <= 7; i++) for (int j = -7; j <= 7; j++) {
            if (i * i + j * j > 49) continue;
            int a = x + i, b = z + j;
            Block base = w.getBlock(a, y - 2, b);
            if (!Habitat.soil(base) && !Habitat.rock(base) && base != Blocks.clay) return false;
            for (int h = -1; h <= 6; h++) {
                Block block = w.getBlock(a, y + h, b);
                if (block.hasTileEntity(w.getBlockMetadata(a, y + h, b))) return false;
                if ((h <= 0 && (Habitat.soil(block) || block == Blocks.water || block == Blocks.flowing_water))
                    || Habitat.marshPlant(block)) continue;
                return false;
            }
        }
        for (int i = -7; i <= 7; i++) for (int j = -7; j <= 7; j++) {
            int radius = i * i + j * j;
            if (radius > 49) continue;
            int a = x + i, b = z + j;
            boolean entrance = j > 0 && Math.abs(i) <= 2;
            int roof = (int) Math.sqrt(49 - radius) * 4 / 5 + (random.nextInt(4) == 0 ? 1 : 0);
            w.setBlock(a, y - 1, b, radius < 23 && random.nextInt(4) == 0 ? Blocks.stone : Blocks.grass, 0, 2);
            for (int h = 0; h <= roof; h++) {
                Block block;
                if (entrance && h < 4 || radius < 25 && h < 4) block = Blocks.air;
                else if (h == roof) block = Blocks.grass;
                else if (h == roof - 1) block = Blocks.dirt;
                else block = random.nextInt(6) == 0 ? Blocks.mossy_cobblestone : Blocks.stone;
                w.setBlock(a, y + h, b, block, 0, 2);
            }
            if (radius >= 13 && radius < 23 && !entrance && random.nextInt(4) == 0)
                w.setBlock(a, y, b, random.nextBoolean() ? Blocks.brown_mushroom : Blocks.leaves, 4, 2);
        }
        w.setBlock(x - 3, y, z - 2, Blocks.skull, 1, 2);
        w.setBlock(x + 3, y, z - 2, Blocks.chest, 3, 2);
        if (w.getTileEntity(x + 3, y, z - 2) instanceof TileEntityChest chest) {
            Item[] loot = { Items.bone, Items.gold_nugget, Items.book, Items.iron_ingot, CommonProxy.manuscript,
                Items.gold_ingot, Items.experience_bottle };
            for (int slot = 0; slot < 5; slot++) {
                int roll = random.nextInt(75);
                Item item = roll == 0 ? Items.diamond : roll < 3 ? Items.emerald : loot[random.nextInt(loot.length)];
                chest.setInventorySlotContents(
                    slot * 5 + random.nextInt(5),
                    new ItemStack(item, roll < 3 ? 1 : 1 + random.nextInt(3)));
            }
        }
        EntityHydra hydra = new EntityHydra(w);
        hydra.setLocationAndAngles(x + .5, y, z + .5, 0, 0);
        hydra.onSpawnWithEgg(null);
        hydra.setHomeArea(x, y, z, 15);
        return w.spawnEntityInWorld(hydra);
    }
}
