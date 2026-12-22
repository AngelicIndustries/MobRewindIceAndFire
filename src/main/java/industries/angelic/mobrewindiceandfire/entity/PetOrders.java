package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;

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
        player.addChatMessage(new ChatComponentTranslation("message.mobrewindiceandfire.order." + mode));
    }

    void home(EntityPlayer player) {
        home = home == null
            ? new ChunkCoordinates(
                MathHelper.floor_double(pet.posX),
                MathHelper.floor_double(pet.posY),
                MathHelper.floor_double(pet.posZ))
            : null;
        player.addChatMessage(new ChatComponentTranslation("message.mobrewindiceandfire.home." + (home != null)));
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
