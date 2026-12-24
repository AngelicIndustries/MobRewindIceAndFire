package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;

public final class EntityTrollStatue extends EntityLiving implements HitPart.BoundedOwner, Actor.Host {

    private final Actor actor = Actor.of(this);

    public EntityTrollStatue(World w) {
        super(w);
        targets = CreatureParts.create(this);
        setSize(1.2F, 3.5F);
        isImmuneToFire = true;
        func_110163_bv();
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
        dataWatcher.addObject(21, (byte) 0);
    }

    public int variant() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    /** How far it is mined, up to 9. */
    public int cracks() {
        return dataWatcher.getWatchableObjectByte(21);
    }

    public void setVariant(int value) {
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(value, 0, 2));
    }

    @Override
    public Actor actor() {
        return actor;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public void applyEntityCollision(Entity other) {}

    @Override
    protected void updateEntityActionState() {}

    @Override
    public void onLivingUpdate() {
        float yaw = rotationYaw;
        super.onLivingUpdate();
        rotationYaw = renderYawOffset = rotationYawHead = yaw;
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (src == DamageSource.outOfWorld) return super.attackEntityFrom(src, amount);
        if (worldObj.isRemote || isDead
            || src.getSourceOfDamage() != src.getEntity()
            || !(src.getEntity() instanceof EntityPlayer p)) return false;
        ItemStack tool = p.getHeldItem();
        if (tool == null || !(tool.getItem() instanceof ItemPickaxe || tool.getItem()
            .canHarvestBlock(Blocks.stone, tool))) return false;
        playSound("dig.stone", 1, 1);
        dataWatcher.updateObject(21, (byte) (cracks() + 1));
        if (cracks() >= 10 || p.capabilities.isCreativeMode) {
            if (!p.capabilities.isCreativeMode && worldObj.getGameRules()
                .getGameRuleBooleanValue("doTileDrops")) {
                if (EnchantmentHelper.getEnchantmentLevel(Enchantment.silkTouch.effectId, tool) > 0) {
                    ItemStack statue = new ItemStack(CommonProxy.statue);
                    statue.stackTagCompound = new NBTTagCompound();
                    statue.stackTagCompound.setInteger("Variant", variant());
                    if (hasCustomNameTag()) statue.setStackDisplayName(getCustomNameTag());
                    entityDropItem(statue, 1);
                } else dropItem(Item.getItemFromBlock(Blocks.cobblestone), 2 + rand.nextInt(4));
            }
            setDead();
        }
        return true;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Variant", variant());
        n.setInteger("Cracks", cracks());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        setVariant(n.getInteger("Variant"));
        dataWatcher.updateObject(21, (byte) n.getInteger("Cracks"));
    }

    private final CreatureParts targets;

    @Override
    public net.minecraft.util.AxisAlignedBB partBounds() {
        return targets == null ? null : targets.bounds;
    }

    @Override
    public net.minecraft.entity.boss.EntityDragonPart[] getParts() {
        return targets == null ? null : targets.parts;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (targets != null) targets.place(this);
    }
}
