package industries.angelic.mobrewindiceandfire;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public final class Config {

    public static int mountainWeight, hippocampusChance, villageChance, villageSize;
    public static boolean flightBobbing;
    public static boolean steal, deathGhosts, trollWeapons;
    public static boolean royalNests, crystalLoadChunk;
    public static int hiveChance, eggTicks, pregnantTicks, larvaTicks, colonySize, wanderRadius, myrmexStrength,
        hiveDistance;
    public static int hydraChance;
    public static int iceEggFreezeChance, dragonEggTime, denChance, roostChance;
    public static int denOreRatio, denGold, dangerSeparation;
    public static boolean ignoreDaytime;
    public static int serpentChance, dangerDistance;
    public static int lichWeight, lichChance, mausoleumChance;
    public static int trollWeight, graveyardChance;
    public static boolean ghostJumpscares;

    public static int amphithereWeight;
    public static boolean hippogryphsHunt, birdsHuntAnimals;
    public static int dreadRange;
    public static int birdRange, birdFlockRange, birdHeight, birdFeatherDrop;
    public static float birdFeatherDamage, trollHealth, trollAttack, ghostHealth, ghostAttack, hydraHealth;
    public static float serpentHealth, serpentAttack, amphithereHealth, amphithereAttack, cockatriceHealth;
    public static boolean serpentGriefing;
    public static int cockatriceWeight;
    public static int stymphalianBirdChance;
    public static int skeletonChance, dragonGoldRange, amphithereVillagerRange, cockatriceChickenRange;
    public static boolean villagersFear, livestockFears, trollsSmash, dragonCamera, dragonThirdPerson, mainMenu;
    public static int amphithereTameTime, cockatriceGazeTime, rottenEggChance;

    public static int silverVeins, copperVeins, sapphireVeins, lilyChance, scribeHouseWeight, scribeId;

    public static int dragonsteelDamage, dragonsteelUses, fluteDistance, featherDamage;

    static void load(File file) {
        Configuration c = new Configuration(file);
        c.load();
        Content.load(c);
        DragonConfig.load(c);
        CreatureConfig.load();
        flightBobbing = c.getBoolean(
            "flightBobbing",
            "client",
            true,
            "Move flying creatures, their riders and the riding camera up and down with each wingbeat.");
        mainMenu = c.getBoolean(
            "customMainMenu",
            "client",
            true,
            "Ice and Fire's title screen in place of the vanilla one. Never replaces another mod's.");
        dragonCamera = c.getBoolean(
            "dragonCamera",
            "client",
            true,
            "Move the third person camera back by the ridden dragon's size.");
        dragonThirdPerson = c.getBoolean(
            "dragonAutoThirdPerson",
            "client",
            true,
            "Switch to third person on mounting a dragon, and back on dismounting.");
        dragonsteelDamage = c.getInt("dragonsteelBaseDamage", "gear", 25, 5, 1000, "Damage of a Dragonsteel sword.");
        dragonsteelUses = c
            .getInt("dragonsteelBaseDurability", "gear", 8000, 1, 1000000, "Uses of Dragonsteel tools and swords.");
        fluteDistance = c.getInt(
            "dragonFluteDistance",
            "gear",
            8,
            0,
            512,
            "Chunks within which a Dragon Flute is heard by flying pets.");
        featherDamage = c.getInt(
            "stymphalianBundleDamage",
            "gear",
            1,
            0,
            1000,
            "Damage of each feather from a Stymphalian feather bundle.");
        skeletonChance = c.getInt(
            "dragonSkeletonChance",
            "dragons",
            300,
            0,
            10000,
            "One dragon skeleton attempt per N desert, savanna or snowy chunks. Zero disables generation.");
        dragonGoldRange = c.getInt(
            "dragonGoldSearchLength",
            "dragons",
            30,
            0,
            128,
            "Blocks within which wild dragons notice a chest being opened or broken. Zero disables.");
        silverVeins = veins(c, "silver", 16);
        copperVeins = veins(c, "copper", 16);
        sapphireVeins = veins(c, "sapphire", 4);
        lilyChance = c.getInt(
            "lilyChance",
            "materials",
            32,
            0,
            10000,
            "One patch of an elemental lily per N chunks of its biomes. Zero disables generation.");
        scribeHouseWeight = c.getInt(
            "scribeHouseWeight",
            "materials",
            5,
            0,
            100,
            "Weight of the scribe's house among village buildings. Zero disables generation.");
        scribeId = c.getInt(
            "scribeVillagerId",
            "materials",
            71,
            5,
            30000,
            "Villager profession number of the scribe. Change it if another mod uses it.");
        villagersFear = c
            .getBoolean("villagersFearMonsters", "behavior", true, "Villagers run from wild dragons and monsters.");
        livestockFears = c
            .getBoolean("animalsFearMonsters", "behavior", true, "Livestock runs from wild dragons and monsters.");
        trollsSmash = c.getBoolean(
            "trollsSmashBlocks",
            "behavior",
            true,
            "Trolls break blocks between them and a target they can't reach. Needs mobGriefing.");
        amphithereVillagerRange = c.getInt(
            "amphithereVillagerSearchLength",
            "behavior",
            64,
            0,
            128,
            "Blocks within which Amphitheres defend villagers. Zero disables.");
        cockatriceChickenRange = c.getInt(
            "cockatriceChickenSearchLength",
            "behavior",
            32,
            0,
            128,
            "Blocks within which Cockatrices defend chickens. Zero disables.");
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
            180,
            0,
            10000,
            "One underground den per N chunks of a dragon's biomes. Zero disables generation.");
        roostChance = c.getInt(
            "dragonRoostChance",
            "dragons",
            360,
            0,
            10000,
            "One surface roost per N chunks of a dragon's biomes. Zero disables generation.");
        denOreRatio = c
            .getInt("dragonCaveOreRatio", "dragons", 45, 1, 10000, "One block in N of a den's walls is ore.");
        denGold = c.getInt(
            "dragonDenGoldAmount",
            "dragons",
            4,
            1,
            10000,
            "One block in N of the floor of dens and roosts has treasure.");
        dangerSeparation = c.getInt(
            "dangerousWorldGenSeparationLimit",
            "spawning",
            300,
            0,
            1000,
            "Minimum distance between two dens, and between roosts and hydra lairs.");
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
        wanderRadius = c.getInt(
            "wanderRadius",
            "myrmex",
            50,
            16,
            4000,
            "How far workers go for food at most. They start at 16 blocks and look farther when they find none.");
        myrmexStrength = c.getInt(
            "baseAttackStrength",
            "myrmex",
            3,
            1,
            10000,
            "Attack damage of a worker. Other castes scale with it.");
        ignoreDaytime = c.getBoolean("ignoreDaytime", "myrmex", false, "Leave the nest by night as by day.");
        hiveDistance = c.getInt("hiveDistance", "myrmex", 200, 0, 10000, "Least distance between generated hives.");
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
            800,
            0,
            30000000,
            "Minimum distance from spawn for dragon dens and roosts, hydra lairs and Sea Serpents.");
        hydraChance = c.getInt(
            "hydraLairChance",
            "spawning",
            60,
            0,
            10000,
            "One lair per N swamp chunks. Zero disables generation.");
        mausoleumChance = c.getInt(
            "mausoleumChance",
            "spawning",
            1024,
            0,
            10000,
            "One mausoleum per N chunks, where the land is snowy. Zero disables generation.");
        lichWeight = c
            .getInt("lichWeight", "spawning", 2, 0, 100, "Snowy biome monster weight. Zero disables natural spawns.");
        lichChance = c.getInt("lichChance", "spawning", 30, 0, 10000, "One in N Dread Lich spawn attempts succeeds.");
        hippogryphsHunt = c.getBoolean(
            "tameHippogryphsHunt",
            "creatures",
            true,
            "Tame hippogryphs told to wander hunt animals, livestock included.");
        birdsHuntAnimals = c
            .getBoolean("stymphalianBirdsHuntAnimals", "creatures", false, "Stymphalian birds attack animals too.");
        birdRange = c.getInt(
            "stymphalianBirdRange",
            "creatures",
            64,
            1,
            10000,
            "How far Stymphalian birds spot prey, in blocks.");
        birdFlockRange = c.getInt(
            "stymphalianBirdFlockRange",
            "creatures",
            40,
            1,
            10000,
            "How far away birds count as the same flock.");
        birdHeight = c.getInt(
            "stymphalianBirdFlightHeight",
            "creatures",
            80,
            10,
            10000,
            "How high Stymphalian birds fly, as a height in the world.");
        birdFeatherDrop = c.getInt(
            "stymphalianBirdFeatherDrop",
            "creatures",
            25,
            0,
            10000,
            "One in N shot feathers can be picked up. Zero means none.");
        birdFeatherDamage = c.getFloat(
            "stymphalianBirdFeatherDamage",
            "creatures",
            1,
            0,
            10000,
            "Strength of a shot feather, as of an arrow.");
        dreadRange = c.getInt(
            "dreadRange",
            "creatures",
            128,
            8,
            256,
            "How far the Dread notice and chase, in blocks. Lower is cheaper. Scuttlers always use 12.");
        trollHealth = c.getFloat("trollHealth", "creatures", 50, 1, 10000, "Health of a troll.");
        trollAttack = c.getFloat("trollAttack", "creatures", 10, 0, 10000, "Attack damage of a troll.");
        ghostHealth = c.getFloat("ghostHealth", "creatures", 30, 1, 10000, "Health of a ghost.");
        ghostAttack = c.getFloat("ghostAttack", "creatures", 3, 0, 10000, "Attack damage of a ghost.");
        hydraHealth = c.getFloat("hydraHealth", "creatures", 250, 1, 10000, "Health of a hydra.");
        serpentHealth = c
            .getFloat("seaSerpentHealth", "creatures", 20, 1, 10000, "Health of a sea serpent per unit of size.");
        serpentAttack = c
            .getFloat("seaSerpentAttack", "creatures", 4, 0, 10000, "Attack damage of a sea serpent per unit of size.");
        serpentGriefing = c.getBoolean(
            "seaSerpentGriefing",
            "creatures",
            true,
            "Sea serpents break plants, leaves and other weak blocks in their way. Needs mobGriefing.");
        amphithereHealth = c.getFloat("amphithereHealth", "creatures", 50, 1, 10000, "Health of an amphithere.");
        amphithereAttack = c.getFloat("amphithereAttack", "creatures", 7, 0, 10000, "Attack damage of an amphithere.");
        cockatriceHealth = c.getFloat("cockatriceHealth", "creatures", 40, 1, 10000, "Health of a cockatrice.");
        ghostJumpscares = c.getBoolean(
            "ghostJumpscares",
            "creatures",
            true,
            "A ghost that scares you may fly across your view, howling.");
        trollWeight = c
            .getInt("trollWeight", "spawning", 40, 0, 100, "Underground monster weight. Zero disables natural spawns.");
        graveyardChance = c.getInt(
            "graveyardChance",
            "spawning",
            784,
            0,
            10000,
            "One graveyard per N chunks, where there is land. Zero disables generation.");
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
        stymphalianBirdChance = c.getInt(
            "stymphalianBirdChance",
            "spawning",
            100,
            0,
            10000,
            "One flock per N swamp chunks away from spawn. Zero disables generation.");
        cockatriceWeight = c
            .getInt("cockatriceWeight", "spawning", 4, 0, 100, "Savanna spawn weight. Zero disables natural spawns.");
        amphithereWeight = c
            .getInt("amphithereWeight", "spawning", 50, 0, 100, "Jungle spawn weight. Zero disables natural spawns.");
        mountainWeight = c.getInt(
            "hippogryphWeight",
            "spawning",
            2,
            0,
            100,
            "Spawn weight in mountains, hills and badlands. Zero disables natural spawns.");
        hippocampusChance = c.getInt(
            "hippocampusChance",
            "spawning",
            40,
            0,
            10000,
            "One herd per N ocean chunks. Zero disables generation.");
        villageChance = c.getInt(
            "pixieVillageChance",
            "spawning",
            60,
            0,
            10000,
            "One village attempt per N forest chunks fit for pixies. Zero disables generation.");
        villageSize = c.getInt(
            "pixieVillageSize",
            "spawning",
            5,
            1,
            20,
            "Least number of roads in a pixie village. It gets up to four more.");
        steal = c.getBoolean(
            "pixiesStealItems",
            "pixies",
            true,
            "Allow wild pixies to steal stackable items outside the hotbar.");
        if (c.hasChanged()) c.save();
    }

    private static int veins(Configuration c, String ore, int count) {
        return c.getInt(
            ore + "OreVeins",
            "materials",
            count,
            0,
            128,
            "Veins of " + ore + " ore per chunk. Set to zero when another mod already generates it.");
    }
}
