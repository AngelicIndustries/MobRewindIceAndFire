package industries.angelic.mobrewindiceandfire.entity;

import java.util.function.Function;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.Vec3;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import industries.angelic.behavioral.gametest.CrowdCost;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Dragonsteel;
import industries.angelic.mobrewindiceandfire.Frozen;
import industries.angelic.mobrewindiceandfire.block.DragonBlocks;
import industries.angelic.mobrewindiceandfire.block.DragonForge;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

public final class DragonsGameTests {

    private DragonsGameTests() {}

    private static EntityIafDragon dragon(TestContext t, Function<World, EntityIafDragon> kind, int days, double x,
        double z) {
        EntityIafDragon d = t.spawn(kind, x, z);
        d.growTo(days, true);
        // A world without players stops after a minute.
        t.always("the world runs", () -> {
            t.world()
                .resetUpdateEntityTick();
            return true;
        });
        return d;
    }

    /** Other tests put the rule back as they end, so it is set every tick. */
    private static void griefing(TestContext t, boolean on) {
        GameRules rules = t.world()
            .getGameRules();
        String before = rules.getGameRuleStringValue("mobGriefing");
        rules.setOrCreateGameRule("mobGriefing", "" + on);
        t.onEnd(() -> rules.setOrCreateGameRule("mobGriefing", before));
        t.always("rule", () -> {
            rules.setOrCreateGameRule("mobGriefing", "" + on);
            return true;
        });
    }

    private static Block at(TestContext t, int x, int y, int z) {
        return t.world()
            .getBlock((int) Math.floor(t.x(x)), (int) Math.floor(t.y(y)), (int) Math.floor(t.z(z)));
    }

    private static int count(TestContext t, int x, int y, int z, java.util.function.Predicate<Block> test) {
        int n = 0;
        for (int i = -x; i <= x; i++) for (int j = Math.min(0, y - 3); j <= y; j++)
            for (int k = -z; k <= z; k++) if (test.test(at(t, i, j, k))) n++;
        return n;
    }

    private static void charge(TestContext t, Element element, boolean grief) {
        griefing(t, grief);
        t.fill(-5, -1, -5, 5, -1, 5, Blocks.stone);
        t.onEnd(() -> t.fill(-6, 0, -6, 6, 4, 6, Blocks.air));
        EntityPig thrower = t.spawn(EntityPig::new, 0, -12), victim = t.spawn(EntityPig::new, 1, 0);
        thrower.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0);
        victim.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0);
        Vec3 from = Vec3.createVectorHelper(t.x(0), t.y(2), t.z(-9));
        t.check(EntityDragonCharge.launch(thrower, element, 3, from, 0, -.22, 1) != null, "no charge");
        t.sequence()
            .waitUntil("the pig is hurt", () -> victim.getHealth() < victim.getMaxHealth(), 100)
            .waitTicks(1)
            .then(() -> {
                int changed = count(t, 5, 2, 5, DragonBlocks::changed);
                t.check(grief ? changed > 0 : changed == 0, "changed " + changed + " blocks");
                if (!victim.isEntityAlive()) return;
                if (element == Element.FIRE) t.check(victim.isBurning(), "not burning");
                if (element == Element.ICE) t.check(Frozen.ticks(victim) > 300, "not frozen");
            })
            .succeed();
    }

    @GameTest(timeout = 140, description = "a fire charge flies, hurts, burns and chars the ground")
    public static void fireCharge(TestContext t) {
        charge(t, Element.FIRE, true);
    }

    @GameTest(timeout = 140, description = "an ice charge freezes its victim and the ground")
    public static void iceCharge(TestContext t) {
        charge(t, Element.ICE, true);
    }

    @GameTest(timeout = 140, description = "a lightning charge crackles the ground")
    public static void lightningCharge(TestContext t) {
        charge(t, Element.LIGHTNING, true);
    }

    @GameTest(timeout = 140, description = "a charge leaves the world alone without mobGriefing")
    public static void harmlessCharge(TestContext t) {
        charge(t, Element.FIRE, false);
    }

    @GameTest(timeout = 40, description = "changed ground turns back, what a player placed doesn't")
    public static void groundReverts(TestContext t) {
        Block charred = DragonBlocks.get(Element.FIRE, DragonBlocks.Kind.STONE);
        int x = (int) Math.floor(t.x(0)), y = (int) Math.floor(t.y(0)), z = (int) Math.floor(t.z(0));
        t.world()
            .setBlock(x, y, z, charred, 1, 3);
        t.world()
            .setBlock(x + 2, y, z, charred, 0, 3);
        t.onEnd(() -> t.fill(0, 0, 0, 2, 0, 0, Blocks.air));
        for (int i = 0; i < 60; i++) for (int j = 0; j < 3; j += 2) t.world()
            .getBlock(x + j, y, z)
            .updateTick(t.world(), x + j, y, z, t.world().rand);
        t.check(at(t, 0, 0, 0) == Blocks.stone, "didn't turn back");
        t.check(at(t, 2, 0, 0) == charred, "a placed one turned back");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 120, description = "frozen creatures hardly move until they thaw, and fire thaws them")
    public static void frozen(TestContext t) {
        EntityPig cold = t.spawn(EntityPig::new, 0, 0), burnt = t.spawn(EntityPig::new, 6, 0);
        EntityIafDragon ice = dragon(t, EntityIafDragon.IceDragon::new, 5, 12, 0);
        for (EntityLivingBase e : new EntityLivingBase[] { cold, burnt, ice }) Frozen.freeze(e, 60);
        t.check(Frozen.ticks(cold) > 0 && Frozen.ticks(ice) == 0, "wrong ones froze");
        burnt.setFire(5);
        // Its own steps still creep forward in the ice, as in the original.
        cold.tasks.taskEntries.clear();
        double[] start = new double[2];
        t.sequence()
            .waitTicks(3)
            .then(() -> {
                t.check(Frozen.ticks(burnt) == 0 && !burnt.isBurning(), "fire should thaw it and go out");
                start[0] = cold.posX;
                start[1] = cold.posZ;
                cold.motionX = 1;
            })
            .waitTicks(20)
            .then(
                () -> t.check(
                    Math.hypot(cold.posX - start[0], cold.posZ - start[1]) < 1.4 && Frozen.ticks(cold) > 0,
                    "moved " + (cold.posX - start[0])))
            .waitUntil("thaws", () -> Frozen.ticks(cold) == 0, 60)
            .succeed();
    }

    private static void melee(TestContext t, DragonCombat.Ground move, java.util.function.BooleanSupplier also) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 80, 0, -5);
        EntityCow cow = t.spawn(EntityCow::new, 0, 0);
        cow.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.maxHealth)
            .setBaseValue(400);
        cow.setHealth(400);
        boolean[] seen = new boolean[2];
        griefing(t, false);
        t.always("it keeps to one move", () -> {
            if (cow.getHealth() < 400) return true;
            d.setAttackTarget(cow);
            d.combat.grounded = true;
            d.combat.ground = move;
            seen[0] |= d.combat.act.name()
                .equals(move.name());
            seen[1] |= cow.ridingEntity == d;
            return true;
        });
        t.sequence()
            .waitUntil("hurts the cow", () -> cow.getHealth() < 400, 380)
            .then(() -> {
                t.check(seen[0], "never played " + move);
                t.check(cow.ridingEntity == null, "still holds it");
                t.check(move != DragonCombat.Ground.SHAKE || seen[1], "never picked it up");
            })
            .waitUntil("follows through", also == null ? () -> true : also, 40)
            .succeed();
    }

    @GameTest(timeout = 450)
    public static void bites(TestContext t) {
        melee(t, DragonCombat.Ground.BITE, null);
    }

    @GameTest(timeout = 450)
    public static void whacksWithItsTail(TestContext t) {
        melee(t, DragonCombat.Ground.TAIL, null);
    }

    @GameTest(timeout = 450)
    public static void blastsWithItsWings(TestContext t) {
        melee(t, DragonCombat.Ground.WINGS, null);
    }

    @GameTest(timeout = 450)
    public static void shakesItsPrey(TestContext t) {
        // Every other time it settles for a bite, so hold it to shaking.
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 80, 0, -5);
        EntityCow cow = t.spawn(EntityCow::new, 0, 0);
        cow.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.maxHealth)
            .setBaseValue(400);
        cow.setHealth(400);
        boolean[] held = new boolean[2];
        griefing(t, false);
        t.always("it wants to shake", () -> {
            if (!held[0]) {
                d.setAttackTarget(cow);
                d.combat.grounded = true;
                d.combat.ground = DragonCombat.Ground.SHAKE;
            }
            if (cow.ridingEntity == d) held[0] = true;
            return true;
        });
        float[] before = new float[1];
        t.sequence()
            .waitUntil("picks it up", () -> held[0], 420)
            .waitTicks(2)
            .then(() -> {
                before[0] = cow.getHealth();
                t.check(cow.getDistanceToEntity(d) < 12, "carries it elsewhere");
            })
            .waitUntil("lets go", () -> cow.ridingEntity == null, 70)
            .then(() -> t.check(cow.getHealth() < before[0] - 10, "no damage, " + cow.getHealth()))
            .succeed();
    }

    private static void air(TestContext t, DragonCombat.Air move, boolean charges) {
        griefing(t, false);
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 60, 0, -14);
        TestPlayer prey = t.player("Prey" + move, 0, 8)
            .undying();
        boolean[] seen = new boolean[2];
        t.always("it keeps to one move", () -> {
            if (prey.attacks() > 0) return true;
            d.setAttackTarget(prey.entity());
            d.combat.grounded = false;
            d.combat.air = move;
            if (!d.airborne()) d.fly(true);
            seen[0] |= !t.world()
                .getEntitiesWithinAABB(EntityDragonCharge.class, d.boundingBox.expand(40, 40, 40))
                .isEmpty();
            seen[1] |= d.streaming();
            return true;
        });
        t.sequence()
            .waitUntil("hits the player", () -> prey.attacks() > 0, 580)
            .then(() -> t.check(charges ? seen[0] : move != DragonCombat.Air.SCORCH || seen[1], "used something else"))
            .succeed();
    }

    @GameTest(timeout = 600)
    public static void hoverBlast(TestContext t) {
        air(t, DragonCombat.Air.HOVER, true);
    }

    @GameTest(timeout = 600)
    public static void scorchStream(TestContext t) {
        air(t, DragonCombat.Air.SCORCH, false);
    }

    @GameTest(timeout = 600)
    public static void tackleDive(TestContext t) {
        air(t, DragonCombat.Air.TACKLE, false);
    }

    private static void wall(TestContext t, boolean grief, int days) {
        griefing(t, grief);
        EntityIafDragon d = dragon(t, EntityIafDragon.IceDragon::new, days, 0, -12);
        // Any further off and it would take to the air.
        TestPlayer prey = t.player("Behind" + days + grief, 0, 5)
            .undying();
        t.fill(-20, 0, 0, 20, 14, 0, Blocks.planks);
        t.onEnd(() -> t.fill(-20, 0, 0, 20, 14, 0, Blocks.air));
        t.always("it stays on the ground", () -> {
            d.setAttackTarget(prey.entity());
            d.combat.ground = DragonCombat.Ground.BITE;
            d.combat.grounded = true;
            d.fly(false);
            d.motionZ = .25;
            return true;
        });
        TestContext.Sequence s = t.sequence();
        if (grief) s.waitUntil("breaks through", () -> count(t, 5, 3, 0, b -> b == Blocks.air) > 5, 380);
        else s.waitTicks(200)
            .then(() -> t.check(at(t, 0, 1, 0) == Blocks.planks, "broke it"));
        s.succeed();
    }

    @GameTest(timeout = 400, description = "a grown dragon breaks the wall it pushes into")
    public static void breaksWalls(TestContext t) {
        wall(t, true, 80);
    }

    @GameTest(timeout = 260, description = "it doesn't without mobGriefing")
    public static void sparesWalls(TestContext t) {
        wall(t, false, 80);
    }

    @GameTest(timeout = 100, description = "a wild dragon finds a player 100 blocks away")
    public static void farSight(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.LightningDragon::new, 60, 0, -12);
        TestPlayer far = t.player("FarAway", 0, 0);
        far.entity()
            .setPosition(t.x(0), t.y(60), t.z(80));
        t.always("in place", () -> {
            far.entity()
                .setPosition(t.x(0), t.y(60), t.z(80));
            if (d.getAttackTarget() == null) d.wake();
            return true;
        });
        t.sequence()
            .waitUntil("targets", () -> d.getAttackTarget() == far.entity(), 80)
            .succeed();
    }

    private static TestPlayer mount(TestContext t, EntityIafDragon d, String name) {
        TestPlayer rider = t.player(name, 3, -14);
        d.tame(rider.entity());
        d.fly(true);
        rider.ride(d);
        return rider;
    }

    @GameTest(timeout = 80, description = "sprinting in the air glides faster and leans with the climb")
    public static void glides(TestContext t) {
        EntityIafDragon slow = dragon(t, EntityIafDragon.FireDragon::new, 60, 0, -14);
        slow.setPosition(slow.posX, slow.posY + 30, slow.posZ);
        TestPlayer rider = mount(t, slow, "Glider");
        rider.steer(1, 0);
        double[] z = new double[3];
        t.always("keys", () -> {
            if (z[1] != 0) {
                slow.attackCommand(4);
                rider.entity().rotationPitch = -30;
            } else slow.attackCommand(0);
            return true;
        });
        t.sequence()
            .waitTicks(20)
            .then(() -> z[0] = slow.posZ)
            .waitTicks(10)
            .then(() -> {
                z[0] = slow.posZ - z[0];
                z[1] = slow.posZ;
            })
            .waitTicks(20)
            .then(() -> z[1] = slow.posZ)
            .waitTicks(10)
            .then(() -> {
                double glide = slow.posZ - z[1];
                t.check(glide > z[0] * 1.1, "glided " + glide + " after " + z[0]);
                t.check(slow.lean(1) < -5, "leans " + slow.lean(1));
                t.check(slow.posY > t.y(31), "didn't climb");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a rider's breath reaches what they look at, and charges fly")
    public static void riderBreathes(TestContext t) {
        griefing(t, false);
        EntityIafDragon d = dragon(t, EntityIafDragon.IceDragon::new, 60, 0, -14);
        TestPlayer rider = mount(t, d, "Breather");
        d.fly(false);
        EntityCow cow = t.spawn(EntityCow::new, 0, 2);
        boolean[] seen = new boolean[1];
        t.always("breathes", () -> {
            rider.lookAt(cow);
            d.attackCommand(1);
            seen[0] |= d.streaming();
            return true;
        });
        t.always(
            "its breath goes the right way from the start",
            () -> !d.breathing() || cow.getDistance(d.aim(0), d.aim(1), d.aim(2)) < 24);
        t.sequence()
            .waitUntil("the cow is hurt", () -> cow.getHealth() < cow.getMaxHealth(), 180)
            .succeed();
    }

    @GameTest(timeout = 200, description = "an old dragon's roar weakens others and heartens its owner")
    public static void roars(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 100, 0, -8);
        TestPlayer owner = t.player("Master", 0, 6);
        d.tame(owner.entity());
        EntityPig pig = t.spawn(EntityPig::new, 4, 6);
        d.combat.roar();
        t.check(
            owner.entity()
                .isPotionActive(Potion.damageBoost),
            "owner got nothing");
        t.check(pig.isPotionActive(Potion.weakness), "pig isn't weak");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 300, description = "a hungry dragon eats meat off the ground, and not bread")
    public static void eatsDrops(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 30, 0, -6);
        d.tame(
            t.player("Feeder", 14, 14)
                .entity());
        int before = d.hunger();
        EntityItem bread = new EntityItem(t.world(), t.x(-3), t.y(0), t.z(0), new ItemStack(Items.bread));
        EntityItem beef = new EntityItem(t.world(), t.x(3), t.y(0), t.z(0), new ItemStack(Items.beef));
        t.world()
            .spawnEntityInWorld(bread);
        t.world()
            .spawnEntityInWorld(beef);
        t.sequence()
            .waitUntil("eats the beef", () -> beef.isDead, 280)
            .then(() -> {
                t.check(!bread.isDead, "ate the bread");
                t.check(d.hunger() >= before + 29, "hunger " + before + " to " + d.hunger());
            })
            .succeed();
    }

    @GameTest(timeout = 60, description = "lightning dragons sleep by day, the others stay up, pets at heel too")
    public static void sleeps(TestContext t) {
        long time = t.world()
            .getWorldTime();
        t.onEnd(
            () -> t.world()
                .setWorldTime(time));
        t.always("day", () -> {
            t.world()
                .setWorldTime(6000);
            return true;
        });
        EntityPlayer owner = t.player("Keeper", 0, 14)
            .entity();
        EntityIafDragon bolt = dragon(t, EntityIafDragon.LightningDragon::new, 30, -12, 0);
        EntityIafDragon fire = dragon(t, EntityIafDragon.FireDragon::new, 30, 12, 0);
        EntityIafDragon heel = dragon(t, EntityIafDragon.LightningDragon::new, 30, 0, -12);
        for (EntityIafDragon d : new EntityIafDragon[] { bolt, fire, heel }) d.tame(owner);
        heel.orders.mode = PetOrders.FOLLOW;
        t.sequence()
            .waitUntil("the lightning dragon sleeps", bolt::asleep, 50)
            .then(() -> t.check(!fire.asleep() && !heel.asleep(), "wrong ones sleep"))
            .succeed();
    }

    @GameTest(timeout = 400, description = "a dragon goes back home before it sleeps")
    public static void goesHome(TestContext t) {
        long time = t.world()
            .getWorldTime();
        t.onEnd(
            () -> t.world()
                .setWorldTime(time));
        t.always("day", () -> {
            t.world()
                .setWorldTime(6000);
            return true;
        });
        EntityIafDragon d = dragon(t, EntityIafDragon.LightningDragon::new, 30, 0, -14);
        d.tame(
            t.player("Homebody", 14, 14)
                .entity());
        d.orders.home = new ChunkCoordinates(
            (int) Math.floor(t.x(0)),
            (int) Math.floor(t.y(0)),
            (int) Math.floor(t.z(10)));
        t.sequence()
            .waitUntil("sleeps", d::asleep, 380)
            .then(() -> t.check(Math.abs(d.posZ - t.z(10)) < 6, "sleeps " + (d.posZ - t.z(10)) + " from home"))
            .succeed();
    }

    @GameTest(timeout = 40, description = "no move of any dragon loses its hit parts")
    public static void posesHold(TestContext t) {
        for (Element element : Element.values()) for (boolean air : new boolean[] { false, true }) {
            EntityIafDragon d = element.create(t.world());
            d.setPosition(t.x(0), t.y(10), t.z(0));
            d.growTo(60, true);
            if (air) d.fly(true);
            for (DragonCombat.Act act : DragonCombat.Act.values()) {
                for (int tick = 0; tick <= act.ticks; tick++) {
                    d.combat.act = act;
                    d.combat.tick = tick;
                    d.ticksExisted++;
                    d.pose();
                    for (HitPart part : (HitPart[]) d.getParts())
                        if (!(Math.abs(part.posX - d.posX) < 60) || !(Math.abs(part.posY - d.posY) < 60)
                            || !(Math.abs(part.posZ - d.posZ) < 60)) {
                                t.fail(element + " " + act + " " + tick + " " + part.field_146032_b + " " + part.posX);
                                return;
                            }
                }
            }
        }
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 80, description = "a flying dragon survives slowness that leaves it no speed")
    public static void slowedFlight(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 60, 0, -12);
        t.check(d.startWanderFlight(t.x(0), t.y(10), t.z(12)), "didn't take off");
        d.addPotionEffect(new net.minecraft.potion.PotionEffect(Potion.moveSlowdown.id, 200, 6));
        t.always("somewhere", () -> d.motionX == d.motionX && d.posY == d.posY);
        t.sequence()
            .waitTicks(60)
            .succeed();
    }

    @GameTest(timeout = 20, description = "the club takes more than a wing does")
    public static void partsCount(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 60, 0, 0);
        d.tame(
            t.player("Weigher", 14, 14)
                .entity());
        float[] lost = new float[2];
        t.sequence()
            .waitTicks(5)
            .then(() -> {
                for (net.minecraft.entity.Entity part : d.getParts()) {
                    HitPart hit = (HitPart) part;
                    int i = hit.harm > 1 ? 0 : hit.harm < 1 ? 1 : -1;
                    if (i < 0 || lost[i] > 0) continue;
                    d.setHealth(100);
                    d.hurtResistantTime = 0;
                    hit.attackEntityFrom(net.minecraft.util.DamageSource.generic, 10);
                    lost[i] = 100 - d.getHealth();
                }
                t.check(lost[0] == 15 && lost[1] == 5, "head " + lost[0] + ", wing " + lost[1]);
            })
            .succeed();
    }

    @GameTest(timeout = 20, description = "a bolt heals a lightning dragon")
    public static void likesLightning(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.LightningDragon::new, 60, 0, 0);
        d.setHealth(50);
        d.onStruckByLightning(null);
        t.check(d.getHealth() == 65 && !d.isBurning(), "health " + d.getHealth());
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 200, description = "a pair of dragons leaves an egg on a nest, and experience")
    public static void nests(TestContext t) {
        griefing(t, true);
        t.fill(-8, -1, -8, 8, -1, 8, Blocks.grass);
        EntityPlayer owner = t.player("Breeder", 14, 14)
            .entity();
        EntityIafDragon a = dragon(t, EntityIafDragon.FireDragon::new, 125, 0, 0);
        EntityIafDragon b = dragon(t, EntityIafDragon.FireDragon::new, 125, 0, 4);
        a.tame(owner);
        b.tame(owner);
        a.breed(b);
        net.minecraft.util.AxisAlignedBB box = a.boundingBox.expand(20, 20, 20);
        t.check(
            t.world()
                .getEntitiesWithinAABB(EntityIafDragonEgg.class, box)
                .size() == 1,
            "no egg");
        t.check(
            !t.world()
                .getEntitiesWithinAABB(net.minecraft.entity.item.EntityXPOrb.class, box)
                .isEmpty(),
            "no experience");
        int nest = count(t, 8, 0, 8, x -> x == DragonBlocks.nest);
        t.check(nest >= 8, "nest of " + nest);
        t.onEnd(() -> t.fill(-8, -1, -8, 8, -1, 8, Blocks.grass));
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 340, description = "an ice dragon comes out of the water after prey on land")
    public static void leavesWater(TestContext t) {
        griefing(t, false);
        t.fill(-20, 0, -20, 20, 5, 4, Blocks.water);
        t.fill(-20, 0, 5, 20, 5, 5, Blocks.stone);
        t.onEnd(() -> t.fill(-20, 0, -20, 20, 5, 5, Blocks.air));
        EntityIafDragon d = dragon(t, EntityIafDragon.IceDragon::new, 40, 0, -8);
        d.setPosition(d.posX, t.y(2), d.posZ);
        TestPlayer prey = t.player("Dry", 0, 12)
            .undying();
        t.always("target", () -> {
            d.setAttackTarget(prey.entity());
            return true;
        });
        t.sequence()
            .waitUntil("swims", d::swimming, 40)
            .waitUntil("lands on the shore", () -> !d.isInWater() && d.posZ > t.z(6), 280)
            .succeed();
    }

    @GameTest(timeout = 200, description = "a hungry pet hunts what feeds it, never monsters by itself")
    public static void petsHuntFood(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 35, 0, -8);
        d.setTamed(true);
        EntityZombie zombie = t.spawnVanilla(CrowdCost::zombie, 0, 0);
        net.minecraft.entity.passive.EntityCow cow = t.spawnVanilla(net.minecraft.entity.passive.EntityCow::new, 0, 10);
        t.always("leaves the zombie alone", () -> d.getAttackTarget() != zombie);
        t.sequence()
            .waitUntil("it hunts the cow", () -> d.getAttackTarget() == cow, 60)
            .waitTicks(60)
            .succeed();
    }

    @GameTest(timeout = 200, description = "a name on an egg stays with the hatchling")
    public static void eggNames(TestContext t) {
        TestPlayer keeper = t.player("Keeper", 6, 0);
        int x = (int) Math.floor(t.x(0)), y = (int) Math.floor(t.y(0)), z = (int) Math.floor(t.z(0));
        ItemStack stack = new ItemStack(DragonItems.egg[0]);
        stack.setStackDisplayName("Ember");
        stack.getItem()
            .onItemUse(stack, keeper.entity(), t.world(), x, y - 1, z, 1, 0, 0, 0);
        java.util.List<?> eggs = t.world()
            .getEntitiesWithinAABB(
                EntityIafDragonEgg.class,
                AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1));
        t.check(eggs.size() == 1, eggs.size() + " eggs");
        EntityIafDragonEgg egg = (EntityIafDragonEgg) eggs.get(0);
        t.check(
            egg.getCustomNameTag()
                .equals("Ember"),
            "the egg lost its name");
        NBTTagCompound tag = new NBTTagCompound();
        egg.writeEntityToNBT(tag);
        tag.setInteger("DragonAge", Config.dragonEggTime - 5);
        egg.readEntityFromNBT(tag);
        t.always("fire", () -> {
            if (!egg.isDead) t.world()
                .setBlock(x, y, z, Blocks.fire, 0, 2);
            return true;
        });
        t.onEnd(
            () -> t.world()
                .setBlockToAir(x, y, z));
        t.sequence()
            .waitUntil("it hatches", () -> egg.isDead, 40)
            .then(() -> {
                java.util.List<?> young = t.world()
                    .getEntitiesWithinAABB(EntityIafDragon.FireDragon.class, egg.boundingBox.expand(3, 3, 3));
                t.check(young.size() == 1, young.size() + " hatchlings");
                EntityIafDragon d = (EntityIafDragon) young.get(0);
                t.check(
                    d.getCustomNameTag()
                        .equals("Ember") && d.owns(keeper.entity()),
                    "named " + d.getCustomNameTag());
                d.setDead();
            })
            .succeed();
    }

    static DragonForge.Core forge(TestContext t, Element e) {
        int n = e.ordinal();
        t.fill(-1, 0, -1, 1, 2, 1, Dragonsteel.brick[n]);
        for (int x = -1; x <= 1; x += 2)
            for (int y = 0; y <= 2; y += 2) for (int z = -1; z <= 1; z += 2) t.fill(x, y, z, x, y, z, Dragonsteel.bone);
        t.fill(0, 1, 0, 0, 1, 0, Dragonsteel.core[n]);
        t.fill(0, 1, -1, 0, 1, -1, Dragonsteel.input[n]);
        t.onEnd(() -> t.fill(-1, 0, -1, 1, 2, 1, Blocks.air));
        return (DragonForge.Core) t.world()
            .getTileEntity((int) Math.floor(t.x(0)), (int) Math.floor(t.y(1)), (int) Math.floor(t.z(0)));
    }

    @GameTest(description = "a lightning forge still consumes one iron and one matching blood after 1000 heated ticks")
    public static void forgeSteel(TestContext t) {
        DragonForge.Core core = forge(t, Element.LIGHTNING);
        int i = Element.LIGHTNING.ordinal();
        net.minecraft.util.MovingObjectPosition port = new net.minecraft.util.MovingObjectPosition(
            core.xCoord,
            core.yCoord,
            core.zCoord - 1,
            2,
            net.minecraft.util.Vec3.createVectorHelper(0, 0, 0));
        core.setInventorySlotContents(0, new ItemStack(Items.iron_ingot, 2));
        core.setInventorySlotContents(1, new ItemStack(DragonItems.blood[i], 2));
        for (int tick = 0; tick < 1000; tick++) {
            t.check(core.progress() == tick, "progress diverged");
            if (tick % 5 == 0) t.check(DragonForge.heat(t.world(), port, Element.LIGHTNING), "rejected dragon breath");
            core.updateEntity();
        }
        t.check(
            core.getStackInSlot(2)
                .getItem() == Dragonsteel.ingot[i],
            "wrong ingot");
        t.check(core.getStackInSlot(0).stackSize == 1 && core.getStackInSlot(1).stackSize == 1, "wrong input costs");
        t.sequence()
            .succeed();
    }

    /** What a forge makes of cobblestone, and how full a comparator finds it. */
    private static void forges(TestContext t, Element e, Block out) {
        DragonForge.Core core = forge(t, e);
        t.check(core.port() != null, "the forge is incomplete");
        EntityIafDragon d = dragon(t, e::create, 40, 0, -9);
        d.setTamed(true);
        d.stay(true);
        d.renderYawOffset = d.rotationYawHead = d.rotationYaw = 0;
        int x = core.xCoord, y = core.yCoord, z = core.zCoord;
        java.util.function.IntSupplier reads = () -> t.world()
            .getBlock(x, y, z)
            .getComparatorInputOverride(t.world(), x, y, z, 0);
        t.check(reads.getAsInt() == 0, "an empty forge reads " + reads.getAsInt());
        core.setInventorySlotContents(0, new ItemStack(Blocks.cobblestone, 64));
        t.check(reads.getAsInt() == 5, "a third full forge reads " + reads.getAsInt());
        t.sequence()
            .waitUntil("something comes out", () -> core.getStackInSlot(2) != null, 260)
            .then(() -> {
                t.check(
                    core.getStackInSlot(2)
                        .getItem() == net.minecraft.item.Item.getItemFromBlock(out),
                    "made " + core.getStackInSlot(2));
                t.check(core.getStackInSlot(0).stackSize == 63, "used more than one");
            })
            .succeed();
    }

    @GameTest(timeout = 300, description = "a fire forge burns other things to ash and a comparator reads it")
    public static void forgeAsh(TestContext t) {
        forges(t, Element.FIRE, DragonBlocks.ash);
    }

    @GameTest(timeout = 300, description = "an ice forge freezes other things to dragon ice")
    public static void forgeIce(TestContext t) {
        forges(t, Element.ICE, DragonBlocks.dragonIce);
    }

    @GameTest(timeout = 60, description = "a rider's dragon rams what it dives into")
    public static void riderTackles(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 60, 0, -16);
        TestPlayer rider = mount(t, d, "Rammer");
        d.setPosition(d.posX, t.y(2), d.posZ);
        rider.steer(1, 0);
        EntityCow cow = t.spawn(EntityCow::new, 0, 4);
        boolean[] dove = new boolean[1];
        t.always("dives", () -> {
            d.attackCommand(6);
            rider.entity().rotationPitch = 10;
            d.motionZ = Math.max(d.motionZ, 1.2);
            dove[0] |= d.tackle(1) > 0;
            return true;
        });
        t.sequence()
            .waitUntil("the cow is hit", () -> cow.getHealth() < cow.getMaxHealth(), 40)
            .then(() -> t.check(dove[0] && d.combat.act != DragonCombat.Act.BITE, "it bit instead"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "its stew leads a dragon along, other stew doesn't")
    public static void followsStew(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 30, 0, -8);
        d.setTamed(true);
        d.nourish(100);
        TestPlayer cook = t.player("Cook", 0, 1);
        t.check(!d.isBreedingItem(new ItemStack(DragonItems.stew[1])), "likes ice stew");
        cook.entity()
            .setCurrentItemOrArmor(0, new ItemStack(DragonItems.stew[0]));
        t.sequence()
            .waitUntil("it comes", () -> d.getDistanceSqToEntity(cook.entity()) < 25, 120)
            // Stew only works within 10 blocks.
            .then(() -> cook.walkTo(t.x(5), t.z(0)))
            .waitUntil("it follows", () -> d.posX > t.x(1), 140)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a dragon left in the air follows its rider down")
    public static void escorts(TestContext t) {
        EntityIafDragon d = dragon(t, EntityIafDragon.FireDragon::new, 60, 0, -14);
        TestPlayer rider = mount(t, d, "Jumper");
        t.sequence()
            .waitTicks(5)
            .then(() -> {
                rider.entity()
                    .mountEntity(null);
                rider.entity()
                    .setPositionAndUpdate(t.x(0), t.y(0), t.z(12));
            })
            .waitTicks(2)
            .then(() -> t.check(d.orders.mode == PetOrders.FOLLOW, "it has order " + d.orders.mode))
            .waitUntil(
                "it lands by its rider",
                () -> !d.airborne() && d.getDistanceSqToEntity(rider.entity()) < 200,
                260)
            .succeed();
    }

    @GameTest(timeout = CrowdCost.TIMEOUT)
    public static void crowd(TestContext t) {
        t.check(DragonConfig.targetRange == 128, "config");
        CrowdCost.check(t, 100, 4, w -> {
            EntityIafDragon d = new EntityIafDragon.FireDragon(w);
            d.growTo(10, true);
            return d;
        });
    }
}
