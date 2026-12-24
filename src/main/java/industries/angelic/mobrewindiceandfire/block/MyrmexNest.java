package industries.angelic.mobrewindiceandfire.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.common.BiomeDictionary;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives;

/**
 * Where hives come from. A hive reaches far past the chunk it starts in, so generation only marks the spot. The hive is
 * dug over the following ticks, once the ground around it is there.
 */
public final class MyrmexNest implements IWorldGenerator {

    public MyrmexNest() {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @Override
    public void generate(Random random, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (!Content.myrmexHives) return;
        if (Config.hiveChance == 0 || w.provider.dimensionId != 0
            || !w.getWorldInfo()
                .isMapFeaturesEnabled()
            || random.nextInt(Config.hiveChance) != 0) return;
        int x = cx * 16 + 16, z = cz * 16 + 16;
        if (OceanEncounter.nearSpawn(w, x, z)) return;
        int top = w.getTopSolidOrLiquidBlock(x, z);
        if (top < 25 || top + 12 >= Habitat.ceiling(w)
            || w.getBlock(x, top - 1, z)
                .getMaterial()
                .isLiquid())
            return;
        var biome = Habitat.surface(w, x, top, z);
        boolean jungle = BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.JUNGLE);
        if (!jungle && !BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SANDY)
            || BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.BEACH)
            || BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.MESA)) return;
        Sites sites = Sites.get(w);
        if (crowded(w, sites, x, top, z, Config.hiveDistance)) return;
        sites.waiting.add(new Site(x, Math.max(15, top - 20 + random.nextInt(10)), z, jungle, random.nextLong()));
        sites.markDirty();
    }

    private static boolean crowded(World w, Sites sites, int x, int y, int z, int radius) {
        MyrmexHives all = MyrmexHives.get(w);
        if (all.nearest(x, y, z, true, radius) != null || all.nearest(x, y, z, false, radius) != null) return true;
        for (Site site : sites.waiting) {
            double dx = site.x - x, dz = site.z - z;
            if (dx * dx + dz * dz < (double) radius * radius) return true;
        }
        return false;
    }

    /** Digs a whole hive at once around a point under ground. */
    public static boolean place(World w, Random rng, int x, int y, int z, boolean jungle) {
        if (!Content.myrmexHives || w.isRemote || y < 10 || y + 12 >= Habitat.ceiling(w)) return false;
        HiveDigger digger = new HiveDigger(w, x, y, z, jungle, rng.nextLong(), null);
        while (!digger.dig(100000)) {}
        return true;
    }

    /** Whether queens may dig nests in this world at all. */
    public static boolean couldSettle(EntityMyrmex queen) {
        World w = queen.worldObj;
        return Content.myrmexHives && w.provider.dimensionId == 0
            && Config.royalNests
            && w.getGameRules()
                .getGameRuleBooleanValue("mobGriefing");
    }

    /** Whether a queen may dig a nest where she stands. */
    public static boolean maySettle(EntityMyrmex queen) {
        World w = queen.worldObj;
        if (w.isRemote || queen.caste != EntityMyrmex.Caste.QUEEN || queen.hive() != null || !couldSettle(queen))
            return false;
        int x = MathHelper.floor_double(queen.posX), y = MathHelper.floor_double(queen.posY),
            z = MathHelper.floor_double(queen.posZ);
        return y >= 25 && w.checkChunksExist(x - 45, y - 20, z - 45, x + 45, y + 8, z + 45)
            && !crowded(w, Sites.get(w), x, y, z, 45)
            && HiveDigger.natural(w, x, y - 1, z)
            && industries.angelic.behavioral.entity.act.BlockEdits.mayBreak(queen, x, y - 1, z);
    }

    /** Digs a small nest under a queen and takes her down to it. */
    public static boolean settle(EntityMyrmex queen) {
        if (!maySettle(queen)
            || !industries.angelic.mobrewindiceandfire.api.GriefEvent.allows(queen, queen.posX, queen.posY, queen.posZ))
            return false;
        int x = MathHelper.floor_double(queen.posX), y = MathHelper.floor_double(queen.posY),
            z = MathHelper.floor_double(queen.posZ);
        Random rng = queen.getRNG();
        HiveDigger digger = new HiveDigger(
            queen.worldObj,
            x,
            Math.max(15, y - 20 + rng.nextInt(10)),
            z,
            queen.jungle(),
            rng.nextLong(),
            queen);
        while (!digger.dig(100000)) {}
        return true;
    }

    private static final class Site {

        final int x, y, z;
        final boolean jungle;
        final long seed;
        HiveDigger digger;
        List<int[]> chunks;
        int loaded;

        Site(int x, int y, int z, boolean jungle, long seed) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.jungle = jungle;
            this.seed = seed;
        }

        /** A little of the work. True once the hive stands. */
        boolean work(WorldServer w) {
            if (digger == null) {
                digger = new HiveDigger(w, x, y, z, jungle, seed, null);
                chunks = digger.chunks();
            }
            if (loaded < chunks.size()) {
                int[] at = chunks.get(loaded++);
                w.theChunkProviderServer.loadChunk(at[0], at[1]);
                return false;
            }
            if (!digger.dig(700)) return false;
            // Chunks no player is near would stay loaded for good.
            int far = FMLCommonHandler.instance()
                .getMinecraftServerInstance()
                .getConfigurationManager()
                .getViewDistance() + 3;
            ChunkProviderServer provider = w.theChunkProviderServer;
            for (int[] at : chunks) {
                boolean near = false;
                for (Object o : w.playerEntities) {
                    EntityPlayer p = (EntityPlayer) o;
                    near |= Math.abs(MathHelper.floor_double(p.posX) / 16 - at[0]) <= far
                        && Math.abs(MathHelper.floor_double(p.posZ) / 16 - at[1]) <= far;
                }
                if (!near) provider.unloadChunksIfNotNearSpawn(at[0], at[1]);
            }
            return true;
        }
    }

    /** Hives still to be dug. One that was half done starts over, which the same seed makes the same hive. */
    public static final class Sites extends WorldSavedData {

        private static final String KEY = CommonProxy.ID + "_hive_sites";
        final List<Site> waiting = new ArrayList<>();

        public Sites(String name) {
            super(name);
        }

        static Sites get(World w) {
            Sites data = (Sites) w.perWorldStorage.loadData(Sites.class, KEY);
            if (data == null) w.perWorldStorage.setData(KEY, data = new Sites(KEY));
            return data;
        }

        @Override
        public void readFromNBT(NBTTagCompound n) {
            waiting.clear();
            NBTTagList list = n.getTagList("Sites", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound row = list.getCompoundTagAt(i);
                waiting.add(
                    new Site(
                        row.getInteger("X"),
                        row.getInteger("Y"),
                        row.getInteger("Z"),
                        row.getBoolean("Jungle"),
                        row.getLong("Seed")));
            }
        }

        @Override
        public void writeToNBT(NBTTagCompound n) {
            NBTTagList list = new NBTTagList();
            for (Site site : waiting) {
                NBTTagCompound row = new NBTTagCompound();
                row.setInteger("X", site.x);
                row.setInteger("Y", site.y);
                row.setInteger("Z", site.z);
                row.setBoolean("Jungle", site.jungle);
                row.setLong("Seed", site.seed);
                list.appendTag(row);
            }
            n.setTag("Sites", list);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer w)
            || w.provider.dimensionId != 0
            || !Content.myrmexHives) return;
        Sites sites = Sites.get(w);
        if (sites.waiting.isEmpty() || !sites.waiting.get(0)
            .work(w)) return;
        sites.waiting.remove(0);
        sites.markDirty();
    }
}
