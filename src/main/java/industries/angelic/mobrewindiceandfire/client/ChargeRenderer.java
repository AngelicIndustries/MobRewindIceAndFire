package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.block.DragonBlocks;
import industries.angelic.mobrewindiceandfire.entity.EntityDragonCharge;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** A block of magma, a block of dragon ice, or a spinning skull in a swirl of charge. */
public final class ChargeRenderer extends Render {

    private CitadelRig skull;
    private final Block magma = GameRegistry.findBlock("etfuturum", "magma");

    @Override
    protected ResourceLocation getEntityTexture(Entity e) {
        return ((EntityDragonCharge) e).element() == Element.LIGHTNING
            ? CreatureRenderer.texture("lightningdragon/charge_core")
            : TextureMap.locationBlocksTexture;
    }

    @Override
    public void doRender(Entity e, double x, double y, double z, float yaw, float partial) {
        Element element = ((EntityDragonCharge) e).element();
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glTranslated(x, y, z);
            GL11.glDisable(GL11.GL_LIGHTING);
            bindEntityTexture(e);
            if (element != Element.LIGHTNING) {
                Block block = element == Element.ICE ? DragonBlocks.dragonIce : magma == null ? Blocks.lava : magma;
                cube(block.getIcon(0, 0));
                return;
            }
            if (skull == null) skull = new CitadelRig("DreadLichSkull", 2);
            float age = e.ticksExisted + partial;
            float heading = e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * partial;
            GL11.glDisable(GL11.GL_CULL_FACE);
            spin(heading, age * 20, .25F, .25F, 1);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            GL11.glDepthMask(false);
            bindTexture(CreatureRenderer.texture("lightningdragon/charge"));
            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glPushMatrix();
            GL11.glTranslatef(age * .01F, age * .01F, 0);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            spin(heading, age * 15, .25F, .25F, 1.5F);
            spin(heading, age * 10, .5F, .75F, 2.5F);
            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glDepthMask(true);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private void spin(float yaw, float turn, float up, float arm, float scale) {
        GL11.glPushMatrix();
        GL11.glTranslatef(0, up, 0);
        GL11.glRotatef(yaw - 180, 0, 1, 0);
        GL11.glRotatef(turn, 1, 0, 0);
        GL11.glTranslatef(0, arm, 0);
        GL11.glScalef(scale, scale, scale);
        skull.part("bipedHead")
            .render(.0625F);
        skull.part("bipedHeadwear")
            .render(.0625F);
        GL11.glPopMatrix();
    }

    private static void cube(IIcon i) {
        Tessellator t = Tessellator.instance;
        double u = i.getMinU(), v = i.getMinV(), u2 = i.getMaxU(), v2 = i.getMaxV();
        t.startDrawingQuads();
        for (int face = 0; face < 6; face++) {
            int axis = face >> 1, sign = (face & 1) * 2 - 1;
            for (int k = 0; k < 4; k++) {
                double a = (k == 1 || k == 2 ? .5 : -.5) * sign, b = k > 1 ? .5 : -.5, c = .5 * sign;
                double px = axis == 0 ? c : axis == 1 ? b : a, py = axis == 1 ? c : axis == 2 ? b : a;
                double pz = axis == 2 ? c : axis == 0 ? b : a;
                t.addVertexWithUV(px, py + .5, pz, k == 1 || k == 2 ? u2 : u, k > 1 ? v : v2);
            }
        }
        t.draw();
    }
}
