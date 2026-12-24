package industries.angelic.mobrewindiceandfire;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import cpw.mods.fml.common.registry.EntityRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.entity.Chains;
import industries.angelic.mobrewindiceandfire.entity.EntityChainTie;

/** Silver, copper and sapphire. */
public final class Materials {

    public static Item sapphire, silverIngot, silverNugget, rawSilver, copperIngot, copperNugget;
    public static Block silverOre, silverBlock, rawSilverBlock, copperOre, copperBlock, sapphireOre, sapphireBlock;

    private Materials() {}

    static void register() {
        sapphire = item("sapphire_gem", "gemSapphire", Content.sapphire);
        sapphire.setTextureName(CommonProxy.ID + ":sapphire");
        silverIngot = item("silver_ingot", "ingotSilver", Content.silver);
        silverNugget = item("silver_nugget", "nuggetSilver", Content.silver);
        rawSilver = item("raw_silver", "rawSilver", Content.silver);
        copperIngot = item("copper_ingot", "ingotCopper", Content.copper);
        copperNugget = item("copper_nugget", "nuggetCopper", Content.copper);

        silverOre = block("silver_ore", "oreSilver", new Ore(rawSilver, 0), 3, 5, 1, Content.silver);
        rawSilverBlock = block("raw_silver_block", "blockRawSilver", new Storage(), 3, 8.4F, 1, Content.silver);
        silverBlock = block("silver_block", "blockSilver", new Storage(), 3, 8.4F, 1, Content.silver);
        copperOre = block("copper_ore", "oreCopper", new Ore(null, 0), 3, 5, 1, Content.copper);
        copperBlock = block("copper_block", "blockCopper", new Storage(), 3, 10, 1, Content.copper);
        sapphireOre = block("sapphire_ore", "oreSapphire", new Ore(sapphire, 3), 4, 5, 2, Content.sapphire);
        sapphireBlock = block("sapphire_block", "blockSapphire", new Storage(), 3, 10, 2, Content.sapphire);
        silverBlock.setStepSound(Block.soundTypeMetal);
        copperBlock.setStepSound(Block.soundTypeMetal);
        sapphireBlock.setStepSound(Block.soundTypeMetal);

        if (Content.recipes && Content.silver) {
            nine(silverIngot, new ItemStack(silverBlock));
            nine(silverNugget, new ItemStack(silverIngot));
            nine(rawSilver, new ItemStack(rawSilverBlock));
            GameRegistry.addSmelting(silverOre, new ItemStack(silverIngot), .35F);
            GameRegistry.addSmelting(rawSilver, new ItemStack(silverIngot), .7F);
        }
        if (Content.recipes && Content.copper) {
            nine(copperIngot, new ItemStack(copperBlock));
            nine(copperNugget, new ItemStack(copperIngot));
            GameRegistry.addSmelting(copperOre, new ItemStack(copperIngot), .7F);
        }
        if (Content.recipes && Content.sapphire) {
            nine(sapphire, new ItemStack(sapphireBlock));
            GameRegistry.addSmelting(sapphireOre, new ItemStack(sapphire), .35F);
        }
        gear("silver", silverIngot, silverNugget, 460, 11, 1, 18, 15, new int[] { 2, 5, 4, 1 }, 20, Content.silver);
        gear("copper", copperIngot, copperNugget, 300, .7F, 0, 10, 10, new int[] { 2, 4, 3, 1 }, 15, Content.copper);
    }

    static void registerChains() {
        Item chain = CommonProxy.item("chain", new Chains.Line(false));
        Item sticky = CommonProxy.item("chain_sticky", new Chains.Line(true));
        EntityRegistry
            .registerModEntity(EntityChainTie.class, "chain_tie", 70, MobRewindIceAndFire.instance, 64, 200, false);
        Chains.register(chain, sticky);
        DisabledMobs.include(Content.chains, EntityChainTie.class);
        if (!Content.allow(Content.chains, chain, sticky) || !Content.recipes) return;
        GameRegistry.addRecipe(new ShapedOreRecipe(chain, "I", "I", "I", 'I', "ingotIron"));
        GameRegistry.addRecipe(new ShapelessOreRecipe(sticky, "slimeball", chain));
    }

    private static Item item(String name, String ore, boolean active) {
        Item item = CommonProxy.item(name, new Item())
            .setCreativeTab(CreativeTabs.tabMaterials);
        if (Content.allow(active, item)) OreDictionary.registerOre(ore, item);
        return item;
    }

    private static Block block(String name, String ore, Block b, float hardness, float resistance, int level,
        boolean active) {
        b.setBlockName(CommonProxy.ID + "." + name)
            .setBlockTextureName(CommonProxy.ID + ":" + name)
            .setCreativeTab(CreativeTabs.tabBlock)
            .setHardness(hardness)
            .setResistance(resistance)
            .setStepSound(Block.soundTypePiston);
        b.setHarvestLevel("pickaxe", level);
        GameRegistry.registerBlock(b, name);
        if (Content.allowBlock(active, b)) OreDictionary.registerOre(ore, b);
        return b;
    }

    private static void nine(Item small, ItemStack big) {
        GameRegistry.addRecipe(big, "###", "###", "###", '#', small);
        GameRegistry.addShapelessRecipe(new ItemStack(small, 9), big);
    }

    private static void gear(String metal, Item ingot, Item nugget, int uses, float speed, float damage, int magic,
        int plates, int[] protection, int armorMagic, boolean active) {
        active &= Content.equipment;
        String ore = "ingot" + Character.toUpperCase(metal.charAt(0)) + metal.substring(1);
        boolean silver = ingot == silverIngot;
        Item.ToolMaterial tools = EnumHelper
            .addToolMaterial("MRIAF_" + metal.toUpperCase(java.util.Locale.ROOT), 2, uses, speed, damage, magic)
            .setRepairItem(new ItemStack(ingot));
        // Armor that is already worn keeps no protection when switched off.
        ItemArmor.ArmorMaterial armor = EnumHelper.addArmorMaterial(
            "MRIAF_" + metal.toUpperCase(java.util.Locale.ROOT),
            plates,
            active ? protection : new int[4],
            armorMagic);
        String[] names = { "helmet", "chestplate", "leggings", "boots" };
        String[][] patterns = { { "###", "# #" }, { "# #", "###", "###" }, { "###", "# #", "# #" }, { "# #", "# #" } };
        for (int i = 0; i < 4; i++) piece(
            "armor_" + metal + "_metal_" + names[i],
            new Plate(armor, i, metal, ore),
            ore,
            nugget,
            active,
            patterns[i]);
        piece(metal + "_sword", silver ? new ItemSword(tools) {

            @Override
            public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
                purge(stack, victim, attacker);
                return super.hitEntity(stack, victim, attacker);
            }

            @Override
            @SideOnly(Side.CLIENT)
            public void addInformation(ItemStack s, EntityPlayer p, java.util.List<String> lines, boolean advanced) {
                describe(lines);
            }
        } : new ItemSword(tools), ore, nugget, active, "#", "#", "H");
        piece(metal + "_shovel", silver ? new ItemSpade(tools) {

            @Override
            public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
                purge(stack, victim, attacker);
                return super.hitEntity(stack, victim, attacker);
            }

            @Override
            @SideOnly(Side.CLIENT)
            public void addInformation(ItemStack s, EntityPlayer p, java.util.List<String> lines, boolean advanced) {
                describe(lines);
            }
        } : new ItemSpade(tools), ore, nugget, active, "#", "H", "H");
        piece(metal + "_pickaxe", new ItemPickaxe(tools) {

            @Override
            public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
                if (silver) purge(stack, victim, attacker);
                return super.hitEntity(stack, victim, attacker);
            }

            @Override
            @SideOnly(Side.CLIENT)
            public void addInformation(ItemStack s, EntityPlayer p, java.util.List<String> lines, boolean advanced) {
                if (silver) describe(lines);
            }
        }, ore, nugget, active, "###", " H ", " H ");
        piece(metal + "_axe", new ItemAxe(tools) {

            @Override
            public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
                if (silver) purge(stack, victim, attacker);
                return super.hitEntity(stack, victim, attacker);
            }

            @Override
            @SideOnly(Side.CLIENT)
            public void addInformation(ItemStack s, EntityPlayer p, java.util.List<String> lines, boolean advanced) {
                if (silver) describe(lines);
            }
        }, ore, nugget, active, "##", "#H", " H");
        piece(metal + "_hoe", silver ? new ItemHoe(tools) {

            @Override
            public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
                purge(stack, victim, attacker);
                return super.hitEntity(stack, victim, attacker);
            }

            @Override
            @SideOnly(Side.CLIENT)
            public void addInformation(ItemStack s, EntityPlayer p, java.util.List<String> lines, boolean advanced) {
                describe(lines);
            }
        } : new ItemHoe(tools), ore, nugget, active, "##", " H", " H");
    }

    private static void piece(String name, Item item, String ore, Item nugget, boolean active, String... pattern) {
        CommonProxy.item(name, item);
        item.setCreativeTab(
            item instanceof ItemArmor || item instanceof ItemSword ? CreativeTabs.tabCombat : CreativeTabs.tabTools);
        if (!Content.allow(active, item) || !Content.recipes) return;
        Object[] recipe = new Object[pattern.length + (item instanceof ItemArmor ? 2 : 4)];
        System.arraycopy(pattern, 0, recipe, 0, pattern.length);
        recipe[pattern.length] = '#';
        recipe[pattern.length + 1] = ore;
        if (!(item instanceof ItemArmor)) {
            recipe[pattern.length + 2] = 'H';
            recipe[pattern.length + 3] = "stickWood";
        }
        GameRegistry.addRecipe(new ShapedOreRecipe(item, recipe));
        GameRegistry.addSmelting(item, new ItemStack(nugget), .1F);
    }

    /** Silver burns the undead: a second, magic blow, of which only what exceeds the first counts. */
    static void purge(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
        if (victim.worldObj.isRemote || !Content.available(stack)
            || victim.getCreatureAttribute() != EnumCreatureAttribute.UNDEAD) return;
        double damage = 3;
        for (Object o : stack.getAttributeModifiers()
            .get(SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName()))
            damage += ((AttributeModifier) o).getAmount();
        victim.attackEntityFrom(
            new EntityDamageSource("magic", attacker).setDamageBypassesArmor()
                .setMagicDamage(),
            (float) damage);
    }

    @SideOnly(Side.CLIENT)
    static void describe(java.util.List<String> lines) {
        lines.add(
            net.minecraft.util.EnumChatFormatting.GREEN
                + net.minecraft.client.resources.I18n.format("message." + CommonProxy.ID + ".silver"));
    }

    private static final class Storage extends Block {

        Storage() {
            super(Material.iron);
        }
    }

    public static final class Ore extends Block {

        private final Item gem;
        private final int experience;

        Ore(Item gem, int experience) {
            super(Material.rock);
            this.gem = gem;
            this.experience = experience;
        }

        @Override
        public Item getItemDropped(int meta, Random random, int fortune) {
            return gem == null ? super.getItemDropped(meta, random, fortune) : gem;
        }

        @Override
        public int quantityDroppedWithBonus(int fortune, Random random) {
            return gem == null || fortune == 0 ? 1 : Math.max(1, random.nextInt(fortune + 2));
        }

        @Override
        public int getExpDrop(IBlockAccess w, int meta, int fortune) {
            return experience == 0 ? 0 : MathHelper.getRandomIntegerInRange(new Random(), experience, experience + 4);
        }
    }

    public static final class Plate extends ItemArmor {

        private final String texture, ore;
        private final boolean silver;

        Plate(ArmorMaterial armor, int slot, String metal, String ore) {
            super(armor, 0, slot);
            this.ore = ore;
            silver = metal.equals("silver");
            texture = CommonProxy.ID + ":textures/models/armor/armor_"
                + metal
                + "_metal_layer_"
                + (slot == 2 ? 2 : 1)
                + ".png";
        }

        @Override
        @SideOnly(Side.CLIENT)
        public net.minecraft.client.model.ModelBiped getArmorModel(EntityLivingBase wearer, ItemStack stack, int slot) {
            return industries.angelic.mobrewindiceandfire.client.MetalArmorModel.of(silver, armorType, wearer);
        }

        @Override
        public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type) {
            return texture;
        }

        @Override
        public boolean getIsRepairable(ItemStack stack, ItemStack other) {
            for (ItemStack ingot : OreDictionary.getOres(ore))
                if (OreDictionary.itemMatches(ingot, other, false)) return true;
            return false;
        }
    }
}
