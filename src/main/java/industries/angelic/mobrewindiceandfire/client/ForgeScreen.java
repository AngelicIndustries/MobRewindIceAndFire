package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.block.DragonForge;
import industries.angelic.mobrewindiceandfire.block.ForgeContainer;

public final class ForgeScreen extends GuiContainer {

    private final ResourceLocation texture;

    public ForgeScreen(EntityPlayer p, DragonForge.Core core) {
        super(new ForgeContainer(p, core));
        texture = new ResourceLocation(CommonProxy.ID, "textures/gui/dragonforge_" + core.element().name + ".png");
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partial, int x, int y) {
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(texture);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
        drawTexturedModalRect(guiLeft + 12, guiTop + 23, 0, 166, ((ForgeContainer) inventorySlots).pixels(), 38);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int x, int y) {
        String label = I18n.format("container." + CommonProxy.ID + ".dragonforge");
        fontRendererObj.drawString(label, (xSize - fontRendererObj.getStringWidth(label)) / 2, 6, 0x404040);
        fontRendererObj.drawString(I18n.format("container.inventory"), 8, 72, 0x404040);
    }
}
