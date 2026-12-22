package industries.angelic.mobrewindiceandfire.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;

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

    public final class Hive {

        public final String id;
        public final int x, y, z;
        public final boolean jungle;
        private final Map<String, Integer> scores = new HashMap<>();
        private final Set<String> members = new HashSet<>();
        private boolean reproduces = true;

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

        boolean canLay() {
            return reproduces && population() < Math.min(36, Config.colonySize);
        }

        void join(UUID id) {
            if (members.add(id.toString())) markDirty();
        }

        void leave(UUID id) {
            if (members.remove(id.toString())) markDirty();
        }

        void founder(String owner) {
            scores.put(owner, 100);
            markDirty();
        }

        public int score(EntityPlayer p) {
            return scores.getOrDefault(
                p.getUniqueID()
                    .toString(),
                0);
        }

        public void adjust(EntityPlayer p, int delta) {
            int score = MathHelper.clamp_int(score(p) + delta, 0, 100);
            if (score == score(p)) return;
            scores.put(
                p.getUniqueID()
                    .toString(),
                score);
            p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".reputation", score));
            markDirty();
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound n) {
        NBTTagList list = new NBTTagList();
        for (Hive h : hives.values()) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("ID", h.id);
            row.setInteger("X", h.x);
            row.setInteger("Y", h.y);
            row.setInteger("Z", h.z);
            row.setBoolean("Jungle", h.jungle);
            row.setBoolean("Reproduces", h.reproduces);
            NBTTagCompound scores = new NBTTagCompound();
            h.scores.forEach(scores::setInteger);
            row.setTag("Scores", scores);
            NBTTagList members = new NBTTagList();
            for (String member : h.members) members.appendTag(new NBTTagString(member));
            row.setTag("Members", members);
            list.appendTag(row);
        }
        n.setTag("Hives", list);
    }

    @Override
    public void readFromNBT(NBTTagCompound n) {
        hives.clear();
        NBTTagList list = n.getTagList("Hives", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            Hive h = new Hive(
                row.getString("ID"),
                row.getInteger("X"),
                row.getInteger("Y"),
                row.getInteger("Z"),
                row.getBoolean("Jungle"));
            h.reproduces = row.getBoolean("Reproduces");
            NBTTagCompound scores = row.getCompoundTag("Scores");
            for (Object key : scores.func_150296_c()) h.scores.put((String) key, scores.getInteger((String) key));
            NBTTagList members = row.getTagList("Members", 8);
            for (int j = 0; j < members.tagCount(); j++) h.members.add(members.getStringTagAt(j));
            hives.put(h.id, h);
        }
    }
}
