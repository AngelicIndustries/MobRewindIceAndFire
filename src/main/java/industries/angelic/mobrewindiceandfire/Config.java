package industries.angelic.mobrewindiceandfire;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public final class Config {

    public static int mountainWeight, oceanWeight, villageChance;
    public static boolean flightBobbing;
    public static boolean steal, deathGhosts, trollWeapons;
    public static boolean royalNests, crystalLoadChunk;
    public static int hiveChance, eggTicks, pregnantTicks, larvaTicks, colonySize;
    public static int hydraChance;
    public static int iceEggFreezeChance, dragonEggTime, denChance, roostChance;
    public static int serpentChance, dangerDistance;
    public static int lichWeight, lichChance, mausoleumChance;
    public static int trollWeight, graveyardChance;

    public static int amphithereWeight;
    public static int cockatriceWeight;
    public static int stymphalianBirdWeight;
    public static int amphithereTameTime, cockatriceGazeTime, rottenEggChance;

    static void load(File file) {
        Configuration c = new Configuration(file);
        c.load();
        Content.load(c);
        flightBobbing = c.getBoolean(
            "flightBobbing",
            "client",
            true,
            "Move flying creatures, their riders and the riding camera up and down with each wingbeat.");
        crystalLoadChunk = c.getBoolean(
            "chunkLoadSummonCrystal",
            "dragons",
            true,
            "Allow crystals to load the bound dragon's last known chunk in this dimension.");
        iceEggFreezeChance = c.getInt(
            "iceEggFreezeChance",
            "dragons",
            500,
            1,
            1000000,
            "One chance in N per tick to freeze an Ice Dragon egg in water.");
        dragonEggTime = c
            .getInt("dragonEggTime", "dragons", 7200, 1, 1000000, "Incubation ticks in the correct element.");
        denChance = c.getInt(
            "dragonDenChance",
            "dragons",
            260,
            0,
            10000,
            "One underground den attempt per N chunks. Zero disables generation.");
        roostChance = c.getInt(
            "dragonRoostChance",
            "dragons",
            480,
            0,
            10000,
            "One surface roost attempt per N chunks. Zero disables generation.");
        royalNests = c.getBoolean(
            "royalNests",
            "myrmex",
            true,
            "Allow new Queens from Royal pairs to dig nests when mobGriefing is on.");
        hiveChance = c.getInt(
            "hiveChance",
            "myrmex",
            150,
            0,
            10000,
            "One hive attempt per N jungle or desert chunks. Zero disables generation.");
        eggTicks = c.getInt("eggTicks", "myrmex", 3000, 1, 1000000, "Loaded ticks under cover before hatching.");
        pregnantTicks = c.getInt("pregnantTicks", "myrmex", 2500, 1, 1000000, "Ticks between eggs.");
        larvaTicks = c.getInt("larvaTicks", "myrmex", 35000, 1, 1000000, "Ticks per growth stage.");
        colonySize = c.getInt("colonySize", "myrmex", 80, 0, 500, "Population limit, also limited by hive capacity.");
        serpentChance = c.getInt(
            "seaSerpentChance",
            "spawning",
            251,
            0,
            10000,
            "One serpent attempt per N ocean chunks. Zero disables generation.");
        dangerDistance = c.getInt(
            "dangerousWorldGenDistanceLimit",
            "spawning",
            1000,
            0,
            30000000,
            "Minimum distance from spawn for Hydras, Sea Serpents, Mausoleums and Dragons.");
        hydraChance = c.getInt(
            "hydraLairChance",
            "spawning",
            120,
            0,
            10000,
            "One lair attempt per N swamp chunks. Zero disables generation.");
        mausoleumChance = c.getInt(
            "mausoleumChance",
            "spawning",
            1024,
            0,
            10000,
            "One mausoleum attempt per N snowy land chunks. Zero disables generation.");
        lichWeight = c
            .getInt("lichWeight", "spawning", 4, 0, 100, "Snowy biome monster weight. Zero disables natural spawns.");
        lichChance = c.getInt("lichChance", "spawning", 30, 0, 10000, "One in N Dread Lich spawn attempts succeeds.");
        trollWeight = c
            .getInt("trollWeight", "spawning", 6, 0, 100, "Underground monster weight. Zero disables natural spawns.");
        graveyardChance = c.getInt(
            "graveyardChance",
            "spawning",
            180,
            0,
            10000,
            "One graveyard attempt per N chunks. Zero disables generation.");
        deathGhosts = c.getBoolean(
            "ghostsFromPlayerDeaths",
            "spawning",
            true,
            "Allow ghosts after poison, fall, lava or drowning deaths following PVP.");
        trollWeapons = c
            .getBoolean("trollsDropWeapon", "drops", true, "Allow trolls to drop weapons or broken weapon materials.");
        amphithereTameTime = c
            .getInt("amphithereTameTime", "taming", 400, 1, 72000, "Consecutive riding ticks before taming.");
        cockatriceGazeTime = c
            .getInt("cockatriceGazeTime", "taming", 1000, 1, 72000, "Ticks of mutual eye contact before taming.");
        rottenEggChance = c.getInt(
            "rottenEggChance",
            "taming",
            30,
            0,
            10000,
            "One extra rotten egg per N chicken eggs on average. Zero disables.");
        stymphalianBirdWeight = c.getInt(
            "stymphalianBirdWeight",
            "spawning",
            2,
            0,
            100,
            "Swamp spawn weight. Zero disables natural spawns.");
        cockatriceWeight = c
            .getInt("cockatriceWeight", "spawning", 4, 0, 100, "Savanna spawn weight. Zero disables natural spawns.");
        amphithereWeight = c
            .getInt("amphithereWeight", "spawning", 4, 0, 100, "Jungle spawn weight. Zero disables natural spawns.");
        mountainWeight = c.getInt(
            "hippogryphWeight",
            "spawning",
            2,
            0,
            100,
            "Mountain creature weight. Zero disables natural spawns.");
        oceanWeight = c.getInt(
            "hippocampusWeight",
            "spawning",
            4,
            0,
            100,
            "Ocean water creature weight. Zero disables natural spawns.");
        villageChance = c.getInt(
            "pixieVillageChance",
            "spawning",
            60,
            0,
            10000,
            "One village attempt per N dark forest chunks. Zero disables generation.");
        steal = c.getBoolean(
            "pixiesStealItems",
            "pixies",
            true,
            "Allow wild pixies to steal stackable items outside the hotbar.");
        if (c.hasChanged()) c.save();
    }
}
