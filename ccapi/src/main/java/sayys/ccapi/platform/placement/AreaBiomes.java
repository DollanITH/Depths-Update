package sayys.ccapi.platform.placement;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.biome.QuartContainer;
import sayys.ccapi.platform.biome.ChunkBiomes;
import sayys.ccapi.platform.biome.ColumnBiomes;

/**
 * The biomes that features populating a chunk can find: those of the chunks they may change, as modern vanilla
 * decorates a chunk with the features of the biomes in the region around it.
 */
final class AreaBiomes {
    private AreaBiomes() {}

    /**
     * Collects the biomes of the populated chunk and its +X, +Z and +XZ neighbours, which hold every position a
     * feature may change ({@link sayys.ccapi.api.placement.WritableArea}).
     *
     * @param world the world
     * @param chunkX the populated chunk's X coordinate
     * @param chunkZ the populated chunk's Z coordinate
     * @return the biomes, or {@code null} if a chunk of the area is not loaded, so that the biomes are unknown
     */
    static @Nullable Set<Biome> around(World world, int chunkX, int chunkZ) {
        return collect(world, chunkX, chunkZ, chunkX + 1, chunkZ + 1);
    }

    /**
     * Collects the biomes of the 3x3 chunks around a chunk, which hold every position its region features may change
     * ({@link sayys.ccapi.api.placement.WritableArea#ofRegion}).
     *
     * @param world the world
     * @param chunkX the decorated chunk's X coordinate
     * @param chunkZ the decorated chunk's Z coordinate
     * @return the biomes, or {@code null} if a chunk of the area is not loaded
     */
    static @Nullable Set<Biome> region(World world, int chunkX, int chunkZ) {
        return collect(world, chunkX - 1, chunkZ - 1, chunkX + 1, chunkZ + 1);
    }

    private static @Nullable Set<Biome> collect(
        World world,
        int minChunkX,
        int minChunkZ,
        int maxChunkX,
        int maxChunkZ
    ) {
        Set<Biome> biomes = new HashSet<>();

        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(x, z);

                if (chunk == null) {
                    return null;
                }

                collect(chunk, biomes);
            }
        }

        return biomes;
    }

    private static void collect(Chunk chunk, Set<Biome> biomes) {
        QuartContainer<Biome>[] sections = ChunkBiomes.sections(chunk);

        if (sections != null) {
            for (QuartContainer<Biome> section : sections) {
                biomes.addAll(section.compactPalette());
            }

            return;
        }

        for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
            for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                biomes.add(ColumnBiomes.get(chunk, x, z));
            }
        }
    }
}
