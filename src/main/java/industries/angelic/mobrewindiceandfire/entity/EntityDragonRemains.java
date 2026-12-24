package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

// A non-living entity keeps harvested dragons out of targeting, breeding and mount logic.
public final class EntityDragonRemains extends Entity implements HitPart.Owner {

    private final HitPart[] parts = BodyPose.parts(this);
    private final RestPose rest = new RestPose();
    private int sized = -1;
    private boolean female;

    public EntityDragonRemains(World w) {
        super(w);
        isImmuneToFire = true;
        ignoreFrustumCheck = true;
    }

    static boolean leave(EntityIafDragon d) {
        EntityDragonRemains body = new EntityDragonRemains(d.worldObj);
        body.setLocationAndAngles(d.posX, d.posY, d.posZ, d.renderYawOffset, 0);
        body.initialize(d.colorIndex(), d.days(), 0, !d.male());
        return d.worldObj.spawnEntityInWorld(body);
    }

    /** One that died long ago, picked down to the bones. */
    public static boolean bones(World w, java.util.Random r, Element type, double x, double y, double z) {
        EntityDragonRemains body = new EntityDragonRemains(w);
        body.setLocationAndAngles(x, y, z, r.nextInt(360), 0);
        int age = 10 + r.nextInt(100);
        body.initialize(type.ordinal() * 4 + r.nextInt(4), age, age / 5 / 2, r.nextBoolean());
        return w.spawnEntityInWorld(body);
    }

    @Override
    protected void entityInit() {
        dataWatcher.addObject(20, 0);
        dataWatcher.addObject(21, 0);
        dataWatcher.addObject(22, 0);
        dataWatcher.addObject(23, (byte) 0);
    }

    private void initialize(int color, int age, int taken, boolean female) {
        dataWatcher.updateObject(20, MathHelper.clamp_int(color, 0, 11));
        dataWatcher.updateObject(21, MathHelper.clamp_int(age, 5, 125));
        dataWatcher.updateObject(22, MathHelper.clamp_int(taken, 0, limit()));
        this.female = female;
        dataWatcher.updateObject(23, (byte) (female ? 0 : 1));
        positionParts();
    }

    public int color() {
        return dataWatcher.getWatchableObjectInt(20);
    }

    public int days() {
        return dataWatcher.getWatchableObjectInt(21);
    }

    public boolean male() {
        return dataWatcher.getWatchableObjectByte(23) != 0;
    }

    public int taken() {
        return dataWatcher.getWatchableObjectInt(22);
    }

    public int stage() {
        return Math.min(5, 1 + days() / 25);
    }

    public Element element() {
        return Element.values()[color() / 4];
    }

    public float scale() {
        return EntityIafDragon.scaleAt(days());
    }

    public boolean skeleton() {
        return taken() >= limit() / 2;
    }

    private int limit() {
        return days() / 5;
    }

    @Override
    public boolean interactFirst(EntityPlayer p) {
        if (isDead || taken() >= limit() || !p.capabilities.allowEdit) return false;
        ItemStack held = p.getHeldItem();
        // The heart comes out by hand: a bottle would take its place.
        if (held != null && (!DragonConfig.dropBlood || held.getItem() != Items.glass_bottle
            || skeleton()
            || taken() == limit() / 2 - 1)) return false;
        if (worldObj.isRemote) return true;
        int i = taken(), n = color() / 4;
        dataWatcher.updateObject(22, i + 1);
        if (held != null) {
            if (!p.capabilities.isCreativeMode && --held.stackSize == 0)
                p.inventory.setInventorySlotContents(p.inventory.currentItem, null);
            ItemStack blood = new ItemStack(DragonItems.blood[n]);
            if (!p.inventory.addItemStackToInventory(blood)) p.dropPlayerItemWithRandomChoice(blood, false);
            playSound("random.drink", 1, 1);
        } else if (i == limit() - 1) {
            ItemStack skull = new ItemStack(DragonItems.skull[n]);
            skull.stackTagCompound = new NBTTagCompound();
            skull.stackTagCompound.setInteger("Stage", stage());
            skull.stackTagCompound.setInteger("DragonAge", days());
            if (DragonConfig.dropSkull) entityDropItem(skull, .5F);
            setDead();
        } else if (i == limit() / 2 - 1) {
            if (DragonConfig.dropHeart) dropItem(DragonItems.heart[n], 1);
            if (female && stage() > 3) dropItem(DragonItems.egg[n * 4 + rand.nextInt(4)], 1);
        } else if (i >= limit() / 2) dropItem(DragonItems.bone, 1 + rand.nextInt(1 + days() / 25));
        else {
            int roll = rand.nextInt(female && stage() > 3 ? 102 : 100);
            if (roll >= 100) dropItem(DragonItems.egg[color()], 1);
            else if (roll < 60)
                dropItem(DragonItems.scales[color()], Math.max(1, days() / 25 + rand.nextInt(1 + limit())));
            else dropItem(DragonItems.flesh[n], 1 + rand.nextInt(1 + days() / 25));
        }
        if (held == null) playSound(i >= limit() / 2 ? "dig.stone" : "dig.cloth", .8F, 1);
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return !isDead;
    }

    @Override
    public boolean isPushedByWater() {
        return false;
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (src == DamageSource.outOfWorld
            || src.getEntity() instanceof EntityPlayer p && p.capabilities.isCreativeMode) {
            if (!worldObj.isRemote) setDead();
            return true;
        }
        return false;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!worldObj.isRemote) {
            if (taken() >= limit()) {
                setDead();
                return;
            }
            motionY = Math.max(-1, motionY - .08);
            moveEntity(0, motionY, 0);
            if (onGround) motionY = 0;
        }
        int look = color() * 128 + days();
        if (rest.kept(this, look)) return;
        positionParts();
        rest.placed(this, look);
    }

    private void positionParts() {
        float scale = scale();
        if (sized != days()) {
            sized = days();
            double x = posX, y = posY, z = posZ;
            setSize(scale, scale * .44F);
            setPosition(x, y, z);
        }
        BodyPose.of(element().name + "dragon")
            .place(this, parts, scale);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        n.setInteger("Color", color());
        n.setInteger("Days", days());
        n.setInteger("Harvested", taken());
        n.setBoolean("Female", female);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        initialize(n.getInteger("Color"), n.getInteger("Days"), n.getInteger("Harvested"), n.getBoolean("Female"));
    }

    @Override
    public EntityDragonPart[] getParts() {
        return parts;
    }
}
