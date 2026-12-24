package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

final class PetOrders {

    static final int WANDER = 0, SIT = 1, FOLLOW = 2, PATROL = 3;
    private final Companion pet;
    private final int count;
    int mode;
    ChunkCoordinates home;

    PetOrders(Companion pet, boolean patrol) {
        this.pet = pet;
        count = patrol ? 4 : 3;
    }

    void cycle(EntityPlayer player) {
        mode = (mode + 1) % count;
        pet.stay(mode == SIT);
        if (mode == SIT) pet.setAttackTarget(null);
        pet.playSound("mob.zombie.infect", 1, 1);
        pet.tell(player, "order." + mode);
    }

    void home(EntityPlayer player) {
        home = home == null
            ? new ChunkCoordinates(
                MathHelper.floor_double(pet.posX),
                MathHelper.floor_double(pet.posY),
                MathHelper.floor_double(pet.posZ))
            : null;
        if (home == null) pet.tell(player, "home.false");
        else pet.tell(player, "home.true", home.posX, home.posY, home.posZ);
    }

    /** Left far behind, it turns up next to its owner as vanilla's pets do. */
    boolean rejoin(EntityLivingBase owner) {
        if (pet.getDistanceSqToEntity(owner) < 144 || pet.getLeashed() || pet.riddenByEntity != null) return false;
        int x = MathHelper.floor_double(owner.posX) - 2, y = MathHelper.floor_double(owner.boundingBox.minY),
            z = MathHelper.floor_double(owner.posZ) - 2;
        for (int i = 0; i < 25; i++) {
            int a = x + i % 5, b = z + i / 5;
            if (Math.abs(i % 5 - 2) < 2 && Math.abs(i / 5 - 2) < 2
                || !World.doesBlockHaveSolidTopSurface(pet.worldObj, a, y - 1, b)) continue;
            AxisAlignedBB body = pet.boundingBox
                .getOffsetBoundingBox(a + .5 - pet.posX, y - pet.boundingBox.minY, b + .5 - pet.posZ);
            if (!pet.worldObj.getCollidingBoundingBoxes(pet, body)
                .isEmpty() || pet.worldObj.isAnyLiquid(body)) continue;
            pet.setLocationAndAngles(a + .5, y, b + .5, pet.rotationYaw, pet.rotationPitch);
            return true;
        }
        return false;
    }

    void write(NBTTagCompound n) {
        n.setInteger("Command", mode);
        if (home != null) n.setIntArray("Home", new int[] { home.posX, home.posY, home.posZ });
    }

    void read(NBTTagCompound n) {
        mode = MathHelper.clamp_int(n.getInteger("Command"), 0, count - 1);
        int[] h = n.getIntArray("Home");
        home = h.length == 3 ? new ChunkCoordinates(h[0], h[1], h[2]) : null;
        if (mode == SIT) pet.stay(true);
    }
}
