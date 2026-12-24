package industries.angelic.mobrewindiceandfire;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.entity.EntityTrollStatue;

final class StatueItem extends Item {

    StatueItem() {
        setMaxStackSize(1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("entity.mobrewindiceandfire.troll.name"));
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int face, float a,
        float b, float c) {
        ForgeDirection d = ForgeDirection.getOrientation(face);
        x += d.offsetX;
        y += d.offsetY;
        z += d.offsetZ;
        if (y < 0 || y + 4 > world.getActualHeight() || !player.canPlayerEdit(x, y, z, face, stack)) return false;
        if (world.isRemote) return true;
        EntityTrollStatue statue = new EntityTrollStatue(world);
        statue.setLocationAndAngles(x + .5, y, z + .5, player.rotationYaw + 180, 0);
        if (stack.hasTagCompound()) statue.setVariant(stack.stackTagCompound.getInteger("Variant"));
        if (stack.hasDisplayName()) statue.setCustomNameTag(stack.getDisplayName());
        if (!statue.getCanSpawnHere() || !world.spawnEntityInWorld(statue)) return false;
        if (!player.capabilities.isCreativeMode) stack.stackSize--;
        return true;
    }
}
