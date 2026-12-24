package industries.angelic.mobrewindiceandfire.block;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.structure.MapGenStructureIO;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureVillagePieces;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import net.minecraftforge.common.util.Constants;

import cpw.mods.fml.common.registry.VillagerRegistry;
import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** The scribe's house, read from the original's five village templates. Their door faces west, to local z = 0. */
public final class ScribeHouse extends StructureVillagePieces.Village {

    public static final String[] STYLES = { "plains", "desert", "savanna", "taiga", "snowy" };
    /** Where the scribe starts, in template coordinates. */
    private static final int[][] INSIDE = { { 4, 1, 3 }, { 3, 1, 8 }, { 6, 4, 2 }, { 6, 1, 4 }, { 5, 1, 3 } };
    private static final Template[] LOADED = new Template[STYLES.length];

    private int style;

    public ScribeHouse() {}

    public ScribeHouse(StructureVillagePieces.Start start, int type, StructureBoundingBox box, int mode, int style) {
        super(start, type);
        coordBaseMode = mode;
        boundingBox = box;
        this.style = style;
    }

    public static void register() {
        MapGenStructureIO.func_143031_a(ScribeHouse.class, "IafScribe");
        VillagerRegistry.instance()
            .registerVillageCreationHandler(new Handler());
    }

    private static final class Handler implements VillagerRegistry.IVillageCreationHandler {

        @Override
        public StructureVillagePieces.PieceWeight getVillagePieceWeight(Random random, int size) {
            // A limit of zero means any number, so a house that is off gets no weight instead.
            return new StructureVillagePieces.PieceWeight(
                ScribeHouse.class,
                Content.scribeHouses ? Config.scribeHouseWeight : 0,
                1);
        }

        @Override
        public Class<?> getComponentClass() {
            return ScribeHouse.class;
        }

        @Override
        public Object buildComponent(StructureVillagePieces.PieceWeight piece, StructureVillagePieces.Start start,
            @SuppressWarnings("rawtypes") List pieces, Random random, int x, int y, int z, int mode, int type) {
            int style = style(start.biome);
            Template t = template(style);
            if (!Content.scribeHouses || t == null) return null;
            StructureBoundingBox box = t.box(x, y, z, mode);
            return canVillageGoDeeper(box) && StructureComponent.findIntersecting(pieces, box) == null
                ? new ScribeHouse(start, type, box, mode, style)
                : null;
        }
    }

    private static int style(BiomeGenBase b) {
        if (b == null) return 0;
        if (BiomeDictionary.isBiomeOfType(b, Type.SNOWY)) return 4;
        if (BiomeDictionary.isBiomeOfType(b, Type.SAVANNA)) return 2;
        if (BiomeDictionary.isBiomeOfType(b, Type.SANDY)) return 1;
        return BiomeDictionary.isBiomeOfType(b, Type.CONIFEROUS) ? 3 : 0;
    }

    /** Null when the original's file isn't there. */
    public static Template template(int style) {
        if (LOADED[style] == null) try (InputStream in = DepEnsurerAPI.open(
            CommonProxy.ID,
            "dragons",
            "data/iceandfire/structures/village/" + STYLES[style] + "_scriber_1.nbt")) {
                if (in == null) return null;
                LOADED[style] = new Template(CompressedStreamTools.readCompressed(in));
            } catch (IOException ex) {
                MobRewindIceAndFire.LOG.error("Cannot read the scribe's house", ex);
                return null;
            }
        return LOADED[style];
    }

    /** Blocks by x, y, z, as they were in 1.20. */
    public static final class Template {

        final int depth, height, width;
        private final Part[] blocks;

        Template(NBTTagCompound tag) {
            NBTTagList size = tag.getTagList("size", Constants.NBT.TAG_INT);
            depth = at(size, 0);
            height = at(size, 1);
            width = at(size, 2);
            blocks = new Part[depth * height * width];
            NBTTagList names = tag.getTagList("palette", Constants.NBT.TAG_COMPOUND);
            Part[] palette = new Part[names.tagCount()];
            for (int i = 0; i < palette.length; i++) palette[i] = Part.of(names.getCompoundTagAt(i));
            NBTTagList list = tag.getTagList("blocks", Constants.NBT.TAG_COMPOUND);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound block = list.getCompoundTagAt(i);
                NBTTagList pos = block.getTagList("pos", Constants.NBT.TAG_INT);
                blocks[index(at(pos, 0), at(pos, 1), at(pos, 2))] = palette[block.getInteger("state")];
            }
        }

        private static int at(NBTTagList list, int i) {
            return Integer.parseInt(list.getStringTagAt(i));
        }

        private int index(int x, int y, int z) {
            return (y * width + z) * depth + x;
        }

        Part get(int x, int y, int z) {
            return blocks[index(x, y, z)];
        }

        public StructureBoundingBox box(int x, int y, int z, int mode) {
            return StructureBoundingBox.getComponentToAddBoundingBox(x, y, z, 0, 0, 0, width, height, depth, mode);
        }
    }

    /** How a block's metadata tells its direction. Each lists the values for east, west, south and north. */
    private enum Facing {

        NONE(0, 0, 0, 0),
        STAIRS(0, 1, 2, 3),
        TORCH(1, 2, 3, 4),
        DOOR(0, 2, 1, 3),
        CHEST(5, 4, 3, 2),
        TRAPDOOR(3, 2, 1, 0),
        AXIS(4, 4, 8, 8);

        final int[] meta;

        Facing(int... meta) {
            this.meta = meta;
        }
    }

    private static final class Part {

        final Block block;
        final int meta, dx, dz;
        final Facing facing;

        private Part(Block block, int meta, Facing facing, int dx, int dz) {
            this.block = block;
            this.meta = meta;
            this.facing = facing;
            this.dx = dx;
            this.dz = dz;
        }

        /** Whether it needs a neighbor to hang on, and so is placed last. */
        boolean loose() {
            return block != Blocks.air && !block.isOpaqueCube()
                && facing != Facing.STAIRS
                && facing != Facing.CHEST
                && !(block instanceof net.minecraft.block.BlockSlab);
        }

        static Part of(NBTTagCompound tag) {
            NBTTagCompound p = tag.getCompoundTag("Properties");
            String id = tag.getString("Name"), name = id.substring(id.indexOf(':') + 1);
            boolean top = p.getString("half")
                .equals("top");
            Facing facing = Facing.NONE;
            Block block;
            int meta = 0;
            if (name.endsWith("_stairs")) {
                facing = Facing.STAIRS;
                meta = top ? 4 : 0;
                block = switch (name) {
                    case "acacia_stairs" -> Blocks.acacia_stairs;
                    case "dark_oak_stairs" -> Blocks.dark_oak_stairs;
                    case "spruce_stairs" -> Blocks.spruce_stairs;
                    case "brick_stairs" -> Blocks.brick_stairs;
                    default -> Blocks.stone_stairs;
                };
            } else if (name.endsWith("_door")) {
                block = Blocks.wooden_door;
                if (p.getString("half")
                    .equals("upper"))
                    meta = p.getString("hinge")
                        .equals("right") ? 9 : 8;
                else facing = Facing.DOOR;
            } else if (name.endsWith("_trapdoor")) {
                block = Blocks.trapdoor;
                facing = Facing.TRAPDOOR;
                meta = (top ? 8 : 0) + (p.getString("open")
                    .equals("true") ? 4 : 0);
            } else if (name.endsWith("_fence")) block = Blocks.fence;
            else if (name.endsWith("_planks")) {
                block = Blocks.planks;
                meta = wood(name);
            } else if (name.endsWith("_log") || name.endsWith("_wood")) {
                int wood = wood(name);
                block = wood >= 4 ? Blocks.log2 : Blocks.log;
                meta = wood & 3;
                if (name.endsWith("_wood")) meta |= 12;
                else if (!p.getString("axis")
                    .equals("y")) facing = Facing.AXIS;
            } else if (name.endsWith("_stained_glass")) {
                block = Blocks.stained_glass;
                meta = name.startsWith("red") ? 14 : name.startsWith("light_blue") ? 3 : 0;
            } else if (name.endsWith("_pile")) {
                CoinPile pile = CoinPile.PILES[name.startsWith("gold") ? 0 : name.startsWith("silver") ? 1 : 2];
                block = Content.active(pile) ? pile : Blocks.air;
                meta = Integer.parseInt(p.getString("layers")) - 1;
            } else if (name.startsWith("podium_") || name.equals("lectern")) {
                Podium podium = Podium.PODIUMS[name.equals("lectern") ? 0 : wood(name.substring(7))];
                block = Content.active(podium) ? podium : Blocks.bookshelf;
            } else switch (name) {
                case "brick_slab" -> {
                    block = Blocks.stone_slab;
                    meta = 4;
                }
                case "smooth_sandstone_slab" -> {
                    block = Blocks.stone_slab;
                    meta = 1;
                }
                case "smooth_stone_slab" -> block = Blocks.stone_slab;
                case "birch_slab", "dark_oak_slab" -> {
                    block = Blocks.wooden_slab;
                    meta = wood(name);
                }
                case "smooth_stone" -> {
                    block = Blocks.double_stone_slab;
                    meta = 8;
                }
                case "smooth_sandstone" -> {
                    block = Blocks.double_stone_slab;
                    meta = 9;
                }
                case "chiseled_sandstone" -> {
                    block = Blocks.sandstone;
                    meta = 1;
                }
                case "cut_sandstone" -> {
                    block = Blocks.sandstone;
                    meta = 2;
                }
                case "coarse_dirt" -> {
                    block = Blocks.dirt;
                    meta = 1;
                }
                case "chest" -> {
                    block = Blocks.chest;
                    facing = Facing.CHEST;
                }
                case "wall_torch" -> {
                    block = Blocks.torch;
                    facing = Facing.TORCH;
                }
                case "torch" -> {
                    block = Blocks.torch;
                    meta = 5;
                }
                case "lantern" -> {
                    // There are no lanterns, and a torch can't hang.
                    boolean hanging = p.getString("hanging")
                        .equals("true");
                    block = hanging ? Blocks.glowstone : Blocks.torch;
                    meta = hanging ? 0 : 5;
                }
                case "chain" -> block = Blocks.iron_bars;
                case "pixie_jar_empty" -> block = Content.active(PixieHomes.jar) ? PixieHomes.jar : Blocks.air;
                case "potted_lily_of_the_valley" -> block = Blocks.flower_pot;
                case "myrmex_desert_resin_glass" -> {
                    block = Blocks.stained_glass;
                    meta = 1;
                }
                case "frozen_cobblestone" -> block = stone(Element.ICE);
                case "crackled_cobblestone" -> block = stone(Element.LIGHTNING);
                case "bookshelf" -> block = Blocks.bookshelf;
                case "cobblestone" -> block = Blocks.cobblestone;
                case "dirt" -> block = Blocks.dirt;
                case "grass_block" -> block = Blocks.grass;
                case "glass_pane" -> block = Blocks.glass_pane;
                case "iron_bars" -> block = Blocks.iron_bars;
                case "glowstone" -> block = Blocks.glowstone;
                case "snow_block" -> block = Blocks.snow;
                case "diorite" -> block = Blocks.stone;
                case "air", "jigsaw" -> block = Blocks.air;
                default -> throw new IllegalArgumentException("No match for " + name);
            }
            if (facing == Facing.NONE) return new Part(block, meta, facing, 0, 0);
            return switch (facing == Facing.AXIS ? p.getString("axis") : p.getString("facing")) {
                case "west" -> new Part(block, meta, facing, -1, 0);
                case "south", "z" -> new Part(block, meta, facing, 0, 1);
                case "north" -> new Part(block, meta, facing, 0, -1);
                default -> new Part(block, meta, facing, 1, 0);
            };
        }

        private static Block stone(Element e) {
            Block stone = DragonNest.stone[e.ordinal()];
            return Content.active(stone) ? stone : Blocks.cobblestone;
        }

        private static int wood(String name) {
            for (int i = 1; i < Podium.WOODS.length; i++) if (name.contains(Podium.WOODS[i])) return i;
            return 0;
        }
    }

    // Two of the four village directions mirror a piece. Counting its width the other way in the rest undoes that.
    private boolean flipped() {
        return coordBaseMode < 2;
    }

    private int meta(Part part) {
        if (part.facing == Facing.NONE) return part.meta;
        int side = flipped() ? -part.dz : part.dz, in = part.dx;
        int x = switch (coordBaseMode) {
            case 1 -> -in;
            case 3 -> in;
            default -> side;
        };
        int z = switch (coordBaseMode) {
            case 0 -> in;
            case 2 -> -in;
            default -> side;
        };
        return part.meta + part.facing.meta[x > 0 ? 0 : x < 0 ? 1 : z > 0 ? 2 : 3];
    }

    @Override
    public boolean addComponentParts(World w, Random r, StructureBoundingBox box) {
        Template t = template(style);
        if (t == null) return true;
        if (field_143015_k < 0) {
            field_143015_k = getAverageGroundLevel(w, box);
            if (field_143015_k < 0) return true;
            // Its floor takes the place of the grass.
            boundingBox.offset(0, field_143015_k - 1 - boundingBox.minY, 0);
        }
        Block base = style == 1 ? Blocks.sandstone : Blocks.cobblestone;
        for (int pass = 0; pass < 2; pass++) for (int a = 0; a < t.depth; a++) for (int c = 0; c < t.width; c++) {
            int side = flipped() ? t.width - 1 - c : c;
            int x = getXWithOffset(side, a), z = getZWithOffset(side, a);
            if (!box.isVecInside(x, boundingBox.minY, z)) continue;
            Part floor = t.get(a, 0, c);
            if (pass == 0) {
                clearCurrentPositionBlocksUpwards(w, side, t.height, a, box);
                if (floor != null && floor.block != Blocks.air) func_151554_b(w, base, 0, side, -1, a, box);
            }
            for (int b = 0; b < t.height; b++) {
                Part part = t.get(a, b, c);
                boolean air = part == null || part.block == Blocks.air;
                if (air ? pass == 1 || b == 0 : part.loose() != (pass == 1)) continue;
                int y = boundingBox.minY + b;
                if (air) {
                    w.setBlock(x, y, z, Blocks.air, 0, 2);
                    continue;
                }
                Block block = part.block;
                if (block == Blocks.cobblestone && r.nextInt(10) == 0) block = Blocks.mossy_cobblestone;
                w.setBlock(x, y, z, block, 0, 2);
                // Chests and torches turn to their neighbors when placed.
                w.setBlockMetadataWithNotify(x, y, z, meta(part), 2);
                if (block == Blocks.chest && w.getTileEntity(x, y, z) instanceof TileEntityChest chest)
                    WeightedRandomChestContent.generateChestContents(r, Loot.ITEMS, chest, 1 + r.nextInt(10));
            }
        }
        int[] spot = INSIDE[style];
        spawnVillagers(w, box, flipped() ? t.width - 1 - spot[2] : spot[2], spot[1], spot[0], 1);
        return true;
    }

    private static final class Loot {

        static final WeightedRandomChestContent[] ITEMS = { new WeightedRandomChestContent(Items.book, 0, 1, 2, 1),
            new WeightedRandomChestContent(Items.emerald, 0, 1, 2, 5),
            new WeightedRandomChestContent(Items.paper, 0, 1, 2, 20),
            new WeightedRandomChestContent(Content.loot(CommonProxy.manuscript, Items.paper), 0, 1, 3, 70),
            new WeightedRandomChestContent(Content.loot(DragonItems.bone, Items.bone), 0, 1, 1, 5),
            new WeightedRandomChestContent(Content.loot(CommonProxy.dust, Items.glowstone_dust), 0, 1, 1, 2),
            new WeightedRandomChestContent(Item.getItemFromBlock(Blocks.web), 0, 1, 6, 10),
            new WeightedRandomChestContent(Content.loot(CommonProxy.rottenEgg, Items.egg), 0, 1, 1, 2),
            new WeightedRandomChestContent(Content.loot(CommonProxy.scales, Items.paper), 0, 1, 1, 2),
            new WeightedRandomChestContent(Content.loot(CommonProxy.trollTusk, Items.bone), 0, 1, 1, 2) };
    }

    @Override
    protected int getVillagerType(int i) {
        return Config.scribeId;
    }

    @Override
    protected void func_143012_a(NBTTagCompound tag) {
        super.func_143012_a(tag);
        tag.setInteger("Style", style);
    }

    @Override
    protected void func_143011_b(NBTTagCompound tag) {
        super.func_143011_b(tag);
        style = Math.min(tag.getInteger("Style"), STYLES.length - 1);
    }
}
