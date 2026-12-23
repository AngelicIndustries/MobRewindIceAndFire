package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.BiomeDictionary;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Habitat;

public final class Mausoleum extends Block implements IWorldGenerator {

    private static final int BRICK = 0, CRACKED = 1, CHISELED = 2, TILE = 3, PLANK = 4, LOCK = 5, MOSS = 6, STONE = 7;
    private static final int OPEN = 8;
    private static final String[] TEXTURES = { "dread_stone_bricks", "dread_stone_bricks_cracked",
        "dread_stone_bricks_chiseled", "dread_stone_tile", "dreadwood_planks", "dreadwood_planks_lock",
        "dread_stone_bricks_mossy", "dread_stone" };
    private static final Mausoleum WALL = new Mausoleum();
    @SideOnly(Side.CLIENT)
    private IIcon[] faces;

    private Mausoleum() {
        super(Material.rock);
        setBlockName(CommonProxy.ID + ".mausoleum");
        setHardness(8);
        setResistance(1000000);
        setHarvestLevel("pickaxe", 2);
    }

    public static void register() {
        GameRegistry.registerBlock(WALL, null, "mausoleum");
        GameRegistry.registerWorldGenerator(WALL, 22);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister icons) {
        faces = new IIcon[TEXTURES.length];
        for (int i = 0; i < faces.length; i++) faces[i] = icons.registerIcon(CommonProxy.ID + ":" + TEXTURES[i]);
        blockIcon = faces[BRICK];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return faces[meta & 7];
    }

    @Override
    public float getBlockHardness(World w, int x, int y, int z) {
        return (w.getBlockMetadata(x, y, z) & OPEN) == 0 ? -1 : super.getBlockHardness(w, x, y, z);
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public int getMobilityFlag() {
        return 2;
    }

    @Override
    public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float dx, float dy,
        float dz) {
        if (w.getBlockMetadata(x, y, z) != LOCK) return false;
        if (w.isRemote) return true;
        ItemStack key = p.getHeldItem();
        if (key == null || key.getItem() != CommonProxy.dreadKey) {
            p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".locked"));
            return true;
        }
        if (!p.canPlayerEdit(x, y, z, side, key)) return true;
        // The gate faces south. Only release stone belonging to this building, even in adjacent chunks.
        for (int i = -6; i <= 6; i++) for (int j = -11; j <= 1; j++) for (int k = -2; k <= 8; k++) {
            int a = x + i, b = y + k, c = z + j;
            if (w.getBlock(a, b, c) != this) continue;
            int meta = w.getBlockMetadata(a, b, c);
            if (j == 0 && Math.abs(i) <= 1 && k >= -1 && k <= 1 && (meta == PLANK || meta == LOCK))
                w.setBlockToAir(a, b, c);
            else if (meta != LOCK && meta != PLANK) w.setBlockMetadataWithNotify(a, b, c, meta | OPEN, 2);
        }
        if (!p.capabilities.isCreativeMode && --key.stackSize == 0) p.destroyCurrentEquippedItem();
        w.playSoundEffect(x + .5, y + .5, z + .5, "mob.zombie.metal", 1, 1);
        w.playSoundEffect(x + .5, y + .5, z + .5, "random.chestopen", 1, 2);
        return true;
    }

    @Override
    public void generate(Random rng, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (!(Content.structures && Content.dread)) return;
        if (Config.mausoleumChance == 0 || w.provider.dimensionId != 0
            || !w.getWorldInfo()
                .isMapFeaturesEnabled()
            || rng.nextInt(Config.mausoleumChance) != 0) return;
        int x = cx * 16 + 8, z = cz * 16 + 8;
        int y = w.getTopSolidOrLiquidBlock(x, z);
        BiomeGenBase biome = Habitat.surface(w, x, y, z);
        if (!BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SNOWY)
            || BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.WATER)
            || OceanEncounter.nearSpawn(w, x, z)) return;
        place(w, rng, x, y, z);
    }

    private static boolean ground(Block b) {
        return Habitat.soil(b) || Habitat.rock(b) || b == Blocks.snow || b == Blocks.gravel;
    }

    public static boolean place(World w, Random rng, int x, int y, int z) {
        if (!(Content.structures && Content.dread)) return false;
        if (w.isRemote || y < 3 || y + 9 >= Habitat.ceiling(w) || !ground(w.getBlock(x, y - 1, z))) return false;
        // Reject trees, water, existing structures and cliffs before touching any part of the footprint.
        for (int i = -6; i <= 6; i++) for (int j = -6; j <= 6; j++) {
            if (!ground(w.getBlock(x + i, y - 2, z + j))) return false;
            for (int h = -1; h <= 9; h++) {
                Block b = w.getBlock(x + i, y + h, z + j);
                if ((h <= 0 && ground(b)) || b == Blocks.snow_layer
                    || b == Blocks.air
                    || b == Blocks.tallgrass
                    || b == Blocks.red_flower
                    || b == Blocks.yellow_flower) continue;
                return false;
            }
        }
        for (int i = -6; i <= 6; i++) for (int j = -6; j <= 6; j++) {
            int u = Math.abs(i), v = Math.abs(j);
            int a = x + i, c = z + j;
            boolean pillar = (u == 6 && v % 5 == 0) || (v == 6 && (u == 2 || u == 5));
            boolean edge = u == 6 || v == 6;
            w.setBlock(a, y - 1, c, WALL, edge ? STONE : TILE, 2);
            for (int h = 0; h <= 9; h++) {
                int meta = -1;
                if (pillar && h <= 6) meta = h == 0 || h == 5 ? CHISELED : STONE;
                else if (h == 5 || h >= 6 && h <= 9 - u && v <= 5) meta = h == 5 ? TILE : STONE;
                else if (!edge && h < 5 && (u == 5 || v == 5)) {
                    if (j == 5 && u <= 1 && h < 3) meta = i == 0 && h == 1 ? LOCK : PLANK;
                    else if ((u == 2 && v == 5 || v == 0 && u == 5) && h == 3) meta = CHISELED;
                    else {
                        int roll = rng.nextInt(10);
                        meta = roll < 2 ? CRACKED : roll == 2 ? MOSS : BRICK;
                    }
                }
                if (meta >= 0) w.setBlock(a, y + h, c, WALL, meta, 2);
                else if (h == 0 || h == 1) w.setBlock(a, y + h, c, Blocks.air, 0, 2);
            }
        }
        for (int side : new int[] { -1, 1 }) {
            spawner(w, rng, x + side * 3, y, z);
            chest(w, rng, x + side * 2, y, z - 4);
        }
        return true;
    }

    public static boolean onFloor(World world, int x, int y, int z) {
        return world.getBlock(x, y - 1, z) == WALL && (world.getBlockMetadata(x, y - 1, z) & 7) == TILE
            && world.getBlock(x, y + 5, z) == WALL;
    }

    private static void spawner(World w, Random rng, int x, int y, int z) {
        w.setBlock(x, y, z, Blocks.mob_spawner, 0, 2);
        if (!(w.getTileEntity(x, y, z) instanceof TileEntityMobSpawner cage)) return;
        int roll = rng.nextInt(20);
        String mob = roll < 6 ? "thrall"
            : roll < 10 ? "ghoul" : roll < 14 ? "beast" : roll < 17 ? "scuttler" : "knight";
        NBTTagCompound data = new NBTTagCompound();
        cage.func_145881_a()
            .writeToNBT(data);
        data.setString("EntityId", CommonProxy.ID + ".dread_" + mob);
        data.setShort("RequiredPlayerRange", (short) 5);
        data.setShort("SpawnRange", (short) 2);
        cage.func_145881_a()
            .readFromNBT(data);
        cage.markDirty();
    }

    private static void chest(World w, Random rng, int x, int y, int z) {
        w.setBlock(x, y, z, Blocks.chest, 3, 2);
        if (!(w.getTileEntity(x, y, z) instanceof TileEntityChest chest)) return;
        Item[] supplies = { Items.book, Items.paper, Items.gold_ingot, CommonProxy.manuscript, CommonProxy.dreadShard,
            CommonProxy.witherbone, DragonItems.bone };
        Item[] rare = { Items.diamond, Items.golden_apple, CommonProxy.trollTusk, DragonItems.blood[1],
            DragonItems.flute, CommonProxy.serpentTooth };
        for (int k = 0; k < 5; k++) chest.setInventorySlotContents(
            k * 5 + rng.nextInt(5),
            new ItemStack(Content.loot(supplies[rng.nextInt(supplies.length)], Items.book), 1 + rng.nextInt(3)));
        chest.setInventorySlotContents(
            25 + rng.nextInt(2),
            new ItemStack(Content.loot(rare[rng.nextInt(rare.length)], Items.diamond)));
    }
}
