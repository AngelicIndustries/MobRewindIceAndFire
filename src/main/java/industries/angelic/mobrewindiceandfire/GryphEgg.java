package industries.angelic.mobrewindiceandfire;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.entity.EntityHippogryph;

public final class GryphEgg extends Item {

    public GryphEgg() {
        setMaxStackSize(1);
    }

    public static ItemStack make(int variant) {
        ItemStack s = new ItemStack(CommonProxy.egg);
        s.setTagCompound(new NBTTagCompound());
        s.getTagCompound()
            .setInteger("Variant", variant);
        return s;
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer p, World w, int x, int y, int z, int face, float a, float b,
        float c) {
        EnumFacing dir = EnumFacing.getFront(face);
        x += dir.getFrontOffsetX();
        y += dir.getFrontOffsetY();
        z += dir.getFrontOffsetZ();
        if (y < 0 || y + 1 >= Habitat.ceiling(w)
            || !w.canMineBlock(p, x, y, z)
            || !p.canPlayerEdit(x, y, z, face, stack)) return false;
        if (w.isRemote) return true;
        EntityHippogryph baby = new EntityHippogryph(w);
        baby.setGrowingAge(-24000);
        baby.setScaleForAge(true);
        baby.setPosition(x + .5, y, z + .5);
        if (!w.getCollidingBoundingBoxes(baby, baby.boundingBox)
            .isEmpty()) return false;
        if (stack.hasTagCompound()) baby.setVariant(
            stack.getTagCompound()
                .getInteger("Variant"));
        baby.tame(p);
        if (!w.spawnEntityInWorld(baby)) return false;
        if (!p.capabilities.isCreativeMode) stack.stackSize--;
        return true;
    }
}
