package industries.angelic.mobrewindiceandfire;

import java.util.function.Consumer;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Room;
import io.netty.buffer.ByteBuf;

/** What the staff's screens show and ask for. The server keeps the colony and checks every request. */
public final class MyrmexNet {

    /** Set on clients: opens a screen or shows a line over the hotbar. */
    public static Consumer<NBTTagCompound> client = n -> {};
    private static SimpleNetworkWrapper channel;
    private static final String[] ADDED = { "food_room", "nursery_room", "misc_room", "enterance_surface",
        "enterance_bottom" };

    private MyrmexNet() {}

    static void register(SimpleNetworkWrapper wrapper) {
        channel = wrapper;
        wrapper.registerMessage(ToClient.class, Tell.class, 40, Side.CLIENT);
        wrapper.registerMessage(ToServer.class, Ask.class, 41, Side.SERVER);
    }

    public abstract static class Tag implements IMessage {

        NBTTagCompound data = new NBTTagCompound();

        @Override
        public void fromBytes(ByteBuf buf) {
            data = ByteBufUtils.readTag(buf);
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeTag(buf, data);
        }
    }

    public static final class Tell extends Tag {
    }

    public static final class Ask extends Tag {
    }

    public static final class ToClient implements IMessageHandler<Tell, IMessage> {

        @Override
        public IMessage onMessage(Tell msg, MessageContext context) {
            if (msg.data != null) client.accept(msg.data);
            return null;
        }
    }

    public static final class ToServer implements IMessageHandler<Ask, IMessage> {

        @Override
        public IMessage onMessage(Ask msg, MessageContext context) {
            if (msg.data != null) request(context.getServerHandler().playerEntity, msg.data);
            return null;
        }
    }

    private static void send(EntityPlayer p, NBTTagCompound data) {
        // A test's player has no connection that could take it.
        if (!(p instanceof EntityPlayerMP mp) || mp.playerNetServerHandler == null
            || p instanceof net.minecraftforge.common.util.FakePlayer) return;
        Tell msg = new Tell();
        msg.data = data;
        channel.sendTo(msg, mp);
    }

    /** A line over the hotbar. */
    public static void tell(EntityPlayer p, String key, int... args) {
        NBTTagCompound n = new NBTTagCompound();
        n.setString("Line", "message." + CommonProxy.ID + ".myrmex." + key);
        n.setIntArray("Args", args);
        send(p, n);
    }

    /** Opens the staff's list of rooms, or its choice of a new room at a block. */
    public static void open(EntityPlayer p, Hive hive, int[] at) {
        NBTTagCompound n = new NBTTagCompound(), row = new NBTTagCompound();
        hive.write(row);
        // Others' standing is no one's business.
        row.removeTag("Scores");
        row.removeTag("Members");
        row.removeTag("Owner");
        n.setTag("Hive", row);
        n.setInteger("Score", hive.score(p));
        if (at != null) n.setIntArray("At", at);
        send(p, n);
    }

    public static void ask(NBTTagCompound data) {
        Ask msg = new Ask();
        msg.data = data;
        channel.sendToServer(msg);
    }

    /** The hive the held staff is bound to, if it still stands. */
    public static Hive held(EntityPlayer p) {
        ItemStack stack = p.getHeldItem();
        if (stack == null || !stack.hasTagCompound()
            || stack.getItem() != MyrmexItems.staff[0] && stack.getItem() != MyrmexItems.staff[1]) return null;
        return MyrmexHives.get(p.worldObj)
            .lookup(
                stack.getTagCompound()
                    .getString("HiveUUID"));
    }

    public static void request(EntityPlayer p, NBTTagCompound n) {
        Hive hive = held(p);
        if (!Content.myrmex || hive == null || !hive.id.equals(n.getString("ID")) || !hive.obeys(p)) return;
        int[] at = n.getIntArray("At");
        switch (n.getString("Do")) {
            case "breed" -> {
                if (hive.reproduces() != n.getBoolean("On")) hive.toggle();
            }
            case "delete" -> {
                if (at.length == 3) hive.remove(at[0], at[1], at[2]);
            }
            case "add" -> {
                int kind = n.getInteger("Kind");
                if (at.length != 3 || kind < 0
                    || kind >= ADDED.length
                    || hive.rooms()
                        .size() >= 200
                    || p.getDistanceSq(at[0], at[1], at[2]) > 100) return;
                boolean added = hive.add(new Room(kind, at[0], at[1], at[2], n.getInteger("Dir")));
                MyrmexItems.say(p, added ? "added_" + ADDED[kind] : "dupe_room", at[0], at[1], at[2]);
            }
            default -> {}
        }
    }
}
