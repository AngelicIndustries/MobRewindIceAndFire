package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.MountContainer;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.Mount;

public final class MountScreen extends GuiContainer {

    private final ResourceLocation texture;
    private final Mount mount;

    public MountScreen(MountContainer container) {
        super(container);
        mount = container.mount;
        boolean dragon = mount instanceof EntityIafDragon;
        if (dragon) ySize = 214;
        texture = new ResourceLocation(CommonProxy.ID, "textures/gui/" + (dragon ? "dragon" : "hippogryph") + ".png");
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partial, int x, int y) {
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(texture);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
        if (mount instanceof EntityIafDragon dragon) {
            float turn = 180F * x / width;
            int size = (int) (23 / Math.max(.0001F, dragon.renderScale()));
            turned(dragon, guiLeft + 88, guiTop + 55 + (int) (10 * dragon.flightPose(partial)), size, turn);
            sheet(dragon);
            return;
        }
        if (mount.chested()) drawTexturedModalRect(guiLeft + 79, guiTop + 17, 0, ySize, 90, 54);
        GuiInventory.func_147046_a(guiLeft + 51, guiTop + 60, 17, guiLeft + 51 - x, guiTop + 25 - y, mount);
    }

    /** Turned as the mouse moves across the screen, from one side to the other. */
    private static void turned(EntityLivingBase mob, int x, int y, float size, float turn) {
        float body = mob.renderYawOffset, before = mob.prevRenderYawOffset, yaw = mob.rotationYaw,
            head = mob.rotationYawHead, was = mob.prevRotationYawHead, pitch = mob.rotationPitch,
            pitched = mob.prevRotationPitch;
        GL11.glEnable(GL11.GL_COLOR_MATERIAL);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(x, y, 50);
            GL11.glScalef(-size, size, size);
            GL11.glRotatef(180, 0, 0, 1);
            GL11.glRotatef(135, 0, 1, 0);
            RenderHelper.enableStandardItemLighting();
            GL11.glRotatef(-135, 0, 1, 0);
            GL11.glRotatef(turn - 90, 0, 1, 0);
            mob.renderYawOffset = mob.prevRenderYawOffset = mob.rotationYaw = mob.rotationYawHead = mob.prevRotationYawHead = 0;
            mob.rotationPitch = mob.prevRotationPitch = 0;
            GL11.glTranslatef(0, mob.yOffset, 0);
            RenderManager.instance.playerViewY = 180;
            RenderManager.instance.renderEntityWithPosYaw(mob, 0, 0, 0, 0, 1);
        } finally {
            mob.renderYawOffset = body;
            mob.prevRenderYawOffset = before;
            mob.rotationYaw = yaw;
            mob.rotationYawHead = head;
            mob.prevRotationYawHead = was;
            mob.rotationPitch = pitch;
            mob.prevRotationPitch = pitched;
            GL11.glPopMatrix();
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL12.GL_RESCALE_NORMAL);
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        }
    }

    private void sheet(EntityIafDragon d) {
        String key = "gui." + CommonProxy.ID + ".dragon.";
        EntityLivingBase owner = d.getOwner();
        String[] lines = {
            d.hasCustomNameTag() ? I18n.format(key + "name", d.getCustomNameTag()) : I18n.format(key + "unnamed"),
            I18n.format(
                key + "health",
                (int) Math.floor(Math.min(d.getHealth(), d.getMaxHealth())),
                (int) d.getMaxHealth()),
            I18n.format(key + (d.male() ? "male" : "female")), I18n.format(key + "hunger", d.hunger()),
            I18n.format(key + "stage", d.stage(), d.days()),
            owner != null ? I18n.format(key + "owner", owner.getCommandSenderName()) : I18n.format(key + "untamed") };
        for (int i = 0; i < lines.length; i++) fontRendererObj.drawString(
            lines[i],
            guiLeft + (xSize - fontRendererObj.getStringWidth(lines[i])) / 2,
            guiTop + 75 + 9 * i,
            0xFFFFFF);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int x, int y) {
        if (mount instanceof EntityIafDragon) return;
        fontRendererObj.drawString(mount.getCommandSenderName(), 8, 6, 0x404040);
        fontRendererObj.drawString(I18n.format("container.inventory"), 8, ySize - 94, 0x404040);
    }
}
