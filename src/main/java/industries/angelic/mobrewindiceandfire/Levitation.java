package industries.angelic.mobrewindiceandfire;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.world.WorldServer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.ReflectionHelper;
import io.netty.buffer.ByteBuf;

/**
 * Stands in for the modern Levitation and Glowing effects: the victim rises as fast as it would there, in a shower of
 * sparks that shows where it is.
 */
public final class Levitation {

    private static final class Lift {

        int ticks, level;

        Lift(int ticks, int level) {
            this.ticks = ticks;
            this.level = level;
        }
    }

    private static final Map<EntityLivingBase, Lift> LIFTED = new WeakHashMap<>();

    /** Lifts for a time, as potion level + 1. */
    public static void lift(EntityLivingBase victim, int ticks, int level) {
        if (victim.worldObj.isRemote || !Content.levitation) return;
        LIFTED.put(victim, new Lift(ticks, level));
        if (victim instanceof EntityPlayerMP p) RideKeys.CHANNEL.sendTo(new Message(ticks, level), p);
    }

    public static boolean lifted(EntityLivingBase e) {
        return LIFTED.containsKey(e);
    }

    // Works back from vanilla's gravity to what modern travel would have done instead of it.
    private static void rise(EntityLivingBase e, int level) {
        if (!e.isInWater() && !e.handleLavaMovement()) {
            double before = e.motionY / .98 + .08;
            e.motionY = (before + (.05 * (level + 1) - before) * .2) * .98;
        }
        e.fallDistance = 0;
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || LIFTED.isEmpty()) return;
        for (Iterator<Map.Entry<EntityLivingBase, Lift>> all = LIFTED.entrySet()
            .iterator(); all.hasNext();) {
            Map.Entry<EntityLivingBase, Lift> entry = all.next();
            EntityLivingBase e = entry.getKey();
            Lift lift = entry.getValue();
            if (--lift.ticks < 0 || !e.isEntityAlive()) {
                all.remove();
                continue;
            }
            if (e instanceof EntityPlayerMP p) {
                // The player's client moves it. The server only has to not take it for a cheat.
                e.fallDistance = 0;
                if (p.playerNetServerHandler != null) ReflectionHelper.setPrivateValue(
                    NetHandlerPlayServer.class,
                    p.playerNetServerHandler,
                    0,
                    "floatingTickCount",
                    "field_147365_f");
            } else rise(e, lift.level);
            if (lift.ticks % 4 == 0 && e.worldObj instanceof WorldServer w) w.func_147487_a(
                "fireworksSpark",
                e.posX,
                e.boundingBox.minY + e.height * .5,
                e.posZ,
                4,
                e.width * .5,
                e.height * .3,
                e.width * .5,
                .01);
        }
    }

    /** Tells a player's own client to rise. */
    public static final class Message implements IMessage {

        private int ticks, level;

        public Message() {}

        Message(int ticks, int level) {
            this.ticks = ticks;
            this.level = level;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            ticks = buf.readInt();
            level = buf.readInt();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(ticks);
            buf.writeInt(level);
        }
    }

    public static final class Handler implements IMessageHandler<Message, IMessage> {

        // Written by the network thread, read by the client's.
        private static volatile Lift own;

        @Override
        public IMessage onMessage(Message m, MessageContext context) {
            own = new Lift(m.ticks, m.level);
            return null;
        }

        /** Once a client tick, for the player at this client. */
        public static void rise(EntityPlayer p) {
            Lift lift = own;
            if (lift == null) return;
            if (p == null || --lift.ticks < 0 || !p.isEntityAlive()) {
                own = null;
                return;
            }
            if (!p.capabilities.isFlying) Levitation.rise(p, lift.level);
        }
    }
}
