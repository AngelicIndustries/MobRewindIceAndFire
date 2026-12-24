package industries.angelic.mobrewindiceandfire.client;

import java.lang.reflect.Field;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.settings.KeyBinding;

import org.lwjgl.input.Keyboard;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;

/** Backs the camera off a ridden dragon. */
public final class RideView {

    private static final float VANILLA = 4;
    private static final float[] ZOOM = { 0, 1.2F, 3, 5 };
    private final Field distance = ReflectionHelper
        .findField(EntityRenderer.class, "thirdPersonDistance", "field_78490_B");
    private final KeyBinding key = new KeyBinding(
        "key.mobrewindiceandfire.view",
        Keyboard.KEY_F10,
        "key.categories.movement");
    private float applied = VANILLA;
    private int zoom = 2, before = -1;

    public RideView() {
        ClientRegistry.registerKeyBinding(key);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityIafDragon dragon = mc.thePlayer != null && mc.thePlayer.ridingEntity instanceof EntityIafDragon d
            && d.owns(mc.thePlayer) ? d : null;
        if (dragon != null && before < 0) {
            zoom = 2;
            before = mc.gameSettings.thirdPersonView;
            if (Config.dragonThirdPerson) mc.gameSettings.thirdPersonView = 1;
        } else if (dragon == null && before >= 0) {
            if (Config.dragonThirdPerson) mc.gameSettings.thirdPersonView = before;
            before = -1;
        }
        while (key.isPressed()) if (dragon != null) zoom = (zoom + 1) % ZOOM.length;
        float want = dragon == null || !Config.dragonCamera ? VANILLA : VANILLA + dragon.renderScale() * ZOOM[zoom];
        if (want == applied) return;
        try {
            distance.setFloat(mc.entityRenderer, want);
            applied = want;
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
