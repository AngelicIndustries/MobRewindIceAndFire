package industries.angelic.mobrewindiceandfire.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

import industries.angelic.behavioral.entity.Senses;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.MyrmexNet;
import industries.angelic.mobrewindiceandfire.block.MyrmexBlocks;

public final class MyrmexHives extends WorldSavedData {

    private static final String KEY = CommonProxy.ID + "_hives";
    private final Map<String, Hive> hives = new HashMap<>();

    public MyrmexHives(String name) {
        super(name);
    }

    public static MyrmexHives get(World world) {
        if (world.isRemote) throw new IllegalArgumentException("Hive records belong to the server");
        MyrmexHives data = (MyrmexHives) world.perWorldStorage.loadData(MyrmexHives.class, KEY);
        if (data == null) {
            data = new MyrmexHives(KEY);
            world.perWorldStorage.setData(KEY, data);
        }
        return data;
    }

    public Hive found(int x, int y, int z, boolean jungle) {
        Hive hive = new Hive(
            UUID.randomUUID()
                .toString(),
            x,
            y,
            z,
            jungle);
        hives.put(hive.id, hive);
        markDirty();
        return hive;
    }

    public Hive lookup(String id) {
        return hives.get(id);
    }

    public Hive nearest(double x, double y, double z, boolean jungle, int radius) {
        double best = radius * radius;
        Hive closest = null;
        for (Hive h : hives.values()) {
            if (h.jungle != jungle) continue;
            double d = h.distanceSq(x, y, z);
            if (d < best) {
                closest = h;
                best = d;
            }
        }
        return closest;
    }

    public Iterable<Hive> all() {
        return hives.values();
    }

    /** Kinds of place a colony knows. Saved by number. */
    public static final int FOOD = 0, NURSERY = 1, MISC = 2, SURFACE = 3, BOTTOM = 4;

    /** A room's middle, or one end of an entrance shaft. Dir is 0 to 3 for north, south, west and east. */
    public static final class Room {

        public final int kind, x, y, z, dir;

        public Room(int kind, int x, int y, int z, int dir) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.dir = dir & 3;
        }

        public int dx() {
            return dir == 2 ? -1 : dir == 3 ? 1 : 0;
        }

        public int dz() {
            return dir == 0 ? -1 : dir == 1 ? 1 : 0;
        }

        double distanceSq(Entity e) {
            double a = e.posX - x - .5, b = e.posY - y, c = e.posZ - z - .5;
            return a * a + b * b + c * c;
        }

        boolean at(int a, int b, int c) {
            return x == a && y == b && z == c;
        }
    }

    public final class Hive {

        public final String id;
        public final int x, y, z;
        public final boolean jungle;
        private final Map<String, Integer> scores = new HashMap<>();
        private final Set<String> members = new HashSet<>();
        private final List<Room> rooms = new ArrayList<>();
        private boolean reproduces = true;
        /** From before hives knew their rooms: a small nest with a chest and stairs, or none at all. */
        private boolean old;
        private String name = "", owner = "";
        private int wander = 16;
        // Shared by the whole colony, so a crowd doesn't each search for the same things. Not saved.
        private final Map<EntityLivingBase, Long> threats = new HashMap<>();
        private final List<int[]> stores = new ArrayList<>();
        private final List<long[]> shut = new ArrayList<>();
        private long nextStores, nextForage, nextShape;

        private Hive(String id, int x, int y, int z, boolean jungle) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.z = z;
            this.jungle = jungle;
        }

        double distanceSq(double a, double b, double c) {
            double dx = a - x - .5, dy = b - y, dz = c - z - .5;
            return dx * dx + dy * dy + dz * dz;
        }

        public List<Room> rooms() {
            return rooms;
        }

        public String name() {
            return name;
        }

        public void rename(String name) {
            if (this.name.equals(name)) return;
            this.name = name;
            markDirty();
        }

        /** Whether something is there already. */
        public boolean known(int a, int b, int c) {
            for (Room room : rooms) if (room.at(a, b, c)) return true;
            return a == x && b == y && c == z;
        }

        public boolean add(Room room) {
            if (known(room.x, room.y, room.z)) return false;
            rooms.add(room);
            nextStores = 0;
            markDirty();
            return true;
        }

        public boolean remove(int a, int b, int c) {
            if (!rooms.removeIf(room -> room.at(a, b, c))) return false;
            nextStores = 0;
            markDirty();
            return true;
        }

        /** Works out the rooms of a nest dug by an earlier version, once its chunk is loaded. */
        void remember(World w) {
            if (!old || !rooms.isEmpty()) return;
            long now = w.getTotalWorldTime();
            if (now < nextShape || !w.blockExists(x + 5, y, z - 4)) return;
            nextShape = now + 1200;
            if (w.getBlock(x, y - 1, z - 1) != MyrmexItems.shell[jungle ? 1 : 0]) return;
            rooms.add(new Room(FOOD, x + 5, y, z - 3, 0));
            rooms.add(new Room(NURSERY, x - 5, y, z - 3, 0));
            rooms.add(new Room(BOTTOM, x - 5, y, z + 5, 3));
            rooms.add(new Room(SURFACE, x + 5, y + 10, z + 5, 3));
            markDirty();
        }

        /** The nearest place of a kind, or null. */
        Room nearest(int kind, Entity e) {
            Room found = null;
            double best = Double.MAX_VALUE;
            for (Room room : rooms) if (room.kind == kind) {
                double d = room.distanceSq(e);
                if (d < best) {
                    best = d;
                    found = room;
                }
            }
            return found;
        }

        /** The foot of the shaft an entrance leads down, and the other way round. */
        Room foot(Room mouth) {
            return end(mouth, BOTTOM);
        }

        Room mouth(Room foot) {
            return end(foot, SURFACE);
        }

        private Room end(Room from, int kind) {
            Room found = null;
            double best = Double.MAX_VALUE;
            if (from != null) for (Room room : rooms) if (room.kind == kind) {
                double dx = room.x - from.x, dz = room.z - from.z;
                // A shaft climbs one block for each it goes along.
                double d = Math.abs(Math.sqrt(dx * dx + dz * dz) - Math.abs(room.y - from.y))
                    + (room.dir == from.dir ? 0 : 30)
                    + (Math.abs(dx) + Math.abs(dz)) * .1;
                if (d < best) {
                    best = d;
                    found = room;
                }
            }
            return found;
        }

        /** Any chamber, the queen's included. */
        Room random(Random rand) {
            int count = 1;
            for (Room room : rooms) if (room.kind <= MISC) count++;
            int pick = rand.nextInt(count);
            for (Room room : rooms) if (room.kind <= MISC && --pick == 0) return room;
            return new Room(MISC, x, y, z, 0);
        }

        /** Whether something is in one of the chambers or shafts. */
        boolean inside(Entity e) {
            if (distanceSq(e.posX, e.posY, e.posZ) <= 200) return true;
            for (Room room : rooms) if (room.kind != SURFACE && room.distanceSq(e) <= 60) return true;
            return false;
        }

        /** Loaded cocoons and old chests near the food rooms. Searched for at most every ten seconds. */
        List<int[]> stores(World w) {
            long now = w.getTotalWorldTime();
            if (now < nextStores) return stores;
            nextStores = now + 200;
            stores.clear();
            for (Room room : rooms) {
                if (room.kind != FOOD) continue;
                for (int cx = room.x - 9 >> 4; cx <= room.x + 9 >> 4; cx++)
                    for (int cz = room.z - 9 >> 4; cz <= room.z + 9 >> 4; cz++) {
                        if (!w.getChunkProvider()
                            .chunkExists(cx, cz)) continue;
                        for (Object o : w.getChunkFromChunkCoords(cx, cz).chunkTileEntityMap.values()) {
                            TileEntity tile = (TileEntity) o;
                            if (tile instanceof MyrmexBlocks.Cocoon && Math.abs(tile.xCoord - room.x) <= 9
                                && Math.abs(tile.yCoord - room.y) <= 5
                                && Math.abs(tile.zCoord - room.z) <= 9)
                                stores.add(new int[] { tile.xCoord, tile.yCoord, tile.zCoord });
                        }
                    }
            }
            if (w.blockExists(x + 5, y, z - 4) && w.getTileEntity(x + 5, y, z - 4) instanceof TileEntityChest)
                stores.add(new int[] { x + 5, y, z - 4 });
            return stores;
        }

        /** Remembers for a while that nobody found a way to a place, so that not every member looks for one. */
        void shut(double[] to, long now, int ticks) {
            shut.removeIf(s -> s[3] <= now);
            shut.add(new long[] { (long) to[0], (long) to[1], (long) to[2], now + ticks });
        }

        boolean shut(double[] to, long now) {
            for (long[] s : shut) if (now < s[3] && Math.abs(s[0] - to[0]) < 4
                && Math.abs(s[1] - to[1]) < 3
                && Math.abs(s[2] - to[2]) < 4) return true;
            return false;
        }

        /** Whether it is this colony's turn to look for a plant to harvest. */
        boolean forageDue(long now) {
            if (now < nextForage) return false;
            nextForage = now + 30;
            return true;
        }

        int wander() {
            return Math.min(wander, Config.wanderRadius);
        }

        void roam() {
            wander = Math.min(Config.wanderRadius, wander * 2);
            nextForage = 0;
            markDirty();
        }

        /** Every grown member goes after it for the next fifteen seconds. */
        void warn(EntityLivingBase attacker) {
            threats.put(attacker, attacker.worldObj.getTotalWorldTime() + 300);
        }

        EntityLivingBase threat(EntityMyrmex e, double range) {
            if (threats.isEmpty()) return null;
            long now = e.worldObj.getTotalWorldTime();
            EntityLivingBase found = null;
            double best = range * range;
            for (Iterator<Map.Entry<EntityLivingBase, Long>> it = threats.entrySet()
                .iterator(); it.hasNext();) {
                Map.Entry<EntityLivingBase, Long> row = it.next();
                EntityLivingBase enemy = row.getKey();
                if (row.getValue() < now || !Senses.present(enemy) || !enemy.isEntityAlive()) {
                    it.remove();
                    continue;
                }
                double d = e.getDistanceSqToEntity(enemy);
                if (d < best && e.fights(enemy)) {
                    best = d;
                    found = enemy;
                }
            }
            return found;
        }

        public int population() {
            return members.size();
        }

        public boolean reproduces() {
            return reproduces;
        }

        public void toggle() {
            reproduces = !reproduces;
            markDirty();
        }

        /** Nine for each chamber, the queen's included. */
        public int capacity() {
            int count = 1;
            for (Room room : rooms) if (room.kind <= MISC) count++;
            return Math.min(Config.colonySize, old ? Math.max(36, count * 9) : count * 9);
        }

        boolean canLay() {
            return reproduces && population() < capacity();
        }

        void join(UUID id) {
            if (members.add(id.toString())) markDirty();
        }

        void leave(UUID id) {
            if (!members.remove(id.toString())) return;
            if (members.isEmpty()) scores.clear();
            markDirty();
        }

        void founder(String owner) {
            this.owner = owner;
            scores.put(owner, 100);
            markDirty();
        }

        private boolean owns(EntityPlayer p) {
            return !owner.isEmpty() && owner.equals(
                p.getUniqueID()
                    .toString());
        }

        public int score(EntityPlayer p) {
            return owns(p) ? 100
                : scores.getOrDefault(
                    p.getUniqueID()
                        .toString(),
                    0);
        }

        /** Whether it has had to do with the player before and dislikes them. */
        boolean grudge(EntityPlayer p) {
            return score(p) < 25 && scores.containsKey(
                p.getUniqueID()
                    .toString());
        }

        public boolean obeys(EntityPlayer p) {
            return p.capabilities.isCreativeMode || score(p) >= 75;
        }

        public void adjust(EntityPlayer p, int delta) {
            int was = score(p), score = owns(p) ? 100 : MathHelper.clamp_int(was + delta, 0, 100);
            String key = p.getUniqueID()
                .toString();
            if (score == was && scores.containsKey(key)) return;
            scores.put(key, score);
            markDirty();
            if (score == was) return;
            MyrmexNet.tell(p, score > was ? "raised" : "lowered", Math.abs(score - was), score);
            String[] up = { "peaceful", "trade", "can_use_staff" }, down = { "hostile", "no_trade", "cant_use_staff" };
            for (int i = 0; i < 3; i++) {
                int step = 25 * (i + 1);
                if (was < step == score < step) continue;
                MyrmexItems.say(p, (was < step ? up : down)[i]);
            }
        }

        public void write(NBTTagCompound row) {
            row.setString("ID", id);
            row.setInteger("X", x);
            row.setInteger("Y", y);
            row.setInteger("Z", z);
            row.setBoolean("Jungle", jungle);
            row.setBoolean("Reproduces", reproduces);
            NBTTagCompound rows = new NBTTagCompound();
            scores.forEach(rows::setInteger);
            row.setTag("Scores", rows);
            NBTTagList list = new NBTTagList();
            for (String member : members) list.appendTag(new NBTTagString(member));
            row.setTag("Members", list);
            NBTTagList places = new NBTTagList();
            for (Room room : rooms)
                places.appendTag(new NBTTagIntArray(new int[] { room.kind, room.x, room.y, room.z, room.dir }));
            row.setTag("Rooms", places);
            row.setBoolean("Old", old);
            row.setString("Name", name);
            row.setString("Owner", owner);
            row.setInteger("Wander", wander);
        }

        private void read(NBTTagCompound row) {
            reproduces = row.getBoolean("Reproduces");
            NBTTagCompound rows = row.getCompoundTag("Scores");
            for (Object key : rows.func_150296_c()) scores.put((String) key, rows.getInteger((String) key));
            NBTTagList list = row.getTagList("Members", 8);
            for (int i = 0; i < list.tagCount(); i++) members.add(list.getStringTagAt(i));
            old = !row.hasKey("Rooms") || row.getBoolean("Old");
            NBTTagList places = row.getTagList("Rooms", 11);
            for (int i = 0; i < places.tagCount(); i++) {
                int[] n = places.func_150306_c(i);
                if (n.length == 5) rooms.add(new Room(n[0], n[1], n[2], n[3], n[4]));
            }
            name = row.getString("Name");
            owner = row.getString("Owner");
            if (row.hasKey("Wander")) wander = Math.max(16, row.getInteger("Wander"));
        }
    }

    /** A copy for a client's staff screen. */
    public Hive copy(NBTTagCompound row) {
        Hive h = new Hive(
            row.getString("ID"),
            row.getInteger("X"),
            row.getInteger("Y"),
            row.getInteger("Z"),
            row.getBoolean("Jungle"));
        h.read(row);
        return h;
    }

    @Override
    public void writeToNBT(NBTTagCompound n) {
        NBTTagList list = new NBTTagList();
        for (Hive h : hives.values()) {
            NBTTagCompound row = new NBTTagCompound();
            h.write(row);
            list.appendTag(row);
        }
        n.setTag("Hives", list);
    }

    @Override
    public void readFromNBT(NBTTagCompound n) {
        hives.clear();
        NBTTagList list = n.getTagList("Hives", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            Hive h = copy(list.getCompoundTagAt(i));
            hives.put(h.id, h);
        }
    }
}
