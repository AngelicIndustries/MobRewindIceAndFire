package industries.angelic.mobrewindiceandfire.entity;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.mobrewindiceandfire.api.DragonBreathEvent;
import industries.angelic.mobrewindiceandfire.api.GriefEvent;

/** What other mods can stop, and what is said of the dead. */
public final class EventGameTests {

    private EventGameTests() {}

    /** Cancels one kind of event of one mob, as a claim mod would. */
    public static final class Veto {

        final EntityLivingBase mob;
        final Class<? extends LivingEvent> kind;
        int seen;

        Veto(TestContext t, EntityLivingBase mob, Class<? extends LivingEvent> kind) {
            this.mob = mob;
            this.kind = kind;
            MinecraftForge.EVENT_BUS.register(this);
            t.onEnd(this::lift);
        }

        void lift() {
            MinecraftForge.EVENT_BUS.unregister(this);
        }

        @SubscribeEvent
        public void grief(GriefEvent e) {
            veto(e);
        }

        @SubscribeEvent
        public void breath(DragonBreathEvent e) {
            veto(e);
        }

        private void veto(LivingEvent e) {
            if (e.entityLiving != mob || e.getClass() != kind) return;
            seen++;
            e.setCanceled(true);
        }
    }

    private static EntityIafDragon dragon(TestContext t) {
        EntityIafDragon d = t.spawn(EntityIafDragon.FireDragon::new, 0, -14);
        d.growTo(80, true);
        d.worldObj.getGameRules()
            .setOrCreateGameRule("mobGriefing", "true");
        return d;
    }

    private static int left(TestContext t, EntityLivingBase d, Block b) {
        int n = 0;
        for (int x = -4; x <= 4; x++) for (int y = 0; y <= 4; y++) for (int z = -4; z <= 4; z++)
            if (d.worldObj.getBlock((int) Math.floor(t.x(x)), (int) Math.floor(t.y(y)), (int) Math.floor(t.z(z))) == b)
                n++;
        return n;
    }

    @GameTest
    public static void griefEventKeepsBlocks(TestContext t) {
        EntityIafDragon d = dragon(t);
        t.fill(-4, 0, -4, 4, 4, 4, Blocks.planks);
        t.onEnd(() -> t.fill(-5, 0, -5, 5, 6, 5, Blocks.air));
        int all = left(t, d, Blocks.planks);
        Veto veto = new Veto(t, d, GriefEvent.class);
        DragonBreath.blast(d, d.element, d.stage(), t.x(0), t.y(2), t.z(0));
        DragonBreath.burst(d, t.x(0), t.y(2), t.z(0));
        t.check(veto.seen == 2, "asked " + veto.seen + " times");
        t.check(left(t, d, Blocks.planks) == all, "canceled, but blocks changed");
        veto.lift();
        DragonBreath.blast(d, d.element, d.stage(), t.x(0), t.y(2), t.z(0));
        t.check(left(t, d, Blocks.planks) < all, "not canceled, but nothing changed");
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void breathEventSparesVictims(TestContext t) {
        EntityIafDragon d = dragon(t);
        EntityCow cow = t.spawnVanilla(EntityCow::new, 0, 0);
        Veto veto = new Veto(t, d, DragonBreathEvent.class);
        DragonBreath.burst(d, cow.posX, cow.posY, cow.posZ);
        t.check(veto.seen == 1 && cow.getHealth() == cow.getMaxHealth() && !cow.isBurning(), "canceled breath hurt");
        veto.lift();
        DragonBreath.burst(d, cow.posX, cow.posY, cow.posZ);
        t.check(cow.getHealth() < cow.getMaxHealth(), "breath did nothing");
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void deathMessages(TestContext t) {
        EntityIafDragon d = dragon(t);
        EntityCow cow = t.spawnVanilla(EntityCow::new, 0, 0);
        for (int kind = -1; kind < 3; kind++) {
            EntityIafDragon.Element e = kind < 0 ? null : EntityIafDragon.Element.values()[kind];
            Set<String> said = new HashSet<>();
            for (int i = 0; i < 200; i++) {
                ChatComponentTranslation line = (ChatComponentTranslation) DragonBreath.source(d, e)
                    .func_151519_b(cow);
                t.check(StatCollector.canTranslate(line.getKey()), "no text for " + line.getKey());
                t.check(
                    line.getFormatArgs().length == 2 && line.getUnformattedText()
                        .contains(d.getCommandSenderName()),
                    "doesn't name the dragon: " + line.getUnformattedText());
                said.add(line.getKey());
            }
            t.check(said.size() == 3, "only says " + said);
        }
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void dragonsHaveSounds(TestContext t) throws java.io.IOException {
        com.google.gson.JsonObject sounds;
        try (java.io.Reader in = new java.io.InputStreamReader(
            EventGameTests.class.getResourceAsStream("/assets/mobrewindiceandfire/sounds.json"),
            java.nio.charset.StandardCharsets.UTF_8)) {
            sounds = new com.google.gson.JsonParser().parse(in)
                .getAsJsonObject();
        }
        java.util.List<EntityIafDragon> kinds = java.util.Arrays.asList(
            new EntityIafDragon.FireDragon(t.world()),
            new EntityIafDragon.IceDragon(t.world()),
            new EntityIafDragon.LightningDragon(t.world()));
        for (EntityIafDragon d : kinds) for (int days : new int[] { 1, 60, 110 }) {
            d.growTo(days, true);
            for (String action : new String[] { "idle", "hurt", "die", "roar", "breath", "breath_crackle" }) {
                if (action.equals("breath_crackle") && d.element != EntityIafDragon.Element.LIGHTNING) continue;
                String name = d.sound(action);
                t.check(sounds.has(name.substring(name.indexOf(':') + 1)), "no sound " + name);
            }
        }
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void feetFindTheGround(TestContext t) {
        EntityIafDragon d = t.spawn(EntityIafDragon.FireDragon::new, 0, 0);
        d.growTo(100, true);
        t.onEnd(() -> t.fill(0, 0, -9, 16, 0, 9, Blocks.air));
        d.setPosition(t.x(0), t.y(0), t.z(0));
        d.renderYawOffset = 0;
        for (int i = 0; i < 8; i++) d.footing.update(d);
        for (int leg = 0; leg < 4; leg++) t.check(d.footing.drop(leg, 1) == 0, "bends on flat ground");
        // Its left side on a step, which leaves the right wing a block above the ground.
        t.fill(0, 0, -9, 16, 0, 9, Blocks.stone);
        d.setPosition(t.x(0), t.y(1), t.z(0));
        d.footing.update(d);
        t.check(d.footing.drop(3, 1) == .25F, "moves at once");
        for (int i = 0; i < 8; i++) d.footing.update(d);
        t.check(d.footing.drop(2, 1) == 0, "left wing at " + d.footing.drop(2, 1));
        t.check(d.footing.drop(3, 1) == 1, "right wing at " + d.footing.drop(3, 1));
        t.sequence()
            .succeed();
    }
}
