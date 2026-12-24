package industries.angelic.mobrewindiceandfire.client;

import java.util.Random;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;

/** The bolts between a lightning dragon's mouth and what it breathes at, after the original's. */
final class BreathBolt {

    private static final int SEGMENTS = 15, LIFE = 4, BOLTS = 3;

    private BreathBolt() {}

    /** The render position belongs to the dragon. */
    static void draw(EntityIafDragon d, double x, double y, double z) {
        Vec3 mouth = d.mouth();
        double ox = x - d.posX, oy = y - d.posY, oz = z - d.posZ;
        Vec3 from = mouth.addVector(ox, oy, oz);
        Vec3 way = from.subtract(
            Vec3.createVectorHelper(
                d.aim(0) - RenderManager.renderPosX,
                d.aim(1) - RenderManager.renderPosY,
                d.aim(2) - RenderManager.renderPosZ));
        if (way.lengthVector() < .1) return;
        float size = .05F * (.5F + Math.min(1, .4F * d.renderScale()) * 1.5F);
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            t.setBrightness(0xf000f0);
            t.setColorRGBA_F(.7F, .45F, .89F, .8F);
            for (int i = 0; i < BOLTS; i++) {
                int age = d.ticksExisted + i * LIFE / BOLTS;
                bolt(t, new Random(d.getEntityId() * 31L + i * 7919L + age / LIFE * 104729L), from, way, size);
            }
            ShaderGlow.begin();
            t.draw();
            ShaderGlow.end();
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private static void bolt(Tessellator t, Random r, Vec3 from, Vec3 way, float size) {
        double length = way.lengthVector();
        Vec3 last = from, drift = Vec3.createVectorHelper(0, 0, 0);
        for (float at = 0; at < 1;) {
            at = Math.min(1, at + (.5F + r.nextFloat()) / SEGMENTS);
            drift = stray(r, way, drift, at, length);
            Vec3 next = from.addVector(
                way.xCoord * at + drift.xCoord,
                way.yCoord * at + drift.yCoord,
                way.zCoord * at + drift.zCoord);
            float wide = size * (.5F + (1 - at) * .5F);
            strip(t, last, next, wide);
            for (float branch = at; r.nextFloat() < .25F * (1 - at);) {
                Vec3 start = next, bend = drift;
                do {
                    branch = Math.min(1, branch + (.5F + r.nextFloat()) / SEGMENTS);
                    bend = stray(r, way, bend, branch, length);
                    Vec3 end = from.addVector(
                        way.xCoord * branch + bend.xCoord,
                        way.yCoord * branch + bend.yCoord,
                        way.zCoord * branch + bend.zCoord);
                    strip(t, start, end, wide);
                    start = end;
                } while (branch < 1 && r.nextFloat() < .15F);
            }
            last = next;
        }
    }

    // It remembers most of where it strayed to, and comes back to the line past the middle.
    private static Vec3 stray(Random r, Vec3 way, Vec3 drift, float at, double length) {
        if (at >= 1) return Vec3.createVectorHelper(0, 0, 0);
        float spread = MathHelper.sin((float) Math.PI * at);
        Vec3 side = way
            .crossProduct(Vec3.createVectorHelper(r.nextDouble() - .5, r.nextDouble() - .5, r.nextDouble() - .5))
            .normalize();
        double far = .25 * spread * length * r.nextGaussian() * .2, keep = at > .5F ? spread : 1;
        return Vec3.createVectorHelper(
            drift.xCoord * keep + side.xCoord * far,
            drift.yCoord * keep + side.yCoord * far,
            drift.zCoord * keep + side.zCoord * far);
    }

    private static void strip(Tessellator t, Vec3 a, Vec3 b, float size) {
        Vec3 way = a.subtract(b), side = way.crossProduct(Vec3.createVectorHelper(.5, .5, .5))
            .normalize();
        Vec3 back = way.crossProduct(side)
            .normalize();
        for (Vec3 v : new Vec3[] { side, back }) {
            double x = v.xCoord * size, y = v.yCoord * size, z = v.zCoord * size;
            t.addVertex(a.xCoord - x, a.yCoord - y, a.zCoord - z);
            t.addVertex(b.xCoord - x, b.yCoord - y, b.zCoord - z);
            t.addVertex(b.xCoord + x, b.yCoord + y, b.zCoord + z);
            t.addVertex(a.xCoord + x, a.yCoord + y, a.zCoord + z);
        }
    }
}
