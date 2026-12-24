package industries.angelic.mobrewindiceandfire.block;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** What dragon breath leaves of the ground. */
public final class DragonBlocks {

    public enum Kind {
        STONE,
        COBBLESTONE,
        DIRT,
        GRASS,
        GRAVEL,
        DIRT_PATH
    }

    private static final String[] PREFIX = { "charred", "frozen", "crackled" };
    private static final Block[][] blocks = new Block[3][Kind.values().length];
    public static Block ash, frozenSplinters, dragonIce, iceSpikes, nest;
    /** Blocks no dragon breaks or changes, besides those too strong for an explosion. */
    public static final Set<Block> PROOF = new HashSet<>();
    private static Set<Block> planks;
    public static Block path;

    private DragonBlocks() {}

    public static Block get(Element element, Kind kind) {
        return blocks[element.ordinal()][kind.ordinal()];
    }

    /** Whether it is ground that a dragon has already changed. */
    public static boolean changed(Block block) {
        return block instanceof Ground || block instanceof LooseGround;
    }

    public static void register() {
        for (Element e : Element.values()) for (Kind kind : Kind.values()) {
            Block b = kind == Kind.GRAVEL ? new LooseGround() : new Ground(e, kind);
            float hardness = switch (kind) {
                case STONE -> e == Element.FIRE ? 1.5F : 1;
                case COBBLESTONE -> 2;
                case DIRT -> .5F;
                default -> .6F;
            };
            b.setHardness(hardness);
            if (kind == Kind.STONE || kind == Kind.COBBLESTONE) resist(b, kind == Kind.STONE ? 10 : 6);
            else b.setHarvestLevel("shovel", 0);
            if (e == Element.ICE) {
                b.slipperiness = .98F;
                b.setStepSound(Block.soundTypeGlass);
            } else b.setStepSound(
                kind == Kind.STONE || kind == Kind.COBBLESTONE ? Block.soundTypeStone
                    : kind == Kind.GRASS ? Block.soundTypeGrass : Block.soundTypeGravel);
            add(
                PREFIX[e.ordinal()] + "_"
                    + kind.name()
                        .toLowerCase(java.util.Locale.ROOT),
                b,
                Content.dragon(e));
            blocks[e.ordinal()][kind.ordinal()] = b;
        }
        ash = new BlockFalling(Material.sand).setHardness(.5F)
            .setStepSound(Block.soundTypeSand);
        ash.setHarvestLevel("shovel", 0);
        add("ash", ash, Content.fire || Content.lightning);
        frozenSplinters = new Plain(Material.wood).setHardness(2)
            .setStepSound(Block.soundTypeGlass);
        resist(frozenSplinters, 1);
        frozenSplinters.slipperiness = .98F;
        add("frozen_splinters", frozenSplinters, Content.ice);
        dragonIce = new Plain(Material.packedIce).setHardness(.5F)
            .setStepSound(Block.soundTypeGlass);
        dragonIce.slipperiness = .98F;
        add("dragon_ice", dragonIce, Content.ice);
        iceSpikes = new Spikes();
        add("dragon_ice_spikes", iceSpikes, Content.ice);
        nest = new Plain(Material.grass).setHardness(.5F)
            .setStepSound(Block.soundTypeGravel);
        add("nest", nest, Content.dragons);
        if (Content.recipes) recipes();
    }

    // 1.7.10 stores three times the given value and explosions use a fifth of that.
    private static void resist(Block b, float modern) {
        b.setResistance(modern * 5 / 3);
    }

    private static void add(String name, Block b, boolean active) {
        b.setBlockName(CommonProxy.ID + "." + name);
        b.setBlockTextureName(CommonProxy.ID + ":" + name.replace("charred", "chared"));
        b.setCreativeTab(CreativeTabs.tabBlock);
        GameRegistry.registerBlock(b, name);
        Content.allowBlock(active, b);
    }

    private static void recipes() {
        String[] ores = { "blockDragonCharred", "blockDragonFrozen", "blockDragonCrackled" };
        for (int i = 0; i < 3; i++) for (Block b : blocks[i]) OreDictionary.registerOre(ores[i], b);
        OreDictionary.registerOre(ores[1], frozenSplinters);
        ItemStack[] results = { new ItemStack(ash), new ItemStack(dragonIce), new ItemStack(Blocks.gravel) };
        for (int i = 0; i < 3; i++) if (Content.dragon(Element.values()[i])) {
            Object[] nine = new Object[9];
            java.util.Arrays.fill(nine, ores[i]);
            GameRegistry.addRecipe(new ShapelessOreRecipe(results[i], nine));
        }
        if (Content.active(ash)) GameRegistry.addRecipe(new ItemStack(Items.coal, 1, 1), "###", "###", "###", '#', ash);
        if (Content.ice) {
            GameRegistry.addRecipe(new ItemStack(iceSpikes, 4), "##", "##", '#', dragonIce);
            Block blue = GameRegistry.findBlock("etfuturum", "blue_ice");
            GameRegistry.addRecipe(new ItemStack(blue == null ? Blocks.packed_ice : blue), "##", "##", '#', dragonIce);
        }
        if (Content.dragons) GameRegistry
            .addRecipe(new ItemStack(nest, 8), "HHH", "HBH", "HHH", 'H', Blocks.hay_block, 'B', DragonItems.bone);
    }

    /** What the breath of this element makes of a block, the block itself if nothing. */
    public static Block scorch(Element element, World w, int x, int y, int z, Block old) {
        if (Habitat.turf(old) || old == Blocks.mycelium) return get(element, Kind.GRASS);
        if (old == Blocks.dirt) return get(element, Kind.DIRT);
        if (Habitat.rock(old)) return get(element, Kind.STONE);
        if (planks == null) index();
        if (old == path) return get(element, Kind.DIRT_PATH);
        if (old.isWood(w, x, y, z) || planks.contains(old)) return element == Element.ICE ? frozenSplinters : ash;
        if (element == Element.ICE) {
            if (old == Blocks.water || old == Blocks.flowing_water) return Blocks.ice;
            if (old == Blocks.snow || old == Blocks.snow_layer) return get(element, Kind.DIRT);
        }
        if (old.isLeaves(w, x, y, z) || old instanceof net.minecraft.block.BlockFlower
            || old instanceof net.minecraft.block.BlockCrops
            || old instanceof net.minecraft.block.BlockStem
            || old == Blocks.snow_layer) return Blocks.air;
        return old;
    }

    private static void index() {
        planks = new HashSet<>();
        for (ItemStack s : OreDictionary.getOres("plankWood")) planks.add(Block.getBlockFromItem(s.getItem()));
        planks.remove(Blocks.air);
        path = GameRegistry.findBlock("etfuturum", "grass_path");
    }

    private static void revert(World w, int x, int y, int z, Random r, Kind kind) {
        if (!DragonConfig.reverts || w.getBlockMetadata(x, y, z) != 1 || r.nextInt(3) != 0) return;
        if (planks == null) index();
        Block original = switch (kind) {
            case STONE -> Blocks.stone;
            case COBBLESTONE -> Blocks.cobblestone;
            case DIRT -> Blocks.dirt;
            case GRASS -> Blocks.grass;
            case GRAVEL -> Blocks.gravel;
            case DIRT_PATH -> path == null ? Blocks.dirt : path;
        };
        w.setBlock(x, y, z, original, 0, 3);
    }

    private static final class Plain extends Block {

        Plain(Material material) {
            super(material);
        }
    }

    /** Metadata 1 marks what breath made, which turns back in time. */
    private static final class Ground extends Block {

        private final Element element;
        private final Kind kind;
        @SideOnly(Side.CLIENT)
        private IIcon top, side;

        Ground(Element element, Kind kind) {
            super(
                kind == Kind.STONE || kind == Kind.COBBLESTONE ? Material.rock
                    : kind == Kind.GRASS ? Material.grass : Material.ground);
            this.element = element;
            this.kind = kind;
            setTickRandomly(true);
            if (kind == Kind.DIRT_PATH) {
                setBlockBounds(0, 0, 0, 1, 15 / 16F, 1);
                setLightOpacity(255);
                useNeighborBrightness = true;
            }
        }

        @Override
        public void updateTick(World w, int x, int y, int z, Random r) {
            if (!w.isRemote) revert(w, x, y, z, r, kind);
        }

        @Override
        public void onNeighborBlockChange(World w, int x, int y, int z, Block neighbor) {
            if (kind == Kind.DIRT_PATH && !w.isRemote
                && w.getBlock(x, y + 1, z)
                    .getMaterial()
                    .isSolid())
                w.setBlock(x, y, z, get(element, Kind.DIRT), 0, 3);
        }

        @Override
        public boolean isOpaqueCube() {
            return kind != Kind.DIRT_PATH;
        }

        @Override
        public boolean renderAsNormalBlock() {
            return kind != Kind.DIRT_PATH;
        }

        @Override
        public boolean isSideSolid(IBlockAccess w, int x, int y, int z, ForgeDirection face) {
            return kind != Kind.DIRT_PATH || face != ForgeDirection.UP;
        }

        @Override
        public AxisAlignedBB getCollisionBoundingBoxFromPool(World w, int x, int y, int z) {
            return AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + maxY, z + 1);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(int face, int meta) {
            return top == null || face == 0 ? blockIcon : face == 1 ? top : side;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister icons) {
            if (kind != Kind.GRASS && kind != Kind.DIRT_PATH) {
                super.registerBlockIcons(icons);
                return;
            }
            String name = getTextureName();
            top = icons.registerIcon(name + "_top");
            side = icons.registerIcon(name + "_side");
            blockIcon = icons.registerIcon(name.substring(0, name.indexOf('_')) + "_dirt");
        }
    }

    private static final class LooseGround extends BlockFalling {

        LooseGround() {
            super(Material.sand);
            setTickRandomly(true);
        }

        @Override
        public void updateTick(World w, int x, int y, int z, Random r) {
            super.updateTick(w, x, y, z, r);
            if (!w.isRemote && w.getBlock(x, y, z) == this) revert(w, x, y, z, r, Kind.GRAVEL);
        }
    }

    private static final class Spikes extends Block {

        Spikes() {
            super(Material.packedIce);
            setHardness(2.5F);
            setStepSound(soundTypeGlass);
            setBlockBounds(1 / 16F, 0, 1 / 16F, 15 / 16F, .5F, 15 / 16F);
            setLightOpacity(0);
        }

        @Override
        public boolean canPlaceBlockAt(World w, int x, int y, int z) {
            return super.canPlaceBlockAt(w, x, y, z) && canBlockStay(w, x, y, z);
        }

        @Override
        public boolean canBlockStay(World w, int x, int y, int z) {
            return w.getBlock(x, y - 1, z)
                .isOpaqueCube();
        }

        @Override
        public void onNeighborBlockChange(World w, int x, int y, int z, Block neighbor) {
            if (!w.isRemote && !canBlockStay(w, x, y, z)) w.setBlockToAir(x, y, z);
        }

        @Override
        public void onEntityWalking(World w, int x, int y, int z, Entity e) {
            if (w.isRemote || e instanceof EntityIafDragon d && d.element == Element.ICE) return;
            e.attackEntityFrom(DamageSource.cactus, 1);
            if (e instanceof EntityLivingBase living && e.motionX != 0 && e.motionZ != 0)
                living.knockBack(null, 0, e.motionX, e.motionZ);
        }

        // Only silk touch keeps them whole.
        @Override
        public Item getItemDropped(int meta, Random r, int fortune) {
            return null;
        }

        @Override
        protected boolean canSilkHarvest() {
            return true;
        }

        @Override
        public MapColor getMapColor(int meta) {
            return MapColor.iceColor;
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
        public int getRenderType() {
            return 6;
        }
    }
}
