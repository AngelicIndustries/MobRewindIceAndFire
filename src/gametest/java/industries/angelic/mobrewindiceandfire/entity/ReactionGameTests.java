package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.mobrewindiceandfire.Reactions;

/** What villagers, livestock, riders and robbed dragons do about these creatures. */
public final class ReactionGameTests {

    private ReactionGameTests() {}

    @GameTest(timeout = 300, description = "a cow runs from a wild dragon")
    public static void cowFleesDragon(TestContext t) {
        BeastGameTests.awake(t);
        EntityIafDragon dragon = t.spawn(EntityIafDragon.FireDragon::new, 0, 0);
        dragon.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0);
        EntityCow cow = t.spawn(EntityCow::new, 0, 5);
        t.sequence()
            .waitUntil("the cow gets away", () -> cow.getDistanceToEntity(dragon) > 9, 280)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a villager runs from a troll")
    public static void villagerFleesTroll(TestContext t) {
        BeastGameTests.night(t);
        BeastGameTests.awake(t);
        EntityVillager villager = t.spawn(EntityVillager::new, 0, 5);
        EntityTroll troll = t.spawn(EntityTroll::new, 0, 0);
        troll.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0);
        t.sequence()
            .waitUntil("the villager gets away", () -> villager.getDistanceToEntity(troll) > 8, 280)
            .succeed();
    }

    @GameTest(timeout = 60, description = "opening a dragon's chest wakes and angers it, and leaves a pet alone")
    public static void robbedDragon(TestContext t) {
        BeastGameTests.awake(t);
        EntityIafDragon wild = t.spawn(EntityIafDragon.FireDragon::new, 0, 0);
        EntityIafDragon pet = t.spawn(EntityIafDragon.IceDragon::new, 0, 12);
        wild.nest(new java.util.Random(1), true);
        TestPlayer thief = t.player("Thief", 9, 0)
            .undying();
        pet.tame(thief.entity());
        t.check(wild.asleep(), "a dragon in its den should sleep");
        Reactions.rob(t.world(), thief.entity());
        t.check(!wild.asleep() && wild.getAttackTarget() == thief.entity(), "it should wake and go for the thief");
        t.check(pet.getAttackTarget() == null, "a pet should not mind");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 100, description = "arrows pass through a ghost, a sword doesn't")
    public static void ghostProjectiles(TestContext t) {
        BeastGameTests.night(t);
        BeastGameTests.awake(t);
        EntityGhost ghost = t.spawn(EntityGhost::new, 0, 0);
        EntityArrow arrow = new EntityArrow(t.world(), t.x(0), t.y(1), t.z(-3));
        arrow.setThrowableHeading(0, 0, 1, 1.5F, 0);
        t.world()
            .spawnEntityInWorld(arrow);
        t.sequence()
            .waitUntil("the arrow comes out behind it", () -> arrow.posZ > ghost.posZ + 1.5, 40)
            .then(() -> {
                t.check(ghost.getHealth() == ghost.getMaxHealth(), "the arrow should not hurt it");
                t.check(ghost.attackEntityFrom(DamageSource.generic, 2), "other damage should");
            })
            .succeed();
    }

    @GameTest(timeout = 60, description = "leaving a flying mount in the air breaks one fall")
    public static void softLanding(TestContext t) {
        BeastGameTests.awake(t);
        TestPlayer rider = t.player("Rider", 0, 0);
        EntityPlayerMP p = rider.entity();
        Reactions.riding(p, true);
        t.check(net.minecraftforge.common.ForgeHooks.onLivingFall(p, 30) == 0, "the first fall should not hurt");
        t.check(net.minecraftforge.common.ForgeHooks.onLivingFall(p, 10) == 10, "the next one should");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 100, description = "a ridden hippogryph strikes what its rider faces")
    public static void riderStrikes(TestContext t) {
        BeastGameTests.awake(t);
        EntityHippogryph mount = t.spawn(EntityHippogryph::new, 0, 0);
        EntityPig pig = t.spawn(EntityPig::new, 0, 2.5);
        TestPlayer rider = t.player("Rider", 2, 0);
        EntityPlayer p = rider.entity();
        mount.tame(p);
        p.inventory.setInventorySlotContents(p.inventory.currentItem, new ItemStack(Items.saddle));
        mount.interact(p);
        p.inventory.setInventorySlotContents(p.inventory.currentItem, null);
        rider.ride(mount);
        t.sequence()
            .waitTicks(5)
            .then(() -> {
                rider.lookAt(pig);
                mount.attackCommand(2);
            })
            .waitUntil("the pig is hurt", () -> pig.getHealth() < pig.getMaxHealth(), 40)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a troll smashes the wall between it and a player it can't reach")
    public static void trollSmashes(TestContext t) {
        BeastGameTests.night(t);
        BeastGameTests.awake(t);
        net.minecraft.world.GameRules rules = t.world()
            .getGameRules();
        String griefing = rules.getGameRuleStringValue("mobGriefing");
        rules.setOrCreateGameRule("mobGriefing", "true");
        t.onEnd(() -> rules.setOrCreateGameRule("mobGriefing", griefing));
        // A closed cell of planks around the player.
        for (int x = -1; x <= 1; x++) for (int z = 3; z <= 5; z++)
            for (int y = 0; y <= 2; y++) if (x != 0 || z != 4 || y == 2) t.setBlock(x, y, z, Blocks.planks);
        TestPlayer prey = t.player("Walled", 0, 4)
            .undying();
        EntityTroll troll = t.spawn(EntityTroll::new, 0, 0);
        troll.setAttackTarget(prey.entity());
        BeastGameTests.steady(t, troll);
        t.always("it keeps its target", () -> {
            // Other tests put the rule back as they end.
            rules.setOrCreateGameRule("mobGriefing", "true");
            troll.setAttackTarget(prey.entity());
            return true;
        });
        t.sequence()
            .waitUntil("planks break", () -> {
                for (int x = -1; x <= 1; x++) for (int z = 3; z <= 5; z++)
                    for (int y = 0; y <= 2; y++) if ((x != 0 || z != 4 || y == 2) && t.world()
                        .isAirBlock((int) Math.floor(t.x(x)), (int) Math.floor(t.y(y)), (int) Math.floor(t.z(z))))
                        return true;
                return false;
            }, 380)
            .succeed();
    }

    @GameTest(timeout = 60, description = "an amphithere defends a villager, and catches up with an owner far away")
    public static void amphithereReactions(TestContext t) {
        BeastGameTests.awake(t);
        EntityAmphithere guard = t.spawn(EntityAmphithere::new, 0, 0);
        EntityVillager villager = t.spawn(EntityVillager::new, 6, 0);
        EntityPig rogue = t.spawn(EntityPig::new, 8, 0);
        villager.attackEntityFrom(DamageSource.causeMobDamage(rogue), 1);
        t.check(guard.getAttackTarget() == rogue, "it should turn on the attacker");
        PetOrders orders = new PetOrders(guard, false);
        TestPlayer owner = t.player("Owner", 0, 28);
        t.check(orders.rejoin(owner.entity()), "it should find room by its owner");
        t.check(guard.getDistanceToEntity(owner.entity()) < 5, "and be there");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "old bones in the wild show as a skeleton with something left to take")
    public static void skeletons(TestContext t) {
        BeastGameTests.awake(t);
        java.util.Random r = new java.util.Random(3);
        for (int i = 0; i < 20; i++) t.check(
            EntityDragonRemains.bones(t.world(), r, EntityIafDragon.Element.values()[i % 3], t.x(0), t.y(0), t.z(0)),
            "it should spawn");
        for (Object o : t.world()
            .getEntitiesWithinAABB(
                EntityDragonRemains.class,
                net.minecraft.util.AxisAlignedBB.getBoundingBox(t.x(-3), t.y(-1), t.z(-3), t.x(3), t.y(4), t.z(3)))) {
            EntityDragonRemains body = (EntityDragonRemains) o;
            t.check(body.skeleton() && body.taken() < body.days() / 5, "age " + body.days() + " taken " + body.taken());
            body.setDead();
        }
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "a dragon's rider sits at the base of its neck, wherever it faces")
    public static void neckSeat(TestContext t) {
        BeastGameTests.awake(t);
        EntityIafDragon dragon = t.spawn(EntityIafDragon.FireDragon::new, 0, 0);
        TestPlayer rider = t.player("Rider", 3, 0);
        EntityPlayerMP p = rider.entity();
        dragon.tame(p);
        // Ages in days, and the original's distances for them.
        double[][] seats = { { 50, 1.5 }, { 75, 2.9 }, { 100, 5.2 }, { 125, 8.8 } };
        for (double[] seat : seats) {
            dragon.growTo((int) seat[0], true);
            rider.ride(dragon);
            for (int yaw = 0; yaw < 360; yaw += 90) {
                dragon.rotationYaw = dragon.renderYawOffset = yaw;
                dragon.updateRiderPosition();
                double ahead = -Math.sin(Math.toRadians(yaw)) * (p.posX - dragon.posX)
                    + Math.cos(Math.toRadians(yaw)) * (p.posZ - dragon.posZ);
                t.check(
                    Math.abs(ahead - seat[1]) < .2
                        && Math.abs(Math.hypot(p.posX - dragon.posX, p.posZ - dragon.posZ) - ahead) < .01,
                    "at " + seat[0] + " days and yaw " + yaw + " it sits " + ahead + " ahead");
            }
        }
        t.sequence()
            .succeed();
    }
}
