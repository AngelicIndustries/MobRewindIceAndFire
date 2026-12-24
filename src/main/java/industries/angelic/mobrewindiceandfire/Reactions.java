package industries.angelic.mobrewindiceandfire;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.BlockChest;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.mobrewindiceandfire.block.CoinPile;
import industries.angelic.mobrewindiceandfire.entity.Companion;
import industries.angelic.mobrewindiceandfire.entity.EntityAmphithere;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatrice;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.FearGoal;

/** What the world makes of these creatures, and what they make of what happens around them. */
public final class Reactions {

    // Falling from the build limit takes under 100 ticks.
    private static final int SOFT_LANDING = 200;
    private static final Map<EntityPlayer, Long> flown = new WeakHashMap<>();

    static void install() {
        MinecraftForge.EVENT_BUS.register(new Reactions());
    }

    /** Remembers a rider in the air, so that leaving the saddle there doesn't kill them. */
    public static void riding(EntityPlayer rider, boolean airborne) {
        if (airborne) flown.put(rider, rider.worldObj.getTotalWorldTime());
        else flown.remove(rider);
    }

    @SubscribeEvent
    public void fall(LivingFallEvent event) {
        if (!(event.entityLiving instanceof EntityPlayer) || event.entityLiving.worldObj.isRemote) return;
        Long left = flown.remove(event.entityLiving);
        if (left != null && event.entityLiving.worldObj.getTotalWorldTime() - left < SOFT_LANDING)
            event.setCanceled(true);
    }

    @SubscribeEvent
    public void join(EntityJoinWorldEvent event) {
        if (!event.world.isRemote && event.entity instanceof EntityCreature mob) FearGoal.teach(mob);
    }

    @SubscribeEvent
    public void hurt(LivingHurtEvent event) {
        if (event.source.getEntity() instanceof EntityLivingBase attacker) alarm(event.entityLiving, attacker);
    }

    /** A rider's arrows don't hurt their own mount. */
    @SubscribeEvent
    public void shot(LivingAttackEvent event) {
        if (event.source.isProjectile() && event.entity instanceof Companion pet
            && event.entity.riddenByEntity instanceof EntityPlayer rider
            && event.source.getEntity() == rider
            && pet.owns(rider)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void targeted(LivingSetAttackTargetEvent event) {
        if (event.target != null) alarm(event.target, event.entityLiving);
    }

    private static void alarm(EntityLivingBase victim, EntityLivingBase attacker) {
        if (victim.worldObj.isRemote || attacker == victim) return;
        if (Content.amphitheres && Config.amphithereVillagerRange > 0 && victim instanceof EntityVillager)
            defend(EntityAmphithere.class, victim, attacker, Config.amphithereVillagerRange, 64);
        else if (Content.cockatrices && Config.cockatriceChickenRange > 0 && victim instanceof EntityChicken)
            defend(EntityCockatrice.class, victim, attacker, Config.cockatriceChickenRange, 10);
    }

    private static void defend(Class<? extends EntityTameable> guard, EntityLivingBase victim,
        EntityLivingBase attacker, double range, double height) {
        if (guard.isInstance(attacker) || attacker instanceof EntityPlayer player && player.capabilities.disableDamage)
            return;
        for (Object o : victim.worldObj
            .getEntitiesWithinAABB(guard, victim.boundingBox.expand(range, Math.min(height, range), range))) {
            EntityTameable mob = (EntityTameable) o;
            EntityLivingBase owner = mob.isTamed() ? mob.getOwner() : null;
            if (mob.isChild() || mob.isSitting()
                || mob.getAttackTarget() != null
                || owner != null && (owner == attacker
                    || attacker instanceof EntityTameable pet && pet.isTamed() && pet.getOwner() == owner))
                continue;
            mob.setAttackTarget(attacker);
        }
    }

    @SubscribeEvent
    public void open(PlayerInteractEvent event) {
        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
            && event.world.getBlock(event.x, event.y, event.z) instanceof BlockChest)
            rob(event.world, event.entityPlayer);
    }

    /** Looking straight down uses the held item on the dragon below. */
    @SubscribeEvent
    public void useOnMount(PlayerInteractEvent event) {
        EntityPlayer p = event.entityPlayer;
        if (event.action != PlayerInteractEvent.Action.LEFT_CLICK_BLOCK && !p.worldObj.isRemote
            && p.rotationPitch > 87
            && p.getHeldItem() != null
            && p.ridingEntity instanceof EntityIafDragon dragon
            && dragon.interact(p)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void smash(BlockEvent.BreakEvent event) {
        if (event.block instanceof BlockChest || event.block instanceof CoinPile) rob(event.world, event.getPlayer());
    }

    /** Wild dragons know what they own, asleep or not. */
    public static void rob(World world, EntityPlayer thief) {
        int range = Config.dragonGoldRange;
        if (world.isRemote || range == 0 || thief == null || thief.capabilities.disableDamage) return;
        List<?> dragons = world
            .getEntitiesWithinAABB(EntityIafDragon.class, thief.boundingBox.expand(range, range, range));
        for (Object o : dragons) ((EntityIafDragon) o).robbed(thief);
    }

    /** Whether a creature is one that villagers or livestock run from. */
    public static boolean wild(Entity e) {
        return e instanceof EntityLiving && !(e instanceof EntityTameable pet && pet.isTamed());
    }

    private Reactions() {}
}
