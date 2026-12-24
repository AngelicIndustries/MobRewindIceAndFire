package industries.angelic.mobrewindiceandfire;

import java.util.function.Function;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

import cpw.mods.fml.common.registry.EntityRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.behavioral.entity.ItemMobSpawnEgg;
import industries.angelic.behavioral.entity.MobLocomotion;
import industries.angelic.behavioral.host.Replacements;
import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;
import industries.angelic.mobrewindiceandfire.entity.EntityAmphithere;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatrice;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatriceEgg;
import industries.angelic.mobrewindiceandfire.entity.EntityDragonRemains;
import industries.angelic.mobrewindiceandfire.entity.EntityDread;
import industries.angelic.mobrewindiceandfire.entity.EntityDreadHorse;
import industries.angelic.mobrewindiceandfire.entity.EntityDreadLich;
import industries.angelic.mobrewindiceandfire.entity.EntityDreadSkull;
import industries.angelic.mobrewindiceandfire.entity.EntityGhost;
import industries.angelic.mobrewindiceandfire.entity.EntityHippocampus;
import industries.angelic.mobrewindiceandfire.entity.EntityHippogryph;
import industries.angelic.mobrewindiceandfire.entity.EntityHydra;
import industries.angelic.mobrewindiceandfire.entity.EntityHydraBreath;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragonEgg;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmexEgg;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;
import industries.angelic.mobrewindiceandfire.entity.EntitySeaSerpent;
import industries.angelic.mobrewindiceandfire.entity.EntitySerpentBubble;
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianBird;
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianFeather;
import industries.angelic.mobrewindiceandfire.entity.EntityTroll;
import industries.angelic.mobrewindiceandfire.entity.EntityTrollStatue;
import industries.angelic.mobrewindiceandfire.entity.HitPart;

public class CommonProxy implements cpw.mods.fml.common.network.IGuiHandler {

    public static final String ID = MobRewindIceAndFire.MODID;
    public static Item amphithereFeather, amphithereSkull, cockatriceEye, cockatriceSkull, witherbone, birdFeather,
        birdSkull, rottenEgg;
    public static Item ectoplasm, ghostIngot, manuscript, trollTusk, trollSkull, statue;
    public static final Item[] trollLeather = new Item[EntityTroll.TYPES.length];
    public static final Item[] trollWeapons = new Item[EntityTroll.WEAPONS.length];
    public static Item dreadShard, dreadKey, dreadSword, knightSword, lichStaff;
    public static Item hydraHeart, hydraFang, hydraSkull;
    public static Item serpentTooth, serpentSkull;
    public static final Item[] serpentScales = new Item[EntitySeaSerpent.COLORS.length];
    public static Item dust, wings, fin, talon, egg, scales, skull;
    public static final Item[] GRYPH_ARMOR = new Item[3];

    /** Particles that only the client knows how to draw. */
    public enum Effect {
        FROST,
        BLOOD,
        BUBBLE,
        JUMPSCARE
    }

    public void effect(Effect kind, net.minecraft.entity.Entity source, double x, double y, double z) {}

    /** The dust a pixie of this color sheds. */
    public void sparkle(net.minecraft.world.World w, int color, double x, double y, double z) {}

    public void preInit() {
        MobLocomotion.protectPackage("industries.angelic.mobrewindiceandfire.entity");
        register(Content.pixies, 0, "pixie", EntityPixie.class, EntityPixie::new, 0xff8ed1, 0x70e4ff);
        register(
            Content.hippocampi,
            1,
            "hippocampus",
            EntityHippocampus.class,
            EntityHippocampus::new,
            0x337eb7,
            0xd6e8d2);
        register(
            Content.hippogryphs,
            2,
            "hippogryph",
            EntityHippogryph.class,
            EntityHippogryph::new,
            0x724526,
            0xf3e3c4);
        register(
            Content.amphitheres,
            3,
            "amphithere",
            EntityAmphithere.class,
            EntityAmphithere::new,
            0x368b56,
            0xf8ca38);
        register(
            Content.cockatrices,
            4,
            "cockatrice",
            EntityCockatrice.class,
            EntityCockatrice::new,
            0xf3db86,
            0xa63823);
        register(
            Content.birds,
            5,
            "stymphalian_bird",
            EntityStymphalianBird.class,
            EntityStymphalianBird::new,
            0x604236,
            0xe88e44);
        EntityRegistry.registerModEntity(
            EntityCockatriceEgg.class,
            "cockatrice_egg",
            6,
            MobRewindIceAndFire.instance,
            64,
            1,
            true);
        EntityRegistry.registerModEntity(
            EntityStymphalianFeather.class,
            "stymphalian_feather",
            7,
            MobRewindIceAndFire.instance,
            64,
            1,
            true);
        amphithereFeather = item("amphithere_feather", new Item());
        amphithereSkull = item("amphithere_skull", new SkullItem("amphithere"));
        cockatriceEye = item("cockatrice_eye", new Item());
        cockatriceSkull = item("cockatrice_skull", new SkullItem("cockatrice"));
        witherbone = item("witherbone", new Item());
        birdFeather = item("stymphalian_bird_feather", new Item());
        birdSkull = item("stymphalian_skull", new SkullItem("stymphalian"));
        rottenEgg = item("rotten_egg", new RottenEgg());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(rottenEgg);
        register(Content.ghosts, 8, "ghost", EntityGhost.class, EntityGhost::new, 0x91b9bb, 0xf2f1fa);
        register(Content.trolls, 9, "troll", EntityTroll.class, EntityTroll::new, 0x666457, 0x95b256);
        EntityRegistry
            .registerModEntity(EntityTrollStatue.class, "troll_statue", 10, MobRewindIceAndFire.instance, 96, 3, false);
        ectoplasm = item("ectoplasm", new Item());
        ghostIngot = item("ghost_ingot", new Item());
        manuscript = item("manuscript", new Item());
        trollTusk = item("troll_tusk", new Item());
        trollSkull = item("troll_skull", new SkullItem("troll"));
        statue = item("stone_statue", new StatueItem());
        for (int i = 0; i < trollLeather.length; i++)
            trollLeather[i] = item("troll_leather_" + EntityTroll.TYPES[i], new Item());
        for (int i = 0; i < trollWeapons.length; i++) {
            trollWeapons[i] = item("troll_weapon_" + EntityTroll.WEAPONS[i], new TrollWeapon(i))
                .setTextureName(ID + ":troll_tusk");
        }
        industries.angelic.mobrewindiceandfire.block.GraveyardSoil.register();
        industries.angelic.mobrewindiceandfire.block.GhostChest.register();
        register(
            Content.dread,
            11,
            "dread_thrall",
            EntityDread.Thrall.class,
            EntityDread.Thrall::new,
            0x475569,
            0x72dfff);
        register(Content.dread, 12, "dread_ghoul", EntityDread.Ghoul.class, EntityDread.Ghoul::new, 0x50483f, 0x72dfff);
        register(Content.dread, 13, "dread_beast", EntityDread.Beast.class, EntityDread.Beast::new, 0x463c36, 0x72dfff);
        register(
            Content.dread,
            14,
            "dread_scuttler",
            EntityDread.Scuttler.class,
            EntityDread.Scuttler::new,
            0x27213a,
            0x72dfff);
        register(Content.dread, 15, "dread_lich", EntityDreadLich.class, EntityDreadLich::new, 0x20304a, 0x72dfff);
        register(
            Content.dread,
            16,
            "dread_knight",
            EntityDread.Knight.class,
            EntityDread.Knight::new,
            0x131d27,
            0x72dfff);
        register(Content.dread, 17, "dread_horse", EntityDreadHorse.class, EntityDreadHorse::new, 0x434443, 0x72dfff);
        EntityRegistry.registerModEntity(
            EntityDreadSkull.class,
            "dread_lich_skull",
            18,
            MobRewindIceAndFire.instance,
            80,
            1,
            true);
        dreadShard = item("dread_shard", new Item());
        dreadKey = item("dread_key", new Item());
        industries.angelic.mobrewindiceandfire.block.Mausoleum.register();
        industries.angelic.mobrewindiceandfire.block.DreadStone.register();
        dreadSword = item("dread_sword", new GearTools.Sword(Gear.dread("DREAD", 100, 1, 0), 4, WeaponPerk.NONE));
        knightSword = item(
            "dread_knight_sword",
            new GearTools.Sword(Gear.dread("DREAD_KNIGHT", 1200, 13, 10), 16, WeaponPerk.NONE));
        lichStaff = item("lich_staff", new LichStaff());
        HitPart.registerBounds();
        // One short-range scan for the smaller bodies, including parts across a chunk boundary.
        industries.angelic.behavioral.entity.body.MultipartRegistry.register(
            EntityLiving.class,
            9,
            mob -> mob instanceof HitPart.Owner && !(mob instanceof EntitySeaSerpent)
                && !(mob instanceof EntityIafDragon)
                && mob.getParts() != null ? java.util.Arrays.asList(mob.getParts())
                    : java.util.Collections.emptyList());
        register(Content.hydras, 19, "hydra", EntityHydra.class, EntityHydra::new, 0x315b30, 0xa8a970);
        EntityRegistry
            .registerModEntity(EntityHydraBreath.class, "hydra_breath", 20, MobRewindIceAndFire.instance, 80, 1, true);
        hydraHeart = item("hydra_heart", new HydraHeart());
        hydraFang = item("hydra_fang", new Item());
        hydraSkull = item("hydra_skull", new SkullItem("hydra"));
        register(
            Content.serpents,
            21,
            "sea_serpent",
            EntitySeaSerpent.class,
            EntitySeaSerpent::new,
            0x1b4377,
            0xb3e0ee);
        EntityRegistry.registerModEntity(
            EntitySerpentBubble.class,
            "sea_serpent_bubble",
            22,
            MobRewindIceAndFire.instance,
            96,
            1,
            true);
        industries.angelic.behavioral.entity.body.MultipartRegistry
            .register(EntitySeaSerpent.class, 36, s -> java.util.Arrays.asList(s.getParts()));
        GameRegistry.registerWorldGenerator(new industries.angelic.mobrewindiceandfire.block.OceanEncounter(), 18);
        serpentTooth = item("sea_serpent_tooth", new Item());
        serpentSkull = item("seaserpent_skull", new SkullItem("seaserpent"));
        for (int i = 0; i < serpentScales.length; i++)
            serpentScales[i] = item("sea_serpent_scales_" + EntitySeaSerpent.COLORS[i], new Item());
        MyrmexItems.register();
        register(
            Content.myrmex,
            23,
            "myrmex_worker",
            EntityMyrmex.Worker.class,
            EntityMyrmex.Worker::new,
            0x976039,
            0xcbab76);
        register(
            Content.myrmex,
            24,
            "myrmex_soldier",
            EntityMyrmex.Soldier.class,
            EntityMyrmex.Soldier::new,
            0x976039,
            0xae713f);
        register(
            Content.myrmex,
            25,
            "myrmex_royal",
            EntityMyrmex.Royal.class,
            EntityMyrmex.Royal::new,
            0x976039,
            0x6f993d);
        register(
            Content.myrmex,
            26,
            "myrmex_sentinel",
            EntityMyrmex.Sentinel.class,
            EntityMyrmex.Sentinel::new,
            0x976039,
            0x67462e);
        register(
            Content.myrmex,
            27,
            "myrmex_queen",
            EntityMyrmex.Queen.class,
            EntityMyrmex.Queen::new,
            0x976039,
            0xca9f59);
        register(
            Content.myrmex,
            28,
            "myrmex_swarmer",
            EntityMyrmex.Swarmer.class,
            EntityMyrmex.Swarmer::new,
            0x976039,
            0x87d097);
        EntityRegistry
            .registerModEntity(EntityMyrmexEgg.class, "myrmex_egg", 29, MobRewindIceAndFire.instance, 64, 2, true);
        GameRegistry.registerWorldGenerator(new industries.angelic.mobrewindiceandfire.block.MyrmexNest(), 19);
        EntityRegistry.registerModEntity(
            EntityDragonRemains.class,
            "dragon_remains",
            34,
            MobRewindIceAndFire.instance,
            128,
            2,
            true);
        industries.angelic.behavioral.entity.body.MultipartRegistry
            .register(EntityDragonRemains.class, 48, d -> java.util.Arrays.asList(d.getParts()));
        Materials.register();
        industries.angelic.mobrewindiceandfire.block.CoinPile.register();
        industries.angelic.mobrewindiceandfire.block.Lily.register();
        industries.angelic.mobrewindiceandfire.block.Podium.register();
        GameRegistry.registerWorldGenerator(new industries.angelic.mobrewindiceandfire.block.MaterialVeins(), 15);
        DragonItems.register();
        industries.angelic.mobrewindiceandfire.block.FrozenEgg.register();
        Dragonsteel.register();
        industries.angelic.mobrewindiceandfire.block.Trophies.register();
        Dragonsteel.registerBarding();
        CreatureArmor.register();
        Blindfold.register();
        cpw.mods.fml.common.network.NetworkRegistry.INSTANCE.registerGuiHandler(MobRewindIceAndFire.instance, this);
        industries.angelic.mobrewindiceandfire.block.DragonBlocks.register();
        industries.angelic.mobrewindiceandfire.block.DragonNest.register();
        EntityRegistry
            .registerModEntity(EntityIafDragonEgg.class, "dragon_egg", 30, MobRewindIceAndFire.instance, 80, 2, true);
        industries.angelic.behavioral.entity.body.MultipartRegistry
            .register(EntityIafDragon.class, 48, d -> java.util.Arrays.asList(d.getParts()));
        register(
            Content.fire,
            31,
            "fire_dragon",
            EntityIafDragon.FireDragon.class,
            EntityIafDragon.FireDragon::new,
            0x943530,
            0xf7893f);
        register(
            Content.ice,
            32,
            "ice_dragon",
            EntityIafDragon.IceDragon.class,
            EntityIafDragon.IceDragon::new,
            0xaedeee,
            0x5877a5);
        register(
            Content.lightning,
            33,
            "lightning_dragon",
            EntityIafDragon.LightningDragon.class,
            EntityIafDragon.LightningDragon::new,
            0x574682,
            0x71d6e8);
        EntityRegistry.registerModEntity(
            industries.angelic.mobrewindiceandfire.entity.EntityDragonCharge.class,
            "dragon_charge",
            40,
            MobRewindIceAndFire.instance,
            160,
            3,
            true);
        Replacements.own(ID + ".troll", EntityTroll.class, EntityTroll.BEHAVIOR);
        Replacements.own(ID + ".hydra", EntityHydra.class, EntityHydra.BEHAVIOR);
        Replacements.own(ID + ".dread_thrall", EntityDread.Thrall.class, EntityDread.MELEE);
        Replacements.own(ID + ".dread_ghoul", EntityDread.Ghoul.class, EntityDread.GHOUL);
        Replacements.own(ID + ".dread_beast", EntityDread.Beast.class, EntityDread.MELEE);
        Replacements.own(ID + ".dread_scuttler", EntityDread.Scuttler.class, EntityDread.MELEE);
        Replacements.own(ID + ".dread_knight", EntityDread.Knight.class, EntityDread.Knight.BEHAVIOR);
        Replacements.own(ID + ".dread_lich", EntityDreadLich.class, EntityDreadLich.BEHAVIOR);
        Replacements.own(ID + ".dread_horse", EntityDreadHorse.class, EntityDreadHorse.BEHAVIOR);
        Replacements.own(ID + ".myrmex", EntityMyrmex.class, EntityMyrmex.BEHAVIOR);
        Replacements.own(ID + ".sea_serpent", EntitySeaSerpent.class, EntitySeaSerpent.BEHAVIOR);
        dust = item("pixie_dust", new GearItems.PixieDust());
        wings = item("pixie_wings", new Item());
        fin = item("hippocampus_fin", new Item());
        talon = item("hippogryph_talon", new Item());
        egg = item("hippogryph_egg", new GryphEgg());
        scales = item("shiny_scales", new Item());
        skull = item("hippogryph_skull", new SkullItem("hippogryph"));
        String[] metals = { "iron", "gold", "diamond" };
        Item[] horse = { Items.iron_horse_armor, Items.golden_horse_armor, Items.diamond_horse_armor };
        for (int i = 0; i < metals.length; i++) {
            GRYPH_ARMOR[i] = item(metals[i] + "_hippogryph_armor", new Item().setMaxStackSize(1));
            if (Content.allow(Content.hippogryphs && Content.equipment, GRYPH_ARMOR[i]) && Content.recipes)
                GameRegistry.addRecipe(new ItemStack(GRYPH_ARMOR[i]), "FDF", 'F', Items.feather, 'D', horse[i]);
        }
        PixieHomes.register();
        RideKeys.register();
        Materials.registerChains();
        Content.allow(Content.amphitheres, amphithereFeather, amphithereSkull);
        Content.allow(Content.cockatrices, cockatriceEye, cockatriceSkull, rottenEgg);
        Content.allow(Content.enabled, witherbone);
        Content.allow(Content.birds, birdFeather, birdSkull);
        Content.allow(Content.ghosts, ectoplasm, ghostIngot);
        Content.allow(Content.ghosts || Content.dread || Content.hydras || Content.dragons, manuscript);
        Content.allow(Content.trolls, trollTusk, trollSkull, statue);
        Content.allow(Content.trolls, trollLeather);
        Content.allow(Content.trolls && Content.equipment, trollWeapons);
        Content.allow(Content.dread, dreadShard, dreadKey);
        Content.allow(Content.dread && Content.equipment, dreadSword, knightSword, lichStaff);
        Content.allow(Content.hydras, hydraHeart, hydraFang, hydraSkull);
        Content.allow(Content.serpents, serpentTooth, serpentSkull);
        Content.allow(Content.serpents, serpentScales);
        Content.allow(Content.pixies, dust, wings);
        Content.allow(Content.hippocampi, fin, scales);
        Content.allow(Content.hippogryphs, talon, egg, skull);
        Gear.register();
        Creatures.register();
        DisabledMobs.include(Content.cockatrices, EntityCockatriceEgg.class);
        DisabledMobs.include(Content.birds, EntityStymphalianFeather.class);
        DisabledMobs.include(Content.trolls, EntityTrollStatue.class);
        DisabledMobs.include(Content.dread, EntityDreadSkull.class);
        DisabledMobs.include(Content.hydras, EntityHydraBreath.class);
        DisabledMobs.include(Content.serpents, EntitySerpentBubble.class);
        DisabledMobs.include(Content.myrmex, EntityMyrmexEgg.class);
        DisabledMobs.include(Content.dragons, industries.angelic.mobrewindiceandfire.entity.EntityDragonCharge.class);
        DisabledMobs.install();
    }

    static Item item(String name, Item item) {
        item.setUnlocalizedName(ID + "." + name)
            .setTextureName(ID + ":" + name)
            .setCreativeTab(CreativeTabs.tabMisc);
        GameRegistry.registerItem(item, name);
        return item;
    }

    private static void register(boolean active, int id, String name, Class<? extends EntityLiving> type,
        Function<World, ? extends EntityLiving> factory, int shell, int spots) {
        EntityRegistry.registerModEntity(type, name, id, MobRewindIceAndFire.instance, 128, 1, true);
        DisabledMobs.include(active, type);
        boolean available = active && Content.spawnEggs;
        ItemMobSpawnEgg egg = new ItemMobSpawnEgg(
            ID,
            name,
            shell,
            spots,
            factory,
            () -> available && Content.active((Item) Item.itemRegistry.getObject(ID + ":spawn_egg_" + name))
                && DepEnsurerAPI.isPresent(ID, "dragons"));
        egg.setUnlocalizedName(ID + ".spawn_egg_" + name);
        GameRegistry.registerItem(egg, "spawn_egg_" + name);
        Content.allow(available, egg);
        egg.registerDispenserBehavior();
    }

    /** On the client, tells how long an entity stays frozen, or that it no longer is. */
    public void frozen(int id, int ticks) {}

    /** On the client, a mote of breath on its way from here to where the dragon aims, or adrift without a dragon. */
    public void breath(EntityIafDragon dragon, EntityIafDragon.Element element, double x, double y, double z) {}

    /** On the client, bits of the ground block at this height, thrown up from its top. */
    public void dust(net.minecraft.world.World w, double x, int y, double z, int count) {}

    private static void brains() {
        Replacements.own(ID + ".stymphalian_bird", EntityStymphalianBird.class, EntityStymphalianBird.BEHAVIOR);
        Replacements.own(ID + ".ghost", EntityGhost.class, EntityGhost.BEHAVIOR);
        Replacements.own(ID + ".pixie", EntityPixie.class, EntityPixie.BEHAVIOR);
        Replacements.own(ID + ".hippogryph", EntityHippogryph.class, EntityHippogryph.BEHAVIOR);
        Replacements.own(ID + ".amphithere", EntityAmphithere.class, EntityAmphithere.BEHAVIOR);
        Replacements.own(ID + ".hippocampus", EntityHippocampus.class, EntityHippocampus.BEHAVIOR);
        Replacements.own(ID + ".cockatrice", EntityCockatrice.class, EntityCockatrice.BEHAVIOR);
        Replacements.own(ID + ".fire_dragon", EntityIafDragon.FireDragon.class, EntityIafDragon.BEHAVIOR);
        Replacements.own(ID + ".ice_dragon", EntityIafDragon.IceDragon.class, EntityIafDragon.BEHAVIOR);
        Replacements.own(ID + ".lightning_dragon", EntityIafDragon.LightningDragon.class, EntityIafDragon.BEHAVIOR);
    }

    /** A small blue flame. */
    public void dreadFlame(net.minecraft.world.World w, double x, double y, double z) {}

    public void init() {
        industries.angelic.mobrewindiceandfire.world.Loot.register();
        brains();
        Reactions.install();
        industries.angelic.mobrewindiceandfire.entity.Scribe.register();
        Frozen.install();
        if (!Content.naturalSpawns) return;
        for (BiomeGenBase biome : BiomeGenBase.getBiomeGenArray()) {
            if (biome == null) continue;
            if (Content.dread && Config.lichWeight > 0
                && Config.lichChance > 0
                && BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SNOWY)
                && !BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.WATER))
                EntityRegistry
                    .addSpawn(EntityDreadLich.class, Config.lichWeight, 1, 1, EnumCreatureType.monster, biome);
            if (Content.trolls && Config.trollWeight > 0
                && (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.FOREST)
                    || BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.MOUNTAIN)
                    || BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SNOWY)))
                EntityRegistry.addSpawn(EntityTroll.class, Config.trollWeight, 1, 3, EnumCreatureType.monster, biome);
            if (Content.amphitheres && Config.amphithereWeight > 0
                && BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.JUNGLE))
                EntityRegistry
                    .addSpawn(EntityAmphithere.class, Config.amphithereWeight, 1, 3, EnumCreatureType.creature, biome);
            if (Content.cockatrices && Config.cockatriceWeight > 0
                && BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SAVANNA))
                EntityRegistry
                    .addSpawn(EntityCockatrice.class, Config.cockatriceWeight, 1, 2, EnumCreatureType.creature, biome);
            if (Content.hippogryphs && Config.mountainWeight > 0 && Habitat.hills(biome)) EntityRegistry
                .addSpawn(EntityHippogryph.class, Config.mountainWeight, 1, 2, EnumCreatureType.creature, biome);
        }
    }

    @Override
    public Object getClientGuiElement(int id, net.minecraft.entity.player.EntityPlayer p, net.minecraft.world.World w,
        int x, int y, int z) {
        return null;
    }

    @Override
    public Object getServerGuiElement(int id, net.minecraft.entity.player.EntityPlayer p, net.minecraft.world.World w,
        int x, int y, int z) {
        if (id == industries.angelic.mobrewindiceandfire.block.Podium.GUI
            && w.getTileEntity(x, y, z) instanceof industries.angelic.mobrewindiceandfire.block.Podium.Stand stand)
            return new industries.angelic.mobrewindiceandfire.block.Podium.Menu(p.inventory, stand);
        if (id == MountContainer.GUI) return MountContainer.of(p, w, x);
        return id == 0
            && w.getTileEntity(x, y, z) instanceof industries.angelic.mobrewindiceandfire.block.DragonForge.Core tile
                ? new industries.angelic.mobrewindiceandfire.block.ForgeContainer(p, tile)
                : null;
    }
}
