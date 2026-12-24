package industries.angelic.mobrewindiceandfire.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.block.BlockWall;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.WorldEvent;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import industries.angelic.behavioral.entity.Senses;
import industries.angelic.behavioral.entity.act.Fling;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.RideKeys;
import io.netty.buffer.ByteBuf;

/**
 * Who is chained to what. Only chained mobs are ticked, and entities are matched to their chains as they load, so a
 * world without chains does no work.
 */
public final class Chains extends WorldSavedData {

    public static Item chain, sticky;
    /** Entity ids of a chained mob and of what holds it, on the client. */
    public static final Map<Integer, int[]> SEEN = new ConcurrentHashMap<>();
    private static final String NAME = "mriaf_chains";
    private static final double SLACK = 7, REACH = 30;

    private final Map<UUID, Link> links = new LinkedHashMap<>();

    private static final class Link {

        EntityLivingBase mob;
        final Map<UUID, Entity> holders = new LinkedHashMap<>();
    }

    public Chains(String name) {
        super(name);
    }

    public static void register(Item plain, Item gluey) {
        chain = plain;
        sticky = gluey;
        RideKeys.CHANNEL.registerMessage(Handler.class, Message.class, 30, Side.CLIENT);
        Events events = new Events();
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance()
            .bus()
            .register(events);
    }

    private static Chains of(World w) {
        Chains data = (Chains) w.mapStorage.loadData(Chains.class, NAME);
        if (data == null) w.mapStorage.setData(NAME, data = new Chains(NAME));
        return data;
    }

    public static boolean chained(EntityLivingBase mob, Entity holder) {
        Link link = of(mob.worldObj).links.get(mob.getUniqueID());
        return link != null && link.holders.containsKey(holder.getUniqueID());
    }

    public static int count(EntityLivingBase mob) {
        Link link = of(mob.worldObj).links.get(mob.getUniqueID());
        return link == null ? 0 : link.holders.size();
    }

    public static void attach(EntityLivingBase mob, Entity holder) {
        Chains data = of(mob.worldObj);
        Link link = data.links.computeIfAbsent(mob.getUniqueID(), id -> new Link());
        link.mob = mob;
        link.holders.put(holder.getUniqueID(), holder);
        data.changed(link);
    }

    private static boolean detach(EntityLivingBase mob, Entity holder) {
        Chains data = of(mob.worldObj);
        Link link = data.links.get(mob.getUniqueID());
        return link != null && data.detach(link, holder.getUniqueID());
    }

    private boolean detach(Link link, UUID holder) {
        if (!link.holders.keySet()
            .remove(holder)) return false;
        changed(link);
        links.values()
            .removeIf(l -> l.holders.isEmpty());
        return true;
    }

    private void changed(Link link) {
        markDirty();
        send(link);
    }

    private static void send(Link link) {
        if (link.mob != null && link.mob.worldObj instanceof WorldServer w) w.getEntityTracker()
            .func_151248_b(link.mob, RideKeys.CHANNEL.getPacketFrom(new Message(link)));
    }

    private List<Link> heldBy(Entity holder) {
        List<Link> found = new ArrayList<>();
        for (Link link : links.values()) if (link.holders.containsKey(holder.getUniqueID())) found.add(link);
        return found;
    }

    /** Moves what a player leads to a wall. */
    static boolean tie(EntityPlayer p, int x, int y, int z, EntityChainTie tie) {
        boolean tied = false;
        Chains data = of(p.worldObj);
        for (Link link : data.heldBy(p)) {
            if (link.mob == null || link.mob.worldObj != p.worldObj
                || link.mob.getDistanceSq(x, y, z) > 3 * REACH * REACH) continue;
            if (tie == null) tie = EntityChainTie.at(p.worldObj, x, y, z);
            link.holders.remove(p.getUniqueID());
            attach(link.mob, tie);
            tied = true;
        }
        return tied;
    }

    /** Lets go of everything tied to a wall, and drops the chains there. */
    static void release(Entity holder) {
        Chains data = of(holder.worldObj);
        for (Link link : data.heldBy(holder)) {
            data.detach(link, holder.getUniqueID());
            holder.entityDropItem(new ItemStack(chain), 1);
        }
    }

    private static void use(EntityPlayer p, EntityLivingBase target, ItemStack stack) {
        Chains data = of(p.worldObj);
        if (stack.getItem() == sticky && p.isSneaking()) {
            Link own = data.links.remove(target.getUniqueID());
            if (own != null) {
                own.holders.clear();
                data.changed(own);
            }
            for (Link link : data.heldBy(target)) data.detach(link, target.getUniqueID());
            return;
        }
        boolean joined = false;
        if (stack.getItem() == sticky) for (Link link : data.heldBy(p)) {
            if (link.mob == null || link.mob.worldObj != p.worldObj || link.mob.getDistanceToEntity(p) > 2 * REACH)
                continue;
            link.holders.remove(p.getUniqueID());
            attach(link.mob, target);
            joined = true;
        }
        if (!joined) attach(target, p);
        if (!p.capabilities.isCreativeMode && --stack.stackSize <= 0) p.destroyCurrentEquippedItem();
    }

    private void tick(World w) {
        List<Link> gone = null;
        for (Link link : links.values()) {
            EntityLivingBase mob = link.mob;
            if (mob == null || mob.worldObj != w) continue;
            if (!Senses.present(mob)) {
                // A dead mob is gone for good, an unloaded one comes back, and so does a player.
                if (mob.isDead && !(mob instanceof EntityPlayer)) {
                    if (gone == null) gone = new ArrayList<>();
                    gone.add(link);
                }
                link.mob = null;
                continue;
            }
            for (Map.Entry<UUID, Entity> end : link.holders.entrySet()) {
                Entity holder = end.getValue();
                if (holder == null) continue;
                if (holder.worldObj != w || !Senses.present(holder)) {
                    end.setValue(null);
                    continue;
                }
                double distance = mob.getDistanceToEntity(holder);
                if (distance <= SLACK) continue;
                double x = (holder.posX - mob.posX) / distance, y = (holder.posY - mob.posY) / distance,
                    z = (holder.posZ - mob.posZ) / distance;
                x *= Math.abs(x) * .4;
                y *= Math.abs(y) * .2;
                z *= Math.abs(z) * .4;
                if (mob instanceof EntityPlayer) Fling.push(mob, x, y, z);
                else mob.addVelocity(x, y, z);
            }
        }
        if (gone != null) {
            links.values()
                .removeAll(gone);
            markDirty();
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        links.clear();
        NBTTagList list = tag.getTagList("Links", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound saved = list.getCompoundTagAt(i);
            Link link = new Link();
            NBTTagList holders = saved.getTagList("Holders", Constants.NBT.TAG_COMPOUND);
            for (int k = 0; k < holders.tagCount(); k++) link.holders.put(id(holders.getCompoundTagAt(k)), null);
            if (!link.holders.isEmpty()) links.put(id(saved), link);
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Map.Entry<UUID, Link> entry : links.entrySet()) {
            NBTTagCompound saved = tag(entry.getKey());
            NBTTagList holders = new NBTTagList();
            for (UUID holder : entry.getValue().holders.keySet()) holders.appendTag(tag(holder));
            saved.setTag("Holders", holders);
            list.appendTag(saved);
        }
        tag.setTag("Links", list);
    }

    private static UUID id(NBTTagCompound tag) {
        return new UUID(tag.getLong("Most"), tag.getLong("Least"));
    }

    private static NBTTagCompound tag(UUID id) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Most", id.getMostSignificantBits());
        tag.setLong("Least", id.getLeastSignificantBits());
        return tag;
    }

    public static final class Events {

        @SubscribeEvent
        public void tick(TickEvent.WorldTickEvent event) {
            if (event.phase != TickEvent.Phase.END || event.world.isRemote) return;
            Chains data = of(event.world);
            if (!data.links.isEmpty()) data.tick(event.world);
        }

        @SubscribeEvent
        public void join(EntityJoinWorldEvent event) {
            if (event.world.isRemote) return;
            Chains data = of(event.world);
            if (data.links.isEmpty()) return;
            UUID id = event.entity.getUniqueID();
            Link own = data.links.get(id);
            if (own != null && event.entity instanceof EntityLivingBase mob) own.mob = mob;
            for (Link link : data.links.values()) if (link.holders.containsKey(id)) {
                link.holders.put(id, event.entity);
                send(link);
            }
        }

        @SubscribeEvent
        public void track(PlayerEvent.StartTracking event) {
            if (!(event.target instanceof EntityLivingBase)) return;
            Link link = of(event.target.worldObj).links.get(event.target.getUniqueID());
            if (link != null && link.mob == event.target)
                RideKeys.CHANNEL.sendTo(new Message(link), (EntityPlayerMP) event.entityPlayer);
        }

        @SubscribeEvent
        public void die(LivingDeathEvent event) {
            EntityLivingBase mob = event.entityLiving;
            if (mob.worldObj.isRemote) return;
            Chains data = of(mob.worldObj);
            if (data.links.isEmpty()) return;
            Link link = data.links.remove(mob.getUniqueID());
            if (link != null) {
                mob.entityDropItem(new ItemStack(chain, link.holders.size()), 1);
                link.holders.clear();
                data.changed(link);
            }
            if (!(mob instanceof EntityPlayer)) release(mob);
        }

        @SubscribeEvent
        public void interact(EntityInteractEvent event) {
            if (!(event.target instanceof EntityLivingBase target) || !target.isEntityAlive()) return;
            EntityPlayer p = event.entityPlayer;
            ItemStack held = p.getHeldItem();
            boolean chaining = held != null && (held.getItem() == chain || held.getItem() == sticky);
            if (p.worldObj.isRemote) {
                int[] holders = SEEN.get(target.getEntityId());
                if (chaining || holders != null && Arrays.stream(holders)
                    .anyMatch(id -> id == p.getEntityId())) event.setCanceled(true);
                return;
            }
            if (detach(target, p)) target.entityDropItem(new ItemStack(chain), 0);
            else if (chaining) use(p, target, held);
            else return;
            event.setCanceled(true);
        }

        @SubscribeEvent
        public void wall(PlayerInteractEvent event) {
            if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK && !event.world.isRemote
                && event.world.getBlock(event.x, event.y, event.z) instanceof BlockWall
                && tie(event.entityPlayer, event.x, event.y, event.z, null)) event.setCanceled(true);
        }

        @SubscribeEvent
        public void load(WorldEvent.Load event) {
            if (event.world.isRemote) SEEN.clear();
        }
    }

    public static final class Message implements IMessage {

        private int mob;
        private int[] holders;

        public Message() {}

        Message(Link link) {
            mob = link.mob.getEntityId();
            holders = link.holders.values()
                .stream()
                .filter(e -> e != null)
                .mapToInt(Entity::getEntityId)
                .toArray();
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            mob = buf.readInt();
            holders = new int[buf.readUnsignedByte()];
            for (int i = 0; i < holders.length; i++) holders[i] = buf.readInt();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(mob);
            buf.writeByte(holders.length);
            for (int holder : holders) buf.writeInt(holder);
        }
    }

    public static final class Handler implements IMessageHandler<Message, IMessage> {

        @Override
        public IMessage onMessage(Message msg, MessageContext context) {
            if (msg.holders.length == 0) SEEN.remove(msg.mob);
            else SEEN.put(msg.mob, msg.holders);
            return null;
        }
    }

    /** A chain line. The sticky one also ties two mobs together. */
    public static final class Line extends Item {

        private final boolean sticky;

        public Line(boolean sticky) {
            this.sticky = sticky;
        }

        @Override
        public void addInformation(ItemStack stack, EntityPlayer p, List<String> lines, boolean advanced) {
            for (int i = 0; i < (sticky ? 4 : 2); i++) lines.add(
                (i < 2 ? EnumChatFormatting.GRAY : EnumChatFormatting.GREEN)
                    + StatCollector.translateToLocal("message." + CommonProxy.ID + ".chain." + i));
        }
    }
}
