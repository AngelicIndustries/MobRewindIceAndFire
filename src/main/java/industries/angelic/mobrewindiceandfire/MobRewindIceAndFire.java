package industries.angelic.mobrewindiceandfire;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLInterModComms;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import industries.angelic.mobrewindiceandfire.block.PixieHomes;

@Mod(
    modid = MobRewindIceAndFire.MODID,
    name = "Mob Rewind: Ice and Fire",
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:behavioral;required-after:depensurer@[0.0.1,);required-after:salamander;required-after:gtnhlib;required-after:angellib;required-after:unimixins;after:biomic;after:saltymod",
    customProperties = { @Mod.CustomProperty(k = "license", v = "LGPL-3.0-only"),
        @Mod.CustomProperty(
            k = "issueTrackerUrl",
            v = "https://github.com/AngelicIndustries/MobRewindIceAndFire/issues"),
        @Mod.CustomProperty(k = "iconFile", v = "assets/mobrewindiceandfire/logo.png"),
        @Mod.CustomProperty(k = "backgroundFile", v = "assets/mobrewindiceandfire/background.png") })
public final class MobRewindIceAndFire {

    public static final String MODID = "mobrewindiceandfire";
    public static final String MODGROUP = "industries.angelic";
    public static final Logger LOG = LogManager.getLogger(MODID);
    @Mod.Instance(MODID)
    public static MobRewindIceAndFire instance;
    @SidedProxy(
        clientSide = MODGROUP + "." + MODID + ".ClientProxy",
        serverSide = MODGROUP + "." + MODID + ".CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Config.load(event.getSuggestedConfigurationFile());
        proxy.preInit();
        Content.settle();
    }

    @Mod.EventHandler
    public void messages(FMLInterModComms.IMCEvent event) {
        if (!Content.critterJars) return;
        for (FMLInterModComms.IMCMessage message : event.getMessages()) {
            if (!"adventuraarcanacore".equals(message.getSender())) continue;
            if ("sharedCritterJar".equals(message.key) && message.isItemStackMessage())
                PixieHomes.jar.useSharedJar(message.getItemStackValue());
            if ("critterJar".equals(message.key) && message.isNBTMessage()) PixieHomes.jar.useCritterStyle(
                message.getNBTValue()
                    .getInteger("renderId"));
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        Content.prune();
        Achievements.register();
    }
}
