package industries.angelic.mobrewindiceandfire;

import java.util.List;

import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.entity.WeaponBolt;

/**
 * What a weapon does on top of its damage. A blow that comes right after another one only deals what it has more, so
 * the bonus damages below add their size less the weapon's own.
 */
public enum WeaponPerk {

    NONE,
    CHITIN,
    STEEL_FIRE(Element.FIRE),
    STEEL_ICE(Element.ICE),
    STEEL_LIGHTNING(Element.LIGHTNING),
    BLOOD_FIRE(Element.FIRE),
    BLOOD_ICE(Element.ICE),
    BLOOD_LIGHTNING(Element.LIGHTNING),
    SWEEP,
    SLAP,
    DAGGER,
    GUST;

    private final Element element;

    WeaponPerk() {
        this(null);
    }

    WeaponPerk(Element element) {
        this.element = element;
    }

    static WeaponPerk steel(Element e) {
        return values()[STEEL_FIRE.ordinal() + e.ordinal()];
    }

    static WeaponPerk blood(Element e) {
        return values()[BLOOD_FIRE.ordinal() + e.ordinal()];
    }

    private boolean blooded() {
        return this == BLOOD_FIRE || this == BLOOD_ICE || this == BLOOD_LIGHTNING;
    }

    private boolean kindled() {
        return switch (element) {
            case FIRE -> Content.weaponFire;
            case ICE -> Content.weaponIce;
            case LIGHTNING -> Content.weaponLightning;
        };
    }

    void strike(EntityLivingBase victim, EntityLivingBase attacker, float damage) {
        if (victim.worldObj.isRemote) return;
        if (element != null) {
            if (kindled()) kindle(victim, attacker);
            return;
        }
        switch (this) {
            case CHITIN -> {
                if (victim.getCreatureAttribute() != EnumCreatureAttribute.ARTHROPOD)
                    victim.attackEntityFrom(DamageSource.generic, damage + 5);
            }
            case SWEEP -> sweep(victim, attacker);
            case SLAP -> {
                victim.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 100, 2));
                victim.addPotionEffect(new PotionEffect(Potion.confusion.id, 100, 2));
                victim.playSound("mob.slime.attack", 3, 1);
            }
            // Three blows a second, where a victim otherwise takes two.
            case DAGGER -> victim.hurtResistantTime = Math
                .min(victim.hurtResistantTime, victim.maxHurtResistantTime / 2 + 7);
            case GUST -> gust(victim, attacker);
            default -> {}
        }
    }

    private void kindle(EntityLivingBase victim, EntityLivingBase attacker) {
        boolean blood = blooded();
        Element foe = victim instanceof EntityIafDragon dragon ? dragon.element : null;
        switch (element) {
            case FIRE -> {
                if (blood && foe == Element.ICE) victim.attackEntityFrom(DamageSource.inFire, 13.5F);
                victim.setFire(blood ? 5 : 15);
            }
            case ICE -> {
                if (blood && foe == Element.FIRE) victim.attackEntityFrom(DamageSource.drown, 13.5F);
                Frozen.freeze(victim, blood ? 200 : 300);
                victim.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, blood ? 100 : 300, 2));
                if (blood) victim.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 100, 2));
            }
            case LIGHTNING -> {
                // A blow in the middle of the last swing calls no new bolt.
                if (!(attacker instanceof EntityPlayer) || attacker.swingProgress <= .2F)
                    victim.worldObj.addWeatherEffect(new WeaponBolt(victim, attacker));
                if (blood && (foe == Element.FIRE || foe == Element.ICE))
                    victim.attackEntityFrom(new DamageSource("lightningBolt"), 9.5F);
            }
        }
        knockBack(victim, 1, attacker.posX - victim.posX, attacker.posZ - victim.posZ);
    }

    /** Pushes away from a direction by a strength of our own, which vanilla's fixes at 0.4. */
    public static void knockBack(EntityLivingBase victim, double strength, double x, double z) {
        strength *= 1 - victim.getEntityAttribute(SharedMonsterAttributes.knockbackResistance)
            .getAttributeValue();
        double length = Math.sqrt(x * x + z * z);
        if (strength <= 0 || length < 1e-4) return;
        victim.motionX = victim.motionX / 2 - x / length * strength;
        victim.motionZ = victim.motionZ / 2 - z / length * strength;
        if (victim.onGround) victim.motionY = Math.min(.4, victim.motionY / 2 + strength);
        victim.velocityChanged = true;
    }

    private static void sweep(EntityLivingBase victim, EntityLivingBase attacker) {
        if (!(attacker instanceof EntityPlayer player)) return;
        float yaw = (float) Math.toRadians(player.rotationYaw);
        for (Object o : player.worldObj
            .getEntitiesWithinAABB(EntityLivingBase.class, victim.boundingBox.expand(1, .25, 1))) {
            EntityLivingBase other = (EntityLivingBase) o;
            if (other == player || other == victim
                || player.isOnSameTeam(other)
                || player.getDistanceSqToEntity(other) >= 9
                || other instanceof EntityPlayer p && !player.canAttackPlayer(p)) continue;
            knockBack(other, .4, MathHelper.sin(yaw), -MathHelper.cos(yaw));
            other.attackEntityFrom(DamageSource.causePlayerDamage(player), 1);
        }
        player.worldObj.playSoundAtEntity(player, "random.bow", 1, .6F);
        for (int i = -3; i <= 3; i++) ((WorldServer) player.worldObj).func_147487_a(
            "crit",
            player.posX - Math.sin(yaw + i * .3) * 1.5,
            player.posY + player.height * .6,
            player.posZ + Math.cos(yaw + i * .3) * 1.5,
            2,
            0,
            0,
            0,
            0);
    }

    private static void gust(EntityLivingBase victim, EntityLivingBase attacker) {
        victim.playSound(CommonProxy.ID + ":amphithere.gust", 1, 1);
        victim.playSound("mob.zombie.wood", .5F, 1);
        // Parrying is what a shield does here.
        if (victim instanceof EntityPlayer p && p.isBlocking()) p.clearItemInUse();
        float yaw = (float) Math.toRadians(attacker.rotationYaw);
        victim.motionX = victim.motionX / 2 - MathHelper.sin(yaw) * .6;
        victim.motionY = .8;
        victim.motionZ = victim.motionZ / 2 + MathHelper.cos(yaw) * .6;
        victim.velocityChanged = true;
        cloud(victim, 20);
    }

    /** A puff of cloud around a body. */
    public static void cloud(Entity e, int count) {
        if (e.worldObj instanceof WorldServer w) w.func_147487_a(
            "explode",
            e.posX,
            e.posY + e.height * .5,
            e.posZ,
            count,
            e.width,
            e.height * .4,
            e.width,
            .02);
    }

    @SideOnly(Side.CLIENT)
    public void describe(List<String> lines) {
        if (this == CHITIN) line(lines, EnumChatFormatting.GREEN, "chitin");
        if (element == null) return;
        if (blooded()) line(lines, EnumChatFormatting.GREEN, "blood." + element.name);
        if (kindled()) line(lines, switch (element) {
            case FIRE -> EnumChatFormatting.DARK_RED;
            case ICE -> EnumChatFormatting.AQUA;
            case LIGHTNING -> EnumChatFormatting.DARK_PURPLE;
        }, "perk." + element.name);
    }

    @SideOnly(Side.CLIENT)
    private static void line(List<String> lines, EnumChatFormatting color, String key) {
        lines.add(color + I18n.format("message." + CommonProxy.ID + "." + key));
    }

    /** Keeps a weapon's bolt off its owner and off what it knocked loose. */
    public static final class Bolts {

        @SubscribeEvent
        public void struck(EntityStruckByLightningEvent event) {
            if (event.lightning instanceof WeaponBolt bolt
                && (event.entity == bolt.owner || event.entity instanceof EntityItem
                    || event.entity instanceof EntityXPOrb))
                event.setCanceled(true);
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void drops(LivingDropsEvent event) {
            if (!Content.weaponLightning || !(event.source.getEntity() instanceof EntityPlayer p)
                || p.getHeldItem() == null
                || !(p.getHeldItem()
                    .getItem() instanceof GearTools.Perked tool)
                || tool.perk().element != Element.LIGHTNING) return;
            for (EntityItem drop : event.drops)
                ReflectionHelper.setPrivateValue(Entity.class, drop, true, "isImmuneToFire", "field_70178_ae");
        }
    }
}
