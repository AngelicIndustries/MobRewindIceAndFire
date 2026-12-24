package industries.angelic.mobrewindiceandfire.entity;

import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;

import industries.angelic.behavioral.gametest.CrowdCost;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.MyrmexNet;
import industries.angelic.mobrewindiceandfire.MyrmexTrades;
import industries.angelic.mobrewindiceandfire.block.MyrmexBlocks;
import industries.angelic.mobrewindiceandfire.block.MyrmexNest;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex.Caste;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Room;

public final class MyrmexGameTests {

    private static int next, far = 1000;

    /** A colony's mix of castes. */
    private static EntityMyrmex colony(World w) {
        int[] castes = { 0, 0, 1, 0, 3, 0, 1, 0, 2, 0 };
        return EntityMyrmex.create(w, castes[next++ % castes.length]);
    }

    @GameTest(timeout = CrowdCost.TIMEOUT, description = "seventy mixed myrmex in a fight")
    public static void colonyCrowdCost(TestContext t) {
        CrowdCost.check(t, 70, 3, MyrmexGameTests::colony);
    }

    @GameTest(timeout = CrowdCost.TIMEOUT, description = "seventy workers in a fight")
    public static void workerCrowdCost(TestContext t) {
        CrowdCost.check(t, 70, 3, w -> EntityMyrmex.create(w, Caste.WORKER.ordinal()));
    }

    // Nothing to eat, no way in, no cocoon to fill: every search comes up empty.
    @GameTest(timeout = CrowdCost.TIMEOUT, description = "seventy members of one hive at a loss for work")
    public static void homeCrowdCost(TestContext t) {
        Hive hive = hive(t, 0);
        hive.add(new Room(MyrmexHives.FOOD, hive.x + 40, hive.y, hive.z, 0));
        hive.add(new Room(MyrmexHives.NURSERY, hive.x - 40, hive.y, hive.z, 0));
        hive.add(new Room(MyrmexHives.BOTTOM, hive.x, hive.y - 3, hive.z + 40, 0));
        hive.add(new Room(MyrmexHives.SURFACE, hive.x, hive.y, hive.z + 60, 0));
        CrowdCost.check(t, 70, 3, w -> {
            EntityMyrmex m = colony(w);
            m.initialize(false, hive, 2);
            if (next % 3 == 0) m.setCurrentItemOrArmor(0, new ItemStack(Items.apple));
            return m;
        });
        // The player is a friend, so nobody has anything to do.
        for (Object o : t.world().playerEntities) hive.adjust((EntityPlayer) o, 60);
    }

    private static Hive hive(TestContext t, int dx) {
        return MyrmexHives.get(t.world())
            .found((int) Math.floor(t.x(dx)), (int) t.y(0), (int) Math.floor(t.z(0)), false);
    }

    private static void rule(TestContext t, String rule, String value) {
        String was = t.world()
            .getGameRules()
            .getGameRuleStringValue(rule);
        t.world()
            .getGameRules()
            .setOrCreateGameRule(rule, value);
        t.always(rule, () -> {
            t.world()
                .getGameRules()
                .setOrCreateGameRule(rule, value);
            return true;
        });
        t.onEnd(
            () -> t.world()
                .getGameRules()
                .setOrCreateGameRule(rule, was));
    }

    private static void hour(TestContext t, int[] hour) {
        long was = t.world()
            .getWorldTime();
        t.always("time", () -> {
            t.world()
                .setWorldTime(hour[0]);
            t.world().skylightSubtracted = t.world()
                .calculateSkylightSubtracted(1);
            return true;
        });
        t.onEnd(
            () -> t.world()
                .setWorldTime(was));
    }

    /** Solid ground far from the other tests, 40 deep. Returns its middle's offset. */
    private static int ground(TestContext t, int radius) {
        int off = far += 300;
        World w = t.world();
        int x = (int) Math.floor(t.x(off)), z = (int) Math.floor(t.z(0));
        // Loading a chunk again takes it off the list of those to unload.
        t.always("loaded", () -> load(t, x, z, radius));
        load(t, x, z, radius);
        for (int i = -radius; i <= radius; i++) for (int k = -radius; k <= radius; k++)
            for (int y = 4; y < 42; y++) w.setBlock(x + i, y, z + k, y == 41 ? Blocks.sand : Blocks.sandstone, 0, 2);
        return off;
    }

    private static boolean load(TestContext t, int x, int z, int radius) {
        for (int a = (x - radius >> 4) - 2; a <= (x + radius >> 4) + 2; a++)
            for (int b = (z - radius >> 4) - 2; b <= (z + radius >> 4) + 2; b++)
                t.world().theChunkProviderServer.loadChunk(a, b);
        return true;
    }

    private static int count(World w, Hive hive, int radius, Predicate<Block> test) {
        int n = 0;
        for (int i = -radius; i <= radius; i++) for (int k = -radius; k <= radius; k++)
            for (int y = 2; y < 50; y++) if (test.test(w.getBlock(hive.x + i, y, hive.z + k))) n++;
        return n;
    }

    private static int kinds(Hive hive, int kind) {
        int n = 0;
        for (Room room : hive.rooms()) if (room.kind == kind) n++;
        return n;
    }

    @GameTest(timeout = 3000, description = "a queen digs a nest, and her workers go out by day and in by night")
    public static void queenDigsNest(TestContext t) {
        rule(t, "mobGriefing", "true");
        int[] hour = { 6000 };
        hour(t, hour);
        int off = ground(t, 72);
        t.player("Watcher", off + 30, 30)
            .undying();
        EntityMyrmex queen = t.spawnAt(EntityMyrmex.Queen::new, off, 42 - t.y(0), 0, false);
        queen.initialize(false, null, 2);
        EntityMyrmex[] worker = new EntityMyrmex[1];
        t.sequence()
            .waitUntil("she digs", () -> queen.move == EntityMyrmex.DIG, 200)
            .waitUntil("the nest stands", () -> queen.hive() != null, 100)
            .then(() -> {
                Hive hive = queen.hive();
                t.check(queen.posY < 38 && !queen.sky(), "she is still up at " + queen.posY);
                t.check(
                    kinds(hive, MyrmexHives.FOOD) == 1 && kinds(hive, MyrmexHives.NURSERY) == 1
                        && kinds(hive, MyrmexHives.SURFACE) == 1
                        && kinds(hive, MyrmexHives.BOTTOM) == 1,
                    "rooms " + hive.rooms()
                        .size());
                t.check(hive.capacity() == 27, "capacity " + hive.capacity());
                int workers = 0;
                for (Object o : t.world().loadedEntityList)
                    if (o instanceof EntityMyrmex.Worker w && w.hive() == hive) {
                        workers++;
                        worker[0] = w;
                    }
                t.check(workers == 3, workers + " workers");
            })
            .waitUntil("a worker is out", () -> worker[0].sky(), 1200)
            .then(() -> hour[0] = 18000)
            .waitUntil(
                "it is home",
                () -> queen.hive()
                    .inside(worker[0]),
                1300)
            .succeed();
    }

    @GameTest(timeout = 2500, description = "a full hive has its rooms, residents and stores")
    public static void fullHive(TestContext t) {
        int off = ground(t, 100);
        World w = t.world();
        int x = (int) Math.floor(t.x(off)), z = (int) Math.floor(t.z(0));
        MyrmexHives all = MyrmexHives.get(w);
        t.check(MyrmexNest.place(w, new Random(5), x, 24, z, true), "not placed");
        Hive hive = all.nearest(x, 24, z, true, 20);
        int[] mobs = new int[6];
        for (Object o : w.loadedEntityList)
            if (o instanceof EntityMyrmex m && m.getDistanceSq(x, 20, z) < 400) mobs[m.caste.ordinal()]++;
        t.check(mobs[4] == 1 && mobs[0] >= 4 && mobs[1] >= 2, "residents " + java.util.Arrays.toString(mobs));
        t.check(
            kinds(hive, MyrmexHives.FOOD) >= 1 && kinds(hive, MyrmexHives.NURSERY) >= 1
                && kinds(hive, MyrmexHives.SURFACE) >= 1
                && kinds(hive, MyrmexHives.SURFACE) == kinds(hive, MyrmexHives.BOTTOM),
            "rooms");
        for (Room room : hive.rooms()) t.check(
            !w.getBlock(room.x, room.y, room.z)
                .getMaterial()
                .blocksMovement() && w.getBlock(room.x, room.y - 1, room.z)
                    .getMaterial()
                    .blocksMovement(),
            "no floor in room " + room.kind + " at " + room.x + " " + room.y + " " + room.z);
        int lights = count(w, hive, 90, b -> b == MyrmexBlocks.light[1]);
        int cocoons = count(w, hive, 90, b -> b == MyrmexBlocks.cocoon[1]);
        t.check(lights > 20 && cocoons > 0, lights + " strands, " + cocoons + " cocoons");
        t.sequence()
            .succeed();
    }

    /** A small walled nursery and pantry on the flat, without tunnels. */
    private static Hive yard(TestContext t) {
        Hive hive = hive(t, 0);
        hive.add(new Room(MyrmexHives.FOOD, hive.x + 9, hive.y, hive.z, 0));
        hive.add(new Room(MyrmexHives.NURSERY, hive.x - 9, hive.y, hive.z, 0));
        return hive;
    }

    private static EntityMyrmex member(TestContext t, Hive hive, int caste, double dx, double dz) {
        EntityMyrmex m = t.spawn(w -> EntityMyrmex.create(w, caste), dx, dz);
        m.initialize(false, hive, 2);
        return m;
    }

    @GameTest(timeout = 900, description = "a worker harvests a plant and stores it in a cocoon")
    public static void workerHarvests(TestContext t) {
        rule(t, "mobGriefing", "true");
        hour(t, new int[] { 6000 });
        Hive hive = yard(t);
        t.world()
            .setBlock(hive.x + 9, hive.y, hive.z + 2, MyrmexBlocks.cocoon[0]);
        t.setBlock(-4, 0, 5, Blocks.melon_block);
        EntityMyrmex mob = member(t, hive, 0, 0, 0);
        MyrmexBlocks.Cocoon cocoon = (MyrmexBlocks.Cocoon) t.world()
            .getTileEntity(hive.x + 9, hive.y, hive.z + 2);
        t.sequence()
            .waitUntil("it holds melon", () -> mob.getHeldItem() != null, 400)
            .waitUntil("the cocoon has it", () -> cocoon.getStackInSlot(0) != null, 450)
            .then(
                () -> t.check(
                    cocoon.getStackInSlot(0)
                        .getItem() == Items.melon && mob.getHeldItem() == null,
                    "wrong goods"))
            .succeed();
    }

    @GameTest(timeout = 700, description = "a worker carries a larva to the nursery")
    public static void workerNurses(TestContext t) {
        Hive hive = yard(t);
        EntityMyrmex mob = member(t, hive, 0, 2, 0), baby = member(t, hive, 0, 7, 4);
        baby.initialize(false, hive, 0);
        t.sequence()
            .waitUntil("it picks the larva up", () -> baby.ridingEntity == mob, 300)
            .waitUntil("the larva is in the nursery", () -> baby.ridingEntity == null && !mob.lost(baby), 400)
            .then(() -> t.check(baby.isEntityAlive() && baby.posX < t.x(-4), "lost on the way at " + baby.posX))
            .succeed();
    }

    @GameTest(timeout = 700, description = "a sentinel grabs, holds and lets go")
    public static void sentinelGrabs(TestContext t) {
        EntityMyrmex mob = t.spawn(EntityMyrmex.Sentinel::new, 0, 0);
        EntityCow[] cow = new EntityCow[1];
        t.always("another cow", () -> {
            if (cow[0] == null || !cow[0].isEntityAlive()) {
                cow[0] = t.spawnVanilla(EntityCow::new, 0, 3);
                cow[0].getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.maxHealth)
                    .setBaseValue(200);
                cow[0].setHealth(200);
            }
            if (mob.getAttackTarget() == null) mob.setAttackTarget(cow[0]);
            return true;
        });
        float[] before = new float[1];
        t.sequence()
            .waitUntil("it grabs", () -> cow[0].ridingEntity == mob, 500)
            .then(() -> before[0] = cow[0].getHealth())
            .waitTicks(25)
            .then(
                () -> t.check(
                    cow[0].ridingEntity == mob && cow[0].getHealth() < before[0]
                        && mob.getDistanceSqToEntity(cow[0]) < 9,
                    "it doesn't hold and nibble"))
            .then(() -> {
                for (int i = 0; i < 40 && cow[0].ridingEntity != null; i++) {
                    mob.hurtResistantTime = 0;
                    mob.setHealth(60);
                    mob.attackEntityFrom(DamageSource.generic, 10);
                }
                t.check(cow[0].ridingEntity == null, "it never lets go");
            })
            .succeed();
    }

    @GameTest(timeout = 500, description = "a queen's sting poisons and throws")
    public static void queenStings(TestContext t) {
        EntityMyrmex queen = t.spawn(EntityMyrmex.Queen::new, 0, 0);
        queen.initialize(false, hive(t, 0), 2);
        EntityCow cow = t.spawnVanilla(EntityCow::new, 0, 3);
        cow.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.maxHealth)
            .setBaseValue(400);
        cow.setHealth(400);
        queen.setAttackTarget(cow);
        t.sequence()
            .waitUntil("poison", () -> cow.isPotionActive(Potion.poison), 400)
            .waitUntil("thrown", () -> cow.posY > t.y(2), 20)
            .succeed();
    }

    @GameTest(timeout = 300, description = "myrmex hunt animals but not monsters")
    public static void hunts(TestContext t) {
        EntityMyrmex mob = t.spawn(EntityMyrmex.Soldier::new, 0, 0);
        EntityPig pig = t.spawnVanilla(EntityPig::new, 0, 8);
        t.spawnVanilla(net.minecraft.entity.monster.EntityCreeper::new, 3, 0);
        t.sequence()
            .waitUntil("a target", () -> mob.getAttackTarget() != null, 250)
            .then(() -> t.check(mob.getAttackTarget() == pig, "wrong target " + mob.getAttackTarget()))
            .succeed();
    }

    @GameTest(timeout = 200, description = "a hurt member calls its hive on the attacker")
    public static void hiveDefends(TestContext t) {
        Hive hive = hive(t, 0);
        EntityMyrmex hurt = member(t, hive, 0, 0, 0), guard = member(t, hive, 1, 12, 0);
        EntityPlayer foe = t.player("Foe", -4, 0)
            .undying()
            .entity();
        hive.adjust(foe, 60);
        t.sequence()
            .waitTicks(20)
            .then(() -> {
                t.check(guard.getAttackTarget() == null, "hostile to a friend");
                hive.adjust(foe, -50);
                hurt.attackEntityFrom(DamageSource.causePlayerDamage(foe), 1);
            })
            .waitUntil("the guard comes", () -> guard.getAttackTarget() == foe, 60)
            .succeed();
    }

    @GameTest(description = "a nest saved by an earlier version keeps its chest, members and size")
    public static void oldHiveLoads(TestContext t) {
        World w = t.world();
        int x = (int) Math.floor(t.x(0)), y = (int) t.y(0), z = (int) Math.floor(t.z(0));
        w.setBlock(x, y - 1, z - 1, MyrmexItems.shell[0]);
        w.setBlock(x + 5, y, z - 4, Blocks.chest);
        NBTTagCompound row = new NBTTagCompound(), n = new NBTTagCompound(), scores = new NBTTagCompound();
        row.setString("ID", "old-" + x);
        row.setInteger("X", x);
        row.setInteger("Y", y);
        row.setInteger("Z", z);
        row.setBoolean("Reproduces", true);
        scores.setInteger("someone", 40);
        row.setTag("Scores", scores);
        NBTTagList list = new NBTTagList();
        list.appendTag(row);
        n.setTag("Hives", list);
        MyrmexHives data = new MyrmexHives("test");
        data.readFromNBT(n);
        Hive hive = data.lookup("old-" + x);
        t.check(hive != null && hive.capacity() == 36, "capacity");
        hive.remember(w);
        t.check(
            kinds(hive, MyrmexHives.FOOD) == 1 && kinds(hive, MyrmexHives.NURSERY) == 1
                && kinds(hive, MyrmexHives.SURFACE) == 1
                && hive.stores(w)
                    .size() == 1,
            "rooms not recognized");
        hive.rename("Hex");
        hive.founder("me");
        NBTTagCompound again = new NBTTagCompound();
        data.writeToNBT(again);
        MyrmexHives copy = new MyrmexHives("copy");
        copy.readFromNBT(again);
        Hive same = copy.lookup(hive.id);
        t.check(
            same.rooms()
                .size() == 4 && same.name()
                    .equals("Hex")
                && same.capacity() == 36
                && same.reproduces(),
            "lost on reload");
        w.setBlockToAir(x + 5, y, z - 4);
        t.sequence()
            .succeed();
    }

    @GameTest(description = "a staff edits only its own colony's rooms, and only for a friend")
    public static void staff(TestContext t) {
        Hive hive = hive(t, 0);
        EntityPlayer p = t.player("Keeper", 0, 0)
            .entity();
        ItemStack staff = new ItemStack(MyrmexItems.staff[0]);
        p.inventory.setInventorySlotContents(p.inventory.currentItem, staff);
        MyrmexItems.bind(p, staff, hive);
        t.check(!staff.hasTagCompound(), "bound for a stranger");
        hive.adjust(p, 80);
        MyrmexItems.bind(p, staff, hive);
        t.check(MyrmexNet.held(p) == hive, "not bound");
        NBTTagCompound n = new NBTTagCompound();
        n.setString("ID", hive.id);
        n.setString("Do", "add");
        n.setInteger("Kind", MyrmexHives.FOOD);
        n.setIntArray("At", new int[] { hive.x + 3, hive.y, hive.z });
        MyrmexNet.request(p, n);
        MyrmexNet.request(p, n);
        t.check(
            hive.rooms()
                .size() == 1,
            "rooms after adding one twice");
        n.setIntArray("At", new int[] { hive.x + 300, hive.y, hive.z });
        MyrmexNet.request(p, n);
        t.check(
            hive.rooms()
                .size() == 1,
            "added from afar");
        hive.adjust(p, -30);
        n.setString("Do", "delete");
        n.setIntArray("At", new int[] { hive.x + 3, hive.y, hive.z });
        MyrmexNet.request(p, n);
        t.check(
            hive.rooms()
                .size() == 1,
            "a stranger deleted a room");
        hive.adjust(p, 30);
        MyrmexNet.request(p, n);
        t.check(
            hive.rooms()
                .isEmpty(),
            "not deleted");
        n.setString("Do", "breed");
        n.setBoolean("On", false);
        MyrmexNet.request(p, n);
        t.check(!hive.reproduces(), "still breeding");
        t.sequence()
            .succeed();
    }

    @GameTest(description = "each caste has trades, and they survive a save")
    public static void trades(TestContext t) {
        for (int caste = 0; caste < 5; caste++) for (int jungle = 0; jungle < 2; jungle++) {
            EntityMyrmex m = EntityMyrmex.create(t.world(), caste);
            m.initialize(jungle == 1, null, 2);
            MerchantRecipeList list = MyrmexTrades.offers(m, new Random(3));
            t.check(list.size() >= 5 && list.size() <= 8, m.caste + " has " + list.size());
            for (Object o : list) {
                MerchantRecipe r = (MerchantRecipe) o;
                t.check(
                    r.getItemToBuy()
                        .getItem() == MyrmexItems.resin[jungle]
                        || r.getItemToSell()
                            .getItem() == MyrmexItems.resin[jungle],
                    "no resin in a trade of " + m.caste);
            }
            m.setRecipes(list);
            NBTTagCompound n = new NBTTagCompound();
            m.writeEntityToNBT(n);
            EntityMyrmex copy = EntityMyrmex.create(t.world(), caste);
            copy.readEntityFromNBT(n);
            t.check(
                copy.getRecipes(null)
                    .size() == list.size(),
                "trades lost");
        }
        t.sequence()
            .succeed();
    }

    @GameTest(description = "cocoons stack goods, save them and spill them once")
    public static void cocoon(TestContext t) {
        World w = t.world();
        int x = (int) Math.floor(t.x(0)), y = (int) t.y(0), z = (int) Math.floor(t.z(0));
        w.setBlock(x, y, z, MyrmexBlocks.cocoon[1]);
        MyrmexBlocks.Cocoon store = (MyrmexBlocks.Cocoon) w.getTileEntity(x, y, z);
        store.take(new ItemStack(Items.apple, 40));
        store.take(new ItemStack(Items.apple, 40));
        t.check(store.getStackInSlot(0).stackSize == 64 && store.getStackInSlot(1).stackSize == 16, "not stacked");
        NBTTagCompound n = new NBTTagCompound();
        store.writeToNBT(n);
        MyrmexBlocks.Cocoon copy = (MyrmexBlocks.Cocoon) TileEntity.createAndLoadEntity(n);
        t.check(copy.getStackInSlot(1).stackSize == 16, "not saved");
        w.setBlockToAir(x, y, z);
        int apples = 0;
        for (Object o : w.getEntitiesWithinAABB(
            EntityItem.class,
            net.minecraft.util.AxisAlignedBB.getBoundingBox(x - 3, y - 3, z - 3, x + 4, y + 4, z + 4)))
            apples += ((EntityItem) o).getEntityItem().stackSize;
        t.check(apples == 80, apples + " apples");
        w.setBlock(x, y + 3, z, Blocks.stone);
        w.setBlock(x, y + 2, z, MyrmexBlocks.light[0]);
        w.setBlock(x, y + 1, z, MyrmexBlocks.light[0]);
        w.setBlockToAir(x, y + 3, z);
        t.sequence()
            .waitUntil("strands fall", () -> w.isAirBlock(x, y + 1, z) && w.isAirBlock(x, y + 2, z), 20)
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "a sentinel in a hive goes away from others to hide, and saves that it hides")
    public static void sentinelSavesHiding(TestContext t) {
        EntityMyrmex mob = t.spawn(EntityMyrmex.Sentinel::new, 0, 0);
        t.sequence()
            .waitUntil("it hides", mob::hidden, 200)
            .then(() -> {
                NBTTagCompound n = new NBTTagCompound();
                mob.writeEntityToNBT(n);
                EntityMyrmex copy = new EntityMyrmex.Sentinel(t.world());
                copy.readEntityFromNBT(n);
                t.check(copy.hidden(), "came out on reload");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a player a sentinel held stands on the ground after it is gone")
    public static void heldPlayerLands(TestContext t) {
        EntityPlayer p = t.player("Held", 3, 0)
            .undying()
            .entity();
        EntityMyrmex mob = t.spawn(EntityMyrmex.Sentinel::new, 0, 0);
        t.sequence()
            .waitTicks(5)
            .then(() -> p.mountEntity(mob))
            .waitTicks(5)
            .then(() -> {
                t.check(p.boundingBox.minY >= t.y(0), "held in the ground at " + p.boundingBox.minY);
                mob.setDead();
            })
            .waitTicks(40)
            .then(
                () -> t.check(
                    p.ridingEntity == null && p.boundingBox.minY >= t.y(0) - .01,
                    "in the ground at " + p.boundingBox.minY))
            .succeed();
    }

    @GameTest(timeout = 200, description = "a chasing myrmex keeps its pace on open floor")
    public static void chases(TestContext t) {
        EntityMyrmex mob = t.spawn(EntityMyrmex.Soldier::new, -10, 0);
        EntityPlayer p = t.player("Chased", 10, 0)
            .undying()
            .entity();
        double[] from = new double[1];
        t.always("above ground", () -> mob.boundingBox.minY > t.y(0) - .01 && mob.boundingBox.minY < t.y(1));
        t.sequence()
            .waitUntil("a target", () -> mob.getAttackTarget() == p, 40)
            .waitTicks(10)
            .then(() -> from[0] = mob.posX)
            .waitTicks(20)
            .then(() -> t.check(mob.posX - from[0] > 3, "20 ticks took it " + (mob.posX - from[0])))
            .waitUntil("it is there", () -> mob.getDistanceSqToEntity(p) < 9, 80)
            .succeed();
    }

    @GameTest(description = "every caste's rig has the joints its moves turn, and every move bends it and ends")
    public static void poses(TestContext t) {
        String[] rigs = { "Worker", "Soldier", "Royal", "Sentinel", "Queen" };
        for (int caste = 0; caste < 5; caste++) {
            EntityMyrmex m = EntityMyrmex.create(t.world(), caste);
            m.initialize(false, null, 2);
            CreaturePose rig = new CreaturePose("Myrmex" + rigs[caste], 0);
            for (String name : MyrmexPose.named(m)) rig.part(name);
            for (int move = 0; move <= EntityMyrmex.EGG; move++) {
                m.move = move;
                float bent = 0;
                for (int frame = 0; frame < Math.max(1, m.length()); frame++) {
                    m.frame = frame;
                    rig.setupAnim(m, 0, 0, m.ticksExisted, 0, 0);
                    for (JointTable.Joint j : rig.boxes.values()) {
                        t.check(
                            !Float.isNaN(j.rotateAngleX + j.rotateAngleY + j.rotateAngleZ + j.rotationPointY),
                            "not a number");
                        bent = Math.max(
                            bent,
                            Math.abs(j.rotateAngleX - j.rest(3)) + Math.abs(j.rotateAngleZ - j.rest(5)) + j.scaleX - 1);
                    }
                }
                boolean moves = move == EntityMyrmex.BITE || move == EntityMyrmex.STING
                    || caste == 3 && (move == EntityMyrmex.SLASH || move == EntityMyrmex.GRAB)
                    || caste == 4 && (move == EntityMyrmex.DIG || move == EntityMyrmex.EGG);
                if (moves) t.check(bent > .4, rigs[caste] + " doesn't move in " + move + ": " + bent);
            }
        }
        t.sequence()
            .succeed();
    }

    private static EntityMyrmex.Queen queenNear(World w, double x, double z, double far) {
        for (Object o : w.loadedEntityList) if (o instanceof EntityMyrmex.Queen q && q.isEntityAlive()
            && Math.abs(q.posX - x) < far
            && Math.abs(q.posZ - z) < far) return q;
        return null;
    }

    @GameTest(timeout = 3600, description = "royals of two hives fly out and mate, and the queen founds a hive")
    public static void royalsMate(TestContext t) {
        rule(t, "mobGriefing", "true");
        hour(t, new int[] { 6000 });
        World w = t.world();
        int off = ground(t, 125), x = (int) Math.floor(t.x(off)), z = (int) Math.floor(t.z(0));
        MyrmexHives all = MyrmexHives.get(w);
        EntityMyrmex[] royals = new EntityMyrmex[2];
        for (int i = 0; i < 2; i++) {
            Hive hive = all.found(x - 60 + 120 * i, 20, z, false);
            royals[i] = t.spawnAt(EntityMyrmex.Royal::new, off - 5 + 10 * i, 42 - t.y(0), 0, false);
            royals[i].initialize(false, hive, 2);
        }
        t.player("Witness", off, 12)
            .undying();
        t.sequence()
            .waitUntil("both fly", () -> royals[0].flying() && royals[1].flying(), 700)
            .waitUntil("a queen", () -> queenNear(w, x, z, 100) != null, 2000)
            .then(() -> t.check(royals[0].isDead && royals[1].isDead, "the pair lives on"))
            .waitUntil("her own hive", () -> {
                EntityMyrmex queen = queenNear(w, x, z, 100);
                return queen != null && queen.hive() != null
                    && queen.hive() != royals[0].hive()
                    && queen.hive() != royals[1].hive();
            }, 800)
            .succeed();
    }

    @GameTest(timeout = 700, description = "a queen under a roof lays an egg, which hatches into a larva of her hive")
    public static void queenLays(TestContext t) {
        int pregnant = Config.pregnantTicks, hatch = Config.eggTicks;
        Config.pregnantTicks = 100;
        Config.eggTicks = 100;
        t.onEnd(() -> {
            Config.pregnantTicks = pregnant;
            Config.eggTicks = hatch;
        });
        t.fill(-10, 6, -10, 10, 6, 10, Blocks.stone);
        Hive hive = yard(t);
        EntityMyrmex queen = member(t, hive, 4, 0, 0);
        EntityMyrmexEgg[] egg = new EntityMyrmexEgg[1];
        t.sequence()
            .waitUntil("an egg", () -> {
                for (Object o : t.world().loadedEntityList)
                    if (o instanceof EntityMyrmexEgg e && e.getDistanceSqToEntity(queen) < 100) egg[0] = e;
                return egg[0] != null;
            }, 300)
            .then(() -> t.check(egg[0].belongs(hive), "not hers"))
            .waitUntil("a larva", () -> {
                for (Object o : t.world().loadedEntityList)
                    if (o instanceof EntityMyrmex m && m.stage() == 0 && m.hive() == hive) return true;
                return false;
            }, 300)
            .succeed();
    }
}
