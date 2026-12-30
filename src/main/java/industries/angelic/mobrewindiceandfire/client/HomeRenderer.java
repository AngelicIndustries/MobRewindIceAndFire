package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.block.PixieHomes;

/** Pixie houses, in the world and in the hand, and who lives in them or in a jar. */
public final class HomeRenderer extends TileEntitySpecialRenderer implements IItemRenderer {

    private final CitadelRig house = new CitadelRig("PixieHouse", 6);
    private final CompanionModel pixie = new CompanionModel("Pixie", 12);

    @Override
    public void renderTileEntityAt(TileEntity t, double x, double y, double z, float partial) {
        PixieHomes.Home home = (PixieHomes.Home) t;
        boolean wood = t.getBlockType() == PixieHomes.house;
        int meta = t.getBlockMetadata(), color = (meta & 7) - 1;
        if (color < 0 && !wood) return;
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glTranslated(x + .5, y + 1.501, z + .5);
            GL11.glRotatef(180, 1, 0, 0);
            if (wood) {
                GL11.glRotatef(90 * home.facing, 0, 1, 0);
                bindTexture(house(home.look));
                house.part("stalk")
                    .render(.0625F);
            }
            if (color < 0) return;
            float age = t.getWorldObj()
                .getTotalWorldTime() % 3600 + partial
                + (31 * t.xCoord + t.zCoord & 1023);
            boolean critter = !wood && PixieHomes.jar.isCritterJar(), sitting = wood || !critter && meta > 8;
            if (critter) {
                GL11.glTranslated(
                    .045 * Math.sin(age * .07),
                    .84 + .08 * Math.sin(age * .093),
                    .045 * Math.cos(age * .07));
                GL11.glRotatef(age * 4, 0, 1, 0);
                GL11.glScalef(.32F, .32F, .32F);
            } else if (wood) {
                GL11.glTranslatef(0, .95F, 0);
                GL11.glScalef(.55F, .55F, .55F);
            } else {
                GL11.glTranslatef(0, sitting ? .9F : .6F, 0);
                GL11.glRotatef(
                    home.prevTurn + partial * MathHelper.wrapAngleTo180_float(home.turn - home.prevTurn),
                    0,
                    1,
                    0);
                GL11.glScalef(.5F, .5F, .5F);
            }
            bindTexture(CreatureRenderer.texture("pixie/pixie_" + color));
            pixie.pixie(age, sitting);
            pixie.part("Body")
                .render(.0625F);
            if (ShaderGlow.shadowPass()) return;
            glow();
            ShaderGlow.begin();
            try {
                pixie.part("Body")
                    .render(.0625F);
            } finally {
                ShaderGlow.end();
            }
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    /** Pixies are drawn once more, on top of themselves and at full brightness. */
    static void glow() {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GL11.glColor4f(1, 1, 1, 1);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
    }

    private static ResourceLocation house(int look) {
        return CreatureRenderer.texture("pixie/house/pixie_house_" + look);
    }

    @Override
    public boolean handleRenderType(ItemStack item, ItemRenderType type) {
        return type != ItemRenderType.FIRST_PERSON_MAP;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
        return true;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
        boolean corner = type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON;
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            if (corner) GL11.glTranslatef(.5F, .5F, .5F);
            GL11.glTranslatef(0, 1, 0);
            GL11.glRotatef(180, 1, 0, 0);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(house(Math.floorMod(item.getItemDamage(), 6)));
            house.part("stalk")
                .render(.0625F);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }
}
