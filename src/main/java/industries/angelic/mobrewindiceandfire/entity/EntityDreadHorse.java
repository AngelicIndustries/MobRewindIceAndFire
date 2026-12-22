package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityDreadHorse extends EntityHorse {

    public EntityDreadHorse(World w) {
        super(w);
        setHorseType(4);
        setGrowingAge(0);
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(25);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.3);
        setHealth(25);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setHorseType(4);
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
            if (riddenByEntity instanceof EntityDread.Knight knight && knight.getAttackTarget() != null
                && ticksExisted % 8 == 0) {
                getNavigator().tryMoveToEntityLiving(knight.getAttackTarget(), 1.3);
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
}
