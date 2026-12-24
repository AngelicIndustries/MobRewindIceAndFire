package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.util.Vec3;

import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Reactions;

/** Sends vanilla's villagers and livestock running. A vanilla goal, as those mobs are not ours to give a brain. */
public final class FearGoal extends EntityAIBase {

    private final EntityCreature mob;
    private final boolean villager;
    private final double range, nearSpeed, farSpeed;
    private Entity threat;
    private PathEntity path;
    private long next;

    public static void teach(EntityCreature mob) {
        if (mob instanceof EntityVillager ? Config.villagersFear : Config.livestockFears && livestock(mob))
            mob.tasks.addTask(1, new FearGoal(mob));
    }

    private static boolean livestock(EntityCreature mob) {
        return mob instanceof EntityCow || mob instanceof EntitySheep
            || mob instanceof EntityPig
            || mob instanceof EntityChicken
            || mob instanceof EntityHorse
            || mob instanceof EntityOcelot
            || mob instanceof EntityWolf;
    }

    private FearGoal(EntityCreature mob) {
        this.mob = mob;
        villager = mob instanceof EntityVillager;
        range = villager ? 8 : 30;
        nearSpeed = villager ? .8 : 1;
        farSpeed = villager ? .8 : .5;
        setMutexBits(1);
    }

    private boolean fears(Entity e) {
        if (!Reactions.wild(e) || !e.isEntityAlive()) return false;
        if (e instanceof EntityDread || e instanceof EntityHydra
            || e instanceof EntitySeaSerpent
            || e instanceof EntityIafDragon
            || e instanceof EntityHippogryph) return true;
        return villager && (e instanceof EntityStymphalianBird || e instanceof EntityCockatrice
            || e instanceof EntityGhost
            || e instanceof EntityTroll);
    }

    @Override
    public boolean shouldExecute() {
        long now = mob.worldObj.getTotalWorldTime();
        if (now < next) return false;
        next = now + 15
            + mob.getRNG()
                .nextInt(10);
        threat = null;
        double best = range * range;
        for (Object o : mob.worldObj
            .getEntitiesWithinAABB(EntityLiving.class, mob.boundingBox.expand(range, 3, range))) {
            Entity e = (Entity) o;
            if (!fears(e)) continue;
            double d = mob.getDistanceSqToEntity(e);
            if (d < best && mob.getEntitySenses()
                .canSee(e)) {
                best = d;
                threat = e;
            }
        }
        if (threat == null) return false;
        Vec3 spot = RandomPositionGenerator
            .findRandomTargetBlockAwayFrom(mob, 16, 7, Vec3.createVectorHelper(threat.posX, threat.posY, threat.posZ));
        if (spot == null || threat.getDistanceSq(spot.xCoord, spot.yCoord, spot.zCoord) < best) return false;
        path = mob.getNavigator()
            .getPathToXYZ(spot.xCoord, spot.yCoord, spot.zCoord);
        return path != null;
    }

    @Override
    public boolean continueExecuting() {
        return !mob.getNavigator()
            .noPath();
    }

    @Override
    public void startExecuting() {
        mob.getNavigator()
            .setPath(path, farSpeed);
    }

    @Override
    public void resetTask() {
        threat = null;
        path = null;
        next = 0;
    }

    @Override
    public void updateTask() {
        mob.getNavigator()
            .setSpeed(mob.getDistanceSqToEntity(threat) < 49 ? nearSpeed : farSpeed);
    }
}
