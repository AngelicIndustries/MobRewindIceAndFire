package industries.angelic.mobrewindiceandfire;

import cpw.mods.fml.common.registry.EntityRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.block.Wildlife;
import industries.angelic.mobrewindiceandfire.entity.EntityHippogryphEgg;

/** What the creatures bring along beside themselves. */
final class Creatures {

    private Creatures() {}

    static void register() {
        EntityRegistry.registerModEntity(
            EntityHippogryphEgg.class,
            "hippogryph_egg",
            85,
            MobRewindIceAndFire.instance,
            64,
            10,
            true);
        GameRegistry.registerWorldGenerator(new Wildlife(), 19);
        DisabledMobs.include(Content.hippogryphs, EntityHippogryphEgg.class);
    }
}
