package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.WorldServer;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.mobrewindiceandfire.Achievements;
import industries.angelic.mobrewindiceandfire.Materials;
import industries.angelic.mobrewindiceandfire.block.CoinPile;
import industries.angelic.mobrewindiceandfire.block.Lily;
import industries.angelic.mobrewindiceandfire.block.MaterialVeins;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;
import industries.angelic.mobrewindiceandfire.block.Podium;
import industries.angelic.mobrewindiceandfire.block.ScribeHouse;

/** Metals, treasure, lilies, podiums, chains, scribes and achievements. */
public final class MaterialsGameTests {

    private MaterialsGameTests() {}

    static int at(double d) {
        return MathHelper.floor_double(d);
    }

    static Item find(String name) {
        return GameRegistry.findItem("mobrewindiceandfire", name);
    }

    static int dropped(TestContext t, Item item) {
        int n = 0;
        for (Object o : t.world()
            .getEntitiesWithinAABB(
                EntityItem.class,
                AxisAlignedBB.getBoundingBox(t.x(-6), t.y(-2), t.z(-6), t.x(6), t.y(6), t.z(6)))) {
            ItemStack stack = ((EntityItem) o).getEntityItem();
            if (stack.getItem() == item) n += stack.stackSize;
        }
        return n;
    }

    @GameTest(timeout = 60, description = "coins stack to eight layers, drop two nuggets each, and need a floor")
    public static void coinPile(TestContext t) {
        WorldServer w = t.world();
        int x = at(t.x(2)), y = at(t.y(0)), z = at(t.z(0));
        EntityPlayerMP p = t.player("Miser", 0, 0)
            .entity();
        CoinPile pile = CoinPile.PILES[1];
        p.inventory.setInventorySlotContents(p.inventory.currentItem, new ItemStack(pile, 10));
        w.setBlock(x, y, z, Blocks.stone);
        ItemStack held = p.getHeldItem();
        held.tryPlaceItemIntoWorld(p, w, x, y, z, 1, .5F, 1, .5F);
        t.check(w.getBlock(x, y + 1, z) == pile && w.getBlockMetadata(x, y + 1, z) == 0, "one layer is placed");
        for (int i = 0; i < 9; i++) pile.onBlockActivated(w, x, y + 1, z, p, 1, .5F, .5F, .5F);
        t.check(w.getBlockMetadata(x, y + 1, z) == 7, "it grows to eight layers and no further");
        t.check(held.stackSize == 2, "each layer costs one, left " + held.stackSize);
        w.setBlock(x, y + 2, z, pile);
        t.check(pile.canBlockStay(w, x, y + 2, z), "a full pile carries another");
        w.setBlockToAir(x, y + 2, z);
        t.check(!pile.canPlaceBlockAt(w, x + 1, y + 1, z), "none hangs in the air");
        w.setBlockToAir(x, y, z);
        t.check(w.isAirBlock(x, y + 1, z), "it falls apart without its floor");
        w.setBlock(x, y, z, Blocks.stone);
        w.setBlock(x, y + 1, z, pile, 4, 2);
        w.getBlock(x, y + 1, z)
            .dropBlockAsItem(w, x, y + 1, z, 4, 0);
        t.check(dropped(t, Materials.silverNugget) == 10, "five layers give ten nuggets");
        w.setBlockToAir(x, y + 1, z);
        w.setBlockToAir(x, y, z);
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "taking a wild dragon's coins wakes it")
    public static void robbedPile(TestContext t) {
        EntityIafDragon wild = t.spawn(EntityIafDragon.FireDragon::new, 0, 0);
        wild.nest(new java.util.Random(1), true);
        EntityPlayerMP thief = t.player("Thief", 9, 0)
            .undying()
            .entity();
        int x = at(t.x(9)), y = at(t.y(0)), z = at(t.z(1));
        t.world()
            .setBlock(x, y, z, CoinPile.PILES[0], 3, 2);
        thief.theItemInWorldManager.tryHarvestBlock(x, y, z);
        t.check(!wild.asleep() && wild.getAttackTarget() == thief, "it should wake and go for the thief");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "silver hurts the undead by two more, through armor, and nothing else")
    public static void silverAgainstUndead(TestContext t) {
        TestPlayer p = t.player("Hunter", 0, -1.5);
        EntityPlayerMP hunter = p.entity();
        hunter.inventory.setInventorySlotContents(hunter.inventory.currentItem, new ItemStack(find("silver_sword")));
        EntityZombie zombie = t.spawnVanilla(EntityZombie::new, 0, 0);
        for (int i = 0; i < 5; i++) zombie.setCurrentItemOrArmor(i, null);
        EntityCow cow = t.spawnVanilla(EntityCow::new, 2, 0);
        zombie.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.maxHealth)
            .setBaseValue(40);
        cow.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.maxHealth)
            .setBaseValue(40);
        zombie.setHealth(40);
        cow.setHealth(40);
        t.sequence()
            .waitUntil("the sword is in hand", () -> hunter.ticksExisted > 5, 40)
            .then(() -> {
                float blow = (float) hunter
                    .getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.attackDamage)
                    .getAttributeValue();
                hunter.attackTargetEntityWithCurrentItem(cow);
                hunter.attackTargetEntityWithCurrentItem(zombie);
                t.check(blow == 6, "a silver sword hits for 6, not " + blow);
                t.check(cow.getHealth() == 40 - blow, "a cow takes the blow, health " + cow.getHealth());
                // Two natural armor points take 8 percent of the first blow and nothing of the magic.
                t.check(
                    Math.abs(40 - zombie.getHealth() - (blow * .92F + 2)) < .15F,
                    "a zombie takes two more, health " + zombie.getHealth());
            })
            .succeed();
    }

    @GameTest(timeout = 40, description = "ores drop what the original's do and metals carry their ore names")
    public static void oresAndNames(TestContext t) {
        WorldServer w = t.world();
        java.util.Random r = w.rand;
        t.check(Materials.silverOre.getItemDropped(0, r, 0) == Materials.rawSilver, "silver ore gives raw silver");
        t.check(Materials.sapphireOre.getItemDropped(0, r, 0) == Materials.sapphire, "sapphire ore gives a gem");
        t.check(
            Materials.copperOre.getItemDropped(0, r, 0) == Item.getItemFromBlock(Materials.copperOre),
            "copper ore gives itself");
        int most = 0;
        for (int i = 0; i < 300; i++) {
            most = Math.max(most, Materials.sapphireOre.quantityDroppedWithBonus(3, r));
            int xp = Materials.sapphireOre.getExpDrop(w, 0, 0);
            t.check(xp >= 3 && xp <= 7, "sapphire experience " + xp);
        }
        t.check(most == 4, "fortune III gives up to four, not " + most);
        for (String name : new String[] { "ingotSilver", "nuggetSilver", "oreSilver", "blockSilver", "ingotCopper",
            "nuggetCopper", "oreCopper", "blockCopper", "gemSapphire", "oreSapphire", "blockSapphire" }) {
            t.check(
                !net.minecraftforge.oredict.OreDictionary.getOres(name)
                    .isEmpty(),
                name);
        }
        ItemStack ingot = net.minecraft.item.crafting.FurnaceRecipes.smelting()
            .getSmeltingResult(new ItemStack((Block) Materials.silverOre));
        t.check(ingot != null && ingot.getItem() == Materials.silverIngot, "silver smelts");
        t.check(Items.gold_nugget == CoinPile.PILES[0].getItemDropped(0, r, 0), "gold piles give gold");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "veins fill rock only, and lilies grow on grass, sand and under snow")
    public static void veinsAndLilies(TestContext t) {
        WorldServer w = t.world();
        int x = at(t.x(0)), y = at(t.y(0)), z = at(t.z(0));
        t.fill(-5, 0, -5, 5, 8, 5, Blocks.stone);
        java.util.Random r = new java.util.Random(5);
        for (int i = 0; i < 20; i++) MaterialVeins.vein(w, r, x, y + 4, z, Materials.copperOre, 10, 0);
        for (int i = 0; i < 20; i++) MaterialVeins.vein(w, r, x + 3, y + 4, z + 3, Materials.silverOre, 4, 0);
        int copper = 0, silver = 0;
        for (int a = -8; a <= 8; a++) for (int b = 0; b <= 10; b++) for (int c = -8; c <= 8; c++) {
            Block block = w.getBlock(x + a, y + b, z + c);
            if (block == Materials.copperOre) copper++;
            if (block == Materials.silverOre) silver++;
            t.check(
                !(block instanceof Materials.Ore) || Math.abs(a) <= 6 && Math.abs(c) <= 6 && b <= 9,
                "ore outside the rock");
        }
        t.check(copper > 20 && silver > 4, "ore: " + copper + " copper, " + silver + " silver");
        t.fill(-5, 0, -5, 5, 8, 5, Blocks.air);
        for (Block ground : new Block[] { Blocks.grass, Blocks.sand, Blocks.stone }) {
            t.setBlock(0, 0, 0, ground);
            t.check(
                Lily.LILIES[0].canPlaceBlockAt(w, x, y + 1, z) == (ground != Blocks.stone),
                "lily on " + ground.getUnlocalizedName());
        }
        t.setBlock(0, 0, 0, Blocks.air);
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 200, description = "a chained mob is held within reach of a wall, by its save too")
    public static void chainToWall(TestContext t) {
        WorldServer w = t.world();
        EntityPlayerMP p = t.player("Jailer", 0, -2)
            .undying()
            .entity();
        p.inventory.setInventorySlotContents(p.inventory.currentItem, new ItemStack(Chains.chain, 2));
        t.setBlock(0, 0, 0, Blocks.cobblestone_wall);
        EntityCow cow = t.spawnVanilla(EntityCow::new, 2, 0);
        p.interactWith(cow);
        t.check(Chains.chained(cow, p) && p.getHeldItem().stackSize == 1, "one chain ties the cow to the player");
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
            new net.minecraftforge.event.entity.player.PlayerInteractEvent(
                p,
                net.minecraftforge.event.entity.player.PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                at(t.x(0)),
                at(t.y(0)),
                at(t.z(0)),
                1,
                w));
        t.check(!Chains.chained(cow, p) && Chains.count(cow) == 1, "a wall takes the chain over");
        EntityCow[] held = { cow };
        t.sequence()
            .waitUntil("the tie is there", () -> tie(t) != null, 5)
            .then(() -> {
                net.minecraft.nbt.NBTTagCompound saved = new net.minecraft.nbt.NBTTagCompound();
                cow.writeToNBT(saved);
                w.removeEntity(cow);
                held[0] = new EntityCow(w);
                held[0].readFromNBT(saved);
                held[0].isDead = false;
                held[0].setPosition(t.x(11), t.y(0), t.z(0));
                w.spawnEntityInWorld(held[0]);
            })
            .waitUntil("the chain pulls it back", () -> held[0].getDistanceToEntity(tie(t)) < 7.5, 60)
            .then(() -> {
                t.check(Chains.count(held[0]) == 1, "still one chain");
                tie(t).attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(p), 1);
                t.check(Chains.count(held[0]) == 0, "breaking the tie frees it");
                t.check(dropped(t, Chains.chain) == 1, "and drops the chain, not " + dropped(t, Chains.chain));
                t.setBlock(0, 0, 0, Blocks.air);
            })
            .succeed();
    }

    private static EntityChainTie tie(TestContext t) {
        java.util.List<?> ties = t.world()
            .getEntitiesWithinAABB(
                EntityChainTie.class,
                AxisAlignedBB.getBoundingBox(t.x(-1), t.y(-1), t.z(-1), t.x(1), t.y(2), t.z(1)));
        return ties.isEmpty() ? null : (EntityChainTie) ties.get(0);
    }

    @GameTest(timeout = 60, description = "a sticky chain ties two mobs together, and death drops what held them")
    public static void stickyChain(TestContext t) {
        EntityPlayerMP p = t.player("Jailer", 0, -2)
            .undying()
            .entity();
        p.inventory.setInventorySlotContents(p.inventory.currentItem, new ItemStack(Chains.sticky, 5));
        EntityCow a = t.spawnVanilla(EntityCow::new, 2, 0);
        EntityZombie b = t.spawnVanilla(EntityZombie::new, -2, 0);
        p.interactWith(a);
        p.interactWith(b);
        t.check(Chains.chained(a, b) && !Chains.chained(a, p) && Chains.count(b) == 0, "the cow hangs on the zombie");
        p.interactWith(b);
        t.check(Chains.chained(b, p), "the zombie on the player");
        p.interactWith(b);
        t.check(!Chains.chained(b, p) && dropped(t, Chains.chain) == 1, "a second click takes the chain back");
        a.attackEntityFrom(net.minecraft.util.DamageSource.outOfWorld, 100);
        t.check(Chains.count(a) == 0 && dropped(t, Chains.chain) == 2, "death drops the chain");
        t.sequence()
            .succeed();
    }

    @GameTest(
        timeout = 60,
        description = "a podium takes any item through its slot, sends it out and drops it when broken")
    public static void podium(TestContext t) {
        WorldServer w = t.world();
        int x = at(t.x(0)), y = at(t.y(0)), z = at(t.z(0));
        EntityPlayerMP p = t.player("Curator", 0, -2)
            .entity();
        w.setBlock(x, y, z, Podium.PODIUMS[3]);
        Podium.Stand stand = (Podium.Stand) w.getTileEntity(x, y, z);
        p.inventory.setInventorySlotContents(0, new ItemStack(Items.diamond, 5));
        Podium.Menu menu = new Podium.Menu(p.inventory, stand);
        menu.transferStackInSlot(p, 28);
        t.check(stand.shown() != null && stand.shown().stackSize == 5, "shift click puts the stack on it");
        t.check(p.inventory.getStackInSlot(0) == null, "and takes it from the player");
        t.check(!stand.canExtractItem(0, stand.shown(), 0), "hoppers leave it alone");
        net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
        stand.writeToNBT(tag);
        Podium.Stand copy = new Podium.Stand();
        copy.readFromNBT(tag);
        t.check(copy.shown().stackSize == 5, "it saves");
        w.setBlockToAir(x, y, z);
        t.check(dropped(t, Items.diamond) == 5, "breaking it drops the item");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 200, description = "a chained flyer can't leave")
    public static void chainedFlyer(TestContext t) {
        t.setBlock(0, 0, 0, Blocks.cobblestone_wall);
        EntityChainTie tie = EntityChainTie.at(t.world(), at(t.x(0)), at(t.y(0)), at(t.z(0)));
        EntityPixie pixie = t.spawn(EntityPixie::new, 13, 0);
        Chains.attach(pixie, tie);
        t.sequence()
            .waitUntil("the chain pulls it back", () -> pixie.getDistanceToEntity(tie) < 8, 80)
            .then(() -> t.always("it stays", () -> pixie.getDistanceToEntity(tie) < 12))
            .waitTicks(80)
            .then(() -> t.setBlock(0, 0, 0, Blocks.air))
            .succeed();
    }

    @GameTest(timeout = 60, description = "a scribe starts with a first level trade, moves on and never repeats one")
    public static void scribeTrades(TestContext t) {
        for (int n = 0; n < 20; n++) {
            net.minecraft.entity.passive.EntityVillager v = new net.minecraft.entity.passive.EntityVillager(
                t.world(),
                industries.angelic.mobrewindiceandfire.Config.scribeId);
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (int i = 0; i < 24; i++) {
                net.minecraft.village.MerchantRecipeList list = new net.minecraft.village.MerchantRecipeList();
                cpw.mods.fml.common.registry.VillagerRegistry
                    .manageVillagerTrades(list, v, v.getProfession(), t.world().rand);
                t.check(list.size() == 1, "one offer at a time");
                net.minecraft.village.MerchantRecipe r = (net.minecraft.village.MerchantRecipe) list.get(0);
                String offer = r.getItemToBuy() + ">" + r.getItemToSell();
                t.check(seen.add(offer), "offer " + i + " repeats: " + offer);
                if (i < 2) t.check(
                    offer.contains("manuscript") || offer.contains("bookshelf")
                        || offer.contains("paper")
                        || offer.contains(".ash@"),
                    "not a first level trade: " + offer);
            }
        }
        t.sequence()
            .succeed();
    }

    @GameTest(
        timeout = 100,
        description = "all five scribe houses stand in all four directions, with a scribe and a chest")
    public static void scribeHouses(TestContext t) {
        WorldServer w = t.world();
        java.util.List<?> pieces = net.minecraft.world.gen.structure.StructureVillagePieces
            .getStructureVillageWeightedPieceList(new java.util.Random(1), 0);
        t.check(
            pieces.stream()
                .anyMatch(
                    p -> ((net.minecraft.world.gen.structure.StructureVillagePieces.PieceWeight) p).villagePieceClass
                        == ScribeHouse.class),
            "villages know the house");
        int x = at(t.x(0)), z = at(t.z(0));
        for (int style = 0; style < 5; style++) for (int mode = 0; mode < 4; mode++) {
            net.minecraft.world.gen.structure.StructureBoundingBox box = ScribeHouse.template(style)
                .box(x, 64, z, mode);
            ScribeHouse house = new ScribeHouse(null, 0, box, mode, style);
            house.addComponentParts(w, new java.util.Random(style), box);
            int chests = 0, doors = 0;
            for (int a = box.minX; a <= box.maxX; a++)
                for (int b = box.minY; b <= box.maxY; b++) for (int c = box.minZ; c <= box.maxZ; c++) {
                    Block block = w.getBlock(a, b, c);
                    if (block == Blocks.chest) chests++;
                    if (block == Blocks.wooden_door) doors++;
                }
            java.util.List<?> scribes = w.getEntitiesWithinAABB(
                net.minecraft.entity.passive.EntityVillager.class,
                AxisAlignedBB.getBoundingBox(box.minX, box.minY, box.minZ, box.maxX + 1, box.maxY + 1, box.maxZ + 1));
            // Those of the houses before stay listed until the tick ends.
            scribes.removeIf(e -> ((net.minecraft.entity.Entity) e).isDead);
            String name = ScribeHouse.STYLES[style] + " " + mode;
            t.check(chests > 0 && doors >= 2, name + ": " + chests + " chests, " + doors + " door halves");
            t.check(scribes.size() == 1, name + ": " + scribes.size() + " scribes");
            net.minecraft.entity.Entity scribe = (net.minecraft.entity.Entity) scribes.get(0);
            t.check(
                w.getCollidingBoundingBoxes(scribe, scribe.boundingBox)
                    .isEmpty(),
                name + ": he stands in a block");
            int sx = net.minecraft.util.MathHelper.floor_double(scribe.posX);
            int sz = net.minecraft.util.MathHelper.floor_double(scribe.posZ);
            // Some roofs are glass, which lets the sky through.
            boolean roof = false;
            for (int b = (int) scribe.posY + 2; b <= box.maxY; b++) roof |= !w.isAirBlock(sx, b, sz);
            t.check(!w.isAirBlock(sx, (int) scribe.posY - 1, sz) && roof, name + ": he has a floor and a roof");
            scribe.setDead();
            w.removeEntity(scribe);
            for (int a = box.minX; a <= box.maxX; a++) for (int c = box.minZ; c <= box.maxZ; c++) {
                for (int b = box.maxY; b > box.minY; b--) w.setBlock(a, b, c, Blocks.air, 0, 2);
                w.setBlock(a, box.minY, c, Blocks.grass, 0, 2);
            }
        }
        t.sequence()
            .succeed();
    }

    @GameTest(
        timeout = 200,
        description = "items, kills and tamed pets earn achievements, without waiting for the parent")
    public static void achievements(TestContext t) {
        net.minecraft.entity.player.EntityPlayerMP p = t.player("Achiever", 0, 0)
            .entity();
        String[] names = { "root", "dragon_egg", "jar_pixie", "kill_troll", "tame_hippogryph", "dragon_horn",
            "kill_if_dragon", "myrmex_resin" };
        for (String name : names) p.func_147099_x()
            .func_150873_a(p, Achievements.get(name), 0);
        java.util.function.Predicate<String> has = name -> p.func_147099_x()
            .hasAchievementUnlocked(Achievements.get(name));
        Achievements.follow(p);
        t.check(has.test("root"), "entering the world earns the first");
        p.inventory.setInventorySlotContents(20, new ItemStack(PixieHomes.jar));
        EntityTroll troll = new EntityTroll(t.world());
        troll.setPosition(t.x(3), t.y(0), t.z(3));
        t.world()
            .spawnEntityInWorld(troll);
        EntityHippogryph pet = new EntityHippogryph(t.world());
        pet.setPosition(t.x(-3), t.y(0), t.z(-3));
        t.world()
            .spawnEntityInWorld(pet);
        t.sequence()
            .waitTicks(5)
            .then(() -> {
                t.check(!has.test("jar_pixie"), "an empty jar is no pixie");
                p.inventory.setInventorySlotContents(20, new ItemStack(PixieHomes.jar, 1, 2));
                p.inventory.setInventorySlotContents(
                    21,
                    new ItemStack(
                        cpw.mods.fml.common.registry.GameRegistry.findItem("mobrewindiceandfire", "dragonegg_blue")));
                troll.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(p), 10000);
                pet.tame(p);
            })
            .waitTicks(5)
            .then(() -> {
                for (int i = 1; i < 5; i++) t.check(has.test(names[i]), names[i] + " is earned");
                for (int i = 5; i < 8; i++) t.check(!has.test(names[i]), names[i] + " is not");
            })
            .succeed();
    }
}
