package industries.angelic.mobrewindiceandfire;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.dispenser.BehaviorProjectileDispense;
import net.minecraft.dispenser.IPosition;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.ArrowNockEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.entity.EntityGearArrow;
import industries.angelic.mobrewindiceandfire.entity.EntityGearArrow.Kind;

/** Lets every bow shoot these arrows, and the dragonbone bow only its own. */
public final class Archery {

    static final class DragonBow extends ItemBow {

        @SideOnly(Side.CLIENT)
        private IIcon[] pulling;

        DragonBow() {
            setMaxDamage(584);
        }

        @Override
        public ItemStack onItemRightClick(ItemStack bow, World w, EntityPlayer p) {
            ArrowNockEvent event = new ArrowNockEvent(p, bow);
            if (net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event)) return event.result;
            if (p.capabilities.isCreativeMode || p.inventory.hasItem(Kind.DRAGONBONE.item))
                p.setItemInUse(bow, getMaxItemUseDuration(bow));
            return bow;
        }

        @Override
        public void onPlayerStoppedUsing(ItemStack bow, World w, EntityPlayer p, int left) {
            ArrowLooseEvent event = new ArrowLooseEvent(p, bow, getMaxItemUseDuration(bow) - left);
            if (net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event)) return;
            if (p.capabilities.isCreativeMode || p.inventory.hasItem(Kind.DRAGONBONE.item))
                shoot(p, bow, event.charge, Kind.DRAGONBONE, -1);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerIcons(IIconRegister icons) {
            itemIcon = icons.registerIcon(getIconString());
            pulling = new IIcon[3];
            for (int i = 0; i < 3; i++) pulling[i] = icons.registerIcon(getIconString() + "_pulling_" + i);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getItemIconForUseDuration(int stage) {
            return pulling[stage];
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(ItemStack stack, int pass, EntityPlayer p, ItemStack using, int left) {
            if (using == null || using.getItem() != this) return itemIcon;
            int drawn = using.getMaxItemUseDuration() - left;
            return pulling[drawn >= 18 ? 2 : drawn >= 13 ? 1 : 0];
        }
    }

    /** The slot of the first arrow another bow would take, if it is one of ours. */
    private static int slot(EntityPlayer p) {
        ItemStack[] slots = p.inventory.mainInventory;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == null) continue;
            Item item = slots[i].getItem();
            if (item == Items.arrow) return -1;
            Kind kind = Kind.of(item);
            if (kind != null && kind != Kind.DRAGONBONE && Content.active(item)) return i;
        }
        return -1;
    }

    @SubscribeEvent
    public void nock(ArrowNockEvent event) {
        if (event.result == null || !(event.result.getItem() instanceof ItemBow)
            || event.result.getItem() instanceof DragonBow
            || slot(event.entityPlayer) < 0) return;
        event.entityPlayer.setItemInUse(event.result, event.result.getMaxItemUseDuration());
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void loose(ArrowLooseEvent event) {
        if (event.bow == null || !(event.bow.getItem() instanceof ItemBow) || event.bow.getItem() instanceof DragonBow)
            return;
        int slot = slot(event.entityPlayer);
        if (slot < 0) return;
        shoot(
            event.entityPlayer,
            event.bow,
            event.charge,
            Kind.of(event.entityPlayer.inventory.mainInventory[slot].getItem()),
            slot);
        event.setCanceled(true);
    }

    /** Vanilla's shot with another arrow. Infinity only spares dragonbone arrows. */
    private static void shoot(EntityPlayer p, ItemStack bow, int charge, Kind kind, int slot) {
        float f = charge / 20F;
        f = Math.min(1, (f * f + f * 2) / 3);
        if (f < .1F) return;
        boolean free = p.capabilities.isCreativeMode || kind == Kind.DRAGONBONE && level(Enchantment.infinity, bow) > 0;
        if (!p.worldObj.isRemote) {
            EntityGearArrow arrow = new EntityGearArrow(p.worldObj, p, f * 2, kind);
            arrow.setIsCritical(f == 1);
            int power = level(Enchantment.power, bow), punch = level(Enchantment.punch, bow);
            if (power > 0) arrow.setDamage(arrow.getDamage() + power * .5 + .5);
            if (punch > 0) arrow.setKnockbackStrength(punch);
            if (level(Enchantment.flame, bow) > 0) arrow.setFire(100);
            if (free) arrow.canBePickedUp = 2;
            p.worldObj.spawnEntityInWorld(arrow);
        }
        bow.damageItem(1, p);
        p.worldObj.playSoundAtEntity(
            p,
            "random.bow",
            1,
            1 / (p.getRNG()
                .nextFloat() * .4F + 1.2F) + f * .5F);
        if (free) return;
        if (slot < 0) p.inventory.consumeInventoryItem(kind.item);
        else p.inventory.decrStackSize(slot, 1);
    }

    private static int level(Enchantment e, ItemStack bow) {
        return EnchantmentHelper.getEnchantmentLevel(e.effectId, bow);
    }

    /** Shoots an arrow from a dispenser. */
    static final class Dispense extends BehaviorProjectileDispense {

        private final Kind kind;

        Dispense(Kind kind) {
            this.kind = kind;
        }

        @Override
        protected IProjectile getProjectileEntity(World w, IPosition at) {
            EntityArrow arrow = new EntityGearArrow(w, at.getX(), at.getY(), at.getZ(), kind);
            arrow.canBePickedUp = 1;
            return arrow;
        }
    }
}
