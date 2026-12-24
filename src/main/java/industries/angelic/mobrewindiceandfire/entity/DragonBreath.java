package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.entity.act.Fling;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.CreatureArmor;
import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.Frozen;
import industries.angelic.mobrewindiceandfire.api.DragonBreathEvent;
import industries.angelic.mobrewindiceandfire.api.GriefEvent;
import industries.angelic.mobrewindiceandfire.block.DragonBlocks;
import industries.angelic.mobrewindiceandfire.block.DragonForge;
import industries.angelic.mobrewindiceandfire.block.Mausoleum;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** What breath and charges do where they land. */
public final class DragonBreath {

    private DragonBreath() {}

    /** Whether this dragon, or whoever else launched a charge, may change the world. */
    public static boolean griefs(EntityLivingBase source) {
        return source.worldObj.getGameRules()
            .getGameRuleBooleanValue("mobGriefing") && DragonConfig.griefing < 2
            && (DragonConfig.tamedGriefing || !(source instanceof EntityIafDragon dragon && dragon.isTamed()));
    }

    /** Whether a dragon's strength is enough for this block at all. */
    static boolean breakable(World w, int x, int y, int z, Block b, EntityLivingBase source) {
        return b.getExplosionResistance(source) < 1200 && b.getBlockHardness(w, x, y, z) >= 0
            && !(b instanceof BlockChest || b == Blocks.end_stone || b == Blocks.iron_bars)
            && !(b instanceof DragonForge || b instanceof Mausoleum || DragonBlocks.PROOF.contains(b))
            && b.canEntityDestroy(w, x, y, z, source);
    }

    static DamageSource source(EntityLivingBase attacker, Element element) {
        String name = element == null ? "dragon" : "dragon_" + element.name;
        DamageSource source = new DragonDamage(
            name,
            attacker,
            attacker instanceof EntityIafDragon && attacker.riddenByEntity instanceof EntityPlayer rider ? rider
                : attacker);
        return element == Element.FIRE ? source.setFireDamage() : source;
    }

    /** Where the stream of a dragon lands. */
    static void burst(EntityIafDragon d, double x, double y, double z) {
        if (!DragonBreathEvent.allows(d, x, y, z)) return;
        World w = d.worldObj;
        int cx = MathHelper.floor_double(x), cy = MathHelper.floor_double(y), cz = MathHelper.floor_double(z);
        int stage = d.stage(), r = stage <= 3 ? 1 : stage - 2;
        float f = r + .5F, wide = f * f;
        if (DragonConfig.breathTerrain && griefs(d) && GriefEvent.allows(d, x, y, z))
            for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) for (int k = -r; k <= r; k++) {
                int distance = i * i + j * j + k * k;
                if (stage <= 3 ? w.rand.nextBoolean() : w.rand.nextFloat() > distance / wide)
                    scorch(d, d.element, cx + i, cy + j, cz + k);
            }
        double reach = stage <= 3 ? 3.5 : 2.5 + f * 1.2;
        float damage = (float) (stage * DragonConfig.elementDamage[d.element.ordinal()]);
        int time = switch (d.element) {
            case FIRE -> 5 + 5 * stage;
            case ICE -> 50 * stage;
            case LIGHTNING -> 3;
        };
        for (Object o : w.getEntitiesWithinAABB(
            EntityLivingBase.class,
            AxisAlignedBB.getBoundingBox(cx, cy, cz, cx, cy, cz)
                .expand(reach, reach, reach)))
            hit(d, d.element, (EntityLivingBase) o, damage, time);
    }

    /** Where a charge lands. The source may be anything alive. */
    static void blast(EntityLivingBase d, Element element, int stage, double x, double y, double z) {
        World w = d.worldObj;
        int cx = MathHelper.floor_double(x), cy = MathHelper.floor_double(y), cz = MathHelper.floor_double(z);
        int rx = 2, ry = 2, rz = 2;
        boolean grief = DragonConfig.breathTerrain && griefs(d) && GriefEvent.allows(d, x, y, z);
        if (stage > 3) {
            int r = stage == 4 ? 2 : 3;
            rx = r + w.rand.nextInt(2);
            ry = r + w.rand.nextInt(2);
            rz = r + w.rand.nextInt(2);
            float f = (rx + ry + rz) * .333F + .5F, wide = f * f;
            // Take the middle out first, then burn what is left around it.
            for (int pass = 0; grief && pass < 2; pass++)
                for (int i = -rx; i <= rx; i++) for (int j = -ry; j <= ry; j++) for (int k = -rz; k <= rz; k++) {
                    float distance = i * i + j * j + k * k;
                    if (distance > wide) continue;
                    if (pass == 1) scorch(d, element, cx + i, cy + j, cz + k);
                    else if (w.rand.nextFloat() * 3 > distance / wide) destroy(d, cx + i, cy + j, cz + k);
                }
            rx++;
            ry++;
            rz++;
        } else
            if (grief) for (int i = -rx; i <= rx; i++) for (int j = -ry; j <= ry; j++) for (int k = -rz; k <= rz; k++) {
                if (w.rand.nextFloat() * 3 > i * i + j * j + k * k) destroy(d, cx + i, cy + j, cz + k);
                if (w.rand.nextBoolean()) scorch(d, element, cx + i, cy + j, cz + k);
            }
        int time = switch (element) {
            case FIRE -> 15;
            case ICE -> 400;
            case LIGHTNING -> 9;
        };
        for (Object o : w.getEntitiesWithinAABB(
            EntityLivingBase.class,
            AxisAlignedBB.getBoundingBox(cx - rx, cy - ry, cz - rz, cx + rx, cy + ry, cz + rz)))
            hit(d, element, (EntityLivingBase) o, Math.max(1, stage - 1) * 2, time);
        if (DragonConfig.explosive && stage > 2) w.createExplosion(d, x, y, z, Math.min(2, stage - 2), grief);
    }

    /** One victim of a burst, with what the element does to it: seconds of fire, ticks of ice or a push. */
    static boolean hit(EntityLivingBase d, Element element, EntityLivingBase victim, float damage, int time) {
        if (!victim.isEntityAlive() || victim == d || spares(d, victim) || !d.canEntityBeSeen(victim)) return false;
        boolean hurt = victim.attackEntityFrom(source(d, element), CreatureArmor.breathDamage(victim, damage));
        switch (element) {
            case FIRE -> victim.setFire(time);
            case ICE -> Frozen.freeze(victim, time);
            case LIGHTNING -> {
                if (hurt) push(victim, d.posX - victim.posX, d.posZ - victim.posZ, time * .1);
            }
        }
        return hurt;
    }

    private static boolean spares(EntityLivingBase d, EntityLivingBase victim) {
        return d instanceof EntityIafDragon dragon ? dragon.allied(victim)
            : victim == d.riddenByEntity || d.isOnSameTeam(victim)
                || victim instanceof EntityPlayer p && p.capabilities.disableDamage;
    }

    /** The original's knockback away from (dx, dz), which halves the speed it had. */
    static void push(EntityLivingBase victim, double dx, double dz, double strength) {
        strength *= 1 - victim.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.knockbackResistance)
            .getAttributeValue();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (strength <= 0 || length < 1e-4) return;
        double x = victim.motionX * .5 - dx / length * strength, z = victim.motionZ * .5 - dz / length * strength;
        double y = victim.onGround ? Math.min(.4, victim.motionY * .5 + strength) : victim.motionY;
        Fling.launch(victim, x, y, z);
    }

    private static void destroy(EntityLivingBase d, int x, int y, int z) {
        World w = d.worldObj;
        if (!w.blockExists(x, y, z)) return;
        Block b = w.getBlock(x, y, z);
        if (!b.isAir(w, x, y, z) && !b.getMaterial()
            .isLiquid() && breakable(w, x, y, z, b, d)) w.func_147480_a(x, y, z, false);
    }

    private static void scorch(EntityLivingBase d, Element element, int x, int y, int z) {
        World w = d.worldObj;
        if (!w.blockExists(x, y, z)) return;
        Block old = w.getBlock(x, y, z);
        if (old == Blocks.air || !breakable(w, x, y, z, old, d)) return;
        boolean opaque = old.isOpaqueCube();
        Block now = DragonBlocks.scorch(element, w, x, y, z, old);
        if (now != old && (now == Blocks.air || now == Blocks.ice || Content.active(now)))
            w.setBlock(x, y, z, now, DragonBlocks.changed(now) ? 1 : 0, 3);
        else now = old;
        if (!opaque || !now.isOpaqueCube()
            || element == Element.LIGHTNING
            || (element == Element.FIRE ? w.rand.nextBoolean() : w.rand.nextInt(9) != 0)) return;
        Block above = w.getBlock(x, y + 1, z), put = element == Element.FIRE ? Blocks.fire : DragonBlocks.iceSpikes;
        if (!above.isOpaqueCube() && !above.getMaterial()
            .isLiquid() && breakable(w, x, y + 1, z, above, d) && (put == Blocks.fire || Content.active(put)))
            w.setBlock(x, y + 1, z, put, 0, 3);
    }
}
