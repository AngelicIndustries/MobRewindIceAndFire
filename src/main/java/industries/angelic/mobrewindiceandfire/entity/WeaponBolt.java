package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;

import industries.angelic.mobrewindiceandfire.Content;

/** The lightning a weapon calls down. It spares its owner and only lights fires where that is allowed. */
public final class WeaponBolt extends EntityLightningBolt {

    public final Entity owner;

    public WeaponBolt(Entity target, Entity owner) {
        // Vanilla lights fires from the constructor. Below the world there is nothing to light.
        super(target.worldObj, target.posX, -8, target.posZ);
        this.owner = owner;
        setLocationAndAngles(target.posX, target.boundingBox.minY, target.posZ, 0, 0);
    }

    @Override
    public void onUpdate() {
        int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ);
        boolean clear = !(Content.weaponLightningFire && worldObj.getGameRules()
            .getGameRuleBooleanValue("mobGriefing")) && worldObj.isAirBlock(x, y, z);
        super.onUpdate();
        if (clear && worldObj.getBlock(x, y, z) == Blocks.fire) worldObj.setBlockToAir(x, y, z);
    }
}
