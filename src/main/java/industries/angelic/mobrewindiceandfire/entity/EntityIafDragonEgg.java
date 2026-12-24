package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.S2CPacketSpawnGlobalEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.DragonItems;

public final class EntityIafDragonEgg extends EntityLiving {

    private String owner = "";
    private int age;

    public EntityIafDragonEgg(World world) {
        super(world);
        setSize(.46F, .6F);
        isImmuneToFire = true;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
    }

    public void initialize(int type, String player) {
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(type, 0, 11));
        owner = player;
    }

    public int type() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    public EntityIafDragon.Element element() {
        return EntityIafDragon.Element.values()[type() / 4];
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected void updateEntityActionState() {}

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public boolean isPushedByWater() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    public boolean attackEntityFrom(DamageSource src, float damage) {
        if (worldObj.isRemote || isDead || src.isFireDamage() || src == DamageSource.inWall || damage <= 0)
            return false;
        if (!(src.getEntity() instanceof EntityPlayer p && p.capabilities.isCreativeMode))
            dropItem(DragonItems.egg[type()], 1);
        setDead();
        return true;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (worldObj.isRemote || isDead) return;
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ);
        Block block = worldObj.getBlock(x, y, z);
        if (element() == EntityIafDragon.Element.ICE) {
            if (rand.nextInt(Config.iceEggFreezeChance) == 0
                && industries.angelic.mobrewindiceandfire.block.FrozenEgg.freeze(worldObj, x, y, z, type(), owner))
                setDead();
            return;
        }
        if (!warm() || ++age < Config.dragonEggTime) return;
        EntityIafDragon baby = element().create(worldObj);
        baby.setLocationAndAngles(posX, posY, posZ, rotationYaw, 0);
        baby.hatch(type() % 4, owner);
        if (hasCustomNameTag()) baby.setCustomNameTag(getCustomNameTag());
        if (!worldObj.spawnEntityInWorld(baby)) return;
        if (block == Blocks.fire) worldObj.setBlockToAir(x, y, z);
        // The bolt brings its own thunder.
        if (element() == EntityIafDragon.Element.LIGHTNING) flash();
        else playSound("random.fizz", 2.5F, 1);
        playSound(CommonProxy.ID + ":dragon.egg_hatch", 2.5F, 1);
        setDead();
    }

    /** A bolt that is only seen and heard. It would set fires as it is made, unless that is under the world. */
    private void flash() {
        EntityLightningBolt bolt = new EntityLightningBolt(worldObj, posX, -1000, posZ);
        bolt.setPosition(posX, posY, posZ);
        MinecraftServer.getServer()
            .getConfigurationManager()
            .sendToAllNear(posX, posY, posZ, 512, dimension, new S2CPacketSpawnGlobalEntity(bolt));
    }

    /** Whether it is where it hatches, for the wobble. */
    public boolean warm() {
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ);
        return switch (element()) {
            case FIRE -> worldObj.getBlock(x, y, z) == Blocks.fire;
            case ICE -> false;
            case LIGHTNING -> worldObj.canLightningStrikeAt(x, y + 1, z);
        };
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Color", type());
        tag.setString("OwnerUUID", owner);
        tag.setInteger("DragonAge", age);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        initialize(tag.getInteger("Color"), tag.getString("OwnerUUID"));
        age = tag.getInteger("DragonAge");
    }
}
