package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.MeleeAttackGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.MobRewindIceAndFire;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityHydra extends EntityMob implements HitPart.Owner {

    private static final NavProfile NAV = NavProfile.MODERN_WALKER;

    public static final Behavior<EntityHydra> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityHydra>targetSelector()
                    .add(1, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, false))
                    .add(
                        2,
                        "prey",
                        p -> new TargetGoals.NearestAttackable<>(
                            p,
                            NAV,
                            EntityLivingBase.class,
                            10,
                            true,
                            e -> !(e instanceof IMob)))
                    .build(),
                ModernGoals.<EntityHydra>goalSelector()
                    .add(1, "float", p -> new FloatGoal<>(p, NAV))
                    .add(2, "attack", p -> new MeleeAttackGoal<>(p, NAV, 1, true))
                    .add(3, "home", p -> new HomeGoal<>(p, NAV))
                    .add(4, "wander", p -> new RandomStrollGoal<>(p, NAV, .8))
                    .build(),
                ModernGoals.controls()))
        .walk(WalkProfile.NATURAL)
        // Its necks turn it only as far as the walls let them.
        .rotationOwnedByMob()
        .build();

    public static final int MAX_HEADS = 9;
    // Forge assigns the part IDs once at spawn. Keep all slots allocated across head changes.
    private final Part[] parts = new Part[3 * MAX_HEADS + 5];
    private final float[] wounds = new float[MAX_HEADS];
    private final int[] action = new int[MAX_HEADS];
    private final int[] speech = new int[MAX_HEADS];
    private int biteDelay, spitDelay, regrowth;
    private boolean single;

    public EntityHydra(World w) {
        super(w);
        setSize(2.8F, 1.39F);
        stepHeight = 1;
        experienceValue = 30;
        ignoreFrustumCheck = true;
        for (int i = 0; i < parts.length; i++) parts[i] = new Part(this, i);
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
        return 1;
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        return false;
    }

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        return effect.getPotionID() != Potion.poison.id && super.isPotionApplicable(effect);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(industries.angelic.mobrewindiceandfire.Config.hydraHealth);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.3);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(3);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
        dataWatcher.addObject(21, (byte) 3);
        dataWatcher.addObject(22, (byte) -1);
        dataWatcher.addObject(23, 0);
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData group) {
        dataWatcher.updateObject(20, (byte) rand.nextInt(3));
        return group;
    }

    public int variant() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    public int heads() {
        return dataWatcher.getWatchableObjectByte(21);
    }

    public int stump() {
        return dataWatcher.getWatchableObjectByte(22);
    }

    public boolean spitting(int i) {
        return (dataWatcher.getWatchableObjectInt(23) & (1 << i)) != 0;
    }

    public float bite(int i, float partial) {
        return action[i] > 0 ? Math.max(0, 1 - Math.abs(action[i] - partial - 5) / 5) : 0;
    }

    /** How far a call opens a head's jaw. */
    public float speech(int i, float partial) {
        return speech[i] == 0 ? 0 : MathHelper.sin((speech[i] - partial) * .1F * (float) Math.PI);
    }

    private void speak() {
        if (!worldObj.isRemote) worldObj.setEntityState(this, (byte) (50 + rand.nextInt(heads())));
    }

    @Override
    public void playLivingSound() {
        super.playLivingSound();
        speak();
    }

    @Override
    public int getTalkInterval() {
        return 100 / heads();
    }

    public float offset(int i) {
        return i - (heads() - 1) * .5F;
    }

    public float spread(int i) {
        return -offset(i) * (heads() == 2 ? 20 : heads() == 3 ? 10 : heads() < 6 ? 15 : 12.5F);
    }

    private static final class Part extends HitPart {

        final int index;

        Part(EntityHydra h, int i) {
            super(h, (i < 9 ? "head" : i < 27 ? "neck" : "tail") + i);
            index = i;
        }
    }

    @Override
    public EntityDragonPart[] getParts() {
        return parts;
    }

    @Override
    public boolean attackEntityFromPart(EntityDragonPart part, DamageSource source, float amount) {
        if (!(part instanceof Part p) || !p.active || p.entityDragonObj != this) return false;
        return hit(source, amount, p.index < 27 ? p.index % MAX_HEADS : -1);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return hit(source, amount, -1);
    }

    private boolean hit(DamageSource src, float damage, int index) {
        if (worldObj.isRemote || !isEntityAlive() || src.getEntity() == this || isEntityInvulnerable()) return false;
        boolean protectedHealth = heads() > 1 && getHealth() <= damage + 5 && !src.canHarmInCreative();
        if (!protectedHealth && !super.attackEntityFrom(src, damage)) return false;
        speak();
        if (index >= 0 && stump() == -1 && damage > 0) {
            wounds[index] += damage;
            if (wounds[index] > Math.max(5, getMaxHealth() * .08F)) {
                wounds[index] = 0;
                dataWatcher.updateObject(22, (byte) index);
                action[index] = 0;
                regrowth = 0;
                playSound("mob.slime.attack", 1, .65F);
            }
        }
        return !protectedHealth || index >= 0;
    }

    private void recover() {
        if (CreatureConfig.regrowth && heads() == 1 && !isBurning()) {
            dataWatcher.updateObject(21, (byte) 2);
            dataWatcher.updateObject(22, (byte) 1);
            single = true;
            regrowth = 0;
        }
        if (stump() != -1 && ++regrowth >= 100) {
            int count = heads();
            if (isBurning() || !CreatureConfig.regrowth) {
                int removed = stump();
                wounds[removed] = wounds[count - 1];
                wounds[count - 1] = 0;
                action[count - 1] = 0;
                count--;
            } else {
                if (!single && count < MAX_HEADS) count++;
                playSound(CommonProxy.ID + ":hydra.regen_head", 1, 1);
            }
            dataWatcher.updateObject(22, (byte) -1);
            dataWatcher.updateObject(21, (byte) count);
            single = false;
            regrowth = 0;
        }
        if (isBurning()) removePotionEffect(Potion.regeneration.id);
        else if (heads() > 1 && getHealth() < getMaxHealth() && ticksExisted % 30 == 0)
            addPotionEffect(new PotionEffect(Potion.regeneration.id, 30, heads() - (stump() == -1 ? 1 : 2)));
    }

    private final TerrainClearance clearance = new TerrainClearance(parts, parts.length);

    @Override
    public void moveEntity(double dx, double dy, double dz) {
        TerrainClearance.move(this, clearance, dx, dy, dz, super::moveEntity);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        clearance.turn(this);
        placeParts();
        clearance.remember(this);
    }

    private void placeParts() {
        double yaw = Math.toRadians(renderYawOffset), sin = Math.sin(yaw), cos = Math.cos(yaw);
        for (int i = 0; i < MAX_HEADS; i++) {
            if (i >= heads() || i == stump()) {
                parts[i].active = parts[i + 9].active = parts[i + 18].active = false;
                continue;
            }
            double side = offset(i) * .15, a = yaw + Math.toRadians(spread(i));
            double x = posX + side * cos - 1.06 * sin, z = posZ + side * sin + 1.06 * cos;
            double dx = -Math.sin(a), dz = Math.cos(a), strike = bite(i, 0);
            // Cover the jaws, upper neck and base separately. All three wound the same head.
            double reach = 2.7 + .4 * strike;
            parts[i].bounds(x + reach * dx, posY + 2.18 - .45 * strike, z + reach * dz, .8, .65, .8);
            parts[i + 9].bounds(x + .75 * dx, posY + 1.04, z + .75 * dz, .66, .72, .66);
            parts[i + 18].bounds(x + 1.68 * dx, posY + 1.75 - .25 * strike, z + 1.68 * dz, .6, .7, .6);
        }
        double x = posX + .74 * sin, z = posZ - .74 * cos;
        for (int i = 0; i < 5; i++) {
            int n = i + 1;
            yaw -= MathHelper.sin(ticksExisted * .075F - n * .75F) * .048F
                + MathHelper.sin(limbSwing * .6F - n * .7F) * limbSwingAmount * .2F;
            double dx = Math.sin(yaw) * .86, dz = -Math.cos(yaw) * .86;
            parts[27 + i].bounds(x + dx * .5, posY + .32, z + dz * .5, .54, .42, .54);
            x += dx;
            z += dz;
        }
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!worldObj.isRemote) recover();
        if (worldObj.isRemote) {
            for (int i = 0; i < heads(); i++) {
                if (action[i] > 0) action[i]--;
                if (speech[i] > 0) speech[i]--;
            }
            if (stump() != -1) bleed(stump());
            return;
        }
        EntityLivingBase victim = getAttackTarget();
        boolean sees = victim != null && victim.isEntityAlive() && canEntityBeSeen(victim);
        if (biteDelay > 0) biteDelay--;
        if (spitDelay > 0) spitDelay--;
        int mask = 0;
        for (int i = 0; i < heads(); i++) {
            if (i == stump()) continue;
            if (action[i] > 0) {
                if (--action[i] == 5 && sees && getDistanceSqToEntity(victim) < 36) {
                    victim.attackEntityFrom(
                        DamageSource.causeMobDamage(this),
                        (float) getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue());
                    victim.addPotionEffect(new PotionEffect(Potion.poison.id, 100, 3));
                    victim.knockBack(this, .25F, posX - victim.posX, posZ - victim.posZ);
                }
            } else if (action[i] < 0) {
                if (!sees) {
                    action[i] = 0;
                    continue;
                }
                if (ticksExisted % 7 == 0) {
                    worldObj.spawnEntityInWorld(new EntityHydraBreath(this, parts[i], victim));
                    if (rand.nextInt(5) == 0) playSound(CommonProxy.ID + ":hydra.spit", 1, 1);
                }
                if (++action[i] < 0) mask |= 1 << i;
            }
        }
        if (sees) {
            int i = rand.nextInt(heads());
            if (i != stump() && action[i] == 0) {
                if (getDistanceSqToEntity(victim) < 36) {
                    if (biteDelay == 0) {
                        action[i] = 10;
                        biteDelay = 3;
                        worldObj.setEntityState(this, (byte) (40 + i));
                    }
                } else if (spitDelay == 0 && rand.nextBoolean()) {
                    action[i] = -60;
                    mask |= 1 << i;
                    spitDelay = 15;
                }
            }
        }
        dataWatcher.updateObject(23, mask);
    }

    private void bleed(int i) {
        double yaw = Math.toRadians(renderYawOffset), a = yaw + Math.toRadians(spread(i)), side = offset(i) * .15;
        double x = posX + side * Math.cos(yaw) - 1.06 * Math.sin(yaw) - .75 * Math.sin(a);
        double z = posZ + side * Math.sin(yaw) + 1.06 * Math.cos(yaw) + .75 * Math.cos(a);
        for (int k = 0; k < 5; k++) MobRewindIceAndFire.proxy.effect(
            CommonProxy.Effect.BLOOD,
            this,
            x + (rand.nextFloat() - .5) * .66,
            posY + 1.1,
            z + (rand.nextFloat() - .5) * .66);
    }

    @Override
    public void handleHealthUpdate(byte status) {
        if (status >= 40 && status < 49) action[status - 40] = 10;
        else if (status >= 50 && status < 59) speech[status - 50] = 10;
        else super.handleHealthUpdate(status);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Variant", variant());
        n.setInteger("HeadCount", heads());
        n.setInteger("SeveredHead", stump());
        n.setInteger("Regrowth", regrowth);
        n.setBoolean("SingleRegrowth", single);
        for (int i = 0; i < heads(); i++) n.setFloat("HeadDamage" + i, wounds[i]);
        if (hasHome()) {
            ChunkCoordinates home = getHomePosition();
            n.setIntArray("Lair", new int[] { home.posX, home.posY, home.posZ });
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(n.getInteger("Variant"), 0, 2));
        if (n.hasKey("HeadCount"))
            dataWatcher.updateObject(21, (byte) MathHelper.clamp_int(n.getInteger("HeadCount"), 1, 9));
        int severed = n.hasKey("SeveredHead") ? n.getInteger("SeveredHead") : -1;
        dataWatcher.updateObject(22, (byte) (heads() > 1 && severed >= 0 && severed < heads() ? severed : -1));
        regrowth = MathHelper.clamp_int(n.getInteger("Regrowth"), 0, 99);
        single = stump() != -1 && n.getBoolean("SingleRegrowth");
        for (int i = 0; i < heads(); i++) wounds[i] = n.getFloat("HeadDamage" + i);
        int[] home = n.getIntArray("Lair");
        if (home.length == 3) setHomeArea(home[0], home[1], home[2], 15);
    }

    @Override
    protected String getLivingSound() {
        return CommonProxy.ID + ":hydra.idle";
    }

    @Override
    protected String getHurtSound() {
        return CommonProxy.ID + ":hydra.hurt";
    }

    @Override
    protected String getDeathSound() {
        return CommonProxy.ID + ":hydra.die";
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        for (int i = 0; i < 3; i++) {
            boolean fang = rand.nextBoolean();
            int count = rand.nextInt(fang ? 6 : 5) + rand.nextInt((fang ? 3 : 1) * looting + 1);
            if (count > 0) dropItem(fang ? CommonProxy.hydraFang : Items.rotten_flesh, count);
        }
        if (player && rand.nextFloat() < .1F * (1 + looting)) dropItem(CommonProxy.hydraHeart, 1);
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.hydraSkull, 1);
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
}
