package industries.angelic.mobrewindiceandfire.entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.FlightMotor;
import industries.angelic.behavioral.entity.MobLocomotion;

/** Flight requests from rider input and species AI. Keep water travel separate. */
final class AirTravel {

    // The published Behavioral dependency predates the travel overload with custom drag.
    private static final MethodHandle STEP = step();
    private static final MethodHandle ROUTE = routeMethod();

    private final EntityLiving body;
    private final FlightMotor motor;

    AirTravel(EntityLiving body) {
        this.body = body;
        motor = new FlightMotor(body, FlightMotor.Profile.thrust(1));
    }

    void accelerate(double dx, double dy, double dz) {
        motor.commit(Move.launch(body.motionX + dx, body.motionY + dy, body.motionZ + dz));
    }

    void approach(double vx, double vy, double vz, double gain) {
        accelerate((vx - body.motionX) * gain, (vy - body.motionY) * gain, (vz - body.motionZ) * gain);
    }

    void move() {
        move(body);
        body.fallDistance = 0;
        MobLocomotion.updateHorizontalGait(body);
    }

    private static MethodHandle routeMethod() {
        try {
            return MethodHandles.publicLookup()
                .findStatic(
                    Class.forName("industries.angelic.behavioral.entity.body.WingFlight"),
                    "route",
                    MethodType.methodType(Move[].class, EntityLiving.class, Move.class, double.class));
        } catch (ClassNotFoundException | NoSuchMethodException oldVersion) {
            return null;
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static Move[] route(EntityLiving mob, Move goal, double ceiling) {
        if (ROUTE == null) {
            // Published Behavioral lacks routing. Only accept an entirely clear direct corridor.
            double x = goal.x() - mob.posX, y = goal.y() - mob.posY, z = goal.z() - mob.posZ;
            if (Math.hypot(x, z) > 96 || goal.y() > ceiling) return new Move[0];
            AxisAlignedBB box = mob.boundingBox.addCoord(x, y, z);
            if (!mob.worldObj.checkChunksExist(
                MathHelper.floor_double(box.minX),
                64,
                MathHelper.floor_double(box.minZ),
                MathHelper.floor_double(box.maxX),
                64,
                MathHelper.floor_double(box.maxZ))
                || !mob.worldObj.func_147461_a(box)
                    .isEmpty())
                return new Move[0];
            return new Move[] { goal };
        }
        try {
            return (Move[]) ROUTE.invokeExact(mob, goal, ceiling);
        } catch (RuntimeException | Error ex) {
            throw ex;
        } catch (Throwable ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static MethodHandle step() {
        try {
            return MethodHandles.publicLookup()
                .findStatic(
                    FlightMotor.class,
                    "travel",
                    MethodType.methodType(void.class, EntityLivingBase.class, double.class, double.class));
        } catch (NoSuchMethodException oldVersion) {
            return null;
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static void move(EntityLivingBase mob) {
        if (STEP == null) {
            mob.moveEntity(mob.motionX, mob.motionY, mob.motionZ);
            return;
        }
        try {
            STEP.invokeExact(mob, 1D, 1D);
        } catch (RuntimeException | Error ex) {
            throw ex;
        } catch (Throwable ex) {
            throw new IllegalStateException(ex);
        }
    }
}
