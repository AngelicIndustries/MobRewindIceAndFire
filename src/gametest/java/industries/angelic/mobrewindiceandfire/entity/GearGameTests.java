package industries.angelic.mobrewindiceandfire.entity;

import java.util.List;

import net.minecraft.dispenser.IBlockSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionHelper;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Gear;
import industries.angelic.mobrewindiceandfire.Levitation;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.entity.EntityGearArrow.Kind;

/** Weapons, arrows, skulls and food made from what creatures drop. */
public final class GearGameTests {

    private GearGameTests() {}

    private static Item find(String name) {
        return GameRegistry.findItem(CommonProxy.ID, name);
    }

    private static ItemStack hold(EntityPlayer p, Item item) {
        ItemStack old = p.getHeldItem(), stack = item == null ? null : new ItemStack(item);
        if (old != null) p.getAttributeMap()
            .removeAttributeModifiers(old.getAttributeModifiers());
        p.inventory.setInventorySlotContents(p.inventory.currentItem, stack);
        if (stack != null) p.getAttributeMap()
            .applyAttributeModifiers(stack.getAttributeModifiers());
        return stack;
    }

    private static <T extends EntityLivingBase> T sturdy(T mob) {
        mob.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(500);
        mob.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0);
        mob.setHealth(500);
        return mob;
    }

    /** What one blow takes from a target, without its armor counting. */
    private static float blow(EntityPlayer p, Item weapon, EntityLivingBase target) {
        hold(p, weapon);
        target.hurtResistantTime = 0;
        target.setHealth(target.getMaxHealth());
        p.attackTargetEntityWithCurrentItem(target);
        return target.getMaxHealth() - target.getHealth();
    }

    private static void damage(TestContext t, EntityPlayer p, Item weapon, EntityLivingBase target, float expected) {
        float dealt = blow(p, weapon, target);
        t.check(
            Math.abs(dealt - expected) < .01,
            weapon.getUnlocalizedName() + " deals " + dealt + " to " + target.getCommandSenderName());
    }

    @GameTest(description = "every weapon deals the original's damage")
    public static void damage(TestContext t) {
        EntityPlayer p = t.player("Fighter", 0, 0)
            .undying()
            .entity();
        EntityCow cow = sturdy(t.spawn(EntityCow::new, 0, 2));
        EntitySpider spider = sturdy(t.spawn(EntitySpider::new, 2, 0));
        damage(t, p, Gear.boneTools[0], cow, 8);
        damage(t, p, Gear.trident, cow, 13);
        damage(t, p, Gear.ghostSword, cow, 11);
        damage(t, p, Gear.gryphSword, cow, 6.5F);
        damage(t, p, Gear.slapper, cow, 2);
        damage(t, p, Gear.dagger, cow, 6);
        damage(t, p, Gear.macuahuitl, cow, 5);
        damage(t, p, CommonProxy.dreadSword, cow, 5);
        damage(t, p, CommonProxy.knightSword, cow, 17);
        damage(t, p, find("dragonsteel_fire_sword"), cow, 25);
        damage(t, p, find("myrmex_desert_sword"), cow, 9);
        damage(t, p, find("myrmex_jungle_sword_venom"), cow, 9);
        damage(t, p, find("myrmex_desert_sword"), spider, 5);
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "blooded swords burn, freeze and strike, and hurt other dragons more")
    public static void bloodedSwords(TestContext t) {
        EntityPlayer p = t.player("Slayer", 0, 0)
            .undying()
            .entity();
        EntityCow cow = sturdy(t.spawn(EntityCow::new, 0, 2));
        damage(t, p, Gear.bloodSwords[1], cow, 9.5F);
        t.check(
            cow.isPotionActive(Potion.moveSlowdown) && cow.isPotionActive(Potion.digSlowdown) && !cow.isBurning(),
            "ice should slow");
        damage(t, p, Gear.bloodSwords[0], cow, 9.5F);
        t.check(cow.isBurning() && cow.motionZ > .5, "fire should burn and push");
        cow.setDead();
        EntityIafDragon ice = sturdy(t.spawn(EntityIafDragon.IceDragon::new, 0, 6));
        EntityIafDragon fire = sturdy(t.spawn(EntityIafDragon.FireDragon::new, 0, -6));
        float plain = blow(p, Gear.bloodSwords[1], ice);
        t.check(blow(p, Gear.bloodSwords[0], ice) > plain, "fire should hurt an ice dragon more");
        plain = blow(p, Gear.bloodSwords[0], fire);
        t.check(blow(p, Gear.bloodSwords[1], fire) > plain, "ice should hurt a fire dragon more");
        ice.setDead();
        fire.setDead();
        // Lightning only lights what has ticked before. A real victim always has.
        EntityCow struck = sturdy(t.spawn(EntityCow::new, 0, 2));
        EntityItem loot = new EntityItem(t.world(), struck.posX, struck.posY, struck.posZ, new ItemStack(Items.beef));
        loot.delayBeforeCanPickup = 100;
        t.world()
            .spawnEntityInWorld(loot);
        // A fire on the ground would take the loot.
        boolean fires = Content.weaponLightningFire;
        Content.weaponLightningFire = false;
        t.onEnd(() -> Content.weaponLightningFire = fires);
        t.sequence()
            .waitTicks(3)
            .then(() -> {
                p.setPosition(struck.posX, struck.posY, struck.posZ - 1);
                p.swingProgress = 0;
                int bolts = t.world().weatherEffects.size();
                blow(p, Gear.bloodSwords[2], struck);
                t.check(t.world().weatherEffects.size() == bolts + 1, "lightning should strike");
                struck.setHealth(500);
                struck.hurtResistantTime = 0;
            })
            .waitTicks(8)
            .then(() -> {
                t.check(struck.getHealth() < 500 && struck.isBurning(), "the bolt should hurt its target");
                t.check(!p.isBurning(), "and spare its owner");
                t.check(!loot.isDead && !loot.isBurning(), "and the loot: " + loot.isDead + loot.isBurning());
            })
            .succeed();
    }

    @GameTest(description = "the talon sword sweeps, the slapper dazes, the macuahuitl lifts")
    public static void drops(TestContext t) {
        EntityPlayer p = t.player("Fencer", 0, 0)
            .entity();
        EntityCow a = sturdy(t.spawn(EntityCow::new, 0, 1.6)), b = sturdy(t.spawn(EntityCow::new, 1.2, 1.6));
        blow(p, Gear.gryphSword, a);
        t.check(b.getHealth() == 499, "sweep dealt " + (500 - b.getHealth()));
        blow(p, Gear.slapper, a);
        t.check(a.isPotionActive(Potion.confusion) && a.isPotionActive(Potion.moveSlowdown), "not dazed");
        a.motionY = 0;
        blow(p, Gear.macuahuitl, a);
        t.check(a.motionY >= .8, "not thrown up: " + a.motionY);
        blow(p, Gear.dagger, a);
        t.check(a.hurtResistantTime <= a.maxHurtResistantTime / 2 + 7, "dagger too slow");
        t.sequence()
            .succeed();
    }

    private static EntityGearArrow shoot(TestContext t, Kind kind, double x, double y, double z) {
        EntityGearArrow arrow = new EntityGearArrow(t.world(), t.x(x), t.y(y), t.z(z), kind);
        arrow.setThrowableHeading(0, 0, 1, 1, 0);
        t.world()
            .spawnEntityInWorld(arrow);
        return arrow;
    }

    @GameTest(timeout = 80, description = "special arrows do what their feathers, teeth and fangs promise")
    public static void arrows(TestContext t) {
        EntityPlayer p = t.player("Archer", 6, 0)
            .undying()
            .entity();
        p.setHealth(10);
        EntityCow poisoned = sturdy(t.spawn(EntityCow::new, 0, 3)), pushed = sturdy(t.spawn(EntityCow::new, -3, 3)),
            plain = sturdy(t.spawn(EntityCow::new, 3, 3));
        shoot(t, Kind.HYDRA, 0, .8, 0).shootingEntity = p;
        shoot(t, Kind.AMPHITHERE, -3, .8, 0);
        shoot(t, Kind.DRAGONBONE, 3, .8, 0);
        EntityGearArrow level = shoot(t, Kind.STYMPHALIAN, 8, 2, -6);
        double height = level.posY;
        t.sequence()
            .waitTicks(9)
            .then(() -> {
                t.check(poisoned.isPotionActive(Potion.poison), "no poison");
                t.check(p.getHealth() >= 15, "no healing: " + p.getHealth());
                t.check(pushed.posZ > t.z(4), "not blown away: " + pushed.posZ + "/" + t.z(4));
                t.check(plain.getHealth() <= 490, "a dragonbone arrow dealt " + (500 - plain.getHealth()));
                t.check(Math.abs(level.posY - height) < .01 && level.posZ > t.z(1), "it should fly level");
            })
            .succeed();
    }

    @GameTest(timeout = 80, description = "any bow shoots the first special arrow, the dragonbone bow only its own")
    public static void bows(TestContext t) {
        EntityPlayer p = t.player("Bowman", 0, 0)
            .entity();
        p.inventory.setInventorySlotContents(5, new ItemStack(Kind.HYDRA.item, 2));
        p.inventory.setInventorySlotContents(6, new ItemStack(Items.arrow, 2));
        loose(p, Items.bow);
        t.check(p.inventory.getStackInSlot(5).stackSize == 1, "hydra arrow not used");
        t.check(p.inventory.getStackInSlot(6).stackSize == 2, "a plain arrow was used");
        t.check(shot(t, p, EntityGearArrow.class) != null, "no arrow");
        ItemStack bow = loose(p, Gear.bow);
        t.check(bow.getItemDamage() == 0, "the dragonbone bow shot something else");
        p.inventory.setInventorySlotContents(7, new ItemStack(Kind.DRAGONBONE.item));
        bow = loose(p, Gear.bow);
        t.check(bow.getItemDamage() == 1 && p.inventory.getStackInSlot(7) == null, "no dragonbone arrow");
        t.sequence()
            .succeed();
    }

    private static ItemStack loose(EntityPlayer p, Item item) {
        ItemStack bow = hold(p, item);
        bow.useItemRightClick(p.worldObj, p);
        if (p.isUsingItem()) {
            bow.onPlayerStoppedUsing(p.worldObj, p, bow.getMaxItemUseDuration() - 20);
            p.clearItemInUse();
        }
        return bow;
    }

    private static <T extends Entity> T shot(TestContext t, Entity near, Class<T> type) {
        List<?> found = t.world()
            .getEntitiesWithinAABB(type, near.boundingBox.expand(12, 6, 12));
        return found.isEmpty() ? null : type.cast(found.get(0));
    }

    @GameTest(timeout = 200, description = "a thrown trident pierces, sticks and is picked up again")
    public static void trident(TestContext t) {
        TestPlayer thrower = t.player("Triton", 0, -4);
        EntityPlayer p = thrower.entity();
        EntityCow a = sturdy(t.spawn(EntityCow::new, 0, 0)), b = sturdy(t.spawn(EntityCow::new, 0, 2));
        t.fill(-2, 0, 7, 2, 4, 7, Blocks.stone);
        p.rotationYaw = p.rotationYawHead = 0;
        p.rotationPitch = 8;
        loose(p, Gear.trident);
        t.check(p.getHeldItem() == null, "still in hand");
        EntityTideTrident flying = shot(t, p, EntityTideTrident.class);
        t.check(flying != null, "not thrown");
        t.sequence()
            .waitUntil("it sticks", flying::stuck, 60)
            .then(() -> {
                t.check(a.getHealth() == 488 && b.getHealth() == 488, "hits " + a.getHealth() + " " + b.getHealth());
                a.setDead();
                b.setDead();
            })
            .waitTicks(10)
            .then(() -> {
                p.setPosition(flying.posX, t.y(0), flying.posZ - .4);
                flying.onCollideWithPlayer(p);
                t.check(flying.isDead && p.inventory.hasItem(Gear.trident), "not picked up");
            })
            .succeed();
    }

    @GameTest(timeout = 100, description = "the spectral sword goes through a wall")
    public static void ghostSword(TestContext t) {
        EntityPlayer p = t.player("Exorcist", 0, -3)
            .undying()
            .entity();
        t.fill(-2, 0, 0, 2, 3, 0, Blocks.stone);
        EntityCow cow = sturdy(t.spawn(EntityCow::new, 0, 3));
        p.rotationYaw = p.rotationYawHead = 0;
        p.rotationPitch = 5;
        t.world()
            .spawnEntityInWorld(new EntityGhostSword(p, 5));
        t.sequence()
            .waitUntil("the cow is hurt", () -> cow.getHealth() < 500, 40)
            .then(() -> t.check(cow.getHealth() == 495, "dealt " + (500 - cow.getHealth())))
            .succeed();
    }

    @GameTest(timeout = 100, description = "the pixie wand eats dust, hurts and lifts")
    public static void pixieWand(TestContext t) {
        EntityPlayer p = t.player("Fairy", 0, 0)
            .entity();
        EntityCow cow = sturdy(t.spawn(EntityCow::new, 0, 3));
        p.rotationYaw = p.rotationYawHead = p.rotationPitch = 0;
        ItemStack wand = hold(p, Gear.wand);
        wand.useItemRightClick(t.world(), p);
        t.check(shot(t, p, EntityPixieCharge.class) == null, "shot without dust");
        p.inventory.setInventorySlotContents(9, new ItemStack(CommonProxy.dust));
        wand.useItemRightClick(t.world(), p);
        t.check(!p.inventory.hasItem(CommonProxy.dust) && wand.getItemDamage() == 1, "dust or wear");
        t.sequence()
            .waitUntil("the cow is hit", () -> cow.getHealth() == 495, 40)
            .then(() -> t.check(Levitation.lifted(cow), "not lifted"))
            .waitTicks(50)
            .then(() -> t.check(cow.posY > t.y(1.5) && cow.fallDistance == 0, "not in the air: " + cow.posY))
            .succeed();
    }

    @GameTest(timeout = 100, description = "the scepter withers what its holder looks at until he looks away")
    public static void scepter(TestContext t) {
        TestPlayer holder = t.player("Warlock", 0, 0);
        EntityPlayer p = holder.entity();
        EntityCow cow = sturdy(t.spawn(EntityCow::new, 0, 6));
        holder.lookAt(cow);
        ItemStack stack = hold(p, Gear.scepter);
        stack.useItemRightClick(t.world(), p);
        int full = stack.getMaxItemUseDuration();
        for (int i = 0; i < 21; i++) stack.getItem()
            .onUsingTick(stack, p, full - i);
        t.check(cow.isPotionActive(Potion.wither), "no wither");
        t.check(cow.getHealth() <= 498 && stack.getItemDamage() >= 1, "no damage or wear");
        p.rotationYaw = p.rotationYawHead = 180;
        cow.removePotionEffect(Potion.wither.id);
        stack.getItem()
            .onUsingTick(stack, p, full - 22);
        t.check(!cow.isPotionActive(Potion.wither), "still withering behind his back");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "skulls stand on floors and hang on walls, turn, and keep a dragon's stage")
    public static void skulls(TestContext t) {
        EntityPlayer p = t.player("Collector", 0, -2)
            .entity();
        ItemStack skull = hold(p, DragonItems.skull[1]);
        skull.getItem()
            .onUpdate(skull, t.world(), p, 0, true);
        skull.getTagCompound()
            .setInteger("Stage", 2);
        t.check(
            skull.getItem()
                .onItemUse(
                    skull,
                    p,
                    t.world(),
                    (int) Math.floor(t.x(0)),
                    (int) t.y(-1),
                    (int) Math.floor(t.z(0)),
                    1,
                    0,
                    0,
                    0),
            "not placed");
        t.check(skull.stackSize == 0, "still held");
        EntityPlacedSkull placed = shot(t, p, EntityPlacedSkull.class);
        t.check(placed != null && !placed.onWall(), "not on the floor");
        p.setSneaking(true);
        p.rotationYaw = 73;
        t.check(p.interactWith(placed) && Math.abs(placed.yaw() - 73) < .1, "did not turn");
        t.sequence()
            .waitTicks(3)
            .then(() -> {
                placed.attackEntityFrom(DamageSource.causePlayerDamage(p), 1);
                EntityItem drop = shot(t, placed, EntityItem.class);
                t.check(
                    placed.isDead && drop != null
                        && drop.getEntityItem()
                            .getTagCompound()
                            .getInteger("Stage") == 2,
                    "skull lost");
            })
            .succeed();
    }

    @GameTest(description = "every item has its recipe, repair item or brew")
    public static void recipes(TestContext t) {
        java.util.Set<Item> made = new java.util.HashSet<>();
        for (Object o : net.minecraft.item.crafting.CraftingManager.getInstance()
            .getRecipeList()) {
            ItemStack result = ((net.minecraft.item.crafting.IRecipe) o).getRecipeOutput();
            if (result != null) made.add(result.getItem());
        }
        java.util.List<Item> wanted = new java.util.ArrayList<>();
        java.util.Collections.addAll(wanted, Gear.boneTools);
        java.util.Collections.addAll(wanted, Gear.bloodSwords);
        java.util.Collections.addAll(
            wanted,
            Gear.witherShard,
            Gear.bow,
            Gear.trident,
            Gear.ghostSword,
            Gear.gryphSword,
            Gear.slapper,
            Gear.dagger,
            Gear.bundle,
            Gear.macuahuitl,
            Gear.scepter,
            Gear.wand,
            Gear.ambrosia);
        for (Kind kind : Kind.values()) wanted.add(kind.item);
        for (String kind : new String[] { "desert", "jungle" })
            for (String piece : new String[] { "sword", "sword_venom", "pickaxe", "axe", "shovel", "hoe", "helmet",
                "chestplate", "leggings", "boots" }) wanted.add(find("myrmex_" + kind + "_" + piece));
        for (Item item : wanted) t.check(made.contains(item), "no recipe for " + item.getUnlocalizedName());
        t.check(
            Gear.boneTools[0].getIsRepairable(new ItemStack(Gear.boneTools[0]), new ItemStack(DragonItems.bone)),
            "dragonbone should repair");
        t.check(
            find("myrmex_desert_axe").getIsRepairable(null, new ItemStack(MyrmexItems.chitin[0])),
            "chitin should repair");
        for (Item bony : new Item[] { DragonItems.skull[0], CommonProxy.trollSkull, CommonProxy.trollTusk }) {
            ItemStack meal = craft(t, bony);
            t.check(
                meal != null && meal.getItem() == Items.dye && meal.getItemDamage() == 15 && meal.stackSize == 5,
                "no bone meal from " + bony.getUnlocalizedName());
        }
        ItemStack bound = new ItemStack(DragonItems.crystal[0]);
        bound.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
        ItemStack clear = craft(t, bound);
        t.check(
            clear != null && clear.getItem() == DragonItems.crystal[0] && !clear.hasTagCompound(),
            "crystal not cleared");
        Item leather = CommonProxy.trollLeather[0], tusk = CommonProxy.trollTusk;
        t.check(craft(t, leather, leather, leather, tusk, null, tusk) != null, "no troll helmet");
        ItemStack iron = new ItemStack(Blocks.iron_block);
        ItemStack armor = craft(t, null, iron, iron, iron, iron, iron);
        t.check(armor != null, "no dragon armor from blocks");
        t.check(
            CommonProxy.dreadSword.getIsRepairable(null, new ItemStack(CommonProxy.dreadShard)),
            "shards should repair");
        int potion = PotionHelper.applyIngredient(0, CommonProxy.scales.getPotionEffect(null));
        List<?> effects = PotionHelper.getPotionEffects(potion, false);
        t.check(
            effects != null
                && ((net.minecraft.potion.PotionEffect) effects.get(0)).getPotionID() == Potion.waterBreathing.id,
            "scales should brew water breathing, not " + potion + effects);
        t.sequence()
            .succeed();
    }

    private static ItemStack craft(TestContext t, Object... slots) {
        net.minecraft.inventory.InventoryCrafting grid = new net.minecraft.inventory.InventoryCrafting(
            new net.minecraft.inventory.Container() {

                @Override
                public boolean canInteractWith(EntityPlayer p) {
                    return true;
                }

                @Override
                public void onCraftMatrixChanged(net.minecraft.inventory.IInventory i) {}
            },
            3,
            3);
        for (int i = 0; i < slots.length; i++) if (slots[i] != null) grid
            .setInventorySlotContents(i, slots[i] instanceof Item item ? new ItemStack(item) : (ItemStack) slots[i]);
        return net.minecraft.item.crafting.CraftingManager.getInstance()
            .findMatchingRecipe(grid, t.world());
    }

    @GameTest(timeout = 60, description = "dispensers shoot arrows and hippogryph eggs, a bundle throws eight feathers")
    public static void launchers(TestContext t) {
        World w = t.world();
        t.setBlock(0, 0, 0, Blocks.dispenser);
        int x = (int) Math.floor(t.x(0)), y = (int) t.y(0), z = (int) Math.floor(t.z(0));
        w.setBlockMetadataWithNotify(x, y, z, 3, 2);
        IBlockSource source = new net.minecraft.block.BlockSourceImpl(w, x, y, z);
        t.check(source.getBlockTileEntity() instanceof TileEntityDispenser, "no dispenser");
        for (Item item : new Item[] { Kind.AMPHITHERE.item, CommonProxy.rottenEgg, CommonProxy.egg }) {
            ItemStack left = ((net.minecraft.dispenser.IBehaviorDispenseItem) net.minecraft.block.BlockDispenser.dispenseBehaviorRegistry
                .getObject(item)).dispense(source, new ItemStack(item, 1));
            t.check(left.stackSize == 0, "not dispensed: " + item.getUnlocalizedName());
        }
        EntityPlayer p = t.player("Bundler", 6, 0)
            .entity();
        t.check(shot(t, p, EntityGearArrow.class) != null, "no arrow");
        t.check(shot(t, p, EntityHippogryphEgg.class) != null, "no egg");
        ItemStack bundle = hold(p, Gear.bundle);
        bundle.useItemRightClick(w, p);
        int feathers = w.getEntitiesWithinAABB(EntityStymphalianFeather.class, p.boundingBox.expand(3, 3, 3))
            .size();
        t.check(feathers == 8 && bundle.stackSize == 0, feathers + " feathers");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 100, description = "a flute calls down an owned hippogryph and not a stranger's")
    public static void flute(TestContext t) {
        EntityPlayer p = t.player("Piper", 0, 0)
            .entity();
        EntityPlayer other = t.player("Other", 9, 0)
            .entity();
        EntityHippogryph mine = t.spawnAt(EntityHippogryph::new, 3, 3, 0, false);
        EntityHippogryph theirs = t.spawnAt(EntityHippogryph::new, -3, 3, 0, false);
        mine.tame(p);
        theirs.tame(other);
        mine.fly(true);
        theirs.fly(true);
        t.check(mine.airborne() && theirs.airborne(), "not flying");
        hold(p, DragonItems.flute).useItemRightClick(t.world(), p);
        t.check(!mine.airborne() && theirs.airborne(), "wrong one landed");
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 100, description = "a rider's arrow spares the mount, and looking down feeds the ridden dragon")
    public static void rider(TestContext t) {
        EntityPlayer p = t.player("Rider", 0, 0)
            .entity();
        EntityHippogryph mount = t.spawnAt(EntityHippogryph::new, 3, 0, 0, false);
        mount.tame(p);
        EntityArrow arrow = new EntityArrow(t.world(), p, 1);
        p.mountEntity(mount);
        t.check(!mount.attackEntityFrom(DamageSource.causeArrowDamage(arrow, p), 4), "own arrow hurt the mount");
        p.mountEntity(null);
        t.check(mount.attackEntityFrom(DamageSource.causeArrowDamage(arrow, p), 4), "arrows never hurt it");
        EntityIafDragon dragon = t.spawnAt(EntityIafDragon.FireDragon::new, 0, 0, 8, false);
        dragon.growTo(80, true);
        dragon.tame(p);
        dragon.setHealth(dragon.getMaxHealth() / 2);
        p.mountEntity(dragon);
        ItemStack meal = hold(p, DragonItems.meal);
        meal.stackSize = 2;
        p.rotationPitch = 0;
        click(p);
        t.check(meal.stackSize == 2, "fed without looking down");
        p.rotationPitch = 90;
        click(p);
        t.check(meal.stackSize == 1, "not fed");
        t.sequence()
            .succeed();
    }

    private static void click(EntityPlayer p) {
        ForgeEventFactory.onPlayerInteract(p, PlayerInteractEvent.Action.RIGHT_CLICK_AIR, 0, 0, 0, -1, p.worldObj);
    }

    @GameTest(timeout = 100, description = "wither skeletons drop witherbones, a lich skull follows its shooter's foe")
    public static void odds(TestContext t) {
        World w = t.world();
        EntityPlayer p = t.player("Witch", 0, 0)
            .entity();
        int bones = 0;
        for (int i = 0; i < 40; i++) {
            net.minecraft.entity.monster.EntitySkeleton s = t
                .spawnAt(net.minecraft.entity.monster.EntitySkeleton::new, 5, 0, 5, false);
            s.setSkeletonType(1);
            s.attackEntityFrom(DamageSource.causePlayerDamage(p), 1000);
        }
        for (Object o : w.getEntitiesWithinAABB(EntityItem.class, p.boundingBox.expand(12, 4, 12))) {
            ItemStack s = ((EntityItem) o).getEntityItem();
            if (s.getItem() == CommonProxy.witherbone) bones += s.stackSize;
        }
        t.check(bones > 5 && bones < 35, bones + " witherbones from 40 skeletons");
        EntityCow foe = t.spawnAt(EntityCow::new, 0, 0, 8, false);
        p.setRevengeTarget(foe);
        t.check(p.func_94060_bK() == foe, "no foe");
        p.rotationYaw = 90;
        p.rotationPitch = 0;
        hold(p, CommonProxy.lichStaff).useItemRightClick(w, p);
        t.sequence()
            .waitUntil("the skull reaches the foe", () -> foe.getHealth() < foe.getMaxHealth(), 80)
            .succeed();
    }
}
