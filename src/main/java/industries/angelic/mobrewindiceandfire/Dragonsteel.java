package industries.angelic.mobrewindiceandfire;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.block.DragonForge;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

public final class Dragonsteel {

    public static final Item[] ingot = new Item[3];
    public static final Block[] brick = new Block[3], core = new Block[3], input = new Block[3];
    public static Block bone;

    private Dragonsteel() {}

    static void register() {
        GameRegistry.registerTileEntity(DragonForge.Core.class, CommonProxy.ID + ":dragonforge");
        GameRegistry.registerTileEntity(
            industries.angelic.mobrewindiceandfire.block.ForgePort.class,
            CommonProxy.ID + ":dragonforge_port");
        bone = storage("dragon_bone_block", DragonItems.bone, Content.dragons);
        for (Element e : Element.values()) {
            int i = e.ordinal();
            String forge = "dragonforge_" + e.name;
            String metal = "dragonsteel_" + e.name;
            String scales = "blockDragonScale" + e.name;
            for (int k = 0; k < 4; k++) {
                Block block = storage("dragonscale_" + e.colors[k], DragonItems.scales[4 * i + k], Content.dragon(e));
                if (Content.dragon(e)) OreDictionary.registerOre(scales, block);
            }
            brick[i] = block(forge + "_brick", new DragonForge(e, false));
            core[i] = block(forge + "_core_disabled", new DragonForge(e, true));
            input[i] = block(forge + "_input", new DragonForge(e, false));
            boolean active = Content.forge(e);
            Content.allowBlock(active, brick[i]);
            Content.allowBlock(active, core[i]);
            Content.allowBlock(active, input[i]);
            if (active && Content.recipes) {
                GameRegistry.addRecipe(
                    new ShapedOreRecipe(
                        new ItemStack(brick[i], 4),
                        "SBS",
                        "BSB",
                        "SBS",
                        'S',
                        scales,
                        'B',
                        Blocks.stonebrick));
                GameRegistry
                    .addRecipe(new ItemStack(core[i]), "BBB", "BHB", "BBB", 'B', brick[i], 'H', DragonItems.heart[i]);
                GameRegistry.addRecipe(
                    new ShapedOreRecipe(new ItemStack(input[i]), "BIB", "I I", "BIB", 'B', brick[i], 'I', "ingotIron"));
            }
            ingot[i] = CommonProxy.item(metal + "_ingot", new Item());
            Content.allow(active, ingot[i]);
            storage(metal + "_block", ingot[i], active);
            equipment(e, metal, ingot[i]);
        }
    }

    public static final class Barding extends Item {

        public final int slot, type;
        public final String layer;

        Barding(int type, int index, String part) {
            slot = 4 - index;
            this.type = type;
            layer = "armor_" + part + "_" + type;
            setMaxStackSize(1);
        }

        public int protection() {
            return switch (type) {
                case 1, 7 -> 2;
                case 2, 4 -> 3;
                case 3 -> 5;
                default -> 10;
            };
        }
    }

    static void registerBarding() {
        String[] materials = { "iron", "gold", "diamond", "silver", "dragonsteel_fire", "dragonsteel_ice", "copper",
            "dragonsteel_lightning" };
        Object[] ingredients = { "ingotIron", "ingotGold", "gemDiamond", "ingotSilver", ingot[0], ingot[1],
            "ingotCopper", ingot[2] };
        String[] parts = { "head", "neck", "body", "tail" };
        String[][] patterns = { { " ##", "###" }, { "###", " ##" }, { "###", "###", "# #" }, { "  #", "## " } };
        for (int i = 0; i < materials.length; i++) for (int j = 0; j < parts.length; j++) {
            Item item = CommonProxy
                .item("dragonarmor_" + materials[i] + "_" + parts[j], new Barding(i + 1, j, parts[j]));
            item.setCreativeTab(CreativeTabs.tabCombat);
            boolean active = Content.equipment && Content.dragons
                && (!(ingredients[i] instanceof Item bar) || Content.active(bar));
            if (Content.allow(active, item) && Content.recipes)
                GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(item), patterns[j], '#', ingredients[i]));
        }
    }

    private static Block block(String name, Block b) {
        b.setBlockName(CommonProxy.ID + "." + name)
            .setBlockTextureName(CommonProxy.ID + ":" + name)
            .setCreativeTab(CreativeTabs.tabBlock)
            .setHardness(5)
            .setResistance(30)
            .setStepSound(Block.soundTypeMetal);
        b.setHarvestLevel("pickaxe", 2);
        GameRegistry.registerBlock(b, name);
        return b;
    }

    private static Block storage(String name, Item material, boolean active) {
        Block b = block(name, new Block(Material.rock) {});
        if (!Content.allowBlock(active, b) || !Content.recipes) return b;
        GameRegistry.addRecipe(new ItemStack(b), "###", "###", "###", '#', material);
        GameRegistry.addShapelessRecipe(new ItemStack(material, 9), b);
        return b;
    }

    private static void equipment(Element e, String metal, Item bar) {
        String id = "MRIAF_DRAGONSTEEL_" + e.name();
        Item.ToolMaterial tools = EnumHelper.addToolMaterial(id, 4, 8000, 10, 21, 10)
            .setRepairItem(new ItemStack(bar));
        // In 1.7.10, 25 armor points cancel all normal damage.
        ItemArmor.ArmorMaterial armor = EnumHelper.addArmorMaterial(
            id,
            500,
            Content.equipment && Content.forge(e) ? new int[] { 4, 8, 6, 4 } : new int[4],
            10);
        gear(metal + "_helmet", new Plate(armor, 0, metal, bar), bar, "###", "# #");
        gear(metal + "_chestplate", new Plate(armor, 1, metal, bar), bar, "# #", "###", "###");
        gear(metal + "_leggings", new Plate(armor, 2, metal, bar), bar, "###", "# #", "# #");
        gear(metal + "_boots", new Plate(armor, 3, metal, bar), bar, "# #", "# #");
        gear(metal + "_sword", new ItemSword(tools) {

            @Override
            public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
                if (Content.available(stack) && !victim.worldObj.isRemote) switch (e) {
                    case FIRE -> victim.setFire(15);
                    case ICE -> {
                        victim.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 300, 3));
                        victim.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 300, 2));
                    }
                    case LIGHTNING -> {
                        victim.worldObj.playSoundAtEntity(victim, "ambient.weather.thunder", 1, 1.4F);
                        victim.addVelocity(0, .45, 0);
                    }
                }
                return super.hitEntity(stack, victim, attacker);
            }
        }, bar, "#", "#", "H");
        gear(metal + "_pickaxe", new ItemPickaxe(tools) {}, bar, "###", " H ", " H ");
        gear(metal + "_axe", new ItemAxe(tools) {}, bar, "##", "#H", " H");
        gear(metal + "_shovel", new ItemSpade(tools), bar, "#", "H", "H");
        gear(metal + "_hoe", new ItemHoe(tools), bar, "##", " H", " H");
    }

    private static void gear(String name, Item item, Item bar, String... pattern) {
        CommonProxy.item(name, item);
        item.setCreativeTab(
            item instanceof ItemArmor || item instanceof ItemSword ? CreativeTabs.tabCombat : CreativeTabs.tabTools);
        if (Content.allow(Content.equipment && Content.active(bar), item) && Content.recipes)
            GameRegistry.addRecipe(new ItemStack(item), pattern, '#', bar, 'H', CommonProxy.witherbone);
    }

    static final class Plate extends ItemArmor {

        private final String texture;
        private final int element;
        private final Item material;

        Plate(ArmorMaterial armor, int slot, String metal, Item bar) {
            super(armor, 0, slot);
            texture = CommonProxy.ID + ":textures/models/armor/armor_" + metal + (slot == 2 ? "_legs" : "") + ".png";
            material = bar;
            element = metal.endsWith("_fire") ? 0 : metal.endsWith("_ice") ? 1 : 2;
        }

        @Override
        @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
        public void addInformation(ItemStack stack, net.minecraft.entity.player.EntityPlayer p,
            java.util.List<String> lines, boolean advanced) {
            CreatureArmor.describeResistance(armorType, lines);
        }

        @Override
        @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
        public net.minecraft.client.model.ModelBiped getArmorModel(EntityLivingBase wearer, ItemStack stack, int slot) {
            return industries.angelic.mobrewindiceandfire.client.EquipmentModel.steel(element, armorType, wearer);
        }

        @Override
        public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type) {
            return texture;
        }

        @Override
        public boolean getIsRepairable(ItemStack stack, ItemStack other) {
            return other.getItem() == material;
        }
    }
}
