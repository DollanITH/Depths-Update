package sayys.ccapi.platform.mixin;

import java.util.EnumSet;
import java.util.Set;

import sayys.ccapi.platform.config.CCAPIConfig;

/**
 * Modules of Caves & Cliffs API, each with its own Mixin configuration. A disabled module applies
 * none of its Mixins. No module needs another: what a feature needs is in {@link EngineRequirements}.
 */
public enum EngineModule {
    /** Storage, I/O, network, lighting, gameplay bounds and client rendering of extended heights. */
    HEIGHT("sayys.ccapi.mixin.height"),
    /**
     * The underground of new chunks: primer processors and underground density, and below {@code y = 0} the depth fill
     * and the vanilla carvers. Without {@link #HEIGHT} it works at vanilla height.
     */
    GENERATION("sayys.ccapi.mixin.generation"),
    /** Renderers and other mods. */
    COMPAT("sayys.ccapi.mixin.compat"),
    /** 3D biomes: storage, saving, network and per-block lookup. */
    BIOMES("sayys.ccapi.mixin.biome"),
    /** Placement of registered features and ores in registered host stones. */
    PLACEMENT("sayys.ccapi.mixin.placement");

    private static volatile Set<EngineModule> enabled;

    private final String mixinPackage;

    EngineModule(String mixinPackage) {
        this.mixinPackage = mixinPackage;
    }

    /**
     * Returns the package of the module's Mixin configuration.
     *
     * @return the package name
     */
    public String mixinPackage() {
        return this.mixinPackage;
    }

    /**
     * Returns the module whose Mixin configuration uses the given package.
     *
     * @param mixinPackage the package of a Mixin configuration
     * @return the module
     * @throws IllegalArgumentException if no module uses the package
     */
    public static EngineModule ofPackage(String mixinPackage) {
        for (EngineModule module : values()) {
            if (module.mixinPackage.equals(mixinPackage)) {
                return module;
            }
        }

        throw new IllegalArgumentException("No module uses the Mixin package " + mixinPackage);
    }

    /**
     * Tests whether this module is enabled in {@link CCAPIConfig#MODULES}.
     *
     * @return {@code true} if the module's Mixins apply
     */
    public boolean isEnabled() {
        Set<EngineModule> modules = enabled;

        if (modules == null) {
            modules = resolve(CCAPIConfig.MODULES);
            enabled = modules;
        }

        return modules.contains(this);
    }

    /**
     * Resolves the enabled modules of a configuration: those switched on.
     *
     * @param config the module settings
     * @return the enabled modules
     */
    public static Set<EngineModule> resolve(CCAPIConfig.Modules config) {
        Set<EngineModule> modules = EnumSet.noneOf(EngineModule.class);

        if (config.height) {
            modules.add(HEIGHT);
        }

        if (config.generation) {
            modules.add(GENERATION);
        }

        if (config.compat) {
            modules.add(COMPAT);
        }

        if (config.biomes) {
            modules.add(BIOMES);
        }

        if (config.placement) {
            modules.add(PLACEMENT);
        }

        return Set.copyOf(modules);
    }
}
