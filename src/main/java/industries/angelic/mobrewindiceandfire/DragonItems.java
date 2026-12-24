package industries.angelic.mobrewindiceandfire;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragonEgg;
import industries.angelic.mobrewindiceandfire.entity.Mount;

public final class DragonItems {

    public static final Item[] egg = new Item[12], scales = new Item[12], blood = new Item[3], heart = new Item[3],
        crystal = new Item[3], flesh = new Item[3], skull = new Item[3], stew = new Item[3];
    public static Item meal, sickly, creativeMeal, bone, horn, staff, flute;

    private DragonItems() {}

    static void register() {
        bone = CommonProxy.item("dragonbone", new Item());
        meal = CommonProxy.item("dragon_meal", new Item());
        sickly = CommonProxy.item("sickly_dragon_meal", new Item());
        creativeMeal = CommonProxy.item("creative_dragon_meal", new Item());
        horn = CommonProxy.item("dragon_horn", new Horn());
        staff = CommonProxy.item("dragon_stick", new Item().setMaxStackSize(1));
        flute = CommonProxy.item("dragon_flute", new Flute());
        Content.allow(Content.dragons, bone, meal, sickly, creativeMeal, horn, staff, flute);
        String[] dishes = { "fire_stew", "frost_stew", "lightning_stew" };
        for (EntityIafDragon.Element element : EntityIafDragon.Element.values()) {
            int j = element.ordinal();
            boolean active = Content.dragon(element);
            flesh[j] = CommonProxy.item(element.name + "_dragon_flesh", new net.minecraft.item.ItemFood(8, .8F, true) {

                @Override
                protected void onFoodEaten(ItemStack stack, World w, EntityPlayer p) {
                    if (w.isRemote) return;
                    switch (element) {
                        case FIRE -> p.setFire(5);
                        case ICE -> p.addPotionEffect(
                            new net.minecraft.potion.PotionEffect(net.minecraft.potion.Potion.moveSlowdown.id, 100, 2));
                        case LIGHTNING -> w.addWeatherEffect(
                            new net.minecraft.entity.effect.EntityLightningBolt(w, p.posX, p.posY, p.posZ));
                    }
                }
            })
                .setTextureName(CommonProxy.ID + ":" + element.name + "_dragon_meat");
            heart[j] = CommonProxy.item(element.name + "_dragon_heart", new Item());
            blood[j] = CommonProxy.item(element.name + "_dragon_blood", new Item());
            crystal[j] = CommonProxy.item(
                "summoning_crystal_" + element.name,
                new industries.angelic.mobrewindiceandfire.entity.SummoningCrystal(element));
            if (active && Content.recipes) GameRegistry.addRecipe(
                new net.minecraftforge.oredict.ShapelessOreRecipe(
                    new ItemStack(crystal[j]),
                    blood[j],
                    Items.ender_pearl,
                    "gemDiamond",
                    "gemEmerald"));
            skull[j] = CommonProxy.item("dragon_skull_" + element.name, new SkullItem(element));
            stew[j] = CommonProxy.item(dishes[j], new Item().setMaxStackSize(1));
            Content.allow(active, flesh[j], heart[j], blood[j], crystal[j], skull[j], stew[j]);
            if (active && Content.recipes)
                GameRegistry.addRecipe(new ItemStack(staff), "S", "T", "T", 'S', skull[j], 'T', Items.stick);
            for (int k = 0; k < 4; k++) {
                int i = j * 4 + k;
                egg[i] = CommonProxy.item("dragonegg_" + element.colors[k], new Egg(i));
                scales[i] = CommonProxy.item("scales_" + element.colors[k], new Item());
                Content.allow(active, egg[i], scales[i]);
            }
        }
        if (!Content.dragons || !Content.recipes) return;
        GameRegistry.addRecipe(new ItemStack(flute), "B  ", " B ", "  I", 'B', bone, 'I', Items.iron_ingot);
        GameRegistry.addRecipe(new ItemStack(horn), "  B", " BB", "IB ", 'B', bone, 'I', Items.stick);
        for (Item meat : new Item[] { Items.porkchop, Items.beef, Items.chicken, Items.cooked_porkchop,
            Items.cooked_beef, Items.cooked_chicken })
            GameRegistry.addRecipe(new ItemStack(meal), "BMB", "MBM", "BMB", 'B', Items.bone, 'M', meat);
        GameRegistry.addRecipe(
            new ItemStack(sickly),
            "SPS",
            "PDP",
            "SPS",
            'S',
            Items.spider_eye,
            'P',
            Items.poisonous_potato,
            'D',
            meal);
        if (Content.fire) GameRegistry
            .addShapelessRecipe(new ItemStack(stew[0]), Items.bowl, Items.blaze_rod, flower(0, Blocks.red_flower));
        if (Content.ice) GameRegistry
            .addShapelessRecipe(new ItemStack(stew[1]), Items.bowl, Items.quartz, flower(1, Blocks.red_flower));
        if (Content.lightning) GameRegistry
            .addShapelessRecipe(new ItemStack(stew[2]), Items.bowl, Items.gold_ingot, flower(2, Blocks.yellow_flower));
    }

    private static Block flower(int element, Block vanilla) {
        return Content.lilies ? industries.angelic.mobrewindiceandfire.block.Lily.LILIES[element] : vanilla;
    }

    private static final class Egg extends Item {

        final int type;

        Egg(int type) {
            this.type = type;
            setMaxStackSize(1);
        }

        @Override
        public boolean onItemUse(ItemStack stack, EntityPlayer p, World world, int x, int y, int z, int side, float dx,
            float dy, float dz) {
            ForgeDirection dir = ForgeDirection.getOrientation(side);
            x += dir.offsetX;
            y += dir.offsetY;
            z += dir.offsetZ;
            if (y < 0 || y >= Habitat.ceiling(world)) return false;
            Block b = world.getBlock(x, y, z);
            if (!p.canPlayerEdit(x, y, z, side, stack)
                || !world.isAirBlock(x, y, z) && b != Blocks.fire && b != Blocks.water && b != Blocks.flowing_water)
                return false;
            if (!world.isRemote) {
                EntityIafDragonEgg e = new EntityIafDragonEgg(world);
                e.initialize(
                    type,
                    p.getUniqueID()
                        .toString());
                e.setLocationAndAngles(x + .5, y, z + .5, 0, 0);
                if (stack.hasDisplayName()) e.setCustomNameTag(stack.getDisplayName());
                if (world.spawnEntityInWorld(e) && !p.capabilities.isCreativeMode) stack.stackSize--;
            }
            return true;
        }
    }

    public static boolean stow(EntityIafDragon mob, EntityPlayer p, ItemStack stack) {
        if (mob.worldObj.isRemote) return true;
        if (!mob.owns(p) || stack.stackSize != 1
            || mob.riddenByEntity != null
            || mob.ridingEntity != null
            || !mob.isEntityAlive()
            || mob.getLeashed()) return true;
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) tag = new NBTTagCompound();
        if (tag.hasKey("Dragon")) return true;
        NBTTagCompound stored = new NBTTagCompound();
        mob.writeEntityToNBT(stored);
        stored.setBoolean("Flying", false);
        tag.setTag("Dragon", stored);
        tag.setInteger("Element", mob.element.ordinal());
        stack.setTagCompound(tag);
        mob.setDead();
        p.inventory.markDirty();
        return true;
    }

    private static final class Horn extends Item {

        Horn() {
            setMaxStackSize(1);
        }

        @SideOnly(Side.CLIENT)
        private IIcon[] filled;

        @Override
        @SideOnly(Side.CLIENT)
        public void registerIcons(IIconRegister icons) {
            super.registerIcons(icons);
            filled = new IIcon[3];
            for (EntityIafDragon.Element e : EntityIafDragon.Element.values())
                filled[e.ordinal()] = icons.registerIcon(CommonProxy.ID + ":dragon_horn_" + e.name);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIconIndex(ItemStack s) {
            return getIcon(s, 0);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(ItemStack s, int pass) {
            NBTTagCompound tag = s.getTagCompound();
            if (tag == null || !tag.hasKey("Dragon")) return itemIcon;
            int type = tag.getInteger("Element");
            return type >= 0 && type < 3 ? filled[type] : itemIcon;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void addInformation(ItemStack stack, EntityPlayer p, java.util.List<String> lines, boolean advanced) {
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null || !tag.hasKey("Dragon")) return;
            int type = tag.getInteger("Element");
            if (type < 0 || type >= 3) return;
            NBTTagCompound d = tag.getCompoundTag("Dragon");
            if (!d.getString("CustomName")
                .isEmpty()) lines.add(d.getString("CustomName"));
            String species = "entity." + CommonProxy.ID
                + "."
                + EntityIafDragon.Element.values()[type].name
                + "_dragon.name";
            String gender = d.getBoolean("Gender") ? "male" : "female";
            lines.add(
                net.minecraft.client.resources.I18n.format(
                    "message." + CommonProxy.ID + ".horn." + gender,
                    net.minecraft.client.resources.I18n.format(species)));
            int days = d.getInteger("AgeTicks") / 24000;
            lines.add(
                net.minecraft.client.resources.I18n.format(
                    "message." + CommonProxy.ID + ".dragon.stats",
                    days,
                    Math.min(5, 1 + days / 25),
                    d.getInteger("Hunger")));
        }

        @Override
        public boolean onItemUse(ItemStack stack, EntityPlayer p, World w, int x, int y, int z, int side, float dx,
            float dy, float dz) {
            NBTTagCompound tag = stack.getTagCompound();
            if (side != 1 || tag == null || !tag.hasKey("Dragon") || !p.canPlayerEdit(x, y + 1, z, side, stack))
                return false;
            if (w.isRemote) return true;
            int type = tag.getInteger("Element");
            if (type < 0 || type >= 3 || !Content.dragon(EntityIafDragon.Element.values()[type])) return false;
            EntityIafDragon mob = EntityIafDragon.Element.values()[type].create(w);
            mob.readEntityFromNBT(tag.getCompoundTag("Dragon"));
            if (!mob.owns(p)) return false;
            mob.setLocationAndAngles(x + .5, y + 1, z + .5, p.rotationYaw, 0);
            if (mob.boundingBox.minY < 0 || mob.boundingBox.maxY > Habitat.ceiling(w)
                || !w.getCollidingBoundingBoxes(mob, mob.boundingBox)
                    .isEmpty()
                || !w.checkNoEntityCollision(mob.boundingBox)) {
                p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".horn.space"));
                return true;
            }
            if (w.spawnEntityInWorld(mob)) {
                tag.removeTag("Dragon");
                tag.removeTag("Element");
                p.inventory.markDirty();
            }
            return true;
        }
    }

    private static final class Flute extends Item {

        Flute() {
            setMaxStackSize(1);
        }

        @Override
        public ItemStack onItemRightClick(ItemStack stack, World w, EntityPlayer p) {
            if (w.isRemote || !GearItems.ready(p, this, 60)) return stack;
            Mount.call(w, p, Config.fluteDistance * 16);
            w.playSoundAtEntity(p, CommonProxy.ID + ":dragon_flute", 1, 1.75F);
            return stack;
        }
    }
}
