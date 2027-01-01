package industries.angelic.mobrewindiceandfire.gametest;

import java.io.IOException;
import java.io.InputStream;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.GameTests;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.MountContainer;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;
import industries.angelic.mobrewindiceandfire.block.PixieVillage;
import industries.angelic.mobrewindiceandfire.entity.BeastGameTests;
import industries.angelic.mobrewindiceandfire.entity.CreaturesGameTests;
import industries.angelic.mobrewindiceandfire.entity.DragonFlightGameTests;
import industries.angelic.mobrewindiceandfire.entity.DragonsGameTests;
import industries.angelic.mobrewindiceandfire.entity.EntityHippocampus;
import industries.angelic.mobrewindiceandfire.entity.EntityHippogryph;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;
import industries.angelic.mobrewindiceandfire.entity.FlyerGameTests;
import industries.angelic.mobrewindiceandfire.entity.Mount;
import industries.angelic.mobrewindiceandfire.entity.ReactionGameTests;
import industries.angelic.mobrewindiceandfire.entity.StructuresGameTests;

@Mod(
    modid = "mr_iaf_tests",
    name = "Ice and Fire game tests",
    version = "1",
    dependencies = "required-after:mobrewindiceandfire")
public final class IafGameTests {

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        GameTests.register(IafGameTests.class);
        GameTests.register(DragonFlightGameTests.class);
        GameTests.register(DragonsGameTests.class);
        if (Loader.isModLoaded("modtweaker2"))
            GameTests.register(industries.angelic.mobrewindiceandfire.entity.DragonForgeGameTests.class);
        GameTests.register(BeastGameTests.class);
        GameTests.register(ReactionGameTests.class);
        GameTests.register(StructuresGameTests.class);
        GameTests.register(industries.angelic.mobrewindiceandfire.entity.MaterialsGameTests.class);
        GameTests.register(industries.angelic.mobrewindiceandfire.entity.GearGameTests.class);
        GameTests.register(CreaturesGameTests.class);
        GameTests.register(industries.angelic.mobrewindiceandfire.entity.MyrmexGameTests.class);
        if (Loader.isModLoaded("nimble-spiders"))
            GameTests.register(industries.angelic.mobrewindiceandfire.entity.ClimberGameTests.class);
        GameTests.register(FlyerGameTests.class);
        GameTests.register(industries.angelic.mobrewindiceandfire.entity.EventGameTests.class);
    }

    private static void hold(EntityPlayer p, Item item) {
        p.inventory.setInventorySlotContents(p.inventory.currentItem, item == null ? null : new ItemStack(item));
    }

    @GameTest
    public static void resources(TestContext t) throws IOException {
        t.check(!Loader.isModLoaded("iceandfire"), "modern mod loaded");
        for (String name : new String[] { "Pixie", "PixieHouse", "Hippocampus", "Hippogryph" }) {
            try (InputStream stream = DepEnsurerAPI.open(
                CommonProxy.ID,
                "dragons",
                "com/github/alexthe666/iceandfire/client/model/Model" + name + ".class")) {
                t.check(stream != null && stream.read() == 202, "missing " + name);
            }
        }
        for (String name : new String[] { "pixie", "hippocampus", "hippogryph" }) {
            t.check(GameRegistry.findItem(CommonProxy.ID, "spawn_egg_" + name) != null, "missing egg");
            t.check(EntityList.createEntityByName(CommonProxy.ID + "." + name, t.world()) != null, "missing entity");
        }
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void cake(TestContext t) {
        EntityPlayer p = t.player("Baker", 3, 0)
            .entity();
        EntityPixie f = t.spawn(EntityPixie::new, 0, 0);
        f.setVariant(2);
        EntityItem cake = new EntityItem(t.world(), f.posX, f.posY, f.posZ, new ItemStack(Items.cake));
        cake.func_145799_b(p.getCommandSenderName());
        t.world()
            .spawnEntityInWorld(cake);
        t.sequence()
            .waitUntil("cake tames", () -> f.owns(p), 40)
            .then(() -> {
                t.check(cake.isDead && f.isSitting(), "cake or command");
                f.setHealth(3);
                hold(p, Items.sugar);
                f.interact(p);
                t.check(f.getHealth() == 8, "sugar");
            })
            .waitTicks(85)
            .then(() -> t.check(p.isPotionActive(Potion.moveSpeed), "missing gift"))
            .succeed();
    }

    @GameTest
    public static void thief(TestContext t) {
        EntityPlayer p = t.player("Traveller", 1, 0)
            .entity();
        EntityPixie f = t.spawn(EntityPixie::new, 0, 0);
        hold(p, Items.apple);
        p.inventory.setInventorySlotContents(10, new ItemStack(Items.diamond_sword));
        p.inventory.setInventorySlotContents(11, new ItemStack(Items.gold_ingot, 4));
        t.sequence()
            .waitUntil("stole", () -> f.getHeldItem() != null, 30)
            .then(() -> {
                t.check(
                    p.getHeldItem()
                        .getItem() == Items.apple && p.inventory.getStackInSlot(10) != null
                        && p.inventory.getStackInSlot(11) == null,
                    "wrong slot");
                t.check(f.getHeldItem().stackSize == 4, "split stack");
                hold(p, Item.getItemFromBlock(PixieHomes.jar));
                f.interact(p);
                t.check(f.isDead && f.getHeldItem() == null, "capture did not release loot");
            })
            .succeed();
    }

    private static void checkSeat(TestContext t, Mount mount, EntityPlayer player, double height) {
        t.check(mount.canBeSteered(), "owner cannot steer mount");
        mount.updateRiderPosition();
        t.check(Math.abs(player.boundingBox.minY - mount.posY - height) < .001, "incorrect rider height");
    }

    @GameTest
    public static void takeoff(TestContext t) {
        TestPlayer owner = t.player("Pilot", 0, 2);
        EntityHippogryph h = t.spawn(EntityHippogryph::new, 0, 0);
        EntityPlayer p = owner.entity();
        EntityItem offering = new EntityItem(t.world(), h.posX, h.posY, h.posZ, new ItemStack(Items.chicken, 8));
        offering.func_145799_b(p.getCommandSenderName());
        offering.delayBeforeCanPickup = 200;
        t.world()
            .spawnEntityInWorld(offering);
        t.sequence()
            .waitUntil("tamed after eight offerings", () -> h.owns(p), 120)
            .then(() -> {
                t.check(h.isSitting(), "wild after taming");
                hold(p, Items.saddle);
                h.interact(p);
                t.check(h.saddled(), "saddle missing");
                h.interact(p);
                owner.steer(1, 0);
                h.verticalCommand(1);
            })
            .waitTicks(8)
            .then(() -> {
                t.check(p.ridingEntity == h && h.airborne() && h.posY > t.y(1), "did not take off");
                checkSeat(t, h, p, 1.05);
                h.verticalCommand(-1);
            })
            .waitUntil("land", () -> h.onGround, 30)
            .succeed();
    }

    @GameTest
    public static void handFeed(TestContext t) {
        EntityPlayer player = t.player("Handler", 0, 2)
            .entity();
        EntityHippogryph gryph = t.spawn(EntityHippogryph::new, 0, 0);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, new ItemStack(Items.chicken, 10));
        int bites = 0;
        while (!gryph.isTamed() && bites < 8) {
            t.check(player.interactWith(gryph), "chicken fell through to player use");
            bites++;
            t.check(player.getHeldItem().stackSize == 10 - bites, "incorrect feeding count");
        }
        t.check(bites >= 4 && gryph.owns(player) && gryph.isSitting(), "hand feeding failed");
        t.check(player.interactWith(gryph) && player.getHeldItem().stackSize == 10 - bites, "ate after taming");
        hold(player, Items.saddle);
        t.check(player.interactWith(gryph) && gryph.saddled() && player.getHeldItem() == null, "saddle rejected");
        t.check(player.interactWith(gryph) && player.ridingEntity == gryph, "unable to mount after taming");
        EntityHippocampus horse = t.spawn(EntityHippocampus::new, 3, 0);
        player.mountEntity(null);
        hold(player, Items.fish);
        t.check(player.interactWith(horse) && player.getHeldItem() == null, "wild mount rejected fish");
        if (!horse.isTamed()) horse.tame(player);
        hold(player, Items.fish);
        t.check(player.interactWith(horse) && player.getHeldItem() != null, "wasted fish on healthy mount");
        horse.setHealth(20);
        t.check(player.interactWith(horse) && horse.getHealth() == 25 && player.getHeldItem() == null, "fish healing");
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void gear(TestContext t) {
        EntityHippocampus animal = t.spawn(EntityHippocampus::new, 0, 0);
        EntityPlayer p = t.player("Keeper", 2, 0)
            .entity();
        EntityPlayer guest = t.player("Visitor", -2, 0)
            .entity();
        hold(p, Items.saddle);
        t.check(!p.interactWith(animal) && !animal.saddled() && p.getHeldItem() != null, "wild mount took saddle");
        animal.tame(p);
        hold(guest, Items.saddle);
        t.check(!guest.interactWith(animal) && !animal.saddled(), "visitor equipped saddle");
        hold(guest, null);
        animal.setGrowingAge(-200);
        t.check(!p.interactWith(animal) && !animal.saddled(), "foal took saddle");
        animal.setGrowingAge(0);
        animal.setVariant(5);
        for (Item i : new Item[] { Items.saddle, Items.diamond_horse_armor, Item.getItemFromBlock(Blocks.chest) }) {
            hold(p, i);
            t.check(animal.interact(p) && p.getHeldItem() == null, "equip");
        }
        t.check(!animal.canBeSteered(), "unoccupied saddle accepts steering");
        t.check(!animal.interact(guest) && guest.ridingEntity == null, "other player rode mount");
        NBTTagCompound tag = new NBTTagCompound();
        animal.writeEntityToNBT(tag);
        EntityHippocampus restored = new EntityHippocampus(t.world());
        restored.readEntityFromNBT(tag);
        t.check(
            restored.owns(p) && restored.variant() == 5
                && restored.armor() == 3
                && restored.saddled()
                && restored.chested(),
            "gear lost on reload");
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void swim(TestContext t) {
        t.fill(-6, 0, -6, 6, 4, 6, Blocks.water);
        EntityHippocampus h = t.spawnAt(EntityHippocampus::new, 0, 4.7, 0, false);
        t.check(
            h.isCreatureType(EnumCreatureType.waterCreature, true)
                && !h.isCreatureType(EnumCreatureType.creature, true),
            "spawn cap");
        TestPlayer owner = t.player("Diver", 7, 0);
        EntityPlayer p = owner.entity();
        t.sequence()
            .waitUntil("submerge from surface", () -> h.posY < t.y(3.95), 40)
            .then(() -> {
                h.tame(p);
                hold(p, Items.saddle);
                h.interact(p);
                h.interact(p);
                owner.steer(.3F, 0);
                h.verticalCommand(-1);
            })
            .waitTicks(24)
            .then(() -> {
                t.check(p.ridingEntity == h && p.isPotionActive(Potion.waterBreathing), "rider lost or drowning");
                t.check(h.posY < t.y(3.7), "failed to dive");
                checkSeat(t, h, p, .6);
            })
            .succeed();
    }

    @GameTest
    public static void surface(TestContext t) {
        t.fill(-6, 0, -6, 6, 4, 6, Blocks.water);
        EntityHippocampus h = t.spawnAt(EntityHippocampus::new, 0, 1, -2, false);
        TestPlayer owner = t.player("Surfer", 0, -3);
        EntityPlayer p = owner.entity();
        h.tame(p);
        hold(p, Items.saddle);
        h.interact(p);
        h.interact(p);
        owner.steer(0, 0);
        TestContext.Sequence sequence = t.sequence();
        // The client repeats a held jump key every four ticks. Check every tick between packets too.
        for (int tick = 0; tick < 80; tick++) {
            if (tick % 4 == 0) sequence.then(() -> h.verticalCommand(1));
            if (tick == 60) sequence.then(() -> owner.steer(.4F, 0));
            sequence.waitTicks(1);
            if (tick >= 24) sequence.then(() -> {
                double depth = t.y(5) - h.boundingBox.minY;
                t.check(h.isInWater() && depth > 1.3 && depth < 1.45, "wrong surface depth " + depth);
                t.check(Math.abs(h.motionY) < .01, "bouncing at the surface");
                t.check(p.ridingEntity == h && h.getMountedYOffset() > 1, "rider dropped");
            });
        }
        sequence.then(() -> {
            t.check(h.posZ > t.z(0), "no forward movement while holding jump");
            owner.steer(0, 0);
            h.verticalCommand(0);
        })
            .waitTicks(6)
            .then(() -> {
                t.check(h.isInWater() && Math.abs(h.motionY) < .01, "unstable after releasing jump");
                h.verticalCommand(-1);
            })
            .waitUntil("dive from the surface", () -> h.posY < t.y(3), 12)
            .succeed();
    }

    @GameTest
    public static void settleFromOldWaterline(TestContext t) {
        t.fill(-3, 0, -3, 3, 4, 3, Blocks.water);
        EntityHippocampus h = t.spawnAt(EntityHippocampus::new, 0, 4.5, 0, false);
        TestPlayer owner = t.player("Floater", 0, -2);
        EntityPlayer p = owner.entity();
        h.tame(p);
        hold(p, Items.saddle);
        h.interact(p);
        h.interact(p);
        owner.steer(0, 0);
        t.sequence()
            .waitTicks(25)
            .then(() -> {
                double depth = t.y(5) - h.boundingBox.minY;
                t.check(
                    p.ridingEntity == h && depth > 1.3 && depth < 1.55,
                    "failed to settle from old waterline " + depth);
                t.check(Math.abs(h.motionY) < .01, "drifting after settling");
            })
            .succeed();
    }

    @GameTest
    public static void jar(TestContext t) {
        int x = (int) Math.floor(t.x(0)), y = (int) t.y(0), z = (int) Math.floor(t.z(0));
        EntityPlayer p = t.player("Collector", 3, 0)
            .entity();
        t.world()
            .setBlock(x, y, z, PixieHomes.jar, 4, 3);
        PixieHomes.Home home = (PixieHomes.Home) t.world()
            .getTileEntity(x, y, z);
        NBTTagCompound tag = new NBTTagCompound();
        home.writeToNBT(tag);
        tag.setInteger("DustTime", 23998);
        home.readFromNBT(tag);
        t.sequence()
            .waitTicks(3)
            .then(() -> {
                t.check(
                    t.world()
                        .getBlockMetadata(x, y, z) == 12,
                    "dust production");
                t.check(PixieHomes.jar.onBlockActivated(t.world(), x, y, z, p, 1, 0, 0, 0), "harvest");
                t.check(!PixieHomes.jar.onBlockActivated(t.world(), x, y, z, p, 1, 0, 0, 0), "duplicate harvest");
                t.world()
                    .setBlockToAir(x, y, z);
                java.util.List<?> freed = t.world()
                    .getEntitiesWithinAABB(EntityPixie.class, p.boundingBox.expand(5, 4, 5));
                t.check(freed.size() == 1 && ((EntityPixie) freed.get(0)).variant() == 3, "wrong pixie released");
            })
            .succeed();
    }

    @GameTest
    public static void breeding(TestContext t) {
        EntityPlayer p = t.player("Breeder", 3, 0)
            .entity();
        EntityHippogryph a = t.spawn(EntityHippogryph::new, 0, 0);
        EntityHippogryph b = t.spawn(EntityHippogryph::new, 2, 0);
        for (EntityHippogryph h : new EntityHippogryph[] { a, b }) {
            h.tame(p);
            hold(p, Items.mushroom_stew);
            h.interact(p);
            t.check(h.isInLove(), "missing courtship");
        }
        t.sequence()
            .waitUntil("egg laid", () -> a.getGrowingAge() > 0 && b.getGrowingAge() > 0, 150)
            .then(() -> {
                int eggs = 0;
                for (Object o : t.world()
                    .getEntitiesWithinAABB(EntityItem.class, a.boundingBox.expand(6, 4, 6))) {
                    if (((EntityItem) o).getEntityItem()
                        .getItem() == CommonProxy.egg) eggs++;
                }
                t.check(eggs == 1, "one egg per pairing");
            })
            .succeed();
    }

    @GameTest
    public static void village(TestContext t) {
        t.fill(-7, -1, -7, 7, -1, 7, Blocks.grass);
        int x = (int) Math.floor(t.x(0)), z = (int) Math.floor(t.z(0));
        PixieVillage.build(t.world(), x, z, new java.util.Random(11), x - 7, z - 7, x + 7, z + 7);
        int homes = 0;
        for (int i = -7; i <= 7; i++) for (int k = -7; k <= 7; k++) {
            if (t.world()
                .getBlock(x + i, (int) t.y(0), z + k) == PixieHomes.house) homes++;
        }
        t.check(homes >= 1, "missing village houses");
        t.sequence()
            .succeed();
    }

    @GameTest
    public static void possessions(TestContext t) {
        net.minecraft.world.GameRules rules = t.world()
            .getGameRules();
        String old = rules.getGameRuleStringValue("doMobLoot");
        try {
            rules.setOrCreateGameRule("doMobLoot", "false");
            EntityPlayer p = t.player("Owner", 4, 0)
                .entity();
            EntityHippocampus h = t.spawn(EntityHippocampus::new, 0, 0);
            h.tame(p);
            Item chest = Item.getItemFromBlock(Blocks.chest);
            hold(p, chest);
            h.interact(p);
            hold(p, null);
            p.setSneaking(true);
            h.interact(p);
            t.check(p.openContainer instanceof MountContainer, "no equipment screen");
            p.openContainer.getSlot(3)
                .putStack(new ItemStack(Items.emerald, 6));
            p.closeScreen();
            EntityPixie f = t.spawn(EntityPixie::new, -2, 0);
            f.setCurrentItemOrArmor(0, new ItemStack(Items.gold_ingot, 7));
            f.setHealth(0);
            f.onDeath(net.minecraft.util.DamageSource.generic);
            h.setHealth(0);
            h.onDeath(net.minecraft.util.DamageSource.generic);
            int chests = 0, emeralds = 0, gold = 0;
            for (Object obj : t.world()
                .getEntitiesWithinAABB(EntityItem.class, h.boundingBox.expand(5, 4, 5))) {
                ItemStack stack = ((EntityItem) obj).getEntityItem();
                if (stack.getItem() == chest) chests += stack.stackSize;
                if (stack.getItem() == Items.emerald) emeralds += stack.stackSize;
                if (stack.getItem() == Items.gold_ingot) gold += stack.stackSize;
            }
            t.check(
                chests == 1 && emeralds == 6 && gold == 7,
                "lost or duplicated possessions " + chests + "/" + emeralds + "/" + gold);
        } finally {
            rules.setOrCreateGameRule("doMobLoot", old);
        }
        t.sequence()
            .succeed();
    }
}
