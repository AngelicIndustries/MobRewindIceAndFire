package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.block.BlockMelon;
import net.minecraft.block.BlockPumpkin;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Controls;
import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Senses;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.act.BlockEdits;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.block.MyrmexNest;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex.Caste;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Room;

/** What myrmex do: every caste fights, workers gather, soldiers guard them, royals and swarmers fly. */
final class MyrmexGoals {

    // Hives are long: a shaft and a tunnel are up to thirty blocks each, whatever the caste sees.
    private static final NavProfile NAV = NavProfile.MODERN_WALKER.withRange(64)
        .withBudget(3000, 400)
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
                        .add(2, "dig", Dig::new)
                        .add(2, "court", Court::new)
                        .add(3, "fight", Fight::new)
                        .add(3, "hide", Hide::new)
                        .add(4, "fly", Fly::new)
                        .add(4, "gather", Gather::new)
                        .add(5, "nurse", Nurse::new)
                        .add(5, "store", Store::new)
                        .add(6, "guard", Guard::new)
                        .add(6, "harvest", Harvest::new)
                        .add(7, "goOut", GoOut::new)
                        .add(7, "goHome", GoHome::new)
                        .add(8, "rounds", Rounds::new)
                        .add(9, "wander", Wander::new)
                        .add(10, "lookAtCustomer", Trade::new)
                        .add(11, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 6))
                        .add(12, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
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
        private final Line line = new Line();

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

        /** Sets out for a place. False if no way gets there; it may still go a part of it. */
        final boolean go(double x, double y, double z, double speed) {
            double dx = x - mob.posX, dz = z - mob.posZ, far = Math.sqrt(dx * dx + dz * dz);
            if (far > 24 && mob.sky()) {
                // In the open it goes there by stages. A search over open ground grows with the square of the way.
                double tx = mob.posX + dx / far * 16, tz = mob.posZ + dz / far * 16;
                int a = MathHelper.floor_double(tx), b = MathHelper.floor_double(tz);
                int top = mob.worldObj.blockExists(a, 64, b) ? mob.worldObj.getHeightValue(a, b) : 0;
                if (top > 0 && Math.abs(top - mob.posY) < 12) {
                    x = tx;
                    y = top;
                    z = tz;
                }
            }
            if (line.start(mob, x, y, z, speed)) {
                navigation().stop();
                line.going(mob, moveControl());
                return true;
            }
            navigation().moveTo(x, y, z, speed);
            return !navigation().failed() && (mob.climbing() == null || mob.climbing()
                .reaches(x, y, z));
        }

        /** Whether it is still on its way there. Ask each tick. */
        final boolean going() {
            if (!line.set()) return navigation().isInProgress();
            if (line.going(mob, moveControl())) return true;
            halt();
            return false;
        }

        final void halt() {
            line.end();
            navigation().stop();
            moveControl().stop();
        }

        final void rest(int ticks) {
            next = Math.max(next, mob.ticksExisted + ticks);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            halt();
        }
    }

    /** A straight walk over level floor for climbers, without a search. */
    private static final class Line {

        private double x, y, z, speed;
        private int until;

        boolean start(EntityMyrmex mob, double x, double y, double z, double speed) {
            until = 0;
            if (mob.climbing() == null || !mob.climbing()
                .straight(x, y, z)) return false;
            this.x = x;
            this.y = y;
            this.z = z;
            this.speed = speed;
            until = mob.ticksExisted + 60;
            return true;
        }

        boolean set() {
            return until != 0;
        }

        void end() {
            until = 0;
        }

        boolean going(EntityMyrmex mob, Controls.MoveControl control) {
            double dx = x - mob.posX, dz = z - mob.posZ;
            if (dx * dx + dz * dz < .5 || mob.ticksExisted > until || mob.climbing() == null || !mob.onFloor()) {
                until = 0;
                return false;
            }
            mob.climbing()
                .level();
            control.setWantedPosition(x, y, z, speed);
            return true;
        }
    }

    private static final class Enemies extends Task {

        private EntityLivingBase found;
        private int seen;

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
            EntityLivingBase enemy = mob.getAttackTarget();
            if (!mob.fights(enemy) || !Senses.present(enemy)) return false;
            if (due(20) && mob.canEntityBeSeen(enemy)) seen = mob.ticksExisted;
            return mob.ticksExisted - seen < 200;
        }

        @Override
        public void start() {
            seen = mob.ticksExisted;
            mob.setAttackTarget(found);
        }

        @Override
        public void stop() {
            mob.setAttackTarget(null);
        }
    }

    private static final class Fight extends Task {

        private int stuck, rest;
        private double toX, toY, toZ;

        Fight(String path) {
            super(path, Flag.MOVE, Flag.LOOK);
        }

        @Override
        public boolean canUse() {
            return !mob.busy() && mob.ticksExisted >= rest && mob.fights(mob.getAttackTarget());
        }

        @Override
        public void start() {
            stuck = 0;
            toY = -1000;
        }

        @Override
        public void tick() {
            EntityLivingBase enemy = mob.getAttackTarget();
            if (!mob.fights(enemy)) return;
            mob.strike(enemy);
            lookControl().setLookAt(enemy, 30, 30);
            boolean going = going();
            if (!due(5)) return;
            if (mob.flying()) {
                navigation().moveTo(enemy.posX, enemy.posY + enemy.height * .55, enemy.posZ, mob.flightPace());
                return;
            }
            if (mob.inReach(enemy)) {
                stuck = 0;
                halt();
                return;
            }
            // Nimble Spiders' searches are dear, so only look again when the enemy is elsewhere or the way has ended.
            double moved = enemy.getDistanceSq(toX, toY, toZ), far = mob.getDistanceSqToEntity(enemy);
            if (going && moved < 2 + far / 16) return;
            if (stuck > 6) {
                // Out of reach. Searching on for a whole colony is dear, so let it be for a while.
                rest = mob.ticksExisted + 200;
                mob.setAttackTarget(null);
                return;
            }
            if (!mob.onGround && !mob.isInWater()) return; // Knocked about. It lands in a moment.
            toX = enemy.posX;
            toY = enemy.posY;
            toZ = enemy.posZ;
            // No way leads into the air, and looking for one takes the longest. Go to where it will land.
            double floor = Math.floor(enemy.boundingBox.minY + .01);
            for (int down = 0; down < 6 && !mob.worldObj
                .getBlock(
                    MathHelper.floor_double(toX),
                    MathHelper.floor_double(floor) - 1,
                    MathHelper.floor_double(toZ))
                .getMaterial()
                .blocksMovement(); down++) floor--;
            if (go(toX, floor, toZ, 1.15) && !navigation().failed()) stuck = 0;
            else stuck++;
            rest(15 + 15 * stuck + random().nextInt(10));
        }
    }

    /** Walks from one point to the next, as through a hive: entrance, foot of the shaft, queen's chamber, room. */
    private abstract static class Walk extends Task {

        private final double[][] stops = new double[6][];
        private int count, leg, stalls;
        private boolean missed;

        Walk(String path) {
            super(path, Flag.MOVE);
        }

        final void clear() {
            count = leg = stalls = 0;
            missed = false;
        }

        final void via(double x, double y, double z) {
            if (count < stops.length) stops[count++] = new double[] { x, y, z };
        }

        /** One stop only, wherever it has moved to. */
        final void retarget(double x, double y, double z) {
            count = leg = 0;
            via(x, y, z);
        }

        final void via(Room room) {
            if (room != null) via(room.x + .5, room.y, room.z + .5);
        }

        /** The way in to a place inside the hive. */
        final void into(double x, double y, double z) {
            clear();
            Hive hive = mob.hive();
            if (hive != null && !hive.inside(mob)) {
                Room mouth = hive.nearest(MyrmexHives.SURFACE, mob), foot = hive.foot(mouth);
                via(mouth);
                via(foot);
            }
            if (hive != null && mob.getDistanceSq(x, y, z) > 200 && hive.distanceSq(x, y, z) > 16)
                via(hive.x + .5, hive.y, hive.z + .5);
            via(x, y, z);
        }

        /** The way out, to the open ground before the nearest entrance. False if there is none. */
        final boolean outside() {
            clear();
            Hive hive = mob.hive();
            Room foot = hive.nearest(MyrmexHives.BOTTOM, mob),
                mouth = foot == null ? hive.nearest(MyrmexHives.SURFACE, mob) : hive.mouth(foot);
            if (mouth == null) return false;
            if (foot != null) {
                if (foot.distanceSq(mob) > 400) via(hive.x + .5, hive.y, hive.z + .5);
                via(foot);
            }
            via(mouth);
            int far = 7 + random().nextInt(7);
            int x = mouth.x + mouth.dx() * far + random().nextInt(9) - 4,
                z = mouth.z + mouth.dz() * far + random().nextInt(9) - 4;
            if (mob.worldObj.blockExists(x, mouth.y, z)) via(x + .5, mob.worldObj.getHeightValue(x, z), z + .5);
            return true;
        }

        final boolean arrived() {
            return leg >= count;
        }

        /** Goes on to the next stop when near one. Gives up when the way stays blocked. */
        final void walk(double near) {
            if (arrived()) return;
            double[] to = stops[leg];
            boolean last = leg == count - 1;
            if (mob.getDistanceSq(to[0], to[1], to[2]) < (last ? near * near : 12)) {
                leg++;
                stalls = 0;
                halt();
                return;
            }
            if (going()) return;
            Hive hive = mob.hive();
            long now = mob.worldObj.getTotalWorldTime();
            if (hive != null && hive.shut(to, now)) stalls = 13;
            else if ((missed || navigation().failed()) && (stalls += 6) > 12 && hive != null) hive.shut(to, now, 400);
            if (++stalls > 12) return;
            missed = !go(to[0], to[1], to[2], 1);
        }

        final boolean blocked() {
            return stalls > 12;
        }

        @Override
        public void stop() {
            if (blocked()) rest(300 + random().nextInt(200));
            super.stop();
            clear();
        }
    }

    /** Fetches resin gifts, and whatever lies about, for the hive. */
    private static final class Gather extends Walk {

        private EntityItem item;

        Gather(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            if (mob.caste != Caste.WORKER || mob.hive() == null || mob.busy() || !due(20 + random().nextInt(20)))
                return false;
            item = mob.findGoods();
            return item != null;
        }

        @Override
        public boolean canContinueToUse() {
            return item != null && !item.isDead
                && !mob.busy()
                && !blocked()
                && item.getEntityItem().stackSize > 0
                && mob.getDistanceSqToEntity(item) <= 2500;
        }

        @Override
        public void tick() {
            if (item == null || item.isDead) return;
            if (mob.getDistanceSqToEntity(item) <= (mob.boundingBox.minY > item.posY - 2 ? 4 : 8)) {
                mob.collect(item);
                item = null;
                return;
            }
            if (!due(10)) return;
            retarget(item.posX, item.posY, item.posZ);
            walk(1);
        }
    }

    /** Takes what it carries to a cocoon by a food room. */
    private static final class Store extends Walk {

        private int[] store;

        Store(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            if (mob.caste != Caste.WORKER || mob.hive() == null || mob.busy() || mob.getHeldItem() == null || !due(30))
                return false;
            store = null;
            double best = Double.MAX_VALUE;
            for (int[] at : mob.hive()
                .stores(mob.worldObj)) {
                double d = mob.getDistanceSq(at[0] + .5, at[1], at[2] + .5);
                if (d < best && mob.takes(at)) {
                    best = d;
                    store = at;
                }
            }
            int[] beside = store == null ? null : beside(store);
            if (beside == null) {
                rest(40 + random().nextInt(60));
                return false;
            }
            into(beside[0] + .5, beside[1], beside[2] + .5);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.getHeldItem() != null && store != null && !mob.busy() && !blocked() && mob.takes(store);
        }

        @Override
        public void tick() {
            if (store == null || mob.getHeldItem() == null) return;
            if (mob.getDistanceSq(store[0] + .5, store[1], store[2] + .5) < 5) {
                mob.store(store);
                store = null;
            } else if (arrived()) store = null;
            else walk(1.2);
        }

        private int[] beside(int[] at) {
            int[] best = null;
            double near = Double.MAX_VALUE;
            for (int way = 0; way < 4; way++) for (int up = 1; up >= -2; up--) {
                int x = at[0] + (way == 0 ? 1 : way == 1 ? -1 : 0), y = at[1] + up,
                    z = at[2] + (way == 2 ? 1 : way == 3 ? -1 : 0);
                if (blocks(x, y, z) || !blocks(x, y - 1, z)) continue;
                double d = mob.getDistanceSq(x + .5, y, z + .5) + up * up * 50;
                if (d < near) {
                    near = d;
                    best = new int[] { x, y, z };
                }
            }
            return best;
        }

        private boolean blocks(int x, int y, int z) {
            return mob.worldObj.getBlock(x, y, z)
                .getMaterial()
                .blocksMovement();
        }
    }

    /** Brings larvae, pupae and eggs that lie about to a nursery. */
    private static final class Nurse extends Walk {

        private EntityLivingBase baby;

        Nurse(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            if (mob.caste != Caste.WORKER || mob.hive() == null || mob.busy() || mob.getHeldItem() != null)
                return false;
            if (mob.held() != null) return due(10) && home();
            if (!due(60 + random().nextInt(40))) return false;
            baby = mob.stray();
            if (baby == null) return false;
            clear();
            via(baby.posX, baby.posY, baby.posZ);
            return true;
        }

        private boolean home() {
            Room nursery = mob.hive()
                .nearest(MyrmexHives.NURSERY, mob);
            if (nursery == null) {
                mob.release();
                return false;
            }
            baby = null;
            into(nursery.x + .5 + random().nextInt(5) - 2, nursery.y, nursery.z + .5 + random().nextInt(5) - 2);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.busy() && !blocked() && (mob.held() != null || baby != null && mob.lost(baby));
        }

        @Override
        public void tick() {
            if (mob.held() != null) {
                walk(2);
                Room nursery = mob.hive()
                    .nearest(MyrmexHives.NURSERY, mob);
                if (arrived() || nursery != null && nursery.distanceSq(mob) < 9) mob.release();
            } else if (baby != null && mob.getDistanceSqToEntity(baby) < 5) {
                if (mob.lost(baby)) {
                    baby.mountEntity(mob);
                    navigation().stop();
                    home();
                } else baby = null;
            } else walk(1);
        }
    }

    /** Breaks a plant near the hive and keeps one of what it gives. */
    private static final class Harvest extends Walk {

        private int[] crop;
        private int misses;

        Harvest(String path) {
            super(path);
        }

        private boolean plant(int[] at) {
            Block b = mob.worldObj.getBlock(at[0], at[1], at[2]);
            return b instanceof BlockBush || b instanceof BlockLeavesBase
                || b instanceof BlockMelon
                || b instanceof BlockPumpkin && b != Blocks.lit_pumpkin
                || b == Blocks.cactus;
        }

        @Override
        public boolean canUse() {
            Hive hive = mob.hive();
            if (mob.caste != Caste.WORKER || hive == null
                || !Content.myrmexHarvest
                || mob.busy()
                || !mob.leaves()
                || !due(20)
                || !mob.sky()
                || !hive.forageDue(mob.worldObj.getTotalWorldTime())) return false;
            if (!mob.worldObj.getGameRules()
                .getGameRuleBooleanValue("mobGriefing")) return false;
            // One search per colony at a time, nearest first, whatever its size.
            crop = BlockEdits.nearest(mob, 16, 3, this::plant);
            if (crop == null) {
                rest(100 + random().nextInt(100));
                if (++misses >= 4) {
                    misses = 0;
                    hive.roam();
                }
                return false;
            }
            misses = 0;
            clear();
            via(crop[0] + .5, crop[1], crop[2] + .5);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return crop != null && !mob.busy() && !blocked() && plant(crop);
        }

        @Override
        public void tick() {
            if (crop == null) return;
            if (mob.getDistanceSq(crop[0] + .5, crop[1] + .5, crop[2] + .5) > 9) {
                if (arrived()) crop = null;
                else walk(1);
                return;
            }
            int x = crop[0], y = crop[1], z = crop[2];
            crop = null;
            rest(80 + random().nextInt(40));
            if (!BlockEdits.mayBreak(mob, x, y, z)
                || !industries.angelic.mobrewindiceandfire.api.GriefEvent.allows(mob, x, y, z)) return;
            Block block = mob.worldObj.getBlock(x, y, z);
            List<ItemStack> drops = block.getDrops(mob.worldObj, x, y, z, mob.worldObj.getBlockMetadata(x, y, z), 0);
            if (!BlockEdits.breakBlock(mob, x, y, z, false)) return;
            for (ItemStack drop : drops) {
                if (drop == null || drop.stackSize <= 0) continue;
                if (mob.getHeldItem() == null) mob.setCurrentItemOrArmor(0, drop.splitStack(1));
                if (drop.stackSize > 0) mob.entityDropItem(drop, 0);
            }
        }
    }

    /** Stays with one worker, royal or queen that no other soldier guards. */
    private static final class Guard extends Task {

        Guard(String path) {
            super(path, Flag.MOVE);
        }

        private boolean holds() {
            EntityMyrmex ward = mob.guarded;
            return ward != null && ward.guard == mob && Senses.present(ward) && ward.isEntityAlive();
        }

        @Override
        public boolean canUse() {
            if (mob.caste != Caste.SOLDIER || mob.busy()) return false;
            if (!holds()) {
                mob.guarded = null;
                if (!due(100 + random().nextInt(60))) return false;
                mob.guarded = mob.ward();
                if (mob.guarded == null) return false;
                mob.guarded.guard = mob;
            }
            return mob.getDistanceSqToEntity(mob.guarded) > 25;
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.busy() && holds() && mob.getDistanceSqToEntity(mob.guarded) > 9 && !lost;
        }

        private boolean lost;

        @Override
        public void start() {
            lost = false;
        }

        @Override
        public void tick() {
            if (!holds() || !due(20)) return;
            if (navigation().failed()) {
                // Someone else may be nearer, or it comes back by itself.
                mob.guarded.guard = null;
                mob.guarded = null;
                lost = true;
                rest(200);
            } else navigation().moveTo(mob.guarded, 1);
        }
    }

    private static final class GoOut extends Walk {

        GoOut(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            Hive hive = mob.hive();
            return hive != null && !mob.busy()
                && mob.leaves()
                && due(40 + random().nextInt(40))
                && !mob.sky()
                && hive.inside(mob)
                && outside();
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.busy() && mob.leaves() && !arrived() && !blocked();
        }

        @Override
        public void tick() {
            walk(3);
        }
    }

    private static final class GoHome extends Walk {

        GoHome(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            Hive hive = mob.hive();
            if (hive == null || mob.busy() || mob.flying() || !mob.returns() || !due(40 + random().nextInt(40)))
                return false;
            if (hive.inside(mob)) return false;
            Room room = hive.random(random());
            into(room.x + .5, room.y, room.z + .5);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.busy() && mob.returns() && !arrived() && !blocked();
        }

        @Override
        public void tick() {
            walk(4);
        }
    }

    /** Walks from room to room, or for a queen about her chamber. */
    private static final class Rounds extends Walk {

        Rounds(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            Hive hive = mob.hive();
            if (hive == null || mob.busy()
                || mob.caste == Caste.SENTINEL
                || mob.leaves()
                || !due(100 + random().nextInt(200))
                || !hive.inside(mob)) return false;
            if (mob.caste == Caste.QUEEN) {
                clear();
                via(hive.x + .5 + random().nextInt(9) - 4, hive.y, hive.z + .5 + random().nextInt(9) - 4);
            } else {
                Room room = hive.random(random());
                into(room.x + .5, room.y, room.z + .5);
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.busy() && !arrived() && !blocked();
        }

        @Override
        public void tick() {
            walk(3);
        }
    }

    /** Strolls. Members of a hive don't stray farther from it than their colony has to for food. */
    private static final class Wander extends RandomStrollGoal<EntityMyrmex> {

        private final Line line = new Line();
        private Vec3 to;

        Wander(String path) {
            super(path, NAV, .7);
        }

        @Override
        public boolean canUse() {
            return !mob.flying() && !mob.busy() && super.canUse();
        }

        @Override
        public void start() {
            if (!line.start(mob, to.xCoord, to.yCoord, to.zCoord, speedModifier)) super.start();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (line.set() && !line.going(mob, moveControl())) moveControl().stop();
        }

        @Override
        public boolean canContinueToUse() {
            return line.set() ? mob.riddenByEntity == null : super.canContinueToUse();
        }

        @Override
        public void stop() {
            line.end();
            moveControl().stop();
            super.stop();
        }

        @Override
        protected Vec3 getPosition() {
            return to = place();
        }

        private Vec3 place() {
            Hive hive = mob.hive();
            Room mouth = hive == null || !mob.sky() ? null : hive.nearest(MyrmexHives.SURFACE, mob);
            double far = hive == null ? 0 : hive.wander() + 8;
            if (mouth != null && mouth.distanceSq(mob) > far * far) {
                double dx = mouth.x + .5 - mob.posX, dz = mouth.z + .5 - mob.posZ,
                    part = Math.min(1, 12 / Math.max(1, Math.sqrt(dx * dx + dz * dz)));
                int x = MathHelper.floor_double(mob.posX + dx * part),
                    z = MathHelper.floor_double(mob.posZ + dz * part);
                if (mob.worldObj.blockExists(x, 64, z))
                    return Vec3.createVectorHelper(x + .5, mob.worldObj.getHeightValue(x, z), z + .5);
            }
            return super.getPosition();
        }
    }

    /** A sentinel looks for a spot in the open away from its nest and other sentinels, and lies in wait there. */
    private static final class Hide extends Walk {

        private int radius;

        Hide(String path) {
            super(path);
        }

        private boolean waits() {
            return !mob.busy() && !mob.hidden() && mob.exposed == 0 && mob.getAttackTarget() == null;
        }

        @Override
        public boolean canUse() {
            if (mob.caste != Caste.SENTINEL || !waits() || !due(40) || !mob.onFloor() || !mob.sky()) return false;
            radius = 32;
            if (mob.hive() == null) clear();
            else choose();
            return true;
        }

        private void choose() {
            clear();
            int x = MathHelper.floor_double(mob.posX) + random().nextInt(radius * 2) - radius,
                z = MathHelper.floor_double(mob.posZ) + random().nextInt(radius * 2) - radius;
            if (mob.worldObj.blockExists(x, 64, z)) via(x + .5, mob.worldObj.getHeightValue(x, z), z + .5);
        }

        private boolean good() {
            if (mob.onNest() || !mob.sky() || !mob.onFloor()) return false;
            for (Object o : mob.worldObj
                .getEntitiesWithinAABB(EntityMyrmex.Sentinel.class, mob.boundingBox.expand(5, 5, 5)))
                if (o != mob && ((EntityMyrmex) o).hidden()) return false;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return waits() && !blocked();
        }

        @Override
        public void tick() {
            if (!arrived()) {
                walk(3);
                return;
            }
            if (!due(20)) return;
            if (good()) {
                navigation().stop();
                mob.hide();
            } else {
                radius = Math.min(96, radius + 16);
                choose();
            }
        }
    }

    /** A queen in the open digs herself a nest. */
    private static final class Dig extends Task {

        Dig(String path) {
            super(path, Flag.MOVE, Flag.LOOK);
        }

        @Override
        public boolean canUse() {
            return mob.caste == Caste.QUEEN && mob.hive() == null
                && !mob.busy()
                && mob.move == 0
                && mob.getAttackTarget() == null
                && due(60)
                && mob.onFloor()
                && mob.sky()
                && MyrmexNest.maySettle(mob);
        }

        @Override
        public void start() {
            navigation().stop();
            mob.begin(EntityMyrmex.DIG);
        }

        @Override
        public boolean canContinueToUse() {
            return mob.move == EntityMyrmex.DIG;
        }
    }

    private static final class Trade extends Task {

        Trade(String path) {
            super(path, Flag.LOOK);
        }

        @Override
        public boolean canUse() {
            return mob.getCustomer() != null;
        }

        @Override
        public void tick() {
            if (mob.getCustomer() != null) lookControl().setLookAt(mob.getCustomer(), 30, 30);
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

    private static final class Court extends Task {

        Court(String path) {
            super(path, Flag.MOVE, Flag.LOOK);
        }

        @Override
        public boolean canUse() {
            return mob.flight != null && mob.flight.courting();
        }

        @Override
        public void start() {
            navigation().stop();
            moveControl().stop();
        }

        @Override
        public void tick() {
            if (mob.flight.courting()) lookControl().setLookAt(mob.flight.partner(), 35, 30);
        }
    }
}
