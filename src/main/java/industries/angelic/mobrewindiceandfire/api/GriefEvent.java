package industries.angelic.mobrewindiceandfire.api;

import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;

import cpw.mods.fml.common.eventhandler.Cancelable;

/** Fired on Forge's bus before one of the mobs breaks or changes a block. Cancel it to keep the block. */
@Cancelable
public class GriefEvent extends LivingEvent {

    public final double x, y, z;

    public GriefEvent(EntityLivingBase griefer, double x, double y, double z) {
        super(griefer);
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static boolean allows(EntityLivingBase griefer, double x, double y, double z) {
        return !MinecraftForge.EVENT_BUS.post(new GriefEvent(griefer, x, y, z));
    }
}
