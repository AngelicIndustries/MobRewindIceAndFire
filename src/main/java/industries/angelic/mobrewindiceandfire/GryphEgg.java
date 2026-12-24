package industries.angelic.mobrewindiceandfire;

import java.util.List;

import net.minecraft.block.BlockDispenser;
import net.minecraft.dispenser.BehaviorProjectileDispense;
import net.minecraft.dispenser.IPosition;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.entity.EntityHippogryphEgg;

public final class GryphEgg extends Item {

    public GryphEgg() {
        setMaxStackSize(1);
        BlockDispenser.dispenseBehaviorRegistry.putObject(this, new BehaviorProjectileDispense() {

            private ItemStack egg;

            @Override
            public ItemStack dispenseStack(net.minecraft.dispenser.IBlockSource source, ItemStack stack) {
                egg = stack;
                return super.dispenseStack(source, stack);
            }

            @Override
            protected IProjectile getProjectileEntity(World world, IPosition at) {
                return new EntityHippogryphEgg(world, at.getX(), at.getY(), at.getZ(), variant(egg));
            }
        });
    }

    public static ItemStack make(int variant) {
        ItemStack s = new ItemStack(CommonProxy.egg);
        s.setTagCompound(new NBTTagCompound());
        s.getTagCompound()
            .setInteger("Variant", variant);
        return s;
    }

    private static int variant(ItemStack egg) {
        return egg.hasTagCompound() ? egg.getTagCompound()
            .getInteger("Variant") : 0;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!Content.hippogryphs) return stack;
        world.playSoundAtEntity(player, "random.bow", .5F, .4F / (itemRand.nextFloat() * .4F + .8F));
        if (!world.isRemote && world.spawnEntityInWorld(new EntityHippogryphEgg(world, player, variant(stack)))
            && !player.capabilities.isCreativeMode) stack.stackSize--;
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(
            EnumChatFormatting.GRAY
                + StatCollector.translateToLocal("entity.mobrewindiceandfire.hippogryph.coat." + variant(stack)));
    }
}
