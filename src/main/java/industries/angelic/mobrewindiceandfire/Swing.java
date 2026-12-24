package industries.angelic.mobrewindiceandfire;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Tells the server that a player swung a Phantasmal Blade at nothing. */
public final class Swing implements IMessage {

    public static void send() {
        RideKeys.CHANNEL.sendToServer(new Swing());
    }

    @Override
    public void fromBytes(ByteBuf buf) {}

    @Override
    public void toBytes(ByteBuf buf) {}

    public static final class Handler implements IMessageHandler<Swing, IMessage> {

        @Override
        public IMessage onMessage(Swing m, MessageContext context) {
            EntityPlayerMP p = context.getServerHandler().playerEntity;
            ItemStack held = p.getHeldItem();
            if (p.isEntityAlive() && held != null && held.getItem() instanceof GearItems.GhostSword sword)
                sword.shoot(p, held);
            return null;
        }
    }
}
