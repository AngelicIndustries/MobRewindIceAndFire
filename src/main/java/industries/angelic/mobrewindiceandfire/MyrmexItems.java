package industries.angelic.mobrewindiceandfire;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.mitchej123.supernova.api.ColoredLightSource;
import com.mitchej123.supernova.api.PackedColorLight;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmexEgg;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

public final class MyrmexItems {

    public static final Item[] resin = new Item[2], chitin = new Item[2], eggs = new Item[2], staff = new Item[2],
        swarm = new Item[2];
    public static final Block[] shell = new Block[2], light = new Block[2];
    public static Item stinger;

    private MyrmexItems() {}

    static void register() {
        stinger = CommonProxy.item("myrmex_stinger", new Item());
        for (int i = 0; i < 2; i++) {
            String name = "myrmex_" + (i == 1 ? "jungle" : "desert") + "_";
            resin[i] = CommonProxy.item(name + "resin", new Item());
            chitin[i] = CommonProxy.item(name + "chitin", new Item());
            eggs[i] = CommonProxy.item(name + "egg", new Egg(i == 1));
            staff[i] = CommonProxy.item(name + "staff", new Staff());
            swarm[i] = CommonProxy.item(name + "swarm", new Swarm(i == 1));
            shell[i] = new Resin(name + "resin", false);
            light[i] = new Resin(name + "biolight", true);
            GameRegistry.registerBlock(shell[i], name + "resin_block");
            GameRegistry.registerBlock(light[i], name + "biolight");
            Content.allow(Content.myrmex, stinger, resin[i], chitin[i], eggs[i], staff[i], swarm[i]);
            Content.allowBlock(Content.myrmex, shell[i]);
            Content.allowBlock(Content.myrmex, light[i]);
            if (!Content.myrmex || !Content.recipes) continue;
            GameRegistry.addRecipe(new ItemStack(shell[i]), "RR", "RR", 'R', resin[i]);
            GameRegistry.addRecipe(
                new ItemStack(staff[i]),
                "VCC",
                " BC",
                " B ",
                'V',
                stinger,
                'C',
                chitin[i],
                'B',
                CommonProxy.witherbone);
            GameRegistry.addRecipe(
                new ItemStack(swarm[i]),
                "EEE",
                "ERE",
                "RSR",
                'E',
                new ItemStack(eggs[i], 1, 32767),
                'R',
                shell[i],
                'S',
                Items.stick);
        }
    }

    @cpw.mods.fml.common.Optional.Interface(
        modid = "supernova",
        iface = "com.mitchej123.supernova.api.ColoredLightSource")
    private static final class Resin extends Block implements ColoredLightSource {

        @Override
        @cpw.mods.fml.common.Optional.Method(modid = "supernova")
        public int getColoredLightEmission(int meta) {
            if (!Content.coloredLights || !Content.myrmex) return 0;
            if (this == light[0]) return PackedColorLight.pack(13, 10, 4);
            if (this == light[1]) return PackedColorLight.pack(6, 13, 9);
            return 0;
        }

        Resin(String name, boolean bright) {
            super(Material.clay);
            setHardness(bright ? .5F : 2.5F);
            setBlockName(CommonProxy.ID + "." + name + (bright ? "" : "_block"));
            setBlockTextureName(CommonProxy.ID + ":" + name + (bright ? "_top" : ""));
            setCreativeTab(CreativeTabs.tabBlock);
            if (bright) setLightLevel(.87F);
        }
    }

    public static ItemStack egg(boolean jungle, int caste) {
        return new ItemStack(eggs[jungle ? 1 : 0], 1, caste);
    }

    private static final class Egg extends Item {

        final boolean jungle;

        Egg(boolean jungle) {
            this.jungle = jungle;
            setHasSubtypes(true);
            setMaxStackSize(1);
        }

        @Override
        public String getUnlocalizedName(ItemStack stack) {
            return super.getUnlocalizedName() + "." + stack.getItemDamage();
        }

        @Override
        @SuppressWarnings("unchecked")
        public void getSubItems(Item item, CreativeTabs tabs, List list) {
            if (!Content.myrmex) return;
            for (int i = 0; i < 5; i++) list.add(new ItemStack(item, 1, i));
        }

        @Override
        public boolean onItemUse(ItemStack stack, EntityPlayer p, World w, int x, int y, int z, int side, float dx,
            float dy, float dz) {
            ForgeDirection face = ForgeDirection.getOrientation(side);
            x += face.offsetX;
            y += face.offsetY;
            z += face.offsetZ;
            if (y < 0 || y >= Habitat.ceiling(w) || !p.canPlayerEdit(x, y, z, side, stack) || !w.isAirBlock(x, y, z))
                return false;
            if (!w.isRemote) {
                EntityMyrmexEgg e = new EntityMyrmexEgg(w);
                e.setLocationAndAngles(x + .5, y, z + .5, p.rotationYaw, 0);
                e.initialize(stack.getItemDamage(), jungle, null, p);
                if (w.spawnEntityInWorld(e) && !p.capabilities.isCreativeMode) stack.stackSize--;
            }
            return true;
        }
    }

    public static void bind(EntityPlayer p, ItemStack stack, Hive hive) {
        if (hive.score(p) < 75) {
            p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".staff_low"));
            return;
        }
        NBTTagCompound n = stack.getTagCompound();
        if (n == null) stack.setTagCompound(n = new NBTTagCompound());
        n.setString("HiveUUID", hive.id);
        p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".staff_bound"));
    }

    private static final class Staff extends Item {

        Staff() {
            setMaxStackSize(1);
        }

        @Override
        public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer p) {
            if (world.isRemote || !stack.hasTagCompound()) return stack;
            Hive hive = MyrmexHives.get(world)
                .lookup(
                    stack.getTagCompound()
                        .getString("HiveUUID"));
            if (hive == null || hive.score(p) < 75) return stack;
            if (p.isSneaking()) hive.toggle();
            p.addChatMessage(
                new ChatComponentTranslation(
                    "message." + CommonProxy.ID + (hive.reproduces() ? ".laying" : ".paused"),
                    hive.population(),
                    hive.x,
                    hive.y,
                    hive.z));
            return stack;
        }
    }

    private static final class Swarm extends Item {

        final boolean jungle;

        Swarm(boolean jungle) {
            this.jungle = jungle;
            setMaxStackSize(1);
        }

        @Override
        public ItemStack onItemRightClick(ItemStack stack, World w, EntityPlayer p) {
            if (!Content.myrmex || w.isRemote) return stack;
            String timer = CommonProxy.ID + "Swarm";
            if (p.getEntityData()
                .getLong(timer) > w.getTotalWorldTime()) return stack;
            p.getEntityData()
                .setLong(timer, w.getTotalWorldTime() + 1800);
            for (int i = 0; i < 5; i++) {
                EntityMyrmex.Swarmer s = new EntityMyrmex.Swarmer(w);
                s.setLocationAndAngles(p.posX, p.posY + 1, p.posZ, p.rotationYaw, 0);
                s.initialize(jungle, null, 2);
                s.summon(p);
                w.spawnEntityInWorld(s);
            }
            if (!p.capabilities.isCreativeMode) stack.stackSize--;
            return stack;
        }
    }

    @SuppressWarnings("unchecked")
    public static MerchantRecipeList offers(EntityMyrmex mob) {
        MerchantRecipeList list = new MerchantRecipeList();
        Item currency = resin[mob.jungle() ? 1 : 0];
        if (mob instanceof EntityMyrmex.Queen) {
            int[] prices = { 10, 20, 30, 40, 60 };
            for (int i = 0; i < 5; i++)
                list.add(new MerchantRecipe(new ItemStack(currency, prices[i]), egg(mob.jungle(), i)));
        } else if (mob instanceof EntityMyrmex.Worker) {
            list.add(new MerchantRecipe(new ItemStack(Items.bone, 10), new ItemStack(currency)));
            list.add(new MerchantRecipe(new ItemStack(Items.sugar, 15), new ItemStack(currency, 2)));
            list.add(new MerchantRecipe(new ItemStack(currency), new ItemStack(Items.stick, 64)));
        } else {
            list.add(new MerchantRecipe(new ItemStack(currency, 2), new ItemStack(Items.quartz, 4)));
            list.add(new MerchantRecipe(new ItemStack(currency, 3), new ItemStack(Items.gold_ingot)));
            list.add(new MerchantRecipe(new ItemStack(currency, 8), new ItemStack(Items.ender_pearl)));
        }
        return list;
    }
}
