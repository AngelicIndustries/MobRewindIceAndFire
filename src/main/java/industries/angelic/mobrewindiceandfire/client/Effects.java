package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.entity.EntityGhost;

/** Particles with the original's own textures. */
public final class Effects {

    private Effects() {}

    public static void spawn(CommonProxy.Effect kind, Entity source, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.particleSetting == 2 && kind != CommonProxy.Effect.JUMPSCARE) return;
        mc.effectRenderer.addEffect(
            kind == CommonProxy.Effect.JUMPSCARE ? new Jumpscare(source.worldObj, (EntityGhost) source)
                : new Mote(source.worldObj, kind, x, y, z));
    }

    private static final float[][] PIXIES = { { 1, .752F, .792F }, { .831F, .662F, 1 }, { .513F, .843F, 1 },
        { .654F, .909F, .615F }, { .996F, .788F, .407F } };

    public static void sparkle(World w, int color, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        // The setting asks for fewer or none.
        if (w.rand.nextInt(3) < mc.gameSettings.particleSetting || mc.renderViewEntity == null
            || mc.renderViewEntity.getDistanceSq(x, y, z) > 256) return;
        Mote mote = new Mote(w, null, x, y, z);
        float[] rgb = PIXIES[MathHelper.clamp_int(color, 0, 4)];
        float shade = .48F + w.rand.nextFloat() * .52F;
        mote.setRBGColorF(rgb[0] * shade, rgb[1] * shade, rgb[2] * shade);
        mc.effectRenderer.addEffect(mote);
    }

    private static final class Mote extends EntityFX {

        private final ResourceLocation texture;
        private final CommonProxy.Effect kind;

        Mote(World world, CommonProxy.Effect kind, double x, double y, double z) {
            super(world, x, y, z, 0, 0, 0);
            this.kind = kind;
            motionX *= .1;
            motionY = motionY * .1 + (kind == CommonProxy.Effect.BLOOD ? -.02 : .01);
            motionZ *= .1;
            noClip = true;
            String name = kind == null ? "particles/pixie_dust" : switch (kind) {
                case BLOOD -> "particles/blood";
                case BUBBLE -> "particles/sea_serpent_bubble";
                default -> "items/snowflake_" + rand.nextInt(2);
            };
            texture = new ResourceLocation(CommonProxy.ID, "textures/" + name + ".png");
        }

        @Override
        public int getFXLayer() {
            return 3;
        }

        @Override
        public int getBrightnessForRender(float partial) {
            return kind == CommonProxy.Effect.BLOOD || kind == CommonProxy.Effect.BUBBLE
                ? super.getBrightnessForRender(partial)
                : 0xF000F0;
        }

        @Override
        public void renderParticle(Tessellator t, float partial, float rx, float rxz, float rz, float ryz, float rxy) {
            float size = kind == null ? .1F * particleScale * Math.min(1, 32 * (particleAge + partial) / particleMaxAge)
                : .011F * Math.max(0, particleMaxAge - particleAge - partial);
            double x = prevPosX + (posX - prevPosX) * partial - interpPosX,
                y = prevPosY + (posY - prevPosY) * partial - interpPosY,
                z = prevPosZ + (posZ - prevPosZ) * partial - interpPosZ;
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(texture);
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_LIGHTING);
            t.startDrawingQuads();
            t.setBrightness(getBrightnessForRender(partial));
            t.setColorOpaque_F(particleRed, particleGreen, particleBlue);
            t.addVertexWithUV(x - rx * size - ryz * size, y - rxz * size, z - rz * size - rxy * size, 1, 1);
            t.addVertexWithUV(x - rx * size + ryz * size, y + rxz * size, z - rz * size + rxy * size, 1, 0);
            t.addVertexWithUV(x + rx * size + ryz * size, y + rxz * size, z + rz * size + rxy * size, 0, 0);
            t.addVertexWithUV(x + rx * size - ryz * size, y - rxz * size, z + rz * size - rxy * size, 0, 1);
            t.draw();
            GL11.glPopAttrib();
        }
    }

    /** The ghost's face swooping past a first person view. */
    private static final class Jumpscare extends EntityFX {

        private static final CompanionModel MODEL = new CompanionModel("Ghost", 14);
        private final EntityGhost ghost;
        private final int side;

        Jumpscare(World world, EntityGhost ghost) {
            super(world, ghost.posX, ghost.posY, ghost.posZ, 0, 0, 0);
            this.ghost = ghost;
            motionX = motionY = motionZ = 0;
            particleGravity = 0;
            particleMaxAge = 15;
            side = rand.nextBoolean() ? 1 : -1;
        }

        @Override
        public int getFXLayer() {
            return 3;
        }

        @Override
        public void renderParticle(Tessellator t, float partial, float rx, float rxz, float rz, float ryz, float rxy) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.gameSettings.thirdPersonView != 0 || ghost.isDead) return;
            float age = (particleAge + partial) / particleMaxAge, turn = side * (150 * age - 60);
            GL11.glPushMatrix();
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
            try {
                GL11.glLoadIdentity();
                GL11.glRotatef(180, 0, 1, 0);
                GL11.glRotatef(turn, 0, 1, 0);
                GL11.glRotatef(turn, 0, 0, 1);
                GL11.glScalef(-1, -1, 1);
                GL11.glTranslatef(0, .3F, 1.25F);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
                GL11.glColor4f(1, 1, 1, .05F + .5F * MathHelper.sin(age * (float) Math.PI));
                mc.getTextureManager()
                    .bindTexture(MonsterRenderer.skin(ghost));
                MODEL.render((EntityLivingBase) ghost, 0, 0, ghost.ticksExisted + partial, 0, 0, .0625F);
            } finally {
                GL11.glPopAttrib();
                GL11.glPopMatrix();
            }
        }
    }
}
