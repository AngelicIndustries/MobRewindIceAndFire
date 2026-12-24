package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSlab;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.oredict.ShapedOreRecipe;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;

/**
 * The stone of the dread. What the mausoleum is built of can't be broken, what a player placed can. Metadata: 4 is
 * placed by a player, the low bits are the side a face looks to.
 */
public class DreadStone extends Block {

    private static final int PLACED = 4;
    /** Set by the client. */
    public static int faceRender;

    private final boolean face;

    private DreadStone(String name, Material material) {
        super(material);
        face = name.equals("dread_stone_face");
        setUp(this, name);
        setBlockUnbreakable();
        setResistance(166666);
        setStepSound(material == Material.wood ? soundTypeWood : soundTypeStone);
    }

    private static void setUp(Block b, String name) {
        b.setBlockName(CommonProxy.ID + "." + name);
        b.setBlockTextureName(CommonProxy.ID + ":" + name);
        b.setCreativeTab(CreativeTabs.tabBlock);
    }

    private static Block add(Block b, String name) {
        GameRegistry.registerBlock(b, name);
        Content.allowBlock(Content.dread, b);
        return b;
    }

    private static Block stone(String name) {
        return add(new DreadStone(name, Material.rock), name);
    }

    public static void register() {
        Block stone = stone("dread_stone"), bricks = stone("dread_stone_bricks"),
            chiseled = stone("dread_stone_bricks_chiseled"), mossy = stone("dread_stone_bricks_mossy"),
            tile = stone("dread_stone_tile"), face = stone("dread_stone_face");
        stone("dread_stone_bricks_cracked");
        add(new DreadStone("dreadwood_planks", Material.wood), "dreadwood_planks");
        add(new Lock(), "dreadwood_planks_lock");
        Block stairs = add(new Stairs(bricks), "dread_stone_stairs");
        Slab.half = new Slab(false);
        Slab.full = new Slab(true);
        GameRegistry.registerBlock(Slab.half, SlabItem.class, "dread_stone_slab");
        GameRegistry.registerBlock(Slab.full, null, "dread_stone_double_slab");
        Content.allowBlock(Content.dread, Slab.half);
        Block torch = add(new Torch(), "dread_torch");
        DreadSpawner.register();
        if (!Content.dread || !Content.recipes) return;
        GameRegistry.addRecipe(
            new ShapedOreRecipe(
                new ItemStack(stone, 8),
                "DDD",
                "DSD",
                "DDD",
                'D',
                CommonProxy.dreadShard,
                'S',
                "stone"));
        GameRegistry.addRecipe(new ItemStack(bricks, 4), "DD", "DD", 'D', stone);
        GameRegistry.addRecipe(new ItemStack(chiseled), "D", "D", 'D', Slab.half);
        GameRegistry.addRecipe(new ItemStack(face, 8), "DDD", "DSD", "DDD", 'D', bricks, 'S', Items.skull);
        GameRegistry.addRecipe(new ItemStack(Slab.half, 6), "DDD", 'D', bricks);
        GameRegistry.addRecipe(new ItemStack(stairs, 4), "D  ", "DD ", "DDD", 'D', bricks);
        GameRegistry.addRecipe(new ItemStack(tile, 8), "DDD", "D D", "DDD", 'D', bricks);
        GameRegistry.addShapelessRecipe(new ItemStack(mossy), Blocks.vine, bricks);
        GameRegistry.addRecipe(
            new ShapedOreRecipe(new ItemStack(torch, 4), "D", "S", 'D', CommonProxy.dreadShard, 'S', "stickWood"));
    }

    public static boolean is(Block b) {
        return b instanceof DreadStone || b instanceof Stairs || b instanceof Slab;
    }

    @Override
    public float getBlockHardness(World w, int x, int y, int z) {
        return (w.getBlockMetadata(x, y, z) & PLACED) == 0 ? -1 : 8;
    }

    // Any tool will do, and none is faster than another by more than its speed.
    @Override
    public boolean canHarvestBlock(EntityPlayer p, int meta) {
        return true;
    }

    @Override
    public int onBlockPlaced(World w, int x, int y, int z, int side, float dx, float dy, float dz, int meta) {
        return PLACED;
    }

    @Override
    public void onBlockPlacedBy(World w, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (face) w.setBlockMetadataWithNotify(
            x,
            y,
            z,
            PLACED | MathHelper.floor_double(placer.rotationYaw / 90 + 2.5) & 3,
            2);
    }

    @Override
    public boolean canEntityDestroy(IBlockAccess w, int x, int y, int z, Entity by) {
        return false;
    }

    @Override
    public boolean canCreatureSpawn(EnumCreatureType type, IBlockAccess w, int x, int y, int z) {
        return false;
    }

    @Override
    public int getRenderType() {
        return face ? faceRender : 0;
    }

    /** The keyhole in the gate. A key takes the wood around it away. */
    private static final class Lock extends DreadStone {

        Lock() {
            super("dreadwood_planks_lock", Material.wood);
        }

        @Override
        public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float dx, float dy,
            float dz) {
            if (w.isRemote) return true;
            ItemStack key = p.getHeldItem();
            if (key == null || key.getItem() != CommonProxy.dreadKey) {
                p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".locked"));
                return true;
            }
            if (!p.canPlayerEdit(x, y, z, side, key)) return true;
            if (!p.capabilities.isCreativeMode && --key.stackSize == 0) p.destroyCurrentEquippedItem();
            open(w, x, y, z, x, y, z);
            w.playSoundEffect(x + .5, y + .5, z + .5, "mob.zombie.metal", 1, 1);
            w.playSoundEffect(x + .5, y + .5, z + .5, "random.chestopen", 1, 2);
            return true;
        }

        private static void open(World w, int x, int y, int z, int x0, int y0, int z0) {
            int dx = x - x0, dy = y - y0, dz = z - z0;
            if (dx * dx + dy * dy + dz * dz >= 32) return;
            Block b = w.getBlock(x, y, z);
            if (!(b instanceof DreadStone) || b.getMaterial() != Material.wood) return;
            w.func_147480_a(x, y, z, false);
            for (int side = 0; side < 6; side++) open(
                w,
                x + net.minecraft.util.Facing.offsetsXForSide[side],
                y + net.minecraft.util.Facing.offsetsYForSide[side],
                z + net.minecraft.util.Facing.offsetsZForSide[side],
                x0,
                y0,
                z0);
        }
    }

    private static final class Stairs extends BlockStairs {

        Stairs(Block bricks) {
            super(bricks, 0);
            setUp(this, "dread_stone_stairs");
            setHardness(20);
            setResistance(33);
            useNeighborBrightness = true;
        }

        // The model block is unbreakable, these are not.
        @Override
        public float getExplosionResistance(Entity by) {
            return blockResistance / 5;
        }

        @Override
        public boolean canEntityDestroy(IBlockAccess w, int x, int y, int z, Entity by) {
            return !(by instanceof industries.angelic.mobrewindiceandfire.entity.EntityIafDragon);
        }
    }

    private static final class Slab extends BlockSlab {

        static Slab half, full;

        Slab(boolean both) {
            super(both, Material.rock);
            setUp(this, "dread_stone_slab");
            setBlockTextureName(CommonProxy.ID + ":dread_stone_bricks");
            if (both) setCreativeTab(null);
            else useNeighborBrightness = true;
            setHardness(10);
            setResistance(16666);
            setStepSound(soundTypeStone);
        }

        @Override
        public Item getItemDropped(int meta, Random r, int fortune) {
            return Item.getItemFromBlock(half);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public Item getItem(World w, int x, int y, int z) {
            return Item.getItemFromBlock(half);
        }

        @Override
        public String func_150002_b(int meta) {
            return getUnlocalizedName();
        }
    }

    public static final class SlabItem extends ItemSlab {

        public SlabItem(Block b) {
            super(b, Slab.half, Slab.full, false);
        }
    }

    private static final class Torch extends BlockTorch {

        Torch() {
            setUp(this, "dread_torch");
            setCreativeTab(CreativeTabs.tabDecorations);
            setHardness(0);
            setLightLevel(5 / 15F);
            setStepSound(soundTypeStone);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void randomDisplayTick(World w, int x, int y, int z, Random r) {
            int side = w.getBlockMetadata(x, y, z);
            double dx = side == 1 ? -.27 : side == 2 ? .27 : 0, dz = side == 3 ? -.27 : side == 4 ? .27 : 0;
            MobRewindIceAndFire.proxy.dreadFlame(w, x + .5 + dx, y + (side > 0 && side < 5 ? .82 : .6), z + .5 + dz);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister icons) {
            blockIcon = icons.registerIcon(CommonProxy.ID + ":dread_torch");
        }
    }
}
