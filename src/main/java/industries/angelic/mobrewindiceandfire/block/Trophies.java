package industries.angelic.mobrewindiceandfire.block;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Dragonsteel;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntitySeaSerpent;

/** Building blocks made of dragon bones and sea serpent scales. */
public final class Trophies {

    private Trophies() {}

    public static void register() {
        Block wall = finish(new Wall(Dragonsteel.bone), "dragon_bone_wall");
        if (Content.allowBlock(Content.dragons, wall) && Content.recipes)
            GameRegistry.addRecipe(new ItemStack(wall), "BBB", "BBB", 'B', DragonItems.bone);
        for (int i = 0; i < CommonProxy.serpentScales.length; i++) {
            String color = EntitySeaSerpent.COLORS[i];
            Item scale = CommonProxy.serpentScales[i];
            Block block = finish(new Block(Material.rock) {}, "sea_serpent_scale_block_" + color);
            block.setBlockTextureName(CommonProxy.ID + ":serpentscale_" + color);
            if (!Content.allowBlock(Content.serpents, block) || !Content.recipes) continue;
            GameRegistry.addRecipe(new ItemStack(block), "###", "###", "###", '#', scale);
            GameRegistry.addShapelessRecipe(new ItemStack(scale, 9), block);
        }
    }

    private static Block finish(Block b, String name) {
        b.setBlockName(CommonProxy.ID + "." + name)
            .setCreativeTab(CreativeTabs.tabBlock)
            .setStepSound(Block.soundTypeStone);
        b.setHarvestLevel("pickaxe", 2);
        tough(b);
        GameRegistry.registerBlock(b, name);
        return b;
    }

    /** As hard as the original's. Explosions here count three fifths of the given resistance. */
    public static Block tough(Block b) {
        return b.setHardness(30)
            .setResistance(833);
    }

    /** Lies along the side it is placed on. */
    public static final class Bones extends BlockRotatedPillar {

        public Bones() {
            super(Material.rock);
        }

        @Override
        @SideOnly(Side.CLIENT)
        protected IIcon getSideIcon(int meta) {
            return blockIcon;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister icons) {
            field_150164_N = icons.registerIcon(getTextureName());
            blockIcon = icons.registerIcon(getTextureName() + "_side");
        }

        @Override
        public boolean canEntityDestroy(IBlockAccess w, int x, int y, int z, Entity by) {
            return !(by instanceof EntityIafDragon);
        }
    }

    private static final class Wall extends BlockWall {

        Wall(Block bones) {
            super(bones);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(int side, int meta) {
            return Dragonsteel.bone.getIcon(side, 0);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void getSubBlocks(Item item, CreativeTabs tab, List<ItemStack> list) {
            list.add(new ItemStack(item));
        }

        @Override
        public int damageDropped(int meta) {
            return 0;
        }

        @Override
        public boolean canEntityDestroy(IBlockAccess w, int x, int y, int z, Entity by) {
            return !(by instanceof EntityIafDragon);
        }
    }
}
