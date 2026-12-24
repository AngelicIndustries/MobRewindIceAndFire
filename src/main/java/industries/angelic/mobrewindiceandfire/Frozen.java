package industries.angelic.mobrewindiceandfire;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import industries.angelic.mobrewindiceandfire.block.DragonBlocks;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import io.netty.buffer.ByteBuf;

/** Victims of ice dragons, stuck in a shell of ice. Costs nothing for everyone else. */
public final class Frozen {

    private static final String KEY = "MRIAFFrozen";
    // Each side ticks its own. The client only knows who is frozen and for how long.
    private static final Map<EntityLivingBase, Integer> server = new WeakHashMap<>(), client = new WeakHashMap<>();

    private Frozen() {}

    static void install() {
        Frozen handler = new Frozen();
        MinecraftForge.EVENT_BUS.register(handler);
        FMLCommonHandler.instance()
            .bus()
            .register(handler);
    }

    /** Freezes a victim for so many ticks, or slows it if that is off in the config. */
    public static void freeze(EntityLivingBase victim, int ticks) {
        if (victim.worldObj.isRemote || immune(victim) || !victim.isEntityAlive()) return;
        if (!DragonConfig.frozen) {
            victim.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, ticks, 3));
            return;
        }
        if (server.put(victim, ticks) == null) victim.playSound("dig.glass", 1, 1);
        victim.getEntityData()
            .setInteger(KEY, ticks);
        sync(victim, ticks);
    }

    public static int ticks(EntityLivingBase e) {
        Map<EntityLivingBase, Integer> all = e.worldObj.isRemote ? client : server;
        return all.isEmpty() ? 0 : all.getOrDefault(e, 0);
    }

    private static boolean immune(EntityLivingBase e) {
        return e instanceof EntityIafDragon d && d.element == EntityIafDragon.Element.ICE;
    }

    private static void sync(EntityLivingBase e, int ticks) {
        RideKeys.CHANNEL.sendToAllAround(
            new Sync(e, ticks),
            new NetworkRegistry.TargetPoint(e.dimension, e.posX, e.posY, e.posZ, 160));
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !server.isEmpty()) tick(event.world, server);
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !client.isEmpty()) tick(null, client);
    }

    private static void tick(World world, Map<EntityLivingBase, Integer> all) {
        for (Iterator<Map.Entry<EntityLivingBase, Integer>> i = all.entrySet()
            .iterator(); i.hasNext();) {
            Map.Entry<EntityLivingBase, Integer> entry = i.next();
            EntityLivingBase e = entry.getKey();
            if (world != null && e.worldObj != world) continue;
            int left = entry.getValue() - 1;
            boolean fire = e.isBurning(), over = left < 0 || fire || !e.isEntityAlive();
            if (over) {
                i.remove();
                shatter(e, world != null);
                if (fire) e.extinguish();
                continue;
            }
            entry.setValue(left);
            if (world != null) e.getEntityData()
                .setInteger(KEY, left);
            if (e instanceof EntityPlayer p && p.capabilities.isCreativeMode) continue;
            e.motionX *= .25;
            e.motionZ *= .25;
            if (!e.onGround && !(e instanceof EntityDragon)) e.motionY -= .2;
        }
    }

    private static void shatter(EntityLivingBase e, boolean server) {
        if (server) {
            e.getEntityData()
                .removeTag(KEY);
            if (!e.addedToChunk) return;
            e.playSound("dig.glass", 3, 1);
            sync(e, -1);
            return;
        }
        String ice = "blockcrack_" + Block.getIdFromBlock(DragonBlocks.dragonIce) + "_0";
        for (int i = 0; i < 15; i++) e.worldObj.spawnParticle(
            ice,
            e.posX + (e.getRNG()
                .nextDouble() - .5) * e.width,
            e.boundingBox.minY + e.getRNG()
                .nextDouble() * e.height,
            e.posZ + (e.getRNG()
                .nextDouble() - .5) * e.width,
            0,
            0,
            0);
    }

    // The saved time travels with the entity. Players are tracked by nobody when they join, so they tell themselves.
    @SubscribeEvent
    public void join(EntityJoinWorldEvent event) {
        if (event.world.isRemote || !(event.entity instanceof EntityLivingBase e) || !DragonConfig.frozen) return;
        int left = e.getEntityData()
            .getInteger(KEY);
        if (left <= 0) return;
        server.put(e, left);
        if (e instanceof EntityPlayerMP p && p.playerNetServerHandler != null)
            RideKeys.CHANNEL.sendTo(new Sync(e, left), p);
    }

    @SubscribeEvent
    public void track(PlayerEvent.StartTracking event) {
        if (server.isEmpty() || !(event.target instanceof EntityLivingBase e)) return;
        Integer left = server.get(e);
        if (left != null) RideKeys.CHANNEL.sendTo(new Sync(e, left), (EntityPlayerMP) event.entityPlayer);
    }

    public static final class Sync implements IMessage {

        private int id, ticks;

        public Sync() {}

        private Sync(Entity e, int ticks) {
            id = e.getEntityId();
            this.ticks = ticks;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            id = buf.readInt();
            ticks = buf.readInt();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(id);
            buf.writeInt(ticks);
        }
    }

    public static final class Handler implements IMessageHandler<Sync, IMessage> {

        @Override
        public IMessage onMessage(Sync msg, MessageContext context) {
            MobRewindIceAndFire.proxy.frozen(msg.id, msg.ticks);
            return null;
        }
    }

    /** On the client's own thread. */
    static void show(World world, int id, int ticks) {
        if (!(world.getEntityByID(id) instanceof EntityLivingBase e)) return;
        if (ticks >= 0) client.put(e, ticks);
        else if (client.containsKey(e)) client.put(e, 0);
    }
}
