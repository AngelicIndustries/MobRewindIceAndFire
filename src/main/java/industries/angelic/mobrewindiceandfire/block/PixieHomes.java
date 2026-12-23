package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.oredict.ShapedOreRecipe;

import com.mitchej123.supernova.api.ColoredLightSource;
import com.mitchej123.supernova.api.PackedColorLight;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;

@cpw.mods.fml.common.Optional.Interface(modid = "supernova", iface = "com.mitchej123.supernova.api.ColoredLightSource")
public final class PixieHomes extends BlockContainer implements IWorldGenerator, ColoredLightSource {

    @Override
    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    public int getColoredLightEmission(int meta) {
        if (!Content.coloredLights || !Content.pixies) return 0;
        int rgb = shelter ? 0 : pixieLight((meta & 7) - 1);
        return PackedColorLight.pack(rgb >> 8, rgb >> 4 & 15, rgb & 15);
    }

    // RGB nibbles used by the free pixie, the jar and the motes inside it.
    public static int pixieLight(int color) {
        return switch (color) {
            case 0 -> 0x978;
            case 1 -> 0x769;
            case 2 -> 0x589;
            case 3 -> 0x696;
            case 4 -> 0x974;
            default -> 0;
        };
    }

    public static final PixieHomes jar = new PixieHomes(false);
    public static final PixieHomes house = new PixieHomes(true);
    private final boolean shelter;
    @SideOnly(Side.CLIENT)
    private IIcon bottom, cork;
    private int renderId;
    private boolean critter;
    private ItemStack sharedJar;

    /** Optional API for pack mods. The block stays registered even with pixies off. */
    public boolean pixiesEnabled() {
        return Content.pixies;
    }

    public boolean critterJarsEnabled() {
        return Content.critterJars;
    }

    // AAC owns its renderer and uncork action. An older or disabled integration sends no IMC.
    public void useCritterStyle(int id) {
        critter = true;
        renderId = id;
        setBlockBounds(.1875F, 0, .1875F, .8125F, 1, .8125F);
    }

    public boolean isCritterJar() {
        return critter;
    }

    public void useSharedJar(ItemStack item) {
        if (item != null && item.getItem() != null) sharedJar = item.copy();
    }

    public boolean sharedEmpty(ItemStack item) {
        return sharedJar != null && sharedJar.isItemEqual(item);
    }

    public boolean accepts(ItemStack item) {
        return sharedEmpty(item) || item.getItemDamage() == 0 && item.getItem() == Item.getItemFromBlock(this);
    }

    @Override
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        return critter && (world.getBlockMetadata(x, y, z) & 7) != 0 ? 8 : 0;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister atlas) {
        if (shelter) return;
        if (critter) {
            blockIcon = atlas.registerIcon("adventuraarcanacore:jar_side");
            bottom = atlas.registerIcon("adventuraarcanacore:jar_top");
            cork = atlas.registerIcon("adventuraarcanacore:jar_cork");
            return;
        }
        blockIcon = atlas.registerIcon(CommonProxy.ID + ":jar_side");
        bottom = atlas.registerIcon(CommonProxy.ID + ":jar_bottom");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        if (critter) return side == 6 ? cork : side < 2 ? bottom : blockIcon;
        if (shelter || side == 1) return Blocks.planks.getIcon(1, 0);
        return side == 0 ? bottom : blockIcon;
    }

    private PixieHomes(boolean wood) {
        super(wood ? Material.wood : Material.glass);
        shelter = wood;

        setBlockName(CommonProxy.ID + (wood ? ".pixie_house" : ".pixie_jar"));
        setBlockBounds(.1875F, 0, .1875F, .8125F, .9375F, .8125F);
        setHardness(wood ? 1 : .4F);
        setStepSound(wood ? soundTypeWood : soundTypeGlass);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    public static void register() {
        GameRegistry.registerBlock(jar, JarItem.class, "pixie_jar");
        GameRegistry.registerBlock(house, "pixie_house");
        GameRegistry.registerTileEntity(Home.class, CommonProxy.ID + ":home");
        if (Content.allowBlock(Content.pixies, jar) && Content.recipes) GameRegistry.addRecipe(
            new ShapedOreRecipe(new ItemStack(jar), "GPG", "G G", "GGG", 'G', Blocks.glass, 'P', "plankWood"));
        if (Content.allowBlock(Content.pixies, house) && Content.recipes) GameRegistry.addRecipe(
            new ShapedOreRecipe(new ItemStack(house), " M ", "P P", "PPP", 'M', Blocks.red_mushroom, 'P', "plankWood"));
        GameRegistry.registerWorldGenerator(house, 15);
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
        return shelter ? -1 : renderId;
    }

    @Override
    public int getRenderBlockPass() {
        return shelter || critter ? 0 : 1;
    }

    @Override
    public TileEntity createNewTileEntity(World w, int meta) {
        return new Home();
    }

    @Override
    protected boolean canSilkHarvest() {
        return false;
    }

    @Override
    public int damageDropped(int meta) {
        return critter || !Content.pixies ? meta & 7 : 0;
    }

    @Override
    public int getDamageValue(World w, int x, int y, int z) {
        return damageDropped(w.getBlockMetadata(x, y, z));
    }

    @Override
    public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float a, float b, float c) {
        int meta = w.getBlockMetadata(x, y, z);
        if (!Content.pixies || shelter || meta < 9) return false;
        if (!w.isRemote) {
            w.setBlockMetadataWithNotify(x, y, z, meta & 7, 3);
            dropBlockAsItem(w, x, y, z, new ItemStack(CommonProxy.dust));
        }
        return true;
    }

    @Override
    public void breakBlock(World w, int x, int y, int z, Block old, int meta) {
        if (Content.pixies && !critter && !w.isRemote && (meta & 7) > 0) release(w, x, y, z, meta);
        super.breakBlock(w, x, y, z, old, meta);
    }

    private static boolean release(World w, int x, int y, int z, int meta) {
        EntityPixie pixie = new EntityPixie(w);
        pixie.setPosition(x + .5, y + 1, z + .5);
        pixie.setVariant((meta & 7) - 1);
        pixie.houseDelay = 500;
        return w.spawnEntityInWorld(pixie);
    }

    public static final class JarItem extends ItemBlock {

        @SideOnly(Side.CLIENT)
        private IIcon[] sprites;

        @Override
        @SideOnly(Side.CLIENT)
        public void registerIcons(IIconRegister atlas) {
            sprites = new IIcon[6];
            for (int i = 0; i < 6; i++)
                sprites[i] = atlas.registerIcon(CommonProxy.ID + ":jar" + (i == 0 ? "" : "_" + (i - 1)));
        }

        @Override
        @SideOnly(Side.CLIENT)
        public int getSpriteNumber() {
            return 1;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIconFromDamage(int damage) {
            return sprites[getMetadata(damage)];
        }

        public JarItem(Block block) {
            super(block);
            setHasSubtypes(true);
        }

        @Override
        public int getMetadata(int damage) {
            return damage >= 1 && damage <= 5 ? damage : 0;
        }

        @Override
        public String getUnlocalizedName(ItemStack stack) {
            return super.getUnlocalizedName(stack) + (getMetadata(stack.getItemDamage()) > 0 ? ".filled" : "");
        }
    }

    public static final class Home extends TileEntity {

        private int age;

        @Override
        public void updateEntity() {
            if (!Content.pixies) return;
            int meta = getBlockMetadata();
            if (worldObj.isRemote) {
                if ((meta & 7) != 0 && getBlockType() == jar && jar.critter) {
                    Random rand = worldObj.rand;
                    if (rand.nextInt(12) == 0) {
                        int rgb = pixieLight((meta & 7) - 1);
                        worldObj.spawnParticle(
                            "reddust",
                            xCoord + .35 + .3 * rand.nextDouble(),
                            yCoord + .32 + .25 * rand.nextDouble(),
                            zCoord + .35 + .3 * rand.nextDouble(),
                            (rgb >> 8) / 9D,
                            (rgb >> 4 & 15) / 9D,
                            (rgb & 15) / 9D);
                    }
                    if (rand.nextInt(240) == 0) worldObj.playSound(
                        xCoord + .5,
                        yCoord + .5,
                        zCoord + .5,
                        CommonProxy.ID + ":pixie.idle",
                        .18F,
                        .9F + rand.nextFloat() * .2F,
                        false);
                }
                return;
            }
            if ((meta & 7) == 0 || meta >= 8) return;
            if (getBlockType() == house) {
                if (worldObj.rand.nextInt(100) == 0 && worldObj.isAirBlock(xCoord, yCoord + 1, zCoord)
                    && release(worldObj, xCoord, yCoord, zCoord, meta))
                    worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, 0, 3);
            } else {
                if (++age >= 24000) {
                    age = 0;
                    worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, meta | 8, 3);
                }
                if (age % 200 == 0) markDirty();
            }
        }

        @Override
        public void writeToNBT(NBTTagCompound tag) {
            super.writeToNBT(tag);
            tag.setInteger("DustTime", age);
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            age = tag.getInteger("DustTime");
        }
    }

    @Override
    public void generate(Random random, int cx, int cz, World w, IChunkProvider gen, IChunkProvider provider) {
        if (!(Content.structures && Content.pixies)) return;
        if (Config.villageChance == 0 || w.provider.dimensionId != 0
            || !w.getWorldInfo()
                .isMapFeaturesEnabled()
            || random.nextInt(Config.villageChance) != 0) return;
        int x = cx * 16 + 8, z = cz * 16 + 8;
        if (!Habitat.darkForest(Habitat.surface(w, x, w.getTopSolidOrLiquidBlock(x, z), z))) return;
        village(w, x, z, random);
    }

    public static void village(World w, int x, int z, Random rand) {
        if (!Content.structures || !Content.pixies) return;
        for (int road = 0; road < 2; road++) for (int step = -6; step <= 6; step++) {
            int a = x + (road == 0 ? step : 0), c = z + (road == 1 ? step : 0);
            int y = w.getTopSolidOrLiquidBlock(a, c);
            if (y <= 0 || y + 1 >= Habitat.ceiling(w) || !Habitat.turf(w.getBlock(a, y - 1, c))) continue;
            w.setBlock(a, y - 1, c, Blocks.gravel, 0, 2);
            if (step == 0 || step % 3 != 0) continue;
            int offset = rand.nextBoolean() ? 2 : -2;
            if (road == 0) c += offset;
            else a += offset;
            y = w.getTopSolidOrLiquidBlock(a, c);
            if (y <= 0 || y + 1 >= Habitat.ceiling(w)
                || !Habitat.turf(w.getBlock(a, y - 1, c))
                || !w.isAirBlock(a, y, c)
                || !w.isAirBlock(a, y + 1, c)) continue;
            w.setBlock(a, y, c, house, rand.nextInt(5) + 1, 2);
        }
    }
}
