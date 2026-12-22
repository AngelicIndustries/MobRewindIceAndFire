package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.block.PixieHomes;

public final class HomeRenderer extends TileEntitySpecialRenderer {

    private final CitadelRig house = new CitadelRig("PixieHouse", 6);
    private final CompanionModel pixie = new CompanionModel("Pixie", 12);

    @Override
    public void renderTileEntityAt(TileEntity t, double x, double y, double z, float partial) {
        boolean wood = t.getBlockType() == PixieHomes.house;
        int meta = t.getBlockMetadata();
        if ((meta & 7) == 0 && !wood) return;
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glTranslated(x + .5, y + 1.5, z + .5);
            GL11.glRotatef(180, 1, 0, 0);
            if (wood) {
                bindTexture(
                    CreatureRenderer.texture("pixie/house/pixie_house_" + Math.floorMod(31 * t.xCoord + t.zCoord, 6)));
                house.part("stalk")
                    .render(.0625F);
            }
            if ((meta & 7) != 0) {

                if (!wood && PixieHomes.jar.isCritterJar()) {
                    float age = t.getWorldObj()
                        .getTotalWorldTime() % 3600 + partial
                        + (31 * t.xCoord + t.zCoord & 1023);
                    GL11.glTranslated(
                        .045 * Math.sin(age * .07),
                        .84 + .08 * Math.sin(age * .093),
                        .045 * Math.cos(age * .07));
                    GL11.glRotatef(age * 4, 0, 1, 0);
                    GL11.glScalef(.32F, .32F, .32F);
                } else {
                    GL11.glTranslatef(0, .7F, wood ? -.28F : 0);
                    GL11.glScalef(.51F, .51F, .51F);
                }
                bindTexture(CreatureRenderer.texture("pixie/pixie_" + ((meta & 7) - 1)));
                pixie.resetToDefaultPose();
                pixie.pixie(
                    t.getWorldObj()
                        .getTotalWorldTime() % 10000 + partial,
                    wood,
                    false);
                pixie.part("Body")
                    .render(.0625F);
            }
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }
}
