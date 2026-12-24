package industries.angelic.mobrewindiceandfire.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ChestGenHooks;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.block.DragonBlocks;
import industries.angelic.mobrewindiceandfire.block.DreadSpawner;
import industries.angelic.mobrewindiceandfire.block.DreadStone;
import industries.angelic.mobrewindiceandfire.block.GhostChest;
import industries.angelic.mobrewindiceandfire.block.Wildlife;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.world.Structures;
import industries.angelic.mobrewindiceandfire.world.Structures.Kind;

/** Dens, roosts, lairs, mausoleums and graveyards, and the blocks that come with them. */
public final class StructuresGameTests {

    private static final int REACH = 64;

    private StructuresGameTests() {}

    /** A place far from the arenas, with its chunks loaded and what was built there counted. */
    private static final class Site {

        final WorldServer w;
        final int x, y, z;
        final Map<Block, Integer> blocks = new HashMap<>();
        final List<IInventory> chests = new ArrayList<>();
        final List<String> cages = new ArrayList<>();

        Site(TestContext t, int far) {
            w = t.world();
            x = MathHelper.floor_double(t.x(0));
            z = MathHelper.floor_double(t.z(0)) + far;
            for (int i = -REACH >> 4; i <= (REACH >> 4) + 1; i++)
                for (int k = -REACH >> 4; k <= (REACH >> 4) + 1; k++) w.getChunkProvider()
                    .loadChunk((x >> 4) + i, (z >> 4) + k);
            y = w.getTopSolidOrLiquidBlock(x, z);
        }

        void count() {
            for (int i = -REACH; i <= REACH; i++) for (int k = -REACH; k <= REACH; k++) for (int j = 1; j < 110; j++) {
                Block b = w.getBlock(x + i, j, z + k);
                blocks.merge(b, 1, Integer::sum);
                if (b instanceof BlockChest) chests.add((IInventory) w.getTileEntity(x + i, j, z + k));
                if (w.getTileEntity(x + i, j, z + k) instanceof TileEntityMobSpawner cage) cages.add(
                    cage.func_145881_a()
                        .getEntityNameToSpawn());
            }
        }

        int of(String name) {
            return blocks.getOrDefault(Block.getBlockFromName(CommonProxy.ID + ":" + name), 0);
        }

        <E extends Entity> List<E> mobs(Class<E> type) {
            return w.getEntitiesWithinAABB(
                type,
                AxisAlignedBB.getBoundingBox(x - REACH, 0, z - REACH, x + REACH, 200, z + REACH));
        }

        int filled() {
            int filled = 0;
            for (IInventory chest : chests)
                for (int i = 0; i < chest.getSizeInventory(); i++) if (chest.getStackInSlot(i) != null) {
                    filled++;
                    break;
                }
            return filled;
        }
    }

    @GameTest(timeout = 60, description = "a den is a wide stone cavern with a hoard, ores and one sleeping dragon")
    public static void den(TestContext t) {
        for (Element e : Element.values()) {
            Site s = new Site(t, 2000 + 200 * e.ordinal());
            for (int i = -34; i <= 34; i++) for (int k = -34; k <= 34; k++)
                for (int j = 5; j < 75; j++) s.w.setBlock(s.x + i, j, s.z + k, Blocks.stone, 0, 0);
            t.check(
                Structures.place(s.w, new Random(5), Kind.DEN, e, s.x, 38, s.z),
                "a " + e.name + " den should be built");
            s.count();
            int walls = s.of(new String[] { "charred", "frozen", "crackled" }[e.ordinal()] + "_stone");
            t.check(walls > 3000, "its walls should be of its element, found " + walls);
            t.check(s.chests.size() > 2, "it should have several chests, found " + s.chests.size());
            t.check(s.filled() == s.chests.size(), "every chest should have something in it");
            t.check(s.blocks.getOrDefault(Blocks.iron_ore, 0) + s.blocks.getOrDefault(Blocks.coal_ore, 0) > 5, "ores");
            List<EntityIafDragon> dragons = s.mobs(EntityIafDragon.class);
            t.check(dragons.size() == 1, "one dragon should live there, found " + dragons.size());
            EntityIafDragon dragon = dragons.get(0);
            t.check(dragon.asleep() && dragon.element == e, "it should be asleep and of the right element");
            t.check(s.w.isAirBlock(s.x, 39, s.z), "there should be room in the middle");
            dragon.setDead();
        }
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "a roost is a wide bowl of scorched ground with burnt trees and a dragon")
    public static void roost(TestContext t) {
        for (Element e : Element.values()) {
            Site s = new Site(t, 3000 + 200 * e.ordinal());
            Block turf = s.w.getBlock(s.x, s.y - 1, s.z);
            for (int k = -5; k <= 5; k += 10)
                for (int j = 0; j < 5; j++) s.w.setBlock(s.x + 6, s.y + j, s.z + k, Blocks.log, 0, 2);
            t.check(
                Structures.place(s.w, new Random(7), Kind.ROOST, e, s.x, s.y, s.z),
                "a " + e.name + " roost should be built");
            s.count();
            int ground = 0;
            for (DragonBlocks.Kind kind : DragonBlocks.Kind.values())
                ground += s.blocks.getOrDefault(DragonBlocks.get(e, kind), 0);
            t.check(ground > 300, "it should have ground of its element, found " + ground);
            t.check(s.blocks.getOrDefault(Blocks.log, 0) == 0, "no tree should be left in the middle");
            t.check(s.filled() == s.chests.size(), "every chest should have something in it");
            List<EntityIafDragon> dragons = s.mobs(EntityIafDragon.class);
            t.check(dragons.size() == 1 && dragons.get(0).element == e, "one dragon should live there");
            t.check(s.w.getBlock(s.x + 60, s.y - 1, s.z) == turf, "land far away should be left alone");
            dragons.get(0)
                .setDead();
        }
        t.sequence()
            .succeed();
    }

    @GameTest(
        timeout = 60,
        description = "a mausoleum has two floors, 13 spawners and 18 chests whichever way it faces")
    public static void mausoleum(TestContext t) {
        for (int seed = 0; seed < 4; seed++) {
            Site s = new Site(t, 4000 + 200 * seed);
            t.check(
                Structures.place(s.w, new Random(seed * 77), Kind.MAUSOLEUM, null, s.x, s.y, s.z),
                "it should be built");
            s.count();
            t.check(s.cages.size() == 13, "13 spawners, found " + s.cages.size());
            for (String mob : s.cages) t.check(mob.startsWith(CommonProxy.ID + ".dread_"), "spawner of " + mob);
            t.check(s.chests.size() == 18, "18 chests, found " + s.chests.size());
            t.check(s.filled() == 18, "every chest should have something in it");
            t.check(s.of("dreadwood_planks_lock") == 1, "one keyhole");
            t.check(s.of("dread_stone_bricks_cracked") > 50 && s.of("dread_stone_stairs") > 50, "bricks and stairs");
        }
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "a graveyard has haunted soil, graves and one haunted chest")
    public static void graveyard(TestContext t) {
        Site s = new Site(t, 5000);
        t.check(Structures.place(s.w, new Random(3), Kind.GRAVEYARD, null, s.x, s.y, s.z), "it should be built");
        s.count();
        t.check(s.of("graveyard_soil") == 14, "14 soil, found " + s.of("graveyard_soil"));
        t.check(s.chests.size() == 1 && s.of("ghost_chest") == 1 && s.filled() == 1, "one haunted chest with loot");
        t.check(s.blocks.getOrDefault(Blocks.stonebrick, 0) > 40, "walls and graves");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "a hydra cave is a hollow mound with its hydra")
    public static void hydraCave(TestContext t) {
        Site s = new Site(t, 5400);
        for (int i = -20; i <= 20; i++) for (int k = -20; k <= 20; k++)
            for (int j = Math.max(1, s.y - 6); j < s.y; j++) s.w.setBlock(s.x + i, j, s.z + k, Blocks.dirt, 0, 2);
        t.check(Structures.place(s.w, new Random(3), Kind.HYDRA_CAVE, null, s.x, s.y, s.z), "it should be built");
        List<EntityHydra> hydras = s.mobs(EntityHydra.class);
        t.check(hydras.size() == 1, "one hydra should live there");
        hydras.get(0)
            .setDead();
        t.check(s.w.isAirBlock(s.x, s.y + 2, s.z), "it should be hollow");
        int roof = 0;
        for (int i = -5; i <= 5; i++) for (int k = -5; k <= 5; k++)
            for (int j = 3; j < 10; j++) if (s.w.getBlock(s.x + i, s.y + j, s.z + k) == Blocks.grass) {
                roof++;
                break;
            }
        t.check(roof > 60, "it should have a grass roof, found " + roof);
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "a flock of 4 to 7 birds settles and stays")
    public static void flock(TestContext t) {
        Site s = new Site(t, 5800);
        Wildlife.flock(s.w, new Random(2), s.x, s.z);
        List<EntityStymphalianBird> birds = s.mobs(EntityStymphalianBird.class);
        t.check(birds.size() >= 4 && birds.size() <= 7, "4 to 7 birds, found " + birds.size());
        for (EntityStymphalianBird bird : birds) {
            t.check(!bird.canDespawn(), "they should stay");
            bird.setDead();
        }
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "dens stand apart from each other, as often as the settings say")
    public static void separation(TestContext t) {
        WorldServer w = t.world();
        List<int[]> dens = new ArrayList<>();
        int side = 260;
        for (int x = 100; x < 100 + side; x++) for (int z = 100; z < 100 + side; z++)
            if (Structures.stands(w, Kind.DEN, x, z)) dens.add(new int[] { x, z });
        for (int[] a : dens) for (int[] b : dens) {
            int dx = 16 * (a[0] - b[0]), dz = 16 * (a[1] - b[1]);
            t.check(
                a == b || dx * dx + dz * dz > Config.dangerSeparation * Config.dangerSeparation,
                "two dens are closer than " + Config.dangerSeparation);
        }
        t.check(dens.size() > 40, "there should be dens, found " + dens.size());
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 20, description = "every loot table is read from the original")
    public static void loot(TestContext t) {
        Random r = new Random(1);
        for (String table : new String[] { "fire_dragon_female_cave", "ice_dragon_male_cave", "lightning_dragon_roost",
            "graveyard", "mausoleum_chest", "hydra_cave" }) {
            ChestGenHooks hooks = ChestGenHooks.getInfo(CommonProxy.ID + ":" + table);
            int items = hooks.getItems(r).length;
            t.check(items > 8, table + " should have many entries, found " + items);
            for (int i = 0; i < 50; i++) {
                ItemStack stack = hooks.getOneItem(r);
                t.check(stack != null && stack.getItem() != null, table + " gave nothing");
            }
        }
        t.sequence()
            .succeed();
    }

    @GameTest(
        timeout = 60,
        description = "whoever opens a cursed chest is attacked by its ghost, and it gives a signal")
    public static void ghostChest(TestContext t) {
        BeastGameTests.night(t);
        t.setBlock(0, 0, 3, GhostChest.chest);
        int x = MathHelper.floor_double(t.x(0)), y = MathHelper.floor_double(t.y(0)),
            z = MathHelper.floor_double(t.z(3));
        TestPlayer robber = t.player("Robber", 0, 0)
            .undying();
        EntityPlayerMP p = robber.entity();
        IInventory chest = (IInventory) t.world()
            .getTileEntity(x, y, z);
        chest.openInventory();
        List<EntityGhost> ghosts = t.world()
            .getEntitiesWithinAABB(EntityGhost.class, p.boundingBox.expand(16, 16, 16));
        t.check(ghosts.size() == 1, "one ghost should come out, found " + ghosts.size());
        t.check(
            ghosts.get(0)
                .getAttackTarget() == p,
            "it should go for the robber");
        t.check(
            GhostChest.chest.isProvidingWeakPower(t.world(), x, y, z, 2) == 1,
            "an open chest should give a signal");
        chest.closeInventory();
        t.check(GhostChest.chest.isProvidingWeakPower(t.world(), x, y, z, 2) == 0, "a closed one should not");
        t.sequence()
            .waitUntil("the robber is hit", () -> p.getHealth() < p.getMaxHealth() || p.hurtTime > 0, 55)
            .succeed();
    }

    @GameTest(
        timeout = 40,
        description = "a dread key takes the dreadwood gate away, and natural dreadstone can't be mined")
    public static void dreadLock(TestContext t) {
        WorldServer w = t.world();
        Block planks = Block.getBlockFromName(CommonProxy.ID + ":dreadwood_planks"),
            lock = Block.getBlockFromName(CommonProxy.ID + ":dreadwood_planks_lock"),
            bricks = Block.getBlockFromName(CommonProxy.ID + ":dread_stone_bricks");
        for (int i = -1; i <= 1; i++)
            for (int j = 0; j <= 2; j++) t.setBlock(i, j, 3, i == 0 && j == 1 ? lock : planks);
        t.setBlock(2, 0, 3, bricks);
        TestPlayer thief = t.player("Keyholder", 0, 0);
        EntityPlayerMP p = thief.entity();
        int x = MathHelper.floor_double(t.x(0)), y = MathHelper.floor_double(t.y(0)),
            z = MathHelper.floor_double(t.z(3));
        t.check(bricks.getBlockHardness(w, x + 2, y, z) < 0, "natural bricks can't be broken");
        w.setBlockMetadataWithNotify(x + 2, y, z, 4, 2);
        t.check(bricks.getBlockHardness(w, x + 2, y, z) == 8, "placed ones can");
        lock.onBlockActivated(w, x, y + 1, z, p, 2, 0, 0, 0);
        t.check(w.getBlock(x, y + 1, z) == lock, "it should not open without a key");
        p.inventory.setInventorySlotContents(p.inventory.currentItem, new ItemStack(CommonProxy.dreadKey));
        p.capabilities.isCreativeMode = false;
        lock.onBlockActivated(w, x, y + 1, z, p, 2, 0, 0, 0);
        t.check(w.isAirBlock(x, y + 1, z) && w.isAirBlock(x + 1, y + 2, z), "the gate should be gone");
        t.check(w.getBlock(x + 2, y, z) == bricks, "the walls should stay");
        t.check(p.getHeldItem() == null, "the key should be used up");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 400, description = "a dread spawner lets out the dread on dreadstone")
    public static void dreadSpawner(TestContext t) {
        BeastGameTests.night(t);
        Block stone = Block.getBlockFromName(CommonProxy.ID + ":dread_stone_tile");
        t.fill(-6, -1, -6, 6, -1, 6, stone);
        t.setBlock(0, 0, 0, Block.getBlockFromName(CommonProxy.ID + ":dread_spawner"));
        int x = MathHelper.floor_double(t.x(0)), y = MathHelper.floor_double(t.y(0)),
            z = MathHelper.floor_double(t.z(0));
        DreadSpawner.fill(
            t.world()
                .getTileEntity(x, y, z),
            "dread_thrall");
        TestPlayer p = t.player("Bait", 0, 9)
            .undying();
        t.check(DreadStone.is(stone), "dreadstone");
        t.sequence()
            .waitUntil(
                "a thrall appears",
                () -> !t.world()
                    .getEntitiesWithinAABB(EntityDread.class, p.entity().boundingBox.expand(24, 8, 24))
                    .isEmpty(),
                390)
            .succeed();
    }
}
