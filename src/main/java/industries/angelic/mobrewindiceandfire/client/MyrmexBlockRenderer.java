package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.block.MyrmexBlocks;
import industries.angelic.mobrewindiceandfire.block.MyrmexBlocks.Connected;

/** Connected resin and the hollow shell of a cocoon. */
public final class MyrmexBlockRenderer implements ISimpleBlockRenderingHandler {

    private static final float[][] SHELL = { { 2, 14, 2, 14, 16, 14 }, { 0, 2, 2, 2, 14, 14 }, { 2, 2, 0, 14, 14, 2 },
        { 2, 2, 14, 14, 14, 16 }, { 14, 2, 2, 16, 14, 14 }, { 2, 0, 2, 14, 2, 14 } };
    private static final float[] SHADE = { .5F, 1, .8F, .8F, .6F, .6F };
    // The neighbor past each edge of a face: up, down, left, right as its texture shows them.
    private static final int[][][] EDGES = { { { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 } },
        { { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 } },
        { { 0, 1, 0 }, { 0, -1, 0 }, { 1, 0, 0 }, { -1, 0, 0 } },
        { { 0, 1, 0 }, { 0, -1, 0 }, { -1, 0, 0 }, { 1, 0, 0 } },
        { { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, -1 }, { 0, 0, 1 } },
        { { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } } };
    private static final int[][] FACES = { { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 },
        { 1, 0, 0 } };

    private final boolean cocoon;
    private final int id;

    private MyrmexBlockRenderer(boolean cocoon) {
        this.cocoon = cocoon;
        id = RenderingRegistry.getNextAvailableRenderId();
        RenderingRegistry.registerBlockHandler(id, this);
    }

    public static void register() {
        MyrmexBlocks.connectedRender = new MyrmexBlockRenderer(false).id;
        MyrmexBlocks.cocoonRender = new MyrmexBlockRenderer(true).id;
    }

    private static void bounds(RenderBlocks r, float[] box) {
        r.setRenderBounds(box[0] / 16, box[1] / 16, box[2] / 16, box[3] / 16, box[4] / 16, box[5] / 16);
    }

    private static void face(RenderBlocks r, Block block, double x, double y, double z, int side, IIcon icon) {
        switch (side) {
            case 0 -> r.renderFaceYNeg(block, x, y, z, icon);
            case 1 -> r.renderFaceYPos(block, x, y, z, icon);
            case 2 -> r.renderFaceZNeg(block, x, y, z, icon);
            case 3 -> r.renderFaceZPos(block, x, y, z, icon);
            case 4 -> r.renderFaceXNeg(block, x, y, z, icon);
            default -> r.renderFaceXPos(block, x, y, z, icon);
        }
    }

    @Override
    public boolean renderWorldBlock(IBlockAccess w, int x, int y, int z, Block block, int model, RenderBlocks r) {
        if (cocoon) {
            for (float[] box : SHELL) {
                bounds(r, box);
                r.renderAllFaces = true;
                r.renderStandardBlock(block, x, y, z);
            }
            r.renderAllFaces = false;
            r.setRenderBounds(0, 0, 0, 1, 1, 1);
            return true;
        }
        Connected resin = (Connected) block;
        r.setRenderBounds(0, 0, 0, 1, 1, 1);
        boolean drawn = r.renderStandardBlock(block, x, y, z);
        if (r.hasOverrideBlockTexture()) return drawn;
        Tessellator t = Tessellator.instance;
        r.setRenderBounds(-.001, -.001, -.001, 1.001, 1.001, 1.001);
        for (int side = 0; side < 6; side++) {
            int[] f = FACES[side];
            int a = x + f[0], b = y + f[1], c = z + f[2];
            if (!block.shouldSideBeRendered(w, a, b, c, side)) continue;
            t.setBrightness(block.getMixedBrightnessForBlock(w, a, b, c));
            t.setColorOpaque_F(SHADE[side], SHADE[side], SHADE[side]);
            for (int i = 0; i < 4; i++) {
                int[] e = EDGES[side][i];
                if (w.getBlock(x + e[0], y + e[1], z + e[2]) != block) face(r, block, x, y, z, side, resin.edge(i));
            }
        }
        r.setRenderBounds(0, 0, 0, 1, 1, 1);
        return drawn;
    }

    @Override
    public void renderInventoryBlock(Block block, int meta, int model, RenderBlocks r) {
        Tessellator t = Tessellator.instance;
        GL11.glTranslatef(-.5F, -.5F, -.5F);
        for (int i = 0; i < (cocoon ? SHELL.length : 1); i++) {
            if (cocoon) bounds(r, SHELL[i]);
            else r.setRenderBounds(0, 0, 0, 1, 1, 1);
            for (int side = 0; side < 6; side++) {
                t.startDrawingQuads();
                t.setNormal(FACES[side][0], FACES[side][1], FACES[side][2]);
                face(r, block, 0, 0, 0, side, block.getIcon(side, meta));
                t.draw();
            }
        }
        r.setRenderBounds(0, 0, 0, 1, 1, 1);
        GL11.glTranslatef(.5F, .5F, .5F);
    }

    @Override
    public boolean shouldRender3DInInventory(int model) {
        return true;
    }

    @Override
    public int getRenderId() {
        return id;
    }
}
