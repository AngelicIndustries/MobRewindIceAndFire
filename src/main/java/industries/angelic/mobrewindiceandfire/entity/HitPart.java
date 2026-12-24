package industries.angelic.mobrewindiceandfire.entity;

import java.util.function.Function;

import net.minecraft.entity.Entity;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import industries.angelic.behavioral.entity.body.MultipartRegistry;

/** A target, never a movement collider. Forge assigns IDs to the full array once, at spawn. */
public class HitPart extends EntityDragonPart implements JointFrame.Box {

    public interface Owner extends IEntityMultiPart {

        @Override
        default World func_82194_d() {
            return ((Entity) this).worldObj;
        }

        @Override
        default boolean attackEntityFromPart(EntityDragonPart part, DamageSource source, float damage) {
            return part instanceof HitPart hit && hit.active
                && hit.entityDragonObj == this
                && ((Entity) this).attackEntityFrom(source, damage * hit.harm);
        }
    }

    public interface BoundedOwner extends Owner {

        AxisAlignedBB partBounds();
    }

    // The published Behavioral snapshot scans every part. Newer builds can skip
    // distant rigs. Resolve the optional hook once, outside the collision loop.
    public static void registerBounds() {
        try {
            MultipartRegistry.class.getMethod("registerBounds", Class.class, Function.class)
                .invoke(null, BoundedOwner.class, (Function<BoundedOwner, AxisAlignedBB>) BoundedOwner::partBounds);
        } catch (NoSuchMethodException older) {
            // Individual hitboxes still work on the original registry.
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot register multipart bounds", ex);
        }
    }

    final Entity owner;
    boolean active;
    /** How much of the damage it passes on. */
    float harm = 1;

    HitPart(IEntityMultiPart parent, String name) {
        super(parent, name, .1F, .1F);
        owner = (Entity) parent;
    }

    static Entity target(Entity entity) {
        return entity instanceof HitPart hit ? hit.owner : entity;
    }

    public Entity parent() {
        return owner;
    }

    @Override
    public boolean canBeCollidedWith() {
        return active && owner.canBeCollidedWith() && (!worldObj.isRemote || !isLocalMount());
    }

    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    private boolean isLocalMount() {
        Entity viewer = net.minecraft.client.Minecraft.getMinecraft().renderViewEntity;
        return viewer != null && (owner.riddenByEntity == viewer || owner.ridingEntity == viewer);
    }

    @Override
    public boolean interactFirst(EntityPlayer player) {
        return active && player.interactWith(owner);
    }

    @Override
    public ItemStack getPickedResult(MovingObjectPosition hit) {
        return owner.getPickedResult(hit);
    }

    void shift(double x, double y, double z) {
        prevPosX = lastTickPosX = posX;
        prevPosY = lastTickPosY = posY;
        prevPosZ = lastTickPosZ = posZ;
        posX += x;
        posY += y;
        posZ += z;
        boundingBox.offset(x, y, z);
    }

    @Override
    public void bounds(double x, double y, double z, double rx, double ry, double rz) {
        prevPosX = lastTickPosX = active ? posX : x;
        prevPosY = lastTickPosY = active ? posY : y - ry;
        prevPosZ = lastTickPosZ = active ? posZ : z;
        active = true;
        width = (float) (2 * Math.max(rx, rz));
        height = (float) (2 * ry);
        setPosition(x, y - ry, z);
        boundingBox.setBounds(x - rx, y - ry, z - rz, x + rx, y + ry, z + rz);
    }
}
