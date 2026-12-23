package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.BiomeDictionary;

import cpw.mods.fml.common.IWorldGenerator;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmexEgg;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

public final class MyrmexNest implements IWorldGenerator {

    @Override
    public void generate(Random random, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (!(Content.structures && Content.myrmex)) return;
        if (Config.hiveChance == 0 || w.provider.dimensionId != 0
            || !w.getWorldInfo()
                .isMapFeaturesEnabled()
            || random.nextInt(Config.hiveChance) != 0) return;
        int x = cx * 16 + 8, z = cz * 16 + 8;
        int top = w.getTopSolidOrLiquidBlock(x + 5, z + 5);
        if (top < 14 || top + 3 >= Habitat.ceiling(w)) return;
        var biome = Habitat.surface(w, x + 5, top, z + 5);
        boolean jungle = BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.JUNGLE);
        if (!jungle && !BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SANDY)) return;
        Block ground = w.getBlock(x + 5, top - 1, z + 5);
        if (jungle ? !Habitat.turf(ground) : ground != Blocks.sand) return;
        place(w, random, x, top - 10, z, jungle);
    }

    private static final int OUTSIDE = 0, WALL = 1, AIR = 2;

    private static int index(int i, int h, int j) {
        return ((h + 1) * 15 + i + 7) * 15 + j + 7;
    }

    private static void tunnel(byte[] plan, int i, int h, int j, int height) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = -1; y <= height; y++) {
            int at = index(i + dx, h + y, j + dz);
            if (dx == 0 && dz == 0 && y >= 0 && y < height) plan[at] = AIR;
            else if (plan[at] == OUTSIDE) plan[at] = WALL;
        }
    }

    private static boolean natural(Block b) {
        return Habitat.rock(b) || Habitat.soil(b)
            || b == Blocks.sand
            || b == Blocks.sandstone
            || b == Blocks.gravel
            || b == Blocks.clay;
    }

    public static boolean place(World w, Random rng, int x, int y, int z, boolean jungle) {
        if (!(Content.structures && Content.myrmex)) return false;
        return build(w, rng, x, y, z, jungle, null);
    }

    public static boolean settle(EntityMyrmex queen) {
        if (!(Content.structures && Content.myrmex)) return false;
        World w = queen.worldObj;
        if (w.isRemote || w.provider.dimensionId != 0
            || !Config.royalNests
            || !w.getGameRules()
                .getGameRuleBooleanValue("mobGriefing")
            || queen.caste != EntityMyrmex.Caste.QUEEN
            || queen.hive() != null) return false;
        int x = net.minecraft.util.MathHelper.floor_double(queen.posX),
            y = net.minecraft.util.MathHelper.floor_double(queen.posY) - 10,
            z = net.minecraft.util.MathHelper.floor_double(queen.posZ);
        if (!w.checkChunksExist(x - 7, y - 1, z - 7, x + 7, y + 13, z + 7)) return false;
        MyrmexHives settlements = MyrmexHives.get(w);
        if (settlements.nearest(x, y, z, true, 45) != null || settlements.nearest(x, y, z, false, 45) != null)
            return false;
        Block ground = w.getBlock(x, y + 9, z);
        if (!Habitat.turf(ground) && ground != Blocks.sand) return false;
        return build(w, queen.getRNG(), x, y, z, queen.jungle(), queen);
    }

    private static boolean build(World w, Random rng, int x, int y, int z, boolean jungle, EntityMyrmex founder) {
        if (w.isRemote || y < 2 || y + 13 >= Habitat.ceiling(w)) return false;
        byte[] plan = new byte[15 * 15 * 16];
        // Queen chamber, nursery, food room and a walkable staircase to the surface.
        for (int i = -6; i <= 6; i++) for (int j = -6; j <= 5; j++) {
            int r = i * i + (j + 1) * (j + 1);
            if (r <= 12) tunnel(plan, i, 0, j, r < 7 ? 5 : 4);
            else if ((Math.abs(i) >= 4 && j >= -5 && j <= -2) || j == -2
                || j == -3
                || (i == -5 || i == -6) && j >= -2
                || i >= -5 && i <= -2 && j == 0) tunnel(plan, i, 0, j, 3);
        }
        for (int i = -5; i <= 5; i++) for (int j = 4; j <= 6; j++) tunnel(plan, i, i + 5, j, 3);
        int color = jungle ? 1 : 0;
        for (int pass = 0; pass < 2; pass++)
            for (int h = -1; h <= 13; h++) for (int i = -7; i <= 7; i++) for (int j = -7; j <= 7; j++) {
                int cell = plan[index(i, h, j)];
                if (cell == OUTSIDE) continue;
                int a = x + i, b = y + h, c = z + j;
                if (pass == 0) {
                    Block block = w.getBlock(a, b, c);
                    if (block == Blocks.air || block == Blocks.tallgrass) {
                        if (h < 8) return false;
                    } else if (!natural(block) || w.getTileEntity(a, b, c) != null) return false;
                } else {
                    Block block = cell == AIR || h >= 10 ? Blocks.air : MyrmexItems.shell[color];
                    if (cell == WALL && h >= 3 && h <= 5 && plan[index(i, h - 1, j)] == AIR && rng.nextInt(4) == 0)
                        block = MyrmexItems.light[color];
                    w.setBlock(a, b, c, block, 0, 2);
                }
            }
        w.setBlock(x, y + 5, z, MyrmexItems.light[color], 0, 2);
        w.setBlock(x + 5, y, z - 4, Blocks.chest, 3, 2);
        if (founder == null && w.getTileEntity(x + 5, y, z - 4) instanceof TileEntityChest chest) {
            chest.setInventorySlotContents(1, new ItemStack(MyrmexItems.resin[color], 5 + rng.nextInt(8)));
            chest.setInventorySlotContents(9, new ItemStack(Items.bone, 6 + rng.nextInt(7)));
            chest.setInventorySlotContents(14, new ItemStack(jungle ? Items.melon : Items.porkchop, 4));
        }
        Hive hive = MyrmexHives.get(w)
            .found(x, y, z, jungle);
        if (founder != null) {
            founder.setPositionAndUpdate(x + .5, y, z - .5);
            founder.initialize(jungle, hive, 2);
            founder.getNavigator()
                .clearPathEntity();
        }
        // Keep the soldiers' wider hitboxes clear of the stair walls and chamber corners.
        int[][] residents = { { 4, 0, -1 }, { 0, -4, -2 }, { 0, -5, 1 }, { 0, 4, -2 }, { 0, -2, 0 }, { 1, 2, -1 },
            { 1, -5, -3 }, { 3, 5, 5 }, { 0, -5, -4 }, { 0, -4, -4 } };
        for (int k = founder == null ? 0 : 1; k < (founder == null ? residents.length : 4); k++) {
            int[] spawn = residents[k];
            EntityMyrmex m = EntityMyrmex.create(w, spawn[0]);
            m.setLocationAndAngles(
                x + spawn[1] + (k == 5 ? 1.0 : .5),
                y + (k == 7 ? 10 : 0),
                z + spawn[2] + .5,
                rng.nextInt(360),
                0);
            m.initialize(jungle, hive, k == 8 ? 0 : k == 9 ? 1 : 2);
            w.spawnEntityInWorld(m);
        }
        if (founder != null) return true;
        EntityMyrmexEgg egg = new EntityMyrmexEgg(w);
        egg.initialize(0, jungle, hive, null);
        egg.setLocationAndAngles(x - 5.5, y, z - 4.5, 0, 0);
        w.spawnEntityInWorld(egg);
        return true;
    }
}
