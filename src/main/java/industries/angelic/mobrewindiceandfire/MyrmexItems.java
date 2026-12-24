package industries.angelic.mobrewindiceandfire;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.ShapedOreRecipe;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.block.MyrmexBlocks;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmexEgg;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

public final class MyrmexItems {

    public static final Item[] resin = new Item[2], chitin = new Item[2], eggs = new Item[2], staff = new Item[2],
        swarm = new Item[2];
    public static final Block[] shell = new Block[2], light = new Block[2];
    public static Item stinger;

    private MyrmexItems() {}

    static void register() {
        stinger = CommonProxy.item("myrmex_stinger", new Item());
        MyrmexBlocks.register();
        for (int i = 0; i < 2; i++) {
            String name = "myrmex_" + (i == 1 ? "jungle" : "desert") + "_";
            resin[i] = CommonProxy.item(name + "resin", new Item());
            chitin[i] = CommonProxy.item(name + "chitin", new Item());
            eggs[i] = CommonProxy.item(name + "egg", new Egg(i == 1));
            staff[i] = CommonProxy.item(name + "staff", new Staff());
            swarm[i] = CommonProxy.item(name + "swarm", new Swarm(i == 1));
            Content.allow(Content.myrmex, stinger, resin[i], chitin[i], eggs[i], staff[i], swarm[i]);
            if (!Content.myrmex || !Content.recipes) continue;
            MyrmexBlocks.recipes(i, resin[i]);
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
            for (Block shell : new Block[] { MyrmexBlocks.hard[i], MyrmexBlocks.resin[i] }) GameRegistry.addRecipe(
                new ShapedOreRecipe(
                    swarm[i],
                    "EEE",
                    "ERE",
                    "RSR",
                    'E',
                    new ItemStack(eggs[i], 1, 32767),
                    'R',
                    shell,
                    'S',
                    "stickWood"));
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
        public boolean hasEffect(ItemStack stack, int pass) {
            return stack.getItemDamage() == 4;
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
                if (stack.hasDisplayName()) e.setCustomNameTag(stack.getDisplayName());
                if (w.spawnEntityInWorld(e) && !p.capabilities.isCreativeMode) stack.stackSize--;
            }
            return true;
        }
    }

    private static final List<String> BAD = java.util.Arrays
        .asList("hostile", "no_trade", "cant_use_staff", "staff_already_set", "staff_not_set", "dupe_room");

    public static void say(EntityPlayer p, String key, Object... args) {
        ChatComponentTranslation line = new ChatComponentTranslation(
            "message." + CommonProxy.ID + ".myrmex." + key,
            args);
        if (BAD.contains(key)) line.getChatStyle()
            .setColor(EnumChatFormatting.RED);
        p.addChatMessage(line);
    }

    public static void bind(EntityPlayer p, ItemStack stack, Hive hive) {
        if (!hive.obeys(p)) {
            say(p, "cant_use_staff");
            return;
        }
        NBTTagCompound n = stack.getTagCompound();
        if (n == null) stack.setTagCompound(n = new NBTTagCompound());
        if (hive.id.equals(n.getString("HiveUUID"))) {
            say(p, "staff_already_set");
            return;
        }
        n.setString("HiveUUID", hive.id);
        n.setIntArray("Hive", new int[] { hive.x, hive.y, hive.z });
        if (hive.name()
            .isEmpty()) say(p, "staff_set_unnamed", hive.x, hive.y, hive.z);
        else say(p, "staff_set_named", hive.name(), hive.x, hive.y, hive.z);
    }

    private static final class Staff extends Item {

        Staff() {
            setMaxStackSize(1);
        }

        @Override
        public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer p) {
            if (p.isSneaking()) return stack;
            p.swingItem();
            if (!world.isRemote && ready(p)) MyrmexNet.open(p, MyrmexNet.held(p), null);
            return stack;
        }

        @Override
        public boolean onItemUse(ItemStack stack, EntityPlayer p, World w, int x, int y, int z, int side, float dx,
            float dy, float dz) {
            if (!p.isSneaking()) return false;
            if (!w.isRemote && ready(p))
                MyrmexNet.open(p, MyrmexNet.held(p), new int[] { x, side == 1 ? y + 1 : y, z });
            return true;
        }

        private static boolean ready(EntityPlayer p) {
            Hive hive = MyrmexNet.held(p);
            if (hive != null && hive.obeys(p)) return true;
            say(p, hive == null ? "staff_not_set" : "cant_use_staff");
            return false;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void addInformation(ItemStack stack, EntityPlayer p, List list, boolean more) {
            String key = "message." + CommonProxy.ID + ".myrmex.";
            if (!stack.hasTagCompound() || !stack.getTagCompound()
                .hasKey("HiveUUID")) {
                list.add(StatCollector.translateToLocal(key + "staff_no_desc"));
                return;
            }
            list.add(StatCollector.translateToLocal(key + "staff_desc"));
            int[] at = stack.getTagCompound()
                .getIntArray("Hive");
            if (at.length == 3) list.add(at[0] + " " + at[1] + " " + at[2]);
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

        @Override
        @SuppressWarnings("unchecked")
        public void addInformation(ItemStack stack, EntityPlayer p, List list, boolean more) {
            String key = "item." + CommonProxy.ID + ".myrmex_swarm.desc_";
            list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocal(key + "legendary"));
            for (int i = 0; i < 2; i++) list.add(StatCollector.translateToLocal(key + i));
        }
    }
}
