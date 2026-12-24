package industries.angelic.mobrewindiceandfire.entity;

import java.util.List;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.gametest.CrowdCost;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.Dragonsteel.Barding;
import industries.angelic.mobrewindiceandfire.MountContainer;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;

/** Equipment, animations and habits of the creatures that are neither dragons nor myrmex. */
public final class CreaturesGameTests {

    private CreaturesGameTests() {}

    static void hold(EntityPlayer p, Item item) {
        p.inventory.setInventorySlotContents(p.inventory.currentItem, item == null ? null : new ItemStack(item));
    }

    private static int lying(TestContext t, EntityPlayer p, Item item) {
        int n = 0;
        for (Object o : t.world()
            .getEntitiesWithinAABB(EntityItem.class, p.boundingBox.expand(8, 4, 8))) {
            ItemStack s = ((EntityItem) o).getEntityItem();
            // One that merged into another is still there for a tick.
            if (!((EntityItem) o).isDead && s.getItem() == item) n += s.stackSize;
        }
        return n;
    }

    @GameTest(description = "the equipment screen takes a saddle, a chest and armor, and bags only with a chest")
    public static void equipmentScreen(TestContext t) {
        EntityPlayer p = t.player("Keeper", 2, 0)
            .entity();
        EntityHippocampus mount = t.spawn(EntityHippocampus::new, 0, 0);
        mount.tame(p);
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) p.inventory.setInventorySlotContents(i, null);
        p.setSneaking(true);
        t.check(mount.interact(p) && p.openContainer instanceof MountContainer, "no screen");
        Container c = p.openContainer;
        p.inventory.setInventorySlotContents(9, new ItemStack(Items.saddle));
        p.inventory.setInventorySlotContents(10, new ItemStack(Items.golden_horse_armor));
        p.inventory.setInventorySlotContents(11, new ItemStack(Items.emerald, 5));
        p.inventory.setInventorySlotContents(12, new ItemStack(Blocks.chest, 3));
        c.transferStackInSlot(p, 20);
        t.check(p.inventory.getStackInSlot(11) != null, "bags without a chest");
        for (int slot = 18; slot < 22; slot++) c.transferStackInSlot(p, slot);
        c.transferStackInSlot(p, 20);
        t.check(mount.saddled() && mount.armor() == 2 && mount.chested(), "gear not worn");
        t.check(p.inventory.getStackInSlot(12).stackSize == 2, "it wears one chest");
        t.check(
            p.inventory.getStackInSlot(11) == null && c.getSlot(3)
                .getHasStack(),
            "the bags should take it");
        c.transferStackInSlot(p, 1);
        t.check(!mount.chested() && lying(t, p, Items.emerald) == 5, "taking the chest off should empty it");
        t.sequence()
            .succeed();
    }

    @GameTest(description = "saddlebags saved with 18 slots lose nothing")
    public static void oldSaddlebags(TestContext t) {
        EntityPlayer p = t.player("Keeper", 2, 0)
            .entity();
        EntityHippogryph old = t.spawn(EntityHippogryph::new, 0, 0);
        old.tame(p);
        NBTTagCompound tag = new NBTTagCompound();
        old.writeEntityToNBT(tag);
        old.setDead();
        NBTTagList pack = new NBTTagList();
        for (int slot = 0; slot < 21; slot++) {
            if (slot == 2 || slot == 5) continue;
            ItemStack s = slot == 0 ? new ItemStack(Items.saddle)
                : slot == 1 ? new ItemStack(Blocks.chest) : new ItemStack(Items.emerald, slot);
            NBTTagCompound e = new NBTTagCompound();
            e.setInteger("Slot", slot);
            s.writeToNBT(e);
            pack.appendTag(e);
        }
        tag.setTag("Pack", pack);
        EntityHippogryph mount = t.spawn(EntityHippogryph::new, 0, 0);
        mount.readEntityFromNBT(tag);
        NBTTagCompound again = new NBTTagCompound();
        mount.writeEntityToNBT(again);
        t.check(
            again.getTagList("Pack", 10)
                .tagCount() == 19,
            "a save before the first tick should keep all");
        t.sequence()
            .waitTicks(2)
            .then(() -> {
                int carried = 0;
                for (int i = 3; i < 18; i++) if (mount.gear()
                    .getStackInSlot(i) != null)
                    carried += mount.gear()
                        .getStackInSlot(i).stackSize;
                int expected = 0;
                for (int i = 3; i < 21; i++) if (i != 5) expected += i;
                t.check(mount.saddled() && mount.chested(), "gear lost");
                t.check(carried + lying(t, p, Items.emerald) == expected, "contents lost");
            })
            .succeed();
    }

    private static String[] JOINTED = { "Hippogryph", "Hippocampus", "Amphithere", "Cockatrice", "CockatriceChick",
        "Pixie", "StymphalianBird", "Troll", "Ghost", "DreadThrall", "DreadGhoul", "DreadBeast", "DreadScuttler",
        "DreadLich", "DreadKnight" };

    @GameTest(description = "every animation of the original's models runs and moves something")
    public static void animations(TestContext t) {
        for (String name : JOINTED) {
            net.minecraft.entity.EntityLiving mob = switch (name) {
                case "Hippogryph" -> t.spawn(EntityHippogryph::new, 0, 0);
                case "Hippocampus" -> t.spawn(EntityHippocampus::new, 0, 0);
                case "Amphithere" -> t.spawn(EntityAmphithere::new, 0, 0);
                case "Pixie" -> t.spawn(EntityPixie::new, 0, 0);
                case "StymphalianBird" -> t.spawn(EntityStymphalianBird::new, 0, 0);
                case "Troll" -> t.spawn(EntityTroll::new, 0, 0);
                case "Ghost" -> t.spawn(EntityGhost::new, 0, 0);
                case "DreadThrall" -> t.spawn(EntityDread.Thrall::new, 0, 0);
                case "DreadGhoul" -> t.spawn(EntityDread.Ghoul::new, 0, 0);
                case "DreadBeast" -> t.spawn(EntityDread.Beast::new, 0, 0);
                case "DreadScuttler" -> t.spawn(EntityDread.Scuttler::new, 0, 0);
                case "DreadLich" -> t.spawn(EntityDreadLich::new, 0, 0);
                case "DreadKnight" -> t.spawn(EntityDread.Knight::new, 0, 0);
                default -> t.spawn(EntityCockatrice::new, 0, 0);
            };
            CreaturePose pose = new CreaturePose(name, 0);
            Actor actor = ((Actor.Host) mob).actor();
            for (Clip clip : Clip.ALL) {
                if (clip == null) break;
                pose.setupAnim(mob, 0, 0, mob.ticksExisted, 0, 0);
                double before = sum(pose), moved = 0;
                actor.play(clip);
                if (actor.idle()) continue;
                for (int i = 0; i < 9; i++) actor.update();
                pose.setupAnim(mob, 0, 0, mob.ticksExisted, 0, 0);
                moved = Math.abs(sum(pose) - before);
                t.check(moved > .01, name + " does not move for clip " + clip.id);
                while (!actor.idle()) actor.update();
            }
            mob.setDead();
        }
        t.sequence()
            .succeed();
    }

    private static double sum(CreaturePose pose) {
        double total = 0;
        for (JointTable.Joint b : pose.boxes.values()) total += Math.abs(b.rotateAngleX) + Math.abs(b.rotateAngleY)
            + Math.abs(b.rotateAngleZ)
            + Math.abs(b.rotationPointY);
        return total;
    }

    @GameTest(description = "a dragon's screen shows and takes its barding")
    public static void dragonScreen(TestContext t) {
        EntityPlayer p = t.player("Keeper", 4, 0)
            .entity();
        EntityIafDragon dragon = t.spawn(EntityIafDragon.FireDragon::new, 0, 0);
        dragon.tame(p);
        Item head = null, tail = null;
        for (Object o : Item.itemRegistry) if (o instanceof Barding b) {
            if (b.slot == 4) head = b;
            if (b.slot == 1) tail = b;
        }
        dragon.setCurrentItemOrArmor(4, new ItemStack(head));
        hold(p, null);
        p.setSneaking(true);
        t.check(dragon.interact(p) && p.openContainer instanceof MountContainer, "no screen");
        Container c = p.openContainer;
        t.check(
            c.getSlot(1)
                .getStack()
                .getItem() == head,
            "head armor not shown");
        p.inventory.setInventorySlotContents(9, new ItemStack(tail));
        c.transferStackInSlot(p, 5);
        t.check(
            dragon.getEquipmentInSlot(1) != null && dragon.getEquipmentInSlot(1)
                .getItem() == tail,
            "tail armor not worn");
        c.transferStackInSlot(p, 1);
        t.check(dragon.getEquipmentInSlot(4) == null && p.inventory.hasItem(head), "head armor stuck");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 400, description = "a pixie moves into a house and comes out as it was")
    public static void pixieHouse(TestContext t) {
        EntityPlayer p = t.player("Keeper", 14, 0)
            .entity();
        t.setBlock(4, 0, 0, PixieHomes.house);
        int x = (int) Math.floor(t.x(4)), y = (int) t.y(0), z = (int) Math.floor(t.z(0));
        PixieHomes.Home home = (PixieHomes.Home) t.world()
            .getTileEntity(x, y, z);
        home.look = 3;
        EntityPixie pixie = t.spawn(EntityPixie::new, 0, 0);
        pixie.setVariant(2);
        pixie.tame(p);
        t.check(!pixie.attackEntityFrom(DamageSource.causePlayerDamage(p), 4), "its owner can't hurt it");
        // One who isn't around, or it would stay with them.
        String owner = "00000000-0000-0000-0000-000000000007";
        pixie.func_152115_b(owner);
        pixie.setCurrentItemOrArmor(0, new ItemStack(Items.gold_ingot, 7));
        t.sequence()
            .waitUntil("it moves in", () -> pixie.isDead && !home.vacant(), 300)
            .then(() -> {
                NBTTagCompound tag = new NBTTagCompound();
                home.writeToNBT(tag);
                home.readFromNBT(tag);
                t.world()
                    .setBlockToAir(x, y, z);
                List<?> out = t.world()
                    .getEntitiesWithinAABB(EntityPixie.class, p.boundingBox.expand(24, 8, 24));
                t.check(out.size() == 1, "one pixie should come out, not " + out.size());
                EntityPixie freed = (EntityPixie) out.get(0);
                t.check(
                    freed.variant() == 2 && freed.isTamed() && owner.equals(freed.func_152113_b()),
                    "it should be the same one");
                t.check(freed.getHeldItem() != null && freed.getHeldItem().stackSize == 7, "its loot is gone");
                boolean dropped = false;
                for (Object o : t.world()
                    .getEntitiesWithinAABB(EntityItem.class, freed.boundingBox.expand(3, 3, 3))) {
                    ItemStack s = ((EntityItem) o).getEntityItem();
                    dropped |= s.getItem() == Item.getItemFromBlock(PixieHomes.house) && s.getItemDamage() == 3;
                }
                t.check(dropped, "the house should drop as what it was");
            })
            .succeed();
    }

    @GameTest(description = "a hopper takes the dust out of a pixie jar")
    public static void pixieJarHopper(TestContext t) {
        t.setBlock(0, 0, 0, Blocks.hopper);
        int x = (int) Math.floor(t.x(0)), y = (int) t.y(0), z = (int) Math.floor(t.z(0));
        t.world()
            .setBlock(x, y + 1, z, PixieHomes.jar, 8 | 3, 3);
        t.sequence()
            .waitUntil(
                "the dust arrives",
                () -> ((IInventory) t.world()
                    .getTileEntity(x, y, z)).getStackInSlot(0) != null,
                40)
            .then(
                () -> t.check(
                    t.world()
                        .getBlockMetadata(x, y + 1, z) == 3,
                    "the pixie stays"))
            .succeed();
    }

    @GameTest(description = "a thrown hippogryph egg hatches a chick of its coat, tamed to who threw it")
    public static void hippogryphEgg(TestContext t) {
        EntityPlayer p = t.player("Keeper", 0, 0)
            .entity();
        ItemStack egg = industries.angelic.mobrewindiceandfire.GryphEgg.make(4);
        p.rotationPitch = 60;
        egg = egg.useItemRightClick(t.world(), p);
        t.check(egg.stackSize == 0, "the egg should be gone");
        t.sequence()
            .waitTicks(30)
            .then(() -> {
                List<?> young = t.world()
                    .getEntitiesWithinAABB(EntityHippogryph.class, p.boundingBox.expand(8, 6, 8));
                t.check(young.size() == 1, "hatched " + young.size());
                EntityHippogryph chick = (EntityHippogryph) young.get(0);
                t.check(chick.isChild() && chick.variant() == 4 && chick.owns(p), "wrong chick");
            })
            .succeed();
    }

    @GameTest(description = "pets eat what heals them from the ground, and don't fight each other")
    public static void petHabits(TestContext t) {
        EntityPlayer p = t.player("Keeper", 0, 6)
            .entity();
        EntityCockatrice cock = t.spawn(EntityCockatrice::new, 0, 0);
        EntityHippogryph gryph = t.spawn(EntityHippogryph::new, 6, 0);
        cock.tame(p);
        gryph.tame(p);
        gryph.stay(true);
        cock.setHealth(20);
        t.check(cock.isOnSameTeam(gryph), "pets of one owner should be allies");
        t.check(!cock.attackEntityFrom(DamageSource.inWall, 1), "it shouldn't choke in walls");
        t.world()
            .spawnEntityInWorld(
                new EntityItem(t.world(), cock.posX + 4, cock.posY + .5, cock.posZ, new ItemStack(Items.rotten_flesh)));
        t.sequence()
            .waitUntil("it should have eaten", () -> cock.getHealth() >= 28)
            .succeed();
    }

    @GameTest(description = "a dragon flute brings down a flying mount", timeout = 200)
    public static void fluteLandsMounts(TestContext t) {
        EntityPlayer p = t.player("Keeper", 0, 6)
            .entity();
        EntityHippogryph gryph = t.spawn(EntityHippogryph::new, 0, 0);
        EntityAmphithere snake = t.spawn(EntityAmphithere::new, 6, 0);
        for (Mount m : new Mount[] { gryph, snake }) {
            m.tame(p);
            m.setPosition(m.posX, m.posY + 6, m.posZ);
            m.fly(true);
            t.check(m.airborne(), "it should fly");
        }
        Mount.call(t.world(), p, 64);
        t.sequence()
            .waitUntil(
                "both should have landed",
                () -> !gryph.airborne() && !snake.airborne() && gryph.onGround && snake.onGround)
            .succeed();
    }

    @GameTest(description = "a ridden hippocampus drags itself over land")
    public static void hippocampusCrawls(TestContext t) {
        EntityPlayer p = t.player("Keeper", 0, 2)
            .entity();
        EntityHippocampus mount = t.spawn(EntityHippocampus::new, 0, 0);
        mount.tame(p);
        mount.gear()
            .setInventorySlotContents(MountGear.SADDLE, new ItemStack(Items.saddle));
        p.mountEntity(mount);
        double x = mount.posX, z = mount.posZ;
        t.always("riding", () -> {
            p.moveForward = 1;
            return true;
        });
        t.sequence()
            .waitTicks(60)
            .then(() -> {
                double way = Math.hypot(mount.posX - x, mount.posZ - z);
                t.check(way > .5 && way < 6, "it went " + way);
            })
            .succeed();
    }

    @GameTest(description = "a flock of 4 to 7 birds comes with new land, and coats follow the biome")
    public static void wildlife(TestContext t) {
        EntityStymphalianBird here = t.spawn(EntityStymphalianBird::new, 0, 0);
        java.util.Random rand = new java.util.Random(7);
        industries.angelic.mobrewindiceandfire.block.Wildlife.flock(
            t.world(),
            rand,
            net.minecraft.util.MathHelper.floor_double(here.posX),
            net.minecraft.util.MathHelper.floor_double(here.posZ));
        int birds = t.world()
            .getEntitiesWithinAABB(EntityStymphalianBird.class, here.boundingBox.expand(12, 12, 12))
            .size() - 1;
        t.check(birds >= 4 && birds <= 7, "birds " + birds);
        t.check(!here.canDespawn(), "a flock should stay");
        t.check(
            EntityHippogryph.coat(net.minecraft.world.biome.BiomeGenBase.mesa, rand) == 0,
            "badlands should have black ones");
        t.check(
            EntityHippogryph.coat(net.minecraft.world.biome.BiomeGenBase.iceMountains, rand) == 6,
            "icy peaks should have white ones");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 500, description = "birds follow the leader of their flock and share its target")
    public static void birdFlock(TestContext t) {
        EntityStymphalianBird leader = t.spawn(EntityStymphalianBird::new, 0, -12);
        EntityStymphalianBird mate = t.spawn(EntityStymphalianBird::new, 0, 12);
        net.minecraft.entity.monster.EntityZombie prey = new net.minecraft.entity.monster.EntityZombie(t.world());
        t.always("staying down", () -> {
            if (leader.getAttackTarget() == null) leader.setFlying(false);
            return true;
        });
        t.sequence()
            .waitUntil("it joins the flock", () -> mate.leader() == leader, 120)
            .waitUntil("it flies to the leader", () -> mate.getDistanceSqToEntity(leader) < 100, 200)
            .waitUntil("it lands", () -> !mate.isFlying() && mate.onGround, 100)
            .then(() -> {
                prey.setPosition(leader.posX, leader.posY, leader.posZ - 5);
                leader.setAttackTarget(prey);
                t.check(mate.getAttackTarget() == prey, "it should share the target");
            })
            .succeed();
    }

    @GameTest(timeout = 500, description = "a stranded sea serpent throws itself back into water, clearing plants")
    public static void serpentBeached(TestContext t) {
        int x = net.minecraft.util.MathHelper.floor_double(t.x(0)),
            y = net.minecraft.util.MathHelper.floor_double(t.y(0)),
            z = net.minecraft.util.MathHelper.floor_double(t.z(0));
        t.always("griefing", () -> {
            t.world()
                .getGameRules()
                .setOrCreateGameRule("mobGriefing", "true");
            return true;
        });
        for (int i = 6; i < 14; i++) for (int j = -6; j <= 6; j++) for (int k = 1; k <= 3; k++) t.world()
            .setBlock(x + i, y - k, z + j, Blocks.water);
        t.world()
            .setBlock(x + 2, y, z, Blocks.leaves);
        EntitySeaSerpent serpent = t.spawn(EntitySeaSerpent::new, 0, 0);
        t.sequence()
            .waitUntil(
                "it should clear the leaves",
                () -> t.world()
                    .isAirBlock(x + 2, y, z),
                20)
            .waitUntil("it should reach the water", serpent::isInWater, 400)
            .succeed();
    }

    @GameTest(timeout = 600, description = "a tame hippogryph set to roam hunts livestock, but not other pets")
    public static void tameHunts(TestContext t) {
        EntityPlayer p = t.player("Keeper", 6, 0)
            .entity();
        EntityHippogryph gryph = t.spawn(EntityHippogryph::new, 0, 0);
        gryph.tame(p);
        EntitySheep sheep = t.spawn(EntitySheep::new, 0, 6);
        EntityWolf pet = t.spawn(EntityWolf::new, 0, 3);
        pet.setTamed(true);
        pet.setHealth(20);
        t.always("no pet is hunted", () -> gryph.getAttackTarget() != pet);
        t.sequence()
            .waitUntil("it should hurt the sheep", () -> sheep.getHealth() < sheep.getMaxHealth(), 580)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a hippogryph follows chicken in hand, and mends in time")
    public static void lureAndMend(TestContext t) {
        EntityPlayer p = t.player("Keeper", 0, 8)
            .entity();
        hold(p, Items.chicken);
        EntityHippogryph gryph = t.spawn(EntityHippogryph::new, 0, 0);
        t.sequence()
            .waitUntil("it should come", () -> gryph.getDistanceSqToEntity(p) < 12, 200)
            .then(() -> {
                gryph.setHealth(10);
                for (int i = 0; i < 9000; i++) gryph.mend();
                t.check(gryph.getHealth() > 13 && gryph.getHealth() < 25, "it mended to " + gryph.getHealth());
            })
            .succeed();
    }

    @GameTest(timeout = 800, description = "a hippocampus on land crawls about by itself")
    public static void hippocampusStrolls(TestContext t) {
        EntityHippocampus mount = t.spawn(EntityHippocampus::new, 0, 0);
        double x = mount.posX, z = mount.posZ;
        t.sequence()
            .waitUntil("it should crawl off", () -> Math.hypot(mount.posX - x, mount.posZ - z) > 1.5, 780)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a cockatrice walks into the view of a player who looks away")
    public static void cockatriceFacesUp(TestContext t) {
        BeastGameTests.night(t);
        TestPlayer prey = t.player("Prey", 0, 10)
            .undying();
        EntityPlayer p = prey.entity();
        p.rotationYaw = p.rotationYawHead = 0;
        EntityCockatrice cock = t.spawn(EntityCockatrice::new, 0, 0);
        t.always("it hunts", () -> {
            if (cock.getAttackTarget() == null) cock.setAttackTarget(p);
            return true;
        });
        t.sequence()
            .waitUntil("it should come before the player's eyes", () -> cock.posZ > p.posZ + 2, 380)
            .succeed();
    }

    @GameTest(timeout = 500, description = "a flying amphithere circles over the owner it follows")
    public static void amphithereCircles(TestContext t) {
        EntityPlayer p = t.player("Keeper", 0, 0)
            .entity();
        EntityAmphithere bird = t.spawn(EntityAmphithere::new, 3, 0);
        bird.tame(p);
        p.setSneaking(true);
        bird.interact(p);
        bird.interact(p);
        bird.setPosition(p.posX + 5, p.posY + 7, p.posZ);
        bird.fly(true);
        int[] sides = new int[4];
        t.sequence()
            .waitTicks(60)
            .waitUntil("it should pass over every side", () -> {
                double dx = bird.posX - p.posX, dz = bird.posZ - p.posZ;
                t.check(bird.airborne() && dx * dx + dz * dz < 144, "it left at " + dx + " " + dz);
                sides[(dx > 0 ? 1 : 0) + (dz > 0 ? 2 : 0)]++;
                return sides[0] > 5 && sides[1] > 5 && sides[2] > 5 && sides[3] > 5;
            }, 400)
            .succeed();
    }

    @GameTest(timeout = 100, description = "a hurt sea serpent calls the others against its attacker")
    public static void serpentAlarm(TestContext t) {
        EntitySeaSerpent hurt = t.spawn(EntitySeaSerpent::new, 0, 0), mate = t.spawn(EntitySeaSerpent::new, 0, 12);
        EntityZombie foe = t.spawnVanilla(EntityZombie::new, 6, 0);
        hurt.attackEntityFrom(DamageSource.causeMobDamage(foe), 1);
        t.check(mate.getAITarget() == foe, "the other should hear");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 300, description = "a severed hydra head grows back as two, and a burnt stump closes")
    public static void hydraHeads(TestContext t) {
        EntityHydra hydra = t.spawn(EntityHydra::new, 0, 0), burnt = t.spawn(EntityHydra::new, 14, 0);
        int before = hydra.heads(), other = burnt.heads();
        t.always("burning", () -> {
            burnt.setFire(2);
            burnt.setHealth(burnt.getMaxHealth());
            return true;
        });
        t.sequence()
            .waitTicks(3)
            .then(() -> {
                for (EntityHydra h : new EntityHydra[] { hydra, burnt }) {
                    h.hurtResistantTime = 0;
                    h.attackEntityFromPart(h.getParts()[0], DamageSource.generic, 60);
                    t.check(h.stump() == 0, "the head should be off");
                    t.check(h.getTalkInterval() > 0 && h.isEntityAlive(), "it should live on");
                }
            })
            .waitUntil("the heads should change", () -> hydra.stump() == -1 && burnt.stump() == -1, 140)
            .then(() -> {
                t.check(hydra.heads() == before + 1, "it grew to " + hydra.heads());
                t.check(burnt.heads() == other - 1, "the burnt one has " + burnt.heads());
            })
            .succeed();
    }

    @GameTest(timeout = 60, description = "behaviours switched off stay off")
    public static void switches(TestContext t) {
        CreatureConfig.stone = CreatureConfig.alarm = CreatureConfig.dustHoppers = false;
        t.onEnd(() -> CreatureConfig.stone = CreatureConfig.alarm = CreatureConfig.dustHoppers = true);
        EntitySeaSerpent hurt = t.spawn(EntitySeaSerpent::new, 0, 0), mate = t.spawn(EntitySeaSerpent::new, 0, 12);
        EntityZombie foe = t.spawnVanilla(EntityZombie::new, 6, 0);
        hurt.attackEntityFrom(DamageSource.causeMobDamage(foe), 1);
        t.check(mate.getAITarget() == null, "no alarm");
        long time = t.world()
            .getWorldTime();
        t.world()
            .setWorldTime(6000);
        t.onEnd(
            () -> t.world()
                .setWorldTime(time));
        EntityTroll troll = t.spawn(EntityTroll::new, 12, 0);
        t.sequence()
            .waitTicks(30)
            .then(() -> t.check(troll.isEntityAlive(), "it turned to stone"))
            .succeed();
    }

    @GameTest(timeout = CrowdCost.TIMEOUT)
    public static void thrallCrowd(TestContext t) {
        CrowdCost.check(t, 100, 4, EntityDread.Thrall::new);
    }

    @GameTest(timeout = CrowdCost.TIMEOUT)
    public static void knightCrowd(TestContext t) {
        CrowdCost.check(t, 100, 4, EntityDread.Knight::new);
    }

    @GameTest(timeout = 200, description = "the Dread notice prey from afar")
    public static void dreadRange(TestContext t) {
        BeastGameTests.awake(t);
        EntityDread knight = t.spawn(EntityDread.Knight::new, 0, -22);
        EntityCow cow = t.spawn(EntityCow::new, 0, 22);
        t.check(
            knight.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.followRange)
                .getAttributeValue() == industries.angelic.mobrewindiceandfire.Config.dreadRange,
            "range");
        t.sequence()
            .waitUntil("it goes for the cow", () -> knight.getAttackTarget() == cow, 180)
            .succeed();
    }
}
