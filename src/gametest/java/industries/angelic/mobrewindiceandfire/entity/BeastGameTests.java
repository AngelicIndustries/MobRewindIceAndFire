package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;

/** The walkers and swimmers on Behavioral's brains. */
public final class BeastGameTests {

    private BeastGameTests() {}

    /** A world without players stops moving anything after a minute, and the tests before may have had none. */
    static void awake(TestContext t) {
        t.always("the world runs", () -> {
            t.world()
                .resetUpdateEntityTick();
            return true;
        });
    }

    static void steady(TestContext t, EntityLiving mob) {
        awake(t);
        t.always(
            "its brain runs",
            () -> !t.brain(mob)
                .hasFailed());
        t.always(
            "nothing but its motor turns it",
            () -> t.brain(mob)
                .foreignWrites() == 0);
    }

    static void night(TestContext t) {
        long time = t.world()
            .getWorldTime();
        t.world()
            .setWorldTime(18000);
        t.onEnd(
            () -> t.world()
                .setWorldTime(time));
    }

    private static void hunts(TestContext t, EntityLiving mob) {
        night(t);
        TestPlayer prey = t.player("Prey", 0, 9)
            .undying();
        steady(t, mob);
        t.sequence()
            .waitUntil("it hits the player", prey::wasHurt, 380)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a troll walks up to a player and strikes")
    public static void trollStrikes(TestContext t) {
        hunts(t, t.spawn(EntityTroll::new, 0, 0));
    }

    @GameTest(timeout = 400, description = "a troll goes for villagers")
    public static void trollHuntsVillagers(TestContext t) {
        night(t);
        EntityVillager prey = t.spawn(EntityVillager::new, 0, 7);
        // One that runs may stay ahead for long.
        prey.addPotionEffect(
            new net.minecraft.potion.PotionEffect(net.minecraft.potion.Potion.moveSlowdown.id, 400, 6));
        EntityTroll troll = t.spawn(EntityTroll::new, 0, 0);
        steady(t, troll);
        t.sequence()
            .waitUntil("it hurts the villager", () -> prey.getHealth() < prey.getMaxHealth(), 380)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a hydra walks up to a pig and bites it")
    public static void hydraBites(TestContext t) {
        EntityPig prey = t.spawn(EntityPig::new, 0, 9);
        EntityHydra hydra = t.spawn(EntityHydra::new, 0, 0);
        steady(t, hydra);
        t.sequence()
            .waitUntil("it hurts the pig", () -> prey.getHealth() < prey.getMaxHealth(), 380)
            .succeed();
    }

    @GameTest(timeout = 500, description = "a hydra led away walks back to its lair")
    public static void hydraReturnsHome(TestContext t) {
        EntityHydra hydra = t.spawn(EntityHydra::new, 9, 0);
        hydra.setHomeArea((int) Math.floor(hydra.posX) - 18, (int) hydra.posY, (int) Math.floor(hydra.posZ), 12);
        steady(t, hydra);
        t.sequence()
            .waitUntil("it is home", hydra::isWithinHomeDistanceCurrentPosition, 480)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a dread thrall attacks a player")
    public static void thrallAttacks(TestContext t) {
        hunts(t, t.spawn(EntityDread.Thrall::new, 0, 0));
    }

    @GameTest(timeout = 400, description = "a dread ghoul attacks a player")
    public static void ghoulAttacks(TestContext t) {
        hunts(t, t.spawn(EntityDread.Ghoul::new, 0, 0));
    }

    @GameTest(timeout = 400, description = "a dread beast attacks a player")
    public static void beastAttacks(TestContext t) {
        hunts(t, t.spawn(EntityDread.Beast::new, 0, 0));
    }

    @GameTest(timeout = 400, description = "a lich shoots skulls and raises minions that share its target")
    public static void lichCasts(TestContext t) {
        night(t);
        TestPlayer prey = t.player("Prey", 0, 9)
            .undying();
        EntityDreadLich lich = t.spawn(EntityDreadLich::new, 0, 0);
        steady(t, lich);
        t.sequence()
            .waitUntil("it raises a minion", () -> lich.minions() > 0, 250)
            .waitUntil("a player is hurt", prey::wasHurt, 140)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a minion walks back to its lich")
    public static void minionFollowsLich(TestContext t) {
        EntityDreadLich lich = t.spawn(EntityDreadLich::new, -8, 0);
        EntityDread.Thrall thrall = t.spawn(EntityDread.Thrall::new, 8, 0);
        thrall.follow(lich);
        steady(t, thrall);
        t.sequence()
            .waitUntil("it comes", () -> thrall.getDistanceSqToEntity(lich) < 64, 380)
            .succeed();
    }

    @GameTest(timeout = 600, description = "a knight mounts a horse and rides it at a player")
    public static void knightRides(TestContext t) {
        night(t);
        EntityHorse horse = t.spawn(EntityDreadHorse::new, 0, 4);
        EntityDread.Knight knight = t.spawn(EntityDread.Knight::new, 0, 0);
        steady(t, knight);
        TestPlayer[] prey = new TestPlayer[1];
        t.sequence()
            .waitUntil("it mounts", () -> knight.ridingEntity == horse, 200)
            .then(
                () -> prey[0] = t.player("Prey", 0, -9)
                    .undying())
            .waitUntil("it hits the player", () -> prey[0].wasHurt(), 350)
            .then(() -> t.check(knight.ridingEntity == horse, "it fights on foot"))
            .succeed();
    }

    @GameTest(timeout = 600, description = "a knight rides a plain horse just the same")
    public static void knightRidesAnyHorse(TestContext t) {
        night(t);
        EntityHorse horse = t.spawn(EntityHorse::new, 0, 3);
        EntityDread.Knight knight = t.spawn(EntityDread.Knight::new, 0, 0);
        steady(t, knight);
        TestPlayer[] prey = new TestPlayer[1];
        t.sequence()
            .waitUntil("it mounts", () -> knight.ridingEntity == horse, 200)
            .then(
                () -> prey[0] = t.player("Prey", 0, -9)
                    .undying())
            .waitUntil("it hits the player", () -> prey[0].wasHurt(), 350)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a sea serpent swims about under water")
    public static void serpentSwims(TestContext t) {
        t.fill(-10, 0, -10, 10, 7, 10, Blocks.water);
        EntitySeaSerpent mob = t.spawnAt(EntitySeaSerpent::new, 0, 3, 0, false);
        steady(t, mob);
        double x = mob.posX, z = mob.posZ;
        t.sequence()
            .waitUntil("it goes somewhere", () -> mob.getDistance(x, mob.posY, z) > 4 && mob.isInWater(), 380)
            .succeed();
    }

    @GameTest(timeout = 500, description = "a sea serpent bites a swimming pig")
    public static void serpentBites(TestContext t) {
        t.fill(-10, 0, -10, 10, 7, 10, Blocks.water);
        EntityPig prey = t.spawnAt(EntityPig::new, 0, 5, 7, false);
        EntitySeaSerpent mob = t.spawnAt(EntitySeaSerpent::new, 0, 3, -5, false);
        steady(t, mob);
        t.sequence()
            .waitUntil("it hurts the pig", () -> prey.getHealth() < prey.getMaxHealth(), 480)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a myrmex swarmer flies to its summoner's side")
    public static void swarmerFlies(TestContext t) {
        EntityPlayer owner = t.player("Owner", 0, 9)
            .entity();
        EntityMyrmex mob = t.spawn(EntityMyrmex.Swarmer::new, 0, 0);
        mob.summon(owner);
        t.sequence()
            .waitUntil("it comes", () -> mob.flying() && mob.getDistanceSqToEntity(owner) < 16, 280)
            .succeed();
    }

    @GameTest(timeout = 700, description = "a royal myrmex flies up from open ground")
    public static void royalFlies(TestContext t) {
        EntityMyrmex mob = t.spawn(EntityMyrmex.Royal::new, 0, 0);
        double y = mob.posY;
        t.sequence()
            .waitUntil("it flies", () -> mob.flying() && mob.posY > y + 2, 680)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a scuttler walks up to a player and strikes")
    public static void scuttlerAttacks(TestContext t) {
        hunts(t, t.spawn(EntityDread.Scuttler::new, 0, 0));
    }

    @GameTest(timeout = 400, description = "a myrmex soldier attacks a stranger")
    public static void soldierAttacks(TestContext t) {
        hunts(t, t.spawn(EntityMyrmex.Soldier::new, 0, 0));
    }

    @GameTest(timeout = 400, description = "a swarmer goes for what hurt its summoner")
    public static void swarmerDefendsItsSummoner(TestContext t) {
        EntityPlayer owner = t.player("Owner", 0, 4)
            .undying()
            .entity();
        EntityPig foe = t.spawnVanilla(EntityPig::new, 0, 8);
        EntityMyrmex mob = t.spawn(EntityMyrmex.Swarmer::new, 0, 0);
        mob.summon(owner);
        steady(t, mob);
        t.sequence()
            .then(() -> owner.setRevengeTarget(foe))
            .waitUntil("it stings", () -> foe.getHealth() < foe.getMaxHealth(), 350)
            .succeed();
    }

    private static MyrmexHives.Hive hive(TestContext t) {
        return MyrmexHives.get(t.world())
            .found((int) Math.floor(t.x(0)), (int) t.y(0), (int) Math.floor(t.z(0)), false);
    }

    @GameTest(timeout = 700, description = "a myrmex worker carries food to the hive's chest")
    public static void workerStoresFood(TestContext t) {
        MyrmexHives.Hive hive = hive(t);
        t.world()
            .setBlock(hive.x + 5, hive.y, hive.z - 4, Blocks.chest);
        EntityMyrmex mob = t.spawn(EntityMyrmex.Worker::new, 0, 0);
        mob.initialize(false, hive, 2);
        steady(t, mob);
        EntityItem food = new EntityItem(t.world(), t.x(-5), t.y(0) + .2, t.z(3), new ItemStack(Items.cooked_beef));
        t.world()
            .spawnEntityInWorld(food);
        TileEntityChest chest = (TileEntityChest) t.world()
            .getTileEntity(hive.x + 5, hive.y, hive.z - 4);
        t.sequence()
            .waitUntil("it picks the food up", () -> mob.getHeldItem() != null, 300)
            .waitUntil("the food is in the chest", () -> chest.getStackInSlot(0) != null, 350)
            .then(() -> t.check(mob.getHeldItem() == null, "it still holds food"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "a sentinel hides under open sky and comes out to fight")
    public static void sentinelHides(TestContext t) {
        EntityMyrmex mob = t.spawn(EntityMyrmex.Sentinel::new, 0, 0);
        steady(t, mob);
        EntityPig[] foe = new EntityPig[1];
        t.sequence()
            .waitUntil("it hides", mob::hidden, 100)
            .then(() -> {
                foe[0] = t.spawnVanilla(EntityPig::new, 0, 5);
                mob.setAttackTarget(foe[0]);
            })
            .waitUntil("it strikes", () -> foe[0].getHealth() < foe[0].getMaxHealth(), 180)
            .then(() -> t.check(!mob.hidden(), "it fights in hiding"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "a soldier goes to a worker without an escort")
    public static void soldierEscorts(TestContext t) {
        EntityMyrmex worker = t.spawn(EntityMyrmex.Worker::new, 0, 9);
        EntityMyrmex mob = t.spawn(EntityMyrmex.Soldier::new, 0, -6);
        t.sequence()
            .waitUntil("it is with the worker", () -> mob.getDistanceSqToEntity(worker) < 25, 280)
            .succeed();
    }
}
