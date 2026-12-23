package industries.angelic.mobrewindiceandfire.entity;

import java.util.EnumSet;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.PanicGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.mobrewindiceandfire.client.CreatureLights;

public final class EntityDreadHorse extends EntityHorse implements HitPart.BoundedOwner {

    private static final NavProfile NAV = NavProfile.MODERN_WALKER;

    /** Any horse a dread knight has taken. */
    public static final Behavior<EntityHorse> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityHorse>goalSelector()
                    .add(0, "charge", ChargeGoal::new)
                    .add(1, "float", p -> new FloatGoal<>(p, NAV))
                    .add(2, "panic", p -> new PanicGoal<>(p, NAV, 1.2))
                    .add(6, "wander", p -> new RandomStrollGoal<>(p, NAV, .7))
                    .add(7, "watch", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 6))
                    .add(8, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls()))
        .walk(WalkProfile.NATURAL)
        .build();

    /** Has a horse answer to the knight on its back. */
    static void harness(EntityHorse horse) {
        Brain<?> brain = Hosts.brainOf(horse);
        if (brain == null || brain.behavior() != BEHAVIOR) Hosts.drive(horse, BEHAVIOR);
    }

    private static final class ChargeGoal extends ModernGoal<EntityHorse> {

        ChargeGoal(String path) {
            super(path, NAV);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return mob.riddenByEntity instanceof EntityDread.Knight;
        }

        @Override
        public void stop() {
            navigation().stop();
        }

        @Override
        public void tick() {
            if (!(mob.riddenByEntity instanceof EntityDread.Knight knight)) return;
            EntityLivingBase enemy = knight.getAttackTarget();
            if (enemy == null || !enemy.isEntityAlive() || knight.reaches(enemy)) navigation().stop();
            else {
                lookControl().setLookAt(enemy, 35, 30);
                navigation().moveTo(enemy, 1.3);
            }
        }
    }

    public EntityDreadHorse(World w) {
        super(w);
        targets = CreatureParts.create(this);
        setHorseType(4);
        setGrowingAge(0);
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(25);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(.3);
        setHealth(25);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setHorseType(4);
    }

    @Override
    public boolean isTame() {
        return riddenByEntity instanceof EntityDread.Knight || super.isTame();
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData group) {
        return group;
    }

    @Override
    public boolean interact(EntityPlayer player) {
        return false;
    }

    @Override
    public int getTotalArmorValue() {
        return 4;
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float damage) {
        return !EntityDread.allied(src.getEntity()) && super.attackEntityFrom(src, damage);
    }

    @Override
    public void onLivingUpdate() {
        if (!worldObj.isRemote) {
            if (worldObj.difficultySetting == EnumDifficulty.PEACEFUL) {
                setDead();
                return;
            }
        }
        super.onLivingUpdate();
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
        if (targets != null) targets.place(this);
    }
}
