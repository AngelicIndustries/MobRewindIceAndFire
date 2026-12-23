package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityDreadHorse extends EntityHorse implements HitPart.BoundedOwner {

    public EntityDreadHorse(World w) {
        super(w);
        targets = CreatureParts.create(this);
        setHorseType(4);
        setGrowingAge(0);
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(25);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.3);
        setHealth(25);
        tasks.addTask(0, new EntityAIBase() {

            {
                setMutexBits(1);
            }

            @Override
            public boolean shouldExecute() {
                return riddenByEntity instanceof EntityDread.Knight;
            }

            @Override
            public void resetTask() {
                getNavigator().clearPathEntity();
            }
        });
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setHorseType(4);
    }

    @Override
    public boolean isTame() {
        return riddenByEntity instanceof EntityDread.Knight || super.isTame();
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData group) {
        return group;
    }

    @Override
    public boolean interact(EntityPlayer player) {
        return false;
    }

    @Override
    public int getTotalArmorValue() {
        return 4;
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float damage) {
        return !EntityDread.allied(src.getEntity()) && super.attackEntityFrom(src, damage);
    }

    @Override
    public void onLivingUpdate() {
        if (!worldObj.isRemote) {
            if (worldObj.difficultySetting == EnumDifficulty.PEACEFUL) {
                setDead();
                return;
            }
        }
        super.onLivingUpdate();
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
    public void moveEntity(double dx, double dy, double dz) {
        TerrainClearance.move(this, targets == null ? null : targets.clearance, dx, dy, dz, super::moveEntity);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (targets != null) targets.place(this);
    }
}
