package industries.angelic.mobrewindiceandfire.entity;

import java.util.function.Function;

import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.nimblespiders.common.entity.mob.SpiderClimber;

/** Dread scuttlers and myrmex on walls and ceilings, run with {@code -PwithNimble}. */
public final class ClimberGameTests {

    private ClimberGameTests() {}

    private static void climbs(TestContext t, Function<World, ? extends EntityLiving> factory) {
        BeastGameTests.night(t);
        t.fill(3, 0, -1, 5, 5, 1, Blocks.stone);
        TestPlayer player = t.player("Perched", 4, 0)
            .undying();
        player.entity()
            .setPosition(t.x(4), t.y(6), t.z(0));
        EntityLiving mob = t.spawn(factory, -6, 0);
        BeastGameTests.steady(t, mob);
        boolean[] wall = new boolean[1];
        t.always("measuring", () -> {
            wall[0] |= SpiderClimber.get(mob).orientationNormal.y < .5;
            return true;
        });
        t.sequence()
            .then(() -> mob.setAttackTarget(player.entity()))
            .waitUntil("it hits the player on the tower", player::wasHurt, 700)
            .then(() -> t.check(wall[0], "it never walked on the wall"))
            .succeed();
    }

    @GameTest(timeout = 800, description = "a dread scuttler climbs a tower and hits the player on it")
    public static void scuttlerClimbs(TestContext t) {
        climbs(t, EntityDread.Scuttler::new);
    }

    @GameTest(timeout = 800, description = "a myrmex soldier climbs a tower and hits the player on it")
    public static void soldierClimbs(TestContext t) {
        climbs(t, EntityMyrmex.Soldier::new);
    }

    @GameTest(timeout = 800, description = "a myrmex queen climbs a tower and hits the player on it")
    public static void queenClimbs(TestContext t) {
        climbs(t, EntityMyrmex.Queen::new);
    }
}
