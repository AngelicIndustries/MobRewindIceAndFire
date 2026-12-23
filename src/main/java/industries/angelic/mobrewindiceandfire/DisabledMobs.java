package industries.angelic.mobrewindiceandfire;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.mobrewindiceandfire.entity.EntityDragonRemains;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragonEgg;

/** Keep disabled mobs out of play, including external spawners, without deleting them on chunk save. */
public final class DisabledMobs {

    private static final Set<Class<?>> disabled = new HashSet<>();
    private final Map<Chunk, List<NBTTagCompound>> saved = new WeakHashMap<>();

    static void include(boolean active, Class<?> type) {
        if (!active) disabled.add(type);
    }

    static void install() {
        if (!disabled.isEmpty()) MinecraftForge.EVENT_BUS.register(new DisabledMobs());
    }

    private boolean blocked(Entity entity) {
        if (entity instanceof EntityIafDragonEgg egg) return !Content.dragon(egg.element());
        if (entity instanceof EntityDragonRemains body) return !Content.dragon(body.element());
        return disabled.contains(entity.getClass());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void spawn(LivingSpawnEvent.CheckSpawn event) {
        if (!event.world.isRemote && blocked(event.entity)) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void join(EntityJoinWorldEvent event) {
        if (event.world.isRemote || !blocked(event.entity)) return;
        event.setCanceled(true);
        if (event.entity.forceSpawn && !event.entity.addedToChunk) event.entity.setDead();
    }

    // Forge's chunk IO fires this before onChunkLoad and before any join handlers.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void read(ChunkDataEvent.Load event) {
        if (!event.world.isRemote) park(event.getChunk());
    }

    // Synchronous loaders may skip ChunkDataEvent.Load and leave cancelled joins in collision lists.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void load(ChunkEvent.Load event) {
        if (!event.world.isRemote && !saved.containsKey(event.getChunk())) park(event.getChunk());
    }

    private void park(Chunk chunk) {
        for (List<?> section : chunk.entityLists) {
            Iterator<?> it = section.iterator();
            while (it.hasNext()) {
                Entity mob = (Entity) it.next();
                if (!blocked(mob)) continue;
                // Keep a disabled rider and mount together in vanilla's nested Riding format.
                // Detach only at a boundary with an active entity.
                if (mob.riddenByEntity != null && !blocked(mob.riddenByEntity)) mob.riddenByEntity.mountEntity(null);
                if (mob.riddenByEntity == null) {
                    Entity base = mob;
                    while (base.ridingEntity != null && blocked(base.ridingEntity)) base = base.ridingEntity;
                    if (base.ridingEntity != null) base.mountEntity(null);
                    NBTTagCompound tag = new NBTTagCompound();
                    if (!mob.writeMountToNBT(tag)) continue;
                    saved.computeIfAbsent(chunk, key -> new ArrayList<>())
                        .add(tag);
                }
                mob.addedToChunk = false;
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public void save(ChunkDataEvent.Save event) {
        if (event.world.isRemote) return;
        List<NBTTagCompound> parked = saved.get(event.getChunk());
        if (parked == null) return;
        NBTTagCompound level = event.getData()
            .getCompoundTag("Level");
        NBTTagList entities = level.getTagList("Entities", 10);
        for (NBTTagCompound tag : parked) entities.appendTag(tag.copy());
        level.setTag("Entities", entities);
    }
}
