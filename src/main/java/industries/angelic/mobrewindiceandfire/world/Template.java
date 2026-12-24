package industries.angelic.mobrewindiceandfire.world;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.github.bsideup.jabel.Desugar;

import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;

/** One of the original's structure files, read from its jar on either side. */
final class Template {

    /** One block of the palette, with its horizontal directions already turned. */
    @Desugar
    record Entry(String name, Map<String, String> properties) {

        String get(String key) {
            return properties.getOrDefault(key, "");
        }

        boolean is(String key) {
            return "true".equals(properties.get(key));
        }
    }

    interface Paint {

        void at(int x, int y, int z, Entry entry);
    }

    private static final Map<String, Template> LOADED = new HashMap<>();
    /** Clockwise, as metadata of doors and heads counts. */
    static final String[] SIDES = { "south", "west", "north", "east" };

    final int width, height, depth;
    private final int[] cells;
    private final Entry[][] palette = new Entry[4][];

    private Template(NBTTagCompound tag) {
        NBTTagList size = tag.getTagList("size", 3);
        width = number(size, 0);
        height = number(size, 1);
        depth = number(size, 2);
        NBTTagList names = tag.getTagList("palette", 10), blocks = tag.getTagList("blocks", 10);
        for (int turn = 0; turn < 4; turn++) {
            palette[turn] = new Entry[names.tagCount()];
            for (int i = 0; i < names.tagCount(); i++) palette[turn][i] = entry(names.getCompoundTagAt(i), turn);
        }
        cells = new int[width * height * depth];
        for (int i = 0; i < blocks.tagCount(); i++) {
            NBTTagCompound b = blocks.getCompoundTagAt(i);
            NBTTagList pos = b.getTagList("pos", 3);
            cells[(number(pos, 1) * depth + number(pos, 2)) * width + number(pos, 0)] = b.getInteger("state") + 1;
        }
    }

    // Lists have no getter for ints, but give any tag as text.
    private static int number(NBTTagList list, int index) {
        return Integer.parseInt(list.getStringTagAt(index));
    }

    private static Entry entry(NBTTagCompound tag, int turn) {
        Map<String, String> properties = new HashMap<>();
        NBTTagCompound given = tag.getCompoundTag("Properties");
        for (Object o : given.func_150296_c()) {
            String key = (String) o, value = given.getString(key);
            if (side(key) >= 0) key = turned(key, turn);
            if (side(value) >= 0) value = turned(value, turn);
            else if (turn % 2 == 1 && key.equals("axis"))
                value = value.equals("x") ? "z" : value.equals("z") ? "x" : "y";
            else if (key.equals("rotation")) value = String.valueOf((Integer.parseInt(value) + 4 * turn) % 16);
            properties.put(key, value);
        }
        return new Entry(tag.getString("Name"), properties);
    }

    static int side(String name) {
        for (int i = 0; i < 4; i++) if (SIDES[i].equals(name)) return i;
        return -1;
    }

    private static String turned(String side, int turn) {
        return SIDES[(side(side) + turn) % 4];
    }

    /** @return the structure, or null when the original's jar is missing */
    static synchronized Template load(String name) {
        return LOADED.computeIfAbsent(name, k -> {
            String path = "data/iceandfire/structures/" + k + ".nbt";
            try (InputStream in = DepEnsurerAPI.open(CommonProxy.ID, "dragons", path)) {
                return in == null ? null : new Template(CompressedStreamTools.readCompressed(in));
            } catch (IOException e) {
                MobRewindIceAndFire.LOG.error("Could not read {}", path, e);
                return null;
            }
        });
    }

    /** Visits every block of the structure turned clockwise by quarters, bottom layer first. */
    void paint(int turn, Paint paint) {
        for (int y = 0; y < height; y++) for (int z = 0; z < depth; z++) for (int x = 0; x < width; x++) {
            int state = cells[(y * depth + z) * width + x];
            if (state == 0) continue;
            int a = switch (turn) {
                case 0 -> x;
                case 1 -> depth - 1 - z;
                case 2 -> width - 1 - x;
                default -> z;
            };
            int c = switch (turn) {
                case 0 -> z;
                case 1 -> x;
                case 2 -> depth - 1 - z;
                default -> width - 1 - x;
            };
            paint.at(a, y, c, palette[turn][state - 1]);
        }
    }

    int width(int turn) {
        return turn % 2 == 0 ? width : depth;
    }

    int depth(int turn) {
        return turn % 2 == 0 ? depth : width;
    }

    /** Stair metadata: east, west, south, north, plus four upside down. */
    static int stairs(Entry e) {
        int side = switch (e.get("facing")) {
            case "east" -> 0;
            case "west" -> 1;
            case "south" -> 2;
            default -> 3;
        };
        return e.get("half")
            .equals("top") ? side | 4 : side;
    }

    /** Metadata of chests and other blocks with a front. */
    static int front(Entry e) {
        return switch (e.get("facing")) {
            case "south" -> 3;
            case "west" -> 4;
            case "east" -> 5;
            default -> 2;
        };
    }

    /** Vine metadata, one bit a side. */
    static int vine(Entry e) {
        return (e.is("south") ? 1 : 0) | (e.is("west") ? 2 : 0) | (e.is("north") ? 4 : 0) | (e.is("east") ? 8 : 0);
    }

    static int log(Entry e, int wood) {
        return switch (e.get("axis")) {
            case "x" -> wood | 4;
            case "z" -> wood | 8;
            default -> wood;
        };
    }
}
