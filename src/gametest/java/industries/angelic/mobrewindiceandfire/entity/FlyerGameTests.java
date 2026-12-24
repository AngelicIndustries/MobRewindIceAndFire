package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;

/** The flyers on Behavioral's brains and flight. */
public final class FlyerGameTests {

    private FlyerGameTests() {}

    @GameTest(timeout = 400, description = "a stymphalian bird takes off and hits a player with its feathers")
    public static void birdShedsFeathers(TestContext t) {
        TestPlayer prey = t.player("Prey", 0, 9)
            .undying();
        EntityStymphalianBird bird = t.spawn(EntityStymphalianBird::new, 0, 0);
        BeastGameTests.steady(t, bird);
        t.sequence()
            .waitUntil("it takes off", bird::isFlying, 200)
            .waitUntil("it hits the player", prey::wasHurt, 180)
            .succeed();
    }

    @GameTest(timeout = 700, description = "a bird left alone flies about and lands again")
    public static void birdFliesAndLands(TestContext t) {
        EntityStymphalianBird bird = t.spawnAt(EntityStymphalianBird::new, 0, 6, 0, false);
        BeastGameTests.steady(t, bird);
        double x = bird.posX, z = bird.posZ;
        bird.setFlying(true);
        t.sequence()
            .waitUntil("it lands", () -> !bird.isFlying() && bird.onGround, 580)
            .then(() -> t.check(bird.getDistance(x, bird.posY, z) > 2, "it went nowhere"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "birds flee whoever killed one of theirs")
    public static void birdsFleeTheVictor(TestContext t) {
        EntityPlayer victor = t.player("Victor", 0, 3)
            .undying()
            .entity();
        EntityStymphalianBird dies = t.spawn(EntityStymphalianBird::new, 0, 0);
        EntityStymphalianBird mate = t.spawn(EntityStymphalianBird::new, 3, 0);
        BeastGameTests.steady(t, mate);
        t.sequence()
            .waitTicks(2)
            .then(() -> dies.attackEntityFrom(DamageSource.causePlayerDamage(victor), 1000))
            .waitUntil("the other gets away", () -> mate.getDistanceSqToEntity(victor) > 144, 120)
            .then(() -> t.check(mate.isVictor(victor) && mate.getAttackTarget() == null, "it fights the victor"))
            .succeed();
    }

    @GameTest(timeout = 500, description = "a ghost charges a player through a wall")
    public static void ghostHauntsThroughWalls(TestContext t) {
        long time = t.world()
            .getWorldTime();
        t.world()
            .setWorldTime(18000);
        t.onEnd(
            () -> t.world()
                .setWorldTime(time));
        t.fill(-4, 0, 4, 4, 4, 4, Blocks.stone);
        TestPlayer prey = t.player("Haunted", 0, 8)
            .undying();
        EntityGhost ghost = t.spawn(EntityGhost::new, 0, 0);
        BeastGameTests.steady(t, ghost);
        t.sequence()
            .waitUntil("it strikes", prey::wasHurt, 450)
            .succeed();
    }

    @GameTest(timeout = 200, description = "a ghost fades by day and stands still")
    public static void ghostFadesByDay(TestContext t) {
        t.player("Watcher", 0, 6)
            .undying();
        EntityGhost ghost = t.spawn(EntityGhost::new, 0, 0);
        BeastGameTests.steady(t, ghost);
        double[] at = new double[2];
        t.sequence()
            .waitUntil("it fades", () -> ghost.fade() > 30, 60)
            .then(() -> {
                at[0] = ghost.posX;
                at[1] = ghost.posZ;
            })
            .waitUntil("it is gone", ghost::isInvisible, 100)
            .then(() -> t.check(ghost.getDistance(at[0], ghost.posY, at[1]) < .5, "it drifted off"))
            .succeed();
    }

    @GameTest(timeout = 400, description = "a tame pixie flies round a wall to its owner")
    public static void pixieFollowsRoundAWall(TestContext t) {
        t.fill(-5, 0, 4, 5, 5, 4, Blocks.stone);
        EntityPlayer owner = t.player("Owner", 0, 9)
            .entity();
        EntityPixie pixie = t.spawn(EntityPixie::new, 0, 0);
        BeastGameTests.steady(t, pixie);
        pixie.tame(owner);
        t.sequence()
            .waitUntil("it comes", () -> pixie.getDistanceSqToEntity(owner) < 17, 380)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a pixie flutters about above the ground")
    public static void pixieFlutters(TestContext t) {
        EntityPixie pixie = t.spawn(EntityPixie::new, 0, 0);
        BeastGameTests.steady(t, pixie);
        double x = pixie.posX, z = pixie.posZ;
        t.sequence()
            .waitUntil("it goes somewhere", () -> pixie.getDistance(x, pixie.posY, z) > 2 && pixie.posY > t.y(.5), 280)
            .succeed();
    }

    @GameTest(timeout = 900, description = "a hippogryph left alone flies about and lands again")
    public static void hippogryphFliesAndLands(TestContext t) {
        EntityHippogryph mob = t.spawn(EntityHippogryph::new, 0, 0);
        BeastGameTests.steady(t, mob);
        t.sequence()
            .waitTicks(2)
            .then(() -> mob.fly(true))
            .waitUntil("it flies", () -> mob.airborne() && mob.posY > t.y(3), 100)
            .waitUntil("it lands", () -> !mob.airborne() && mob.onGround, 700)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a hippogryph gets at prey and hurts it")
    public static void hippogryphHunts(TestContext t) {
        EntityHippogryph mob = t.spawn(EntityHippogryph::new, 0, 0);
        EntityPig pig = t.spawn(EntityPig::new, 0, 9);
        BeastGameTests.steady(t, mob);
        t.sequence()
            .waitTicks(2)
            .then(() -> mob.setAttackTarget(pig))
            .waitUntil("it hurts the pig", () -> pig.getHealth() < pig.getMaxHealth(), 200)
            .succeed();
    }

    @GameTest(timeout = 500, description = "an amphithere told to follow goes to its owner on foot or in the air")
    public static void amphithereFollows(TestContext t) {
        EntityPlayer owner = t.player("Owner", 0, 3)
            .entity();
        EntityAmphithere mob = t.spawn(EntityAmphithere::new, 0, 0);
        BeastGameTests.steady(t, mob);
        mob.tame(owner);
        owner.setSneaking(true);
        mob.interact(owner);
        mob.interact(owner);
        owner.setPosition(t.x(0), t.y(0), t.z(16));
        t.sequence()
            .waitUntil("it comes on foot", () -> mob.getDistanceSqToEntity(owner) < 20, 200)
            .then(() -> {
                mob.fly(true);
                owner.setPosition(t.x(0), t.y(0), t.z(-14));
            })
            .waitUntil("it comes through the air", () -> mob.getDistanceSqToEntity(owner) < 120, 200)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a wild amphithere shot in the air comes down")
    public static void amphithereShotDown(TestContext t) {
        EntityAmphithere mob = t.spawnAt(EntityAmphithere::new, 0, 12, 0, false);
        BeastGameTests.steady(t, mob);
        mob.fly(true);
        t.sequence()
            .waitTicks(10)
            .then(() -> {
                t.check(mob.airborne() && mob.posY > t.y(6), "it isn't flying");
                mob.attackEntityFrom(new DamageSource("arrow").setProjectile(), 1);
            })
            .waitUntil("it drops", () -> !mob.airborne() && mob.onGround, 60)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a tame dragon goes for the zombie its owner hits")
    public static void dragonHuntsMonsters(TestContext t) {
        EntityIafDragon mob = t.spawn(EntityIafDragon.FireDragon::new, 0, -6);
        mob.growTo(35, true);
        mob.setTamed(true);
        EntityZombie zombie = t.spawn(EntityZombie::new, 0, 6);
        zombie.setCurrentItemOrArmor(4, new ItemStack(Items.iron_helmet));
        t.always(
            "its brain runs",
            () -> !t.brain(mob)
                .hasFailed());
        TestPlayer owner = t.player("Hunter", 2, 6)
            .undying();
        mob.tame(owner.entity());
        float[] left = new float[1];
        t.sequence()
            .waitTicks(5)
            .then(() -> {
                owner.attack(zombie);
                left[0] = zombie.getHealth();
            })
            .waitUntil("it hurts the zombie", () -> zombie.getHealth() < left[0], 330)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a hippocampus swims about under water")
    public static void hippocampusSwims(TestContext t) {
        t.fill(-8, 0, -8, 8, 5, 8, Blocks.water);
        EntityHippocampus mob = t.spawnAt(EntityHippocampus::new, 0, 2, 0, false);
        BeastGameTests.steady(t, mob);
        double x = mob.posX, z = mob.posZ;
        t.sequence()
            .waitUntil("it goes somewhere", () -> mob.getDistance(x, mob.posY, z) > 3 && mob.isInWater(), 280)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a cockatrice stares down a player who looks at it")
    public static void cockatriceStares(TestContext t) {
        TestPlayer prey = t.player("Gazer", 0, 9)
            .undying();
        EntityPlayer p = prey.entity();
        p.rotationYaw = p.rotationYawHead = 180;
        EntityCockatrice mob = t.spawn(EntityCockatrice::new, 0, 0);
        BeastGameTests.steady(t, mob);
        t.sequence()
            .waitUntil("it stares", () -> mob.gazeTarget() == p.getEntityId(), 200)
            .then(() -> t.check(p.isPotionActive(Potion.wither), "the stare does nothing"))
            .succeed();
    }
}
