package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAIOwnerHurtByTarget;
import net.minecraft.entity.ai.EntityAIOwnerHurtTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemSeeds;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.Blindfold;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityCockatrice extends Companion {

    private final PetOrders orders = new PetOrders(this, true);
    private int meleeDelay, contact, friends;
    private String trainer = "";

    public EntityCockatrice(World world) {
        super(world, "cockatrice", 1.1F, 1, 2);
        tasks.addTask(5, new EntityAIWander(this, .85));
        targetTasks.addTask(1, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new EntityAIHurtByTarget(this, false));
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(21, -1);
    }

    public int gazeTarget() {
        return dataWatcher.getWatchableObjectInt(21);
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        return null;
    }

    @Override
    public boolean interact(EntityPlayer player) {
        if (!owns(player)) return super.interact(player);
        ItemStack held = player.getHeldItem();
        if (held == null) {
            if (!worldObj.isRemote) {
                if (player.isSneaking()) orders.home(player);
                else orders.cycle(player);
            }
            return true;
        }
        if (held.getItem() == Items.rotten_flesh || held.getItem() instanceof ItemSeeds
            || held.getItem() == Items.nether_wart) {
            if (!worldObj.isRemote && getHealth() < getMaxHealth()) {
                heal(8);
                consume(player);
                playSound("random.eat", 1, 1);
            }
            return true;
        }
        return super.interact(player);
    }

    private boolean hostile(EntityLivingBase e) {
        return e instanceof IMob
            && !(e instanceof EntityCreeper || e instanceof EntityPigZombie || e instanceof EntityEnderman);
    }

    private void findTarget() {
        if (isChild() || worldObj.difficultySetting == EnumDifficulty.PEACEFUL || ticksExisted % 15 != 0) return;
        if (!isTamed()) {
            EntityPlayer near = worldObj.getClosestVulnerablePlayerToEntity(this, 24);
            if (near != null && canEntityBeSeen(near)) setAttackTarget(near);
        } else {
            double best = 256;
            for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(16, 6, 16))) {
                EntityLivingBase e = (EntityLivingBase) o;
                double d = getDistanceSqToEntity(e);
                if (d < best && hostile(e) && e.isEntityAlive() && canEntityBeSeen(e)) {
                    best = d;
                    setAttackTarget(e);
                }
            }
        }
    }

    private static boolean looking(EntityLivingBase from, EntityLivingBase to) {
        Vec3 dir = Vec3.createVectorHelper(
            to.posX - from.posX,
            to.posY + to.getEyeHeight() - from.posY - from.getEyeHeight(),
            to.posZ - from.posZ);
        double d = dir.lengthVector();
        return d > 0 && from.getLookVec()
            .dotProduct(dir.normalize()) > 1 - .6 * (1 + .1 * d) / d;
    }

    private void stare(EntityLivingBase victim) {
        if (gazeTarget() != victim.getEntityId() || ticksExisted % 20 == 0) {
            friends = 0;
            for (Object o : worldObj.getEntitiesWithinAABB(EntityCockatrice.class, boundingBox.expand(12, 8, 12))) {
                if (o != this && ((EntityCockatrice) o).gazeTarget() == victim.getEntityId()) friends++;
            }
            if (gazeTarget() == -1) playSound(sound("cry"), .8F, 1);
            dataWatcher.updateObject(21, victim.getEntityId());
        }
        int power = friends + (worldObj.difficultySetting == EnumDifficulty.HARD ? 1 : 0);
        victim.addPotionEffect(new PotionEffect(Potion.wither.id, 10, 2 + Math.min(power, 1)));
        victim.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 10, Math.min(power, 4)));
        victim.addPotionEffect(new PotionEffect(Potion.confusion.id, 200, 0));
        if (power >= 2 && victim.ticksExisted % 40 == 0) victim.attackEntityFrom(DamageSource.wither, power - 1);
        if (!isTamed() && victim instanceof EntityPlayer p) {
            String id = p.getUniqueID()
                .toString();
            if (!trainer.equals(id)) {
                trainer = id;
                contact = 0;
            }
            if (++contact >= Config.cockatriceGazeTime) {
                tame(p);
                trainer = "";
                contact = 0;
                dataWatcher.updateObject(21, -1);
            } else if (contact % 100 == 0) worldObj.setEntityState(this, (byte) 6);
        }
    }

    @Override
    protected void travel(float side, float forward) {
        if (meleeDelay > 0) meleeDelay--;
        if (isSitting() || isChild()) setAttackTarget(null);
        else if (getAttackTarget() == null) findTarget();
        EntityLivingBase enemy = getAttackTarget();
        if (enemy != null && (!enemy.isEntityAlive() || enemy == getOwner()
            || enemy instanceof EntityChicken
            || enemy instanceof EntityCockatrice
            || getDistanceSqToEntity(enemy) > 1024
            || enemy instanceof EntityPlayer p
                && (p.capabilities.disableDamage || worldObj.difficultySetting == EnumDifficulty.PEACEFUL))) {
            setAttackTarget(null);
            enemy = null;
        }
        if (enemy != null) {
            double dist = getDistanceSqToEntity(enemy);
            boolean melee = dist < 16 || isPotionActive(Potion.blindness)
                || enemy.isPotionActive(Potion.blindness)
                || Blindfold.wornBy(enemy);
            boolean visible = canEntityBeSeen(enemy);
            faceEntity(enemy, 30, 30);
            rotationYawHead = rotationYaw;
            if (!melee && visible && dist <= 24 * 24 && looking(this, enemy) && looking(enemy, this)) {
                getNavigator().clearPathEntity();
                stare(enemy);
                walk(0, 0);
                return;
            }
            if (melee && visible && dist < 3 && meleeDelay == 0) {
                swingItem();
                enemy.attackEntityFrom(DamageSource.causeMobDamage(this), 5);
                meleeDelay = 20;
            }
            if (ticksExisted % 10 == 0) getNavigator().tryMoveToEntityLiving(enemy, 1.15);
        } else if (isSitting()) {
            getNavigator().clearPathEntity();
            side = forward = 0;
        } else if (ticksExisted % 10 == 0) {
            if (orders.mode == PetOrders.FOLLOW && getOwner() != null && getDistanceSqToEntity(getOwner()) > 9)
                getNavigator().tryMoveToEntityLiving(getOwner(), 1.2);
            if (orders.mode == PetOrders.PATROL && orders.home != null
                && getDistanceSq(orders.home.posX, orders.home.posY, orders.home.posZ) > 144)
                getNavigator().tryMoveToXYZ(orders.home.posX, orders.home.posY, orders.home.posZ, 1);
        }
        if (gazeTarget() != -1) dataWatcher.updateObject(21, -1);
        walk(side, forward);
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (isChild()) return;
        dropRoll(Items.feather, 3, looting);
        dropRoll(CommonProxy.witherbone, 2, looting);
        dropItem(isBurning() ? Items.cooked_chicken : Items.chicken, 1 + rand.nextInt(3 + looting));
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.cockatriceEye, 1);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.cockatriceSkull, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        orders.write(n);
        n.setString("Trainer", trainer);
        n.setInteger("TamingLevel", contact);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        orders.read(n);
        trainer = n.getString("Trainer");
        contact = n.getInteger("TamingLevel");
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
