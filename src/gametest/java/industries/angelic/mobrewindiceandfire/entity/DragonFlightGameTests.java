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
}
