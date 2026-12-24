package industries.angelic.mobrewindiceandfire.entity;

import java.util.UUID;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraftforge.common.BiomeDictionary;

import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Senses;
import industries.angelic.behavioral.entity.act.Fling;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.MyrmexTrades;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;

public abstract class EntityMyrmex extends EntityCreature implements IMerchant, HitPart.BoundedOwner, Nimble.Host {

    public enum Caste {

        WORKER(.9F, .9F, .6F, 20, 4, 3, .30, 0, 3, 32),
        SOLDIER(1.2F, .95F, .8F, 40, 6, 6, .35, 1, 5, 64),
        ROYAL(1.9F, 1.86F, 1.25F, 50, 9, 6, .3, 2, 10, 64),
        SENTINEL(1.3F, 1.95F, .8F, 60, 12, 9, .35, 2, 8, 64),
        QUEEN(2.9F, 1.86F, 1.75F, 120, 15, 10.5, .2, 3, 20, 128),
        SWARMER(.5F, .5F, .25F, 5, 0, 2, .35, 0, 0, 64);

        public final float width, height, scale;
        final int hp, armor, rank, xp, range;
        final double damage, speed;

        Caste(float w, float h, float model, int hp, int armor, double damage, double speed, int rank, int xp,
            int range) {
            width = w;
            height = h;
            scale = model;
            this.hp = hp;
            this.armor = armor;
            this.damage = damage;
            this.speed = speed;
            this.rank = rank;
            this.xp = xp;
            this.range = range;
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

    public static final Behavior<EntityMyrmex> BEHAVIOR = MyrmexGoals.BEHAVIOR;

    public final Caste caste;
    private String hiveId = "";
    private Hive hive;
    private UUID owner;
    private int growthTicks, eggTicks, age, attackDelay, healTicks, lastStage = -1;
    /** Ticks a sentinel stays out of hiding. */
    int exposed;
    private int nextPrey;
    private long seen;
    private EntityPlayer customer;
    private MerchantRecipeList offers;
    final RoyalFlight flight;
    boolean founding;
    /** The soldier that guards it. */
    EntityMyrmex guard;
    private EntityLivingBase striking;
    /** What its body is doing, and for how many ticks it has been. */
    public int move, frame;
    public static final int BITE = 1, STING = 2, SLASH = 3, GRAB = 4, NIBBLE = 5, DIG = 6, EGG = 7;

    EntityMyrmex(World w, Caste caste) {
        super(w);
        this.caste = caste;
        targets = CreatureParts.create(this);
        wings = WingSpace.create(this);
        flight = caste == Caste.ROYAL ? new RoyalFlight(this) : null;
        stepHeight = 1;
        experienceValue = caste.xp;
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(caste.hp);
        // Only the search for a way uses this, and no search gets to a place beyond it. Sight goes by the caste.
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(Math.max(64, caste.range));
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(caste.speed);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(caste.damage * Config.myrmexStrength / 3);
        setHealth(caste.hp);
        resize();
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
        exposed = 300;
        if (worldObj.isRemote) return true;
        if (damage >= 1 && riddenByEntity != null
            && (caste == Caste.WORKER || caste == Caste.SENTINEL && rand.nextInt(2) == 0)) release();
        if (damage >= 1 && caste == Caste.WORKER && rand.nextInt(3) == 0) dropHeld();
        if (src.getEntity() instanceof EntityLivingBase attacker) {
            if (hive != null) {
                if (attacker instanceof EntityPlayer p) hive.adjust(p, -5 * caste.rank);
                hive.warn(attacker);
            } else for (Object o : worldObj.getEntitiesWithinAABB(EntityMyrmex.class, boundingBox.expand(24, 12, 24))) {
                EntityMyrmex other = (EntityMyrmex) o;
                if (isOnSameTeam(other) && other.getAttackTarget() == null) other.alert(attacker);
            }
            alert(attacker);
        }
        return true;
    }

    private void alert(EntityLivingBase attacker) {
        if (!isChild() && fights(attacker)) setAttackTarget(attacker);
    }

    void dropHeld() {
        if (getHeldItem() == null) return;
        entityDropItem(getHeldItem(), 0);
        setCurrentItemOrArmor(0, null);
    }

    /** What it holds in its mandibles or tail: a victim, or one of the brood. */
    public EntityLivingBase held() {
        return riddenByEntity instanceof EntityLivingBase e && e.isEntityAlive() ? e : null;
    }

    void release() {
        if (riddenByEntity == null) return;
        net.minecraft.entity.Entity e = riddenByEntity;
        double x = e.posX, y = Math.max(posY, e.posY), z = e.posZ;
        e.mountEntity(null);
        if (!(e instanceof EntityPlayer)) e.setPosition(x, y, z);
    }

    @Override
    public void updateRiderPosition() {
        if (riddenByEntity == null) return;
        double radius = 1.05, up = .25;
        if (caste == Caste.SENTINEL) {
            int t = move == GRAB ? Math.min(10, frame) : 10;
            radius = move == GRAB ? 3.25 - t * .2 : 1.25;
            up = riddenByEntity.height >= 1.75F ? .05 : t * .035;
        }
        double yaw = Math.toRadians(renderYawOffset);
        riddenByEntity.setPosition(
            posX - Math.sin(yaw) * radius,
            posY + up + riddenByEntity.yOffset,
            posZ + Math.cos(yaw) * radius);
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public void setCustomNameTag(String name) {
        super.setCustomNameTag(name);
        if (caste == Caste.QUEEN && hive != null && !worldObj.isRemote) hive.rename(name);
    }

    @Override
    public void onDeath(DamageSource src) {
        if (hive != null && src.getEntity() instanceof EntityPlayer p) hive.adjust(p, -15);
        super.onDeath(src);
    }

    @Override
    public void setDead() {
        if (flight != null) flight.separate();
        // Vanilla forgets a rider of the dead where it hangs.
        if (!worldObj.isRemote) release();
        if (hive != null) hive.leave(getUniqueID());
        super.setDead();
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (caste == Caste.SWARMER || isChild()) return;
        int i = jungle() ? 1 : 0;
        // Least and most chitin, resin and stingers in one roll.
        int[] n = switch (caste) {
            case QUEEN -> new int[] { 5, 12, 5, 12, -1, 1 };
            case ROYAL -> new int[] { 0, 5, 1, 6, -1, 1 };
            case SENTINEL -> new int[] { 0, 4, 1, 4, 1, 1 };
            case SOLDIER -> new int[] { 0, 3, -1, 3, -2, 1 };
            default -> new int[] { 0, 2, -1, 1, -2, 1 };
        };
        net.minecraft.item.Item[] kinds = { MyrmexItems.chitin[i], MyrmexItems.resin[i], MyrmexItems.stinger };
        for (int rolls = caste == Caste.WORKER ? 2 : 3; rolls > 0; rolls--) {
            int k = rand.nextInt(3), count = n[k * 2] + rand.nextInt(n[k * 2 + 1] - n[k * 2] + 1);
            if (looting > 0) count += rand.nextInt(looting + 1);
            if (count > 0) dropItem(kinds[k], count);
        }
        dropHeld();
    }

    @Override
    public boolean interact(EntityPlayer p) {
        if (isChild() || caste == Caste.SWARMER) return false;
        ItemStack stack = p.getHeldItem();
        // The tag's own use comes after this.
        if (stack != null && stack.getItem() == net.minecraft.init.Items.name_tag) return false;
        if (worldObj.isRemote) return true;
        if (hive != null && stack != null && stack.getItem() == MyrmexItems.staff[jungle() ? 1 : 0]) {
            MyrmexItems.bind(p, stack, hive);
        } else if (hive == null) MyrmexItems.say(p, "null_hive");
        else if (hive.score(p) >= 50 && customer == null && !p.isSneaking() && held() == null) {
            setCustomer(p);
            p.displayGUIMerchant(this, getCommandSenderName());
        } else
            p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".reputation", hive.score(p)));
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
        if (offers == null) offers = MyrmexTrades.offers(this, rand);
        return offers;
    }

    @Override
    public void setRecipes(MerchantRecipeList list) {
        offers = list;
    }

    @Override
    public void useRecipe(MerchantRecipe recipe) {
        recipe.incrementToolUses();
        if (customer == null) return;
        if (hive != null) hive.adjust(customer, 1);
        worldObj.spawnEntityInWorld(new EntityXPOrb(worldObj, posX, posY + .5, posZ, 3 + rand.nextInt(4)));
    }

    @Override
    public void func_110297_a_(ItemStack stack) {
        if (worldObj.isRemote || livingSoundTime <= 20 - getTalkInterval()) return;
        livingSoundTime = -getTalkInterval();
        playSound(getLivingSound(), getSoundVolume(), getSoundPitch());
    }

    @Override
    public void onLivingUpdate() {
        resize();
        if (move != 0) act();
        hold = toward(hold, riddenByEntity != null);
        hide = toward(hide, hidden());
        soar = toward(soar, flying());
        if (!worldObj.isRemote) {
            age++;
            if (caste == Caste.SWARMER && age > 1800) {
                setDead();
                return;
            }
            if (caste != Caste.SWARMER && hive == null && ticksExisted % 40 == 1) join();
            if (hive != null && (!hasHome() || ticksExisted == 1)) {
                hiveId = hive.id;
                hive.join(getUniqueID());
                setHomeArea(hive.x, hive.y, hive.z, caste == Caste.QUEEN ? 5 : 50);
            }
            // Far from players it only updates once a second, but the hive grows on.
            long now = worldObj.getTotalWorldTime();
            int passed = seen == 0 ? 1 : (int) Math.max(1, Math.min(20, now - seen));
            seen = now;
            if (caste == Caste.QUEEN) lay(passed);
            if (isChild() && (growthTicks += passed) >= Config.larvaTicks) {
                growthTicks = 0;
                dataWatcher.updateObject(21, (byte) (stage() + 1));
                if (ridingEntity != null) mountEntity(null);
                resize();
            }
            if ((healTicks += passed) >= 500) {
                healTicks = 0;
                if (getHealth() < getMaxHealth() && onNest()) {
                    heal(1);
                    worldObj.setEntityState(this, (byte) 76);
                }
            }
            if (exposed > 0) exposed -= Math.min(exposed, passed);
        }
        super.onLivingUpdate();
    }

    private void join() {
        MyrmexHives all = MyrmexHives.get(worldObj);
        if (!hiveId.isEmpty()) hive = all.lookup(hiveId);
        if (hive == null && !founding) hive = all.nearest(posX, posY, posZ, jungle(), 32);
        // A queen in the open digs a nest first, but doesn't look for a place for good.
        if (hive == null && caste == Caste.QUEEN
            && !isChild()
            && (!sky() || age > 2400 || !industries.angelic.mobrewindiceandfire.block.MyrmexNest.couldSettle(this)))
            hive = all.found(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY),
                MathHelper.floor_double(posZ),
                jungle());
        if (hive == null) return;
        founding = false;
        hive.remember(worldObj);
        if (caste == Caste.QUEEN && hasCustomNameTag()) hive.rename(getCustomNameTag());
    }

    /** Whether it stands on its nest's resin. */
    boolean onNest() {
        return industries.angelic.mobrewindiceandfire.block.MyrmexBlocks.nest(
            worldObj.getBlock(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(boundingBox.minY - .2),
                MathHelper.floor_double(posZ)));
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

    /** Larvae, traders and sentinels in hiding stay put. */
    boolean still() {
        return busy() || hidden() || move == DIG || caste == Caste.SENTINEL && held() != null;
    }

    boolean busy() {
        return isChild() || customer != null;
    }

    @Override
    protected void updateAITick() {
        if (customer != null && (!customer.isEntityAlive() || getDistanceSqToEntity(customer) > 64)) customer = null;
        if (attackDelay > 0) attackDelay--;
        if (busy()) return;
        boolean calm = getAttackTarget() == null;
        boolean courting = flight != null && flight.tick();
        if (isDead) return;
        if (caste == Caste.SWARMER && leader() != null) {
            EntityPlayer p = leader();
            if (calm && getDistanceSqToEntity(p) >= 50) follow(p);
        }
        boolean air = !courting && (caste == Caste.SWARMER || caste == Caste.ROYAL && sky() && flight.mayFly())
            && WingSpace.canFly(this);
        boolean hide = caste == Caste.SENTINEL && calm && exposed == 0 && hidden();
        dataWatcher.updateObject(22, (byte) (air ? 2 : hide ? 1 : 0));
        if (caste != Caste.SENTINEL) return;
        if (!calm) exposed = Math.max(exposed, 100);
        if (held() == null) return;
        if (held() instanceof EntityPlayer p && friendly(p)) release();
        else if (move == 0) begin(NIBBLE);
    }

    /** Appears beside the player who called it, where there is room. */
    private void follow(EntityPlayer p) {
        double x = p.posX + rand.nextDouble() * 3 - 1.5, y = p.boundingBox.minY + 1,
            z = p.posZ + rand.nextDouble() * 3 - 1.5;
        if (worldObj.getCollidingBoundingBoxes(this, boundingBox.getOffsetBoundingBox(x - posX, y - posY, z - posZ))
            .isEmpty()) setPositionAndUpdate(x, y, z);
    }

    /** Goes into hiding. Only the goal that found the place calls this. */
    void hide() {
        dataWatcher.updateObject(22, (byte) 1);
    }

    boolean fights(EntityLivingBase e) {
        return e != null && e.isEntityAlive()
            && !isOnSameTeam(e)
            && getDistanceSqToEntity(e) <= caste.range * caste.range
            && !(e instanceof EntityPlayer p && friendly(p));
    }

    private EntityPlayer leader() {
        return owner == null ? null : worldObj.func_152378_a(owner);
    }

    EntityLivingBase findEnemy() {
        EntityPlayer leader = leader();
        if (leader != null) {
            EntityLivingBase target = leader.getAITarget();
            if (target == null) target = leader.getLastAttacker();
            return fights(target) && getDistanceSqToEntity(target) <= 1024 ? target : null;
        }
        if (caste == Caste.SWARMER || caste == Caste.WORKER && (getHeldItem() != null || held() != null)) return null;
        if (hive != null) {
            EntityLivingBase threat = hive.threat(this, 64);
            if (threat != null) return threat;
        }
        // Few players and a short list, so these are looked at often.
        double sight = hidden() ? 100 : caste.range * caste.range, best = sight;
        EntityLivingBase target = null;
        for (Object o : worldObj.playerEntities) {
            EntityPlayer p = (EntityPlayer) o;
            double d = getDistanceSqToEntity(p);
            if (d >= best || !fights(p)) continue;
            // It hunts down those the colony knows and dislikes without seeing them.
            if (!canEntityBeSeen(p) && (hive == null || !hive.grudge(p) || rand.nextInt(200) != 0)) continue;
            best = d;
            target = p;
        }
        return target != null || !Content.myrmexHunting ? target : prey();
    }

    /** Any other animal near. Each myrmex looks once in five to ten seconds, sentinels twice as often. */
    private EntityLivingBase prey() {
        if (ticksExisted < nextPrey) return null;
        nextPrey = ticksExisted + (caste == Caste.SENTINEL ? 40 : 80) + rand.nextInt(60);
        double reach = hidden() ? 8 : 24;
        EntityLivingBase[] near = new EntityLivingBase[4];
        double[] far = new double[4];
        int count = 0;
        for (Object o : worldObj
            .getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(reach, hidden() ? 4 : 6, reach))) {
            EntityLivingBase e = (EntityLivingBase) o;
            if (e instanceof EntityPlayer || !hunts(e)) continue;
            double d = getDistanceSqToEntity(e);
            int i = Math.min(count, 3);
            if (count > 3 && d >= far[3]) continue;
            for (; i > 0 && far[i - 1] > d; i--) {
                far[i] = far[i - 1];
                near[i] = near[i - 1];
            }
            far[i] = d;
            near[i] = e;
            count++;
        }
        for (int i = 0; i < Math.min(count, 4); i++) if (canEntityBeSeen(near[i])) return near[i];
        return null;
    }

    private boolean hunts(EntityLivingBase e) {
        if (e instanceof IMob || e instanceof EntityMyrmexEgg || e instanceof EntityTrollStatue || !fights(e))
            return false;
        if (e instanceof EntityMyrmex m) return m.hive != hive && m.owner == null
            && !(caste == Caste.ROYAL && (m.caste == Caste.ROYAL || hive == null || hive.reproduces()));
        if (e instanceof IEntityOwnable pet && pet.getOwner() instanceof EntityPlayer p) return !friendly(p);
        return !(e.ridingEntity instanceof EntityMyrmex);
    }

    void strike(EntityLivingBase target) {
        if (attackDelay > 0 || move != 0 || !inReach(target)) return;
        attackDelay = 20;
        striking = target;
        if (caste == Caste.WORKER) {
            release();
            if (rand.nextInt(3) == 0) dropHeld();
        }
        if (caste == Caste.SENTINEL) {
            if (held() != null) return;
            exposed = 300;
            begin(target.width < 2 && rand.nextInt(2) == 0 ? GRAB : rand.nextBoolean() ? STING : SLASH);
            return;
        }
        begin(rand.nextBoolean() ? STING : BITE);
        if (caste == Caste.WORKER || caste == Caste.SOLDIER) {
            boolean hit = hit(1);
            if (hit && move == STING) poison(200, 2);
        }
    }

    private static final int[] LENGTHS = { 0, 15, 15, 25, 15, 10, 45, 20 };

    public int length() {
        return move == STING && caste == Caste.SENTINEL ? 25 : LENGTHS[move];
    }

    // How far it holds, hides or flies, out of twenty.
    private int hold, hide, soar;

    private static int toward(int now, boolean on) {
        return on ? Math.min(20, now + 1) : Math.max(0, now - 1);
    }

    private static float part(int now, boolean on, float partial) {
        return MathHelper.clamp_float((now + (on ? partial : -partial)) / 20, 0, 1);
    }

    float holding(float partial) {
        return part(hold, riddenByEntity != null, partial);
    }

    float hiding(float partial) {
        return part(hide, hidden(), partial);
    }

    float soaring(float partial) {
        return part(soar, flying(), partial);
    }

    void begin(int what) {
        move = what;
        frame = 0;
        worldObj.setEntityState(this, (byte) (40 + what));
        if (what == BITE || what == NIBBLE || what == SLASH) sound("bite");
        else if (what == STING || what == GRAB) sound("sting");
    }

    private void sound(String name) {
        playSound(CommonProxy.ID + ":myrmex." + name, width, name.equals("sting") ? .6F : 1);
    }

    /** One tick of what it is doing. The body moves on both sides, the harm is done on the server. */
    private void act() {
        frame++;
        if (worldObj.isRemote) {
            if (move == DIG) dust();
        } else if (move == DIG) {
            if (!sky() || getAttackTarget() != null) move = 0;
            else if (frame == 42 && industries.angelic.mobrewindiceandfire.block.MyrmexNest.settle(this)) {
                founding = false;
                addPotionEffect(new PotionEffect(Potion.invisibility.id, 30, 0));
            }
        } else if (move == EGG) {
            if (frame == 10) egg();
        } else if (move == NIBBLE) {
            if (frame == 5 && held() != null)
                held().attackEntityFrom(DamageSource.causeMobDamage(this), (int) damage() / 6);
        } else if (striking != null) fight();
        if (frame >= length()) move = 0;
    }

    private void fight() {
        if (caste == Caste.SENTINEL) {
            if (move == GRAB && frame == 7) {
                if (hit(.5F) && striking.isEntityAlive() && striking.ridingEntity == null && riddenByEntity == null)
                    striking.mountEntity(this);
            } else if (move == SLASH && frame <= 20 && frame % 5 == 0) {
                sound("bite");
                hit(.25F);
            } else if (move == STING) {
                if (frame == 10) sound("sting");
                if ((frame == 6 || frame == 16) && hit(1)) poison(100, 3);
            }
        } else if (frame == 6 && caste != Caste.WORKER && caste != Caste.SOLDIER) {
            boolean queen = caste == Caste.QUEEN, stings = move == STING;
            if (!hit(stings ? 2 : 1) || !stings) return;
            poison(queen ? 200 : 70, queen ? 2 : 1);
            if (queen) Fling.awayFrom(striking, this, 2.8, striking.onGround ? 1.4 : 1);
        }
    }

    private double damage() {
        return getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue();
    }

    private boolean hit(float share) {
        if (!striking.isEntityAlive() || !inReach(striking)
            || isOnSameTeam(striking)
            || striking instanceof EntityPlayer p && friendly(p)) return false;
        return striking.attackEntityFrom(DamageSource.causeMobDamage(this), Math.max(1, (int) (damage() * share)));
    }

    private void poison(int ticks, int level) {
        striking.addPotionEffect(new PotionEffect(Potion.poison.id, ticks, level));
    }

    private void dust() {
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(boundingBox.minY - .2),
            z = MathHelper.floor_double(posZ);
        net.minecraft.block.Block block = worldObj.getBlock(x, y, z);
        if (block.getMaterial() == net.minecraft.block.material.Material.air) return;
        String name = "blockcrack_" + net.minecraft.block.Block.getIdFromBlock(block)
            + "_"
            + worldObj.getBlockMetadata(x, y, z);
        for (int i = 0; i < 9; i++) {
            double angle = rand.nextDouble() * Math.PI * 2, far = width * (.3 + rand.nextDouble() * .5);
            worldObj.spawnParticle(
                name,
                posX + Math.sin(angle) * far,
                boundingBox.minY + .1,
                posZ + Math.cos(angle) * far,
                rand.nextGaussian() * .15,
                .3,
                rand.nextGaussian() * .15);
        }
    }

    private boolean friendly(EntityPlayer p) {
        return p.capabilities.disableDamage || worldObj.difficultySetting == EnumDifficulty.PEACEFUL
            || hive != null && hive.score(p) >= 25;
    }

    boolean inReach(EntityLivingBase e) {
        if (e.ridingEntity == this) return true;
        double distance = caste == Caste.SWARMER ? 5 : (caste == Caste.SENTINEL ? 2.2 : .9) + width * .8 + e.width * .5;
        return getDistanceSqToEntity(e) < distance * distance && canEntityBeSeen(e);
    }

    /** One of the colony nobody guards yet: a worker, royal or queen. */
    EntityMyrmex ward() {
        EntityMyrmex nearest = null;
        double best = Double.MAX_VALUE;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityMyrmex.class, boundingBox.expand(32, 8, 32))) {
            EntityMyrmex m = (EntityMyrmex) o;
            if (m.caste != Caste.WORKER && m.caste != Caste.ROYAL && m.caste != Caste.QUEEN || m.isChild()
                || !m.isEntityAlive()
                || !isOnSameTeam(m)
                || m.guard != null && m.guard != this && Senses.present(m.guard)) continue;
            double distance = getDistanceSqToEntity(m);
            if (distance < best) {
                nearest = m;
                best = distance;
            }
        }
        return nearest;
    }

    boolean night() {
        return !worldObj.isDaytime();
    }

    /** Whether its work is outside right now. */
    boolean leaves() {
        return switch (caste) {
            case WORKER -> getHeldItem() == null && held() == null && (Config.ignoreDaytime || !night());
            case SENTINEL -> true;
            case ROYAL -> hive != null && hive.reproduces() && !night();
            default -> false;
        };
    }

    /** Whether it belongs inside right now. */
    boolean returns() {
        return caste != Caste.SWARMER && caste != Caste.SENTINEL && !leaves() && (guarded == null || !guarded.sky());
    }

    /** Whom a soldier escorts. */
    EntityMyrmex guarded;

    /** Where a flyer goes with nothing to fight: round its summoner, or round its hive. */
    Vec3 course() {
        EntityPlayer leader = leader();
        if (leader != null) return Vec3.createVectorHelper(
            leader.posX + 2 * Math.sin(age * .05 + getEntityId()),
            leader.posY + leader.height * .55 + 1,
            leader.posZ + 2 * Math.cos(age * .05 + getEntityId()));
        double angle = age * .025 + getEntityId();
        return Vec3.createVectorHelper(
            (hive == null ? posX : hive.x) + Math.sin(angle) * 9,
            worldObj.getHeightValue(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)) + 4,
            (hive == null ? posZ : hive.z) + Math.cos(angle) * 9);
    }

    /** All castes fly equally fast. */
    double flightPace() {
        return .33 / getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue();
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

    private void lay(int ticks) {
        if (busy() || move != 0
            || getAttackTarget() != null
            || climbing != null && !onFloor()
            || sky()
            || hive != null && !hive.canLay()) return;
        eggTicks += ticks;
        if (eggTicks >= Config.pregnantTicks) begin(EGG);
    }

    private void egg() {
        EntityMyrmexEgg egg = new EntityMyrmexEgg(worldObj);
        int roll = rand.nextInt(100);
        int kind = hive == null || hive.reproduces() ? roll < 50 ? 0 : roll < 75 ? 1 : roll < 90 ? 3 : 2
            : roll < 60 ? 0 : roll < 80 ? 1 : 3;
        egg.initialize(kind, jungle(), hive, null);
        double yaw = Math.toRadians(renderYawOffset);
        for (double back : new double[] { 5.25, 3.5, 1.5 }) {
            egg.setLocationAndAngles(posX + Math.sin(yaw) * back, posY + .75, posZ - Math.cos(yaw) * back, 0, 0);
            if (worldObj.getCollidingBoundingBoxes(egg, egg.boundingBox)
                .isEmpty() && worldObj.spawnEntityInWorld(egg)) {
                eggTicks = 0;
                return;
            }
        }
        eggTicks = Math.max(0, Config.pregnantTicks - 60);
    }

    /** Puts what it carries into a cocoon, or an old nest's chest. */
    void store(int[] at) {
        ItemStack stack = getHeldItem();
        if (stack == null) return;
        TileEntity tile = worldObj.getTileEntity(at[0], at[1], at[2]);
        if (tile instanceof industries.angelic.mobrewindiceandfire.block.MyrmexBlocks.Cocoon cocoon) {
            setCurrentItemOrArmor(0, null);
            cocoon.take(stack);
            if (stack.stackSize > 0) setCurrentItemOrArmor(0, stack);
        } else if (tile instanceof TileEntityChest chest)
            for (int i = 0; i < chest.getSizeInventory(); i++) if (chest.getStackInSlot(i) == null) {
                setCurrentItemOrArmor(0, null);
                chest.setInventorySlotContents(i, stack);
                chest.markDirty();
                return;
            }
    }

    /** Whether a store near a food room would take what it carries. */
    boolean takes(int[] at) {
        if (!worldObj.blockExists(at[0], at[1], at[2])) return false;
        TileEntity tile = worldObj.getTileEntity(at[0], at[1], at[2]);
        if (tile instanceof industries.angelic.mobrewindiceandfire.block.MyrmexBlocks.Cocoon cocoon)
            return cocoon.hasRoom(getHeldItem());
        if (tile instanceof TileEntityChest chest)
            for (int i = 0; i < chest.getSizeInventory(); i++) if (chest.getStackInSlot(i) == null) return true;
        return false;
    }

    private boolean gift(EntityItem item) {
        return item.getEntityItem()
            .getItem() == MyrmexItems.resin[jungle() ? 1 : 0];
    }

    private boolean brood(ItemStack stack) {
        return stack.getItem() == MyrmexItems.eggs[jungle() ? 1 : 0];
    }

    EntityItem findGoods() {
        EntityItem found = null;
        double best = 32 * 32;
        boolean free = getHeldItem() == null && held() == null && getAttackTarget() == null && Content.myrmexGathering;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityItem.class, boundingBox.expand(32, 5, 32))) {
            EntityItem item = (EntityItem) o;
            if (!gift(item) && !free || item.isDead) continue;
            double d = getDistanceSqToEntity(item);
            if (d < best && (gift(item) || canEntityBeSeen(item))) {
                found = item;
                best = d;
            }
        }
        return found;
    }

    void collect(EntityItem item) {
        ItemStack stack = item.getEntityItem();
        if (gift(item)) {
            String name = item.func_145800_j();
            EntityPlayer p = name == null ? null : worldObj.getPlayerEntityByName(name);
            if (p != null) {
                hive.adjust(p, 5);
                worldObj.spawnEntityInWorld(new EntityXPOrb(worldObj, p.posX, p.posY, p.posZ, rand.nextInt(3) + 1));
            }
            item.setDead();
            playSound("mob.slime.small", 1, 1);
        } else if (getHeldItem() == null && held() == null) {
            item.setDead();
            if (!brood(stack)) {
                setCurrentItemOrArmor(0, stack.copy());
                return;
            }
            EntityMyrmexEgg egg = new EntityMyrmexEgg(worldObj);
            egg.initialize(stack.getItemDamage(), jungle(), hive, null);
            egg.setLocationAndAngles(posX, posY, posZ, 0, 0);
            if (worldObj.spawnEntityInWorld(egg)) egg.mountEntity(this);
        }
    }

    /** A larva, pupa or egg of the colony lying about outside its nursery. */
    EntityLivingBase stray() {
        if (hive == null || hive.nearest(MyrmexHives.NURSERY, this) == null) return null;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityMyrmex.class, boundingBox.expand(20, 4, 20)))
            if (((EntityMyrmex) o).isChild() && lost((EntityLivingBase) o)) return (EntityLivingBase) o;
        for (Object o : worldObj.getEntitiesWithinAABB(EntityMyrmexEgg.class, boundingBox.expand(20, 4, 20)))
            if (lost((EntityLivingBase) o)) return (EntityLivingBase) o;
        return null;
    }

    boolean lost(EntityLivingBase e) {
        if (!e.isEntityAlive() || e.ridingEntity != null
            || !(e instanceof EntityMyrmexEgg egg ? egg.belongs(hive) : e instanceof EntityMyrmex m && m.hive == hive))
            return false;
        MyrmexHives.Room nursery = hive.nearest(MyrmexHives.NURSERY, e);
        return nursery != null && nursery.distanceSq(e) > 45;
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
        if (state == 76) {
            for (int i = 0; i < 6; i++) worldObj.spawnParticle(
                "happyVillager",
                posX + rand.nextGaussian() * width * .5,
                posY + rand.nextFloat() * height,
                posZ + rand.nextGaussian() * width * .5,
                0,
                .04,
                0);
            return;
        }
        if (state > 40 && state <= 47) {
            move = state - 40;
            frame = 0;
        } else super.handleHealthUpdate(state);
    }

    @Override
    protected void func_145780_a(int x, int y, int z, net.minecraft.block.Block block) {
        playSound(CommonProxy.ID + ":myrmex.walk", .16F * width * (rand.nextFloat() * .6F + .4F), 1);
    }

    /** Without Nimble Spiders it goes up walls as a spider does, when it has somewhere higher to be. */
    @Override
    public boolean isOnLadder() {
        if (climbing != null || caste == null || worldObj.isRemote || flying() || isChild() || !isCollidedHorizontally)
            return super.isOnLadder();
        EntityLivingBase target = getAttackTarget();
        return target != null && target.boundingBox.minY > boundingBox.minY + 1;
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
        if (hidden()) n.setBoolean("Hiding", true);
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
        if (n.getBoolean("Hiding")) hide();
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
        if (targets == null) return;
        if (worldObj.isRemote || move != 0 || isChild()) targets.place(this);
        else targets.follow(this);
    }
}
