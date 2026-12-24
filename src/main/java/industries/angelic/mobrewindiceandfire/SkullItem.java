package industries.angelic.mobrewindiceandfire;

import java.util.List;

import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.entity.EntityPlacedSkull;

/** A skull to put on a floor or a wall. */
public final class SkullItem extends Item {

    /** The mob it came from, or null for a dragon's. */
    public final String mob;
    public final Element element;

    SkullItem(String mob) {
        this.mob = mob;
        element = null;
    }

    SkullItem(Element element) {
        mob = null;
        this.element = element;
        setMaxStackSize(1);
    }

    public static int stage(ItemStack stack) {
        NBTTagCompound n = stack.getTagCompound();
        return n == null || !n.hasKey("Stage") ? 4 : Math.max(1, Math.min(5, n.getInteger("Stage")));
    }

    public static int age(ItemStack stack) {
        NBTTagCompound n = stack.getTagCompound();
        return n == null || !n.hasKey("DragonAge") ? 75 : n.getInteger("DragonAge");
    }

    @Override
    public void onUpdate(ItemStack stack, World w, Entity holder, int slot, boolean held) {
        if (element == null || w.isRemote || stack.hasTagCompound()) return;
        NBTTagCompound n = new NBTTagCompound();
        n.setInteger("Stage", 4);
        n.setInteger("DragonAge", 75);
        stack.setTagCompound(n);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer p, List<String> lines, boolean advanced) {
        if (element == null) return;
        lines.add(I18n.format("message." + CommonProxy.ID + ".skull." + element.name));
        lines.add(I18n.format("message." + CommonProxy.ID + ".skull.stage", stage(stack)));
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer p, World w, int x, int y, int z, int side, float dx,
        float dy, float dz) {
        ForgeDirection face = ForgeDirection.getOrientation(side);
        x += face.offsetX;
        y += face.offsetY;
        z += face.offsetZ;
        if (y < 0 || y >= Habitat.ceiling(w)
            || !p.canPlayerEdit(x, y, z, side, stack)
            || w.getBlock(x, y, z)
                .getCollisionBoundingBoxFromPool(w, x, y, z) != null)
            return false;
        if (w.isRemote) return true;
        ItemStack one = stack.copy();
        one.stackSize = 1;
        EntityPlacedSkull skull = new EntityPlacedSkull(w, one);
        skull.setLocationAndAngles(x + .5, y, z + .5, 0, 0);
        skull.turn(side == 1 ? p.rotationYaw : Math.round(p.rotationYaw / 90) * 90);
        if (w.spawnEntityInWorld(skull) && !p.capabilities.isCreativeMode) stack.stackSize--;
        return true;
    }
}
