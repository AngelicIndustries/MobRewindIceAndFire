package industries.angelic.mobrewindiceandfire;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.entity.EntityDreadSkull;

final class LichStaff extends Item {

    LichStaff() {
        setMaxStackSize(1);
        setMaxDamage(100);
        setFull3D();
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World w, EntityPlayer p) {
        if (w.isRemote) return stack;
        NBTTagCompound data = p.getEntityData();
        String key = CommonProxy.ID + ".lastSkull";
        long now = w.getTotalWorldTime();
        long elapsed = now - data.getLong(key);
        if (data.hasKey(key) && elapsed >= 0 && elapsed < 4) return stack;
        if (w.spawnEntityInWorld(new EntityDreadSkull(w, p, null))) {
            stack.damageItem(1, p);
            data.setLong(key, now);
            w.playSoundAtEntity(
                p,
                "mob.zombie.infect",
                1,
                .75F + .5F * p.getRNG()
                    .nextFloat());
        }
        return stack;
    }

    @Override
    public boolean getIsRepairable(ItemStack stack, ItemStack repair) {
        return repair.getItem() == CommonProxy.dreadShard;
    }
}
