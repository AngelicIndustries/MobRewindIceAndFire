package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.EntityLivingBase;

abstract class EyeRenderer extends RenderLiving {

    EyeRenderer(ModelBase model, float shadow) {
        super(model, shadow);
    }

    protected final int eyes(EntityLivingBase mob) {
        if (mob.isInvisible() || !mob.isEntityAlive()) return -1;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        return 1;
    }

    @Override
    protected void renderEquippedItems(EntityLivingBase mob, float partial) {
        int light = mob.getBrightnessForRender(partial);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 65535, light >> 16);
        super.renderEquippedItems(mob, partial);
    }
}
