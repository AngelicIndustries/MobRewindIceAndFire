package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAIOwnerHurtByTarget;
import net.minecraft.entity.ai.EntityAIOwnerHurtTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.GryphEgg;

public final class EntityHippogryph extends Mount {

    private int feedings, flightTicks, attackDelay, chewTicks;

    public EntityHippogryph(World world) {
        super(world, "hippogryph", 1.7F, 1.6F, 8);
        getNavigator().setCanSwim(true);
        tasks.addTask(6, new EntityAIWander(this, 1));
        targetTasks.addTask(1, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new EntityAIHurtByTarget(this, false));
    }

    @Override
    public net.minecraft.entity.IEntityLivingData onSpawnWithEgg(net.minecraft.entity.IEntityLivingData data) {
        net.minecraft.entity.IEntityLivingData result = super.onSpawnWithEgg(data);
        if (variant() == 7) setVariant(rand.nextInt(7));
        return result;
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return isTamed() && matches(stack, Items.mushroom_stew, "rabbit_stew", "foodRabbitStew");
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return !isTamed() && isTamingFood(stack);
    }

    @Override
    public boolean isTamingFood(ItemStack stack) {
        return matches(stack, Items.chicken, "rabbit_foot", "rabbitFoot");
    }

    private void feed(EntityPlayer player) {
        heal(4);
        feedings++;
        if (player != null && feedings >= 4 && (feedings >= 8 || rand.nextInt(3) == 0)) {
            tame(player);
            stay(true);
            fly(false);
        }
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        EntityHippogryph baby = new EntityHippogryph(worldObj);
        baby.setVariant(rand.nextBoolean() ? variant() : ((EntityHippogryph) other).variant());
        return baby;
    }

    @Override
    protected void breed(Mount mate) {
        entityDropItem(GryphEgg.make(rand.nextBoolean() ? variant() : mate.variant()), .3F);
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack food = p.getHeldItem();
        if (accepts(food)) {
            if (!worldObj.isRemote) {
                consume(p);
                playSound("random.eat", 1, 1);
                feed(p);
            }
            return true;
        }
        if (owns(p) && food != null) {
            if (food.getItem() == Items.speckled_melon && variant() != 7) {
                if (!worldObj.isRemote) {
                    setVariant(7);
                    consume(p);
                    playSound("mob.zombie.infect", 1, 1);
                }
                return true;
            }
            if (food.getItem() instanceof ItemFood meat && meat.isWolfsFavoriteMeat()) {
                // Keep a held use key from switching to player eating on the last bite.
                if (!worldObj.isRemote && getHealth() < getMaxHealth()) {
                    heal(5);
                    consume(p);
                    playSound("random.eat", 1, 1);
                }
                return true;
            }
        }
        return super.interact(p);
    }

    @Override
    protected void command(EntityPlayer p) {
        if (p.isSneaking()) {
            if (hasHome()) detachHome();
            else setHomeArea(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY),
                MathHelper.floor_double(posZ),
                16);
        } else super.command(p);
    }

    @Override
    protected double seatHeight() {
        return 1.05;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    public boolean attackEntityAsMob(Entity victim) {
        if (victim == getOwner()) return false;
        swingItem();
        return victim.attackEntityFrom(DamageSource.causeMobDamage(this), 5);
    }

    private void hunt() {
        if (isTamed() || isChild() || getAttackTarget() != null || isInLove()) return;
        if (rand.nextInt(350) == 0) {
            EntityPlayer p = worldObj.getClosestVulnerablePlayerToEntity(this, 18);
            if (p != null && canEntityBeSeen(p)) {
                setAttackTarget(p);
                return;
            }
        }
        if (rand.nextInt(20) != 0) return;
        for (Object e : worldObj.getEntitiesWithinAABB(EntityAnimal.class, boundingBox.expand(12, 5, 12))) {
            EntityAnimal prey = (EntityAnimal) e;
            if (!(prey instanceof EntityTameable) && prey.width <= width
                && prey.isEntityAlive()
                && canEntityBeSeen(prey)) {
                setAttackTarget(prey);
                return;
            }
        }
    }

    @Override
    protected void walk(float side, float forward) {
        // 1.7.10 steps down by the full stepHeight even when leaves cut the upward step short.
        // Cap both halves of the step so we cannot sink through a bank or lily pad.
        float step = stepHeight;
        if (step > 0 && (onGround || motionY < 0)) {
            AxisAlignedBB b = boundingBox;
            AxisAlignedBB roof = AxisAlignedBB.getBoundingBox(b.minX, b.maxY, b.minZ, b.maxX, b.maxY + step, b.maxZ);
            for (AxisAlignedBB hit : worldObj.func_147461_a(roof)) {
                stepHeight = (float) hit.calculateYOffset(b, stepHeight);
            }
        }
        try {
            super.walk(side, forward);
        } finally {
            stepHeight = step;
        }
    }

    private int bypassId, approachUntil, crossUntil;
    private double launchX, launchZ;
    private double crossingY, landX, landZ;
    private int nextSurvey;

    // A ground path only accounts for the torso. Survey the approach before
    // walking the beak under a branch where there is no room to unfold.
    private double crossingHeight(Entity target) {
        double dx = target.posX - posX, dz = target.posZ - posZ;
        double length = Math.hypot(dx, dz);
        if (length < 2 || length > 32) return posY;
        int x0 = MathHelper.floor_double(Math.min(posX, target.posX)) - 9;
        int z0 = MathHelper.floor_double(Math.min(posZ, target.posZ)) - 9;
        int x1 = MathHelper.floor_double(Math.max(posX, target.posX)) + 9;
        int z1 = MathHelper.floor_double(Math.max(posZ, target.posZ)) + 9;
        if (!worldObj.checkChunksExist(x0, 0, z0, x1, 255, z1)) return posY;
        boolean blocked = false;
        double top = posY;
        double rx = 1 + 2.1 * Math.abs(dz / length), rz = 1 + 2.1 * Math.abs(dx / length);
        int steps = (int) Math.ceil(length);
        for (int i = 1; i <= steps; i++) {
            double x = posX + dx * i / steps, z = posZ + dz * i / steps;

            AxisAlignedBB column = AxisAlignedBB.getBoundingBox(x - rx, posY + .1, z - rz, x + rx, posY + 8, z + rz);
            for (AxisAlignedBB hit : worldObj.func_147461_a(column)) {
                if (hit.minY < posY + height + 1 && hit.maxY > posY + stepHeight
                    && hit.minX < x + width * .5
                    && hit.maxX > x - width * .5
                    && hit.minZ < z + width * .5
                    && hit.maxZ > z - width * .5) blocked = true;
                top = Math.max(top, hit.maxY);
            }
        }
        if (!blocked || top > posY + 7) return posY;
        if (!landing(target, top + 1, dx / length, dz / length)) return posY;
        // Leave room for the neck and for both open wings throughout the climb.
        double x = dx / length, z = dz / length, rise = top + 1 - posY;
        for (double back = 0; back <= 4; back += .5) {
            double bx = -back * x, bz = -back * z;
            if (!worldObj.func_147461_a(boundingBox.addCoord(bx, 0, bz))
                .isEmpty()) break;
            AxisAlignedBB lift = boundingBox.getOffsetBoundingBox(bx, 0, bz)
                .expand(1.1 * Math.abs(x) + 2.3 * Math.abs(z), 0, 1.1 * Math.abs(z) + 2.3 * Math.abs(x))
                .addCoord(x * .6, rise + .75, z * .6);
            lift.minY += .1;
            if (worldObj.func_147461_a(lift)
                .isEmpty()) {
                launchX = posX + bx;
                launchZ = posZ + bz;
                return top + 1.5;
            }
        }
        return posY;
    }

    // A target under a canopy needs a landing beside it. Check the approach
    // first so a blocked descent does not leave us hovering over the leaves.
    private boolean landing(Entity target, double top, double x, double z) {
        for (int distance = 0; distance <= 5; distance++) {
            for (int i = 0; i < (distance == 0 ? 1 : 8); i++) {
                double angle = Math.toRadians(45 * i);
                double dx = distance * Math.cos(angle), dz = distance * Math.sin(angle);
                double px = target.posX + x * dx - z * dz, pz = target.posZ + z * dx + x * dz;

                AxisAlignedBB descent = AxisAlignedBB
                    .getBoundingBox(px - 1.55, target.posY + .2, pz - 1.55, px + 1.55, top + height, pz + 1.55);
                if (worldObj.func_147461_a(descent)
                    .isEmpty()) {
                    landX = px;
                    landZ = pz;
                    return true;
                }
            }
        }
        return false;
    }

    private void pursue(Entity target, double speed) {
        if (bypassId != target.getEntityId()) approachUntil = 0;
        if (!airborne() && !isChild() && ticksExisted >= nextSurvey && (onGround || isInWater())) {
            nextSurvey = ticksExisted + 16;
            double y = crossingHeight(target);
            if (y > posY) {
                bypassId = target.getEntityId();
                crossingY = y;
                approachUntil = ticksExisted + 30;
                nextSurvey = approachUntil + 30;
            }
        }
        if (!airborne() && ticksExisted < approachUntil) {
            getNavigator().clearPathEntity();
            double dx = launchX - posX, dz = launchZ - posZ;
            float facing = (float) Math.toDegrees(Math.atan2(posX - target.posX, target.posZ - posZ));
            float turn = MathHelper.wrapAngleTo180_float(facing - rotationYaw);
            if (Math.hypot(dx, dz) > .17 || Math.abs(turn) > 5) {
                rotationYaw += MathHelper.clamp_float(turn, -30, 30);
                rotationYawHead = renderYawOffset = rotationYaw;
                setAIMoveSpeed(.29F);
                double a = Math.toRadians(rotationYaw);
                double push = Math.min(.29, Math.hypot(dx, dz)) / Math.max(.01, Math.hypot(dx, dz));
                walk(
                    (float) ((dx * Math.cos(a) + dz * Math.sin(a)) * push),
                    (float) ((dz * Math.cos(a) - dx * Math.sin(a)) * push));
                return;
            }
            fly(true);
            if (!airborne()) bypassId = 0;
            else {
                motionX = motionZ = 0;
                crossUntil = ticksExisted + 120;
            }
            approachUntil = 0;
        }
        if (airborne()) {
            if (bypassId == target.getEntityId() && ticksExisted < crossUntil
                && Math.hypot(target.posX - landX, target.posZ - landZ) < 7) {
                if (Math.hypot(landX - posX, landZ - posZ) < 1.3 && posY > target.posY) {
                    fly(false);
                    bypassId = 0;
                    nextSurvey = ticksExisted + 60;
                    motionX *= .5;
                    motionZ *= .5;
                    walk(0, 0);
                } else if (posY < crossingY - .6) seek(posX, crossingY, posZ, speed);
                else seek(landX, crossingY, landZ, speed);
            } else {
                bypassId = 0;
                seek(target.posX, target.posY + .2, target.posZ, speed);
            }
        } else {
            // Climb out of shallow water at a bank without bobbing along the whole path.
            if (isInWater() && isCollidedHorizontally) motionY = Math.max(.12, motionY);
            if (ticksExisted % 8 == 0) getNavigator().tryMoveToXYZ(target.posX, target.posY, target.posZ, 1.15);
            walk(moveStrafing, moveForward);
        }
    }

    @Override
    protected void travel(float side, float forward) {
        if (attackDelay > 0) attackDelay--;
        if (chewTicks > 0) chewTicks--;
        if (onGround && motionY <= 0) fly(false);
        EntityPlayer p = rider();
        if (p != null) {
            if (climb() > 0) fly(true);
            if (airborne()) {
                steer(p, .57);
                return;
            }
            rotationYaw = prevRotationYaw = rotationYawHead = renderYawOffset = p.rotationYaw;
            setAIMoveSpeed(.29F);
            walk(p.moveStrafing * .5F, p.moveForward);
            return;
        }
        if (isSitting()) {
            getNavigator().clearPathEntity();
            setAttackTarget(null);
            fly(false);
            walk(0, 0);
            return;
        }
        if (courting()) return;
        EntityItem treat = food();
        if (treat != null) {
            setAttackTarget(null);
            if (getDistanceSqToEntity(treat) <= 4) {
                // Hold the food goal between bites so a wander path or random takeoff cannot interrupt a stack.
                getNavigator().clearPathEntity();
                if (chewTicks == 0) {
                    feed(eat(treat, true));
                    chewTicks = 10;
                }
                walk(0, 0);
            } else pursue(treat, .3);
            return;
        }
        hunt();
        EntityLivingBase prey = getAttackTarget();
        if (prey != null) {
            double d = getDistanceSqToEntity(prey);
            if (!prey.isEntityAlive() || prey == getOwner()
                || d > 1024
                || prey instanceof EntityPlayer && ((EntityPlayer) prey).capabilities.disableDamage)
                setAttackTarget(null);
            else {
                if (d < 5 && attackDelay == 0 && canEntityBeSeen(prey)) {
                    attackEntityAsMob(prey);
                    attackDelay = 20;
                }
                if (prey.posY > posY + 2 && !isChild()) fly(true);
                pursue(prey, .38);
                return;
            }
        }
        if (!isChild() && onGround
            && rand.nextInt(450) == 0
            && worldObj.canBlockSeeTheSky(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY + height),
                MathHelper.floor_double(posZ))) {
            fly(true);
            goalTime = 24;
            goalX = posX;
            goalY = posY + 6;
            goalZ = posZ;
            flightTicks = 140 + rand.nextInt(180);
        }
        if (airborne()) {
            if (--flightTicks > 0 && !isInWater()) wander(.24, false);
            else glide(0, -.18, 0, .3);
        } else {
            if (isInWater()) motionY = .12;
            if (hasHome() && !isWithinHomeDistanceCurrentPosition() && ticksExisted % 20 == 0) {
                net.minecraft.util.ChunkCoordinates h = getHomePosition();
                getNavigator().tryMoveToXYZ(h.posX, h.posY, h.posZ, 1);
            }
            walk(side, forward);
        }
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (isChild()) return;
        dropRoll(Items.feather, 5, looting);
        dropRoll(Items.leather, 5, looting);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.talon, 1);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.skull, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Feedings", feedings);
        if (hasHome()) {
            net.minecraft.util.ChunkCoordinates h = getHomePosition();
            n.setIntArray("Home", new int[] { h.posX, h.posY, h.posZ });
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        feedings = n.getInteger("Feedings");
        int[] h = n.getIntArray("Home");
        if (h.length == 3) setHomeArea(h[0], h[1], h[2], 16);
    }
}
