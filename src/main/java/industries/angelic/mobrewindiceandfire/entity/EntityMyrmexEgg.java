package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

public final class EntityMyrmexEgg extends EntityLiving {

    private int age, caste;
    private String hiveId = "", owner = "";

    public EntityMyrmexEgg(World w) {
        super(w);
        setSize(.45F, .55F);
    }

    public void initialize(int type, boolean jungle, Hive hive, EntityPlayer player) {
        dataWatcher.updateObject(20, (byte) (jungle ? 1 : 0));
        caste = MathHelper.clamp_int(type, 0, 4);
        hiveId = hive == null ? "" : hive.id;
        if (player != null) owner = player.getUniqueID()
            .toString();
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
    }

    public boolean jungle() {
        return dataWatcher.getWatchableObjectByte(20) != 0;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected void updateEntityActionState() {}

    @Override
    public boolean attackEntityFrom(DamageSource src, float damage) {
        if (isDead || worldObj.isRemote || damage <= 0 || src == DamageSource.inWall) return false;
        if (!(src.getEntity() instanceof EntityPlayer p && p.capabilities.isCreativeMode)) {
            ItemStack stack = MyrmexItems.egg(jungle(), caste);
            entityDropItem(stack, 0);
        }
        setDead();
        return true;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (worldObj.isRemote || isDead
            || worldObj.canBlockSeeTheSky(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY),
                MathHelper.floor_double(posZ)))
            return;
        if (++age < Config.eggTicks) return;
        MyrmexHives data = MyrmexHives.get(worldObj);
        Hive hive = data.lookup(hiveId);
        if (hive == null && caste != 4) hive = data.nearest(posX, posY, posZ, jungle(), 40);
        if (hive == null && caste == 4) {
            hive = data.found(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY),
                MathHelper.floor_double(posZ),
                jungle());
            hiveId = hive.id;
            if (!owner.isEmpty()) hive.founder(owner);
        }
        EntityMyrmex baby = EntityMyrmex.create(worldObj, caste);
        baby.copyLocationAndAnglesFrom(this);
        baby.initialize(jungle(), hive, 0);
        if (worldObj.spawnEntityInWorld(baby)) {
            playSound("mob.slime.big", 1, .8F);
            setDead();
        } else age = Config.eggTicks - 100;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Age", age);
        n.setInteger("Caste", caste);
        n.setBoolean("Jungle", jungle());
        n.setString("HiveUUID", hiveId);
        n.setString("Founder", owner);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        initialize(n.getInteger("Caste"), n.getBoolean("Jungle"), null, null);
        age = n.getInteger("Age");
        hiveId = n.getString("HiveUUID");
        owner = n.getString("Founder");
    }
}
