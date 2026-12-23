package industries.angelic.mobrewindiceandfire;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

final class HydraHeart extends Item {

    HydraHeart() {
        setMaxStackSize(1);
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity holder, int slot, boolean selected) {
        if (!Content.hydras || world.isRemote
            || slot < 0
            || slot > 8
            || !(holder instanceof EntityPlayer p)
            || p.getHealth() >= p.getMaxHealth()) return;
        float ratio = p.getHealth() / Math.max(1, p.getMaxHealth());
        int strength = ratio < .25 ? 3 : ratio < .5 ? 2 : ratio < .75 ? 1 : 0;
        PotionEffect potion = p.getActivePotionEffect(Potion.regeneration);
        if (potion == null || potion.getAmplifier() < strength)
            p.addPotionEffect(new PotionEffect(Potion.regeneration.id, 900, strength, true));
    }
}
