package sayys.ccapi.platform.registry;

import java.util.List;

/**
 * The registries of the running game, one of each, behind the public classes of the API. Caves &amp; Cliffs API
 * closes them all before a server loads its worlds.
 */
public final class Registries {
    public static final PrimerProcessorRegistry PRIMER_PROCESSORS = new PrimerProcessorRegistry();
    public static final GeneratorProfileRegistry GENERATOR_PROFILES = new GeneratorProfileRegistry();
    public static final HeightLayoutProviderRegistry HEIGHT_LAYOUT_PROVIDERS = new HeightLayoutProviderRegistry();
    public static final CaveBiomeRegistry CAVE_BIOMES = new CaveBiomeRegistry();
    public static final DensityRegistry UNDERGROUND_DENSITY = new DensityRegistry();
    public static final Biomes3DRegistry BIOMES_3D = new Biomes3DRegistry();
    public static final BiomeOverlayRegistry BIOME_OVERLAYS = new BiomeOverlayRegistry();
    public static final PlacedFeatureRegistry PLACED_FEATURES = new PlacedFeatureRegistry();
    public static final CarverRegistry CARVERS = new CarverRegistry();
    public static final CarvingGuardRegistry CARVING_GUARDS = new CarvingGuardRegistry();
    public static final MaterialRuleRegistry MATERIAL_RULES = new MaterialRuleRegistry();
    public static final HostStoneRegistry HOST_STONES = new HostStoneRegistry();
    public static final BaseStoneRegistry BASE_STONES = new BaseStoneRegistry();
    public static final PolicyKeyRegistry POLICY_KEYS = new PolicyKeyRegistry();
    public static final PolicyLayers POLICIES = new PolicyLayers();
    public static final ValueSets VALUE_SETS = new ValueSets();

    private Registries() {}

    /**
     * Returns every registry, in the order they close.
     *
     * @return the registries
     */
    public static List<Registry> all() {
        return List.of(
            PRIMER_PROCESSORS,
            GENERATOR_PROFILES,
            HEIGHT_LAYOUT_PROVIDERS,
            CAVE_BIOMES,
            UNDERGROUND_DENSITY,
            BIOMES_3D,
            BIOME_OVERLAYS,
            PLACED_FEATURES,
            CARVERS,
            CARVING_GUARDS,
            MATERIAL_RULES,
            HOST_STONES,
            BASE_STONES,
            POLICY_KEYS,
            POLICIES
        );
    }

    /**
     * Closes every registry and resolves the names of the block and biome sets made so far, before a server loads
     * its worlds, once every block, biome and dictionary entry exists.
     */
    public static void closeAll() {
        all().forEach(Registry::close);
        VALUE_SETS.resolveAll();
    }
}
