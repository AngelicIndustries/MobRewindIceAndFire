package industries.angelic.mobrewindiceandfire.block;

import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.oredict.ShapedOreRecipe;

import com.mitchej123.supernova.api.ColoredLightSource;
import com.mitchej123.supernova.api.PackedColorLight;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;

@cpw.mods.fml.common.Optional.Interface(modid = "supernova", iface = "com.mitchej123.supernova.api.ColoredLightSource")
public final class PixieHomes extends BlockContainer implements ColoredLightSource {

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
    /** The original's houses, in the order of its textures. */
    static final String[] HOUSES = { "mushroom_brown", "mushroom_red", "birch", "oak", "dark_oak", "spruce" };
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
        return shelter || (world.getBlockMetadata(x, y, z) & 7) == 0 ? 0 : critter ? 8 : 10;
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
        GameRegistry.registerBlock(house, HouseItem.class, "pixie_house");
        GameRegistry.registerTileEntity(Home.class, CommonProxy.ID + ":home");
        if (Content.allowBlock(Content.pixies, jar) && Content.recipes) GameRegistry.addRecipe(
            new ShapedOreRecipe(new ItemStack(jar), "GPG", "G G", "GGG", 'G', Blocks.glass, 'P', "plankWood"));
        if (Content.allowBlock(Content.pixies, house) && Content.recipes) GameRegistry.addRecipe(
            new ShapedOreRecipe(
                new ItemStack(house, 1, 1),
                " M ",
                "P P",
                "PPP",
                'M',
                Blocks.red_mushroom,
                'P',
                "plankWood"));
        GameRegistry.registerWorldGenerator(new PixieVillage(), 15);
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

    /** A house without a pixie. */
    static void build(World w, int x, int y, int z, int look, int facing) {
        w.setBlock(x, y, z, house, 0, 2);
        if (w.getTileEntity(x, y, z) instanceof Home home) {
            home.look = look;
            home.facing = facing;
        }
    }

    @Override
    public int quantityDropped(Random rand) {
        // A house knows its look only until it is gone, so breakBlock drops it.
        return shelter ? 0 : 1;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List list) {
        for (int i = 0; i < (shelter ? HOUSES.length : critter ? 1 : 6); i++) list.add(new ItemStack(item, 1, i));
    }

    @Override
    public int getDamageValue(World w, int x, int y, int z) {
        if (shelter) return w.getTileEntity(x, y, z) instanceof Home home ? home.look : 0;
        return damageDropped(w.getBlockMetadata(x, y, z));
    }

    @Override
    public boolean onBlockActivated(World w, int x, int y, int z, EntityPlayer p, int side, float a, float b, float c) {
        int meta = w.getBlockMetadata(x, y, z);
        if (!Content.pixies || shelter || meta < 9) return false;
        if (!w.isRemote) {
            w.setBlockMetadataWithNotify(x, y, z, meta & 7, 3);
            dropBlockAsItem(w, x, y, z, new ItemStack(CommonProxy.dust));
            w.playSoundEffect(x + .5, y + .5, z + .5, CommonProxy.ID + ":pixie.hurt", 1, 1);
        }
        return true;
    }

    @Override
    public void breakBlock(World w, int x, int y, int z, Block old, int meta) {
        if (!w.isRemote) {
            Home home = w.getTileEntity(x, y, z) instanceof Home h ? h : null;
            if (Content.pixies && !critter && (meta & 7) > 0) release(w, x, y, z, meta, home);
            if (shelter) dropBlockAsItem(w, x, y, z, new ItemStack(this, 1, home == null ? 0 : home.look));
        }
        super.breakBlock(w, x, y, z, old, meta);
    }

    private static boolean release(World w, int x, int y, int z, int meta, Home home) {
        EntityPixie pixie = new EntityPixie(w);
        pixie.setPosition(x + .5, y + 1, z + .5);
        pixie.setVariant((meta & 7) - 1);
        if (home != null) {
            if (home.owner != null) {
                pixie.setTamed(true);
                pixie.func_152115_b(home.owner);
            }
            pixie.setCurrentItemOrArmor(0, home.held);
            home.owner = null;
            home.held = null;
        }
        pixie.houseDelay = 500;
        return w.spawnEntityInWorld(pixie);
    }

    public static final class HouseItem extends ItemBlock {

        public HouseItem(Block block) {
            super(block);
            setHasSubtypes(true);
        }

        @Override
        public String getUnlocalizedName(ItemStack stack) {
            return super.getUnlocalizedName(stack) + "." + HOUSES[Math.floorMod(stack.getItemDamage(), HOUSES.length)];
        }

        @Override
        public boolean placeBlockAt(ItemStack stack, EntityPlayer p, World w, int x, int y, int z, int side, float a,
            float b, float c, int meta) {
            if (!super.placeBlockAt(stack, p, w, x, y, z, side, a, b, c, 0)) return false;
            if (w.getTileEntity(x, y, z) instanceof Home home) {
                home.look = Math.floorMod(stack.getItemDamage(), HOUSES.length);
                home.facing = MathHelper.floor_double(p.rotationYaw / 90 + 2.5) & 3;
                w.markBlockForUpdate(x, y, z);
            }
            return true;
        }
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

    public static final class Home extends TileEntity implements ISidedInventory {

        private int age;
        /** Which of the houses it is, and where its door points: south, west, north or east. */
        public int look, facing;
        /** Of the pixie inside. */
        private String owner;
        private ItemStack held;
        /** Which way the pixie in a jar looks. */
        public float turn, prevTurn;

        /** Takes a pixie in if there is room. */
        public boolean welcome(EntityPixie pixie) {
            if (!house(this) || getBlockMetadata() != 0
                || !worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, 1 + pixie.variant(), 3)) return false;
            owner = pixie.isTamed() ? pixie.func_152113_b() : null;
            held = pixie.getHeldItem();
            markDirty();
            return true;
        }

        public boolean vacant() {
            return house(this) && getBlockMetadata() == 0;
        }

        private static boolean house(Home home) {
            return !home.isInvalid() && home.getBlockType() == house;
        }

        @Override
        public Packet getDescriptionPacket() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("HouseType", look);
            tag.setInteger("Facing", facing);
            return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
        }

        @Override
        public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
            look = packet.func_148857_g()
                .getInteger("HouseType");
            facing = packet.func_148857_g()
                .getInteger("Facing");
        }

        private boolean dusty() {
            return getBlockType() == jar && getBlockMetadata() > 8;
        }

        private void dusty(boolean value) {
            if (getBlockType() != jar || (getBlockMetadata() & 7) == 0) return;
            worldObj.setBlockMetadataWithNotify(
                xCoord,
                yCoord,
                zCoord,
                value ? getBlockMetadata() | 8 : getBlockMetadata() & 7,
                3);
        }

        // Hoppers take the dust out from below.
        @Override
        public int[] getAccessibleSlotsFromSide(int side) {
            return side == 0 && CreatureConfig.dustHoppers && dusty() ? new int[] { 0 } : new int[0];
        }

        @Override
        public boolean canInsertItem(int slot, ItemStack stack, int side) {
            return false;
        }

        @Override
        public boolean canExtractItem(int slot, ItemStack stack, int side) {
            return true;
        }

        @Override
        public boolean isItemValidForSlot(int slot, ItemStack stack) {
            return false;
        }

        @Override
        public int getSizeInventory() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return dusty() ? new ItemStack(CommonProxy.dust) : null;
        }

        @Override
        public ItemStack decrStackSize(int slot, int count) {
            ItemStack dust = getStackInSlot(slot);
            if (dust != null) dusty(false);
            return dust;
        }

        @Override
        public ItemStack getStackInSlotOnClosing(int slot) {
            return null;
        }

        @Override
        public void setInventorySlotContents(int slot, ItemStack stack) {
            dusty(stack != null && stack.stackSize > 0);
        }

        @Override
        public String getInventoryName() {
            return "container.pixie_jar";
        }

        @Override
        public boolean hasCustomInventoryName() {
            return false;
        }

        @Override
        public int getInventoryStackLimit() {
            return 1;
        }

        @Override
        public boolean isUseableByPlayer(EntityPlayer p) {
            return false;
        }

        @Override
        public void openInventory() {}

        @Override
        public void closeInventory() {}

        @Override
        public void updateEntity() {
            if (!Content.pixies) return;
            int meta = getBlockMetadata();
            if (worldObj.isRemote) {
                if ((meta & 7) != 0 && !jar.critter) habits(meta);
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
                    && release(worldObj, xCoord, yCoord, zCoord, meta, this))
                    worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, 0, 3);
            } else {
                if (++age >= 24000) {
                    age = 0;
                    worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, meta | 8, 3);
                    worldObj
                        .playSoundEffect(xCoord + .5, yCoord + .5, zCoord + .5, CommonProxy.ID + ":pixie.hurt", 1, 1);
                }
                if (age % 200 == 0) markDirty();
            }
        }

        /** What a pixie does behind glass or in its house. */
        private void habits(int meta) {
            Random rand = worldObj.rand;
            MobRewindIceAndFire.proxy.sparkle(
                worldObj,
                (meta & 7) - 1,
                xCoord + .2 + rand.nextFloat() * .6,
                yCoord + rand.nextFloat() * .6,
                zCoord + .2 + rand.nextFloat() * .6);
            if (getBlockType() != jar) return;
            prevTurn = turn;
            if (rand.nextInt(30) == 0) turn = rand.nextFloat() * 360 - 180;
            if (++age % 40 == 0 && rand.nextInt(6) == 0)
                worldObj.playSound(xCoord + .5, yCoord + .5, zCoord + .5, CommonProxy.ID + ":pixie.idle", 1, 1, false);
        }

        @Override
        public void writeToNBT(NBTTagCompound tag) {
            super.writeToNBT(tag);
            tag.setInteger("HouseType", look);
            tag.setInteger("Facing", facing);
            if (owner != null) tag.setString("PixieOwnerUUID", owner);
            if (held != null) tag.setTag("PixieItem", held.writeToNBT(new NBTTagCompound()));
            tag.setInteger("DustTime", age);
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            age = tag.getInteger("DustTime");
            // Older houses took their look from where they stand.
            look = tag.hasKey("HouseType") ? Math.floorMod(tag.getInteger("HouseType"), HOUSES.length)
                : Math.floorMod(31 * xCoord + zCoord, HOUSES.length);
            facing = tag.getInteger("Facing") & 3;
            owner = tag.hasKey("PixieOwnerUUID") ? tag.getString("PixieOwnerUUID") : null;
            held = ItemStack.loadItemStackFromNBT(tag.getCompoundTag("PixieItem"));
        }
    }
}
