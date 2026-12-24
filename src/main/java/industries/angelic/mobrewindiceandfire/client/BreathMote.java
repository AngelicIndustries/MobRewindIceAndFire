package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** A flame or snowflake of dragon breath. Drawn from the item atlas, so a whole stream is one batch. */
public final class BreathMote extends EntityFX {

    /** Loads the icons. */
    public static final class Icons {

        private static IIcon flame, small, big;

        @SubscribeEvent
        public void stitch(TextureStitchEvent.Pre event) {
            if (event.map.getTextureType() != 1) return;
            flame = event.map.registerIcon(CommonProxy.ID + ":dragon_flame");
            small = event.map.registerIcon(CommonProxy.ID + ":snowflake_0");
            big = event.map.registerIcon(CommonProxy.ID + ":snowflake_1");
        }
    }

    private final boolean aimed, frost;
    private final double startX, startZ, dx, dy, dz;

    public static void spawn(EntityIafDragon dragon, Element element, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.renderViewEntity == null
            || mc.gameSettings.particleSetting > 0 && mc.theWorld.rand.nextInt(1 + mc.gameSettings.particleSetting) > 0)
            return;
        mc.effectRenderer.addEffect(new BreathMote(mc.theWorld, dragon, element, x, y, z));
    }

    private BreathMote(World w, EntityIafDragon dragon, Element element, double x, double y, double z) {
        super(w, x, y, z, 0, 0, 0);
        aimed = dragon != null;
        frost = element == Element.ICE;
        startX = x;
        startZ = z;
        double spread = 3.5, speed = .015 + rand.nextFloat() * .015;
        dx = aimed ? (dragon.aim(0) + (rand.nextFloat() - rand.nextFloat()) * spread - x) * speed : 0;
        dy = aimed ? (dragon.aim(1) + (rand.nextFloat() - rand.nextFloat()) * spread - y) * speed : 0;
        dz = aimed ? (dragon.aim(2) + (rand.nextFloat() - rand.nextFloat()) * spread - z) * speed : 0;
        particleMaxAge = aimed || frost ? 30 : 10;
        particleRed = particleGreen = particleBlue = 1;
        setParticleIcon(frost ? rand.nextBoolean() ? Icons.big : Icons.small : Icons.flame);
    }

    @Override
    public int getFXLayer() {
        return 2;
    }

    @Override
    public int getBrightnessForRender(float partial) {
        return frost ? super.getBrightnessForRender(partial) : 0xf000f0;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (aimed) {
            motionX += dx;
            motionY += dy;
            motionZ += dz;
        } else {
            motionX += (startX - posX) * -.01 * rand.nextFloat();
            motionZ += (startZ - posZ) * -.01 * rand.nextFloat();
            motionY += .015 * rand.nextFloat();
        }
    }
}
