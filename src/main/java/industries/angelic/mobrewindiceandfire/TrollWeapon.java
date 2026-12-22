package industries.angelic.mobrewindiceandfire;

import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;

import com.google.common.collect.Multimap;

public final class TrollWeapon extends ItemSword {

    public final int weapon;

    public TrollWeapon(int index) {
        super(ToolMaterial.IRON);
        setMaxDamage(300);
        weapon = index;
    }

    @Override
    public Multimap<String, AttributeModifier> getItemAttributeModifiers() {
        Multimap<String, AttributeModifier> attrs = super.getItemAttributeModifiers();
        String key = SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName();
        attrs.removeAll(key);
        attrs.put(key, new AttributeModifier(field_111210_e, "Troll weapon", 15, 0));
        return attrs;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, EntityPlayer player, Entity entity) {
        if (player.worldObj.isRemote || player.capabilities.isCreativeMode) return false;
        NBTTagCompound data = player.getEntityData();
        String key = CommonProxy.ID + ".lastSlam";
        long now = player.worldObj.getTotalWorldTime();
        long elapsed = now - data.getLong(key);
        if (data.hasKey(key) && elapsed >= 0 && elapsed < 40) return true;
        data.setLong(key, now);
        return false;
    }
}
