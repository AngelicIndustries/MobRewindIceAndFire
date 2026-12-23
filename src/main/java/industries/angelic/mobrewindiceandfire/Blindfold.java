package industries.angelic.mobrewindiceandfire;

import java.util.List;

import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class Blindfold extends ItemArmor {

    private Blindfold() {
        super(
            net.minecraftforge.common.util.EnumHelper.addArmorMaterial(
                "MRIAF_BLINDFOLD",
                5,
                Content.equipment && Content.cockatrices ? new int[] { 1, 1, 1, 1 } : new int[4],
                10),
            0,
            0);
    }

    static void register() {
        Item blindfold = CommonProxy.item("blindfold", new Blindfold())
            .setCreativeTab(CreativeTabs.tabCombat);
        if (Content.allow(Content.cockatrices && Content.equipment, blindfold) && Content.recipes)
            GameRegistry.addRecipe(new ItemStack(blindfold), "SLS", 'S', Items.string, 'L', Items.leather);
    }

    public static boolean wornBy(EntityLivingBase entity) {
        ItemStack head = entity.getEquipmentInSlot(4);
        return Content.available(head) && head != null && head.getItem() instanceof Blindfold;
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        if (Content.available(stack) && !world.isRemote && player.ticksExisted % 10 == 0)
            player.addPotionEffect(new PotionEffect(Potion.blindness.id, 50, 0, true));
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type) {
        return CommonProxy.ID + ":textures/models/armor/blindfold_layer_1.png";
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer p, List<String> lines, boolean advanced) {
        lines.add(I18n.format("message." + CommonProxy.ID + ".blindfold"));
    }
}
