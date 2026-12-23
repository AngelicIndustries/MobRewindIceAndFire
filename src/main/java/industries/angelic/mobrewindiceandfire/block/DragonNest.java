package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.BiomeDictionary;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

public final class DragonNest implements IWorldGenerator {

    private static final Block[] stone = new Block[3];

    private static final class Rock extends Block {

        Rock(String name) {
            super(net.minecraft.block.material.Material.rock);
            setBlockName(CommonProxy.ID + "." + name);
            setBlockTextureName(CommonProxy.ID + ":" + name.replace("charred", "chared"));
            setHardness(1.5F);
            setResistance(10);
            setCreativeTab(CreativeTabs.tabBlock);
        }
    }

    public static void register() {
        int i = 0;
        for (String name : new String[] { "charred_stone", "frozen_stone", "crackled_stone" }) {
            Block block = new Rock(name);
            GameRegistry.registerBlock(block, name);
            Content.allowBlock(Content.dragon(Element.values()[i]), block);
            stone[i++] = block;
        }
        GameRegistry.registerWorldGenerator(new DragonNest(), 21);
    }

    @Override
    public void generate(Random r, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (!(Content.structures && Content.dragons)) return;
        if (w.provider.dimensionId != 0 || !w.getWorldInfo()
            .isMapFeaturesEnabled()) return;
        boolean den = Config.denChance > 0 && r.nextInt(Config.denChance) == 0;
        if (!den && (Config.roostChance == 0 || r.nextInt(Config.roostChance) != 0)) return;
        // Vanilla populates only after the east, south and southeast neighbors exist.
        int x = cx * 16 + 15, z = cz * 16 + 15;
        if (OceanEncounter.nearSpawn(w, x, z)
            || !w.checkChunksExist(x - 15, 0, z - 15, x + 15, Habitat.ceiling(w) - 1, z + 15)) return;
        int top = w.getTopSolidOrLiquidBlock(x, z);
        BiomeGenBase b = Habitat.surface(w, x, top, z);
        if (BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.OCEAN)
            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.RIVER)) return;
        Element type;
        if (BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.SNOWY)) type = Element.ICE;
        else if (BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.SAVANNA)
            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.JUNGLE)
            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.MESA)) type = Element.LIGHTNING;
        else type = Element.FIRE;
        int shift = Habitat.terrainShift(w);
        if (den && top >= 48 + shift) den(w, r, x, shift + 15 + r.nextInt(14), z, type);
        else if (!den) roost(w, r, x, top, z, type);
    }

    private static boolean rock(Block b) {
        return Habitat.rock(b) || b == Blocks.sandstone
            || b == Blocks.gravel
            || b == Blocks.dirt
            || b == Blocks.air
            || b == Blocks.coal_ore
            || b == Blocks.iron_ore
            || b == Blocks.redstone_ore
            || b == Blocks.gold_ore;
    }

    private static boolean ground(Block b) {
        return Habitat.soil(b) || b == Blocks.sand || Habitat.rock(b) || b == Blocks.snow;
    }

    public static boolean den(World w, Random r, int x, int y, int z, Element type) {
        if (!(Content.structures && Content.dragon(type))) return false;
        if (w.isRemote || y < 5
            || y + 15 >= Habitat.ceiling(w)
            || !w.checkChunksExist(x - 15, y - 1, z - 15, x + 15, y + 15, z + 15)) return false;
        Block shell = stone[type.ordinal()];
        // A sealed shell keeps adjacent aquifers out. Preserve ore in the shell.
        for (int pass = 0; pass < 2; pass++) for (int i = -15; i <= 15; i++) for (int j = -15; j <= 15; j++) {
            int d = i * i + j * j;
            if (d > 225) continue;
            int roof = (int) Math.sqrt(225 - d);
            int inside = d > 196 ? -1 : (int) Math.sqrt(196 - d);
            for (int h = -1; h <= roof; h++) {
                int a = x + i, b = y + h, c = z + j;
                Block existing = w.getBlock(a, b, c);
                if (pass == 0) {
                    if (!rock(existing) || w.getTileEntity(a, b, c) != null) return false;
                } else if (h >= 0 && h < inside) {
                    if (existing != Blocks.air) w.setBlock(a, b, c, Blocks.air, 0, 2);
                } else if (existing == Blocks.air || Habitat.rock(existing)
                    || existing == Blocks.dirt
                    || existing == Blocks.gravel) {
                        Block lining = r.nextInt(150) == 0 ? Blocks.gold_ore : shell;
                        w.setBlock(a, b, c, lining, 0, 2);
                    }
            }
        }
        treasure(w, r, x + 9, y, z + 2, true);
        treasure(w, r, x - 8, y, z - 5, true);
        return spawn(w, r, x, y, z, type, true);
    }

    public static boolean roost(World w, Random r, int x, int y, int z, Element type) {
        if (!(Content.structures && Content.dragon(type))) return false;
        if (w.isRemote || y < 3
            || y + 8 >= Habitat.ceiling(w)
            || !w.checkChunksExist(x - 8, y - 3, z - 8, x + 8, y + 8, z + 8)) return false;
        for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) {
            if (!ground(w.getBlock(x + i, y - 1, z + j))) return false;
            for (int h = 0; h < 6; h++) {
                Block b = w.getBlock(x + i, y + h, z + j);
                if (b != Blocks.air && b != Blocks.tallgrass && b != Blocks.snow_layer) return false;
            }
        }
        for (int i = -8; i <= 8; i++) for (int j = -8; j <= 8; j++) {
            int d = i * i + j * j;
            if (d > 64 - r.nextInt(17)) continue;
            int a = x + i, c = z + j, b = w.getTopSolidOrLiquidBlock(a, c);
            if (Math.abs(b - y) > 2 || !ground(w.getBlock(a, b - 1, c)) || w.getTileEntity(a, b - 1, c) != null)
                continue;
            Block top = w.getBlock(a, b, c);
            if (top != Blocks.air && top != Blocks.tallgrass && top != Blocks.snow_layer) continue;
            w.setBlock(a, b - 1, c, stone[type.ordinal()], 0, 2);
            if (d > 26 && r.nextInt(7) == 0)
                w.setBlock(a, b, c, r.nextInt(4) == 0 ? Blocks.gold_ore : stone[type.ordinal()], 0, 2);
        }
        int chestY = w.getTopSolidOrLiquidBlock(x + 5, z);
        if (Math.abs(chestY - y) < 3 && w.getBlock(x + 5, chestY - 1, z) == stone[type.ordinal()]
            && w.isAirBlock(x + 5, chestY, z)) treasure(w, r, x + 5, chestY, z, false);
        return spawn(w, r, x, y, z, type, false);
    }

    private static void treasure(World w, Random r, int x, int y, int z, boolean underground) {
        w.setBlock(x, y, z, Blocks.chest, 3, 2);
        if (w.getTileEntity(x, y, z) instanceof TileEntityChest chest) {
            chest.setInventorySlotContents(2, new ItemStack(Items.gold_ingot, 2 + r.nextInt(9)));
            chest.setInventorySlotContents(8, new ItemStack(Items.iron_ingot, 2 + r.nextInt(8)));
            chest.setInventorySlotContents(13, new ItemStack(CommonProxy.manuscript, 1 + r.nextInt(3)));
            if (underground) chest.setInventorySlotContents(21, new ItemStack(Items.diamond, 1 + r.nextInt(4)));
        }
    }

    private static boolean spawn(World w, Random r, int x, int y, int z, Element type, boolean den) {
        EntityIafDragon d = type.create(w);
        d.setLocationAndAngles(x + .5, y, z + .5, r.nextFloat() * 360, 0);
        d.nest(r, den);
        return w.spawnEntityInWorld(d);
    }
}
