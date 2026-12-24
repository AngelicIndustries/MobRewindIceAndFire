package industries.angelic.mobrewindiceandfire.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.Dragonsteel;
import industries.angelic.mobrewindiceandfire.block.DreadSpawner;

/** The mausoleum and the graveyard, from the original's files, with the ground around them evened out. */
final class Ruins {

    private static final int SLOPE = 12;

    private Ruins() {}

    static Canvas mausoleum(World w, Canvas.Ground ground, Random r, int x, int y, int z) {
        Template t = Template.load("mausoleum/building");
        return t == null ? null : build(w, ground, r, x, y, z, t, false);
    }

    static Canvas graveyard(World w, Canvas.Ground ground, Random r, int x, int y, int z) {
        Template t = Template.load("graveyard/graveyard_top");
        return t == null ? null : build(w, ground, r, x, y, z, t, true);
    }

    /** Puts the floor of the structure level with the ground at its center. */
    private static Canvas build(World w, Canvas.Ground ground, Random r, int x, int y, int z, Template t,
        boolean yard) {
        int turn = r.nextInt(4), wide = t.width(turn), deep = t.depth(turn), x0 = x - wide / 2, z0 = z - deep / 2;
        Canvas c = new Canvas(w, ground, r, x, y, z, Math.max(wide, deep) / 2 + SLOPE + 1, 24, 40);
        boolean snow = w.getWorldChunkManager()
            .getBiomeGenAt(x, z)
            .getEnableSnow();
        for (int a = x0 - SLOPE; a < x0 + wide + SLOPE; a++) for (int b = z0 - SLOPE; b < z0 + deep + SLOPE; b++) {
            int away = Math.max(0, Math.max(x0 - a, a - x0 - wide + 1))
                + Math.max(0, Math.max(z0 - b, b - z0 - deep + 1));
            if (away <= SLOPE) level(c, a, b, y - 1 - away, y - 1 + away, away > 0 && snow, yard && away == 0 ? 3 : 0);
        }
        t.paint(turn, (i, j, k, e) -> {
            int a = x0 + i, b = y - 1 + j, d = z0 + k;
            if (yard) yard(c, r, a, b, d, e);
            else tomb(c, r, a, b, d, e);
        });
        return c;
    }

    /** Cuts or fills one column so that its top lies between two heights. */
    private static void level(Canvas c, int x, int z, int low, int high, boolean snow, int soil) {
        int top = c.surface(x, z) - 1, to = Math.max(low, Math.min(high, top));
        for (int y = 0; y < soil; y++) c.set(x, top - 1 - y, z, Blocks.dirt);
        if (to == top) {
            if (soil > 0 || low == high) c.fell(x, to + 1, z);
            return;
        }
        Block cover = c.get(x, top, z), under = Blocks.dirt;
        int meta = c.meta(x, top, z);
        if (cover.getMaterial()
            .isLiquid() || cover.getMaterial() == Material.ice) {
            cover = Blocks.grass;
            meta = 0;
        } else if (cover != Blocks.grass) under = cover;
        for (int y = top; y < to; y++) c.set(x, y, z, under, under == cover ? meta : 0);
        for (int y = to + 1; y <= top; y++) c.set(x, y, z, Blocks.air);
        c.set(x, to, z, cover, meta);
        if (snow) c.set(x, to + 1, z, Blocks.snow_layer);
        c.fell(x, to + (snow ? 2 : 1), z);
    }

    private static Block find(Block fallback, String name) {
        return Terrain.find(fallback, name);
    }

    private static void tomb(Canvas c, Random r, int x, int y, int z, Template.Entry e) {
        String name = e.name()
            .substring(
                e.name()
                    .indexOf(':') + 1);
        switch (name) {
            case "air" -> c.set(x, y, z, Blocks.air);
            case "chest" -> c.chest(x, y, z, Template.front(e), "mausoleum_chest");
            case "dread_spawner" -> {
                String mob = DreadSpawner.random(r);
                c.set(
                    x,
                    y,
                    z,
                    find(Blocks.mob_spawner, name),
                    0,
                    (w, a, b, d) -> DreadSpawner.fill(w.getTileEntity(a, b, d), mob));
            }
            case "dread_stone_bricks" -> {
                float roll = r.nextFloat();
                c.set(
                    x,
                    y,
                    z,
                    find(
                        Blocks.stonebrick,
                        roll < .5F ? name : roll < .9F ? "dread_stone_bricks_cracked" : "dread_stone_bricks_mossy"));
            }
            case "dread_stone_stairs" -> c.set(x, y, z, find(Blocks.stone_brick_stairs, name), Template.stairs(e));
            case "dread_stone_slab" -> {
                Block slab = find(Blocks.stone_slab, name);
                c.set(x, y, z, slab, slab == Blocks.stone_slab ? 5 : 0);
            }
            // The face keeps its side in the low bits, the way it is placed.
            case "dread_stone_face" -> {
                Block face = find(Blocks.stonebrick, name);
                c.set(x, y, z, face, face == Blocks.stonebrick ? 3 : Template.side(e.get("facing")));
            }
            case "dread_torch" -> c.set(x, y, z, find(Blocks.torch, name), 5);
            case "dreadwood_planks", "dreadwood_planks_lock" -> c.set(x, y, z, find(Blocks.planks, name));
            case "dragonforge_ice_brick" -> c.set(x, y, z, find(Blocks.stonebrick, name));
            case "dragonforge_ice_input" -> c.set(x, y, z, find(Blocks.stonebrick, name));
            case "dragon_bone_block" -> c.set(x, y, z, Dragonsteel.bone);
            default -> c.set(x, y, z, find(Blocks.stonebrick, name));
        }
    }

    private static void yard(Canvas c, Random r, int x, int y, int z, Template.Entry e) {
        String name = e.name()
            .substring(
                e.name()
                    .indexOf(':') + 1);
        boolean top = e.get("type")
            .equals("top"),
            upper = e.get("half")
                .equals("upper");
        switch (name) {
            case "air" -> c.set(x, y, z, Blocks.air);
            case "stone_bricks", "jigsaw" -> {
                float roll = r.nextFloat();
                c.set(x, y, z, Blocks.stonebrick, roll < .5F ? 0 : roll < .9F ? 2 : 1);
            }
            case "cobblestone" -> {
                float roll = r.nextFloat();
                if (roll < .9F) c.set(x, y, z, roll < .5F ? Blocks.cobblestone : Blocks.mossy_cobblestone);
                else c.set(x, y, z, Blocks.monster_egg, 1);
            }
            case "infested_stone" -> c.set(x, y, z, Blocks.monster_egg);
            case "chiseled_stone_bricks" -> c.set(x, y, z, Blocks.stonebrick, 3);
            case "grass_block" -> c.set(x, y, z, Blocks.grass);
            case "dirt" -> c.set(x, y, z, Blocks.dirt);
            case "coarse_dirt" -> c.set(x, y, z, Blocks.dirt, 1);
            case "graveyard_soil" -> c.set(x, y, z, find(Blocks.dirt, name));
            case "dark_oak_log" -> c.set(x, y, z, Blocks.log2, Template.log(e, 1));
            case "dark_oak_wood" -> c.set(x, y, z, Blocks.log2, 13);
            case "dark_oak_leaves" -> c.set(x, y, z, Blocks.leaves2, 5);
            case "iron_bars" -> c.set(x, y, z, Blocks.iron_bars);
            case "vine" -> c.set(x, y, z, Blocks.vine, Template.vine(e));
            case "wither_rose" -> {
                Block rose = Block.getBlockFromName("etfuturum:wither_rose");
                c.set(x, y, z, rose == null ? Blocks.deadbush : rose);
            }
            case "cobweb" -> c.set(x, y, z, Blocks.web);
            case "cobblestone_stairs" -> c.set(x, y, z, Blocks.stone_stairs, Template.stairs(e));
            case "stone_brick_stairs" -> c.set(x, y, z, Blocks.stone_brick_stairs, Template.stairs(e));
            case "cobblestone_slab" -> c.set(x, y, z, Blocks.stone_slab, top ? 11 : 3);
            case "stone_slab" -> c.set(x, y, z, Blocks.stone_slab, top ? 8 : 0);
            case "stone_brick_slab" -> c.set(x, y, z, Blocks.stone_slab, top ? 13 : 5);
            case "large_fern" -> c.set(x, y, z, Blocks.double_plant, upper ? 8 : 3);
            case "tall_grass" -> c.set(x, y, z, Blocks.double_plant, upper ? 8 : 2);
            case "fern" -> c.set(x, y, z, Blocks.tallgrass, 2);
            case "grass" -> c.set(x, y, z, Blocks.tallgrass, 1);
            case "brown_mushroom" -> c.set(x, y, z, Blocks.brown_mushroom);
            // Doors count their side from east, clockwise.
            case "spruce_door" -> c.set(
                x,
                y,
                z,
                Blocks.wooden_door,
                upper ? e.get("hinge")
                    .equals("right") ? 9 : 8 : (Template.side(e.get("facing")) + 1) % 4);
            case "skeleton_skull" -> {
                int rotation = Integer.parseInt(e.get("rotation"));
                c.set(
                    x,
                    y,
                    z,
                    Blocks.skull,
                    1,
                    (w, a, b, d) -> {
                        if (w.getTileEntity(a, b, d) instanceof TileEntitySkull skull) skull.func_145903_a(rotation);
                    });
            }
            case "ghost_chest" -> {
                long seed = r.nextLong();
                c.set(
                    x,
                    y,
                    z,
                    find(Blocks.chest, name),
                    Template.front(e),
                    (w, a, b, d) -> Loot.fill(w, a, b, d, "graveyard", new Random(seed)));
            }
            default -> {}
        }
    }
}
