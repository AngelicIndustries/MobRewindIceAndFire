package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.block.DreadStone;

/** Turns the top and bottom of a block towards the side in its two low metadata bits. */
public final class FaceBlockRenderer implements ISimpleBlockRenderingHandler {

    private static final int[] TURNS = { 0, 1, 3, 2 };

    private FaceBlockRenderer() {}

    public static void register() {
        DreadStone.faceRender = RenderingRegistry.getNextAvailableRenderId();
        RenderingRegistry.registerBlockHandler(new FaceBlockRenderer());
    }

    @Override
    public void renderInventoryBlock(Block b, int meta, int id, RenderBlocks renderer) {
        Tessellator t = Tessellator.instance;
        IIcon icon = b.getIcon(0, meta);
        renderer.setRenderBounds(0, 0, 0, 1, 1, 1);
        GL11.glPushMatrix();
        GL11.glRotatef(90, 0, 1, 0);
        GL11.glTranslatef(-.5F, -.5F, -.5F);
        t.startDrawingQuads();
        t.setNormal(0, -1, 0);
        renderer.renderFaceYNeg(b, 0, 0, 0, icon);
        t.setNormal(0, 1, 0);
        renderer.renderFaceYPos(b, 0, 0, 0, icon);
        t.setNormal(0, 0, -1);
        renderer.renderFaceZNeg(b, 0, 0, 0, icon);
        t.setNormal(0, 0, 1);
        renderer.renderFaceZPos(b, 0, 0, 0, icon);
        t.setNormal(-1, 0, 0);
        renderer.renderFaceXNeg(b, 0, 0, 0, icon);
        t.setNormal(1, 0, 0);
        renderer.renderFaceXPos(b, 0, 0, 0, icon);
        t.draw();
        GL11.glPopMatrix();
    }

    @Override
    public boolean renderWorldBlock(IBlockAccess w, int x, int y, int z, Block b, int id, RenderBlocks renderer) {
        renderer.uvRotateTop = renderer.uvRotateBottom = TURNS[w.getBlockMetadata(x, y, z) & 3];
        boolean drawn = renderer.renderStandardBlock(b, x, y, z);
        renderer.uvRotateTop = renderer.uvRotateBottom = 0;
        return drawn;
    }

    @Override
    public boolean shouldRender3DInInventory(int id) {
        return true;
    }

    @Override
    public int getRenderId() {
        return DreadStone.faceRender;
    }
}
