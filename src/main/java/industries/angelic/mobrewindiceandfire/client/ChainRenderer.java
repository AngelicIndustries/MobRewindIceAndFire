package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.entity.Chains;
import industries.angelic.mobrewindiceandfire.entity.EntityChainTie;

/** The knot on a wall, and the links from every chained mob to what holds it. */
public final class ChainRenderer extends Render {

    private static final ResourceLocation KNOT = new ResourceLocation(
        CommonProxy.ID,
        "textures/models/misc/chain_tie.png");
    private static final ResourceLocation LINKS = new ResourceLocation(
        CommonProxy.ID,
        "textures/models/misc/chain_link.png");
    private final ModelRenderer knot;

    private ChainRenderer() {
        ModelBase model = new ModelBase() {};
        model.textureWidth = model.textureHeight = 32;
        knot = new ModelRenderer(model, 0, 0);
        knot.addBox(-4, 2, -4, 8, 12, 8, 1);
    }

    public static void register() {
        RenderingRegistry.registerEntityRenderingHandler(EntityChainTie.class, new ChainRenderer());
        Links links = new Links();
        MinecraftForge.EVENT_BUS.register(links);
        FMLCommonHandler.instance()
            .bus()
            .register(links);
    }

    @Override
    public void doRender(Entity e, double x, double y, double z, float yaw, float partial) {
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glTranslated(x, y + .5, z);
        GL11.glScalef(-1, -1, 1);
        bindTexture(KNOT);
        knot.render(.0625F);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glPopMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity e) {
        return KNOT;
    }

    public static final class Links {

        private float partial;

        @SubscribeEvent
        public void frame(TickEvent.RenderTickEvent event) {
            if (event.phase == TickEvent.Phase.START) partial = event.renderTickTime;
        }

        @SubscribeEvent
        public void draw(RenderLivingEvent.Post event) {
            if (Chains.SEEN.isEmpty()) return;
            int[] holders = Chains.SEEN.get(event.entity.getEntityId());
            if (holders == null || event.entity.worldObj == null) return;
            for (int id : holders) {
                Entity holder = event.entity.worldObj.getEntityByID(id);
                if (holder != null) draw(event.entity, holder, event.x, event.y, event.z);
            }
        }

        private void draw(Entity mob, Entity holder, double x, double y, double z) {
            y += mob.height * .4F - mob.yOffset;
            double dx = holder.lastTickPosX + (holder.posX - holder.lastTickPosX) * partial
                - RenderManager.renderPosX
                - x;
            double dy = holder.lastTickPosY + (holder.posY - holder.lastTickPosY) * partial
                - holder.yOffset
                + holder.height * .5
                - RenderManager.renderPosY
                - y;
            double dz = holder.lastTickPosZ + (holder.posZ - holder.lastTickPosZ) * partial
                - RenderManager.renderPosZ
                - z;
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length < .01) return;
            GL11.glPushMatrix();
            GL11.glTranslated(x, y, z);
            GL11.glRotated(90 - Math.toDegrees(Math.atan2(dz, dx)), 0, 1, 0);
            GL11.glRotated(Math.toDegrees(Math.acos(dy / length)), 1, 0, 0);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glColor4f(1, 1, 1, 1);
            RenderManager.instance.renderEngine.bindTexture(LINKS);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            strip(t, 0, .2, length, 0);
            strip(
                t,
                MathHelper.cos((float) Math.PI / 2 - 1) * .2,
                MathHelper.sin((float) Math.PI / 2 - 1) * .2,
                length,
                .75);
            t.draw();
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_LIGHTING);
            GL11.glPopMatrix();
        }

        // The texture repeats once per block.
        private static void strip(Tessellator t, double x, double z, double length, double v) {
            t.addVertexWithUV(x, length, z, .4999, length + v);
            t.addVertexWithUV(x, 0, z, .4999, v);
            t.addVertexWithUV(-x, 0, -z, 0, v);
            t.addVertexWithUV(-x, length, -z, 0, length + v);
        }
    }
}
