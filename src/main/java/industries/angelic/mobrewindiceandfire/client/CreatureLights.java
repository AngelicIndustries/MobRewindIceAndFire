package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.entity.Entity;

import com.gtnewhorizons.angelica.dynamiclights.config.EntityLightConfig;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;
import industries.angelic.mobrewindiceandfire.entity.EntityCockatrice;
import industries.angelic.mobrewindiceandfire.entity.EntityGhost;
import industries.angelic.mobrewindiceandfire.entity.EntityHydra;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;
import industries.angelic.mobrewindiceandfire.entity.EntityPixie;
import industries.angelic.mobrewindiceandfire.entity.EntityTroll;

@SideOnly(Side.CLIENT)
public final class CreatureLights {

    // Angelica's moving sources use one nibble per channel, in RGB order.
    private static final int[] EYES = { 0x720, 0x710, 0x770, 0x750, 0x037, 0x067, 0x607, 0x076, 0x507, 0x337, 0x047,
        0x607 };
    private static final int[] BREATH = { 0xf61, 0x4cf, 0xb5f };
    private static final int[] SPIRIT = { 0x777, 0x357, 0x275 };
    private static final boolean AVAILABLE = CreatureLights.class
        .getResource("/com/gtnewhorizons/angelica/dynamiclights/config/EntityLightConfig.class") != null;

    private CreatureLights() {}

    public static int level(int rgb) {
        return Math.max(rgb >> 8, Math.max(rgb >> 4 & 15, rgb & 15));
    }

    public static int color(Entity e) {
        if (!Content.coloredLights || !AVAILABLE
            || !e.isEntityAlive()
            || !EntityLightConfig.isEntityTypeEnabled(e.getClass())) return 0;
        if (e.isBurning()) return 0xfff;
        if (e.isInvisible()) return 0;
        if (e instanceof EntityIafDragon dragon) {
            if (dragon.asleep()) return 0;
            return dragon.breathing() ? BREATH[dragon.element.ordinal()] : EYES[dragon.colorIndex()];
        }
        if (e instanceof EntityPixie pixie) return PixieHomes.pixieLight(pixie.variant());
        if (e instanceof EntityGhost ghost) {
            if (ghost.color() < 0) return 0;
            int rgb = SPIRIT[ghost.color()], alpha = 100 - ghost.fade();
            return ((rgb >> 8) * alpha / 100 << 8) | ((rgb >> 4 & 15) * alpha / 100 << 4) | ((rgb & 15) * alpha / 100);
        }
        if (e instanceof EntityCockatrice bird) return bird.gazeTarget() < 0 ? 0 : 0x9a2;
        if (e instanceof EntityHydra) return 0x761;
        if (e instanceof EntityTroll troll) return troll.variant() == 1 ? 0x256 : 0x652;
        return 0x066; // Dread eyes and Lich skulls
    }
}
