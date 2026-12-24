package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Materials;

/** Layered treasure. Metadata 0 to 7 is one to eight layers of two nuggets each. */
public final class CoinPile extends Block {

    /** Gold, silver, copper. */
    public static final CoinPile[] PILES = new CoinPile[3];

    private static final SoundType COINS = new SoundType("gold_pile", 1, 1) {

        @Override
        public String getBreakSound() {
            return CommonProxy.ID + ":gold_pile_break";
        }

        @Override
        public String getStepResourcePath() {
            return CommonProxy.ID + ":gold_pile_step";
        }
    };

    private final Item nugget;

    private CoinPile(Item nugget) {
        super(Material.ground);
        this.nugget = nugget;
        setHardness(.3F);
        setResistance(1.67F);
        setStepSound(COINS);
        setLightOpacity(0);
        setCreativeTab(CreativeTabs.tabDecorations);
        layers(0);
    }

    public static void register() {
        add(0, "gold", "goldpile", Items.gold_nugget, "nuggetGold", true);
        add(1, "silver", "silverpile", Materials.silverNugget, "nuggetSilver", Content.silver);
        add(2, "copper", "copper_pile", Materials.copperNugget, "nuggetCopper", Content.copper);
    }

    private static void add(int i, String metal, String texture, Item nugget, String ore, boolean active) {
        CoinPile pile = PILES[i] = new CoinPile(nugget);
        pile.setBlockName(CommonProxy.ID + "." + metal + "_pile")
            .setBlockTextureName(CommonProxy.ID + ":" + texture);
        GameRegistry.registerBlock(pile, metal + "_pile");
        if (Content.allowBlock(active && Content.coinPiles, pile) && Content.recipes)
            GameRegistry.addRecipe(new ShapelessOreRecipe(pile, ore, ore));
    }

    private void layers(int meta) {
        setBlockBounds(0, 0, 0, 1, ((meta & 7) + 1) / 8F, 1);
    }

    @Override
    public void setBlockBoundsForItemRender() {
        layers(0);
    }

    @Override
    public void setBlockBoundsBasedOnState(IBlockAccess w, int x, int y, int z) {
        layers(w.getBlockMetadata(x, y, z));
    }

    // One layer lower than it looks, so feet sink in as in snow.
    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World w, int x, int y, int z) {
        return AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + (w.getBlockMetadata(x, y, z) & 7) / 8D, z + 1);
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public int getLightOpacity(IBlockAccess w, int x, int y, int z) {
        return w.getBlockMetadata(x, y, z) == 7 ? 255 : 0;
    }

    @Override
    public boolean isSideSolid(IBlockAccess w, int x, int y, int z, ForgeDirection side) {
        return side == ForgeDirection.DOWN || w.getBlockMetadata(x, y, z) == 7;
    }

    @Override
    public boolean getBlocksMovement(IBlockAccess w, int x, int y, int z) {
        return w.getBlockMetadata(x, y, z) < 4;
    }

    @Override
    public boolean canCreatureSpawn(EnumCreatureType type, IBlockAccess w, int x, int y, int z) {
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockAccess w, int x, int y, int z, int side) {
        if (side == 1) return true;
        if (side > 1 && w.getBlock(x, y, z) instanceof CoinPile && w.getBlockMetadata(x, y, z) / 8F + .125F >= maxY)
            return false;
        return super.shouldSideBeRendered(w, x, y, z, side);
    }

    @Override
    public boolean canPlaceBlockAt(World w, int x, int y, int z) {
        return super.canPlaceBlockAt(w, x, y, z) && rests(w, x, y, z);
    }

    @Override
    public boolean canBlockStay(World w, int x, int y, int z) {
        return rests(w, x, y, z);
    }

    private static boolean rests(World w, int x, int y, int z) {
        Block under = w.getBlock(x, y - 1, z);
        if (under == Blocks.ice || under == Blocks.packed_ice) return false;
        return under == Blocks.soul_sand || under.isLeaves(w, x, y - 1, z)
            || under.isSideSolid(w, x, y - 1, z, ForgeDirection.UP);
    }

    @Override
    public void onNeighborBlockChange(World w, int x, int y, int z, Block neighbor) {
        if (!w.isRemote && !rests(w, x, y, z)) w.setBlockToAir(x, y, z);
    }

    @Override
    public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float dx, float dy,
        float dz) {
        ItemStack held = p.getHeldItem();
        int meta = w.getBlockMetadata(x, y, z);
        if (held == null || held.getItem() != Item.getItemFromBlock(this)
            || meta >= 7
            || !p.canPlayerEdit(x, y, z, side, held)) return false;
        if (w.isRemote) return true;
        w.setBlockMetadataWithNotify(x, y, z, meta + 1, 3);
        w.playSoundEffect(x + .5, y + .5, z + .5, stepSound.func_150496_b(), 1, .8F);
        if (!p.capabilities.isCreativeMode && --held.stackSize <= 0) p.destroyCurrentEquippedItem();
        return true;
    }

    @Override
    public Item getItemDropped(int meta, Random random, int fortune) {
        return nugget;
    }

    @Override
    public int quantityDropped(int meta, int fortune, Random random) {
        return 2 * ((meta & 7) + 1);
    }
}
