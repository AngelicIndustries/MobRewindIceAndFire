package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;
import java.util.function.Predicate;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;

/** What the mounts have in common when nobody rides them. */
final class MountGoals {

    private MountGoals() {}

    abstract static class MountGoal<E extends Mount> extends ModernGoal<E> {

        MountGoal(String path) {
            super(path, Mount.NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            halt();
        }

        protected final void halt() {
            navigation().stop();
            moveControl().stop();
        }

        /** Straight there through air or water, in blocks a tick. */
        protected final void go(double x, double y, double z, double speed) {
            moveControl().setWantedPosition(x, y, z, mob.pace(speed));
        }

        protected final void descend() {
            go(mob.posX, mob.posY - 3, mob.posZ, .2);
        }
    }

    /** Told to stay: comes down and sits. */
    static class Stay<E extends Mount> extends MountGoal<E> {

        Stay(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return mob.isSitting();
        }

        @Override
        public void start() {
            halt();
            mob.setAttackTarget(null);
        }

        @Override
        public void tick() {
            if (mob.airborne()) descend();
        }
    }

    /** Comes down to its mate, and after three seconds near it they breed. */
    static final class Court<E extends Mount> extends MountGoal<E> {

        private Mount mate;
        private int nextLook, near;

        Court(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            if (!mob.isInLove() || !mob.airborne() && mob.ticksExisted < nextLook) return false;
            nextLook = mob.ticksExisted + 10;
            mate = null;
            double reach = mob.matingReach(), best = Double.MAX_VALUE, across = Math.max(8, reach);
            for (Object o : mob.worldObj
                .getEntitiesWithinAABB(mob.getClass(), mob.boundingBox.expand(across, Math.max(4, reach), across))) {
                Mount other = (Mount) o;
                double distance = mob.getDistanceSqToEntity(other);
                if (distance < best && willing(other) && mob.canEntityBeSeen(other)) {
                    best = distance;
                    mate = other;
                }
            }
            return mate != null || mob.airborne();
        }

        private boolean willing(Mount other) {
            return mob.canMateWith(other) && other.riddenByEntity == null && other.isEntityAlive();
        }

        @Override
        public boolean canContinueToUse() {
            if (!mob.isInLove()) return false;
            double across = Math.max(8, mob.matingReach()) + 2;
            return mate == null ? mob.airborne() : willing(mate) && mob.getDistanceSqToEntity(mate) < across * across;
        }

        @Override
        public void start() {
            near = 0;
        }

        @Override
        public void tick() {
            if (mob.airborne()) {
                descend();
                return;
            }
            if (mate == null) return;
            double distance = mob.getDistanceSqToEntity(mate), reach = mob.matingReach();
            if (distance < reach * reach) {
                if (near == 0) near = mob.ticksExisted;
                else if (mob.ticksExisted - near >= 60) {
                    mob.breed(mate);
                    mob.setGrowingAge(6000);
                    mate.setGrowingAge(6000);
                    mob.resetInLove();
                    mate.resetInLove();
                    mob.worldObj.setEntityState(mob, (byte) 18);
                    return;
                }
            }
            double spacing = (mob.width + mate.width) * .5 + 1;
            if (distance < spacing * spacing) halt();
            else if (mob.isInWater()) go(mate.posX, mate.posY, mate.posZ, .12);
            else navigation().moveTo(mate, 1);
        }
    }

    /** Takes off now and then, flies about and comes down again. */
    static class IdleFlight<E extends Mount> extends MountGoal<E> {

        private final int chance, shortest, spread;
        private final double speed;
        private final Predicate<E> ready;
        private int until, turn;

        IdleFlight(String path, int chance, int shortest, int spread, double speed, Predicate<E> ready) {
            super(path);
            this.chance = chance;
            this.shortest = shortest;
            this.spread = spread;
            this.speed = speed;
            this.ready = ready;
        }

        @Override
        public boolean canUse() {
            return mob.airborne()
                || !mob.isChild() && ready.test(mob) && (mob.isInWater() || mob.onGround && takesOff());
        }

        private boolean takesOff() {
            return random().nextInt(reducedTickDelay(chance)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.airborne();
        }

        @Override
        public void start() {
            until = mob.ticksExisted + shortest + random().nextInt(spread);
            turn = mob.ticksExisted + 25;
            if (!mob.airborne()) mob.fly(true);
            if (mob.airborne() && mob.onGround) go(mob.posX, mob.posY + 6, mob.posZ, speed);
        }

        /** Whether it flies a course of its own this tick. */
        protected boolean orbits() {
            return false;
        }

        @Override
        public void tick() {
            if (!mob.airborne() || orbits()) return;
            if (mob.ticksExisted >= until && !mob.isInWater()) {
                descend();
                return;
            }
            if (moveControl().hasWanted() && !mob.isCollidedHorizontally && mob.ticksExisted < turn) return;
            turn = mob.ticksExisted + 25 + random().nextInt(40);
            Vec3 look = mob.getLook(0);
            Vec3 spot = RandomPos.hover(mob, 8, 4, look.xCoord, look.zCoord, (float) Math.PI, 5, 2);
            if (spot != null) go(spot.xCoord, spot.yCoord, spot.zCoord, speed);
        }
    }

    /** Hunts within a shorter range than it chases. */
    static class Hunt<E extends Companion, T extends EntityLivingBase> extends TargetGoals.NearestAttackable<E, T> {

        private final double range;
        private final Predicate<E> ready;
        private boolean searching;

        Hunt(String path, Class<T> type, int interval, double range, Predicate<E> ready, Predicate<T> prey) {
            super(path, Mount.NAV, type, interval, false, prey);
            this.range = range;
            this.ready = ready;
        }

        @Override
        public boolean canUse() {
            if (mob.getAttackTarget() != null || !ready.test(mob)) return false;
            searching = true;
            try {
                return super.canUse();
            } finally {
                searching = false;
            }
        }

        @Override
        protected double getFollowDistance() {
            return searching ? range : super.getFollowDistance();
        }

        // It must see its prey to pick it, but follows it out of sight.
        @Override
        protected boolean canAttack(EntityLivingBase prey) {
            return canAttack(prey, true);
        }
    }
}
