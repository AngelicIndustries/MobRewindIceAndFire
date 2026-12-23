package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.RenderingRegistry;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmex;
import industries.angelic.mobrewindiceandfire.entity.EntityMyrmexEgg;
import industries.angelic.mobrewindiceandfire.entity.Wingbeat;

public final class MyrmexRenderer extends RenderLiving {

    private final String skin;
    private final CitadelRig adult;
    private static final CitadelRig LARVA = new CompanionModel("MyrmexLarva", 10);
    private static final CitadelRig PUPA = new CompanionModel("MyrmexPupa", 32);

    private MyrmexRenderer(String name, int parts, float shadow) {
        super(name.equals("Egg") ? new CitadelRig("DragonEgg", 4) : new CompanionModel("Myrmex" + name, parts), shadow);
        adult = (CitadelRig) mainModel;
        skin = name.toLowerCase(java.util.Locale.ROOT);
    }

    public static void register() {
        RenderingRegistry
            .registerEntityRenderingHandler(EntityMyrmex.Worker.class, new MyrmexRenderer("Worker", 32, .5F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityMyrmex.Soldier.class, new MyrmexRenderer("Soldier", 32, .6F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityMyrmex.Sentinel.class, new MyrmexRenderer("Sentinel", 37, .65F));
        RenderingRegistry
            .registerEntityRenderingHandler(EntityMyrmex.Queen.class, new MyrmexRenderer("Queen", 36, 1.5F));
        MyrmexRenderer royal = new MyrmexRenderer("Royal", 37, .7F);
        RenderingRegistry.registerEntityRenderingHandler(EntityMyrmex.Royal.class, royal);
        RenderingRegistry.registerEntityRenderingHandler(EntityMyrmex.Swarmer.class, royal);
        RenderingRegistry.registerEntityRenderingHandler(EntityMyrmexEgg.class, new MyrmexRenderer("Egg", 4, .25F));
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity e) {
        boolean jungle;
        String type = skin;
        if (e instanceof EntityMyrmexEgg egg) jungle = egg.jungle();
        else {
            EntityMyrmex m = (EntityMyrmex) e;
            jungle = m.jungle();
            if (m.stage() == 0) type = "larva";
            else if (m.stage() == 1) type = "pupa";
            else if (m.hidden()) type += "_hidden";
        }
        return CreatureRenderer.texture("myrmex/myrmex_" + (jungle ? "jungle_" : "desert_") + type);
    }

    @Override
    protected void preRenderCallback(EntityLivingBase e, float partial) {
        if (e instanceof EntityMyrmex m) {
            mainModel = m.stage() == 0 ? LARVA : m.stage() == 1 ? PUPA : adult;
            float scale = m.caste.scale * (m.stage() == 0 ? .5F : m.stage() == 1 ? 2F / 3 : 1);
            shadowSize = m.width * .5F;
            GL11.glTranslatef(0, -Wingbeat.lift(m, partial), 0);
            GL11.glScalef(scale, scale, scale);
        }
    }
}
