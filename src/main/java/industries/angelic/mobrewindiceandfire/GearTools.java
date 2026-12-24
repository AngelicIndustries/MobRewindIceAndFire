package industries.angelic.mobrewindiceandfire;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.item.Item;
import net.minecraft.item.Item.ToolMaterial;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Vanilla's tools with a perk. */
public final class GearTools {

    private GearTools() {}

    public interface Perked {

        WeaponPerk perk();
    }

    /** One of each, in the order sword, pickaxe, axe, shovel, hoe. */
    static final String[] NAMES = { "sword", "pickaxe", "axe", "shovel", "hoe" };
    static final String[][] PATTERNS = { { "#", "#", "H" }, { "###", " H ", " H " }, { "##", "#H", " H" },
        { "#", "H", "H" }, { "##", " H", " H" } };

    static Item[] set(ToolMaterial m, WeaponPerk perk) {
        return new Item[] { new Sword(m, 3 + m.getDamageVsEntity(), perk), new Pickaxe(m, perk), new Axe(m, perk),
            new Shovel(m, perk), new Hoe(m, perk) };
    }

    static class Sword extends ItemSword implements Perked {

        private final WeaponPerk perk;
        private final float damage;

        /** The damage comes on top of the bare hand's 1. */
        Sword(ToolMaterial m, float damage, WeaponPerk perk) {
            super(m);
            this.damage = damage;
            this.perk = perk;
        }

        @Override
        public WeaponPerk perk() {
            return perk;
        }

        final float damage() {
            return damage;
        }

        @Override
        public Multimap<String, AttributeModifier> getItemAttributeModifiers() {
            Multimap<String, AttributeModifier> attributes = HashMultimap.create();
            attributes.put(
                SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName(),
                new AttributeModifier(field_111210_e, "Weapon modifier", damage, 0));
            return attributes;
        }

        @Override
        public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
            if (Content.available(stack)) perk.strike(victim, attacker, damage);
            return super.hitEntity(stack, victim, attacker);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public boolean hasEffect(ItemStack stack, int pass) {
            return switch (perk) {
                case BLOOD_FIRE, BLOOD_ICE, BLOOD_LIGHTNING -> true;
                default -> super.hasEffect(stack, pass);
            };
        }
    }

    private static final class Pickaxe extends ItemPickaxe implements Perked {

        private final WeaponPerk perk;

        Pickaxe(ToolMaterial m, WeaponPerk perk) {
            super(m);
            this.perk = perk;
        }

        @Override
        public WeaponPerk perk() {
            return perk;
        }

        @Override
        public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
            if (Content.available(stack)) perk.strike(victim, attacker, 2 + toolMaterial.getDamageVsEntity());
            return super.hitEntity(stack, victim, attacker);
        }
    }

    private static final class Axe extends ItemAxe implements Perked {

        private final WeaponPerk perk;

        Axe(ToolMaterial m, WeaponPerk perk) {
            super(m);
            this.perk = perk;
        }

        @Override
        public WeaponPerk perk() {
            return perk;
        }

        @Override
        public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
            if (Content.available(stack)) perk.strike(victim, attacker, 3 + toolMaterial.getDamageVsEntity());
            return super.hitEntity(stack, victim, attacker);
        }
    }

    private static final class Shovel extends ItemSpade implements Perked {

        private final WeaponPerk perk;

        Shovel(ToolMaterial m, WeaponPerk perk) {
            super(m);
            this.perk = perk;
        }

        @Override
        public WeaponPerk perk() {
            return perk;
        }

        @Override
        public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
            if (Content.available(stack)) perk.strike(victim, attacker, 1 + toolMaterial.getDamageVsEntity());
            return super.hitEntity(stack, victim, attacker);
        }
    }

    private static final class Hoe extends ItemHoe implements Perked {

        private final WeaponPerk perk;

        Hoe(ToolMaterial m, WeaponPerk perk) {
            super(m);
            this.perk = perk;
        }

        @Override
        public WeaponPerk perk() {
            return perk;
        }

        @Override
        public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
            if (Content.available(stack)) perk.strike(victim, attacker, 0);
            stack.damageItem(2, attacker);
            return true;
        }

        @Override
        public boolean getIsRepairable(ItemStack stack, ItemStack other) {
            return net.minecraftforge.oredict.OreDictionary
                .itemMatches(theToolMaterial.getRepairItemStack(), other, false);
        }
    }
}
