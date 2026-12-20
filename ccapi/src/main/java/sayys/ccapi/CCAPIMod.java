package sayys.ccapi;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInterModComms;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.generation.PrimerProcessors;
import sayys.ccapi.platform.biome.DebugCaveBiomes;
import sayys.ccapi.platform.biome.WorldBiomes;
import sayys.ccapi.platform.command.CCAPICommand;
import sayys.ccapi.platform.density.DensityCarver;
import sayys.ccapi.platform.density.MaterialProcessor;
import sayys.ccapi.platform.density.ModernCarving;
import sayys.ccapi.platform.devtools.DevCommand;
import sayys.ccapi.platform.height.GeneratorProfileMessages;
import sayys.ccapi.platform.height.ServerHeights;
import sayys.ccapi.platform.mixin.MixinTargets;
import sayys.ccapi.platform.network.CCAPINetwork;
import sayys.ccapi.platform.policy.PolicyManager;
import sayys.ccapi.platform.registry.Registries;
import sayys.ccapi.platform.underground.FeatureToggles;

@Mod(modid = Reference.MOD_ID, name = Reference.MOD_NAME, version = Reference.VERSION)
public class CCAPIMod {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        CCAPINetwork.register();
        FeatureToggles.register();
        DebugCaveBiomes.registerIfEnabled();

        PrimerProcessors.register(
            new ResourceLocation(Reference.MOD_ID, "material_rules"),
            PrimerProcessors.Phase.STRATA,
            Dimensions.matching(MaterialProcessor.INSTANCE::appliesTo),
            PrimerProcessors.Height.EVERY_HEIGHT,
            MaterialProcessor.INSTANCE
        );
        PrimerProcessors.register(
            new ResourceLocation(Reference.MOD_ID, "underground_density"),
            PrimerProcessors.Phase.CARVERS,
            Dimensions.matching(DensityCarver.INSTANCE::appliesTo),
            PrimerProcessors.Height.EVERY_HEIGHT,
            DensityCarver.INSTANCE
        );
        PrimerProcessors.register(
            new ResourceLocation(Reference.MOD_ID, "modern_carvers"),
            PrimerProcessors.Phase.CARVERS,
            Dimensions.matching(ModernCarving.INSTANCE::appliesTo),
            PrimerProcessors.Height.EVERY_HEIGHT,
            ModernCarving.INSTANCE
        );
    }

    @Mod.EventHandler
    public void receiveMessages(FMLInterModComms.IMCEvent event) {
        GeneratorProfileMessages.receive(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        MixinTargets.verifyIfEnabled();
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        PolicyManager.prepare();
    }

    @Mod.EventHandler
    public void serverAboutToStart(FMLServerAboutToStartEvent event) {
        Registries.closeAll();
        PolicyManager.load();
        WorldBiomes.warnUnknownDimensions();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CCAPICommand());

        if (Boolean.getBoolean("ccapi.devtools")) {
            event.registerServerCommand(new DevCommand());
        }
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        ServerHeights.reset();
        PolicyManager.reset();
    }
}
