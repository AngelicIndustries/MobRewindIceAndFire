package industries.angelic.mobrewindiceandfire.block;

import net.minecraft.block.BlockChest;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.oredict.ShapedOreRecipe;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.entity.EntityGhost;

/** A trapped chest whose ghost goes for whoever opens it. */
public final class GhostChest extends BlockChest {

    /** Kept apart from the plain and the trapped chest, so that it never joins one of them. */
    private static final int TYPE = 7;

    public static GhostChest chest;

    private GhostChest() {
        super(TYPE);
        setBlockName(CommonProxy.ID + ".ghost_chest");
        setBlockTextureName("planks_oak");
        setCreativeTab(CreativeTabs.tabDecorations);
        setHardness(2.5F);
        setStepSound(soundTypeWood);
    }

    public static void register() {
        chest = new GhostChest();
        GameRegistry.registerBlock(chest, "ghost_chest");
        GameRegistry.registerTileEntity(Haunted.class, CommonProxy.ID + ":ghost_chest");
        if (Content.allowBlock(Content.ghosts, chest) && Content.recipes) GameRegistry.addRecipe(
            new ShapedOreRecipe(
                new ItemStack(chest),
                " E ",
                "ECE",
                " E ",
                'E',
                CommonProxy.ectoplasm,
                'C',
                "stickWood"));
    }

    @Override
    public TileEntity createNewTileEntity(World w, int meta) {
        return new Haunted();
    }

    @Override
    public boolean canProvidePower() {
        return true;
    }

    @Override
    public int isProvidingWeakPower(IBlockAccess w, int x, int y, int z, int side) {
        return w.getTileEntity(x, y, z) instanceof TileEntityChest chest
            ? MathHelper.clamp_int(chest.numPlayersUsing, 0, 15)
            : 0;
    }

    @Override
    public int isProvidingStrongPower(IBlockAccess w, int x, int y, int z, int side) {
        return side == 1 ? isProvidingWeakPower(w, x, y, z, side) : 0;
    }

    public static final class Haunted extends TileEntityChest {

        @Override
        public int func_145980_j() {
            return TYPE;
        }

        @Override
        public void openInventory() {
            super.openInventory();
            if (worldObj == null || worldObj.isRemote
                || !Content.ghosts
                || worldObj.difficultySetting == EnumDifficulty.PEACEFUL) return;
            EntityPlayer opener = null;
            for (Object o : worldObj.playerEntities) {
                EntityPlayer p = (EntityPlayer) o;
                if (p.getDistanceSq(xCoord + .5, yCoord + .5, zCoord + .5) <= 64
                    && (opener == null || p.getDistanceSq(xCoord + .5, yCoord + .5, zCoord + .5)
                        < opener.getDistanceSq(xCoord + .5, yCoord + .5, zCoord + .5)))
                    opener = p;
            }
            EntityGhost.haunt(worldObj, xCoord, yCoord, zCoord, opener);
        }
    }
}
