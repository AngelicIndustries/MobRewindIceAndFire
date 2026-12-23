package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIRestrictSun;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityTroll extends EntityMob implements HitPart.BoundedOwner {

    public static final String[] TYPES = { "forest", "frost", "mountain" };
    public static final String[] WEAPONS = { "axe", "column", "column_forest", "column_frost", "hammer", "trunk",
        "trunk_frost" };
    private static final int[][] CHOICES = { { 5, 2, 0, 4 }, { 3, 6, 0, 4 }, { 1, 0, 4 } };
    private EntityLivingBase striking;
    private int windup;
    public int animation;
    public boolean horizontal;

    public EntityTroll(World w) {
        super(w);
        targets = CreatureParts.create(this);
        setSize(1.2F, 3.5F);
        stepHeight = 1;
        experienceValue = 15;
        tasks.addTask(1, new EntityAISwimming(this));
        tasks.addTask(2, new EntityAIRestrictSun(this));
        tasks.addTask(3, new EntityAIAttackOnCollide(this, 1, true));
        tasks.addTask(4, new EntityAIWander(this, .8));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityVillager.class, 15, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 10, false));
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(50);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.35);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(1);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
        dataWatcher.addObject(21, (byte) 5);
    }

    @Override
    public int getTotalArmorValue() {
        return 9;
    }

    public int variant() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    public int weapon() {
        return dataWatcher.getWatchableObjectByte(21);
    }

    @Override
    public boolean getCanSpawnHere() {
        return posY < worldObj.getHeightValue(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)) - 10
            && super.getCanSpawnHere();
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData data) {
        BiomeGenBase biome = worldObj
            .getBiomeGenForCoords(MathHelper.floor_double(posX), MathHelper.floor_double(posZ));
        int v = BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SNOWY) ? 1
            : BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.MOUNTAIN) ? 2 : 0;
        int[] choices = CHOICES[v];
        dataWatcher.updateObject(20, (byte) v);
        dataWatcher.updateObject(21, (byte) choices[rand.nextInt(choices.length)]);
        return super.onSpawnWithEgg(data);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float damage) {
        if (source.getSourceOfDamage() instanceof EntityArrow || "arrow".equals(source.getDamageType())) return false;
        return super.attackEntityFrom(source, damage);
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        if (windup != 0 || !(target instanceof EntityLivingBase living)) return false;
        windup = 20;
        striking = living;
        horizontal = rand.nextBoolean();
        worldObj.setEntityState(this, (byte) (horizontal ? 40 : 41));
        return true;
    }

    @Override
    public void handleHealthUpdate(byte event) {
        if (event == 40 || event == 41) {
            horizontal = event == 40;
            animation = 20;
        } else super.handleHealthUpdate(event);
    }

    @Override
    public void onLivingUpdate() {
        if (animation > 0) animation--;
        if (!worldObj.isRemote && isEntityAlive()) {
            if (worldObj.isDaytime() && worldObj.canBlockSeeTheSky(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY),
                MathHelper.floor_double(posZ))) {
                EntityTrollStatue stone = new EntityTrollStatue(worldObj);
                stone.setLocationAndAngles(posX, posY, posZ, renderYawOffset, 0);
                stone.setVariant(variant());
                if (hasCustomNameTag()) stone.setCustomNameTag(getCustomNameTag());
                if (worldObj.spawnEntityInWorld(stone)) {
                    playSound(CommonProxy.ID + ":turn_stone", 1, 1);
                    setDead();
                    return;
                }
            }
            if (ticksExisted % 30 == 0 && getHealth() < getMaxHealth()) heal(1);
            if (getAttackTarget() != null && rand.nextInt(100) == 0) playSound(sound("roar"), 1, 1);
            if (windup > 0 && --windup == 10) {
                playSound("random.explode", .55F, .75F);
                if (striking != null && striking.isEntityAlive()
                    && getDistanceSqToEntity(striking) < 5
                    && canEntityBeSeen(striking)
                    && super.attackEntityAsMob(striking)
                    && horizontal) {
                    double angle = Math.atan2(striking.posZ - posZ, striking.posX - posX);
                    striking.addVelocity(.9 * Math.cos(angle), .35, .9 * Math.sin(angle));
                }
                striking = null;
            }
        }
        super.onLivingUpdate();
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        dropItem(CommonProxy.trollLeather[variant()], 1 + rand.nextInt(4 + looting));
        int tusks = rand.nextInt(4 + looting) - 1;
        if (tusks > 0) dropItem(CommonProxy.trollTusk, tusks);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.trollSkull, 1);
        if (variant() == 0) dropItem(
            Item.getItemFromBlock(rand.nextBoolean() ? Blocks.red_mushroom : Blocks.brown_mushroom),
            1 + rand.nextInt(2));
        if (!Content.equipment || !Config.trollWeapons) return;
        if (rand.nextInt(3) == 0)
            entityDropItem(new ItemStack(CommonProxy.trollWeapons[weapon()], 1, rand.nextInt(250)), .5F);
        else {
            if (weapon() >= 5)
                entityDropItem(new ItemStack(Blocks.log, 2 + rand.nextInt(3), weapon() == 6 ? 1 : 0), .5F);
            else if (weapon() == 0 || weapon() == 4) {
                dropItem(weapon() == 0 ? Items.stick : Items.bone, 1 + rand.nextInt(2));
                dropItem(Item.getItemFromBlock(Blocks.cobblestone), 1 + rand.nextInt(2));
            } else dropItem(Item.getItemFromBlock(Blocks.stonebrick), 2 + rand.nextInt(3));
            if (weapon() == 6 || weapon() == 3) dropItem(Items.snowball, 1 + rand.nextInt(4));
        }
    }

    private String sound(String key) {
        return CommonProxy.ID + ":troll." + key;
    }

    @Override
    protected String getLivingSound() {
        return sound("idle");
    }

    @Override
    protected String getHurtSound() {
        return sound("hurt");
    }

    @Override
    protected String getDeathSound() {
        return sound("die");
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Variant", variant());
        n.setInteger("Weapon", weapon());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(n.getInteger("Variant"), 0, TYPES.length - 1));
        dataWatcher.updateObject(21, (byte) MathHelper.clamp_int(n.getInteger("Weapon"), 0, WEAPONS.length - 1));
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
