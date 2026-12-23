package industries.angelic.mobrewindiceandfire.entity;

import java.lang.reflect.Method;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.pathfinding.PathNavigate;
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

    boolean onFloor() {
        return state.orientationNormal.y > .7;
    }

    boolean fallDamage() {
        return Config.fallDamage;
    }

    boolean travel(float side, float forward) {
        return state.travel(side, forward);
    }

    void afterVanillaTravel() {
        state.afterVanillaTravel();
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
