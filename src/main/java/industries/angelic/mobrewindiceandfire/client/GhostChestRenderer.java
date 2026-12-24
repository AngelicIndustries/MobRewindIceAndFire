package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.CommonProxy;

/** Draws each half of a chest on its own, as the later chest textures want it. */
public final class GhostChestRenderer extends TileEntitySpecialRenderer implements IItemRenderer {

    private enum Part {

        SINGLE("", 1, 14, 7, 2),
        LEFT("_left", 0, 15, 0, 1),
        RIGHT("_right", 1, 15, 15, 1);

        final ResourceLocation texture;
        final ModelRenderer base, lid, lock;

        Part(String name, int from, int wide, int lockFrom, int lockWide) {
            texture = new ResourceLocation(CommonProxy.ID, "textures/models/ghost/ghost_chest" + name + ".png");
            ModelBase model = new ModelBase() {};
            model.textureWidth = model.textureHeight = 64;
            base = new ModelRenderer(model, 0, 19);
            base.addBox(from, 0, 1, wide, 10, 14);
            lid = new ModelRenderer(model, 0, 0);
            lid.addBox(from, 0, 0, wide, 5, 14);
            lid.setRotationPoint(0, 9, 1);
            lock = new ModelRenderer(model, 0, 0);
            lock.addBox(lockFrom, -2, 14, lockWide, 4, 1);
            lock.setRotationPoint(0, 9, 1);
        }
    }

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partial) {
        if (!(tile instanceof TileEntityChest chest)) return;
        chest.checkForAdjacentChests();
        int facing = chest.getBlockMetadata();
        // The neighbor at the left hand of someone who looks out of the chest is clockwise from its front.
        TileEntityChest left = switch (facing) {
            case 2 -> chest.adjacentChestXPos;
            case 4 -> chest.adjacentChestZNeg;
            case 5 -> chest.adjacentChestZPos;
            default -> chest.adjacentChestXNeg;
        }, right = switch (facing) {
            case 2 -> chest.adjacentChestXNeg;
            case 4 -> chest.adjacentChestZPos;
            case 5 -> chest.adjacentChestZNeg;
            default -> chest.adjacentChestXPos;
        };
        float open = open(chest, partial);
        if (left != null) open = Math.max(open, open(left, partial));
        if (right != null) open = Math.max(open, open(right, partial));
        int turn = facing == 2 ? 180 : facing == 4 ? -90 : facing == 5 ? 90 : 0;
        draw(left != null ? Part.LEFT : right != null ? Part.RIGHT : Part.SINGLE, x, y, z, turn, open);
    }

    private static float open(TileEntityChest chest, float partial) {
        return chest.prevLidAngle + (chest.lidAngle - chest.prevLidAngle) * partial;
    }

    private void draw(Part part, double x, double y, double z, int turn, float open) {
        net.minecraft.client.Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(part.texture);
        GL11.glPushMatrix();
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glTranslated(x + .5, y + .5, z + .5);
        GL11.glRotatef(turn, 0, 1, 0);
        GL11.glTranslatef(-.5F, -.5F, -.5F);
        float shut = 1 - open;
        part.lid.rotateAngleX = part.lock.rotateAngleX = -(1 - shut * shut * shut) * (float) Math.PI / 2;
        part.base.render(.0625F);
        part.lid.render(.0625F);
        part.lock.render(.0625F);
        GL11.glPopMatrix();
    }

    @Override
    public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
        return true;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
        return true;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
        double shift = type == ItemRenderType.ENTITY || type == ItemRenderType.INVENTORY ? -.5 : 0;
        draw(Part.SINGLE, shift, shift, shift, type == ItemRenderType.INVENTORY ? 90 : 0, 0);
    }
}
