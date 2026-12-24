package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.Content;

/** A monster that plays the original's animations and can be hit on all its limbs. */
abstract class Fiend extends EntityMob implements HitPart.BoundedOwner, Actor.Host {

    // Built on first use: some of them depend on fields of subclasses.
    private Actor actor;
    private CreatureParts targets;

    Fiend(World world) {
        super(world);
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    public final Actor actor() {
        if (actor == null) actor = Actor.of(this);
        return actor;
    }

    @Override
    public void playLivingSound() {
        super.playLivingSound();
        if (!worldObj.isRemote) actor().offer(Actor.ANIMATION_SPEAK);
    }

    @Override
    protected void damageEntity(DamageSource source, float damage) {
        super.damageEntity(source, damage);
        if (!worldObj.isRemote && isEntityAlive()) actor().offer(Actor.ANIMATION_SPEAK);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleHealthUpdate(byte status) {
        if (!actor().hear(status)) super.handleHealthUpdate(status);
    }

    /** So many picks from a list of item, block or ore name with the least and most of each, as a 1.20 loot table. */
    protected final void roll(int rolls, int looting, Object... list) {
        for (int i = 0; i < rolls; i++) {
            int pick = 3 * rand.nextInt(list.length / 3), least = (Integer) list[pick + 1];
            int count = least + rand.nextInt((Integer) list[pick + 2] - least + 1) + rand.nextInt(looting + 1);
            ItemStack stack = list[pick] instanceof Item item ? new ItemStack(item)
                : list[pick] instanceof Block block ? new ItemStack(block) : ore((String) list[pick]);
            if (count <= 0 || stack == null) continue;
            stack.stackSize = count;
            entityDropItem(stack, 0);
        }
    }

    private static ItemStack ore(String name) {
        for (ItemStack stack : OreDictionary.getOres(name))
            if (stack.getItemDamage() != OreDictionary.WILDCARD_VALUE && Content.available(stack)) return stack.copy();
        return null;
    }

    final CreatureParts targets() {
        if (targets == null) targets = CreatureParts.create(this);
        return targets;
    }

    @Override
    public final AxisAlignedBB partBounds() {
        return targets == null ? null : targets.bounds;
    }

    @Override
    public final EntityDragonPart[] getParts() {
        return targets == null ? null : targets.parts;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        actor().update();
        if (targets() != null) targets.place(this);
    }
}
