package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.sound.PlaySoundEvent17;
import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.anextratouch.AnExtraTouch;
import industries.angelic.anextratouch.Config;
import industries.angelic.anextratouch.handlers.client.camera.DecoupledCameraHandler;
import industries.angelic.anextratouch.handlers.client.camera.ScreenShakeManager;
import industries.angelic.anextratouch.varinstances.configcaches.SoundShakeCache;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.Mount;

public final class ExtraTouch {

    private final net.minecraft.client.settings.KeyBinding breath;

    public ExtraTouch(net.minecraft.client.settings.KeyBinding breath) {
        this.breath = breath;
        if (Content.cameraShakes) MinecraftForge.EVENT_BUS.register(this);
        if (Content.mountCamera) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    // AET rotates movement into camera space and handles yaw for steerable mounts.
    // Pass pitch through the normal player look packet only when steering or aiming.
    @SubscribeEvent
    public void aim(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !event.side.isClient()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (event.player != mc.thePlayer || mc.currentScreen != null
            || !(event.player.ridingEntity instanceof Mount mount)
            || !mount.canBeSteered()
            || !DecoupledCameraHandler.isActive()
            || DecoupledCameraHandler.isFreeLooking()) return;
        boolean firing = mount instanceof EntityIafDragon && breath.getIsKeyPressed();
        if (firing) {
            event.player.rotationYaw += MathHelper
                .wrapAngleTo180_float(DecoupledCameraHandler.getCameraYaw(1) - event.player.rotationYaw);
        }
        if (firing || mc.gameSettings.keyBindForward.getIsKeyPressed() || mc.gameSettings.keyBindBack.getIsKeyPressed())
            event.player.rotationPitch = DecoupledCameraHandler.getCameraPitch(1);
    }

    @SubscribeEvent
    public void roar(PlaySoundEvent17 event) {
        if (event.sound == null || event.result == null
            || !Config.cameraOverhaulEnabled
            || !Config.cameraSoundShakesEnabled) return;
        ResourceLocation id = event.sound.getPositionedSoundLocation();
        if (!CommonProxy.ID.equals(id.getResourceDomain())) return;
        String path = id.getResourcePath();
        float trauma, radius, seconds;
        if (path.startsWith("dragon.")) {
            boolean adult = path.contains(".adult_");
            boolean teen = path.contains(".teen_");
            if (path.endsWith("_roar")) {
                trauma = adult ? 1 : .62F;
                radius = adult ? 104 : 64;
                seconds = adult ? 2.8F : 1.8F;
            } else if (path.endsWith("_die")) {
                trauma = adult ? .8F : teen ? .5F : .18F;
                radius = adult ? 88 : teen ? 48 : 16;
                seconds = adult ? 2 : 1;
            } else if (path.endsWith("_hurt")) {
                trauma = adult ? .42F : teen ? .25F : .1F;
                radius = adult ? 56 : teen ? 32 : 12;
                seconds = .65F;
            } else if (path.endsWith("_idle")) {
                trauma = adult ? .32F : teen ? .18F : .07F;
                radius = adult ? 48 : teen ? 24 : 10;
                seconds = 1.1F;
            } else return;
        } else if (path.equals("sea_serpent.roar")) {
            trauma = .7F;
            radius = 56;
            seconds = 2;
        } else if (path.equals("troll.roar")) {
            trauma = .38F;
            radius = 16;
            seconds = 1;
        } else return;
        SoundShakeCache cache = AnExtraTouch.vic == null ? null : AnExtraTouch.vic.soundShakes;
        if (cache != null && (cache.getSoundShake(id.toString()) != null || cache.getSoundShake(path) != null)) return;
        ScreenShakeManager.Slot slot = ScreenShakeManager.createDirect();
        slot.trauma = trauma;
        slot.radius = radius;
        slot.frequency = 1.25F;
        slot.lengthInSeconds = seconds;
        slot.position.set(event.sound.getXPosF(), event.sound.getYPosF(), event.sound.getZPosF());
    }
}
