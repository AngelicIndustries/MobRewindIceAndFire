package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.MeleeAttackGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.CreatureConfig;
import industries.angelic.mobrewindiceandfire.SpawnRules;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityTroll extends Fiend {

    public static final String[] TYPES = { "forest", "frost", "mountain" };
    public static final String[] WEAPONS = { "axe", "column", "column_forest", "column_frost", "hammer", "trunk",
        "trunk_frost" };
    /** By day it keeps out of the sun, which turns it to stone. */
    private static final NavProfile NAV = NavProfile.MODERN_WALKER.whenever(
        (EntityTroll troll) -> CreatureConfig.stone && troll.worldObj.isDaytime(),
        NavProfile.MODERN_WALKER.avoidingSun(true));

    public static final Behavior<EntityTroll> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityTroll>targetSelector()
                    .add(1, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, false))
                    .add(
                        2,
                        "villagers",
                        p -> new TargetGoals.NearestAttackable<>(p, NAV, EntityVillager.class, 15, false, e -> true))
                    .add(
                        2,
                        "players",
                        p -> new TargetGoals.NearestAttackable<>(p, NAV, EntityPlayer.class, 10, false, e -> true))
                    .build(),
                ModernGoals.<EntityTroll>goalSelector()
                    .add(1, "float", p -> new FloatGoal<>(p, NAV))
                    .add(2, "slam", SlamGoal::new)
                    .add(3, "attack", p -> new MeleeAttackGoal<>(p, NAV, 1, true))
                    .add(4, "wander", p -> new RandomStrollGoal<>(p, NAV, .8))
                    .add(5, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 8, 1))
                    .add(5, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls()))
        .walk(WalkProfile.NATURAL)
        .build();

    private static final int[][] CHOICES = { { 5, 2, 0, 4 }, { 3, 6, 0, 4 }, { 1, 0, 4 } };
    private EntityLivingBase striking;
    private boolean slam;

    public EntityTroll(World w) {
        super(w);
        setSize(1.2F, 3.5F);
        stepHeight = 1;
        experienceValue = 15;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(Config.trollHealth);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.35);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(Config.trollAttack);
        getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(1);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, (byte) 0);
        dataWatcher.addObject(21, (byte) 5);
    }

    @Override
    public int getTotalArmorValue() {
        return 9;
    }

    public int variant() {
        return dataWatcher.getWatchableObjectByte(20);
    }

    public int weapon() {
        return dataWatcher.getWatchableObjectByte(21);
    }

    @Override
    public boolean getCanSpawnHere() {
        if (!SpawnRules.builtin(getClass())) return SpawnRules.accepts(this);
        return posY < worldObj.getHeightValue(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)) - 10
            && super.getCanSpawnHere();
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData data) {
        BiomeGenBase biome = worldObj
            .getBiomeGenForCoords(MathHelper.floor_double(posX), MathHelper.floor_double(posZ));
        int[] types = new int[3];
        int found = 0;
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.FOREST)) types[found++] = 0;
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SNOWY)) types[found++] = 1;
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.MOUNTAIN)) types[found++] = 2;
        int v = found == 0 ? rand.nextInt(3) : types[rand.nextInt(found)];
        int[] choices = CHOICES[v];
        dataWatcher.updateObject(20, (byte) v);
        dataWatcher.updateObject(21, (byte) choices[rand.nextInt(choices.length)]);
        return super.onSpawnWithEgg(data);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float damage) {
        if (source.getSourceOfDamage() instanceof EntityArrow || "arrow".equals(source.getDamageType())) return false;
        return super.attackEntityFrom(source, damage);
    }

    /** Breaks what is in front of it. */
    private boolean maySmash() {
        return Config.trollsSmash && worldObj.getGameRules()
            .getGameRuleBooleanValue("mobGriefing");
    }

    private void smash() {
        slam = false;
        double yaw = Math.toRadians(renderYawOffset + 90);
        double x = posX + 1.9 * Math.cos(yaw), y = posY + getEyeHeight() * .5, z = posZ + 1.9 * Math.sin(yaw);
        if (industries.angelic.mobrewindiceandfire.api.GriefEvent.allows(this, x, y, z))
            worldObj.newExplosion(this, x, y, z, 1 + rand.nextFloat(), false, true);
    }

    /** Close to a target it has no way to, it brings its weapon down on whatever is between them. */
    private static final class SlamGoal extends ModernGoal<EntityTroll> {

        SlamGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            EntityLivingBase target = mob.getAttackTarget();
            if (target == null || mob.busy() || !mob.maySmash()) return false;
            double d = mob.getDistanceSqToEntity(target), dx = mob.posX - mob.prevPosX, dz = mob.posZ - mob.prevPosZ;
            // The attack goal keeps asking for paths, so standing still is what tells that none gets there.
            return d > 3 && d < 30
                && dx * dx + dz * dz < .0004
                && (d > 7 || !mob.canEntityBeSeen(target))
                && random().nextInt(8) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.slam;
        }

        @Override
        public void start() {
            mob.slam = true;
            mob.actor()
                .play(Actor.ANIMATION_STRIKE_VERTICAL);
        }

        @Override
        public void tick() {
            EntityLivingBase target = mob.getAttackTarget();
            if (target != null) lookControl().setLookAt(target, 30, 30);
        }
    }

    private boolean busy() {
        Clip clip = actor().getAnimation();
        return clip == Actor.ANIMATION_STRIKE_VERTICAL || clip == Actor.ANIMATION_STRIKE_HORIZONTAL;
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        if (busy() || !(target instanceof EntityLivingBase living)) return false;
        striking = living;
        // A wall in between takes the blow.
        slam = maySmash() && !canEntityBeSeen(target);
        actor().play(slam || rand.nextBoolean() ? Actor.ANIMATION_STRIKE_VERTICAL : Actor.ANIMATION_STRIKE_HORIZONTAL);
        return true;
    }

    @Override
    public void act(Clip clip, int tick) {
        if (clip == Actor.ANIMATION_ROAR && tick == 5 && !worldObj.isRemote) playSound(sound("roar"), 1, 1);
        boolean sweep = clip == Actor.ANIMATION_STRIKE_HORIZONTAL;
        if (tick != 10 || !sweep && clip != Actor.ANIMATION_STRIKE_VERTICAL) return;
        if (worldObj.isRemote) {
            if (!sweep) dust();
            return;
        }
        playSound("random.explode", .55F, .75F);
        if (slam) smash();
        if (striking != null && striking.isEntityAlive()
            && getDistanceSqToEntity(striking) < 5
            && canEntityBeSeen(striking)
            && super.attackEntityAsMob(striking)
            && sweep) {
            double angle = Math.atan2(striking.posZ - posZ, striking.posX - posX);
            striking.addVelocity(.9 * Math.cos(angle), .35, .9 * Math.sin(angle));
        }
        striking = null;
    }

    private void dust() {
        double yaw = Math.toRadians(renderYawOffset + 90), x = posX + 1.9 * Math.cos(yaw),
            z = posZ + 1.9 * Math.sin(yaw), y = boundingBox.minY + .2;
        int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y - 1), bz = MathHelper.floor_double(z);
        net.minecraft.block.Block ground = worldObj.getBlock(bx, by, bz);
        if (!ground.getMaterial()
            .isSolid()) return;
        String name = "blockcrack_" + net.minecraft.block.Block.getIdFromBlock(ground)
            + "_"
            + worldObj.getBlockMetadata(bx, by, bz);
        for (int i = 0; i < 20; i++) worldObj.spawnParticle(
            name,
            x + rand.nextFloat() - .5,
            y + rand.nextFloat() - .5,
            z + rand.nextFloat() - .5,
            rand.nextGaussian() * .07,
            rand.nextGaussian() * .07,
            rand.nextGaussian() * .07);
    }

    @Override
    public void onLivingUpdate() {
        if (!worldObj.isRemote && isEntityAlive()) {
            if (CreatureConfig.stone && worldObj.isDaytime()
                && worldObj.canBlockSeeTheSky(
                    MathHelper.floor_double(posX),
                    MathHelper.floor_double(posY),
                    MathHelper.floor_double(posZ))) {
                EntityTrollStatue stone = new EntityTrollStatue(worldObj);
                stone.setLocationAndAngles(posX, posY, posZ, renderYawOffset, 0);
                stone.setVariant(variant());
                if (hasCustomNameTag()) stone.setCustomNameTag(getCustomNameTag());
                if (worldObj.spawnEntityInWorld(stone)) {
                    playSound(CommonProxy.ID + ":turn_stone", 1, 1);
                    setDead();
                    return;
                }
            }
            if (ticksExisted % 30 == 0 && getHealth() < getMaxHealth()) heal(1);
            if (getAttackTarget() != null && rand.nextInt(100) == 0) actor().offer(Actor.ANIMATION_ROAR);
        }
        super.onLivingUpdate();
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        Item hide = CommonProxy.trollLeather[variant()];
        switch (variant()) {
            case 0 -> roll(
                3,
                looting,
                hide,
                1,
                4,
                CommonProxy.trollTusk,
                -1,
                2,
                Blocks.brown_mushroom,
                1,
                2,
                Blocks.red_mushroom,
                1,
                2);
            case 1 -> roll(
                2,
                looting,
                hide,
                1,
                4,
                CommonProxy.trollTusk,
                -1,
                2,
                Items.snowball,
                1,
                8,
                "gemSapphire",
                -5,
                1);
            default -> roll(2, looting, hide, 1, 4, CommonProxy.trollTusk, -1, 2, Items.emerald, -5, 1);
        }
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.trollSkull, 1);
        if (!Content.equipment || !Config.trollWeapons) return;
        if (rand.nextInt(3) == 0)
            entityDropItem(new ItemStack(CommonProxy.trollWeapons[weapon()], 1, rand.nextInt(250)), .5F);
        else {
            if (weapon() >= 5)
                entityDropItem(new ItemStack(Blocks.log, 2 + rand.nextInt(3), weapon() == 6 ? 1 : 0), .5F);
            else if (weapon() == 0 || weapon() == 4) {
                dropItem(weapon() == 0 ? Items.stick : Items.bone, 1 + rand.nextInt(2));
                dropItem(Item.getItemFromBlock(Blocks.cobblestone), 1 + rand.nextInt(2));
            } else dropItem(Item.getItemFromBlock(Blocks.stonebrick), 2 + rand.nextInt(3));
            if (weapon() == 6 || weapon() == 3) dropItem(Items.snowball, 1 + rand.nextInt(4));
        }
    }

    private String sound(String key) {
        return CommonProxy.ID + ":troll." + key;
    }

    @Override
    protected String getLivingSound() {
        return sound("idle");
    }

    @Override
    protected String getHurtSound() {
        return sound("hurt");
    }

    @Override
    protected String getDeathSound() {
        return sound("die");
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("Variant", variant());
        n.setInteger("Weapon", weapon());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        dataWatcher.updateObject(20, (byte) MathHelper.clamp_int(n.getInteger("Variant"), 0, TYPES.length - 1));
        dataWatcher.updateObject(21, (byte) MathHelper.clamp_int(n.getInteger("Weapon"), 0, WEAPONS.length - 1));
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
