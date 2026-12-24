package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;

/** What the small mausoleum of earlier versions was built of. Kept so that those still stand. */
public final class Mausoleum extends Block {

    private static final int BRICK = 0, TILE = 3, PLANK = 4, LOCK = 5;
    private static final int OPEN = 8;
    private static final String[] TEXTURES = { "dread_stone_bricks", "dread_stone_bricks_cracked",
        "dread_stone_bricks_chiseled", "dread_stone_tile", "dreadwood_planks", "dreadwood_planks_lock",
        "dread_stone_bricks_mossy", "dread_stone" };
    private static final Mausoleum WALL = new Mausoleum();
    @SideOnly(Side.CLIENT)
    private IIcon[] faces;

    private Mausoleum() {
        super(Material.rock);
        setBlockName(CommonProxy.ID + ".mausoleum");
        setHardness(8);
        setResistance(1000000);
        setHarvestLevel("pickaxe", 2);
    }

    public static void register() {
        GameRegistry.registerBlock(WALL, null, "mausoleum");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister icons) {
        faces = new IIcon[TEXTURES.length];
        for (int i = 0; i < faces.length; i++) faces[i] = icons.registerIcon(CommonProxy.ID + ":" + TEXTURES[i]);
        blockIcon = faces[BRICK];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return faces[meta & 7];
    }

    @Override
    public float getBlockHardness(World w, int x, int y, int z) {
        return (w.getBlockMetadata(x, y, z) & OPEN) == 0 ? -1 : super.getBlockHardness(w, x, y, z);
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public int getMobilityFlag() {
        return 2;
    }

    @Override
    public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float dx, float dy,
        float dz) {
        if (w.getBlockMetadata(x, y, z) != LOCK) return false;
        if (w.isRemote) return true;
        ItemStack key = p.getHeldItem();
        if (key == null || key.getItem() != CommonProxy.dreadKey) {
            p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".locked"));
            return true;
        }
        if (!p.canPlayerEdit(x, y, z, side, key)) return true;
        // The gate faces south. Only release stone belonging to this building, even in adjacent chunks.
        for (int i = -6; i <= 6; i++) for (int j = -11; j <= 1; j++) for (int k = -2; k <= 8; k++) {
            int a = x + i, b = y + k, c = z + j;
            if (w.getBlock(a, b, c) != this) continue;
            int meta = w.getBlockMetadata(a, b, c);
            if (j == 0 && Math.abs(i) <= 1 && k >= -1 && k <= 1 && (meta == PLANK || meta == LOCK))
                w.setBlockToAir(a, b, c);
            else if (meta != LOCK && meta != PLANK) w.setBlockMetadataWithNotify(a, b, c, meta | OPEN, 2);
        }
        if (!p.capabilities.isCreativeMode && --key.stackSize == 0) p.destroyCurrentEquippedItem();
        w.playSoundEffect(x + .5, y + .5, z + .5, "mob.zombie.metal", 1, 1);
        w.playSoundEffect(x + .5, y + .5, z + .5, "random.chestopen", 1, 2);
        return true;
    }

    /** Whether a mob of the dread may appear in the middle of its halls. */
    public static boolean onFloor(World world, int x, int y, int z) {
        return DreadStone.is(world.getBlock(x, y - 1, z))
            || world.getBlock(x, y - 1, z) == WALL && (world.getBlockMetadata(x, y - 1, z) & 7) == TILE
                && world.getBlock(x, y + 5, z) == WALL;
    }
}
