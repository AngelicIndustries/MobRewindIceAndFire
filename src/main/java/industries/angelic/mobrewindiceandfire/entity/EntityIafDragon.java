package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.INpc;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.act.Fling;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.DragonConfig;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.Dragonsteel.Barding;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.MountContainer;
import industries.angelic.mobrewindiceandfire.block.DragonBlocks;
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
                    .add(4, "home", HomeGoal::new)
                    .add(5, "eat", EatGoal::new)
                    .add(6, "tempt", TemptGoal::new)
                    .add(7, "route", RouteGoal::new)
                    .add(8, "roam", RoamGoal::new)
                    .add(
                        9,
                        "watch",
                        p -> new LookGoals.LookAtPlayer<>(
                            p,
                            NAV,
                            EntityPlayer.class,
                            DragonConfig.idleLook ? 6 : 0,
                            DragonConfig.idleLook ? .02F : 0))
                    .add(
                        10,
                        "look",
                        p -> DragonConfig.idleLook ? new LookGoals.RandomLookAround<>(p, NAV)
                            : new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 0, 0))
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
    private static final int[] XP = { 5, 20, 150, 300, 650 };
    private static final int MALE = 1, ASLEEP = 2, STREAM = 4, STOP_GROWTH = 8, SWIMMING = 16, PADDLING = 32,
        TACKLING = 64, HOVERING = 128;
    public final Element element;
    public final Footing footing = new Footing();
    String bond = "";
    final PetOrders orders = new PetOrders(this, false);
    final DragonBends bends = new DragonBends();
    private final HitPart[] parts = BodyPose.parts(this);
    private final TerrainClearance clearance = new TerrainClearance(parts, BodyPose.DRAGON_SPINE);
    private final RestPose rest = new RestPose();
    private final java.util.concurrent.atomic.AtomicBoolean leaveShoulder = new java.util.concurrent.atomic.AtomicBoolean();
    private final AtomicInteger pendingAttack = new AtomicInteger(-1);
    private Move[] wanderRoute;
    private int ageTicks, previousDay = -1, lastInput, commands, wakeTime, jumping, nextSearch, wideSearch, nextBreak,
        leaving, stuck, wet;
    private boolean wantsHome, ridden, bumped;
    final DragonCombat combat = new DragonCombat(this);
    private float glideBonus, pitch, prevPitch, dive, prevDive;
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
        if (DragonConfig.partDamage) weigh(parts);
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

    boolean swimming() {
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

    void breathing(boolean on) {
        if (on != breathing()) flag(STREAM, on);
    }

    void tackling(boolean on) {
        if (on != flag(TACKLING)) flag(TACKLING, on);
    }

    public boolean streaming() {
        return combat.streaming();
    }

    /** Where its breath goes: x, y and z. */
    public double aim(int axis) {
        return dataWatcher.getWatchableObjectFloat(25 + axis);
    }

    void aim(Vec3 at) {
        dataWatcher.updateObject(25, (float) at.xCoord);
        dataWatcher.updateObject(26, (float) at.yCoord);
        dataWatcher.updateObject(27, (float) at.zCoord);
    }

    @Override
    protected float mostRoll() {
        return DragonConfig.roll && ridingEntity == null ? 55 : 0;
    }

    /** Degrees its body leans as it climbs, below zero, or dives. */
    public float lean(float partial) {
        return prevPitch + partial * (pitch - prevPitch);
    }

    /** From 0 to 1 as it throws itself at something from the air. */
    public float tackle(float partial) {
        return prevDive + partial * (dive - prevDive);
    }

    public boolean hovering() {
        return flag(HOVERING);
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
        float defense = 0;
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
        getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(Math.round(DragonConfig.health * .04 + DragonConfig.health * .96 * fraction));
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.15 + .25 * fraction);
        getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(Math.round(1 + DragonConfig.damage * fraction));
        getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(Math.min(1, fraction * 2));
        setHealth(full ? getMaxHealth() : Math.min(getHealth(), getMaxHealth()));
        experienceValue = XP[stage() - 1];
        stepHeight = Math.max(1.2F, 1.2F + (Math.min(125, days) - 25) * .018F);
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
        nest(
            random.nextBoolean(),
            random.nextInt(4),
            underground ? 75 + random.nextInt(50) : 52 + random.nextInt(8),
            underground);
    }

    public void nest(boolean male, int variant, int age, boolean underground) {
        flag(MALE, male);
        flag(STOP_GROWTH, true);
        den = underground;
        flag(ASLEEP, den);
        setVariant(variant);
        growTo(age, true);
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
        return renderScale() * (airborne() ? .98 : .91) - .36
            - pitch / 90 * (pitch > 0 ? .6 : -.03) * renderScale() * 3;
    }

    /** At the base of the neck, where the model carries the rider: the original's fit over its growth. */
    @Override
    protected double seatForward() {
        double size = renderScale() * 3;
        return .00336283 * size * size + .1934242516 * size
            - .02622133882
            + MathHelper.clamp_float(pitch / 90, -.5F, .2F) * size;
    }

    // The original moves the seat with the leaning body.
    @Override
    public void updateRiderPosition() {
        Entity prey = combat.prey();
        if (prey != null) {
            combat.carry(prey);
            return;
        }
        super.updateRiderPosition();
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
        // The original leaves the egg on the middle of the nest, a little off her feet.
        int x = (int) mother.posX - 1, y = (int) mother.posY - 1, z = (int) mother.posZ - 1;
        if (DragonConfig.nests && nest(x, y, z)) egg.setLocationAndAngles(x + .5, y + 1, z + .5, 0, 0);
        if (!worldObj.spawnEntityInWorld(egg)) mother.dropItem(DragonItems.egg[type], 1);
        if (worldObj.getGameRules()
            .getGameRuleBooleanValue("doMobLoot"))
            worldObj.spawnEntityInWorld(
                new net.minecraft.entity.item.EntityXPOrb(worldObj, posX, posY, posZ, 10 + rand.nextInt(15)));
    }

    private boolean nest(int x, int y, int z) {
        if (!Content.active(DragonBlocks.nest) || !worldObj.getGameRules()
            .getGameRuleBooleanValue("mobGriefing")
            || !World.doesBlockHaveSolidTopSurface(worldObj, x, y, z)
            || worldObj.getBlock(x, y + 1, z)
                .getMaterial()
                .blocksMovement())
            return false;
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
            net.minecraft.block.Block old = worldObj.getBlock(x + i, y, z + k);
            if (old.hasTileEntity(worldObj.getBlockMetadata(x + i, y, z + k))
                || !DragonBreath.breakable(worldObj, x + i, y, z + k, old, this)) continue;
            worldObj.setBlock(
                x + i,
                y,
                z + k,
                i == 0 && k == 0 && DragonBlocks.path != null ? DragonBlocks.path : DragonBlocks.nest);
        }
        return true;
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
                if (p.isSneaking()) MountContainer.open(p, this);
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
                    }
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
        int food = meal || stop ? 20 : food(stack);
        feed(food);
        heal(stop ? getMaxHealth() : meal ? getMaxHealth() * .5F : food / 10);
        consume(p);
        return true;
    }

    @Override
    public net.minecraft.inventory.IInventory gear() {
        return new DragonGear(this);
    }

    @Override
    public boolean fits(int slot, ItemStack stack) {
        if (stack == null || !Content.available(stack)) return false;
        if (slot > 0) return stack.getItem() instanceof Barding piece && piece.slot == DragonGear.equipment(slot);
        // 1.7.10 has no banners. Take those of a mod that adds them.
        return String.valueOf(net.minecraft.item.Item.itemRegistry.getNameForObject(stack.getItem()))
            .endsWith(":banner");
    }

    private void feed(int amount) {
        nourish(amount);
        playSound("random.eat", 1, 1);
        if (!combat.busy()) combat.play(DragonCombat.Act.EAT);
    }

    void nourish(int amount) {
        dataWatcher.updateObject(24, (byte) Math.min(100, hunger() + amount));
    }

    private static int food(ItemStack stack) {
        return ((ItemFood) stack.getItem()).func_150905_g(stack) * 10;
    }

    /** What a creature is worth to a hungry dragon. Only animals and players are. */
    private static int food(EntityLivingBase e) {
        return e instanceof EntityPlayer ? 15 : e instanceof EntityAgeable ? Math.round(e.width * e.height * 10) : 0;
    }

    @Override
    public void onKillEntity(EntityLivingBase victim) {
        super.onKillEntity(victim);
        nourish(food(victim));
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return edible(stack) && Content.available(stack);
    }

    @Override
    public boolean canMateWith(EntityAnimal other) {
        return other instanceof EntityIafDragon d && d.element == element
            && male() != d.male()
            && isInLove()
            && d.isInLove();
    }

    void wake() {
        flag(ASLEEP, false);
        wakeTime = 300;
    }

    void recall(double x, double y, double z, float yaw) {
        wake();
        fly(false);
        landing = false;
        commands = 0;
        combat.stopForge();
        setAttackTarget(null);
        motionX = motionY = motionZ = 0;
        fallDistance = 0;
        setLocationAndAngles(x, y, z, yaw, 0);
        renderYawOffset = rotationYawHead = yaw;
        pose();
    }

    @Override
    public void setDead() {
        SummoningCrystal.forget(this);
        super.setDead();
    }

    @Override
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
        pose();
    }

    @Override
    public void attackCommand(int keys) {
        pendingAttack.set(keys);
    }

    /** Someone took from its hoard. */
    public void robbed(EntityPlayer thief) {
        if (isTamed() || !isEntityAlive() || allied(thief)) return;
        wake();
        setAttackTarget(thief);
    }

    /** Where a hit lands matters: the head and the club take more, the wings less. */
    private static void weigh(HitPart[] parts) {
        for (HitPart part : parts) {
            String name = part.field_146032_b;
            if (name.startsWith("Head") || name.equals("Jaw") || name.equals("Club")) part.harm = 1.5F;
            else if (name.startsWith("arm") || name.startsWith("finger")) part.harm = .5F;
        }
    }

    @Override
    public void onStruckByLightning(net.minecraft.entity.effect.EntityLightningBolt bolt) {
        if (element != Element.LIGHTNING) {
            super.onStruckByLightning(bolt);
            return;
        }
        heal(15);
        addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.potion.Potion.fireResistance.id, 20, 1));
    }

    boolean allied(Entity e) {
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
            || src == DamageSource.cactus && element == Element.ICE
            || src.getEntity() == this
            || src.getEntity() == riddenByEntity && riddenByEntity != null) return false;
        if (!super.attackEntityFrom(src, amount)) return false;
        if (!worldObj.isRemote) {
            wake();
            if (src.getEntity() instanceof EntityLivingBase e) {
                if (!allied(e)) setAttackTarget(e);
                if (rand.nextInt(4) == 0) combat.roar();
            }
        }
        return true;
    }

    private boolean hunts(EntityLivingBase e) {
        double far = DragonConfig.targetRange + 16;
        return e.isEntityAlive() && !allied(e) && getDistanceSqToEntity(e) < far * far;
    }

    private EntityLivingBase prey() {
        if (isTamed()) {
            EntityLivingBase owner = getOwner();
            if (owner != null) {
                EntityLivingBase threat = owner.getAITarget();
                if (enemy(threat)) return threat;
                threat = owner.getLastAttacker();
                if (enemy(threat) && owner.ticksExisted - owner.getLastAttackerTime() < 100 && temper(threat))
                    return threat;
            }
            // A pet hunts for itself only while it may wander, and only for food.
            return orders.mode != PetOrders.WANDER || hunger() >= 90 ? null : nearest(32);
        }
        double range = DragonConfig.targetRange, best = range * range;
        EntityLivingBase nearest = null;
        for (Object o : worldObj.playerEntities) {
            EntityPlayer p = (EntityPlayer) o;
            double d = getDistanceSqToEntity(p);
            if (d < best && p.isEntityAlive() && !allied(p)) {
                best = d;
                nearest = p;
            }
        }
        if (nearest != null || rand.nextInt(100) < hunger()) return nearest;
        // Looking far costs more, so it does that every few seconds.
        boolean wide = ticksExisted >= wideSearch;
        if (wide) wideSearch = ticksExisted + 120 + rand.nextInt(80);
        return nearest(wide ? range : Math.min(range, 32));
    }

    private boolean enemy(EntityLivingBase e) {
        return e != null && e.isEntityAlive()
            && e.worldObj == worldObj
            && !allied(e)
            && getDistanceSqToEntity(e) < 4096;
    }

    /** Whether a tame dragon would attack this. */
    private static boolean temper(EntityLivingBase e) {
        return !(e instanceof INpc || e instanceof EntityGolem
            || e instanceof EntityPlayer
            || e instanceof EntityTameable pet && pet.isTamed());
    }

    private boolean eats(EntityLivingBase e) {
        if (!e.isEntityAlive() || allied(e)) return false;
        if (isTamed()) return food(e) > 0 && temper(e) && !(e instanceof Mount);
        if (e instanceof EntityIafDragon d) return d.element != element && d.width <= width;
        return e instanceof INpc || e instanceof EntityAnimal && !(e instanceof Companion)
            || element == Element.ICE && e instanceof EntityWaterMob;
    }

    private EntityLivingBase nearest(double range) {
        double best = range * range;
        EntityLivingBase nearest = null;
        for (Object o : worldObj
            .getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(range, range, range))) {
            EntityLivingBase mob = (EntityLivingBase) o;
            double d = getDistanceSqToEntity(mob);
            if (d < best && eats(mob)) {
                best = d;
                nearest = mob;
            }
        }
        return nearest;
    }

    @Override
    public void handleHealthUpdate(byte state) {
        if (!combat.show(state)) super.handleHealthUpdate(state);
    }

    @Override
    public void playLivingSound() {
        super.playLivingSound();
        if (!worldObj.isRemote && combat.act == DragonCombat.Act.NONE) combat.play(DragonCombat.Act.SPEAK);
    }

    @Override
    public int getTalkInterval() {
        return 90;
    }

    /** What it holds in its mouth, if anything. */
    public Entity held() {
        return combat.prey();
    }

    /** Ticks into shaking its prey, or 0. */
    public int shaking() {
        return combat.act == DragonCombat.Act.SHAKE ? combat.tick : 0;
    }

    public Vec3 mouth() {
        HitPart head = parts[3];
        return Vec3.createVectorHelper(head.posX, head.posY + head.height * .5, head.posZ);
    }

    public boolean powerForge(int x, int y, int z) {
        return isEntityAlive() && isTamed()
            && stage() >= 2
            && isSitting()
            && !asleep()
            && riddenByEntity == null
            && combat.powerForge(x, y, z);
    }

    private void particles() {
        if (element == Element.LIGHTNING && DragonConfig.breathEffects) return;
        Vec3 start = mouth();
        if (DragonConfig.breathEffects) {
            int count = Math.round((stage() <= 3 ? 16 : 33) * combat.reach());
            for (int i = 0; i < count; i++)
                MobRewindIceAndFire.proxy.breath(this, element, start.xCoord, start.yCoord, start.zCoord);
            return;
        }
        double x = aim(0) - start.xCoord, y = aim(1) - start.yCoord, z = aim(2) - start.zCoord;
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

    /** A ring of dust off the ground from under its wings. */
    private void dust() {
        float size = renderScale() * 3;
        double reach = .525 * size;
        for (int i = 0; i < 20; i++) {
            double angle = Math.toRadians(renderYawOffset) + i;
            double px = posX + reach * Math.sin(angle), pz = posZ - reach * Math.cos(angle);
            int x = MathHelper.floor_double(px), y = MathHelper.floor_double(posY + .8) - 1,
                z = MathHelper.floor_double(pz), low = y - 12;
            while (y > low && worldObj.isAirBlock(x, y, z)) y--;
            if (y > low) MobRewindIceAndFire.proxy.dust(worldObj, px, y, pz, Math.round(size));
        }
    }

    /** Leans with what it just rose or sank, as the original does, and levels out as it moves on. */
    private void lean() {
        prevPitch = pitch;
        prevDive = dive;
        dive = MathHelper.clamp_float(dive + (flag(TACKLING) && airborne() ? .1F : -.3F), 0, 1);
        if (!DragonConfig.pitch || !airborne() || ridingEntity != null || onGround) {
            pitch = Math.abs(pitch) < 1 ? 0 : pitch / 1.5F;
            return;
        }
        if (!hovering()) pitch += (float) (prevPosY - posY) * 10;
        pitch = MathHelper.clamp_float(pitch, -60, 40);
        double plane = Math.abs(posX - prevPosX) + Math.abs(posZ - prevPosZ);
        float level = 0;
        if (Math.abs(pitch) > 2) level = (float) plane * 6 * Math.abs(pitch) / 90 + 1;
        pitch -= Math.copySign(Math.min(level, Math.abs(pitch)), pitch);
    }

    private boolean awakeNow() {
        return !DragonConfig.sleep || (element == Element.LIGHTNING) != worldObj.isDaytime()
            || orders.mode == PetOrders.FOLLOW && isTamed();
    }

    /** Whether it now sleeps. One with a home or roost further off heads there first. */
    private boolean rests(EntityPlayer rider) {
        wantsHome = false;
        if (ridingEntity != null || rider != null
            || riddenByEntity != null
            || wakeTime > 0
            || isInLove()
            || isInWater()
            || combat.busy()
            || getAttackTarget() != null
            || !DragonConfig.sleep
            || !den && awakeNow()) return false;
        if (!isTamed()) {
            double notice = (width * 2 + height) * 1.0;
            EntityPlayer p = worldObj.getClosestVulnerablePlayerToEntity(this, notice);
            if (p != null) {
                boolean woken = asleep();
                wake();
                if (woken) setAttackTarget(p);
                return false;
            }
        }
        if (DragonConfig.returnsHome && orders.home != null
            && orders.mode == PetOrders.WANDER
            && getDistanceSq(orders.home.posX + .5, orders.home.posY, orders.home.posZ + .5)
                > Math.max(16, width * width + 4)) {
            wantsHome = !asleep();
            return asleep();
        }
        return onGround && !airborne();
    }

    /** An ice dragon tires of the water, or leaves it after prey that stays dry. */
    private void surface(EntityPlayer rider) {
        if (leaving > 0) {
            leaving--;
            if (airborne() && isInWater()) Fling.push(this, 0, .2, 0);
            return;
        }
        wet = flag(SWIMMING) ? wet + 1 : 0;
        EntityLivingBase target = getAttackTarget();
        if (wet == 0 || rider != null
            || stage() < 2
            || wet < 4000 && (target == null || target.isInWater() || wet < 40)
            || (wet & 15) != 0
            || !skyAboveWater()) return;
        leaving = 60;
        flag(SWIMMING, false);
        landing = false;
        fly(true);
        Fling.push(this, 0, .8, 0);
    }

    private boolean skyAboveWater() {
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ);
        while (waterAt(x, y, z)) y++;
        return worldObj.canBlockSeeTheSky(x, y, z);
    }

    /** Breaks what it pushed into: only on contact, and only every few ticks. */
    private void trample() {
        boolean dig = DragonConfig.digWhenStuck && !isTamed() && stuck > 80;
        if (!bumped && !dig || ticksExisted < nextBreak) return;
        bumped = false;
        if (stage() < 3 || asleep() || isSitting() || !DragonBreath.griefs(this)) return;
        nextBreak = ticksExisted + Math.max(1, DragonConfig.breakCooldown);
        if (dig) stuck = 40;
        // Under it is what it stands on, unless it is on its way down.
        double floor = airborne() && (landing || getAttackTarget() != null) ? -1 : Math.min(1, stepHeight);
        boolean broke = trample(
            AxisAlignedBB.getBoundingBox(
                boundingBox.minX - 1,
                boundingBox.minY + floor,
                boundingBox.minZ - 1,
                boundingBox.maxX + 1,
                boundingBox.maxY + 1,
                boundingBox.maxZ + 1));
        // The neck and tail reach further than the body.
        for (int i = 0; i < BodyPose.DRAGON_SPINE; i++) if (parts[i].active) {
            AxisAlignedBB b = parts[i].boundingBox.expand(.6, .3, .6);
            if (b.minY < boundingBox.minY + floor) b.minY = boundingBox.minY + floor;
            if (b.minY < b.maxY && !boundingBox.expand(1, 1, 1)
                .isVecInside(Vec3.createVectorHelper(parts[i].posX, parts[i].posY, parts[i].posZ))) broke |= trample(b);
        }
        if (!broke) return;
        motionX *= .6;
        motionZ *= .6;
    }

    private boolean trample(AxisAlignedBB box) {
        float hardest = DragonConfig.griefing == 1 || stage() <= 3 ? 2 : 5;
        boolean broke = false;
        int top = MathHelper.floor_double(box.maxY), right = MathHelper.floor_double(box.maxX),
            far = MathHelper.floor_double(box.maxZ);
        for (int x = MathHelper.floor_double(box.minX); x <= right; x++)
            for (int z = MathHelper.floor_double(box.minZ); z <= far; z++) {
                if (!worldObj.blockExists(x, 0, z)) continue;
                for (int y = Math.max(0, MathHelper.floor_double(box.minY)); y <= top; y++) {
                    net.minecraft.block.Block b = worldObj.getBlock(x, y, z);
                    if (b == net.minecraft.init.Blocks.air || !b.getMaterial()
                        .blocksMovement()
                        || b.getBlockHardness(worldObj, x, y, z) > hardest
                        || !DragonBreath.breakable(worldObj, x, y, z, b, this)) continue;
                    boolean ground = Habitat.soil(b) || Habitat.rock(b)
                        || b == net.minecraft.init.Blocks.cobblestone
                        || DragonBlocks.changed(b);
                    if (industries.angelic.mobrewindiceandfire.api.GriefEvent.allows(this, x, y, z)) broke |= worldObj
                        .func_147480_a(x, y, z, !ground && rand.nextFloat() <= DragonConfig.dropChance);
                }
            }
        return broke;
    }

    @Override
    public void onLivingUpdate() {
        if (!isEntityAlive()) {
            if (!worldObj.isRemote) flag(STREAM, false);
            super.onLivingUpdate();
            return;
        }
        resize();
        if (worldObj.isRemote) footing.update(this);
        if (!worldObj.isRemote) {
            if (!flag(STOP_GROWTH) && days() < 125 && ++ageTicks % 24000 == 0) growTo(ageTicks / 24000, false);
            if (ticksExisted % DragonConfig.hungerTicks == 0 && hunger() > 0)
                dataWatcher.updateObject(24, (byte) (hunger() - 1));
            if (wakeTime > 0) wakeTime--;
            EntityPlayer p = rider();
            flag(
                SWIMMING,
                element == Element.ICE && leaving == 0
                    && isInWater()
                    && ridingEntity == null
                    && !isSitting()
                    && waterAt(
                        MathHelper.floor_double(posX),
                        MathHelper.floor_double(posY + .15),
                        MathHelper.floor_double(posZ)));
            surface(p);
            int keys = pendingAttack.getAndSet(-1);
            if (p == null) commands = 0;
            else if (keys >= 0) {
                commands = keys;
                lastInput = 10;
            } else if (--lastInput <= 0) commands = 0;
            if (ridden && p == null && riddenByEntity == null && airborne() && isTamed()) {
                // Left in the air, it follows its rider down.
                orders.mode = PetOrders.FOLLOW;
            }
            ridden = p != null;
            boolean sleepNow = rests(p);
            if (sleepNow != asleep()) flag(ASLEEP, sleepNow);
            EntityLivingBase target = getAttackTarget();
            if (target != null && (ridingEntity != null || p != null || isSitting() || !hunts(target)))
                setAttackTarget(target = null);
            combat.update(target, p, commands);
            if (p == null) tackling(
                airborne() && target != null
                    && DragonConfig.airAttacks
                    && combat.air == DragonCombat.Air.TACKLE
                    && !landing);
            boolean hover = airborne() && (p != null ? p.moveForward <= 0 && !gliding()
                : target != null && combat.air == DragonCombat.Air.HOVER
                    && !combat.grounded
                    && getDistanceSqToEntity(target) < 289);
            if (hover != hovering()) flag(HOVERING, hover);
        } else combat.advance();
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
        if (airborne() && Wingbeat.dragonTick(this) == 0) {
            if (!worldObj.isRemote) {
                if (DragonConfig.flapNoise > 0)
                    playSound(CommonProxy.ID + ":dragon.flight", DragonConfig.flapNoise * .25F, 1);
            } else if (DragonConfig.dust) dust();
        }
        if (worldObj.isRemote) {
            if (DragonConfig.dust && combat.act == DragonCombat.Act.WINGS
                && (combat.tick == 17 || combat.tick == 22 || combat.tick == 28)) dust();
            return;
        }
        if (isRiding() || onGround && motionX * motionX + motionZ * motionZ > .0004
            || getNavigator().noPath() && getAttackTarget() == null) stuck = 0;
        else if (!airborne() && getDistanceSq(prevPosX, prevPosY, prevPosZ) < .0004) stuck++;
        else stuck = 0;
        trample();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!isDead && !bond.isEmpty()) SummoningCrystal.track(this);
        if (airborne() || rider() != null) renderYawOffset = rotationYaw;
        if (!worldObj.isRemote) clearance.turn(this);
        else DragonBends.align(this);
        lean();
        boolean resting = rest.kept(this, days()) && onGround
            && !airborne()
            && combat.act == DragonCombat.Act.NONE
            && !breathing()
            && riddenByEntity == null
            && bends.settled();
        // A hatchling's parts hardly leave its body, so every other tick will do even in a fight.
        boolean small = !worldObj.isRemote && stage() == 1 && (ticksExisted + getEntityId() & 1) != 0;
        // The next wing sweep protects this heading and the one it turns toward.
        // Rolling back to an older, skipped pose can put a wing through a wall.
        boolean turning = airborne() && renderYawOffset != prevRenderYawOffset;
        if (turning || !small && !RestPose.skips(this, resting)) pose();
        if (worldObj.isRemote && streaming()) particles();
    }

    @Override
    public void moveEntity(double dx, double dy, double dz) {
        double x = posX, z = posZ;
        TerrainClearance.move(this, clearance, dx, dy, dz, super::moveEntity);
        if (worldObj.isRemote || dx * dx + dz * dz < .0004) return;
        // Half of the step it wanted is lost to whatever is in its way.
        double done = (posX - x) * dx + (posZ - z) * dz;
        if (isCollidedHorizontally || done < .5 * (dx * dx + dz * dz)) bumped = true;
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
            boolean lava = DragonConfig.lavaSwimming && element == Element.FIRE && handleLavaMovement();
            if (lava) {
                fly(false);
                steer(p, getAIMoveSpeed() * (.28 + .1 * vigor()) * (gliding() ? 1.4 : 1) * 3);
                fallDistance = 0;
                return;
            }
            if (airborne()) jumping = 0;
            else if (climb() > 0) jumping++;
            else jumping = Math.max(0, jumping - 1);
            if (jumping > 20) {
                jumping = 0;
                glideBonus = 0;
                landing = false;
                fly(true);
            }
            if (airborne()) {
                soar(p);
                if (onGround && climb() <= 0 && motionY <= .01) fly(false);
            } else {
                rotationYaw = rotationYawHead = renderYawOffset = p.rotationYaw;
                float speed = (float) (getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue()
                    * DragonConfig.flightSpeed);
                setAIMoveSpeed(speed);
                walk(p.moveStrafing * .5F, p.moveForward * (p.moveForward < 0 ? .2F : 1) * (gliding() ? 1.2F : 1));
            }
            return;
        }
        if (flag(SWIMMING)) {
            fly(false);
            swim();
            return;
        }
        if (element == Element.FIRE && DragonConfig.lavaSwimming && handleLavaMovement() && !airborne()) {
            // It floats on lava as others do on water.
            motionY += .03;
            swim();
            return;
        }
        touchDown();
        cruise(side, forward);
    }

    /** Whether its rider sprints: it runs, or glides after their look. */
    private boolean gliding() {
        return DragonConfig.glide && (commands & 4) != 0;
    }

    /** From 0 as it hatches to 1.5 full grown. */
    private double vigor() {
        return 1.5 * MathHelper.clamp_float(days() / 125F, 0, 1);
    }

    /** The rider's flight, with the original's speeds. A dive in a glide gathers speed for the climb after. */
    private void soar(EntityPlayer p) {
        double speed = getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue() * (5.2 + vigor())
            * DragonConfig.flightSpeed;
        double f = MathHelper.clamp_float(p.moveForward, -1, 1), s = MathHelper.clamp_float(p.moveStrafing, -1, 1);
        double rise = climb();
        if (gliding()) {
            double look = Math.toRadians(p.rotationPitch);
            glideBonus = MathHelper.clamp_float(glideBonus - (float) motionY * .05F, -.8F, 1.5F);
            speed = speed * 1.5 + glideBonus;
            s *= .1;
            f = Math.abs(Math.cos(look));
            rise = rise > 0 ? Math.max(.5, Math.abs(Math.sin(look))) : rise < 0 ? -.5 : -Math.sin(look);
        } else {
            speed += glideBonus;
            if (f < 0) f *= .5;
            s *= .4;
        }
        glideBonus *= .99F;
        steer(p, f, s, rise, Math.max(0, speed), .1);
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

    /** Follow a checked flight until arrival, interruption or a new obstacle. */
    private abstract static class FlightGoal extends MountGoals.MountGoal<EntityIafDragon> {

        private Move[] route;
        private int waypoint, progress;
        private double remaining;

        FlightGoal(String path) {
            super(path);
        }

        @Override
        public void stop() {
            super.stop();
            route = null;
        }

        final boolean follow(Move[] path) {
            if (path == null || mob.landing || mob.isCollidedHorizontally) return false;
            if (route != path) {
                route = path;
                waypoint = 0;
                remaining = Double.POSITIVE_INFINITY;
            }
            for (; waypoint < route.length; waypoint++, remaining = Double.POSITIVE_INFINITY) {
                Move next = route[waypoint];
                double distance = Math.sqrt(mob.getDistanceSq(next.x(), next.y(), next.z()));
                if (distance <= 1) continue;
                // Wing or spine clearance can stop motion before vanilla reports a collision.
                // Allow long trips while progress continues, and land promptly if a new wall appears.
                // Creeping up along the wall is none.
                if (distance < remaining - Math.max(.8, 4 * next.speed())) {
                    remaining = distance;
                    progress = mob.ticksExisted;
                } else if (mob.ticksExisted - progress >= 12) return false;
                go(next.x(), next.y(), next.z(), next.speed());
                return true;
            }
            return false;
        }
    }

    /** Back to its home or roost for the night, high up while it is far. */
    private static final class HomeGoal extends FlightGoal {

        private int repath, high, retryFlight;
        private Move[] flight;
        private net.minecraft.util.ChunkCoordinates destination;

        HomeGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            return mob.wantsHome;
        }

        @Override
        public void start() {
            repath = retryFlight = 0;
            high = 15 + random().nextInt(3);
            destination = null;
            flight = null;
        }

        @Override
        public void tick() {
            net.minecraft.util.ChunkCoordinates home = mob.orders.home;
            if (home == null) return;
            double x = home.posX + .5, z = home.posZ + .5, d = Math.hypot(x - mob.posX, z - mob.posZ);
            if (home != destination || !mob.airborne()) flight = null;
            if (!mob.airborne()) mob.landing = false;
            if (flight == null && !mob.landing
                && mob.ticksExisted >= retryFlight
                && d >= mob.width
                && (mob.airborne() || d > 40 && mob.stage() > 1 && mob.openAbove() && WingSpace.canFly(mob))) {
                destination = home;
                plan(x, home.posY, z, d);
                if (flight == null) retryFlight = mob.ticksExisted + 100;
            }
            if (mob.airborne()) {
                if (d >= mob.width && follow(flight)) return;
                if (flight != null) {
                    Move last = flight[flight.length - 1];
                    if (Math.hypot(x - last.x(), z - last.z()) > 1
                        && mob.getDistanceSq(last.x(), last.y(), last.z()) <= 1) {
                        flight = null;
                        return;
                    }
                }
                flight = null;
                retryFlight = mob.ticksExisted + 100;
                descend();
                return;
            }
            // A partial path ends against the very wall that stopped us from flying.
            var path = navigation().getPath();
            if (path != null && !path.isComplete()) {
                halt();
                repath = mob.ticksExisted + 100;
            }
            if (mob.ticksExisted < repath) return;
            repath = mob.ticksExisted + (navigation().failed() ? 60 : 20);
            navigation().moveTo(x, home.posY, z, 1);
        }

        private void plan(double x, int homeY, double z, double d) {
            // A distant roost can be beyond the planner's loaded neighborhood. Fly there in legs.
            double portion = d > 96 ? 64 / d : 1;
            double y = Math.min(mob.ceiling(), homeY + Math.max(1, high * (d - 40) / d));
            Move goal = Move.toward(
                mob.posX + (x - mob.posX) * portion,
                mob.posY + MathHelper.clamp_double(y - mob.posY, -48, 48),
                mob.posZ + (z - mob.posZ) * portion,
                .52F);
            Move[] path = AirTravel.route(mob, goal, mob.ceiling());
            if (path.length > 0) {
                halt();
                mob.fly(true);
                if (mob.airborne()) flight = path;
            }
        }
    }

    /** A meal somebody dropped. */
    private static final class EatGoal extends MountGoals.MountGoal<EntityIafDragon> {

        private net.minecraft.entity.item.EntityItem meal;
        private int next, until;

        EatGoal(String path) {
            super(path);
        }

        private boolean hungry() {
            return DragonConfig.eatsItems && mob.hunger() < 100 && !mob.airborne() && !carried(mob);
        }

        @Override
        public boolean canUse() {
            if (mob.ticksExisted < next || !hungry()) return false;
            next = mob.ticksExisted + 20;
            meal = mob.food();
            return meal != null;
        }

        @Override
        public boolean canContinueToUse() {
            return hungry() && meal != null && !meal.isDead && mob.ticksExisted < until;
        }

        @Override
        public void start() {
            until = mob.ticksExisted + 200;
            navigation().moveTo(meal, 1);
        }

        @Override
        public void stop() {
            super.stop();
            meal = null;
        }

        @Override
        public void tick() {
            double reach = mob.width * 2 + mob.height * .5;
            if (mob.getDistanceSqToEntity(meal) >= Math.max(reach, mob.width * mob.width)) {
                if (!navigation().isInProgress() && (mob.ticksExisted & 15) == 0) navigation().moveTo(meal, 1);
                return;
            }
            int food = food(meal.getEntityItem());
            mob.eat(meal);
            mob.feed(food);
            mob.heal(food);
            meal = null;
        }
    }

    /** After whoever holds its stew. */
    private static final class TemptGoal extends MountGoals.MountGoal<EntityIafDragon> {

        private EntityPlayer player;
        private int next;

        TemptGoal(String path) {
            super(path);
        }

        private boolean tempting(EntityPlayer p) {
            return p != null && p.isEntityAlive()
                && mob.isBreedingItem(p.getHeldItem())
                && mob.getDistanceSqToEntity(p) < 100;
        }

        @Override
        public boolean canUse() {
            if (!DragonConfig.tempt || mob.ticksExisted < next || mob.airborne() || carried(mob)) return false;
            next = mob.ticksExisted + 10;
            player = mob.worldObj.getClosestPlayerToEntity(mob, 10);
            return tempting(player);
        }

        @Override
        public boolean canContinueToUse() {
            return tempting(player);
        }

        @Override
        public void stop() {
            super.stop();
            player = null;
        }

        @Override
        public void tick() {
            lookControl().setLookAt(player, 30, 30);
            double close = mob.width * .5 + 2.5;
            if (mob.getDistanceSqToEntity(player) < close * close) navigation().stop();
            else if (mob.ticksExisted >= next) {
                next = mob.ticksExisted + 10;
                navigation().moveTo(player, 1);
            }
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
            if (carried(mob)) {
                halt();
                return;
            }
            double d = mob.getDistanceSqToEntity(target);
            if (mob.stage() >= 2 && !mob.landing
                && (d > 324 || target.posY > mob.posY + 4 || target.posY < mob.posY - 5)
                && !mob.isInWater()
                && mob.openAbove()) mob.fly(true);
            if (mob.airborne()) {
                if (mob.landing) descend();
                else if (prey != null && DragonConfig.airAttacks) assault(prey);
                else if (d < 49) descend();
                else go(
                    target.posX,
                    target.posY + (prey == null ? 1.5 : 4),
                    target.posZ,
                    .52 * DragonConfig.flightSpeed);
                return;
            }
            mob.landing = false;
            lookControl().setLookAt(target, 40, 30);
            if (mob.ticksExisted < repath) return;
            // The way to prey that stands still stays good.
            if (navigation().isInProgress() && target == sought && target.getDistanceSq(soughtX, soughtY, soughtZ) < 1
                || prey != null && mob.combat.touches(target, .5)) {
                repath = mob.ticksExisted + 8;
                return;
            }
            sought = target;
            soughtX = target.posX;
            soughtY = target.posY;
            soughtZ = target.posZ;
            // A search for prey it can't reach goes through everywhere it can, so it waits longer for the next one.
            boolean lost = navigation().failed();
            repath = mob.ticksExisted + (lost ? 40 : 8);
            // It neither hears nor finds a way to prey this far off unless it flies there.
            if (d < 4096) navigation().moveTo(target, 1);
        }

        private double soughtX, soughtY, soughtZ, sideX, sideZ, offX, offY, offZ;
        private EntityLivingBase aimed, sought;

        /** Where each attack from the air takes it. */
        private void assault(EntityLivingBase prey) {
            double speed = DragonConfig.flightSpeed, above = 5 + 2 * mob.stage();
            if (aimed != prey) {
                aimed = prey;
                double x = prey.posX - mob.posX, z = prey.posZ - mob.posZ, far = Math.max(1, Math.hypot(x, z));
                double pass = MathHelper.clamp_double(far, 16, 40) / far;
                sideX = x * pass;
                sideZ = z * pass;
                offY = -1;
            }
            double flat = Math.hypot(prey.posX - mob.posX, prey.posZ - mob.posZ);
            switch (mob.combat.air) {
                case TACKLE -> go(
                    prey.posX,
                    prey.posY + prey.height * .5,
                    prey.posZ,
                    (mob.getDistanceSqToEntity(prey) < 100 ? 1 : .7) * speed);
                case HOVER -> {
                    if (offY < 0 || flat < 4 || flat > 30) {
                        offX = random().nextInt(20) - 10;
                        offY = above;
                        offZ = random().nextInt(20) - 10;
                    }
                    go(prey.posX + offX, prey.posY + offY, prey.posZ + offZ, .45 * speed);
                }
                case SCORCH -> {
                    double x = prey.posX + sideX - mob.posX, z = prey.posZ + sideZ - mob.posZ;
                    if (x * x + z * z < 100) {
                        sideX = -sideX;
                        sideZ = -sideZ;
                    }
                    go(prey.posX + sideX, prey.posY + above, prey.posZ + sideZ, .6 * speed);
                }
            }
        }
    }

    /** Along a planned flight, and down at its end or as soon as something is in the way. */
    private static final class RouteGoal extends FlightGoal {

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
        }

        @Override
        public void tick() {
            if (!follow(mob.wanderRoute)) {
                mob.wanderRoute = null;
                if (mob.isInWater()) mob.fly(false);
                else descend();
            }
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
                int ceiling = mob.ceiling(), range = DragonConfig.wanderRange;
                for (int i = 0; i < 3; i++) {
                    double gx = x + random().nextInt(2 * range + 1) - range;
                    double gy = Math.min(ceiling, mob.posY + 6 + random().nextInt(9));
                    double gz = z + random().nextInt(2 * range + 1) - range;
                    if (mob.startWanderFlight(gx, gy, gz)) return;
                }
            }
            // On foot it strolls about where it is, and back towards home from too far.
            if (home != null && Math.hypot(mob.posX - x, mob.posZ - z) < DragonConfig.wanderRange) {
                x = MathHelper.floor_double(mob.posX);
                z = MathHelper.floor_double(mob.posZ);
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
        Move[] route = AirTravel.route(this, Move.toward(x, y, z, .4F), ceiling());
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

    private int ceiling() {
        return Math.min(Habitat.ceiling(worldObj) - 11, DragonConfig.maxFlight);
    }

    private boolean openAbove() {
        return worldObj.canBlockSeeTheSky(
            MathHelper.floor_double(posX),
            MathHelper.floor_double(boundingBox.maxY),
            MathHelper.floor_double(posZ));
    }

    @Override
    protected double limitAscent(double rise) {
        if (posY > ceiling()) return Math.min(-.15, rise);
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
        pose();
    }

    @Override
    protected String sound(String action) {
        String age = stage() < 2 ? "child" : stage() < 4 ? "teen" : "adult";
        return CommonProxy.ID + ":dragon."
            + element.name
            + "."
            + (action.startsWith("breath") ? "" : age + "_")
            + action;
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
        for (int slot = 0; slot < 5; slot++) {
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

    void pose() {
        BodyPose.of(element.name + "dragon")
            .place(this, parts, renderScale());
        rest.placed(this, days());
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
