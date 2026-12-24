package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;

/** Draws a dragon's rider on its back and its prey in its mouth, moving with its bones. Their own pass is skipped. */
public final class RiderLayer {

    private static boolean drawing;

    static void register() {
        MinecraftForge.EVENT_BUS.register(new RiderLayer());
    }

    /** The rider to draw on the dragon, if any. In first person the viewer isn't drawn at all. */
    static EntityPlayer seated(EntityIafDragon dragon) {
        return dragon.riddenByEntity instanceof EntityPlayer rider && dragon.isEntityAlive()
            && !dragon.isInvisible()
            && !firstPerson(rider) ? rider : null;
    }

    private static boolean firstPerson(EntityPlayer p) {
        Minecraft mc = Minecraft.getMinecraft();
        return p == mc.renderViewEntity && mc.gameSettings.thirdPersonView == 0;
    }

    @SubscribeEvent
    public void hide(RenderPlayerEvent.Pre event) {
        // The inventory draws its preview with a partial tick of exactly 1.
        if (!drawing && event.partialRenderTick != 1
            && event.entityPlayer.ridingEntity instanceof EntityIafDragon dragon
            && seated(dragon) == event.entityPlayer) event.setCanceled(true);
    }

    @SubscribeEvent
    @SuppressWarnings("rawtypes")
    public void hidePrey(RenderLivingEvent.Pre event) {
        if (!drawing && event.entity.ridingEntity instanceof EntityIafDragon dragon && bitten(dragon) == event.entity)
            event.setCanceled(true);
    }

    /** The prey to draw in the mouth, if any. */
    private static EntityLivingBase bitten(EntityIafDragon dragon) {
        return dragon.held() instanceof EntityLivingBase prey && dragon.isEntityAlive()
            && !dragon.isInvisible()
            && !(prey instanceof EntityPlayer p && firstPerson(p)) ? prey : null;
    }

    // A name plate turns to the camera from world axes, so the dragon draws it once its own matrix is gone.
    @SubscribeEvent
    @SuppressWarnings("rawtypes")
    public void hideName(RenderLivingEvent.Specials.Pre event) {
        if (drawing) event.setCanceled(true);
    }

    /** Called inside the dragon's model matrix, posed as it was just drawn. */
    static void draw(EntityIafDragon dragon, TabulaPoses model, float partial) {
        EntityLivingBase prey = bitten(dragon), rider = prey == null ? seated(dragon) : prey;
        if (rider == null || drawing) return;
        Render renderer = RenderManager.instance.getEntityRenderObject(rider);
        if (renderer == null) return;
        float scale = dragon.renderScale();
        float yaw = dragon.prevRenderYawOffset
            + MathHelper.wrapAngleTo180_float(dragon.renderYawOffset - dragon.prevRenderYawOffset) * partial;
        GL11.glPushMatrix();
        drawing = true;
        try {
            int shaken = dragon.shaking();
            boolean lifted = shaken == 0 || shaken >= 15;
            if (prey == null || lifted) {
                enter(model, "BodyUpper");
                enter(model, "Neck1");
            }
            if (prey == null) GL11.glTranslatef(0, -.01F * scale, -.035F * scale);
            else if (lifted || dragon.airborne()) {
                enter(model, "Neck2");
                enter(model, "Neck3");
                enter(model, "Head");
                if (dragon.element == EntityIafDragon.Element.LIGHTNING) GL11.glTranslatef(.1F, -.2F, -.1F);
                hang(prey, scale);
            } else GL11.glTranslatef(0, .555F * scale, -.5F * scale);
            GL11.glRotatef(180, 0, 0, 1);
            if (prey != null) yaw = prey.prevRenderYawOffset
                + MathHelper.wrapAngleTo180_float(prey.renderYawOffset - prey.prevRenderYawOffset) * partial;
            GL11.glRotatef(yaw + 180, 0, 1, 0);
            GL11.glScalef(1 / scale, 1 / scale, 1 / scale);
            GL11.glTranslatef(0, -.25F, 0);
            renderer.doRender(rider, 0, rider.yOffset, 0, rider.rotationYaw, partial);
        } finally {
            drawing = false;
            GL11.glPopMatrix();
        }
        // The player's renderer leaves these as it would for the next entity, and the dragon isn't done.
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glColor4f(1, 1, 1, 1);
    }

    /** Upright bodies hang across the jaw, others along it. */
    private static void hang(EntityLivingBase prey, float scale) {
        boolean horse = prey instanceof EntityHorse;
        boolean fourLegs = horse || prey instanceof EntityCow
            || prey instanceof EntityPig
            || prey instanceof EntitySheep;
        float w = prey.width, h = prey.height;
        if (h > w && !fourLegs) {
            GL11.glTranslatef(-.15F * h, .1F * scale - .1F * h, -.1F * scale - .1F * w);
            GL11.glRotatef(90, 0, 0, 1);
            GL11.glRotatef(45, 0, 1, 0);
        } else {
            GL11.glTranslatef((horse ? -.08F : -.15F) * w, .1F * scale - .15F * w, -.1F * scale - .1F * w);
            GL11.glRotatef(-90, 1, 0, 0);
        }
    }

    private static void enter(TabulaPoses model, String bone) {
        ((ModelRenderer) model.getCubes()
            .get(bone)).postRender(1 / 16F);
    }

    static boolean named(Entity rider) {
        Minecraft mc = Minecraft.getMinecraft();
        return Minecraft.isGuiEnabled() && rider != mc.renderViewEntity
            && mc.thePlayer != null
            && !rider.isInvisibleToPlayer(mc.thePlayer);
    }
}
