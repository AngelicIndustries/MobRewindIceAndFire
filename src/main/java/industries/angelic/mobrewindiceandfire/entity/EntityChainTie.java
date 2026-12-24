package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.BlockWall;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityHanging;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;

/** The end of a chain on a wall. */
public final class EntityChainTie extends EntityHanging {

    public EntityChainTie(World w) {
        super(w);
        setSize(.6F, .875F);
        forceSpawn = true;
    }

    static EntityChainTie at(World w, int x, int y, int z) {
        for (Object o : w
            .getEntitiesWithinAABB(EntityChainTie.class, AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1))) {
            EntityChainTie tie = (EntityChainTie) o;
            if (tie.field_146063_b == x && tie.field_146064_c == y && tie.field_146062_d == z) return tie;
        }
        EntityChainTie tie = new EntityChainTie(w);
        tie.setPosition(x + .5, y + .5, z + .5);
        w.spawnEntityInWorld(tie);
        tie.clink();
        return tie;
    }

    private void clink() {
        playSound(CommonProxy.ID + ":gold_pile_step", 1, .7F);
    }

    @Override
    public void setPosition(double x, double y, double z) {
        field_146063_b = MathHelper.floor_double(x);
        field_146064_c = MathHelper.floor_double(y);
        field_146062_d = MathHelper.floor_double(z);
        posX = field_146063_b + .5;
        posY = field_146064_c + .5;
        posZ = field_146062_d + .5;
        if (boundingBox != null)
            boundingBox.setBounds(posX - .3, posY - .5, posZ - .3, posX + .3, posY + .375, posZ + .3);
    }

    // It has no side to face, and the superclass would move it to one.
    @Override
    public void setDirection(int direction) {}

    @Override
    public int getWidthPixels() {
        return 9;
    }

    @Override
    public int getHeightPixels() {
        return 9;
    }

    @Override
    public boolean onValidSurface() {
        return worldObj.getBlock(field_146063_b, field_146064_c, field_146062_d) instanceof BlockWall;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return source.getEntity() instanceof EntityPlayer && super.attackEntityFrom(source, amount);
    }

    @Override
    public boolean interactFirst(EntityPlayer p) {
        if (!worldObj.isRemote && !Chains.tie(p, field_146063_b, field_146064_c, field_146062_d, this)) {
            setDead();
            clink();
        }
        return true;
    }

    @Override
    public void onBroken(Entity by) {
        clink();
    }

    @Override
    public void setDead() {
        if (!isDead && !worldObj.isRemote) Chains.release(this);
        super.setDead();
    }

    @Override
    public boolean isInRangeToRenderDist(double distance) {
        return distance < 1024;
    }
}
