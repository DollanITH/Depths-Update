package sayys.ccapi.api.biome;

import java.util.Collection;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * Replaces biomes after a dimension's biome source has chosen them, for biomes that follow a mod's own shape rather
 * than the climate, such as the course of an underground river.
 *
 * <p>Register overlays with {@link BiomeOverlays}. They apply only in dimensions with 3D biomes ({@link Biomes3D}).</p>
 */
public interface BiomeOverlay {
    /**
     * Returns the overlay of one chunk's quarts. Asked at most once per chunk and resolver, so it may do the work of
     * the whole chunk at once.
     *
     * @return the overlay, or {@code null} if it keeps every quart of the chunk
     */
    @Nullable
    ChunkOverlay forChunk(World world, int chunkX, int chunkZ);

    /** Returns the biomes the overlay may place in a world, so that they count among its possible biomes. */
    Collection<Biome> biomes(World world);

    /** The overlay of one chunk's quarts. */
    @FunctionalInterface
    interface ChunkOverlay {
        /**
         * Returns the biome of a quart of the chunk.
         *
         * @param chosen the biome the source and the overlays before this one chose
         * @return the biome, or {@code null} to keep the chosen one
         */
        @Nullable
        Biome biomeAt(int quartX, int quartY, int quartZ, Biome chosen);
    }
}
