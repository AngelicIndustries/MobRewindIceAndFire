package industries.angelic.mobrewindiceandfire.client;

import net.coderbot.iris.gbuffer_overrides.matching.SpecialCondition;
import net.coderbot.iris.layer.GbufferPrograms;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Optional;

/** Has Angelica's shaders draw something as a light of its own. */
final class ShaderGlow {

    private static final boolean ANGELICA = Loader.isModLoaded("angelica");

    private ShaderGlow() {}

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
