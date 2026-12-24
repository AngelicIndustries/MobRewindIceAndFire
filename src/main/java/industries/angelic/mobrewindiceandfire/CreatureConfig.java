package industries.angelic.mobrewindiceandfire;

/** What creatures other than dragons and myrmex may do. The defaults are the original's. */
public final class CreatureConfig {

    public static boolean lures, eatsDrops, heals, flocks, homes, dustHoppers, stareDown, stone, regrowth, alarm,
        summons, thrallArmor, fades, roll;

    private CreatureConfig() {}

    static void load() {
        lures = Content.feature(
            "mountsFollowFood",
            Content.hippogryphs || Content.hippocampi,
            "Hippogryphs and hippocampi follow players with what they like.");
        roll = Content.feature("amphithereRoll", Content.amphitheres, "Amphitheres lean into their turns in the air.");
        eatsDrops = Content.feature(
            "petsEatDrops",
            Content.amphitheres || Content.cockatrices,
            "Amphitheres and cockatrices heal by food on the ground.");
        heals = Content.feature(
            "mountsHeal",
            Content.hippogryphs || Content.hippocampi,
            "Hippogryphs and hippocampi slowly heal by themselves.");
        flocks = Content.feature("birdFlocks", Content.birds, "Stymphalian birds fly and fight as a flock.");
        homes = Content.feature("pixiesMoveIn", Content.pixies, "Pixies move into empty Pixie Houses nearby.");
        dustHoppers = Content
            .feature("pixieDustHoppers", Content.pixies, "Hoppers take Pixie Dust out of Jars and Pixie Houses.");
        stareDown = Content.feature(
            "cockatricesMeetEyes",
            Content.cockatrices,
            "Cockatrices walk into their victim's view and make mobs look at them.");
        stone = Content.feature("trollsTurnToStone", Content.trolls, "Sunlight turns trolls into statues.");
        fades = Content.feature("ghostsFadeByDay", Content.ghosts, "Ghosts fade away under a daytime sky.");
        regrowth = Content.feature("hydraRegrowth", Content.hydras, "Severed Hydra heads grow back unless burnt.");
        alarm = Content
            .feature("seaSerpentAlarm", Content.serpents, "Hurt sea serpents call others against the attacker.");
        summons = Content.feature("dreadLichSummons", Content.dread, "Dread Liches raise other dread mobs.");
        thrallArmor = Content.feature("dreadThrallArmor", Content.dread, "Some Dread Thralls wear armor.");
    }
}
