package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

public final class FrozenEggRenderer extends TileEntitySpecialRenderer {

    private final CitadelRig model = new CitadelRig("DragonEgg", 4);

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partial) {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glTranslated(x + .5, y + 1.67, z + .5);
            GL11.glRotatef(180, 1, 0, 0);
            bindTexture(CreatureRenderer.texture("icedragon/egg_" + Element.ICE.colors[tile.getBlockMetadata() & 3]));
            for (var root : model.parts()) root.render(.0625F);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }
}
