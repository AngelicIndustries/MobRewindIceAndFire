package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityPixie extends Companion {

    private static final Potion[] GIFTS = { Potion.damageBoost, Potion.jump, Potion.moveSpeed, Potion.nightVision,
        Potion.digSpeed };
    private static final Potion[] CURSES = { Potion.weakness, Potion.confusion, Potion.moveSlowdown, Potion.blindness,
        Potion.digSlowdown };
    private int cooldown;
    public int houseDelay;

    private boolean shelter() {
        if (houseDelay > 0) {
            houseDelay--;
            return false;
        }
        if (ticksExisted % 40 != 0 || isTamed() || getHeldItem() != null) return false;
        int x = (int) Math.floor(posX), y = (int) Math.floor(posY), z = (int) Math.floor(posZ);
        for (int a = x - 2; a <= x + 2; a++) for (int b = y - 3; b <= y; b++) for (int c = z - 2; c <= z + 2; c++) {
            if (worldObj.blockExists(a, b, c) && worldObj.getBlock(a, b, c) == PixieHomes.house
                && worldObj.getBlockMetadata(a, b, c) == 0
                && worldObj.setBlockMetadataWithNotify(a, b, c, 1 + variant(), 3)) {
                setDead();
                return true;
            }
        }
        return false;
    }

    public EntityPixie(World w) {
        super(w, "pixie", .4F, .8F, 5);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.25);
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        return null;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    protected boolean accepts(ItemStack stack) {
        return !isTamed() ? stack.getItem() == Items.cake
            : stack.getItem() == Items.sugar && getHealth() < getMaxHealth();
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack stack = p.getHeldItem();
        if (!isTamed() && stack != null && PixieHomes.jar.accepts(stack)) {
            if (!worldObj.isRemote) {
                boolean shared = PixieHomes.jar.sharedEmpty(stack);
                consume(p);
                surrender();
                ItemStack filled = new ItemStack(PixieHomes.jar, 1, 1 + variant());
                if (!shared) entityDropItem(filled, 0);
                else if (p.getHeldItem() == null) p.inventory.setInventorySlotContents(p.inventory.currentItem, filled);
                else if (!p.inventory.addItemStackToInventory(filled)) p.dropPlayerItemWithRandomChoice(filled, false);
                setDead();
            }
            return true;
        }
        if (owns(p)) {
            if (!worldObj.isRemote) {
                if (stack != null && accepts(stack)) {
                    heal(5);
                    consume(p);
                    playSound(sound("taunt"), 1, 1);
                } else stay(!isSitting());
            }
            return true;
        }
        return super.interact(p);
    }

    private void surrender() {
        if (getHeldItem() == null) return;
        entityDropItem(getHeldItem(), 0);
        setCurrentItemOrArmor(0, null);
        cooldown = 3000;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (!worldObj.isRemote && getHeldItem() != null && rand.nextInt(3) == 0) {
            surrender();
            return true;
        }
        if (isTamed() && source.getEntity() != null
            && source.getEntity() == getOwner()
            && getDistanceSqToEntity(getOwner()) < 100) return false;
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!worldObj.isRemote && dead) surrender();
    }

    @Override
    protected void dropEquipment(boolean recent, int looting) {
        // A stolen stack is returned exactly once in onDeath, even when ordinary drops are disabled.
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        dropRoll(CommonProxy.dust, 2, looting);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.wings, 1);
    }

    @Override
    protected void travel(float side, float forward) {
        if (cooldown > 0) cooldown--;
        // Without an owner the game parses an empty id and catches the exception.
        EntityLivingBase owner = isTamed() ? getOwner() : null;
        if (owner != null && ticksExisted % 80 == 0 && getDistanceSqToEntity(owner) < 100)
            owner.addPotionEffect(new PotionEffect(GIFTS[variant()].id, 100, 0, true));
        if (isSitting()) {
            walk(0, 0);
            return;
        }
        if (owner != null && getDistanceSqToEntity(owner) > 16) {
            seek(owner.posX, owner.boundingBox.minY + 1.5, owner.posZ, .34);
            return;
        }
        EntityItem cake = food();
        if (cake != null) {
            if (getDistanceSqToEntity(cake) < 1.2) {
                EntityPlayer p = eat(cake);
                if (!isTamed() && p != null) {
                    surrender();
                    tame(p);
                    stay(true);
                }
                heal(5);
                glide(0, .04, 0, .5);
            } else seek(cake.posX, cake.posY + .2, cake.posZ, .21);
            return;
        }
        if (!isTamed() && (getHeldItem() != null || Config.steal && cooldown == 0)) {
            EntityPlayer p = worldObj.getClosestPlayerToEntity(this, 10);
            if (p != null && !p.capabilities.isCreativeMode && canEntityBeSeen(p)) {
                if (getHeldItem() != null) {
                    seek(2 * posX - p.posX, p.boundingBox.minY + 3, 2 * posZ - p.posZ, .27);
                    return;
                }
                if (getDistanceSqToEntity(p) < 3) steal(p);
                seek(p.posX, p.boundingBox.minY + 1.15, p.posZ, .18);
                return;
            }
        }
        if (!shelter()) wander(.105, false);
    }

    private void steal(EntityPlayer p) {
        int slot = -1, count = 0;
        for (int i = 9; i < p.inventory.mainInventory.length; i++) {
            ItemStack stack = p.inventory.mainInventory[i];
            if (stack != null && stack.isStackable() && rand.nextInt(++count) == 0) slot = i;
        }
        if (slot < 0) {
            cooldown = 200;
            return;
        }
        setCurrentItemOrArmor(0, p.inventory.getStackInSlotOnClosing(slot));
        p.inventory.markDirty();
        playSound(sound("taunt"), 1, 1);
        p.addPotionEffect(new PotionEffect(CURSES[variant()].id, 100));
        for (Object o : worldObj.getEntitiesWithinAABB(EntityPixie.class, boundingBox.expand(40, 40, 40)))
            ((EntityPixie) o).cooldown = 1000 + rand.nextInt(3000);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("StealCooldown", cooldown);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        cooldown = n.getInteger("StealCooldown");
    }

    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int angelica$getLuminance() {
        return CreatureLights.level(angelica$getLuminanceRGB());
    }

    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int angelica$getLuminanceRGB() {
        return CreatureLights.color(this);
    }

    @Override
    public float getCollisionBorderSize() {
        return .18F;
    }
}
