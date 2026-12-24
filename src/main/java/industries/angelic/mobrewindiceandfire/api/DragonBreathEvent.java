package industries.angelic.mobrewindiceandfire.api;

import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.eventhandler.Cancelable;

/** Fired on Forge's bus where a dragon's breath lands. Cancel it to stop its damage and what it does to the ground. */
@Cancelable
public class DragonBreathEvent extends net.minecraftforge.event.entity.living.LivingEvent {

    public final double x, y, z;

    public DragonBreathEvent(EntityLivingBase dragon, double x, double y, double z) {
        super(dragon);
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static boolean allows(EntityLivingBase dragon, double x, double y, double z) {
        return !MinecraftForge.EVENT_BUS.post(new DragonBreathEvent(dragon, x, y, z));
    }
}
