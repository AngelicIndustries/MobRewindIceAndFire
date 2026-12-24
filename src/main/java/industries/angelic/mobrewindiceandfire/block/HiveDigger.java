package industries.angelic.mobrewindiceandfire.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.block.BlockRedstoneOre;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.entity.act.BlockEdits;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Room;

/**
 * Plans a hive around the queen's chamber and digs it piece by piece: every wall first, then every hollow, so no wall
 * ever ends up across a tunnel. The same seed makes the same plan.
 */
final class HiveDigger {

    private static final int QUEEN = 0, FOOD = 1, EMPTY = 2, NURSERY = 3, SHINY = 4, TRASH = 5, HALL = 6;
    private static final int[][] WAYS = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
    private static final int REACH = 90;

    /** One ball or stretch of tunnel. */
    private final class Part {

        final int type, x, y, z, size, high, way, length;
        int top;

        Part(int type, int x, int y, int z, int size, int high, int way, int length) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
            this.high = high;
            this.way = way;
            this.length = length;
        }
    }

    private static final int BALL = 0, TUBE = 1, SHAFT = 2;

    private final World w;
    private final int x, y, z, color;
    private final boolean jungle, small;
    private final EntityMyrmex founder;
    private final Random rand;
    private final List<Part> parts = new ArrayList<>();
    private final List<int[]> rooms = new ArrayList<>();
    private final List<Part> decor = new ArrayList<>();
    private int entrances, halls;
    private boolean food, nursery;
    private int phase, at, cell;

    HiveDigger(World w, int x, int y, int z, boolean jungle, long seed, EntityMyrmex founder) {
        this.w = w;
        this.x = x;
        this.y = y;
        this.z = z;
        this.jungle = jungle;
        color = jungle ? 1 : 0;
        this.founder = founder;
        small = founder != null;
        rand = new Random(seed);
        room(QUEEN, x, y, z, 12, 5, 14, 7);
        for (int way = 0; way < 4; way++)
            path(x + WAYS[way][0] * 9, y - 1, z + WAYS[way][1] * 9, 15 + rand.nextInt(10), way, 100);
        // The first entrance is dug before anything else is known. Without one the hive would be a tomb.
        if (entrances == 0) shaft(x + WAYS[0][0] * 9, y - 1, z + WAYS[0][1] * 9, 0);
    }

    /** The chunks it needs, a ring around the hive included. */
    List<int[]> chunks() {
        int west = x, east = x, north = z, south = z;
        for (Part p : parts) {
            int reach = p.type == SHAFT ? 34 : p.length + 10;
            west = Math.min(west, p.x - reach);
            east = Math.max(east, p.x + reach);
            north = Math.min(north, p.z - reach);
            south = Math.max(south, p.z + reach);
        }
        List<int[]> list = new ArrayList<>();
        for (int a = (west >> 4) - 1; a <= (east >> 4) + 1; a++)
            for (int b = (north >> 4) - 1; b <= (south >> 4) + 1; b++) list.add(new int[] { a, b });
        return list;
    }

    private void room(int type, int a, int b, int c, int size, int high, int wall, int wallHigh) {
        parts.add(new Part(BALL, a, b, c, size, high, wall, wallHigh));
        decor.add(new Part(type, a, b, c, size, high, 0, 0));
        rooms.add(new int[] { type, a, b, c, 0 });
    }

    private void shaft(int a, int b, int c, int way) {
        parts.add(new Part(SHAFT, a, b + 1, c, 4, 4, way, 0));
        entrances++;
    }

    private void path(int a, int b, int c, int length, int way, int chance) {
        if (chance == 0) return;
        int dx = WAYS[way][0], dz = WAYS[way][1];
        if (small) {
            length /= 2;
            if (entrances > 0 && halls >= 2) return;
        } else if (rand.nextInt(100) >= chance) return;
        else if (entrances == 0
            || entrances < 3 && rand.nextInt(1 + entrances * 2) == 0 && food && nursery && halls > 3) {
                shaft(a + dx, b, c + dz, way);
                return;
            }
        int ea = a + dx * length, ec = c + dz * length;
        if (Math.abs(ea - x) > REACH || Math.abs(ec - z) > REACH) return;
        parts.add(new Part(TUBE, a, b, c, 3, 0, way, length));
        decor.add(new Part(HALL, a, b, c, 3, 0, way, length));
        if (small && entrances == 0) {
            shaft(ea, b, ec, way);
            return;
        }
        halls++;
        int type = !food ? FOOD : !nursery ? NURSERY : FOOD + rand.nextInt(5);
        food |= type == FOOD;
        nursery |= type == NURSERY;
        int size = small ? 6 : 7;
        room(type, ea, b, ec, size, 3, size + 2, 6);
        if (small) return;
        for (int next = 0; next < 4; next++) if (rand.nextInt(3) == 0 && next != (way ^ 1)) path(
            ea + WAYS[next][0] * (size - 2),
            b,
            ec + WAYS[next][1] * (size - 2),
            5 + rand.nextInt(20),
            next,
            chance / 2);
    }

    /** Digs about so many blocks. True once all is done. */
    boolean dig(int budget) {
        while (budget > 0) switch (phase) {
            case 0, 1 -> {
                if (at >= parts.size()) {
                    at = 0;
                    phase++;
                    continue;
                }
                int done = carve(parts.get(at), phase == 0, budget);
                if (done < budget) {
                    at++;
                    cell = 0;
                }
                budget -= Math.max(1, done);
            }
            case 2 -> {
                if (at >= decor.size()) {
                    phase++;
                    continue;
                }
                decorate(decor.get(at++));
                budget -= 700;
            }
            default -> {
                populate();
                return true;
            }
        }
        return false;
    }

    static boolean natural(World w, int a, int b, int c) {
        Block block = w.getBlock(a, b, c);
        if (block.isAir(w, a, b, c)) return true;
        Material m = block.getMaterial();
        return Habitat.rock(block) || Habitat.soil(block)
            || block == Blocks.sand
            || block == Blocks.sandstone
            || block == Blocks.hardened_clay
            || block == Blocks.stained_hardened_clay
            || block == Blocks.gravel
            || block == Blocks.clay
            || block instanceof BlockOre
            || block instanceof BlockRedstoneOre
            || m.isLiquid()
            || m == Material.plants
            || m == Material.vine
            || m == Material.cactus
            || m == Material.leaves
            || m == Material.snow
            || MyrmexBlocks.nest(block);
    }

    private void set(int a, int b, int c, boolean wall) {
        if (b < 1 || b >= Habitat.ceiling(w) || !w.blockExists(a, b, c)) return;
        Block old = w.getBlock(a, b, c);
        if (old == Blocks.bedrock || !wall && old == Blocks.air || w.getTileEntity(a, b, c) != null) return;
        // A queen digs in ground players may have built in.
        if (small && !natural(w, a, b, c)) return;
        w.setBlock(
            a,
            b,
            c,
            !wall ? Blocks.air : rand.nextInt(3) == 0 ? MyrmexBlocks.sticky[color] : MyrmexBlocks.resin[color],
            0,
            2);
    }

    /** One part's wall or hollow, from where it left off. Returns how many cells it looked at. */
    private int carve(Part p, boolean wall, int budget) {
        if (cell == 0 && small && !allowed(p.x, p.y, p.z)) return 0;
        return switch (p.type) {
            case BALL -> wall ? ball(p.x, p.y, p.z, p.way, p.length, true, false, budget)
                : ball(p.x, p.y, p.z, p.size, p.high, false, false, budget);
            case TUBE -> tube(p, wall, budget);
            default -> shaft(p, wall, budget);
        };
    }

    private boolean allowed(int a, int b, int c) {
        return w.isAirBlock(a, b, c) || BlockEdits.mayBreak(founder, a, b, c);
    }

    private int ball(int a, int b, int c, int size, int high, boolean wall, boolean solidOnly, int budget) {
        int tall = high + 1, wide = size + 1, side = wide * 2 + 1, all = side * side * (tall * 2 + 1);
        float r = (size * 2 + high + 1.5F) * .333F;
        int done = 0;
        for (; cell < all && done < budget; cell++) {
            int dx = cell % side - wide, dz = cell / side % side - wide, dy = cell / side / side - tall;
            float d = dx * dx + dy * dy + dz * dz;
            if (d > r * r) continue;
            done++;
            if (d > r * r * MathHelper.clamp_float(rand.nextFloat(), .75F, 1)) continue;
            // The floor stays level: only the bottom layer's own jitter is dropped.
            if (dy < -high) continue;
            if (solidOnly && w.isAirBlock(a + dx, b + dy, c + dz)) continue;
            set(a + dx, b + dy, c + dz, wall);
        }
        return cell < all ? budget : done;
    }

    private void disc(int a, int b, int c, int radius, boolean across, boolean wall, boolean underground) {
        for (int u = -radius; u < radius; u++) for (int v = -radius; v < radius; v++) {
            float d = (u + .5F) * (u + .5F) + (v + .5F) * (v + .5F);
            if (d > radius * radius || !wall && v > 0 && d > radius * radius * .55F && rand.nextInt(3) == 0) continue;
            int i = a + (across ? u : 0), k = c + (across ? 0 : u);
            if (wall && underground && (!w.blockExists(i, b + v, k) || w.canBlockSeeTheSky(i, b + v + 1, k))) continue;
            set(i, b + v, k, wall);
        }
    }

    private int tube(Part p, boolean wall, int budget) {
        int done = 0, from = wall ? 0 : -3, to = wall ? p.length : p.length + 3;
        for (; from + cell < to && done < budget; cell++) {
            int step = from + cell;
            disc(p.x + WAYS[p.way][0] * step, p.y, p.z + WAYS[p.way][1] * step, wall ? 5 : 3, p.way < 2, wall, false);
            done += 60;
        }
        return from + cell < to ? budget : Math.min(done, budget - 1);
    }

    /** A slope of one in one up to the open, with a mound around its mouth. */
    private int shaft(Part p, boolean wall, int budget) {
        int dx = WAYS[p.way][0], dz = WAYS[p.way][1];
        int limit = Math.min(60, Habitat.ceiling(w) - 14 - p.y);
        if (wall) {
            if (cell == 0) {
                int up = 0;
                while (up < limit && !open(p.x + dx * up, p.y + up, p.z + dz * up)) up++;
                // Its floor is four below its middle.
                p.top = up + 4;
            }
            int done = 0;
            for (; cell < p.top && done < budget; cell++, done += 100)
                disc(p.x + dx * cell, p.y + cell, p.z + dz * cell, 6, p.way < 2, true, true);
            if (cell < p.top) return budget;
            int before = cell;
            cell = 0;
            ball(p.x + dx * p.top, p.y + p.top, p.z + dz * p.top, 8, 6, true, true, 1000000);
            cell = before;
            return Math.min(done, budget - 1);
        }
        int done = 0;
        for (; cell < p.top && done < budget; cell++, done += 60)
            disc(p.x + dx * cell, p.y + cell, p.z + dz * cell, 4, p.way < 2, false, false);
        if (cell < p.top) return budget;
        cell = 0;
        ball(p.x + dx * p.top, p.y + p.top, p.z + dz * p.top, 4, 4, false, false, 1000000);
        // Clear the way out past the mound's own wall.
        for (int step = 1; step <= 9; step++)
            for (int side = -1; side <= 1; side++) for (int up = 0; up < 4; up++) if (MyrmexBlocks.nest(
                w.getBlock(
                    p.x + dx * (p.top + step) + (dx == 0 ? side : 0),
                    p.y + p.top - 4 + up,
                    p.z + dz * (p.top + step) + (dz == 0 ? side : 0))))
                set(
                    p.x + dx * (p.top + step) + (dx == 0 ? side : 0),
                    p.y + p.top - 4 + up,
                    p.z + dz * (p.top + step) + (dz == 0 ? side : 0),
                    false);
        rooms.add(new int[] { -2, p.x, p.y, p.z, p.way });
        rooms.add(new int[] { -1, p.x + dx * p.top, p.y + p.top, p.z + dz * p.top, p.way });
        decor.add(new Part(HALL, p.x + dx * p.top, p.y + p.top, p.z + dz * p.top, 4, 4, 0, 0));
        return Math.min(done, budget - 1);
    }

    private boolean open(int a, int b, int c) {
        if (!w.blockExists(a, b, c)) return true;
        int top = w.getHeightValue(a, c);
        while (top > b && leafy(w.getBlock(a, top - 1, c))) top--;
        return top <= b;
    }

    private boolean leafy(Block block) {
        Material m = block.getMaterial();
        return m == Material.leaves || m == Material.wood
            || m == Material.vine
            || m == Material.plants
            || m == Material.air;
    }

    private boolean solid(int a, int b, int c) {
        return w.getBlock(a, b, c)
            .isOpaqueCube();
    }

    private void decorate(Part p) {
        if (p.length > 0) {
            for (int step = 0; step < p.length; step++)
                for (int side = -4; side <= 4; side++) for (int up = 0; up <= 4; up++) strands(
                    p.x + WAYS[p.way][0] * step + (p.way < 2 ? side : 0),
                    p.y + up,
                    p.z + WAYS[p.way][1] * step + (p.way < 2 ? 0 : side),
                    HALL);
            return;
        }
        int r = p.size;
        for (int dy = -p.high - 1; dy <= p.high + 2; dy++)
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dy * dy + dz * dz > r * r) continue;
                int a = p.x + dx, b = p.y + dy, c = p.z + dz;
                if (b < 1 || !w.blockExists(a, b, c)) continue;
                // Leave somewhere to stand in the middle.
                if (dx * dx + dz * dz > 4 && solid(a, b - 1, c)) furnish(p, a, b, c);
                strands(a, b, c, p.type);
            }
    }

    private void strands(int a, int b, int c, int type) {
        Block light = MyrmexBlocks.light[color];
        if (!w.isAirBlock(a, b, c) || !solid(a, b + 1, c)
            || !Content.active(light)
            || rand.nextInt(type == HALL ? 20 : 6) != 0) return;
        int length = type == HALL ? 1 : 1 + rand.nextInt(type == QUEEN ? 5 : 3);
        for (int i = 0; i < length && w.isAirBlock(a, b - i, c); i++) w.setBlock(a, b - i, c, light, 0, 2);
    }

    private void put(int a, int b, int c, Block block, int meta) {
        if (Content.active(block)) w.setBlock(a, b, c, block, meta, 2);
    }

    private void furnish(Part p, int a, int b, int c) {
        if (p.type == TRASH && rand.nextInt(2) == 0) ore(a, b, c);
        if (!w.isAirBlock(a, b, c)) return;
        if (p.type == FOOD) {
            if (rand.nextInt(45) == 0) skeleton(p, a, b, c);
            if (rand.nextInt(13) == 0) heap(p, a, b, c, Blocks.leaves, jungle ? 7 : 4);
            if (w.isAirBlock(a, b, c) && rand.nextInt(12) == 0)
                put(a, b, c, jungle ? Blocks.melon_block : Blocks.pumpkin, 0);
            if (w.isAirBlock(a, b, c) && rand.nextInt(6) == 0)
                put(a, b, c, rand.nextBoolean() ? Blocks.brown_mushroom : Blocks.red_mushroom, 0);
            if (w.isAirBlock(a, b, c) && rand.nextInt(12) == 0) cocoon(a, b, c, true);
        } else if (p.type == SHINY) {
            if (rand.nextInt(12) == 0) treasure(p, a, b, c);
        } else if (p.type == TRASH) {
            if (rand.nextInt(24) == 0) {
                Block[] junk = { Blocks.dirt, Blocks.sand, Blocks.cobblestone };
                heap(p, a, b, c, junk[rand.nextInt(3)], 0);
            }
            if (w.isAirBlock(a, b, c) && rand.nextInt(12) == 0) cocoon(a, b, c, false);
        }
    }

    private boolean within(Part p, int a, int b, int c) {
        int dx = a - p.x, dy = b - p.y, dz = c - p.z;
        return dx * dx + dy * dy + dz * dz <= p.size * p.size && dx * dx + dz * dz > 2;
    }

    private void heap(Part p, int a, int b, int c, Block block, int meta) {
        for (int i = 0; i < 3; i++) {
            int j = rand.nextInt(2), k = rand.nextInt(2), l = rand.nextInt(2);
            float f = (j + k + l) * .333F + .5F;
            for (int dx = -j; dx <= j; dx++) for (int dy = -k; dy <= k; dy++) for (int dz = -l; dz <= l; dz++)
                if (dx * dx + dy * dy + dz * dz <= f * f && within(p, a + dx, b + dy, c + dz)
                    && w.isAirBlock(a + dx, b + dy, c + dz)) put(a + dx, b + dy, c + dz, block, meta);
            a += rand.nextInt(2) - 1;
            b -= rand.nextInt(2);
            c += rand.nextInt(2) - 1;
        }
    }

    private void ore(int a, int b, int c) {
        Block now = w.getBlock(a, b, c);
        if (now != Blocks.dirt && now != Blocks.sand && now != Blocks.cobblestone) return;
        ItemStack ore = new ItemStack(Blocks.redstone_ore);
        if (rand.nextInt(3) == 0) {
            ItemStack other = rand.nextBoolean() ? MyrmexLoot.find("copper_ore", "oreCopper", 1)
                : rand.nextBoolean() ? new ItemStack(Blocks.gold_ore) : MyrmexLoot.find("silver_ore", "oreSilver", 1);
            if (other != null) ore = other;
        } else if (rand.nextInt(3) == 0) ore = new ItemStack(Blocks.diamond_ore);
        else if (rand.nextInt(2) == 0) {
            ItemStack other = rand.nextBoolean() ? new ItemStack(Blocks.emerald_ore)
                : MyrmexLoot.find("sapphire_ore", "oreSapphire", 1);
            if (other != null) ore = other;
        }
        Block block = Block.getBlockFromItem(ore.getItem());
        if (block != Blocks.air) put(
            a,
            b,
            c,
            block,
            ore.getItem()
                .getMetadata(ore.getItemDamage()));
    }

    private static Block bones() {
        Block bone = Block.getBlockFromName("etfuturum:bone");
        return bone == null || bone == Blocks.air ? Blocks.quartz_block : bone;
    }

    // Quartz pillars and bone blocks turn the same way: 0 upright, 1 and 2 along or across. Quartz counts from 2.
    private void bone(Part p, int a, int b, int c, int axis) {
        if (!within(p, a, b, c)) return;
        Block bone = bones();
        put(a, b, c, bone, bone == Blocks.quartz_block ? 2 + axis : axis * 4);
    }

    private void skeleton(Part p, int a, int b, int c) {
        if (!MyrmexBlocks.nest(w.getBlock(a, b - 1, c))) return;
        boolean along = rand.nextBoolean();
        int step = rand.nextBoolean() ? 1 : -1, tall = rand.nextInt(2), length = rand.nextBoolean() ? 5 : 7;
        for (int i = 0; i < length; i++) {
            int i1 = a + (along ? i * step : 0), k1 = c + (along ? 0 : i * step);
            bone(p, i1, b, k1, along ? 1 : 2);
            if (i % 2 == 0) continue;
            for (int side = -1; side <= 1; side += 2) {
                int dx = along ? 0 : side, dz = along ? side : 0, across = along ? 2 : 1;
                bone(p, i1 + dx, b, k1 + dz, across);
                for (int up = 1; up < tall + 2; up++) bone(p, i1 + dx * 2, b + up, k1 + dz * 2, 0);
                bone(p, i1 + dx, b + tall + 2, k1 + dz, across);
            }
        }
    }

    private void cocoon(int a, int b, int c, boolean pantry) {
        Block block = MyrmexBlocks.cocoon[color];
        if (!Content.active(block)) return;
        w.setBlock(a, b, c, block, 0, 2);
        if (!(w.getTileEntity(a, b, c) instanceof IInventory chest)) return;
        if (pantry) MyrmexLoot.food(chest, rand, jungle);
        else MyrmexLoot.trash(chest, rand);
    }

    private void treasure(Part p, int a, int b, int c) {
        Block pile = Block.getBlockFromName(
            industries.angelic.mobrewindiceandfire.CommonProxy.ID
                + (rand.nextBoolean() ? ":gold_pile" : ":silver_pile"));
        if (pile == null || pile == Blocks.air || !Content.active(pile)) pile = null;
        if (pile != null) {
            put(a, b, c, pile, 7);
            b++;
        }
        if (pile != null) for (int[] way : WAYS) {
            int i = a + way[0], k = c + way[1], h = b - 1;
            for (int down = 0; down < 3 && w.isAirBlock(i, h - 1, k); down++) h--;
            if (within(p, i, h, k) && w.isAirBlock(i, h, k) && solid(i, h - 1, k)) put(i, h, k, pile, rand.nextInt(7));
        }
        if (rand.nextInt(3) != 0 || !w.isAirBlock(a, b, c)) return;
        w.setBlock(a, b, c, Blocks.chest, 2 + rand.nextInt(4), 2);
        if (w.getTileEntity(a, b, c) instanceof IInventory chest) MyrmexLoot.treasure(chest, rand);
    }

    /** The first cell with a floor under it at or below a point. */
    private int ground(int a, int b, int c) {
        int low = Math.max(1, b - 12);
        while (b < Habitat.ceiling(w) - 2 && w.getBlock(a, b, c)
            .getMaterial()
            .blocksMovement()) b++;
        while (b > low && !w.getBlock(a, b - 1, c)
            .getMaterial()
            .blocksMovement()) b--;
        return b;
    }

    private void populate() {
        Hive hive = MyrmexHives.get(w)
            .found(x, ground(x, y, z), z, jungle);
        for (int[] room : rooms) {
            int kind = switch (room[0]) {
                case QUEEN -> -1;
                case FOOD -> MyrmexHives.FOOD;
                case NURSERY -> MyrmexHives.NURSERY;
                case -1 -> MyrmexHives.SURFACE;
                case -2 -> MyrmexHives.BOTTOM;
                default -> MyrmexHives.MISC;
            };
            if (kind >= 0) hive.add(new Room(kind, room[1], ground(room[1], room[2], room[3]), room[3], room[4]));
        }
        if (founder == null) spawn(hive, 4, 1);
        else {
            founder.setPositionAndUpdate(x + .5, hive.y, z + .5);
            founder.initialize(jungle, hive, 2);
        }
        spawn(hive, 0, founder == null ? 4 + rand.nextInt(3) : 3);
        if (founder != null) return;
        spawn(hive, 1, 2 + rand.nextInt(2));
        spawn(hive, 3, rand.nextInt(2));
    }

    private void spawn(Hive hive, int caste, int count) {
        for (int i = 0; i < count; i++) {
            EntityMyrmex m = EntityMyrmex.create(w, caste);
            m.initialize(jungle, hive, 2);
            // Spread them out so they aren't pushed into the walls. The queen's place is the middle.
            double angle = rand.nextDouble() * Math.PI * 2, far = caste == 4 ? 0 : 4;
            double a = x + .5 + Math.sin(angle) * far, c = z + .5 + Math.cos(angle) * far;
            m.setLocationAndAngles(
                a,
                ground(MathHelper.floor_double(a), hive.y + 1, MathHelper.floor_double(c)),
                c,
                rand.nextInt(360),
                0);
            m.func_110163_bv();
            w.spawnEntityInWorld(m);
        }
    }
}
