package industries.angelic.mobrewindiceandfire;

import net.minecraft.block.BlockDispenser;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.Item.ToolMaterial;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.EntityRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import industries.angelic.mobrewindiceandfire.entity.EntityGearArrow;
import industries.angelic.mobrewindiceandfire.entity.EntityGhostSword;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.entity.EntityPixieCharge;
import industries.angelic.mobrewindiceandfire.entity.EntityPlacedSkull;
import industries.angelic.mobrewindiceandfire.entity.EntityTideTrident;

/** Weapons, tools, arrows and food made from what creatures leave behind. */
public final class Gear {

    public static Item witherShard, bow, trident, ghostSword, gryphSword, slapper, dagger, bundle, macuahuitl, scepter,
        wand, ambrosia, cannoli;
    public static final Item[] boneTools = new Item[5], bloodSwords = new Item[3];

    private Gear() {}

    static void register() {
        Item bone = CommonProxy.witherbone, dragonbone = DragonItems.bone;
        witherShard = CommonProxy.item("wither_shard", new Item());
        if (Content.allow(Content.enabled, witherShard) && Content.recipes)
            GameRegistry.addShapelessRecipe(new ItemStack(witherShard, 3), bone);

        ToolMaterial m = material("DRAGONBONE", 3, 1660, 10, 4, 22, dragonbone);
        Item[] tools = GearTools.set(m, WeaponPerk.NONE);
        for (int i = 0; i < tools.length; i++) {
            boneTools[i] = add("dragonbone_" + GearTools.NAMES[i], tools[i], Content.dragons);
            tools[i].setTextureName(CommonProxy.ID + ":dragon_" + GearTools.NAMES[i]);
            shaped(new ItemStack(tools[i]), GearTools.PATTERNS[i], '#', dragonbone, 'H', bone);
        }
        ToolMaterial blooded = material("BLOODED", 3, 2000, 10, 5.5F, 22, dragonbone);
        for (Element e : Element.values()) {
            Item sword = add(
                "dragonbone_sword_" + e.name,
                new GearTools.Sword(blooded, 8.5F, WeaponPerk.blood(e)),
                Content.dragon(e));
            sword.setTextureName(CommonProxy.ID + ":dragon_sword_" + e.name);
            bloodSwords[e.ordinal()] = sword;
            shapeless(new ItemStack(sword), boneTools[0], DragonItems.blood[e.ordinal()]);
        }
        bow = add("dragonbone_bow", new Archery.DragonBow(), Content.dragons);
        shaped(new ItemStack(bow), new String[] { " DS", "W S", " DS" }, 'D', dragonbone, 'S', Items.string, 'W', bone);
        arrows();

        trident = add(
            "tide_trident",
            new GearItems.TideTrident(material("TIDE", 0, 400, 0, 0, 1, CommonProxy.serpentTooth)),
            Content.serpents);
        shaped(
            new ItemStack(trident),
            new String[] { "TTT", "SDS", " B " },
            'T',
            CommonProxy.serpentTooth,
            'S',
            "scaleSeaSerpent",
            'D',
            "gemDiamond",
            'B',
            dragonbone);
        ghostSword = add(
            "ghost_sword",
            new GearItems.GhostSword(material("GHOST", 2, 3000, 10, 5, 25, CommonProxy.ghostIngot)),
            Content.ghosts);
        shapeless(new ItemStack(ghostSword), boneTools[0], CommonProxy.ghostIngot);
        gryphSword = sword(
            "hippogryph_sword",
            material("GRYPH", 2, 500, 10, 2.5F, 10, CommonProxy.talon),
            WeaponPerk.SWEEP,
            Content.hippogryphs);
        shaped(
            new ItemStack(gryphSword),
            new String[] { " T ", "FIF", " S " },
            'T',
            CommonProxy.talon,
            'F',
            Items.feather,
            'I',
            "ingotIron",
            'S',
            "stickWood");
        slapper = sword(
            "hippocampus_slapper",
            material("SLAPPER", 0, 500, 0, -2, 50, CommonProxy.scales),
            WeaponPerk.SLAP,
            Content.hippocampi);
        shaped(new ItemStack(slapper), new String[] { " T", "S " }, 'T', CommonProxy.fin, 'S', "stickWood");
        dagger = sword(
            "stymphalian_bird_dagger",
            material("DAGGER", 2, 500, 10, 2, 10, CommonProxy.birdFeather),
            WeaponPerk.DAGGER,
            Content.birds);
        shaped(new ItemStack(dagger), new String[] { "F", "F", "S" }, 'F', CommonProxy.birdFeather, 'S', "stickWood");
        bundle = add("stymphalian_feather_bundle", new GearItems.FeatherBundle(), Content.birds);
        bundle.setTextureName(CommonProxy.ID + ":stymphalian_bird_feather_bundle");
        shaped(
            new ItemStack(bundle),
            new String[] { "FFF", "FSF", "FFF" },
            'F',
            CommonProxy.birdFeather,
            'S',
            Items.string);
        macuahuitl = sword(
            "amphithere_macuahuitl",
            material("MACUAHUITL", 2, 500, 10, 1, 10, CommonProxy.amphithereFeather),
            WeaponPerk.GUST,
            Content.amphitheres);
        shaped(
            new ItemStack(macuahuitl),
            new String[] { "OXO", "FXF", "OSO" },
            'O',
            Blocks.obsidian,
            'X',
            "plankWood",
            'F',
            CommonProxy.amphithereFeather,
            'S',
            "stickWood");
        scepter = add("cockatrice_scepter", new CockatriceScepter(), Content.cockatrices);
        shaped(
            new ItemStack(scepter),
            new String[] { "S", "E", "W" },
            'S',
            witherShard,
            'E',
            CommonProxy.cockatriceEye,
            'W',
            bone);
        wand = add("pixie_wand", new GearItems.PixieWand(), Content.pixies);
        shaped(
            new ItemStack(wand),
            new String[] { "D", "W", "B" },
            'D',
            "gemDiamond",
            'W',
            CommonProxy.wings,
            'B',
            Items.blaze_rod);
        chitin();
        ambrosia = CommonProxy.item("ambrosia", new GearItems.Ambrosia());
        if (Content.allow(Content.pixies, ambrosia)) shapeless(new ItemStack(ambrosia), CommonProxy.dust, Items.bowl);
        cannoli = CommonProxy.item("cannoli", new GearItems.Cannoli());
        Content.allow(Content.enabled, cannoli);

        extras();
        entity(EntityGearArrow.class, "gear_arrow", 50, 1);
        entity(EntityTideTrident.class, "tide_trident", 51, 1);
        entity(EntityGhostSword.class, "ghost_sword", 52, 1);
        entity(EntityPixieCharge.class, "pixie_charge", 53, 1);
        entity(EntityPlacedSkull.class, "placed_skull", 54, 20);
        RideKeys.CHANNEL.registerMessage(Swing.Handler.class, Swing.class, 20, Side.SERVER);
        RideKeys.CHANNEL.registerMessage(Levitation.Handler.class, Levitation.Message.class, 21, Side.CLIENT);
        FMLCommonHandler.instance()
            .bus()
            .register(new Levitation());
        for (Object handler : new Object[] { new Archery(), new EntityGearArrow.Hits(), new WeaponPerk.Bolts(),
            new Gear.Bones() }) MinecraftForge.EVENT_BUS.register(handler);
    }

    private static void entity(Class<? extends Entity> type, String name, int id, int every) {
        EntityRegistry.registerModEntity(type, name, id, MobRewindIceAndFire.instance, 80, every, every == 1);
    }

    private static ToolMaterial material(String name, int harvest, int uses, float speed, float damage, int enchant,
        Item repair) {
        return EnumHelper.addToolMaterial("MRIAF_" + name, harvest, uses, speed, damage, enchant)
            .setRepairItem(new ItemStack(repair));
    }

    static ToolMaterial dread(String name, int uses, float damage, int enchant) {
        return material(name, 0, uses, 10, damage, enchant, CommonProxy.dreadShard);
    }

    private static Item add(String name, Item item, boolean active) {
        CommonProxy.item(name, item)
            .setCreativeTab(CreativeTabs.tabCombat);
        Content.allow(active && Content.equipment, item);
        return item;
    }

    private static Item sword(String name, ToolMaterial m, WeaponPerk perk, boolean active) {
        return add(name, new GearTools.Sword(m, 3 + m.getDamageVsEntity(), perk), active);
    }

    /** Adds a recipe unless its result or one of its parts is off. */
    static void shaped(ItemStack result, String[] pattern, Object... key) {
        if (usable(result, key)) GameRegistry.addRecipe(
            new ShapedOreRecipe(result, com.google.common.collect.ObjectArrays.concat((Object) pattern, key)));
    }

    static void shapeless(ItemStack result, Object... parts) {
        if (usable(result, parts)) GameRegistry.addShapelessRecipe(result, parts);
    }

    private static boolean usable(ItemStack result, Object... parts) {
        if (!Content.recipes || !Content.available(result)) return false;
        for (Object part : parts) if (part instanceof Item item && !Content.active(item)) return false;
        return true;
    }

    private static void arrows() {
        Object[] tips = { null, Items.flint, Items.flint, CommonProxy.serpentTooth, CommonProxy.hydraFang };
        Object[] tails = { null, CommonProxy.birdFeather, CommonProxy.amphithereFeather, "scaleSeaSerpent",
            Blocks.waterlily };
        for (Item scale : CommonProxy.serpentScales)
            if (Content.serpents) OreDictionary.registerOre("scaleSeaSerpent", scale);
        boolean[] active = { Content.dragons, Content.birds, Content.amphitheres, Content.serpents, Content.hydras };
        for (EntityGearArrow.Kind kind : EntityGearArrow.Kind.values()) {
            int i = kind.ordinal();
            kind.item = add(kind.name, new Item(), active[i]);
            if (i == 0) shapeless(new ItemStack(kind.item, 5), DragonItems.bone, witherShard);
            else shaped(
                new ItemStack(kind.item, 4),
                new String[] { "X", "#", "Y" },
                'X',
                tips[i],
                '#',
                "stickWood",
                'Y',
                tails[i]);
            if (Content.active(kind.item))
                BlockDispenser.dispenseBehaviorRegistry.putObject(kind.item, new Archery.Dispense(kind));
        }
    }

    private static void chitin() {
        for (int i = 0; i < 2; i++) {
            String name = "myrmex_" + (i == 1 ? "jungle" : "desert") + "_";
            Item chitin = MyrmexItems.chitin[i];
            ToolMaterial m = material("CHITIN_" + i, 3, 600, 6, 1, 8, chitin);
            Item[] tools = GearTools.set(m, WeaponPerk.CHITIN);
            for (int j = 0; j < tools.length; j++) {
                add(name + GearTools.NAMES[j], tools[j], Content.myrmex);
                shaped(new ItemStack(tools[j]), GearTools.PATTERNS[j], '#', chitin, 'H', CommonProxy.witherbone);
            }
            Item venom = add(name + "sword_venom", new GearTools.Sword(m, 4, WeaponPerk.CHITIN), Content.myrmex);
            shaped(
                new ItemStack(venom),
                new String[] { "V", "C", "B" },
                'V',
                MyrmexItems.stinger,
                'C',
                chitin,
                'B',
                CommonProxy.witherbone);
        }
    }

    /** Recipes and dispensers for items that were there before. */
    private static void extras() {
        ItemStack meal = new ItemStack(Items.dye, 5, 15);
        for (Item skull : new Item[] { CommonProxy.amphithereSkull, CommonProxy.cockatriceSkull, CommonProxy.birdSkull,
            CommonProxy.trollSkull, CommonProxy.hydraSkull, CommonProxy.serpentSkull, CommonProxy.skull,
            DragonItems.skull[0], DragonItems.skull[1], DragonItems.skull[2], CommonProxy.trollTusk })
            shapeless(meal, skull);
        // Crafting a bound crystal alone clears it.
        for (Item crystal : DragonItems.crystal) shapeless(new ItemStack(crystal), crystal);
        if (Content.active(CommonProxy.scales)) CommonProxy.scales.setPotionEffect("+0-1+2+3+13");
    }

    /** Wither skeletons leave a Witherbone now and then. */
    public static final class Bones {

        @SubscribeEvent
        public void drops(LivingDropsEvent event) {
            if (!Content.skeletonWitherbones || !(event.entityLiving instanceof EntitySkeleton s)
                || s.getSkeletonType() != 1
                || s.getRNG()
                    .nextInt(2) == 0)
                return;
            event.drops.add(new EntityItem(s.worldObj, s.posX, s.posY, s.posZ, new ItemStack(CommonProxy.witherbone)));
        }
    }
}
