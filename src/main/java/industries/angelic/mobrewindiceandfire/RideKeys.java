package industries.angelic.mobrewindiceandfire;

import net.minecraft.entity.player.EntityPlayerMP;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.Mount;
import io.netty.buffer.ByteBuf;

public final class RideKeys implements IMessage {

    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("mr_iaf_ride");
    private byte direction;

    public RideKeys() {}

    public static void register() {
        CHANNEL.registerMessage(Handler.class, RideKeys.class, 0, Side.SERVER);
        CHANNEL.registerMessage(Frozen.Handler.class, Frozen.Sync.class, 10, Side.CLIENT);
        MyrmexNet.register(CHANNEL);
    }

    public static void send(int value) {
        RideKeys msg = new RideKeys();
        msg.direction = (byte) value;
        CHANNEL.sendToServer(msg);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        direction = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(direction);
    }

    public static class Handler implements IMessageHandler<RideKeys, IMessage> {

        @Override
        public IMessage onMessage(RideKeys msg, MessageContext context) {
            EntityPlayerMP p = context.getServerHandler().playerEntity;
            if (msg.direction == 8 && p.riddenByEntity instanceof EntityIafDragon baby
                && baby.ridingEntity == p
                && baby.owns(p)) baby.dismountShoulder();
            if (msg.direction >= 4 && msg.direction <= 7
                && p.ridingEntity instanceof Mount dragon
                && dragon.riddenByEntity == p
                && dragon.owns(p)) dragon.attackCommand(msg.direction - 4);
            // The same with a bit for sprinting, which 1.7.10 doesn't send from a mount.
            if (msg.direction >= 16 && msg.direction <= 23
                && p.ridingEntity instanceof Mount dragon
                && dragon.riddenByEntity == p
                && dragon.owns(p)) dragon.attackCommand(msg.direction - 16);
            if (msg.direction >= -1 && msg.direction <= 1
                && p.ridingEntity instanceof Mount mount
                && mount.riddenByEntity == p) mount.verticalCommand(msg.direction);
            return null;
        }
    }
}
