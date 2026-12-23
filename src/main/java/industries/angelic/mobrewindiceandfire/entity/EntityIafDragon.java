package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.CreatureArmor;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Dragonsteel.Barding;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.block.DragonForge;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public abstract class EntityIafDragon extends Mount {

    public enum Element {

        FIRE("fire", "red", "green", "bronze", "gray"),
        ICE("ice", "blue", "white", "sapphire", "silver"),
        LIGHTNING("lightning", "electric", "amythest", "copper", "black");

        public final String name;
        public final String[] colors;

        Element(String name, String... colors) {
            this.name = name;
            this.colors = colors;
        }

        public EntityIafDragon create(World w) {
            return switch (this) {
                case FIRE -> new FireDragon(w);
                case ICE -> new IceDragon(w);
                case LIGHTNING -> new LightningDragon(w);
            };
        }
    }

    public static final class FireDragon extends EntityIafDragon {

        public FireDragon(World w) {
            super(w, Element.FIRE);
        }
    }

    public static final class IceDragon extends EntityIafDragon {

        public IceDragon(World w) {
            super(w, Element.ICE);
        }
    }

    public static final class LightningDragon extends EntityIafDragon {

        public LightningDragon(World w) {
            super(w, Element.LIGHTNING);
        }
    }

    public static final Behavior<EntityIafDragon> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityIafDragon>targetSelector()
                    .add(1, "prey", PreyGoal::new)
                    .build(),
                ModernGoals.<EntityIafDragon>goalSelector()
                    .add(0, "rest", RestGoal::new)
                    .add(1, "court", MountGoals.Court::new)
                    .add(2, "swim", SwimGoal::new)
                    .add(3, "pursue", PursueGoal::new)
                    .add(4, "route", RouteGoal::new)
                    .add(5, "roam", RoamGoal::new)
                    .build(),
                ModernGoals.controls(d -> d.rider() != null || d.ridingEntity != null, .2)))
        .walk(WalkProfile.NATURAL)
        .motor(
            (body, behavior) -> new SwitchMotor<>(
                body,
                EntityIafDragon::swimming,
                SwitchMotor.<EntityIafDragon>flying(Mount::airborne, FLIGHT)
                    .create(body, behavior),
                new SteerMotor(
                    body,
                    SteerMotor.Profile.SWIMMER.withTurnRate(14)
                        .drifting())))
        // Its spine turns it only as far as the walls let it.
        .rotationOwnedByMob()
        .build();

    private static final float[] GROWTH = { 1, 3, 7, 12.5F, 20, 30 };
    private static final int MALE = 1, ASLEEP = 2, STREAM = 4, STOP_GROWTH = 8, SWIMMING = 16, PADDLING = 32;
    public final Element element;
    String bond = "";
    private final PetOrders orders = new PetOrders(this, false);
    final DragonBends bends = new DragonBends();
    private final HitPart[] parts = BodyPose.parts(this);
    private final TerrainClearance clearance = new TerrainClearance(parts, BodyPose.DRAGON_SPINE);
    private final RestPose rest = new RestPose();
    private final java.util.concurrent.atomic.AtomicBoolean leaveShoulder = new java.util.concurrent.atomic.AtomicBoolean();
    private final AtomicInteger pendingAttack = new AtomicInteger(-1);
    private Move[] wanderRoute;
    private int ageTicks, previousDay = -1, attackTimer, lastInput, commands, wakeTime, breathTicks, roar;
    private EntityLivingBase biting;
    public int bite;
    private float sleep, prevSleep, swim, prevSwim, stroke, prevStroke;

    public float swimPose(float partial) {
        return prevSwim + partial * (swim - prevSwim);
    }

    private float paddling, prevPaddling;

    float paddling(float partial) {
        return prevPaddling + partial * (paddling - prevPaddling);
    }

    public float stroke(float partial) {
        return prevStroke + partial * (stroke - prevStroke);
    }

    private boolean landing, den, leaveBody;

    EntityIafDragon(World w, Element element) {
        super(w, element.name + "_dragon", .78F, 1.2F, 4);
        this.element = element;
        isImmuneToFire = element == Element.FIRE;
        ignoreFrustumCheck = true;
        growTo(0, true);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(SharedMonsterAttributes.attackDamage);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(64);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        DragonBends.watch(this);
        dataWatcher.addObject(22, 0);
        dataWatcher.addObject(23, (byte) 0);
        dataWatcher.addObject(24, (byte) 50);
        for (int i = 25; i <= 27; i++) dataWatcher.addObject(i, 0F);
    }

    private boolean flag(int bit) {
        return (dataWatcher.getWatchableObjectByte(23) & bit) != 0;
    }

    private void flag(int bit, boolean on) {
        int bits = dataWatcher.getWatchableObjectByte(23);
        dataWatcher.updateObject(23, (byte) (on ? bits | bit : bits & ~bit));
    }

    private boolean swimming() {
        return flag(SWIMMING);
    }

    public boolean male() {
        return flag(MALE);
    }

    public boolean asleep() {
        return flag(ASLEEP);
    }

    public boolean breathing() {
        return flag(STREAM);
    }

    public int days() {
        return dataWatcher.getWatchableObjectInt(22);
    }

    public int hunger() {
        return dataWatcher.getWatchableObjectByte(24);
    }

    public int stage() {
        return Math.min(5, 1 + days() / 25);
    }

    public int roarTicks() {
        return roar;
    }

    public int colorIndex() {
        return element.ordinal() * 4 + variant();
    }

    public float sleeping(float partial) {
        return prevSleep + partial * (sleep - prevSleep);
    }

    public float renderScale() {
        return scaleAt(days());
    }

    static float scaleAt(int age) {
        int i = Math.min(4, age / 25);
        return (GROWTH[i] + (GROWTH[i + 1] - GROWTH[i]) * (age - 25 * i) / 25) / 3;
    }

    @Override
    public boolean isChild() {
        return stage() == 1;
    }

    @Override
    public void setScaleForAge(boolean child) {}

    @Override
    public int getTotalArmorValue() {
        int base = Math.round(1 + 19 * days() / 125F);
        int defense = 0;
        for (int slot = 1; slot <= 4; slot++) {
            ItemStack item = getEquipmentInSlot(slot);
            if (item != null && Content.available(item) && item.getItem() instanceof Barding piece)
                defense += piece.protection();
        }
        // Scale the bonus into the remaining protection below vanilla's invulnerability threshold.
        return base + Math.round((23 - base) * defense / 40F);
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData data) {
        flag(MALE, rand.nextBoolean());
        growTo(1 + rand.nextInt(80), true);
        return super.onSpawnWithEgg(data);
    }

    public void growTo(int days, boolean full) {
        days = MathHelper.clamp_int(days, 0, 125);
        ageTicks = days * 24000;
        dataWatcher.updateObject(22, days);
        float fraction = days / 125F;
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(Math.round(20 + 480 * fraction));
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.15 + .25 * fraction);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(Math.round(1 + 17 * fraction));
        getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(Math.min(1, fraction * 2));
        setHealth(full ? getMaxHealth() : Math.min(getHealth(), getMaxHealth()));
        experienceValue = stage() * 15;
        resize();
    }

    private void resize() {
        if (previousDay == days()) return;
        previousDay = days();
        double x = posX, y = posY, z = posZ;
        setScale(Math.min(7, renderScale() * 1.05F));
        setPosition(x, y, z);
    }

    public void nest(java.util.Random random, boolean underground) {
        flag(MALE, random.nextBoolean());
        flag(STOP_GROWTH, true);
        den = underground;
        flag(ASLEEP, den);
        setVariant(random.nextInt(4));
        growTo(den ? 75 + random.nextInt(50) : 52 + random.nextInt(8), true);
        rotationYawHead = renderYawOffset = rotationYaw;
        orders.home = new net.minecraft.util.ChunkCoordinates(
            MathHelper.floor_double(posX),
            MathHelper.floor_double(posY),
            MathHelper.floor_double(posZ));
    }

    public void hatch(int color, String owner) {
        growTo(0, true);
        setVariant(color);
        flag(MALE, rand.nextBoolean());
        if (owner != null && !owner.isEmpty()) {
            func_152115_b(owner);
            setTamed(true);
            orders.mode = PetOrders.FOLLOW;
        }
    }

    @Override
    public boolean canBreatheUnderwater() {
        return element == Element.ICE;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    public boolean shouldDismountInWater(Entity rider) {
        return false;
    }

    @Override
    protected double seatHeight() {
        return renderScale() * (airborne() ? .98 : .91) - .36;
    }

    @Override
    protected EntityPlayer rider() {
        return riddenByEntity instanceof EntityPlayer p && owns(p) && stage() >= 3 ? p : null;
    }

    @Override
    public boolean isTamingFood(ItemStack stack) {
        return stack != null && stack.getItem() == DragonItems.creativeMeal;
    }

    private boolean edible(ItemStack stack) {
        return stack != null && (stack.getItem() instanceof ItemFood food && food.isWolfsFavoriteMeat()
            || element == Element.ICE && (stack.getItem() == Items.fish || stack.getItem() == Items.cooked_fished));
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return stack != null && stack.getItem() == DragonItems.stew[element.ordinal()];
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        EntityIafDragon baby = element.create(worldObj);
        baby.hatch(variant(), func_152113_b());
        return baby;
    }

    // Adults are wider than the shared three-block courtship radius.
    @Override
    protected double matingReach() {
        return 35;
    }

    @Override
    protected void breed(Mount mate) {
        EntityIafDragon mother = male() ? (EntityIafDragon) mate : this;
        int type = element.ordinal() * 4 + rand.nextInt(4);
        EntityIafDragonEgg egg = new EntityIafDragonEgg(worldObj);
        egg.initialize(type, mother.func_152113_b());
        egg.setLocationAndAngles(mother.posX, mother.posY + .1, mother.posZ, 0, 0);
        if (!worldObj.spawnEntityInWorld(egg)) mother.dropItem(DragonItems.egg[type], 1);
    }

    @Override
    public boolean interact(EntityPlayer p) {
        ItemStack stack = p.getHeldItem();
        if (stack != null && stack.getItem() == DragonItems.creativeMeal
            && p.capabilities.isCreativeMode
            && !isTamed()) {
            if (!worldObj.isRemote) {
                tame(p);
                den = false;
                flag(STOP_GROWTH, false);
                wake();
                feed(20);
                heal(getMaxHealth());
            }
            return true;
        }
        if (!owns(p)) return false;
        if (stack != null && stack.getItem() instanceof SummoningCrystal crystal) return crystal.bind(this, p, stack);
        if (ridingEntity == p && stack == null) {
            if (!worldObj.isRemote) leaveShoulder.set(true);
            return true;
        }
        if (stack != null && Content.available(stack) && stack.getItem() instanceof Barding piece) {
            if (worldObj.isRemote) return true;
            ItemStack old = getEquipmentInSlot(piece.slot);
            if (old != null && old.isItemEqual(stack)) return true;
            ItemStack replacement = stack.copy();
            replacement.stackSize = 1;
            setCurrentItemOrArmor(piece.slot, replacement);
            setEquipmentDropChance(piece.slot, 2);
            consume(p);
            if (old != null && !p.inventory.addItemStackToInventory(old)) p.dropPlayerItemWithRandomChoice(old, false);
            return true;
        }
        if (stack != null && stack.getItem() == net.minecraft.init.Items.shears && p.isSneaking()) {
            if (!worldObj.isRemote) for (int i = 4; i >= 1; i--) {
                ItemStack old = getEquipmentInSlot(i);
                if (old == null || !(old.getItem() instanceof Barding)) continue;
                setCurrentItemOrArmor(i, null);
                if (!p.inventory.addItemStackToInventory(old)) p.dropPlayerItemWithRandomChoice(old, false);
            }
            return true;
        }
        if (stack == null) {
            if (!worldObj.isRemote) {
                wake();
                if (p.isSneaking()) orders.cycle(p);
                else if (stage() == 1 && p.riddenByEntity == null
                    && p.ridingEntity == null
                    && ridingEntity == null
                    && riddenByEntity == null
                    && !getLeashed()) {
                        orders.mode = PetOrders.FOLLOW;
                        stay(false);
                        setAttackTarget(null);
                        fly(false);
                        leaveShoulder.set(false);
                        mountEntity(p);
                    } else
                    if (stage() >= 3 && p.ridingEntity == null && riddenByEntity == null && ridingEntity == null) {
                        orders.mode = 0;
                        stay(false);
                        setAttackTarget(null);
                        p.mountEntity(this);
                    } else p.addChatMessage(
                        new ChatComponentTranslation(
                            "message." + CommonProxy.ID + ".dragon.stats",
                            days(),
                            stage(),
                            hunger()));
            }
            return true;
        }
        if (stack.getItem() == DragonItems.horn) return DragonItems.stow(this, p, stack);
        if (stack.getItem() == DragonItems.staff) {
            if (!worldObj.isRemote) {
                if (p.isSneaking()) orders.home(p);
                else orders.cycle(p);
            }
            return true;
        }
        if (isBreedingItem(stack)) {
            if (!worldObj.isRemote && stage() >= 4 && !isInLove() && getGrowingAge() == 0) {
                consume(p);
                wake();
                fly(false);
                stay(false);
                orders.mode = 0;
                func_146082_f(p);
            }
            return true;
        }
        boolean meal = stack.getItem() == DragonItems.meal, stop = stack.getItem() == DragonItems.sickly;
        if (!edible(stack) && !meal && !stop) return false;
        if (worldObj.isRemote) return true;
        if (meal && (days() >= 125 || flag(STOP_GROWTH)) || stop && flag(STOP_GROWTH)
            || !meal && !stop && hunger() == 100 && getHealth() >= getMaxHealth()) return true;
        wake();
        if (meal) growTo(days() + 1, false);
        if (stop) flag(STOP_GROWTH, true);
        feed(meal || stop ? 20 : ((ItemFood) stack.getItem()).func_150905_g(stack) * 2);
        heal(stop ? getMaxHealth() : meal ? getMaxHealth() * .5F : 5);
        consume(p);
        return true;
    }

    private void feed(int amount) {
        dataWatcher.updateObject(24, (byte) Math.min(100, hunger() + amount));
        playSound("random.eat", 1, 1);
    }

    @Override
    public boolean canMateWith(EntityAnimal other) {
        return other instanceof EntityIafDragon d && d.element == element
            && male() != d.male()
            && isInLove()
            && d.isInLove();
    }

    private void wake() {
        flag(ASLEEP, false);
        wakeTime = 300;
    }

    void recall(double x, double y, double z, float yaw) {
        wake();
        fly(false);
        landing = false;
        forgeTicks = commands = 0;
        setAttackTarget(null);
        motionX = motionY = motionZ = 0;
        fallDistance = 0;
        setLocationAndAngles(x, y, z, yaw, 0);
        renderYawOffset = rotationYawHead = yaw;
        placeParts();
    }

    @Override
    public void setDead() {
        SummoningCrystal.forget(this);
        super.setDead();
    }

    public void land() {
        landing = true;
        wanderRoute = null;
    }

    public void dismountShoulder() {
        leaveShoulder.set(true);
    }

    @Override
    public void updateRidden() {
        if (!(ridingEntity instanceof EntityPlayer player)) {
            super.updateRidden();
            return;
        }
        super.updateRidden();
        if (ridingEntity != player) return;
        if (!worldObj.isRemote && (leaveShoulder.getAndSet(false) || stage() != 1
            || !player.isEntityAlive()
            || !owns(player)
            || player.ridingEntity != null)) {
            mountEntity(null);
            return;
        }
        double yaw = Math.toRadians(player.renderYawOffset);
        double side = .34 + width * .14;
        setPosition(
            player.posX + side * Math.cos(yaw),
            player.boundingBox.minY + (player.isSneaking() ? 1.14 : 1.28),
            player.posZ + side * Math.sin(yaw));
        rotationYawHead = rotationYaw = renderYawOffset = player.rotationYawHead;
        placeParts();
    }

    public void attackCommand(int keys) {
        pendingAttack.set(keys);
    }

    private boolean allied(Entity e) {
        if (e == this || e == riddenByEntity || e instanceof HitPart part && part.entityDragonObj == this) return true;
        if (e instanceof EntityPlayer p
            && (p.capabilities.disableDamage || owns(p) || worldObj.difficultySetting == EnumDifficulty.PEACEFUL))
            return true;
        if (isTamed() && e instanceof EntityTameable pet
            && pet.isTamed()
            && func_152113_b().equals(pet.func_152113_b())) return true;
        return e instanceof EntityLivingBase living && isOnSameTeam(living);
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (src == DamageSource.fall || src == DamageSource.inWall
            || src.getEntity() == this
            || src.getEntity() == riddenByEntity && riddenByEntity != null) return false;
        if (!super.attackEntityFrom(src, amount)) return false;
        if (!worldObj.isRemote) {
            wake();
            if (src.getEntity() instanceof EntityLivingBase e && !allied(e)) setAttackTarget(e);
        }
        return true;
    }

    private boolean hunts(EntityLivingBase e) {
        return e.isEntityAlive() && !allied(e) && getDistanceSqToEntity(e) < 4096;
    }

    private EntityLivingBase prey() {
        EntityLivingBase owner = getOwner();
        if (owner != null) {
            EntityLivingBase threat = owner.getAITarget();
            if (threat != null && threat.isEntityAlive() && !allied(threat) && getDistanceSqToEntity(threat) < 1024)
                return threat;
        }
        double range = stage() * 7 + 8, best = range * range;
        EntityLivingBase nearest = null;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(range, 12, range))) {
            EntityLivingBase mob = (EntityLivingBase) o;
            if (!mob.isEntityAlive() || allied(mob) || mob instanceof EntityIafDragon) continue;
            if (isTamed() ? !(mob instanceof IMob)
                : !(mob instanceof EntityPlayer || hunger() < 70 && mob instanceof EntityAnimal)) continue;
            double d = getDistanceSqToEntity(mob);
            if (d < best && canEntityBeSeen(mob)) {
                best = d;
                nearest = mob;
            }
        }
        return nearest;
    }

    private void fight(EntityLivingBase target, EntityPlayer rider) {
        if (attackTimer > 0) attackTimer--;
        if (roar > 0) roar--;
        if (bite > 0 && --bite == 8
            && biting != null
            && biting.isEntityAlive()
            && !allied(biting)
            && inReach(biting)
            && canEntityBeSeen(biting)) {
            biting.attackEntityFrom(
                DamageSource.causeMobDamage(this),
                (float) getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue());
            if (!biting.isEntityAlive()) feed(10);
            biting = null;
        }
        boolean biteNow = rider != null ? (commands & 2) != 0 : target != null && inReach(target);
        if (biteNow && attackTimer == 0) {
            bite = 15;
            attackTimer = 20;
            biting = rider == null ? target : nearestBite();
            worldObj.setEntityState(this, (byte) 41);
        }
        if (!isSitting() || rider != null || asleep() || target != null) forgeTicks = 0;
        if (forgeTicks > 0) forgeTicks--;
        boolean stream = forgeTicks > 0 || stage() >= 2 && bite == 0
            && (rider != null ? (commands & 1) != 0
                : target != null && canEntityBeSeen(target) && !biteNow && ticksExisted % 90 < 55);
        if (stream && (forgeTicks > 0 || breathTicks < 100)) {
            if (breathTicks++ % 22 == 0) playSound(sound("breath"), 2, 1);
            if (ticksExisted % 2 == 0) breathe(target, rider);
        } else {
            if (!stream || breathTicks >= 140) breathTicks = 0;
            else breathTicks++;
            flag(STREAM, false);
        }
        if (!stream && bite == 0 && stage() > 1 && roar == 0 && ticksExisted % 400 == 0 && !asleep() && !isSitting()) {
            roar = 40;
            playSound(sound("roar"), 4, 1);
            worldObj.setEntityState(this, (byte) 42);
        }
    }

    private boolean inReach(EntityLivingBase mob) {
        double reach = 1.8 + renderScale() * 2.1 + mob.width * .5;
        return getDistanceSqToEntity(mob) <= reach * reach;
    }

    private EntityLivingBase nearestBite() {
        EntityLivingBase nearest = null;
        double best = Double.MAX_VALUE;
        for (Object o : worldObj.getEntitiesWithinAABB(
            EntityLivingBase.class,
            boundingBox.expand(renderScale() * 2.5 + 2, renderScale() + 2, renderScale() * 2.5 + 2))) {
            EntityLivingBase e = (EntityLivingBase) o;
            if (!e.isEntityAlive() || allied(e) || !inReach(e) || !canEntityBeSeen(e)) continue;
            double d = parts[3].getDistanceSqToEntity(e);
            if (d < best) {
                best = d;
                nearest = e;
            }
        }
        return nearest;
    }

    @Override
    public void handleHealthUpdate(byte state) {
        if (state == 41) bite = 15;
        else if (state == 42) roar = 40;
        else super.handleHealthUpdate(state);
    }

    private Vec3 mouth() {
        HitPart head = parts[3];
        return Vec3.createVectorHelper(head.posX, head.posY + head.height * .5, head.posZ);
    }

    private Vec3 forge;
    private int forgeTicks;

    public boolean powerForge(int x, int y, int z) {
        if (!isEntityAlive() || !isTamed() || stage() < 2 || !isSitting() || asleep() || riddenByEntity != null)
            return false;
        Vec3 aim = Vec3.createVectorHelper(x + .5, y + .5, z + .5);
        if (forgeTicks > 0 && forge.distanceTo(aim) > .1 || mouth().distanceTo(aim) > 10 + width) return false;
        MovingObjectPosition hit = worldObj.rayTraceBlocks(mouth(), aim);
        if (hit == null || hit.blockX != x || hit.blockY != y || hit.blockZ != z) return false;
        forge = aim;
        forgeTicks = 12;
        return true;
    }

    private void breathe(EntityLivingBase target, EntityPlayer rider) {
        Vec3 start = mouth(), end;
        if (forgeTicks > 0) end = forge;
        else if (rider == null)
            end = Vec3.createVectorHelper(target.posX, target.posY + target.height * .55, target.posZ);
        else {
            Vec3 look = rider.getLookVec();
            double reach = 10 * stage();
            Vec3 eyes = Vec3.createVectorHelper(rider.posX, rider.posY + rider.getEyeHeight(), rider.posZ);
            end = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
            MovingObjectPosition aim = worldObj.rayTraceBlocks(eyes, end);
            if (aim != null) end = worldObj.getBlock(aim.blockX, aim.blockY, aim.blockZ)
                == industries.angelic.mobrewindiceandfire.Dragonsteel.input[element.ordinal()]
                    ? Vec3.createVectorHelper(aim.blockX + .5, aim.blockY + .5, aim.blockZ + .5)
                    : aim.hitVec;
        }
        Vec3 origin = Vec3.createVectorHelper(posX, posY + height * .65, posZ);
        if (worldObj.rayTraceBlocks(origin, start) != null) {
            flag(STREAM, false);
            return;
        }
        // 1.7.10 mutates the first argument while walking the blocks. Keep the mouth fixed for every victim.
        MovingObjectPosition stop = worldObj.rayTraceBlocks(start.addVector(0, 0, 0), end);
        boolean fueled = DragonForge.heat(worldObj, stop, element);
        if (forgeTicks > 0 && !fueled) {
            forgeTicks = 0;
            flag(STREAM, false);
            return;
        }
        if (stop != null) end = stop.hitVec;
        flag(STREAM, true);
        dataWatcher.updateObject(25, (float) end.xCoord);
        dataWatcher.updateObject(26, (float) end.yCoord);
        dataWatcher.updateObject(27, (float) end.zCoord);
        if (fueled || ticksExisted % 4 != 0) return;
        AxisAlignedBB ray = AxisAlignedBB
            .getBoundingBox(
                Math.min(start.xCoord, end.xCoord),
                Math.min(start.yCoord, end.yCoord),
                Math.min(start.zCoord, end.zCoord),
                Math.max(start.xCoord, end.xCoord),
                Math.max(start.yCoord, end.yCoord),
                Math.max(start.zCoord, end.zCoord))
            .expand(1, 1, 1);
        for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, ray)) {
            EntityLivingBase victim = (EntityLivingBase) o;
            if (allied(victim) || !victim.isEntityAlive()
                || victim instanceof EntityIafDragon d && d.element == element) continue;
            AxisAlignedBB box = victim.boundingBox.expand(.65, .65, .65);
            if (!box.isVecInside(start) && box.calculateIntercept(start, end) == null) continue;
            Vec3 center = Vec3.createVectorHelper(victim.posX, victim.posY + victim.height * .5, victim.posZ);
            if (worldObj.rayTraceBlocks(start.addVector(0, 0, 0), center) != null) continue;
            DamageSource damage = DamageSource.causeMobDamage(this);
            if (element == Element.FIRE) damage.setFireDamage();
            if (victim.attackEntityFrom(
                damage,
                CreatureArmor.breathDamage(victim, stage() * (2 + element.ordinal() * .5F)))) {
                if (element == Element.FIRE) victim.setFire(4);
                else if (element == Element.ICE)
                    victim.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 3));
                else victim.addVelocity(0, .25, 0);
            }
        }
    }

    private void particles() {
        Vec3 start = mouth();
        double x = dataWatcher.getWatchableObjectFloat(25) - start.xCoord,
            y = dataWatcher.getWatchableObjectFloat(26) - start.yCoord,
            z = dataWatcher.getWatchableObjectFloat(27) - start.zCoord;
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length > 85) return;
        String effect = switch (element) {
            case FIRE -> "flame";
            case ICE -> "snowshovel";
            case LIGHTNING -> "fireworksSpark";
        };
        int count = Math.max(8, (int) (length * 1.7));
        for (int i = 0; i < count; i++) {
            double t = (i + rand.nextFloat()) / count;
            double scatter = (element == Element.LIGHTNING ? .13 : .35) * t;
            worldObj.spawnParticle(
                effect,
                start.xCoord + x * t + rand.nextGaussian() * scatter,
                start.yCoord + y * t + rand.nextGaussian() * scatter,
                start.zCoord + z * t + rand.nextGaussian() * scatter,
                x * .014,
                y * .014,
                z * .014);
        }
    }

    @Override
    public void onLivingUpdate() {
        if (!isEntityAlive()) {
            if (!worldObj.isRemote) flag(STREAM, false);
            super.onLivingUpdate();
            return;
        }
        resize();
        if (!worldObj.isRemote) {
            if (!flag(STOP_GROWTH) && days() < 125 && ++ageTicks % 24000 == 0) growTo(ageTicks / 24000, false);
            if (ticksExisted % 3000 == 0 && hunger() > 0) dataWatcher.updateObject(24, (byte) (hunger() - 1));
            if (wakeTime > 0) wakeTime--;
            EntityPlayer p = rider();
            flag(
                SWIMMING,
                element == Element.ICE && isInWater()
                    && ridingEntity == null
                    && !isSitting()
                    && waterAt(
                        MathHelper.floor_double(posX),
                        MathHelper.floor_double(posY + .15),
                        MathHelper.floor_double(posZ)));
            int keys = pendingAttack.getAndSet(-1);
            if (p == null) commands = 0;
            else if (keys >= 0) {
                commands = keys;
                lastInput = 10;
            } else if (--lastInput <= 0) commands = 0;
            boolean sleepNow = ridingEntity == null && p == null
                && wakeTime == 0
                && onGround
                && !airborne()
                && !isInLove()
                && getAttackTarget() == null
                && (den || !worldObj.isDaytime());
            if (sleepNow && !isTamed() && worldObj.getClosestVulnerablePlayerToEntity(this, 6 + stage()) != null) {
                wake();
                sleepNow = false;
            }
            flag(ASLEEP, sleepNow);
            EntityLivingBase target = getAttackTarget();
            if (target != null && (ridingEntity != null || p != null || isSitting() || !hunts(target)))
                setAttackTarget(target = null);
            fight(target, p);
        } else {
            if (roar > 0) roar--;
            if (bite > 0) bite--;
        }
        super.onLivingUpdate();
        prevSwim = swim;
        swim = MathHelper.clamp_float(swim + (flag(SWIMMING) && !airborne() ? .12F : -.12F), 0, 1);
        if (!worldObj.isRemote && element == Element.ICE) {
            double dx = posX - prevPosX, dz = posZ - prevPosZ;
            flag(PADDLING, flag(SWIMMING) && dx * dx + dz * dz > .0009);
        }
        prevPaddling = paddling;
        paddling = MathHelper.clamp_float(paddling + (flag(PADDLING) ? .12F : -.08F), 0, 1);
        prevStroke = stroke;
        if (swim > 0) {
            double speed = getDistanceSq(prevPosX, prevPosY, prevPosZ);
            if (speed > .0001) stroke += Math.min(.42F, (float) Math.sqrt(speed) * .85F);
        }
        prevSleep = sleep;
        sleep = MathHelper.clamp_float(sleep + (asleep() ? .07F : -.07F), 0, 1);
        if (airborne() && Wingbeat.dragonTick(this) == 0 && !worldObj.isRemote)
            playSound(CommonProxy.ID + ":dragon.flight", 1, 1);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!isDead && !bond.isEmpty()) SummoningCrystal.track(this);
        if (airborne() || rider() != null) renderYawOffset = rotationYaw;
        if (!worldObj.isRemote) clearance.turn(this);
        else DragonBends.align(this);
        boolean resting = rest.kept(this, days()) && onGround
            && !airborne()
            && !breathing()
            && riddenByEntity == null
            && bends.settled();
        if (!RestPose.skips(this, resting)) placeParts();
        if (worldObj.isRemote && breathing()) particles();
    }

    @Override
    public void moveEntity(double dx, double dy, double dz) {
        TerrainClearance.move(this, clearance, dx, dy, dz, super::moveEntity);
    }

    @Override
    protected void travel(float side, float forward) {
        if (ridingEntity != null) return;
        if (!isEntityAlive()) {
            walk(0, 0);
            return;
        }
        EntityPlayer p = rider();
        if (p != null) {
            if (flag(SWIMMING) && (climb() <= 0 || waterAt(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY + 1),
                MathHelper.floor_double(posZ)))) {
                fly(false);
                steer(p, .24 + stage() * .045);
                return;
            }
            if (climb() > 0) {
                fly(true);
                landing = false;
            }
            if (airborne()) {
                steer(p, .45 + stage() * .095);
                if (onGround && climb() <= 0 && motionY <= .01) fly(false);
            } else {
                rotationYaw = rotationYawHead = renderYawOffset = p.rotationYaw;
                setAIMoveSpeed((float) getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue());
                walk(p.moveStrafing * .5F, p.moveForward);
            }
            return;
        }
        if (flag(SWIMMING)) {
            fly(false);
            swim();
            return;
        }
        touchDown();
        cruise(side, forward);
    }

    private static final class PreyGoal extends ModernGoal<EntityIafDragon> {

        private EntityLivingBase prey;
        private int next;

        PreyGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (mob.getAttackTarget() != null || mob.ticksExisted < next
                || mob.asleep()
                || mob.isSitting()
                || mob.orders.mode == PetOrders.SIT
                || carried(mob)) return false;
            next = mob.ticksExisted + 12 + random().nextInt(6);
            prey = mob.prey();
            return prey != null;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            mob.setAttackTarget(prey);
        }
    }

    private static final class RestGoal extends MountGoals.Stay<EntityIafDragon> {

        RestGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return mob.asleep() || mob.isSitting();
        }
    }

    private EntityLivingBase distantOwner() {
        EntityLivingBase owner = orders.mode == PetOrders.FOLLOW ? getOwner() : null;
        return owner != null && getDistanceSqToEntity(owner) > 16 ? owner : null;
    }

    /** An ice dragon under water. */
    private static final class SwimGoal extends MountGoals.MountGoal<EntityIafDragon> {

        private int turn;

        SwimGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return mob.flag(SWIMMING);
        }

        @Override
        public void tick() {
            EntityLivingBase target = mob.getAttackTarget();
            if (target == null) target = mob.distantOwner();
            if (target != null) go(target.posX, target.posY, target.posZ, .31);
            else if (mob.orders.mode == PetOrders.FOLLOW && mob.getOwner() != null) moveControl().stop();
            else if (mob.ticksExisted >= turn || !moveControl().hasWanted() || mob.isCollidedHorizontally) {
                turn = mob.ticksExisted + 25 + random().nextInt(40);
                if (mob.roomToSwim()) {
                    Vec3 spot = RandomPos.find(mob, NAV, 7, 3, RandomPos.Where.WATER);
                    if (spot != null) go(spot.xCoord, spot.yCoord + .2, spot.zCoord, .13 + mob.stage() * .023);
                } else {
                    // A short pool cannot fit a turn. Float near the surface instead of chasing
                    // new waypoints across the banks and folding both ends on every stroke.
                    int x = MathHelper.floor_double(mob.posX), z = MathHelper.floor_double(mob.posZ);
                    int y = MathHelper.floor_double(mob.posY + .15);
                    while (mob.waterAt(x, y + 1, z)) y++;
                    go(mob.posX, y + .5, mob.posZ, .16);
                }
            }
        }
    }

    /** After its prey, or its owner once they get ahead. */
    private static final class PursueGoal extends MountGoals.MountGoal<EntityIafDragon> {

        private int repath;

        PursueGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return mob.getAttackTarget() != null || mob.distantOwner() != null;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void tick() {
            EntityLivingBase prey = mob.getAttackTarget(), target = prey == null ? mob.distantOwner() : prey;
            if (target == null) return;
            double d = mob.getDistanceSqToEntity(target);
            if (mob.stage() >= 2 && !mob.landing
                && (d > 324 || target.posY > mob.posY + 4)
                && !mob.isInWater()
                && mob.openAbove()) mob.fly(true);
            if (mob.airborne()) {
                if (d < 49 || mob.landing) descend();
                else go(target.posX, target.posY + (prey == null ? 1.5 : 4), target.posZ, .52);
                return;
            }
            mob.landing = false;
            lookControl().setLookAt(target, 40, 30);
            if (mob.ticksExisted < repath) return;
            // A search for prey it can't reach goes through everywhere it can, so it waits longer for the next one.
            boolean lost = navigation().failed();
            repath = mob.ticksExisted + (lost ? 40 : 8);
            navigation().moveTo(target, 1);
        }
    }

    /** Along a planned flight, and down at its end or as soon as something is in the way. */
    private static final class RouteGoal extends MountGoals.MountGoal<EntityIafDragon> {

        private Move[] route;
        private int waypoint, progress;
        private double remaining;

        RouteGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return mob.airborne();
        }

        // Riding, combat and swimming interrupt the trip. Never resume an old destination.
        @Override
        public void stop() {
            super.stop();
            mob.wanderRoute = null;
            route = null;
        }

        @Override
        public void tick() {
            if (route != mob.wanderRoute) {
                route = mob.wanderRoute;
                waypoint = 0;
                remaining = Double.POSITIVE_INFINITY;
                progress = mob.ticksExisted;
            }
            if (mob.landing || mob.isCollidedHorizontally || !follow()) {
                route = mob.wanderRoute = null;
                if (mob.isInWater()) mob.fly(false);
                else descend();
            }
        }

        private boolean follow() {
            if (route == null) return false;
            for (; waypoint < route.length; waypoint++, remaining = Double.POSITIVE_INFINITY) {
                Move next = route[waypoint];
                double distance = Math.sqrt(mob.getDistanceSq(next.x(), next.y(), next.z()));
                if (distance <= 1) continue;
                // Wing or spine clearance can stop motion before vanilla reports a collision.
                // Allow long trips while progress continues, and land promptly if a new wall appears.
                if (distance < remaining - .8) {
                    remaining = distance;
                    progress = mob.ticksExisted;
                } else if (mob.ticksExisted - progress >= 12) return false;
                go(next.x(), next.y(), next.z(), next.speed());
                return true;
            }
            return false;
        }
    }

    private static final class RoamGoal extends MountGoals.MountGoal<EntityIafDragon> {

        private int next;

        RoamGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            if (!mob.onGround || mob.ticksExisted < next || carried(mob)) return false;
            next = mob.ticksExisted + 60;
            return mob.orders.mode != PetOrders.FOLLOW || mob.getOwner() == null;
        }

        @Override
        public boolean canContinueToUse() {
            return navigation().isInProgress();
        }

        @Override
        public void start() {
            mob.landing = false;
            World world = mob.worldObj;
            net.minecraft.util.ChunkCoordinates home = mob.orders.home;
            int x = home == null ? MathHelper.floor_double(mob.posX) : home.posX;
            int z = home == null ? MathHelper.floor_double(mob.posZ) : home.posZ;
            if (mob.stage() > 1 && random().nextInt(8) == 0 && mob.openAbove() && WingSpace.canFly(mob)) {
                int ceiling = Habitat.ceiling(world) - 11;
                for (int i = 0; i < 3; i++) {
                    double gx = x + random().nextInt(49) - 24;
                    double gy = Math.min(ceiling, mob.posY + 6 + random().nextInt(9));
                    double gz = z + random().nextInt(49) - 24;
                    if (mob.startWanderFlight(gx, gy, gz)) return;
                }
            }
            int gx = x + random().nextInt(15) - 7, gz = z + random().nextInt(15) - 7;
            int gy = MathHelper.floor_double(mob.posY) + 4, lowest = gy - 12;
            while (gy > lowest && !World.doesBlockHaveSolidTopSurface(world, gx, gy - 1, gz)) gy--;
            // A spot in the air or inside a hill would send the search through all it can reach.
            if (gy > lowest && !world.getBlock(gx, gy, gz)
                .getMaterial()
                .blocksMovement()) navigation().moveTo(gx + .5, gy, gz + .5, .7);
        }
    }

    boolean startWanderFlight(double x, double y, double z) {
        if (getDistanceSq(x, y, z) <= 1) return false;
        Move[] route = AirTravel.route(this, Move.toward(x, y, z, .4F), Habitat.ceiling(worldObj) - 11);
        if (route.length == 0) return false;
        fly(true);
        if (!airborne()) return false;
        landing = false;
        wanderRoute = route;
        return true;
    }

    private boolean roomToSwim() {
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY + .15),
            z = MathHelper.floor_double(posZ);
        int span = Math.max(3, MathHelper.ceiling_float_int(width * 2));
        return waterSpan(x, y, z, 1, 0, span) && waterSpan(x, y, z, 0, 1, span);
    }

    private boolean waterSpan(int x, int y, int z, int dx, int dz, int span) {
        int room = 1;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 1; room < span; i++) {
                int a = x + i * side * dx, b = z + i * side * dz;
                if (!worldObj.blockExists(a, y, b) || !waterAt(a, y, b)) break;
                room++;
            }
        }
        return room >= span;
    }

    private boolean openAbove() {
        return worldObj.canBlockSeeTheSky(
            MathHelper.floor_double(posX),
            MathHelper.floor_double(boundingBox.maxY),
            MathHelper.floor_double(posZ));
    }

    @Override
    protected double limitAscent(double rise) {
        if (posY > Habitat.ceiling(worldObj) - 11) return Math.min(-.15, rise);
        // Stop below the ceiling while the wings can still beat. Climbing into it
        // first would cut lift and make a held jump key repeatedly drop the rider.
        if (airborne() && rise > 0 && !noClip) {
            double top = posY + renderScale() * 3.5;
            AxisAlignedBB room = AxisAlignedBB.getBoundingBox(
                boundingBox.minX,
                boundingBox.maxY,
                boundingBox.minZ,
                boundingBox.maxX,
                top + rise,
                boundingBox.maxZ);
            for (AxisAlignedBB hit : worldObj.func_147461_a(room)) rise = Math.max(0, Math.min(rise, hit.minY - top));
        }
        return rise;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        orders.write(n);
        if (!bond.isEmpty()) n.setString("DragonBond", bond);
        n.setBoolean("Den", den);
        n.setBoolean("LeaveBody", leaveBody);
        n.setInteger("AgeTicks", ageTicks);
        n.setInteger("Hunger", hunger());
        n.setBoolean("AgingDisabled", flag(STOP_GROWTH));
        n.setBoolean("Gender", male());
        n.setBoolean("Flying", airborne());
        n.setBoolean("Sleeping", asleep());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        orders.read(n);
        bond = n.getString("DragonBond");
        den = n.getBoolean("Den");
        leaveBody = n.getBoolean("LeaveBody");
        int ticks = MathHelper.clamp_int(n.getInteger("AgeTicks"), 0, 125 * 24000);
        growTo(ticks / 24000, !n.hasKey("Health") && !n.hasKey("HealF"));
        ageTicks = ticks;
        dataWatcher
            .updateObject(24, (byte) (n.hasKey("Hunger") ? MathHelper.clamp_int(n.getInteger("Hunger"), 0, 100) : 50));
        flag(MALE, n.getBoolean("Gender"));
        flag(STOP_GROWTH, n.getBoolean("AgingDisabled"));
        flag(ASLEEP, n.getBoolean("Sleeping"));
        fly(n.getBoolean("Flying") && stage() > 1 && !isSitting());
        // Initialise the body before solving contacts for the first tick after loading.
        prevRenderYawOffset = renderYawOffset = prevRotationYawHead = rotationYawHead = rotationYaw;
        placeParts();
    }

    @Override
    protected String sound(String action) {
        String age = stage() < 2 ? "child" : stage() < 4 ? "teen" : "adult";
        return CommonProxy.ID + ":dragon." + element.name + "." + (action.equals("breath") ? "" : age + "_") + action;
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        // Vanilla only invokes this hook for a completed death with doMobLoot enabled.
        leaveBody = days() >= 5;
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        // The game keeps the barding of a hatchling, or of any dragon without doMobLoot.
        if (worldObj.isRemote || !dead
            || !isChild() && worldObj.getGameRules()
                .getGameRuleBooleanValue("doMobLoot"))
            return;
        for (int slot = 1; slot < 5; slot++) {
            if (getEquipmentInSlot(slot) == null) continue;
            entityDropItem(getEquipmentInSlot(slot), 0);
            setCurrentItemOrArmor(slot, null);
        }
    }

    @Override
    protected void onDeathUpdate() {
        if (!worldObj.isRemote && deathTime == 19 && leaveBody) {
            leaveBody = false;
            if (!EntityDragonRemains.leave(this)) dropItem(DragonItems.skull[element.ordinal()], 1);
        }
        super.onDeathUpdate();
    }

    private void placeParts() {
        BodyPose.of(element.name + "dragon")
            .place(this, parts, renderScale());
        clearance.remember(this);
    }

    @Override
    public EntityDragonPart[] getParts() {
        return parts;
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

    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public double angelica$getDynamicLightX() {
        return parts[3].posX;
    }

    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public double angelica$getDynamicLightY() {
        return parts[3].posY + parts[3].height * .5;
    }

    @cpw.mods.fml.common.Optional.Method(modid = "supernova")
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public double angelica$getDynamicLightZ() {
        return parts[3].posZ;
    }
}
