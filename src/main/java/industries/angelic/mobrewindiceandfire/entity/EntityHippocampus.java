package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomSwimmingGoal;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.SpawnRules;

public final class EntityHippocampus extends Mount {

    // The back is 21 model pixels above the feet, well above the 0.95-block hitbox.
    // Leave the saddle clear of the rendered water surface just below the block edge.
    private static final double SURFACE_DEPTH = 22.0 / 16;
    private static final NavProfile WATER = NavProfile.of(Free.swimmer());

    public static final Behavior<EntityHippocampus> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityHippocampus>goalSelector()
                    .add(1, "stay", MountGoals.Stay::new)
                    .add(2, "beached", BeachedGoal::new)
                    .add(3, "court", MountGoals.Court::new)
                    .add(4, "tempt", p -> new MountGoals.Tempt<>(p, WATER, .57))
                    .add(5, "dive", DiveGoal::new)
                    .add(
                        6,
                        "swim",
                        p -> ModernGoals
                            .onlyWhen(EntityHippocampus::isInWater, new RandomSwimmingGoal<>(p, WATER, .48, 20)))
                    .add(7, "crawl", p -> ModernGoals.onlyWhen(h -> !h.isInWater(), new RandomStrollGoal<>(p, NAV, 1)))
                    .add(9, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 6))
                    .add(9, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls(h -> h.rider() != null, .2)))
        .motor(
            SwitchMotor.steering(
                EntityHippocampus::isInWater,
                SteerMotor.of(
                    SteerMotor.Profile.SWIMMER.withTurnRate(14)
                        .drifting())))
        .rotationOwnedByMobWhile(Mount::carried)
        .build();

    public EntityHippocampus(World world) {
        super(world, "hippocampus", 1.95F, .95F, 6);
        experienceValue = 2;
    }

    @Override
    public boolean isCreatureType(net.minecraft.entity.EnumCreatureType type, boolean counting) {
        return type == net.minecraft.entity.EnumCreatureType.waterCreature && (!counting || !isTamed());
    }

    @Override
    public boolean getCanSpawnHere() {
        if (!SpawnRules.builtin(getClass())) return SpawnRules.accepts(this);
        return worldObj.checkNoEntityCollision(boundingBox) && worldObj.getCollidingBoundingBoxes(this, boundingBox)
            .isEmpty()
            && worldObj.isAnyLiquid(boundingBox)
            && waterAt(MathHelper.floor_double(posX), MathHelper.floor_double(posY), MathHelper.floor_double(posZ));
    }

    @Override
    public boolean shouldDismountInWater(Entity rider) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected double seatHeight() {
        return isInWater() ? .6 : .2;
    }

    @Override
    protected float foldingSpeed() {
        return .025F;
    }

    @Override
    public boolean isBreedingItem(ItemStack s) {
        return matches(s, Items.quartz, "prismarine_crystals", "crystalPrismarine");
    }

    @Override
    public EntityAgeable createChild(EntityAgeable other) {
        EntityHippocampus baby = new EntityHippocampus(worldObj);
        baby.setVariant(rand.nextBoolean() ? variant() : ((EntityHippocampus) other).variant());
        return baby;
    }

    @Override
    protected void breed(Mount mate) {
        EntityAgeable baby = createChild(mate);
        baby.setGrowingAge(-24000);
        baby.setPosition(posX, posY, posZ);
        worldObj.spawnEntityInWorld(baby);
    }

    @Override
    public boolean isTamingFood(ItemStack stack) {
        // The generic kelp match covers both metadata variants of biomic:kelp.
        if (stack == null) return false;
        String name = String.valueOf(Item.itemRegistry.getNameForObject(stack.getItem()));
        if (!Content.biomic && name.startsWith("biomic:")
            || !Content.plantMegaPack && name.startsWith("plantmegapack:")) return false;
        if (matches(stack, Items.fish, "kelp", "cropKelp")) return true;
        return switch (name) {
            case "biomic:port_algae" -> stack.getItemDamage() == 3; // Sea Palm
            case "plantmegapack:waterKelpGiantGRN", "plantmegapack:waterKelpGiantYEL", "plantmegapack:oceanTangle" -> true;
            default -> false;
        };
    }

    @Override
    public boolean interact(EntityPlayer p) {
        if (isTamingFood(p.getHeldItem())) {
            if (!worldObj.isRemote && (!isTamed() || getHealth() < getMaxHealth())) {
                consume(p);
                heal(5);
                playSound("random.eat", 1, 1);
                if (!isTamed() && rand.nextInt(3) == 0) tame(p);
            }
            return true;
        }
        return super.interact(p);
    }

    @Override
    protected double limitAscent(double rise) {
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(boundingBox.minY),
            z = MathHelper.floor_double(posZ);
        if (rise <= -.1 || !waterAt(x, y, z)) return rise;
        boolean waterAbove = waterAt(x, y + 1, z);
        if (waterAbove && waterAt(x, y + 2, z)) return rise;
        int surface = waterAbove ? y + 2 : y + 1;

        // Ease up to the waterline, or settle back down from a shallow shelf or an old save.
        double room = surface - SURFACE_DEPTH - boundingBox.minY;
        return Math.min(rise, Math.max(-.1, room * .5));
    }

    @Override
    protected void travel(float side, float forward) {
        EntityPlayer p = rider();
        if (p != null && ticksExisted % 20 == 0)
            p.addPotionEffect(new PotionEffect(Potion.waterBreathing.id, 30, 0, true));
        mend();
        if (!isInWater() && p != null) {
            // It drags itself along, and hops when told to rise.
            rotationYaw = prevRotationYaw = rotationYawHead = renderYawOffset = p.rotationYaw;
            if (climb() > 0 && onGround) jump();
            setAIMoveSpeed(.036F);
            walk(p.moveStrafing * .5F, p.moveForward * (p.moveForward > 0 ? 1 : .25F));
        } else if (!isInWater()) walk(side, forward);
        else if (p != null) steer(p, .43);
        else swim();
    }

    /** Out of the water it can only flop back to it. */
    private static final class BeachedGoal extends MountGoals.MountGoal<EntityHippocampus> {

        private int next, x, z;

        BeachedGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            if (mob.isInWater() || mob.riddenByEntity != null || mob.ticksExisted < next) return false;
            next = mob.ticksExisted + 40 + random().nextInt(20);
            return findWater();
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.isInWater() && mob.riddenByEntity == null && mob.ticksExisted < next + 100;
        }

        private boolean findWater() {
            int a = MathHelper.floor_double(mob.posX), y = MathHelper.floor_double(mob.posY),
                c = MathHelper.floor_double(mob.posZ);
            for (int r = 0; r <= 10; r++)
                for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz += Math.abs(dx) == r ? 1 : 2 * r) {
                    if (!mob.waterAt(a + dx, y - 1, c + dz)) continue;
                    x = a + dx;
                    z = c + dz;
                    return true;
                }
            return false;
        }

        @Override
        public void tick() {
            if (!mob.onGround) return;
            double dx = x + .5 - mob.posX, dz = z + .5 - mob.posZ, push = .23 / Math.max(1, Math.hypot(dx, dz));
            moveControl().launch(push * dx, .2, push * dz);
        }
    }

    /** Swims down from the surface, where only its back would be under. */
    private static final class DiveGoal extends MountGoals.MountGoal<EntityHippocampus> {

        DiveGoal(String path) {
            super(path);
        }

        @Override
        public boolean canUse() {
            int x = MathHelper.floor_double(mob.posX), z = MathHelper.floor_double(mob.posZ);
            return mob.isInWater() && !mob.waterAt(x, MathHelper.floor_double(mob.boundingBox.maxY), z)
                && mob.waterAt(x, MathHelper.floor_double(mob.posY) - 1, z);
        }

        @Override
        public void tick() {
            go(mob.posX, mob.posY - 2, mob.posZ, .14);
        }
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (isChild()) return;
        dropItem(CommonProxy.scales, 1 + rand.nextInt(4) + rand.nextInt(2 * looting + 1));
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.fin, 1);
    }
}
