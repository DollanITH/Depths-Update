package sayys.ccapi.platform.biome;

import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.BiomeSource;

/**
 * 3D biome state attached to every world by the biomes module.
 */
public interface BiomeState {
    /**
     * Tests whether the world uses 3D biomes.
     *
     * @return {@code true} if enabled
     */
    boolean ccapi$biomes3d();

    /**
     * Returns the seed of the per-block biome zoom.
     *
     * @return the hashed world seed
     */
    long ccapi$biomeZoomSeed();

    /**
     * Sets the 3D biome state.
     *
     * @param enabled whether the world uses 3D biomes
     * @param zoomSeed the seed of the per-block biome zoom
     */
    void ccapi$setBiomes3d(boolean enabled, long zoomSeed);

    /**
     * Returns the biome source, once created.
     *
     * @return the source, or {@code null}
     */
    @Nullable
    BiomeSource ccapi$biomeSource();

    /**
     * Sets the biome source.
     *
     * @param source the source
     */
    void ccapi$setBiomeSource(BiomeSource source);
}
