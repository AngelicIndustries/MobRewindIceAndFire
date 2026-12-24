package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.block.Block;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.DragonItems;
import industries.angelic.mobrewindiceandfire.MyrmexItems;
import industries.angelic.mobrewindiceandfire.block.Podium;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** A podium and what stands on it. */
public final class PodiumRenderer extends TileEntitySpecialRenderer implements ISimpleBlockRenderingHandler {

    /** Width and height range of each step, in pixels. The last two reach into the block above. */
    private static final float[][] STEPS = { { 12, 0, 3 }, { 8, 3, 9 }, { 7, 9, 15 }, { 8, 15, 16 }, { 8, 16, 20 },
        { 11, 20, 23 } };
    private final CitadelRig egg = new CitadelRig("DragonEgg", 4);
    private EntityItem exhibit;

    public static void register() {
        Podium.renderId = RenderingRegistry.getNextAvailableRenderId();
        PodiumRenderer renderer = new PodiumRenderer();
        RenderingRegistry.registerBlockHandler(renderer);
        ClientRegistry.bindTileEntitySpecialRenderer(Podium.Stand.class, renderer);
    }

    private static void bounds(RenderBlocks r, float[] step, int down) {
        float side = (16 - step[0]) / 32;
        r.setRenderBounds(side, step[1] / 16 - down, side, 1 - side, step[2] / 16 - down, 1 - side);
    }

    @Override
    public boolean renderWorldBlock(IBlockAccess w, int x, int y, int z, Block block, int model, RenderBlocks r) {
        for (float[] step : STEPS) {
            int up = step[1] >= 16 ? 1 : 0;
            bounds(r, step, up);
            r.renderStandardBlock(block, x, y + up, z);
        }
        return true;
    }

    @Override
    public void renderInventoryBlock(Block block, int meta, int model, RenderBlocks r) {
        Tessellator t = Tessellator.instance;
        GL11.glPushMatrix();
        GL11.glScalef(.75F, .75F, .75F);
        GL11.glTranslatef(-.5F, -.72F, -.5F);
        for (float[] step : STEPS) {
            int up = step[1] >= 16 ? 1 : 0;
            bounds(r, step, up);
            GL11.glPushMatrix();
            GL11.glTranslatef(0, up, 0);
            for (int side = 0; side < 6; side++) {
                t.startDrawingQuads();
                t.setNormal(
                    side == 4 ? -1 : side == 5 ? 1 : 0,
                    side == 0 ? -1 : side == 1 ? 1 : 0,
                    side == 2 ? -1 : side == 3 ? 1 : 0);
                switch (side) {
                    case 0 -> r.renderFaceYNeg(block, 0, 0, 0, block.getIcon(0, 0));
                    case 1 -> r.renderFaceYPos(block, 0, 0, 0, block.getIcon(1, 0));
                    case 2 -> r.renderFaceZNeg(block, 0, 0, 0, block.getIcon(2, 0));
                    case 3 -> r.renderFaceZPos(block, 0, 0, 0, block.getIcon(3, 0));
                    case 4 -> r.renderFaceXNeg(block, 0, 0, 0, block.getIcon(4, 0));
                    default -> r.renderFaceXPos(block, 0, 0, 0, block.getIcon(5, 0));
                }
                t.draw();
            }
            GL11.glPopMatrix();
        }
        GL11.glPopMatrix();
    }

    @Override
    public boolean shouldRender3DInInventory(int model) {
        return true;
    }

    @Override
    public int getRenderId() {
        return Podium.renderId;
    }

    private static ResourceLocation shell(ItemStack stack) {
        for (int i = 0; i < DragonItems.egg.length; i++) if (stack.getItem() == DragonItems.egg[i]) {
            Element e = Element.values()[i / 4];
            return CreatureRenderer.texture(e.name + "dragon/egg_" + e.colors[i % 4]);
        }
        for (int i = 0; i < 2; i++) if (stack.getItem() == MyrmexItems.eggs[i])
            return CreatureRenderer.texture("myrmex/myrmex_" + (i == 1 ? "jungle" : "desert") + "_egg");
        return null;
    }

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partial) {
        ItemStack stack = ((Podium.Stand) tile).shown();
        if (stack == null) return;
        ResourceLocation shell = shell(stack);
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glColor4f(1, 1, 1, 1);
            if (shell != null) {
                GL11.glTranslated(x + .5, y + 2.925, z + .5);
                GL11.glRotatef(180, 1, 0, 0);
                bindTexture(shell);
                for (var root : egg.parts()) root.render(.0625F);
            } else {
                double time = tile.getWorldObj()
                    .getTotalWorldTime() % 125664 + partial;
                GL11.glTranslated(x + .5, y + 1.75 + MathHelper.sin((float) (time / 10)) * .1 + .1, z + .5);
                GL11.glRotated(Math.toDegrees(time / 20), 0, 1, 0);
                GL11.glScalef(1.3F, 1.3F, 1.3F);
                GL11.glTranslatef(0, -.05F, 0);
                exhibit(tile, stack);
            }
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private void exhibit(TileEntity tile, ItemStack stack) {
        if (exhibit == null || exhibit.worldObj != tile.getWorldObj()) {
            exhibit = new EntityItem(tile.getWorldObj());
            exhibit.hoverStart = 0;
        }
        ItemStack one = stack.copy();
        one.stackSize = 1;
        exhibit.setEntityItemStack(one);
        RenderItem.renderInFrame = true;
        try {
            RenderManager.instance.renderEntityWithPosYaw(exhibit, 0, 0, 0, 0, 0);
        } finally {
            RenderItem.renderInFrame = false;
            exhibit.setEntityItemStack(null);
        }
    }

    public static final class Screen extends GuiContainer {

        private static final ResourceLocation TEXTURE = new ResourceLocation(CommonProxy.ID, "textures/gui/podium.png");

        public Screen(InventoryPlayer inventory, Podium.Stand stand) {
            super(new Podium.Menu(inventory, stand));
            ySize = 133;
        }

        @Override
        protected void drawGuiContainerBackgroundLayer(float partial, int x, int y) {
            GL11.glColor4f(1, 1, 1, 1);
            mc.getTextureManager()
                .bindTexture(TEXTURE);
            drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
        }

        @Override
        protected void drawGuiContainerForegroundLayer(int x, int y) {
            String label = I18n.format("container." + CommonProxy.ID + ".podium");
            fontRendererObj.drawString(label, (xSize - fontRendererObj.getStringWidth(label)) / 2, 6, 0x404040);
            fontRendererObj.drawString(I18n.format("container.inventory"), 8, ySize - 94, 0x404040);
        }
    }
}
