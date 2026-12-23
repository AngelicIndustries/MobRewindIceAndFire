package industries.angelic.mobrewindiceandfire.entity;

import java.util.UUID;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraftforge.common.BiomeDictionary;

import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

public abstract class EntityMyrmex extends EntityCreature implements IMerchant, HitPart.BoundedOwner, Nimble.Host {

    public enum Caste {

        WORKER(.9F, .9F, .6F, 20, 4, 3, .30, 0),
        SOLDIER(1.2F, .95F, .8F, 40, 6, 6, .35, 1),
        ROYAL(1.9F, 1.86F, 1.25F, 50, 9, 6, .3, 2),
        SENTINEL(1.3F, 1.95F, .8F, 60, 12, 9, .35, 2),
        QUEEN(2.9F, 1.86F, 1.75F, 120, 15, 10.5, .2, 3),
        SWARMER(.5F, .5F, .25F, 5, 0, 2, .4, 0);

        public final float width, height, scale;
        final int hp, armor, rank;
        final double damage, speed;

        Caste(float w, float h, float model, int hp, int armor, double damage, double speed, int rank) {
            width = w;
            height = h;
            scale = model;
            this.hp = hp;
            this.armor = armor;
            this.damage = damage;
            this.speed = speed;
            this.rank = rank;
        }
    }

    public static final class Worker extends EntityMyrmex {

        public Worker(World w) {
            super(w, Caste.WORKER);
        }
    }

    public static final class Soldier extends EntityMyrmex {

        public Soldier(World w) {
            super(w, Caste.SOLDIER);
        }
    }

    public static final class Royal extends EntityMyrmex {

        public Royal(World w) {
            super(w, Caste.ROYAL);
        }
    }

    public static final class Sentinel extends EntityMyrmex {

        public Sentinel(World w) {
            super(w, Caste.SENTINEL);
        }
    }

    public static final class Queen extends EntityMyrmex {

        public Queen(World w) {
            super(w, Caste.QUEEN);
        }
    }

    public static final class Swarmer extends EntityMyrmex {

        public Swarmer(World w) {
            super(w, Caste.SWARMER);
        }
    }

    public static EntityMyrmex create(World world, int caste) {
        return switch (caste) {
            case 1 -> new Soldier(world);
            case 2 -> new Royal(world);
            case 3 -> new Sentinel(world);
            case 4 -> new Queen(world);
            default -> new Worker(world);
        };
    }

    public final Caste caste;
    private String hiveId = "";
    private Hive hive;
    private UUID owner;
    private int growthTicks, eggTicks, age, exposed, attackDelay, lastStage = -1;
    private EntityPlayer customer;
    private MerchantRecipeList offers;
    final RoyalFlight flight;
    // It crawls on walls with Nimble Spiders through vanilla's AI helpers, so only its flight is Behavioral's.
    private final SteerMotor wingbeat = new SteerMotor(this, SteerMotor.Profile.FLYER);
    boolean founding;
    private EntityItem gathering;
    private EntityLivingBase striking;
    public int animation;
    public boolean sting;

    EntityMyrmex(World w, Caste caste) {
        super(w);
        this.caste = caste;
        targets = CreatureParts.create(this);
        wings = WingSpace.create(this);
        flight = caste == Caste.ROYAL ? new RoyalFlight(this) : null;
        stepHeight = 1;
        experienceValue = 4 + caste.rank * 5;
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(caste.hp);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(32);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(caste.speed);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(caste.damage);
        setHealth(caste.hp);
        resize();
        tasks.addTask(1, new EntityAISwimming(this));
        tasks.addTask(5, new EntityAIWander(this, .7) {

            @Override
            public boolean shouldExecute() {
                return !isChild() && customer == null
                    && getAttackTarget() == null
                    && !hidden()
                    && gathering == null
                    && !flying()
                    && super.shouldExecute();
            }
        });
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
        dataWatcher.addObject(21, (byte) 2);
        dataWatcher.addObject(22, (byte) 0);
    }

    @Override
    public boolean isChild() {
        return stage() < 2;
    }

    public boolean jungle() {
        return dataWatcher.getWatchableObjectByte(20) == 1;
    }

    public int stage() {
        return dataWatcher.getWatchableObjectByte(21);
    }

    public boolean hidden() {
        return dataWatcher.getWatchableObjectByte(22) == 1;
    }

    public boolean flying() {
        return dataWatcher.getWatchableObjectByte(22) == 2;
    }

    public Hive hive() {
        return hive;
    }

    public void summon(EntityPlayer p) {
        owner = p.getUniqueID();
        dataWatcher.updateObject(22, (byte) (WingSpace.canFly(this) ? 2 : 0));
    }

    public void initialize(boolean jungle, Hive home, int stage) {
        dataWatcher.updateObject(20, (byte) (jungle ? 1 : 0));
        dataWatcher.updateObject(21, (byte) MathHelper.clamp_int(stage, 0, 2));
        hiveId = home == null ? "" : home.id;
        hive = home;
        resize();
    }

    private Nimble climbing;

    @Override
    public Nimble climbing() {
        return climbing;
    }

    // Swap all three helpers together. The climbing navigator requires a live climber during AI updates.
    private void updateClimbing() {
        if (isChild() || flying() || caste == Caste.SWARMER) {
            if (climbing != null) climbing.detach();
            climbing = null;
        } else if (climbing == null) climbing = Nimble.Host.attach(this, caste.speed);
    }

    @Override
    public void func_145781_i(int id) {
        super.func_145781_i(id);
        if (id == 22 && caste != null) updateClimbing();
    }

    private void resize() {
        if (lastStage == stage()) return;
        lastStage = stage();
        float size = lastStage == 0 ? .5F : lastStage == 1 ? .75F : 1;
        double x = posX, y = posY, z = posZ;
        setSize(caste.width * size, caste.height * size);
        setPosition(x, y, z);
        updateClimbing();
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData data) {
        boolean jungle = BiomeDictionary.isBiomeOfType(
            worldObj.getBiomeGenForCoords(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)),
            BiomeDictionary.Type.JUNGLE);
        initialize(jungle, null, 2);
        return data;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    public int getTotalArmorValue() {
        return caste == null ? 0 : caste.armor;
    }

    @Override
    public EnumCreatureAttribute getCreatureAttribute() {
        return EnumCreatureAttribute.ARTHROPOD;
    }

    @Override
    protected void fall(float distance) {
        if (caste != Caste.ROYAL && caste != Caste.SWARMER && (climbing == null || climbing.fallDamage()))
            super.fall(distance);
    }

    @Override
    public boolean isOnSameTeam(EntityLivingBase other) {
        if (other == this || owner != null && owner.equals(other.getUniqueID())) return true;
        if (other instanceof EntityMyrmex m) {
            if (owner != null) return owner.equals(m.owner);
            return !hiveId.isEmpty() ? hiveId.equals(m.hiveId) : m.hiveId.isEmpty() && jungle() == m.jungle();
        }
        return super.isOnSameTeam(other);
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float damage) {
        if (src.getEntity() instanceof EntityLivingBase ally && isOnSameTeam(ally)
            || isChild() && src == DamageSource.inWall) return false;
        if (!super.attackEntityFrom(src, damage)) return false;
        exposed = 200;
        if (!worldObj.isRemote && src.getEntity() instanceof EntityLivingBase attacker) {
            if (hive != null && attacker instanceof EntityPlayer p) hive.adjust(p, -5 * caste.rank);
            for (Object o : worldObj.getEntitiesWithinAABB(EntityMyrmex.class, boundingBox.expand(24, 12, 24))) {
                EntityMyrmex guard = (EntityMyrmex) o;
                if (isOnSameTeam(guard) && !guard.isChild()) guard.setAttackTarget(attacker);
            }
        }
        return true;
    }

    @Override
    public void onDeath(DamageSource src) {
        if (hive != null && src.getEntity() instanceof EntityPlayer p) hive.adjust(p, -15);
        super.onDeath(src);
    }

    @Override
    public void setDead() {
        if (flight != null) flight.separate();
        if (hive != null) hive.leave(getUniqueID());
        super.setDead();
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (caste == Caste.SWARMER || isChild()) return;
        int i = jungle() ? 1 : 0;
        dropItem(MyrmexItems.chitin[i], 1 + rand.nextInt(2 + caste.rank + looting));
        dropItem(MyrmexItems.resin[i], 1 + rand.nextInt(3 + caste.rank + looting));
        if (rand.nextInt(4) == 0) dropItem(MyrmexItems.stinger, 1);
        if (getHeldItem() != null) {
            entityDropItem(getHeldItem(), 0);
            setCurrentItemOrArmor(0, null);
        }
    }

    @Override
    public boolean interact(EntityPlayer p) {
        if (isChild() || caste == Caste.SWARMER) return false;
        if (worldObj.isRemote) return true;
        ItemStack stack = p.getHeldItem();
        if (hive != null && stack != null && stack.getItem() == MyrmexItems.staff[jungle() ? 1 : 0]) {
            MyrmexItems.bind(p, stack, hive);
        } else if (hive != null && hive.score(p) >= 50 && customer == null && !p.isSneaking()) {
            setCustomer(p);
            p.displayGUIMerchant(this, getCommandSenderName());
        } else p.addChatMessage(
            new ChatComponentTranslation(
                "message." + CommonProxy.ID + ".reputation",
                hive == null ? 0 : hive.score(p)));
        return true;
    }

    @Override
    public EntityPlayer getCustomer() {
        return customer;
    }

    @Override
    public void setCustomer(EntityPlayer p) {
        // Restocks between customers.
        if (p == null && offers != null) for (Object o : offers) {
            MerchantRecipe recipe = (MerchantRecipe) o;
            if (recipe.isRecipeDisabled()) recipe.func_82783_a(2 + rand.nextInt(6) + rand.nextInt(6));
        }
        customer = p;
    }

    @Override
    public MerchantRecipeList getRecipes(EntityPlayer p) {
        if (offers == null) offers = MyrmexItems.offers(this);
        return offers;
    }

    @Override
    public void setRecipes(MerchantRecipeList list) {
        offers = list;
    }

    @Override
    public void useRecipe(MerchantRecipe recipe) {
        recipe.incrementToolUses();
        if (customer != null && hive != null) hive.adjust(customer, 1);
    }

    @Override
    public void func_110297_a_(ItemStack stack) {}

    @Override
    public void onLivingUpdate() {
        resize();
        if (worldObj.isRemote) {
            if (animation > 0) animation--;
        } else {
            age++;
            if (caste == Caste.SWARMER && age > 1800) {
                setDead();
                return;
            }
            if (!founding && caste != Caste.SWARMER && hive == null && ticksExisted % 40 == 1) {
                MyrmexHives all = MyrmexHives.get(worldObj);
                hive = hiveId.isEmpty() ? all.nearest(posX, posY, posZ, jungle(), 32) : all.lookup(hiveId);
                if (hive == null && caste == Caste.QUEEN) hive = all.found(
                    MathHelper.floor_double(posX),
                    MathHelper.floor_double(posY),
                    MathHelper.floor_double(posZ),
                    jungle());
            }
            if (hive != null && (!hasHome() || ticksExisted == 1)) {
                hiveId = hive.id;
                hive.join(getUniqueID());
                setHomeArea(hive.x, hive.y, hive.z, caste == Caste.QUEEN ? 5 : 50);
            }
            if (isChild() && ++growthTicks >= Config.larvaTicks) {
                growthTicks = 0;
                dataWatcher.updateObject(21, (byte) (stage() + 1));
                resize();
            }
            if (exposed > 0) exposed--;
        }
        super.onLivingUpdate();
    }

    // Nimble Spiders sets onGround on walls and ceilings, too.
    boolean onFloor() {
        return onGround && (climbing == null || climbing.onFloor());
    }

    boolean sky() {
        return worldObj.canBlockSeeTheSky(
            MathHelper.floor_double(posX),
            MathHelper.floor_double(boundingBox.maxY),
            MathHelper.floor_double(posZ));
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        if (isChild() || customer != null) {
            getNavigator().clearPathEntity();
            moveForward = 0;
            if (customer != null && (!customer.isEntityAlive() || getDistanceSqToEntity(customer) > 64))
                customer = null;
            return;
        }
        if (attackDelay > 0) attackDelay--;
        if (animation > 0 && --animation == 7
            && striking != null
            && striking.isEntityAlive()
            && inReach(striking)
            && !isOnSameTeam(striking)
            && !(striking instanceof EntityPlayer player && friendly(player))) {
            float amount = (float) getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue();
            if (striking.attackEntityFrom(DamageSource.causeMobDamage(this), amount) && sting) striking
                .addPotionEffect(new PotionEffect(Potion.poison.id, 60 + caste.rank * 40, caste.rank >= 2 ? 1 : 0));
            striking = null;
        }
        if (caste == Caste.WORKER && hive != null && forage()) return;
        EntityLivingBase target = getAttackTarget();
        if (target != null && (!target.isEntityAlive() || isOnSameTeam(target)
            || getDistanceSqToEntity(target) > 1600
            || target instanceof EntityPlayer p && friendly(p))) target = null;
        EntityPlayer leader = owner == null ? null : worldObj.func_152378_a(owner);
        if (target == null && (ticksExisted + getEntityId()) % 10 == 0) {
            if (leader != null) {
                target = leader.getAITarget();
                if (target == null) target = leader.getLastAttacker();
                if (target != null
                    && (!target.isEntityAlive() || isOnSameTeam(target) || getDistanceSqToEntity(target) > 1024))
                    target = null;
            } else if (caste != Caste.SWARMER) {
                double best = hidden() ? 16 : 225;
                for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(15, 6, 15))) {
                    EntityLivingBase e = (EntityLivingBase) o;
                    if (!e.isEntityAlive() || isOnSameTeam(e)
                        || !(e instanceof EntityPlayer p ? !friendly(p) : e instanceof IMob)) continue;
                    double d = getDistanceSqToEntity(e);
                    if (d < best && canEntityBeSeen(e)) {
                        best = d;
                        target = e;
                    }
                }
            }
        }
        if (getAttackTarget() != target) setAttackTarget(target);
        if (flight != null && flight.tick()) {
            dataWatcher.updateObject(22, (byte) 0);
            return;
        }
        if (founding && target == null && age % 60 == 0 && onFloor() && sky()) {
            if (industries.angelic.mobrewindiceandfire.block.MyrmexNest.settle(this)) founding = false;
        }
        boolean air = (caste == Caste.SWARMER || caste == Caste.ROYAL && sky()) && WingSpace.canFly(this);
        if (!air && flying()) motionY = Math.min(0, motionY);
        boolean hide = caste == Caste.SENTINEL && target == null && exposed == 0 && onFloor() && sky();
        dataWatcher.updateObject(22, (byte) (air ? 2 : hide ? 1 : 0));
        if (hide) {
            getNavigator().clearPathEntity();
            moveForward = 0;
            return;
        }
        if (target != null) {
            if (inReach(target) && attackDelay == 0) {
                attackDelay = 20;
                animation = 14;
                striking = target;
                sting = rand.nextBoolean();
                playSound(CommonProxy.ID + (sting ? ":myrmex.sting" : ":myrmex.bite"), 1, 1);
                worldObj.setEntityState(this, (byte) (sting ? 42 : 41));
            }
            if (!air && ticksExisted % 5 == 0) getNavigator().tryMoveToEntityLiving(target, 1.15);
            getLookHelper().setLookPositionWithEntity(target, 30, 30);
        } else if (caste == Caste.QUEEN && hive != null) lay();
        else if (caste == Caste.SOLDIER && (ticksExisted + getEntityId()) % 40 == 0) guard();
        if (air && flight != null && target == null) flight.cruise();
        else if (air) fly(target == null ? leader : target);
    }

    private boolean friendly(EntityPlayer p) {
        return p.capabilities.disableDamage || worldObj.difficultySetting == EnumDifficulty.PEACEFUL
            || hive != null && hive.score(p) >= 25;
    }

    private boolean inReach(EntityLivingBase e) {
        double distance = .9 + width * .8 + e.width * .5;
        return getDistanceSqToEntity(e) < distance * distance && canEntityBeSeen(e);
    }

    private void guard() {
        Worker nearest = null;
        double best = Double.MAX_VALUE;
        for (Object o : worldObj.getEntitiesWithinAABB(Worker.class, boundingBox.expand(20, 8, 20))) {
            Worker worker = (Worker) o;
            if (!worker.isEntityAlive() || !isOnSameTeam(worker)) continue;
            double distance = getDistanceSqToEntity(worker);
            if (distance <= 16) return;
            if (distance < best) {
                nearest = worker;
                best = distance;
            }
        }
        // Escort the worker to within four blocks. An entity chase also searches for
        // ceiling ambush routes in Nimble Spiders, even across an impassable wall.
        if (nearest != null) getNavigator().tryMoveToXYZ(nearest.posX, nearest.boundingBox.minY, nearest.posZ, 1);
    }

    private void fly(EntityLivingBase target) {
        double x, y, z;
        if (target != null) {
            x = target.posX;
            y = target.posY + target.height * .55;
            z = target.posZ;
            if (target instanceof EntityPlayer p && p.getUniqueID()
                .equals(owner)) {
                x += 2 * Math.sin(age * .05 + getEntityId());
                z += 2 * Math.cos(age * .05 + getEntityId());
                y += 1;
            }
        } else {
            double angle = age * .025 + getEntityId();
            x = (hive == null ? posX : hive.x) + Math.sin(angle) * 9;
            z = (hive == null ? posZ : hive.z) + Math.cos(angle) * 9;
            y = worldObj.getHeightValue(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)) + 4;
        }
        fly(x, y, z);
    }

    void fly(double x, double y, double z) {
        double pace = .33 / getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue();
        wingbeat.commit(Move.toward(x, y, z, (float) pace));
    }

    @Override
    protected float func_110146_f(float yaw, float distance) {
        if (climbing != null && climbing.faceTravel()) return distance;
        return super.func_110146_f(yaw, distance);
    }

    @Override
    public void moveEntityWithHeading(float side, float forward) {
        if (!worldObj.isRemote && flying() && (wings == null || !WingSpace.canFly(this))) {
            dataWatcher.updateObject(22, (byte) 0);
            motionY = Math.min(0, motionY);
        }
        if (!flying()) {
            if (climbing != null && climbing.travel(side, forward)) return;
            super.moveEntityWithHeading(side, forward);
            if (climbing != null) climbing.afterVanillaTravel();
            return;
        }
        if (!worldObj.isRemote) {
            moveEntity(motionX, motionY, motionZ);
            fallDistance = 0;
            motionX *= .82;
            motionY *= .82;
            motionZ *= .82;
        }
    }

    private void lay() {
        if (climbing != null && !onFloor() || sky() || !hive.canLay() || ++eggTicks < Config.pregnantTicks) return;
        EntityMyrmexEgg egg = new EntityMyrmexEgg(worldObj);
        int roll = rand.nextInt(100);
        egg.initialize(roll < 50 ? 0 : roll < 75 ? 1 : roll < 90 ? 3 : 2, jungle(), hive, null);
        egg.setLocationAndAngles(
            posX + Math.sin(Math.toRadians(rotationYaw)) * 1.5,
            posY + .1,
            posZ - Math.cos(Math.toRadians(rotationYaw)) * 1.5,
            0,
            0);
        if (worldObj.getCollidingBoundingBoxes(egg, egg.boundingBox)
            .isEmpty() && worldObj.spawnEntityInWorld(egg)) eggTicks = 0;
        else eggTicks = Math.max(0, Config.pregnantTicks - 60);
    }

    private boolean forage() {
        int color = jungle() ? 1 : 0;
        if (getHeldItem() != null) {
            if (ticksExisted % 10 == 0 && worldObj.blockExists(hive.x + 5, hive.y, hive.z - 4)
                && worldObj.getTileEntity(hive.x + 5, hive.y, hive.z - 4) instanceof TileEntityChest chest) {
                if (getDistanceSq(hive.x + 5.5, hive.y, hive.z - 3.5) > 5)
                    getNavigator().tryMoveToXYZ(hive.x + 5.5, hive.y, hive.z - 2.5, 1);
                else for (int i = 0; i < chest.getSizeInventory(); i++) if (chest.getStackInSlot(i) == null) {
                    chest.setInventorySlotContents(i, getHeldItem());
                    chest.markDirty();
                    setCurrentItemOrArmor(0, null);
                    break;
                }
            }
        }
        if (gathering == null && ticksExisted % 8 == 0) {
            double best = 12 * 12;
            for (Object o : worldObj.getEntitiesWithinAABB(EntityItem.class, boundingBox.expand(12, 5, 12))) {
                EntityItem item = (EntityItem) o;
                boolean gift = item.getEntityItem()
                    .getItem() == MyrmexItems.resin[color];
                if (!gift && (!(item.getEntityItem()
                    .getItem() instanceof ItemFood) || getHeldItem() != null || getAttackTarget() != null)) continue;
                double d = getDistanceSqToEntity(item);
                if (d < best && canEntityBeSeen(item)) {
                    gathering = item;
                    best = d;
                }
            }
        }
        if (gathering == null) return false;
        if (gathering.isDead || gathering.getEntityItem().stackSize <= 0 || getDistanceSqToEntity(gathering) > 225) {
            gathering = null;
            return false;
        }
        if (getDistanceSqToEntity(gathering) > 2) {
            if (ticksExisted % 8 == 0
                && !getNavigator().tryMoveToXYZ(gathering.posX, gathering.posY, gathering.posZ, 1)) gathering = null;
            return gathering != null;
        }
        ItemStack stack = gathering.getEntityItem();
        if (stack.getItem() == MyrmexItems.resin[color]) {
            String name = gathering.func_145800_j();
            EntityPlayer p = name == null ? null : worldObj.getPlayerEntityByName(name);
            if (p != null) {
                hive.adjust(p, 5);
                worldObj.spawnEntityInWorld(new EntityXPOrb(worldObj, p.posX, p.posY, p.posZ, rand.nextInt(3) + 1));
            }
            stack.stackSize--;
            playSound("mob.slime.small", 1, 1);
        } else if (getHeldItem() == null && stack.getItem() instanceof ItemFood)
            setCurrentItemOrArmor(0, stack.splitStack(1));
        if (stack.stackSize <= 0) gathering.setDead();
        else gathering.setEntityItemStack(stack.copy());
        gathering = null;
        return true;
    }

    @Override
    public void handleHealthUpdate(byte state) {
        if (state == 77) {
            for (int i = 0; i < 6; i++) worldObj.spawnParticle(
                "heart",
                posX + rand.nextGaussian() * .6,
                posY + height,
                posZ + rand.nextGaussian() * .6,
                0,
                .04,
                0);
            return;
        }
        if (state == 41 || state == 42) {
            animation = 14;
            sting = state == 42;
        } else super.handleHealthUpdate(state);
    }

    @Override
    protected String getLivingSound() {
        return CommonProxy.ID + ":myrmex.idle";
    }

    @Override
    protected String getHurtSound() {
        return CommonProxy.ID + ":myrmex.hurt";
    }

    @Override
    protected String getDeathSound() {
        return CommonProxy.ID + ":myrmex.die";
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setString("HiveUUID", hiveId);
        n.setBoolean("Jungle", jungle());
        n.setInteger("GrowthStage", stage());
        n.setInteger("GrowthTicks", growthTicks);
        n.setInteger("EggTicks", eggTicks);
        n.setInteger("Age", age);
        if (flight != null) n.setInteger("ReleaseTicks", flight.released);
        if (founding) n.setBoolean("Founding", true);
        if (owner != null) n.setString("Summoner", owner.toString());
        if (offers != null) n.setTag("Offers", offers.getRecipiesAsTags());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        initialize(n.getBoolean("Jungle"), null, n.hasKey("GrowthStage") ? n.getInteger("GrowthStage") : 2);
        hiveId = n.getString("HiveUUID");
        growthTicks = n.getInteger("GrowthTicks");
        eggTicks = n.getInteger("EggTicks");
        age = n.getInteger("Age");
        if (flight != null) flight.released = n.getInteger("ReleaseTicks");
        founding = caste == Caste.QUEEN && hiveId.isEmpty() && n.getBoolean("Founding");
        if (n.hasKey("Summoner")) try {
            owner = UUID.fromString(n.getString("Summoner"));
        } catch (IllegalArgumentException ignored) {
            owner = null;
        }
        if (n.hasKey("Offers")) offers = new MerchantRecipeList(n.getCompoundTag("Offers"));
    }

    final WingSpace wings;
    private final CreatureParts targets;

    @Override
    public net.minecraft.util.AxisAlignedBB partBounds() {
        return targets == null ? null : targets.bounds;
    }

    @Override
    public net.minecraft.entity.boss.EntityDragonPart[] getParts() {
        return targets == null ? null : targets.parts;
    }

    @Override
    public void moveEntity(double dx, double dy, double dz) {
        TerrainClearance.move(this, targets == null ? null : targets.clearance, dx, dy, dz, super::moveEntity);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (climbing != null) climbing.sync();
        if (wings != null) wings.update(this);
        if (targets != null) targets.place(this);
    }
}
