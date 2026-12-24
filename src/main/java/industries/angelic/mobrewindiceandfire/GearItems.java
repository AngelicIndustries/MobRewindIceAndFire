package industries.angelic.mobrewindiceandfire;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.entity.EntityGhostSword;
import industries.angelic.mobrewindiceandfire.entity.EntityPixieCharge;
import industries.angelic.mobrewindiceandfire.entity.EntityStymphalianFeather;
import industries.angelic.mobrewindiceandfire.entity.EntityTideTrident;

final class GearItems {

    private GearItems() {}

    /** Stands in for the item cooldowns of later versions. */
    static boolean ready(EntityPlayer p, Item item, int ticks) {
        String key = item.getUnlocalizedName() + ".last";
        long now = p.worldObj.getTotalWorldTime();
        long elapsed = now - p.getEntityData()
            .getLong(key);
        if (p.getEntityData()
            .hasKey(key) && elapsed >= 0
            && elapsed < ticks) return false;
        p.getEntityData()
            .setLong(key, now);
        return true;
    }

    /** A sword to the enchanting table, whose enchantments stand in for the trident's. */
    static final class TideTrident extends GearTools.Sword {

        TideTrident(ToolMaterial m) {
            super(m, 12, WeaponPerk.NONE);
        }

        @Override
        public ItemStack onItemRightClick(ItemStack stack, World w, EntityPlayer p) {
            p.setItemInUse(stack, getMaxItemUseDuration(stack));
            return stack;
        }

        @Override
        public int getMaxItemUseDuration(ItemStack stack) {
            return 72000;
        }

        @Override
        public EnumAction getItemUseAction(ItemStack stack) {
            return EnumAction.bow;
        }

        @Override
        public void onPlayerStoppedUsing(ItemStack stack, World w, EntityPlayer p, int left) {
            if (getMaxItemUseDuration(stack) - left < 10 || w.isRemote) return;
            stack.damageItem(1, p);
            if (stack.stackSize <= 0) return;
            if (!w.spawnEntityInWorld(new EntityTideTrident(p, stack.copy()))) return;
            w.playSoundAtEntity(p, "random.bow", 1, .5F);
            if (!p.capabilities.isCreativeMode) p.inventory.setInventorySlotContents(p.inventory.currentItem, null);
        }
    }

    static final class GhostSword extends GearTools.Sword {

        GhostSword(ToolMaterial m) {
            super(m, 5 + m.getDamageVsEntity(), WeaponPerk.NONE);
        }

        @Override
        public boolean onEntitySwing(EntityLivingBase holder, ItemStack stack) {
            if (holder.worldObj.isRemote) industries.angelic.mobrewindiceandfire.client.GearView.swing(holder);
            return false;
        }

        void shoot(EntityPlayer p, ItemStack stack) {
            if (!Content.available(stack) || !ready(p, this, 10)) return;
            if (!p.worldObj.spawnEntityInWorld(new EntityGhostSword(p, damage() / 2))) return;
            p.worldObj.playSoundAtEntity(p, "mob.zombie.infect", 1, 1);
            stack.damageItem(1, p);
            if (stack.stackSize <= 0) p.destroyCurrentEquippedItem();
        }
    }

    static final class FeatherBundle extends Item {

        @Override
        public ItemStack onItemRightClick(ItemStack stack, World w, EntityPlayer p) {
            if (w.isRemote || !ready(p, this, 15)) return stack;
            w.playSoundAtEntity(p, "random.bow", 1, 1);
            for (int i = 1; i <= 8; i++)
                w.spawnEntityInWorld(new EntityStymphalianFeather(p, p.rotationYawHead + 45 * i));
            if (!p.capabilities.isCreativeMode) stack.stackSize--;
            return stack;
        }
    }

    static final class PixieWand extends Item {

        PixieWand() {
            setMaxStackSize(1);
            setMaxDamage(500);
            setFull3D();
        }

        @Override
        public ItemStack onItemRightClick(ItemStack stack, World w, EntityPlayer p) {
            boolean endless = EnchantmentHelper.getEnchantmentLevel(Enchantment.infinity.effectId, stack) > 0;
            if (!p.capabilities.isCreativeMode && !endless && !p.inventory.hasItem(CommonProxy.dust)) return stack;
            p.swingItem();
            if (w.isRemote || !ready(p, this, 5)) return stack;
            if (!w.spawnEntityInWorld(new EntityPixieCharge(p))) return stack;
            if (!p.capabilities.isCreativeMode && !endless) p.inventory.consumeInventoryItem(CommonProxy.dust);
            w.playSoundAtEntity(p, CommonProxy.ID + ":pixie_wand", 1, .75F + .5F * itemRand.nextFloat());
            stack.damageItem(1, p);
            return stack;
        }
    }

    static final class PixieDust extends ItemFood {

        PixieDust() {
            super(1, .3F, false);
            setAlwaysEdible();
        }

        @Override
        protected void onFoodEaten(ItemStack stack, World w, EntityPlayer p) {
            Levitation.lift(p, 100, 1);
        }
    }

    static final class Ambrosia extends ItemFood {

        Ambrosia() {
            super(5, .6F, false);
            setAlwaysEdible();
            setMaxStackSize(1);
        }

        @Override
        protected void onFoodEaten(ItemStack stack, World w, EntityPlayer p) {
            if (w.isRemote) return;
            p.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 3600, 2));
            p.addPotionEffect(new PotionEffect(Potion.field_76444_x.id, 3600, 2));
            p.addPotionEffect(new PotionEffect(Potion.jump.id, 3600, 2));
        }

        @Override
        public ItemStack onEaten(ItemStack stack, World w, EntityPlayer p) {
            super.onEaten(stack, w, p);
            return new ItemStack(Items.bowl);
        }
    }

    static final class Cannoli extends ItemFood {

        Cannoli() {
            super(20, 2, false);
            setAlwaysEdible();
        }

        @Override
        protected void onFoodEaten(ItemStack stack, World w, EntityPlayer p) {
            if (!w.isRemote) p.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 3600, 2));
        }
    }
}
