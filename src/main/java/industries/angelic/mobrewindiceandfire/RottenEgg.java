package industries.angelic.mobrewindiceandfire;

import net.minecraft.block.BlockDispenser;
import net.minecraft.dispenser.BehaviorProjectileDispense;
import net.minecraft.dispenser.IPosition;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatriceEgg;

public final class RottenEgg extends Item {

    public RottenEgg() {
        setMaxStackSize(16);
        BlockDispenser.dispenseBehaviorRegistry.putObject(this, new BehaviorProjectileDispense() {

            @Override
            protected IProjectile getProjectileEntity(World world, IPosition at) {
                return new EntityCockatriceEgg(world, at.getX(), at.getY(), at.getZ());
            }
        });
    }

    @SubscribeEvent
    public void lay(LivingUpdateEvent e) {
        if (Content.cockatrices && e.entityLiving instanceof EntityChicken hen
            && !hen.worldObj.isRemote
            && hen.timeUntilNextEgg == 1
            && !hen.isChild()
            && !hen.func_152116_bZ()
            && Config.rottenEggChance > 0
            && hen.getRNG()
                .nextInt(Config.rottenEggChance) == 0) {
            hen.dropItem(this, 1);
        }
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!Content.cockatrices) return stack;
        world.playSoundAtEntity(player, "random.bow", .5F, .4F / (itemRand.nextFloat() * .4F + .8F));
        if (!world.isRemote && world.spawnEntityInWorld(new EntityCockatriceEgg(world, player))
            && !player.capabilities.isCreativeMode) stack.stackSize--;
        return stack;
    }
}
