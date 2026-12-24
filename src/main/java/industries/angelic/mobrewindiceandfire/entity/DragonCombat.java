package industries.angelic.mobrewindiceandfire.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.Dragonsteel;
import industries.angelic.mobrewindiceandfire.block.DragonForge;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** The attacks of a dragon and the moves that go with them. Its goals do the walking and flying. */
final class DragonCombat {

    /** Moves in the order of their entity states, from 41 on. Append only. */
    enum Act {

        NONE(0),
        BITE(35),
        ROAR(40),
        SHAKE(65),
        TAIL(40),
        CHARGE(30),
        WINGS(50),
        EPIC(60),
        EAT(20),
        SPEAK(15);

        final int ticks;

        Act(int ticks) {
            this.ticks = ticks;
        }
    }

    enum Air {
        SCORCH,
        HOVER,
        TACKLE
    }

    enum Ground {
        BITE,
        SHAKE,
        TAIL,
        WINGS,
        FIRE
    }

    private static final int STATE = 40, WARM_UP = 20, FULL = 40;
    private final EntityIafDragon mob;
    private final Random random;
    Act act = Act.NONE;
    int tick;
    Air air = Air.TACKLE;
    Ground ground = Ground.BITE;
    /** Whether it means to fight on the ground, and only flies to get there. */
    boolean grounded = true;
    private boolean landed, sees;
    private int fireTicks, lastStream, nextLook, forgeTicks;
    private float gape, prevGape;
    private Vec3 forge;

    DragonCombat(EntityIafDragon mob) {
        this.mob = mob;
        random = mob.getRNG();
    }

    /** Picks what it does next, among what the config allows. */
    void shuffle() {
        air = !DragonConfig.airAttacks ? Air.TACKLE : Air.values()[random.nextInt(3)];
        do ground = Ground.values()[random.nextInt(5)];
        while (ground == Ground.SHAKE && !DragonConfig.shakePrey || ground == Ground.TAIL && !DragonConfig.tailWhack
            || ground == Ground.WINGS && !DragonConfig.wingBlast);
    }

    void play(Act next) {
        act = next;
        tick = 0;
        landed = false;
        if (!mob.worldObj.isRemote) mob.worldObj.setEntityState(mob, (byte) (STATE + next.ordinal()));
    }

    /** On the client. Returns false for states that aren't its own. */
    boolean show(byte state) {
        if (state <= STATE || state >= STATE + Act.values().length) return false;
        play(Act.values()[state - STATE]);
        return true;
    }

    int duration() {
        return act == Act.CHARGE && mob.element == Element.ICE ? 25 : act.ticks;
    }

    /** Both sides, every tick. */
    void advance() {
        if (act != Act.NONE && ++tick >= duration()) act = Act.NONE;
        if (mob.breathing()) fireTicks++;
        else fireTicks = 0;
        prevGape = gape;
        gape = MathHelper.clamp_float(gape + (mob.breathing() ? .05F : -.05F), 0, 1);
    }

    /** Whether the breath is out, and not just on its way. */
    boolean streaming() {
        return mob.breathing() && (fireTicks > WARM_UP || forgeTicks > 0);
    }

    /** How far it has opened up to breathe: half for the breath to gather, all of it to let go. */
    float gape(float partial) {
        return prevGape + partial * (gape - prevGape);
    }

    float reach() {
        return Math.min(1, fireTicks / (float) FULL);
    }

    boolean busy() {
        return act == Act.BITE || act == Act.SHAKE || act == Act.TAIL || act == Act.WINGS;
    }

    /** Server only. The keys are bits 1 breath, 2 strike and 4 sprint. */
    void update(EntityLivingBase target, EntityPlayer rider, int keys) {
        advance();
        if (mob.riddenByEntity != null && rider == null || act == Act.SHAKE) shake();
        if (forgeTicks > 0 && (!mob.isSitting() || rider != null || mob.asleep() || target != null)) forgeTicks = 0;
        if (forgeTicks > 0) {
            forgeTicks--;
            stream(forge.xCoord, forge.yCoord, forge.zCoord);
        } else if (rider != null) ridden(rider, keys);
        else if (target != null && !mob.asleep()) fight(target);
        if (mob.breathing()) {
            boolean spent = rider == null && forgeTicks == 0 && fireTicks > mob.stage() * 25;
            if (spent) shuffle();
            if (spent || mob.asleep() || mob.ticksExisted - lastStream > 10) mob.breathing(false);
        }
        if (!mob.asleep() && random.nextInt(500) == 0) roar();
    }

    private double size() {
        return mob.renderScale() * 3;
    }

    private float bite() {
        return (int) mob.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .getAttributeValue();
    }

    boolean touches(EntityLivingBase e, double grow) {
        return mob.boundingBox.expand(grow, grow, grow)
            .intersectsWith(e.boundingBox);
    }

    private void fight(EntityLivingBase target) {
        if (mob.ticksExisted >= nextLook) {
            nextLook = mob.ticksExisted + 10;
            sees = mob.canEntityBeSeen(target);
            if (!sees && random.nextInt(4) == 0) shuffle();
        }
        strike(target);
        boolean near = touches(target, 2.5 + size() * .33);
        if (near && ground != Ground.FIRE && sees) engage(target);
        if (mob.airborne() && DragonConfig.airAttacks) {
            fly(target);
            if (!grounded) return;
        }
        if (ground != Ground.FIRE) return;
        if (mob.stage() < 2) {
            grounded = true;
            shuffle();
            mob.playSound(mob.sound("idle"), 1, 1.5F);
        } else if (sees && (grounded || mob.onGround)) shoot(target, false);
    }

    private void fly(EntityLivingBase target) {
        if (grounded) air = Air.TACKLE;
        switch (air) {
            case TACKLE -> {
                if (touches(target, 2)) {
                    target.attackEntityFrom(DragonBreath.source(mob, null), mob.stage() * 3);
                    grounded = true;
                    shuffle();
                    mob.land();
                } else if ((mob.isCollidedHorizontally || mob.onGround) && !mob.isInWater()
                    && mob.ticksExisted - mob.tookOff > 10) {
                        grounded = true;
                        mob.land();
                    } else if (!sees) shuffle();
            }
            case HOVER -> {
                if (sees) shoot(target, true);
            }
            // The flame runs along the ground from under the dragon to its prey and past it.
            case SCORCH -> stream(
                mob.posX + (target.posX - mob.posX) * fireTicks / FULL,
                target.posY,
                mob.posZ + (target.posZ - mob.posZ) * fireTicks / FULL);
        }
    }

    private void shoot(EntityLivingBase target, boolean hover) {
        if (DragonConfig.charges && (hover || random.nextInt(5) == 0)) {
            Vec3 mouth = mob.mouth();
            if (launches(
                target.posX - mouth.xCoord,
                target.posY + target.height * .5 - mouth.yCoord,
                target.posZ - mouth.zCoord)) shuffle();
        } else stream(target.posX, target.posY + target.height * .5, target.posZ);
    }

    /** One tick of a charge towards a direction. True as it leaves the mouth. */
    private boolean launches(double x, double y, double z) {
        if (act != Act.CHARGE) {
            play(Act.CHARGE);
            return false;
        }
        if (tick != (mob.element == Element.ICE ? 15 : 20)) return false;
        mob.playSound(mob.sound(mob.element == Element.LIGHTNING ? "breath_crackle" : "breath"), 4, 1);
        EntityDragonCharge.launch(mob, mob.element, mob.stage(), mob.mouth(), x, y, z);
        return true;
    }

    private void engage(EntityLivingBase target) {
        if (busy()) return;
        mob.getLookHelper()
            .setLookPositionWithEntity(target, 30, 30);
        switch (ground) {
            case TAIL -> play(Act.TAIL);
            case WINGS -> play(Act.WINGS);
            case SHAKE -> {
                if (random.nextBoolean() && mob.stage() > 1
                    && target.width < mob.width * .5F
                    && mob.riddenByEntity == null
                    && target.ridingEntity == null
                    && !(target instanceof EntityIafDragon)
                    && !(target instanceof net.minecraft.entity.boss.IBossDisplayData)) {
                    play(Act.SHAKE);
                    target.mountEntity(mob);
                } else play(Act.BITE);
            }
            default -> play(Act.BITE);
        }
    }

    /** Lands the blow of the move it is in. */
    private void strike(EntityLivingBase target) {
        boolean due = switch (act) {
            case BITE -> !landed && tick > 15 && tick < 25;
            case TAIL -> !landed && tick > 20 && tick < 30;
            case WINGS -> tick == 15 || tick == 25 || tick == 35;
            default -> false;
        };
        double reach = size() * .2574 * 2 + 2;
        if (!due || mob.getDistanceSqToEntity(target) > reach * reach || !mob.canEntityBeSeen(target)) return;
        landed = true;
        target.attackEntityFrom(DragonBreath.source(mob, null), bite());
        if (act != Act.BITE) {
            double yaw = Math.toRadians(mob.rotationYaw);
            DragonBreath.push(target, Math.sin(yaw), -Math.cos(yaw), mob.stage() * .6);
        }
        grounded = random.nextBoolean();
        shuffle();
    }

    /** What is in its mouth, if anything. */
    Entity prey() {
        return mob.riddenByEntity != null && mob.rider() == null ? mob.riddenByEntity : null;
    }

    private void shake() {
        Entity prey = prey();
        if (prey == null || act != Act.SHAKE || !prey.isEntityAlive()) {
            if (prey != null) prey.mountEntity(null);
            if (act == Act.SHAKE) act = Act.NONE;
            return;
        }
        if (tick <= 55) return;
        prey.mountEntity(null);
        float damage = bite() * 2;
        if (prey.attackEntityFrom(DragonBreath.source(mob, null), damage) && DragonConfig.healsFromBiting)
            mob.heal(damage * .5F);
        if (!(prey instanceof EntityPlayer)) mob.nourish(1);
        grounded = random.nextBoolean();
        shuffle();
    }

    /** Where the prey hangs while it is shaken, from the original's fit. */
    void carry(Entity prey) {
        float scale = mob.renderScale(), swing = tick - 25;
        double sway = tick > 25 && tick < 55
            ? 8 * MathHelper.clamp_float(MathHelper.sin((float) (Math.PI + swing * .25)), -.8F, .8F)
            : 0;
        double lift = tick > 30 ? 10 : Math.max(0, tick - 20);
        double angle = Math.toRadians(mob.renderYawOffset) + sway * .03, ahead = 1.35 * scale;
        prey.setPosition(
            mob.posX - Math.sin(angle) * ahead,
            mob.posY + (lift == 0 ? 0 : .035 * scale * (1 + lift * .5)) + prey.yOffset,
            mob.posZ + Math.cos(angle) * ahead);
        prey.fallDistance = 0;
    }

    private void ridden(EntityPlayer p, int keys) {
        int stage = mob.stage();
        if ((keys & 2) != 0) {
            double speed = mob.motionX * mob.motionX + mob.motionY * mob.motionY + mob.motionZ * mob.motionZ;
            if (DragonConfig.airAttacks && mob.airborne() && p.rotationPitch > -5 && speed > 1) {
                mob.tackling(true);
                for (Object o : mob.worldObj
                    .getEntitiesWithinAABB(EntityLivingBase.class, mob.boundingBox.expand(2, 2, 2))) {
                    EntityLivingBase e = (EntityLivingBase) o;
                    if (e != p && !mob.allied(e)) e.attackEntityFrom(DragonBreath.source(mob, null), stage * 3);
                }
            } else {
                mob.tackling(false);
                if (act != Act.BITE) play(Act.BITE);
                if (tick % 5 == 0) {
                    EntityLivingBase target = mob.faced(p, stage + mob.width);
                    if (target != null && !mob.allied(target)
                        && target.attackEntityFrom(DragonBreath.source(mob, null), bite())
                        && DragonConfig.healsFromBiting) mob.heal(bite() * .1F);
                }
            }
        } else mob.tackling(false);
        if ((keys & 1) == 0 || stage < 2) return;
        Vec3 look = p.getLookVec();
        if (DragonConfig.charges && random.nextInt(5) == 0) {
            launches(look.xCoord, look.yCoord, look.zCoord);
            lastStream = mob.ticksExisted;
            return;
        }
        double reach = 10 * stage;
        Vec3 eyes = Vec3.createVectorHelper(p.posX, p.posY + p.getEyeHeight(), p.posZ);
        Vec3 end = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        MovingObjectPosition aim = mob.worldObj.rayTraceBlocks(eyes, end);
        if (aim != null)
            end = mob.worldObj.getBlock(aim.blockX, aim.blockY, aim.blockZ) == Dragonsteel.input[mob.element.ordinal()]
                ? Vec3.createVectorHelper(aim.blockX + .5, aim.blockY + .5, aim.blockZ + .5)
                : aim.hitVec;
        stream(end.xCoord, end.yCoord, end.zCoord);
    }

    boolean powerForge(int x, int y, int z) {
        Vec3 aim = Vec3.createVectorHelper(x + .5, y + .5, z + .5), mouth = mob.mouth();
        if (forgeTicks > 0 && forge.distanceTo(aim) > .1 || mouth.distanceTo(aim) > 10 + mob.width) return false;
        MovingObjectPosition hit = mob.worldObj.rayTraceBlocks(mouth, aim);
        if (hit == null || hit.blockX != x || hit.blockY != y || hit.blockZ != z) return false;
        forge = aim;
        forgeTicks = 12;
        return true;
    }

    void stopForge() {
        forgeTicks = 0;
    }

    /** One tick of breath at a point. It takes a second to come and another to get all the way. */
    private void stream(double x, double y, double z) {
        lastStream = mob.ticksExisted;
        mob.breathing(true);
        if (!streaming()) {
            // So that the first of it already goes the right way.
            mob.aim(Vec3.createVectorHelper(x, y, z));
            return;
        }
        if (fireTicks % (mob.element == Element.LIGHTNING ? 7 : 5) == 0) mob.playSound(mob.sound("breath"), 4, 1);
        if ((mob.ticksExisted & 1) != 0) return;
        Vec3 start = mob.mouth();
        Vec3 throat = Vec3.createVectorHelper(mob.posX, mob.posY + mob.height * .65, mob.posZ);
        MovingObjectPosition wall = mob.worldObj.rayTraceBlocks(throat, start.addVector(0, 0, 0));
        if (wall != null) {
            mob.aim(wall.hitVec);
            return;
        }
        double far = forgeTicks > 0 ? 1 : reach();
        Vec3 end = Vec3.createVectorHelper(
            start.xCoord + (x - start.xCoord) * far,
            start.yCoord + (y - start.yCoord) * far,
            start.zCoord + (z - start.zCoord) * far);
        // 1.7.10 moves the first vector as it walks the blocks.
        MovingObjectPosition stop = mob.worldObj.rayTraceBlocks(start.addVector(0, 0, 0), end);
        boolean fueled = DragonForge.heat(mob.worldObj, stop, mob.element);
        if (forgeTicks > 0 && !fueled) {
            forgeTicks = 0;
            mob.breathing(false);
            return;
        }
        if (stop != null) end = stop.hitVec;
        mob.aim(stop == null ? Vec3.createVectorHelper(x, y, z) : end);
        if (fueled) return;
        along(start, end);
        if (stop != null) DragonBreath.burst(mob, end.xCoord, end.yCoord, end.zCoord);
        else if (far >= 1) DragonBreath.burst(
            mob,
            end.xCoord + random.nextFloat() * 3 - 1.5,
            end.yCoord + random.nextFloat() * 3 - 1.5,
            end.zCoord + random.nextFloat() * 3 - 1.5);
    }

    /** Whoever stands in the stream itself. */
    private void along(Vec3 start, Vec3 end) {
        AxisAlignedBB ray = AxisAlignedBB
            .getBoundingBox(
                Math.min(start.xCoord, end.xCoord),
                Math.min(start.yCoord, end.yCoord),
                Math.min(start.zCoord, end.zCoord),
                Math.max(start.xCoord, end.xCoord),
                Math.max(start.yCoord, end.yCoord),
                Math.max(start.zCoord, end.zCoord))
            .expand(1, 1, 1);
        List<EntityLivingBase> hit = new ArrayList<>();
        for (Object o : mob.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, ray)) {
            EntityLivingBase victim = (EntityLivingBase) o;
            AxisAlignedBB box = victim.boundingBox.expand(.65, .65, .65);
            if (victim != mob && (box.isVecInside(start) || box.calculateIntercept(start, end) != null))
                hit.add(victim);
        }
        int stage = mob.stage();
        for (EntityLivingBase victim : hit) DragonBreath.hit(
            mob,
            mob.element,
            victim,
            (float) (stage * DragonConfig.elementDamage[mob.element.ordinal()]),
            switch (mob.element) {
            case FIRE -> 5 + 5 * stage;
            case ICE -> 50 * stage;
            case LIGHTNING -> 3;
            });
    }

    /** Old dragons shake the nerves of everyone around but their own side. */
    void roar() {
        if (act == Act.SHAKE) return;
        boolean epic = DragonConfig.epicRoar && random.nextBoolean();
        int stage = mob.stage();
        if (act != (epic ? Act.EPIC : Act.ROAR)) {
            play(epic ? Act.EPIC : Act.ROAR);
            float pitch = (random.nextFloat() - random.nextFloat()) * .2F + 1;
            mob.playSound(
                mob.sound("roar"),
                epic ? 4 + Math.max(0, stage - 2) : 3 + Math.max(0, stage - 3),
                epic ? pitch * .7F : pitch);
        }
        if (stage < 4 || !DragonConfig.roars) return;
        int range = (stage - 3) * 30, time = (epic ? 50 : 30) * range;
        EntityLivingBase owner = mob.isTamed() ? mob.getOwner() : null;
        for (Object o : mob.worldObj
            .getEntitiesWithinAABB(EntityLivingBase.class, mob.boundingBox.expand(range, range, range))) {
            EntityLivingBase e = (EntityLivingBase) o;
            if (e == mob || e instanceof EntityIafDragon d && d.stage() >= stage) continue;
            boolean ours = owner != null
                && (e == owner || e instanceof EntityTameable pet && pet.isTamed() && pet.getOwner() == owner);
            e.addPotionEffect(new PotionEffect(ours ? Potion.damageBoost.id : Potion.weakness.id, time));
        }
    }
}
