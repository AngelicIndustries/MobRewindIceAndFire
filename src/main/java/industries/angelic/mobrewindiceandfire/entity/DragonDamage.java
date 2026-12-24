package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.IChatComponent;

/** Bite and breath, each with three ways to tell of a death. */
final class DragonDamage extends EntityDamageSourceIndirect {

    DragonDamage(String name, Entity dragon, Entity attacker) {
        super(name, dragon, attacker);
    }

    @Override
    public IChatComponent func_151519_b(EntityLivingBase victim) {
        return new ChatComponentTranslation(
            "death.attack." + damageType
                + "."
                + victim.getRNG()
                    .nextInt(3),
            victim.func_145748_c_(),
            getEntity().func_145748_c_());
    }
}
