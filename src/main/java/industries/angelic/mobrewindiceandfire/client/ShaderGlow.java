package industries.angelic.mobrewindiceandfire.client;

import net.coderbot.iris.gbuffer_overrides.matching.SpecialCondition;
import net.coderbot.iris.layer.GbufferPrograms;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Optional;

/** Has Angelica's shaders draw something as a light of its own. */
final class ShaderGlow {

    private static final boolean ANGELICA = Loader.isModLoaded("angelica");

    private ShaderGlow() {}

    static boolean shadowPass() {
        return ANGELICA && shadows();
    }

    @Optional.Method(modid = "angelica")
    private static boolean shadows() {
        return IrisApi.getInstance()
            .isRenderingShadowPass();
    }

    // A renderer-wide eye marker would also light up armor, weapons and dragon markings.
    static ModelBase eyes(ModelBase model) {
        if (!ANGELICA) return model;
        return new ModelBase() {

            @Override
            public void render(Entity entity, float stride, float amount, float age, float yaw, float pitch,
                float unit) {
                if (shadowPass()) return;
                begin();
                try {
                    model.render(entity, stride, amount, age, yaw, pitch, unit);
                } finally {
                    end();
                }
            }
        };
    }

    static void begin() {
        if (ANGELICA) set();
    }

    static void end() {
        if (ANGELICA) unset();
    }

    @Optional.Method(modid = "angelica")
    private static void set() {
        GbufferPrograms.setupSpecialRenderCondition(SpecialCondition.ENTITY_EYES);
    }

    @Optional.Method(modid = "angelica")
    private static void unset() {
        GbufferPrograms.teardownSpecialRenderCondition();
    }
}
