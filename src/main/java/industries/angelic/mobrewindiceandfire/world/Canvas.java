package industries.angelic.mobrewindiceandfire.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

import com.github.bsideup.jabel.Desugar;

/**
 * A structure drawn in memory over the terrain it will stand on, then stamped into the world one populated window at a
 * time. Drawing never loads a chunk, so a structure may be wider than the area a chunk may touch while it populates.
 */
public final class Canvas {

    interface Ground {

        Block block(int x, int y, int z);

        int meta(int x, int y, int z);
    }

    /** Fills in a tile entity after its block stands. */
    interface Finish {

        void at(World w, int x, int y, int z);
    }

    /** Creates an entity when the window with this position is stamped. */
    @Desugar
    private record Spawn(double x, double y, double z, Finish finish) {}

    /** What the weather of the place does to trees and plants that already grew there. */
    interface Scorch {

        /** @return the block to put instead, or null to leave it. */
        Block burn(Block block);
    }

    @Desugar
    private record State(Block block, int meta) {}

    final World world;
    final Random rng;
    private final Ground ground;
    private final int x0, y0, z0, width, height, depth;
    private final short[] cells;
    private final List<State> palette = new ArrayList<>();
    private final Map<State, Short> codes = new HashMap<>();
    private final Map<Integer, Finish> finishes = new HashMap<>();
    private final List<Spawn> spawns = new ArrayList<>();
    private final int[] felled;
    private Scorch scorch;
    private int scorchX, scorchY, scorchZ, scorchHeight;
    private double scorchArea;

    /** Covers a box around a center. Writes outside it are dropped. */
    Canvas(World world, Ground ground, Random rng, int x, int y, int z, int radius, int down, int up) {
        this.world = world;
        this.ground = ground;
        this.rng = rng;
        x0 = x - radius;
        z0 = z - radius;
        y0 = Math.max(1, y - down);
        width = depth = 2 * radius + 1;
        height = Math.max(1, Math.min(world.getHeight(), y + up + 1) - y0);
        cells = new short[width * height * depth];
        felled = new int[width * depth];
        palette.add(null);
    }

    /** The world as it is, for structures placed on demand. */
    static Ground live(World w) {
        return new Ground() {

            @Override
            public Block block(int x, int y, int z) {
                return w.getBlock(x, y, z);
            }

            @Override
            public int meta(int x, int y, int z) {
                return w.getBlockMetadata(x, y, z);
            }
        };
    }

    /** The terrain the generator makes, before trees and structures. It never reads or loads the world's chunks. */
    static Ground pristine(IChunkProvider generator) {
        Map<Long, Chunk> chunks = new HashMap<>();
        return new Ground() {

            private Chunk chunk(int x, int z) {
                return chunks.computeIfAbsent(
                    ChunkCoordIntPair.chunkXZ2Int(x >> 4, z >> 4),
                    k -> generator.provideChunk(x >> 4, z >> 4));
            }

            @Override
            public Block block(int x, int y, int z) {
                return chunk(x, z).getBlock(x & 15, y, z & 15);
            }

            @Override
            public int meta(int x, int y, int z) {
                return chunk(x, z).getBlockMetadata(x & 15, y, z & 15);
            }
        };
    }

    private int index(int x, int y, int z) {
        x -= x0;
        y -= y0;
        z -= z0;
        return x < 0 || y < 0 || z < 0 || x >= width || y >= height || z >= depth ? -1 : (x * depth + z) * height + y;
    }

    private State drawn(int x, int y, int z) {
        int i = index(x, y, z);
        return i < 0 ? null : palette.get(cells[i]);
    }

    private boolean painted(int x, int y, int z) {
        int i = index(x, y, z);
        return i >= 0 && cells[i] != 0;
    }

    Block get(int x, int y, int z) {
        State s = drawn(x, y, z);
        return s != null ? s.block : y < 0 || y >= world.getHeight() ? Blocks.air : ground.block(x, y, z);
    }

    int meta(int x, int y, int z) {
        State s = drawn(x, y, z);
        return s != null ? s.meta : ground.meta(x, y, z);
    }

    boolean air(int x, int y, int z) {
        return get(x, y, z) == Blocks.air;
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block, 0);
    }

    void set(int x, int y, int z, Block block, int meta) {
        int i = index(x, y, z);
        if (i < 0) return;
        cells[i] = codes.computeIfAbsent(new State(block, meta), s -> {
            palette.add(s);
            return (short) (palette.size() - 1);
        });
        finishes.remove(i);
    }

    void set(int x, int y, int z, Block block, int meta, Finish finish) {
        set(x, y, z, block, meta);
        int i = index(x, y, z);
        if (i >= 0) finishes.put(i, finish);
    }

    void chest(int x, int y, int z, int facing, String table) {
        long seed = rng.nextLong();
        set(x, y, z, Blocks.chest, facing, (w, a, b, c) -> Loot.fill(w, a, b, c, table, new Random(seed)));
    }

    void spawn(double x, double y, double z, Finish finish) {
        spawns.add(new Spawn(x, y, z, finish));
    }

    /** The first free block above the terrain, water included, before anything was drawn. */
    int surface(int x, int z) {
        int y = world.getHeight() - 1;
        while (y > 0 && cover(ground.block(x, y, z))) y--;
        return y + 1;
    }

    /** The first free block above everything, drawn or not. */
    int top(int x, int z) {
        int y = Math.min(world.getHeight() - 1, Math.max(surface(x, z), y0 + height));
        while (y > 0) {
            State s = drawn(x, y, z);
            if (s != null ? s.block != Blocks.air : !cover(ground.block(x, y, z))) break;
            y--;
        }
        return y + 1;
    }

    /** Air, trees, plants and snow: what grows on terrain and doesn't count as terrain. */
    static boolean cover(Block b) {
        Material m = b.getMaterial();
        return m == Material.air || !m.isLiquid() && (!m.isSolid() || m == Material.leaves
            || m == Material.wood
            || m == Material.cactus
            || m == Material.gourd
            || b == Blocks.brown_mushroom_block
            || b == Blocks.red_mushroom_block);
    }

    /** Removes the trees and plants above a height in this column. */
    void fell(int x, int y, int z) {
        int i = index(x, y0, z);
        if (i >= 0) felled[i / height] = Math.max(1, y);
    }

    /** Burns trees within a flattened ball, less often towards its edge. */
    void scorch(int x, int y, int z, int height, double area, Scorch rule) {
        scorch = rule;
        scorchX = x;
        scorchY = y;
        scorchZ = z;
        scorchHeight = height;
        scorchArea = area;
    }

    /** Puts the whole drawing into the world at once. */
    void stamp() {
        stamp(x0, z0, x0 + width - 1, z0 + depth - 1);
    }

    /** Puts the part within these columns into the world. */
    void stamp(int fromX, int fromZ, int toX, int toZ) {
        int ax = Math.max(fromX, x0), bx = Math.min(toX, x0 + width - 1), az = Math.max(fromZ, z0),
            bz = Math.min(toZ, z0 + depth - 1);
        // Torches, vines and skulls come last so that what they hang on is there.
        for (int pass = 0; pass < 2; pass++)
            for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) column(x, z, pass);
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) {
            int from = felled[index(x, y0, z) / height];
            for (int y = from; from > 0 && y < world.getHeight(); y++) {
                Block b = world.getBlock(x, y, z);
                if (b != Blocks.air && cover(b)
                    && !painted(x, y, z)
                    && !b.hasTileEntity(world.getBlockMetadata(x, y, z))) world.setBlock(x, y, z, Blocks.air, 0, 2);
            }
        }
        if (scorch != null) for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) burn(x, z);
        for (Spawn s : spawns) {
            int x = MathHelper.floor_double(s.x), z = MathHelper.floor_double(s.z);
            if (x >= fromX && x <= toX && z >= fromZ && z <= toZ)
                s.finish.at(world, x, MathHelper.floor_double(s.y), z);
        }
    }

    private void column(int x, int z, int pass) {
        int i = index(x, y0, z), last = -1;
        for (int k = 0; k < height; k++) {
            if (cells[i + k] == 0) continue;
            State s = palette.get(cells[i + k]);
            boolean attached = s.block != Blocks.air && !s.block.getMaterial()
                .isSolid();
            if (attached != (pass == 1)) continue;
            int y = y0 + k;
            last = y;
            Block old = world.getBlock(x, y, z);
            int meta = world.getBlockMetadata(x, y, z);
            if (old == s.block && meta == s.meta && !finishes.containsKey(i + k)) continue;
            if (old.hasTileEntity(meta) || old.getBlockHardness(world, x, y, z) < 0) continue;
            world.setBlock(x, y, z, s.block, s.meta, 2);
            if (s.meta != 0 && world.getBlockMetadata(x, y, z) != s.meta && world.getBlock(x, y, z) == s.block)
                world.setBlockMetadataWithNotify(x, y, z, s.meta, 2);
            Finish finish = finishes.get(i + k);
            if (finish != null && world.getBlock(x, y, z) == s.block) finish.at(world, x, y, z);
        }
        if (last < 0 || pass == 1) return;
        // Whatever grew here lost its ground.
        for (int y = last + 1; y < world.getHeight(); y++) {
            Block b = world.getBlock(x, y, z);
            boolean snow = b == Blocks.snow_layer;
            if (!snow && !(b instanceof BlockBush || b == Blocks.reeds || b == Blocks.cactus) || painted(x, y, z)
                || (snow ? b.canPlaceBlockAt(world, x, y, z) : b.canBlockStay(world, x, y, z))) break;
            world.setBlock(x, y, z, Blocks.air, 0, 2);
        }
    }

    private void burn(int x, int z) {
        double flat = square(x - scorchX) + square(z - scorchZ);
        if (flat > scorchArea) return;
        for (int y = Math.max(1, scorchY - scorchHeight); y < world.getHeight(); y++) {
            Block b = world.getBlock(x, y, z);
            if (b == Blocks.air || painted(x, y, z)) continue;
            long h = mix(world.getSeed() ^ x * 341873128712L ^ z * 132897987541L ^ y * 42317861L);
            Block burnt = (h >>> 11) * 0x1p-53 > flat / scorchArea * .5 ? scorch.burn(b) : null;
            if (burnt != null && !b.hasTileEntity(world.getBlockMetadata(x, y, z)))
                world.setBlock(x, y, z, burnt, 0, 2);
        }
    }

    static double square(double v) {
        return v * v;
    }

    /** Spreads nearby seeds apart, so that neighbor chunks roll independently. */
    static long mix(long v) {
        v = (v ^ v >>> 30) * 0xbf58476d1ce4e5b9L;
        v = (v ^ v >>> 27) * 0x94d049bb133111ebL;
        return v ^ v >>> 31;
    }
}
