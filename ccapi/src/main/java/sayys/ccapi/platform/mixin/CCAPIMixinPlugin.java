package sayys.ccapi.platform.mixin;

import java.util.Locale;
import java.util.Set;

import net.minecraft.launchwrapper.Launch;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.mixin.MixinToggles;
import sayys.ccapi.api.mixin.ToggledMixinPlugin;
import sayys.ccapi.platform.config.CCAPIConfig;

/**
 * Plugin of the Caves & Cliffs API Mixin configurations, one per {@link EngineModule}: applies a Mixin
 * only when its module is enabled, the mod it patches is present and its toggle in
 * {@link CCAPIConfig#MIXINS} is enabled.
 */
public class CCAPIMixinPlugin extends ToggledMixinPlugin {
    private static final String CELERITAS = "org.taumc.celeritas.CeleritasVintage";

    /**
     * Mixins of vanilla methods that Celeritas overwrites. Whether they would find their injection points
     * depends on which Mixin applies first, and Celeritas' renderer does not run the methods anyway.
     */
    private static final Set<String> REPLACED_BY_CELERITAS = Set.of("MixinRenderGlobalTerrainBounds");

    /** Mixins of vanilla code that OptiFine rewrites, which would no longer find their injection points. */
    private static final Set<String> REPLACED_BY_OPTIFINE = Set.of(
        "MixinRenderGlobalChunkOffset",
        "MixinRenderGlobalBounds",
        "MixinRenderGlobalTerrainBounds",
        "MixinEntityRenderer",
        "MixinGuiOverlayDebug",
        "MixinRenderGlobalSky"
    );

    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private EngineModule module = EngineModule.HEIGHT;

    @Override
    public void onLoad(String mixinPackage) {
        this.module = EngineModule.ofPackage(mixinPackage);

        if (!this.module.isEnabled()) {
            LOGGER.info("Module '{}' disabled, skipping its Mixins", this.module.name().toLowerCase(Locale.ROOT));
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return this.module.isEnabled() && super.shouldApplyMixin(targetClassName, mixinClassName);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        if (this.module.isEnabled()) {
            super.acceptTargets(myTargets, otherTargets);
        }
    }

    @Override
    protected MixinToggles toggles() {
        return EngineMixins.TOGGLES;
    }

    @Override
    protected boolean isTargetPresent(String mixinClassName) {
        String simpleName = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);

        if (REPLACED_BY_CELERITAS.contains(simpleName) && Launch.classLoader.isClassExist(CELERITAS)) {
            return false;
        }

        if (REPLACED_BY_OPTIFINE.contains(simpleName)) {
            return !Launch.classLoader.isClassExist("optifine.OptiFineForgeTweaker");
        }

        if (mixinClassName.contains(".optifine.")) {
            return Launch.classLoader.isClassExist("optifine.OptiFineForgeTweaker");
        }

        if (mixinClassName.contains(".compat.nothirium.")) {
            return Launch.classLoader.isClassExist("meldexun.nothirium.mc.Nothirium");
        }

        if (mixinClassName.contains(".compat.celeritas.")) {
            return Launch.classLoader.isClassExist(CELERITAS);
        }

        if (mixinClassName.contains(".mod.fluidlogged.")) {
            return Launch.classLoader.isClassExist("git.jbredwards.fluidlogged_api.api.world.IFluidStatePrimer");
        }

        if (mixinClassName.endsWith(".MixinReidChunkPrimer")) {
            return Launch.classLoader.isClassExist("org.dimdev.jeid.JEID");
        }

        if (mixinClassName.contains(".compat.rltweaker.")) {
            return Launch.classLoader.isClassExist("com.charles445.rltweaker.RLTweaker");
        }

        if (mixinClassName.contains(".compat.futuremc.")) {
            return Launch.classLoader.isClassExist("thedarkcolour.futuremc.world.gen.feature.FlowerWorldGen");
        }

        if (mixinClassName.contains(".compat.spongeforge.")) {
            return Launch.classLoader.isClassExist("org.spongepowered.common.SpongeImpl");
        }

        if (mixinClassName.contains(".compat.journeymap.")) {
            return Launch.classLoader.isClassExist("journeymap.client.data.DataCache");
        }

        if (mixinClassName.contains(".compat.extrautils2.")) {
            return Launch.classLoader.isClassExist("com.rwtema.extrautils2.ExtraUtils2");
        }

        if (mixinClassName.contains(".compat.minihud.")) {
            return Launch.classLoader.isClassExist("fi.dy.masa.minihud.event.RenderHandler");
        }

        if (mixinClassName.contains(".compat.worldedit.")) {
            return Launch.classLoader.isClassExist("com.sk89q.worldedit.forge.ForgeWorld");
        }

        if (mixinClassName.contains(".compat.rtg.")) {
            return Launch.classLoader.isClassExist("rtg.world.gen.MapGenCavesRTG");
        }

        if (mixinClassName.contains(".compat.otg.")) {
            return Launch.classLoader.isClassExist("com.pg85.otg.forge.world.ForgeWorld");
        }

        return true;
    }
}
