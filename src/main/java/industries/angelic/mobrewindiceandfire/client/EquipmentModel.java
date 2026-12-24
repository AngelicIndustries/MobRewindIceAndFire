package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;

import industries.angelic.mobrewindiceandfire.CreatureArmor.Kind;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

public final class EquipmentModel extends ModelBiped {

    private static final int SCALES = 3, TIDE = 6, TROLL = 7;
    private static final EquipmentModel[][] CACHE = new EquipmentModel[8][4];

    public static ModelBiped steel(int element, int slot, EntityLivingBase wearer) {
        return armor(element, slot, wearer);
    }

    public static ModelBiped hide(Kind kind, Element element, int slot, EntityLivingBase wearer) {
        int style = switch (kind) {
            case DRAGON -> SCALES + element.ordinal();
            case TIDE -> TIDE;
            case TROLL, CHITIN -> TROLL;
        };
        return armor(style, slot, wearer);
    }

    private static ModelBiped armor(int element, int slot, EntityLivingBase wearer) {
        EquipmentModel model = CACHE[element][slot];
        if (model == null) CACHE[element][slot] = model = new EquipmentModel(element, slot);
        model.isSneak = wearer.isSneaking();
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

    private EquipmentModel(int element, int slot) {
        super(slot == 2 ? .48F : .92F, 0, 64, 64);
        bipedHead.showModel = slot == 0;
        bipedHeadwear.showModel = false;
        bipedBody.showModel = slot == 1 || slot == 2;
        bipedRightArm.showModel = bipedLeftArm.showModel = slot == 1;
        bipedRightLeg.showModel = bipedLeftLeg.showModel = slot >= 2;
        for (int side : new int[] { -1, 1 }) {
            if (element == TROLL) {
                if (slot == 0) {
                    ModelRenderer horn = plate(bipedHead, 3, 41, side, 1, 2, 5);
                    horn.setRotationPoint(side * 4.5F, -7.9F, 1);
                    horn.rotateAngleY = side * .92F;
                    horn.rotateAngleX = .22F;
                    ModelRenderer tip = hornTip(horn, 15, 50, side, 1, 2, 7);
                    tip.setRotationPoint(0, 1, 2.3F);
                    tip.rotateAngleX = .8F;
                    tip.rotateAngleY = -side * .7F;
                }
                continue;
            }
            if (element == TIDE) {
                fins(slot, side);
                continue;
            }
            if (element >= SCALES) {
                scales(slot, side, element - SCALES);
                continue;
            }
            if (slot == 0) {
                ModelRenderer cheek = plate(bipedHead, 27, 50, side, 4, 5, 8);
                cheek.setRotationPoint(side * 2.72F, -4.2F, -.94F);
                ModelRenderer crest = plate(bipedHead, 9, 39, side, 2, 2, 4);
                crest.setRotationPoint(side * 2.95F, -8.7F, -2.4F);
                crest.rotateAngleX = element == 1 ? .78F : .42F;
                crest.rotateAngleY = side * .32F;
                ModelRenderer tip = hornTip(crest, 9, 38, side, 2, 2, 5);
                tip.setRotationPoint(0, 1, 1.8F);
                tip.rotateAngleX = element == 2 ? .2F : -.26F;
                tip.rotateAngleY = -side * .16F;
                if (element == 1) {
                    ModelRenderer tine = plate(bipedHead, 25, 45, side, 2, 2, 3);
                    tine.setRotationPoint(side * 4, -7, 1.5F);
                    tine.rotateAngleX = .55F;
                    tine.rotateAngleY = side * .52F;
                }
            } else if (slot == 1) {
                ModelRenderer guard = plate(side < 0 ? bipedRightArm : bipedLeftArm, 36, 33, side, 5, 6, 5);
                guard.setRotationPoint(1.55F * side, -2.9F, 0);
                guard.rotateAngleZ = -side * .14F;
            } else if (slot == 2) {
                ModelRenderer tasset = plate(side < 0 ? bipedRightLeg : bipedLeftLeg, 4, 51, side, 4, 7, 5);
                tasset.setRotationPoint(.34F * side, -.1F, 0);
                tasset.rotateAngleZ = -side * .04F;
            }
        }
    }

    private void fins(int slot, int side) {
        if (slot == 0) {
            ModelRenderer fin = plate(bipedHead, 0, 32, side, 1, 16, 14);
            fin.setRotationPoint(side * 3.6F, -1, 9);
            fin.rotateAngleX = (float) Math.PI;
            fin.rotateAngleY = side * .52F;
        } else if (slot == 1 || slot == 3) {
            boolean arm = slot == 1;
            ModelRenderer parent = arm ? side < 0 ? bipedRightArm : bipedLeftArm
                : side < 0 ? bipedRightLeg : bipedLeftLeg;
            ModelRenderer fin = plate(parent, arm ? 30 : 45, arm ? 32 : 31, side, 1, 7, arm ? 5 : 6);
            fin.setRotationPoint(side * 3.7F, arm ? 8 : 10, arm ? 1 : 2);
            fin.rotateAngleX = (float) Math.PI;
            fin.rotateAngleY = side * 1.14F;
        }
    }

    private void scales(int slot, int side, int type) {
        if (slot == 0) {
            ModelRenderer horn = plate(bipedHead, 48, 44, side, 2, 3, 5);
            horn.setRotationPoint(side * 4, -8.3F, 0);
            horn.rotateAngleX = type == 1 ? .82F : .43F;
            horn.rotateAngleY = side * .36F;
            ModelRenderer tip = hornTip(horn, 46, 36, side, 1, 2, 5);
            tip.setRotationPoint(0, 1.5F, 2.3F);
            tip.rotateAngleX = type == 2 ? .48F : -.29F;
            tip.rotateAngleY = -side * .23F;
            if (side < 0) {
                plate(bipedHead, 6, 44, side, 7, 2, 5).setRotationPoint(0, -7.5F, -5.2F);
                plate(bipedHead, 6, 51, side, 7, 2, 5).setRotationPoint(0, -1, -4.8F);
            }
        } else if (slot == 3) {
            for (int i = 0; i < 3; i++) {
                ModelRenderer spike = plate(side < 0 ? bipedRightLeg : bipedLeftLeg, 0, 34, side, 1, 3, 1);
                spike.setRotationPoint(side * 2.8F, 6 + i * 2, 1);
                spike.rotateAngleZ = -side * 1.9F;
            }
        }
    }

    // A horn tip turns around its root at the end of the parent, not its own midpoint.
    private ModelRenderer hornTip(ModelRenderer parent, int u, int v, int side, int width, int height, int depth) {
        ModelRenderer tip = new ModelRenderer(this, u, v);
        tip.mirror = side > 0;
        tip.addBox(-width * .5F, -height * .5F, -.35F, width, height, depth, .15F);
        parent.addChild(tip);
        return tip;
    }

    private ModelRenderer plate(ModelRenderer parent, int u, int v, int side, int width, int height, int depth) {
        ModelRenderer part = new ModelRenderer(this, u, v);
        part.mirror = side > 0;
        part.addBox(-width * .5F, 0, -depth * .5F, width, height, depth, .15F);
        parent.addChild(part);
        return part;
    }
}
