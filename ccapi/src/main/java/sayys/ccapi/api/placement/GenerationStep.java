package sayys.ccapi.api.placement;

/**
 * The steps in which placed features generate, in order, as modern vanilla's {@code GenerationStep.Decoration}.
 *
 * <p>The steps before {@link #UNDERGROUND_STRUCTURES} run before the chunk generator populates a chunk, the others
 * after it and before the {@code IWorldGenerator}s of other mods.</p>
 */
public enum GenerationStep {
    /** Raw changes before anything else, such as small terrain shapes. */
    RAW_GENERATION,
    /** Lakes. */
    LAKES,
    /** Local changes of terrain, such as geodes and icebergs. */
    LOCAL_MODIFICATIONS,
    /** Underground structures. */
    UNDERGROUND_STRUCTURES,
    /** Surface structures. */
    SURFACE_STRUCTURES,
    /** Strongholds. */
    STRONGHOLDS,
    /** Ores and stone blobs. */
    UNDERGROUND_ORES,
    /** Underground decoration, such as dripstone and cave vegetation. */
    UNDERGROUND_DECORATION,
    /** Fluid springs. */
    FLUID_SPRINGS,
    /** Trees, flowers and other vegetation. */
    VEGETAL_DECORATION,
    /** Changes of the top layer, such as freezing water and snow. */
    TOP_LAYER_MODIFICATION;

    /**
     * Tests whether this step runs before the chunk generator populates a chunk.
     *
     * @return {@code true} for the steps before {@link #UNDERGROUND_STRUCTURES}
     */
    public boolean isBeforeStructures() {
        return this.ordinal() < UNDERGROUND_STRUCTURES.ordinal();
    }
}
