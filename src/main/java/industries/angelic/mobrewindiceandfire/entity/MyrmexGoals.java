package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex.Caste;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

/** What myrmex do: every caste fights, workers gather, soldiers guard them, royals and swarmers fly. */
final class MyrmexGoals {

    private static final NavProfile NAV = NavProfile.MODERN_WALKER
        .whenever(EntityMyrmex::flying, NavProfile.of(Free.flyer()));

    static final Behavior<EntityMyrmex> BEHAVIOR = Nimble.Host
        .climbs(
            Behavior.<EntityMyrmex>builder(
                Nodes.parallel(
                    "ai",
                    ModernGoals.<EntityMyrmex>targetSelector()
                        .add(1, "enemies", Enemies::new)
                        .build(),
                    ModernGoals.<EntityMyrmex>goalSelector()
                        .add(1, "float", p -> new FloatGoal<>(p, NAV))
                        .add(2, "court", Court::new)
                        .add(2, "gather", Gather::new)
                        .add(3, "fight", Fight::new)
                        .add(4, "store", Store::new)
                        .add(4, "fly", Fly::new)
                        .add(4, "leaveNest", LeaveNest::new)
                        .add(4, "guard", Guard::new)
                        .add(
                            5,
                            "wander",
                            p -> ModernGoals.onlyWhen(mob -> !mob.flying(), new RandomStrollGoal<>(p, NAV, .7)))
                        .build(),
                    ModernGoals.controls(EntityMyrmex::still))))
        .walk(WalkProfile.NATURAL)
        .motor(SwitchMotor.flying(EntityMyrmex::flying, SteerMotor.Profile.FLYER))
        .build();

    private MyrmexGoals() {}

    /** Ticks every tick, but checks whether to go on only every other: what it works on may be gone in between. */
    private abstract static class Task extends ModernGoal<EntityMyrmex> {

        /** When it looks for something to do again. A tick number would miss far mobs, which think every few ticks. */
        private int next;

        Task(String path, Flag... flags) {
            super(path, NAV);
            EnumSet<Flag> set = EnumSet.noneOf(Flag.class);
            for (Flag flag : flags) set.add(flag);
            setFlags(set);
        }

        final boolean due(int ticks) {
            if (mob.ticksExisted < next) return false;
            next = mob.ticksExisted + ticks;
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            navigation().stop();
            moveControl().stop();
        }
    }

    private static final class Enemies extends Task {

        private EntityLivingBase found;

        Enemies(String path) {
            super(path, Flag.TARGET);
        }

        @Override
        public boolean canUse() {
            // Others of its hive call it to their aid, too.
            found = mob.getAttackTarget();
            if (found != null && !mob.fights(found)) {
                mob.setAttackTarget(null);
                found = null;
            }
            if (found == null && !mob.busy() && due(10)) found = mob.findEnemy();
            return found != null;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.fights(mob.getAttackTarget());
        }

        @Override
        public void start() {
            mob.setAttackTarget(found);
        }

        @Override
        public void stop() {
            mob.setAttackTarget(null);
        }
    }

    private static final class Fight extends Task {

        Fight(String path) {
            super(path, Flag.MOVE, Flag.LOOK);
        }

        @Override
        public boolean canUse() {
            return !mob.busy() && mob.fights(mob.getAttackTarget());
        }

        @Override
        public void tick() {
            EntityLivingBase enemy = mob.getAttackTarget();
            if (!mob.fights(enemy)) return;
            mob.strike(enemy);
            lookControl().setLookAt(enemy, 30, 30);
            if (!due(5)) return;
            if (mob.flying())
                navigation().moveTo(enemy.posX, enemy.posY + enemy.height * .55, enemy.posZ, mob.flightPace());
            else navigation().moveTo(enemy, 1.15);
        }
    }

    /** Fetches resin gifts, and food for the hive. */
    private static final class Gather extends Task {

        private EntityItem item;

        Gather(String path) {
            super(path, Flag.MOVE);
        }

        @Override
        public boolean canUse() {
            if (mob.caste != Caste.WORKER || mob.hive() == null || mob.busy() || !due(8)) return false;
            item = mob.findGoods();
            return item != null;
        }

        @Override
        public boolean canContinueToUse() {
            return item != null && !item.isDead
                && !mob.busy()
                && item.getEntityItem().stackSize > 0
                && mob.getDistanceSqToEntity(item) <= 225;
        }

        @Override
        public void tick() {
            if (item == null || item.isDead) return;
            if (mob.getDistanceSqToEntity(item) <= 2) {
                mob.collect(item);
                item = null;
            } else if (due(8) && !navigation().moveTo(item.posX, item.posY, item.posZ, 1) || navigation().failed())
                item = null;
        }
    }

    /** Takes what it carries to the hive's chest. */
    private static final class Store extends Task {

        Store(String path) {
            super(path, Flag.MOVE);
        }

        @Override
        public boolean canUse() {
            return mob.caste == Caste.WORKER && !mob.busy() && mob.getHeldItem() != null && mob.pantry() != null;
        }

        @Override
        public void tick() {
            if (!canUse() || !due(10)) return;
            Hive hive = mob.hive();
            if (mob.getDistanceSq(hive.x + 5.5, hive.y, hive.z - 3.5) > 5)
                navigation().moveTo(hive.x + 5.5, hive.y, hive.z - 2.5, 1);
            else mob.store(mob.pantry());
        }
    }

    /** Escorts the nearest worker, unless one is within four blocks. */
    private static final class Guard extends Task {

        Guard(String path) {
            super(path, Flag.MOVE);
        }

        @Override
        public boolean canUse() {
            if (mob.caste != Caste.SOLDIER || mob.busy() || !due(40)) return false;
            EntityMyrmex worker = mob.strayWorker();
            return worker != null && navigation().moveTo(worker, 1);
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.busy() && navigation().isInProgress();
        }
    }

    /** Circles over its hive, or its summoner. */
    private static final class Fly extends Task {

        Fly(String path) {
            super(path, Flag.MOVE);
        }

        @Override
        public boolean canUse() {
            return mob.flying();
        }

        @Override
        public void tick() {
            Vec3 to = mob.flight != null ? mob.flight.course() : mob.course();
            moveControl().setWantedPosition(to.xCoord, to.yCoord, to.zCoord, mob.flightPace());
        }
    }

    /** A royal goes up to open sky, where it can take off. */
    private static final class LeaveNest extends Task {

        LeaveNest(String path) {
            super(path, Flag.MOVE);
        }

        @Override
        public boolean canUse() {
            Hive home = mob.hive();
            return mob.flight != null && home != null
                && mob.flight.grounded()
                && due(60)
                && navigation().moveTo(home.x + 5.5, home.y + 10, home.z + 5.5, 1);
        }

        @Override
        public boolean canContinueToUse() {
            return mob.flight.grounded() && navigation().isInProgress();
        }
    }

    private static final class Court extends Task {

        Court(String path) {
            super(path, Flag.MOVE, Flag.LOOK);
        }

        @Override
        public boolean canUse() {
            return mob.flight != null && mob.flight.courting();
        }

        @Override
        public void tick() {
            if (mob.flight.courting()) lookControl().setLookAt(mob.flight.partner(), 35, 30);
        }
    }
}
