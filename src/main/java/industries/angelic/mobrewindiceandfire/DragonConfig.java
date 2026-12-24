package industries.angelic.mobrewindiceandfire;

import net.minecraftforge.common.config.Configuration;

/** What dragons may do, and how strong they are. The defaults are the original's. */
public final class DragonConfig {

    public static int griefing, breakCooldown, targetRange, wanderRange, hungerTicks, maxFlight, flapNoise;
    public static boolean tamedGriefing, healsFromBiting, sleep, digWhenStuck, explosive;
    public static double health, damage, dropChance, flightSpeed;
    public static final double[] elementDamage = new double[3];
    public static boolean charges, airAttacks, wingBlast, tailWhack, shakePrey, frozen, breathTerrain, reverts, roars,
        glide, pitch, roll, eatsItems, tempt, returnsHome, breathEffects, lavaSwimming, nests, partDamage,
        forgeByproducts, dropSkull, dropHeart, dropBlood, dust, idleLook, epicRoar;

    private DragonConfig() {}

    static void load(Configuration c) {
        griefing = c.getInt(
            "dragonGriefing",
            "dragons",
            0,
            0,
            2,
            "0 lets dragons break and change blocks, 1 only weak ones, 2 none. Needs mobGriefing.");
        tamedGriefing = c.getBoolean("tamedDragonGriefing", "dragons", true, "Tame dragons follow dragonGriefing too.");
        breakCooldown = c.getInt(
            "dragonBreakBlockCooldown",
            "dragons",
            5,
            0,
            10000,
            "Ticks between the blocks a stage 3 or older dragon breaks by pushing into them.");
        digWhenStuck = c
            .getBoolean("dragonDigWhenStuck", "dragons", true, "Wild dragons break blocks when they can't move on.");
        dropChance = number(c, "dragonBlockBreakingDropChance", .1, 0, 1, "Chance that a broken block drops.");
        targetRange = c
            .getInt("dragonTargetSearchLength", "dragons", 128, 1, 256, "Blocks within which wild dragons find prey.");
        wanderRange = c.getInt(
            "dragonWanderFromHomeDistance",
            "dragons",
            40,
            1,
            256,
            "Blocks a dragon wanders from its home or roost.");
        hungerTicks = c.getInt("dragonHungerTickRate", "dragons", 3000, 1, 1000000, "Ticks per point of hunger.");
        maxFlight = c.getInt("maxDragonFlight", "dragons", 256, 100, 4096, "How high dragons fly.");
        flapNoise = c.getInt("dragonFlapNoiseDistance", "dragons", 4, 0, 16, "Loudness of dragon wings.");
        healsFromBiting = c.getBoolean("canDragonsHealFromBiting", "dragons", true, "Bites heal the dragon.");
        sleep = c
            .getBoolean("doDragonsSleep", "dragons", true, "Dragons sleep at night, and Lightning Dragons by day.");
        explosive = c
            .getBoolean("explosiveDragonBreath", "dragons", false, "Charges explode on top of their own damage.");
        health = number(c, "dragonHealth", 500, 1, 100000, "Health of a full grown dragon.");
        damage = number(c, "dragonAttackDamage", 17, 1, 10000, "Bite damage of a full grown dragon.");
        elementDamage[0] = number(c, "dragonAttackDamageFire", 2, 0, 10000, "Fire breath damage per stage.");
        elementDamage[1] = number(c, "dragonAttackDamageIce", 2.5, 0, 10000, "Ice breath damage per stage.");
        elementDamage[2] = number(
            c,
            "dragonAttackDamageLightning",
            3.5,
            0,
            10000,
            "Lightning breath damage per stage.");
        flightSpeed = number(c, "dragonFlightSpeedMod", 1, .1, 2, "Dragon flight speed.");

        charges = feature("dragonCharges", "Dragons launch fire, ice and lightning charges.");
        airAttacks = feature("dragonAirAttacks", "Hover blasts, scorching passes and tackles from the air.");
        wingBlast = feature("dragonWingBlast", "Dragons blow their target away with their wings.");
        tailWhack = feature("dragonTailWhack", "Dragons hit their target with their tail.");
        shakePrey = feature("dragonShakePrey", "Dragons shake small prey in their mouth.");
        frozen = feature("frozenStatus", "Ice breath freezes its victims. Slows them instead when off.");
        breathTerrain = feature("breathChangesTerrain", "Breath and charges change the ground. Needs mobGriefing.");
        reverts = feature("breathTerrainReverts", "Ground changed by breath turns back over time.");
        roars = feature("dragonRoarEffects", "Old dragons weaken others and strengthen their owner's side by roaring.");
        epicRoar = feature("dragonEpicRoar", "The longer, deeper roar.");
        glide = feature("dragonGlide", "Sprinting on a dragon runs or glides faster.");
        pitch = feature("dragonPitch", "Dragons tilt when they climb or dive.");
        roll = feature("dragonRoll", "Dragons lean into their turns in the air.");
        eatsItems = feature("dragonsEatItems", "Hungry dragons eat food lying around.");
        tempt = feature("dragonsFollowStew", "Dragons follow players with their stew.");
        returnsHome = feature("dragonsReturnHome", "Dragons fly back to their home or roost to sleep.");
        breathEffects = feature("dragonBreathVisuals", "The original's breath particles and lightning bolts.");
        lavaSwimming = feature("fireDragonsSwimInLava", "Fire Dragons swim in lava.");
        nests = feature("dragonsBuildNests", "Breeding dragons turn the ground under the mother into a nest.");
        partDamage = feature("dragonPartDamage", "Hits to a dragon's head and tail tip hurt more, to its wings less.");
        forgeByproducts = feature(
            "forgeByproducts",
            "Dragonforges burn anything they have no recipe for to ash, or dragon ice.");
        dropSkull = c.getBoolean("dragonDropSkull", "dragons", true, "Dragon corpses give their skull.");
        dropHeart = c.getBoolean("dragonDropHeart", "dragons", true, "Dragon corpses give their heart.");
        dropBlood = c.getBoolean("dragonDropBlood", "dragons", true, "Dragon corpses give blood in glass bottles.");
        dust = feature("dragonDust", "Wingbeats raise dust near the ground.");
        idleLook = feature("dragonIdleLook", "Dragons look around and at players nearby.");
    }

    private static boolean feature(String name, String description) {
        return Content.feature(name, Content.dragons, description);
    }

    private static double number(Configuration c, String name, double value, double min, double max, String text) {
        net.minecraftforge.common.config.Property p = c.get("dragons", name, value, text, min, max);
        return Math.max(min, Math.min(max, p.getDouble(value)));
    }
}
