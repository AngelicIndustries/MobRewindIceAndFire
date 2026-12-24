package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;

/** Silver and copper armor, with the crests and skirts of the original. */
public final class MetalArmorModel extends ModelBiped {

    private static final MetalArmorModel[][] CACHE = new MetalArmorModel[2][4];

    public static ModelBiped of(boolean silver, int slot, EntityLivingBase wearer) {
        MetalArmorModel[] set = CACHE[silver ? 0 : 1];
        MetalArmorModel model = set[slot];
        if (model == null) model = set[slot] = new MetalArmorModel(silver, slot);
        model.isSneak = wearer.isSneaking();
        model.isChild = wearer.isChild();
        model.heldItemRight = wearer.getHeldItem() == null ? 0 : 1;
        model.aimedBow = false;
        if (wearer instanceof EntityPlayer p && p.getItemInUse() != null) {
            EnumAction action = p.getItemInUse()
                .getItemUseAction();
            if (action == EnumAction.block) model.heldItemRight = 3;
            model.aimedBow = action == EnumAction.bow;
        }
        return model;
    }

    private MetalArmorModel(boolean silver, int slot) {
        super(slot == 0 || slot == 2 ? .38F : .45F, 0, 64, 64);
        bipedHead.showModel = bipedHeadwear.showModel = slot == 0;
        bipedBody.showModel = slot == 1 || slot == 2;
        bipedRightArm.showModel = bipedLeftArm.showModel = slot == 1;
        bipedRightLeg.showModel = bipedLeftLeg.showModel = slot >= 2;
        if (silver) {
            box(bipedHead, 30, 47, false, -4.5F, -3, -6.1F, 9, 9, 8, 0, -6.6F, 1.9F, -.7285F, 0, 0);
            box(bipedHead, 2, 37, false, -.5F, -1, 0, 1, 4, 6, -3, -6.3F, 1.3F, .5236F, -.43633F, -.05236F);
            box(bipedHead, 2, 37, true, -.5F, -1, 0, 1, 4, 6, 3, -6.3F, 1.3F, .5236F, .43633F, .05236F);
            box(bipedHeadwear, 18, 32, false, 0, -.5F, 0, 1, 9, 9, 0, -7.9F, -.1F, 1.22924F, 0, 0);
            box(bipedBody, 4, 55, true, -4, 0, -2.5F, 8, 8, 1, 0, 12, 0, 0, (float) Math.PI, 0);
            box(bipedBody, 4, 55, false, -4, 0, -2.5F, 8, 8, 1, 0, 12, 0, 0, 0, 0);
        } else {
            box(bipedHead, 23, 31, false, 0, -7.5F, -9, 0, 16, 14, 0, -7.6F, 2.6F, 0, 0, 0);
            box(bipedHead, 34, 32, false, -4.5F, -8.2F, -4.01F, 9, 10, 1, 0, 0, 0, 0, 0, 0);
            box(bipedRightLeg, 0, 51, false, -2.1F, 0, -2.5F, 4, 8, 5, 0, -.2F, 0, 0, 0, 0);
            box(bipedLeftLeg, 0, 51, false, -1.9F, 0, -2.5F, 4, 8, 5, 0, -.2F, 0, 0, 0, 0);
        }
    }

    private void box(ModelRenderer parent, int u, int v, boolean mirror, float x, float y, float z, int width,
        int height, int depth, float px, float py, float pz, float rx, float ry, float rz) {
        ModelRenderer part = new ModelRenderer(this, u, v);
        part.mirror = mirror;
        part.addBox(x, y, z, width, height, depth, 0);
        part.setRotationPoint(px, py, pz);
        part.rotateAngleX = rx;
        part.rotateAngleY = ry;
        part.rotateAngleZ = rz;
        parent.addChild(part);
    }
}
