package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.IThrowableEntity;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.WeaponPerk;

/** Every arrow made from a creature's remains. */
public final class EntityGearArrow extends EntityArrow implements IThrowableEntity {

    public enum Kind {

        DRAGONBONE("dragonbone_arrow", 10),
        STYMPHALIAN("stymphalian_arrow", 3.5),
        AMPHITHERE("amphithere_arrow", 2.5),
        SEA_SERPENT("sea_serpent_arrow", 3),
        HYDRA("hydra_arrow", 5);

        public final String name;
        final double damage;
        public Item item;

        Kind(String name, double damage) {
            this.name = name;
            this.damage = damage;
        }

        public static Kind of(Item item) {
            for (Kind k : values()) if (k.item == item) return k;
            return null;
        }
    }

    private EntityLivingBase struck;

    public EntityGearArrow(World w) {
        super(w);
    }

    public EntityGearArrow(World w, double x, double y, double z, Kind kind) {
        super(w, x, y, z);
        become(kind);
    }

    public EntityGearArrow(World w, EntityLivingBase shooter, float speed, Kind kind) {
        super(w, shooter, speed);
        become(kind);
    }

    private void become(Kind kind) {
        dataWatcher.updateObject(17, (byte) kind.ordinal());
        setDamage(kind.damage);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(17, (byte) 0);
    }

    public Kind kind() {
        return Kind.values()[dataWatcher.getWatchableObjectByte(17) % Kind.values().length];
    }

    /** Whether it has come to rest in a block. EntityArrow only tells through its saved data. */
    private boolean resting() {
        NBTTagCompound n = new NBTTagCompound();
        super.writeEntityToNBT(n);
        return n.getByte("inGround") != 0;
    }

    @Override
    public boolean isInWater() {
        return kind() != Kind.SEA_SERPENT && super.isInWater();
    }

    @Override
    public void onUpdate() {
        double x = posX, y = posY, z = posZ;
        double mx = motionX, my = motionY, mz = motionZ;
        super.onUpdate();
        if (struck != null) {
            strike(struck, mx, mz);
            struck = null;
        }
        // It only moves in flight, and is left with the motion it had when it stops.
        if (isDead || x == posX && y == posY && z == posZ) return;
        Kind kind = kind();
        // Undoes gravity. A slow arrow sinks.
        if (kind == Kind.STYMPHALIAN && my != motionY && !resting())
            motionY += motionX * motionX + motionZ * motionZ < .01 ? .04 : .05;
        if (kind == Kind.AMPHITHERE && (ticksExisted == 1 || ticksExisted % 70 == 0))
            playSound(CommonProxy.ID + ":amphithere.gust", 1, 1);
        if (worldObj.isRemote) switch (kind) {
            case AMPHITHERE -> trail("explode", 0, 0, 0);
            case SEA_SERPENT -> {
                trail("bubble", 0, 0, 0);
                trail("splash", 0, 0, 0);
            }
            case HYDRA -> {
                trail("mobSpell", .1, 1, .1);
                trail("mobSpell", .1, 1, .1);
            }
            default -> {}
        }
    }

    private void trail(String particle, double a, double b, double c) {
        worldObj.spawnParticle(
            particle,
            posX + motionX * width + (rand.nextFloat() - 1) * width,
            posY + rand.nextFloat() * height,
            posZ + motionZ * width + (rand.nextFloat() - 1) * width,
            a,
            b,
            c);
    }

    // Vanilla's own knockback comes after the damage, so the effects wait for the end of the arrow's tick.
    public static final class Hits {

        @SubscribeEvent
        public void hurt(LivingHurtEvent event) {
            if (event.source.getSourceOfDamage() instanceof EntityGearArrow arrow && !arrow.worldObj.isRemote)
                arrow.struck = event.entityLiving;
        }
    }

    private void strike(EntityLivingBase victim, double mx, double mz) {
        switch (kind()) {
            case AMPHITHERE -> {
                double speed = Math.sqrt(mx * mx + mz * mz);
                if (speed < 1e-4) speed = 1;
                victim.motionX = victim.motionX / 2 + mx / speed * 1.4;
                victim.motionY += .6;
                victim.motionZ = victim.motionZ / 2 + mz / speed * 1.4;
                victim.velocityChanged = true;
                WeaponPerk.cloud(this, 30);
            }
            case HYDRA -> {
                victim.addPotionEffect(new PotionEffect(Potion.poison.id, 300, 0));
                if (shootingEntity instanceof EntityLivingBase shooter) shooter.heal((float) getDamage());
            }
            default -> {}
        }
    }

    @Override
    public void onCollideWithPlayer(EntityPlayer p) {
        if (worldObj.isRemote || arrowShake > 0 || !resting()) return;
        if (canBePickedUp == 1 ? !p.inventory.addItemStackToInventory(new ItemStack(kind().item))
            : canBePickedUp != 2 || !p.capabilities.isCreativeMode) return;
        playSound("random.pop", .2F, ((rand.nextFloat() - rand.nextFloat()) * .7F + 1) * 2);
        p.onItemPickup(this, 1);
        setDead();
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setString("Kind", kind().name);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        for (Kind k : Kind.values()) if (k.name.equals(n.getString("Kind"))) become(k);
        super.readEntityFromNBT(n);
    }

    @Override
    public Entity getThrower() {
        return shootingEntity;
    }

    @Override
    public void setThrower(Entity entity) {
        shootingEntity = entity;
    }
}
