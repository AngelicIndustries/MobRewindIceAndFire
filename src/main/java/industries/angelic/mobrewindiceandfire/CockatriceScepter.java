package industries.angelic.mobrewindiceandfire;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import com.google.common.collect.MapMaker;

import industries.angelic.mobrewindiceandfire.entity.EntityTrollStatue;
import industries.angelic.mobrewindiceandfire.entity.HitPart;

/** While used, it withers everything its holder has looked at and still sees. */
public final class CockatriceScepter extends Item {

    private static final double RANGE = 32;
    // Each side works this out for itself, from the same look.
    // Entities with the same id count as equal, so the map has to go by identity.
    private static final Map<EntityPlayer, Set<EntityLivingBase>> TARGETS = new MapMaker().weakKeys()
        .makeMap();

    CockatriceScepter() {
        setMaxStackSize(1);
        setMaxDamage(700);
        setFull3D();
    }

    public static Set<EntityLivingBase> targets(EntityPlayer p) {
        ItemStack used = p.getItemInUse();
        Set<EntityLivingBase> targets = used != null && used.getItem() instanceof CockatriceScepter ? TARGETS.get(p)
            : null;
        return targets == null ? Collections.emptySet() : targets;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World w, EntityPlayer p) {
        TARGETS.remove(p);
        p.setItemInUse(stack, getMaxItemUseDuration(stack));
        return stack;
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.bow;
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World w, EntityPlayer p, int left) {
        TARGETS.remove(p);
    }

    @Override
    public void onUsingTick(ItemStack stack, EntityPlayer p, int left) {
        // A client doesn't tell its own player's use from another's here.
        Set<EntityLivingBase> targets = TARGETS.computeIfAbsent(p, k -> new LinkedHashSet<>());
        EntityLivingBase aimed = aim(p);
        if (aimed != null) targets.add(aimed);
        targets.removeIf(t -> !holds(p, t));
        if (p.worldObj.isRemote) return;
        boolean second = (getMaxItemUseDuration(stack) - left) % 20 == 0;
        for (EntityLivingBase target : targets) {
            target.addPotionEffect(new PotionEffect(Potion.wither.id, 40, 2));
            if (!second) continue;
            target.attackEntityFrom(DamageSource.wither, 2);
            stack.damageItem(1, p);
        }
    }

    private static Vec3 eyes(EntityPlayer p) {
        // Position and eye height mean different things on a player's own client, on another's and on the server.
        return Vec3.createVectorHelper(p.posX, p.boundingBox.minY + 1.62, p.posZ);
    }

    private static boolean affects(EntityLivingBase e) {
        return e.isEntityAlive() && !e.isPotionActive(Potion.blindness) && !(e instanceof EntityTrollStatue);
    }

    private static EntityLivingBase aim(EntityPlayer p) {
        Vec3 from = eyes(p), look = p.getLookVec();
        double x = look.xCoord * RANGE, y = look.yCoord * RANGE, z = look.zCoord * RANGE;
        Vec3 to = from.addVector(x, y, z);
        EntityLivingBase nearest = null;
        double best = RANGE;
        AxisAlignedBB path = p.boundingBox.addCoord(x, y, z)
            .expand(1, 1, 1);
        for (Object o : p.worldObj.getEntitiesWithinAABBExcludingEntity(p, path)) {
            Entity e = (Entity) o;
            Entity body = e instanceof HitPart part ? part.parent() : e;
            if (!(body instanceof EntityLivingBase living) || !affects(living)
                || !e.canBeCollidedWith()
                || body == p.ridingEntity) continue;
            float border = e.getCollisionBorderSize();
            AxisAlignedBB box = e.boundingBox.expand(border, border, border);
            MovingObjectPosition hit = box.calculateIntercept(from, to);
            double d = box.isVecInside(from) ? 0 : hit == null ? RANGE : from.distanceTo(hit.hitVec);
            if (d < best) {
                best = d;
                nearest = living;
            }
        }
        return nearest;
    }

    /** Whether the holder still looks roughly its way with nothing between them. */
    private static boolean holds(EntityPlayer p, EntityLivingBase target) {
        if (!p.isEntityAlive() || !affects(target) || target.worldObj != p.worldObj) return false;
        Vec3 from = eyes(p), look = p.getLookVec();
        double x = target.posX - from.xCoord, z = target.posZ - from.zCoord;
        double y = target.boundingBox.minY + target.getEyeHeight() - from.yCoord;
        double d = Math.sqrt(x * x + y * y + z * z);
        double slack = .2 * (1 + d * .1);
        return d < .5
            || (x * look.xCoord + y * look.yCoord + z * look.zCoord) / d > 1 - slack / d && p.canEntityBeSeen(target);
    }

    @Override
    public int getItemEnchantability() {
        return 0;
    }
}
