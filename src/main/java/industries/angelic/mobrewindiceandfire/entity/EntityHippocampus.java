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

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;

public final class EntityHippocampus extends Mount {

    // The back is 21 model pixels above the feet, well above the 0.95-block hitbox.
    // Leave the saddle clear of the rendered water surface just below the block edge.
    private static final double SURFACE_DEPTH = 22.0 / 16;

    public EntityHippocampus(World world) {
        super(world, "hippocampus", 1.95F, .95F, 6);
    }

    @Override
    public boolean isCreatureType(net.minecraft.entity.EnumCreatureType type, boolean counting) {
        return type == net.minecraft.entity.EnumCreatureType.waterCreature && (!counting || !isTamed());
    }

    @Override
    protected boolean canDespawn() {
        return !isTamed() && !getLeashed();
    }

    @Override
    public boolean getCanSpawnHere() {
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
        if (!isInWater()) {
            if (!isSitting() && ticksExisted % 20 == 0) {
                int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY),
                    z = MathHelper.floor_double(posZ);
                search: for (int r = 0; r <= 6; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == r && waterAt(x + dx, y - 1, z + dz)) {
                        double length = Math.max(1, Math.sqrt(dx * dx + dz * dz));
                        motionX = .23 * dx / length;
                        motionZ = .23 * dz / length;
                        if (onGround) motionY = .2;
                        break search;
                    }
                }
            }
            walk(0, 0);
            return;
        }
        if (p != null) {
            steer(p, .43);
            return;
        }
        if (isSitting()) {
            glide(0, 0, 0, .65);
            return;
        }
        if (courting()) return;
        EntityPlayer near = worldObj.getClosestPlayerToEntity(this, 10);
        if (near != null && (isTamingFood(near.getHeldItem()) || isBreedingItem(near.getHeldItem()))
            && canEntityBeSeen(near)) {
            if (getDistanceSqToEntity(near) > 4) seek(near.posX, near.boundingBox.minY, near.posZ, .17);
            else glide(0, 0, 0, .3);
            return;
        }
        if (!waterAt(
            MathHelper.floor_double(posX),
            MathHelper.floor_double(boundingBox.maxY),
            MathHelper.floor_double(posZ))
            && waterAt(
                MathHelper.floor_double(posX),
                MathHelper.floor_double(posY) - 1,
                MathHelper.floor_double(posZ))) {
            glide(0, -.14, 0, .4);
            goalTime = 0;
            return;
        }
        wander(.145, true);
    }

    @Override
    protected void dropFewItems(boolean player, int looting) {
        if (isChild()) return;
        dropItem(CommonProxy.scales, 1 + rand.nextInt(4) + rand.nextInt(2 * looting + 1));
        if (player && rand.nextFloat() < .025F + .01F * looting) dropItem(CommonProxy.fin, 1);
    }
}
