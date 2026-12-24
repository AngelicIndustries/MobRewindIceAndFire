package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;

public final class DragonFlightGameTests {

    private DragonFlightGameTests() {}

    private static EntityIafDragon dragon(TestContext t, int days) {
        EntityIafDragon d = t.spawn(EntityIafDragon.FireDragon::new, 0, -17);
        d.growTo(days, true);
        d.setTamed(true);
        return d;
    }

    private static boolean detours() {
        try {
            Class.forName("industries.angelic.behavioral.entity.body.WingFlight")
                .getMethod("route", EntityLiving.class, Move.class, double.class);
            return true;
        } catch (ClassNotFoundException | NoSuchMethodException older) {
            return false;
        }
    }

    @GameTest
    public static void glass(TestContext t) {
        EntityIafDragon d = dragon(t, 62);
        d.setPosition(t.x(0), t.y(0), t.z(-8));
        d.renderYawOffset = d.rotationYaw = d.rotationYawHead = 0;
        t.fill(-24, 0, 0, 24, 18, 0, Blocks.glass);
        t.onEnd(() -> t.fill(-24, 0, 0, 24, 18, 0, Blocks.air));
        boolean launched = d.startWanderFlight(t.x(0), t.y(10), t.z(17));
        t.check(launched == detours(), "expected a detour or rejection on older Behavioral");
        if (!launched) {
            t.check(!d.airborne(), "took off on rejected route");
            t.sequence()
                .succeed();
            return;
        }
        t.always("crossed below the glass top", () -> Math.abs(d.posZ - t.z(0)) > 2 || d.posY >= t.y(19));
        t.sequence()
            .waitUntil("above wall", () -> d.posY >= t.y(19), 80)
            .waitUntil("past wall", () -> d.posZ >= t.z(15), 130)
            .waitUntil("landed", () -> !d.airborne() && d.onGround && d.posZ >= t.z(14), 145)
            .succeed();
    }

    @GameTest
    public static void blockedDestination(TestContext t) {
        EntityIafDragon d = dragon(t, 62);
        t.fill(-24, 0, 12, 24, 18, 12, Blocks.glass);
        t.onEnd(() -> t.fill(-24, 0, 12, 24, 18, 12, Blocks.air));
        t.check(!d.startWanderFlight(t.x(0), t.y(10), t.z(12)), "accepted destination in glass");
        t.check(!d.airborne(), "rejected trip still launched");
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void aroundPillar(TestContext t) {
        EntityIafDragon d = dragon(t, 35);
        t.fill(0, 0, 0, 0, 35, 0, Blocks.glass);
        t.onEnd(() -> t.fill(0, 0, 0, 0, 35, 0, Blocks.air));
        boolean launched = d.startWanderFlight(t.x(0), t.y(7), t.z(17));
        t.check(launched == detours(), "expected a side route or rejection on older Behavioral");
        if (!launched) {
            t.sequence()
                .succeed();
            return;
        }
        t.sequence()
            .waitUntil("turned aside", () -> Math.abs(d.posX - t.x(0)) > 6, 75)
            .waitUntil("returned to course", () -> d.getDistanceSq(t.x(0), t.y(7), t.z(17)) < 4, 120)
            .succeed();
    }

    @GameTest
    public static void park(TestContext t) {
        // Relative to (-54, 64, 14) in the inspection park. The destination is air but
        // does not leave enough room for a 62-day-old fire dragon to turn at the end.
        EntityIafDragon d = dragon(t, 62);
        d.setPosition(t.x(-12.587), t.y(0), t.z(24.6));
        d.renderYawOffset = d.rotationYaw = d.rotationYawHead = -159.05F;
        for (int z : new int[] { -21, -7, 17 }) {
            t.fill(-24, 0, z, 20, 18, z, Blocks.glass);
            t.onEnd(() -> t.fill(-24, 0, z, 20, 18, z, Blocks.air));
        }
        t.fill(-8, 0, -6, -8, 18, 16, Blocks.stonebrick);
        t.onEnd(() -> t.fill(-8, 0, -6, -8, 18, 16, Blocks.air));
        t.check(!d.startWanderFlight(t.x(11.5), t.y(10), t.z(-25.5)), "unsafe home waypoint accepted");
        t.check(!d.airborne(), "took off towards blocked home");
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void sealedCrossing(TestContext t) {
        EntityIafDragon d = dragon(t, 38);
        d.setPosition(t.x(17), t.y(0), t.z(3));
        t.fill(0, 0, -24, 0, 34, 24, Blocks.glass);
        t.onEnd(() -> t.fill(0, 0, -24, 0, 34, 24, Blocks.air));
        t.check(!d.startWanderFlight(t.x(-17), t.y(7), t.z(-3)), "accepted an impossible crossing");
        t.check(!d.airborne(), "launched into sealed wall");
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void newWall(TestContext t) {
        EntityIafDragon d = dragon(t, 38);
        t.check(d.startWanderFlight(t.x(0), t.y(7), t.z(17)), "clear trip refused");
        t.sequence()
            .waitTicks(8)
            .then(() -> t.fill(-20, 0, 0, 20, 14, 0, Blocks.glass))
            .waitUntil("landed on takeoff side", () -> !d.airborne() && d.onGround && d.posZ < t.z(0), 95)
            .succeed();
        t.onEnd(() -> t.fill(-20, 0, 0, 20, 14, 0, Blocks.air));
    }

    @GameTest(description = "a dead hatchling leaves its barding once")
    public static void hatchlingsLeaveTheirBarding(TestContext t) {
        EntityIafDragon d = dragon(t, 5);
        d.setCurrentItemOrArmor(2, new ItemStack(Items.iron_chestplate));
        d.attackEntityFrom(DamageSource.outOfWorld, 10000);
        int found = 0;
        for (EntityItem item : t.world()
            .getEntitiesWithinAABB(EntityItem.class, d.boundingBox.expand(4, 4, 4)))
            if (item.getEntityItem()
                .getItem() == Items.iron_chestplate) found++;
        t.check(d.isChild() && found == 1, "child=" + d.isChild() + " barding=" + found);
        t.sequence()
            .succeed();
    }

    @GameTest(description = "a player killed by a lich's thrall rises as another")
    public static void slainPlayersRise(TestContext t) {
        EntityDreadLich lich = t.spawn(EntityDreadLich::new, 0, 0);
        EntityDread killer = t.spawn(EntityDread.Thrall::new, 4, 0);
        killer.follow(lich);
        t.player("Victim", 8, 0)
            .entity()
            .attackEntityFrom(DamageSource.causeMobDamage(killer), 1000);
        int raised = 0;
        for (EntityDread mob : t.world()
            .getEntitiesWithinAABB(EntityDread.Thrall.class, lich.boundingBox.expand(16, 4, 16)))
            if (mob != killer && mob.serves(lich)) raised++;
        t.check(raised == 1, "raised " + raised);
        t.sequence()
            .succeed();
    }

    @GameTest(description = "the hit parts of a resting body follow it when it moves")
    public static void restingPartsFollow(TestContext t) {
        // Parts are placed on every other tick, by the entity's number: one of these two is moved in between.
        EntityTrollStatue statue = t.spawn(EntityTrollStatue::new, -6, 0),
            other = t.spawn(EntityTrollStatue::new, -10, 0);
        EntityIafDragon d = dragon(t, 62);
        d.setPosition(t.x(6), t.y(0), t.z(0));
        d.setSitting(true);
        net.minecraft.entity.Entity head = statue.getParts()[0], neck = d.getParts()[0];
        double[] before = new double[2];
        t.sequence()
            .waitTicks(40)
            .then(() -> {
                before[0] = head.posZ;
                before[1] = neck.posZ;
                statue.setPosition(statue.posX, statue.posY, statue.posZ + 3);
                other.setPosition(other.posX, other.posY, other.posZ + 3);
                d.setPosition(d.posX, d.posY, d.posZ + 3);
            })
            .waitTicks(2)
            .then(() -> {
                t.check(Math.abs(head.posZ - before[0] - 3) < .01, "statue left its head behind");
                t.check(Math.abs(other.getParts()[0].posZ - head.posZ) < .01, "the other left its head behind");
                t.check(Math.abs(neck.posZ - before[1] - 3) < .5, "dragon left its neck behind");
            })
            .succeed();
    }
}
