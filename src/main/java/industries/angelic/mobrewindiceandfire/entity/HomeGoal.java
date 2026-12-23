package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.ChunkCoordinates;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** Walks back once it is out of its home area. */
final class HomeGoal<E extends EntityCreature> extends ModernGoal<E> {

    HomeGoal(String path, NavProfile nav) {
        super(path, nav);
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return mob.hasHome() && !mob.isWithinHomeDistanceCurrentPosition();
    }

    @Override
    public void stop() {
        navigation().stop();
    }

    @Override
    public void tick() {
        ChunkCoordinates home = mob.getHomePosition();
        navigation().moveTo(home.posX, home.posY, home.posZ, 1);
    }
}
