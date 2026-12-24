package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.CommonProxy;

/** The blue sparks of dread torches and spawners, which shrink as they rise. */
public final class DreadFlame extends EntityFX {

    private static final ResourceLocation[] TEXTURES = {
        new ResourceLocation(CommonProxy.ID, "textures/items/snowflake_0.png"),
        new ResourceLocation(CommonProxy.ID, "textures/items/snowflake_1.png") };

    private final ResourceLocation texture;

    public DreadFlame(World w, double x, double y, double z) {
        super(w, x, y, z, 0, 0, 0);
        motionY += .01;
        texture = TEXTURES[rand.nextInt(2)];
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        motionX *= .75;
        motionY *= .75;
        motionZ *= .75;
    }

    @Override
    public int getFXLayer() {
        return 3;
    }

    @Override
    public void renderParticle(Tessellator t, float partial, float rx, float rxz, float rz, float ryz, float rxy) {
        double s = .01125 * (particleMaxAge - particleAge);
        if (s <= 0) return;
        double x = prevPosX + (posX - prevPosX) * partial - interpPosX,
            y = prevPosY + (posY - prevPosY) * partial - interpPosY,
            z = prevPosZ + (posZ - prevPosZ) * partial - interpPosZ;
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(texture);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        GL11.glDisable(GL11.GL_LIGHTING);
        t.startDrawingQuads();
        t.setBrightness(240);
        t.setColorOpaque_F(1, 1, 1);
        t.addVertexWithUV(x - rx * s - ryz * s, y - rxz * s, z - rz * s - rxy * s, 1, 1);
        t.addVertexWithUV(x - rx * s + ryz * s, y + rxz * s, z - rz * s + rxy * s, 1, 0);
        t.addVertexWithUV(x + rx * s + ryz * s, y + rxz * s, z + rz * s + rxy * s, 0, 0);
        t.addVertexWithUV(x + rx * s - ryz * s, y - rxz * s, z + rz * s - rxy * s, 0, 1);
        t.draw();
        GL11.glPopAttrib();
    }
}
