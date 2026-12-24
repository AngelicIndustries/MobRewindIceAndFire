package industries.angelic.mobrewindiceandfire.entity;

import java.lang.reflect.Method;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.init.Blocks;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.MathHelper;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Optional;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.nimblespiders.common.Config;
import industries.angelic.nimblespiders.common.entity.mob.ClimberAccess;
import industries.angelic.nimblespiders.common.entity.mob.SpiderClimber;
import industries.angelic.nimblespiders.common.entity.movement.AdvancedClimberPathNavigator;
import industries.angelic.nimblespiders.common.entity.movement.ClimberLookController;
import industries.angelic.nimblespiders.common.entity.movement.ClimberMoveController;
import industries.angelic.nimblespiders.common.network.ClimberNetwork;
import industries.angelic.nimblespiders.mixins.early.minecraft.AccessorEntityLiving;

/** Use Nimble Spiders' surface movement while retaining each mob's size, goals and combat. */
final class Nimble {

    @Optional.Interface(
        modid = "nimble-spiders",
        iface = "industries.angelic.nimblespiders.common.entity.mob.ClimberAccess")
    interface Host extends ClimberAccess {

        Nimble climbing();

        /** Lets a brain walk by Nimble Spiders' navigator and controllers, for those of its mobs that have them. */
        static <E extends EntityLiving> Behavior.Builder<E> climbs(Behavior.Builder<E> behavior) {
            if (Brains.OWN_HELPERS != null) try {
                Brains.OWN_HELPERS.invoke(behavior);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            return behavior;
        }

        // Check before loading Nimble itself. Its constructor needs the optional navigator and controllers.
        static Nimble attach(EntityCreature mob, double speed) {
            if (!Content.nimbleSpiders || !Loader.isModLoaded("nimble-spiders")
                || Brains.OWN_HELPERS == null
                || !Config.isEnabled(mob.getClass())) return null;
            return new Nimble(mob, speed);
        }

        @Override
        @Optional.Method(modid = "nimble-spiders")
        default SpiderClimber nimblespiders$getClimber() {
            return climbing() == null ? null : climbing().state;
        }
    }

    /** The pinned Behavioral release predates this. Without it brains can't climb, so nothing attaches. */
    private static final class Brains {

        static final Method OWN_HELPERS = find();

        private static Method find() {
            try {
                return Behavior.Builder.class.getMethod("ownHelpers");
            } catch (NoSuchMethodException older) {
                return null;
            }
        }
    }

    private final SpiderClimber state;
    private final PathNavigate navigation;
    private final EntityLookHelper look;
    private final EntityMoveHelper move;
    private final float step;

    private Nimble(EntityCreature mob, double speed) {
        state = new SpiderClimber(mob, 1, false, speed);
        navigation = mob.getNavigator();
        look = mob.getLookHelper();
        move = mob.getMoveHelper();
        step = mob.stepHeight;
        navigation.clearPathEntity();
        AdvancedClimberPathNavigator path = new AdvancedClimberPathNavigator(mob, mob.worldObj);
        path.setAvoidsWater(navigation.getAvoidsWater());
        path.setCanSwim(true);
        AccessorEntityLiving access = (AccessorEntityLiving) mob;
        access.setNavigator(path);
        access.setLookHelper(new ClimberLookController(mob));
        access.setMoveHelper(new ClimberMoveController(mob));
        mob.stepHeight = .1F;
    }

    void detach() {
        EntityCreature mob = state.entity;
        AccessorEntityLiving access = (AccessorEntityLiving) mob;
        access.setNavigator(navigation);
        access.setLookHelper(look);
        access.setMoveHelper(move);
        mob.stepHeight = step;
    }

    /**
     * Whether the way it found ends near there. It also gives the way to the nearest point it saw before it gave up.
     */
    boolean reaches(double x, double y, double z) {
        PathEntity path = state.entity.getNavigator()
            .getPath();
        PathPoint end = path == null ? null : path.getFinalPathPoint();
        double half = Math.ceil(state.entity.width) / 2;
        return end != null && Math.abs(end.xCoord + half - x) < 2
            && Math.abs(end.yCoord - y) < 2
            && Math.abs(end.zCoord + half - z) < 2;
    }

    /** Whether level, open floor leads all the way there. Much cheaper to know than to search for a way. */
    boolean straight(double x, double y, double z) {
        EntityCreature mob = state.entity;
        double feet = mob.boundingBox.minY, dx = x - mob.posX, dz = z - mob.posZ, far = Math.sqrt(dx * dx + dz * dz);
        if (!onFloor() || !mob.onGround || mob.isInWater() || Math.abs(y - feet) > .6 || far > 24 || far < .01)
            return false;
        // Rows as wide as the mob, half a block apart at most, from where it stands to the end.
        double half = mob.width / 2;
        int rows = MathHelper.ceiling_double_int(mob.width), low = MathHelper.floor_double(feet + .01),
            high = MathHelper.floor_double(feet + mob.height - .01);
        long last = Long.MIN_VALUE;
        for (int row = 0; row <= rows; row++) {
            double side = row * mob.width / rows - half, ox = -dz / far * side, oz = dx / far * side;
            for (double at = 0; at <= far + half; at += .5) {
                int a = MathHelper.floor_double(mob.posX + ox + dx / far * at),
                    c = MathHelper.floor_double(mob.posZ + oz + dz / far * at);
                long cell = (long) a << 32 | c & 0xffffffffL;
                if (cell == last) continue;
                last = cell;
                if (!mob.worldObj.blockExists(a, low, c)) return false;
                Block floor = mob.worldObj.getBlock(a, low - 1, c);
                if (!floor.isNormalCube() || floor == Blocks.cactus) return false;
                for (int b = low; b <= high; b++) {
                    Material m = mob.worldObj.getBlock(a, b, c)
                        .getMaterial();
                    if (m.blocksMovement() || m.isLiquid() || m == Material.fire) return false;
                }
            }
        }
        return true;
    }

    boolean onFloor() {
        return state.orientationNormal.y > .7;
    }

    boolean fallDamage() {
        return Config.fallDamage;
    }

    private double x, y, z;
    private int still, levels, level = -10;
    private boolean plain;

    void level() {
        level = state.entity.ticksExisted;
    }

    boolean travel(float side, float forward) {
        // Its physics cost as much for a mob that stands as for one that walks, and most of a colony stands.
        EntityCreature mob = state.entity;
        if (!mob.worldObj.isRemote) {
            boolean rests = side == 0 && forward == 0
                && !mob.velocityChanged
                && mob.posX == x
                && mob.posY == y
                && mob.posZ == z
                && mob.onGround
                && Math.abs(mob.motionX) + Math.abs(mob.motionZ) < .003
                && Math.abs(mob.motionY) < .1
                && !mob.isInWater()
                && onFloor();
            // Its goal has seen that the floor is level all the way, so vanilla's one move does for Nimble Spiders'
            // three.
            // Every fourth tick it still looks for walls to climb and ground that has gone.
            plain = mob.ticksExisted - level <= 1 && side == 0
                && mob.onGround
                && !mob.isCollidedHorizontally
                && !mob.isInWater()
                && mob.ridingEntity == null
                && onFloor()
                && ++levels % 4 != 0;
            if (plain) return false;
            if (rests && ++still % 4 != 0) return true;
            if (!rests) still = 0;
            x = mob.posX;
            y = mob.posY;
            z = mob.posZ;
        }
        return state.travel(side, forward);
    }

    void afterVanillaTravel() {
        if (!plain) state.afterVanillaTravel();
    }

    // Vanilla's body helper only sees horizontal motion. Use the climbing heading on a wall.
    boolean faceTravel() {
        EntityCreature mob = state.entity;
        if (mob.worldObj.isRemote || mob.moveForward == 0 && Math.abs(mob.posY - mob.prevPosY) <= .0005) return false;
        mob.renderYawOffset = mob.rotationYaw;
        mob.rotationYawHead = mob.renderYawOffset + MathHelper
            .clamp_float(MathHelper.wrapAngleTo180_float(mob.rotationYawHead - mob.renderYawOffset), -75, 75);
        return true;
    }

    void sync() {
        EntityCreature mob = state.entity;
        if (mob.worldObj.isRemote) state.updateClientAngles();
        else {
            state.debug.tick(state);
            if (mob.ticksExisted % 3 == 0) ClimberNetwork.send(state);
        }
    }
}
