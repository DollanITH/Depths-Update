package sayys.ccapi.platform.biome;

import java.util.Arrays;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.biome.BiomeManager;

/**
 * Block-level lookup of 3D biomes through the modern per-block zoom.
 */
public final class BiomeLookup {
    private BiomeLookup() {}

    /**
     * Finds chunks for quarts the zoom reaches outside the queried chunk.
     */
    @FunctionalInterface
    public interface ChunkLookup {
        /**
         * Returns a chunk if it is available.
         *
         * @param chunkX the chunk X coordinate
         * @param chunkZ the chunk Z coordinate
         * @return the chunk, or {@code null}
         */
        @Nullable
        Chunk get(int chunkX, int chunkZ);
    }

    /**
     * Looks up the biome of a block in a chunk with 3D biomes. Quarts come from the chunk, from neighbours
     * found by {@code neighbours}, and otherwise from the chunk's nearest own quart.
     *
     * @param chunk the chunk containing {@code pos}
     * @param pos the block position
     * @param neighbours finds neighbouring chunks
     * @return the biome
     */
    public static Biome getBiome(Chunk chunk, BlockPos pos, ChunkLookup neighbours) {
        return new BiomeManager(resolver(chunk, neighbours), WorldBiomes.zoomSeed(chunk.getWorld())).getBiome(pos);
    }

    private static BiomeResolver resolver(Chunk chunk, ChunkLookup neighbours) {
        return (quartX, quartY, quartZ) -> {
            int chunkX = QuartPos.toSection(quartX);
            int chunkZ = QuartPos.toSection(quartZ);

            if (chunkX != chunk.x || chunkZ != chunk.z) {
                Chunk neighbour = neighbours.get(chunkX, chunkZ);
                Biome stored = neighbour == null ? null : ChunkBiomes.getNoiseBiome(neighbour, quartX, quartY, quartZ);

                if (stored != null) {
                    return stored;
                }
            }

            return ownQuart(chunk, quartX, quartY, quartZ);
        };
    }

    /**
     * Looks up the biomes of every block of a section, for renderers that copy sections to mesh them off the
     * main thread. Sections whose zoom can only reach one biome are filled without per-block lookups.
     *
     * @param chunk the chunk with 3D biomes
     * @param sectionY the section Y coordinate
     * @param neighbours finds neighbouring chunks
     * @return the biomes, indexed {@code y << 8 | z << 4 | x}
     */
    public static Biome[] blockBiomes(Chunk chunk, int sectionY, ChunkLookup neighbours) {
        Biome[] biomes = new Biome[SectionPos.SECTION_BLOCK_COUNT];
        int minQuartX = QuartPos.fromSection(chunk.x);
        int minQuartY = QuartPos.fromSection(sectionY);
        int minQuartZ = QuartPos.fromSection(chunk.z);
        BiomeResolver resolver = resolver(chunk, neighbours);
        Biome uniform = resolver.getNoiseBiome(minQuartX, minQuartY, minQuartZ);

        // The zoom of a block reaches the quarts one step around its own.
        for (int quartY = minQuartY - 1; quartY <= minQuartY + QuartPos.SECTION_SIZE && uniform != null; quartY++) {
            for (int quartZ = minQuartZ - 1; quartZ <= minQuartZ + QuartPos.SECTION_SIZE && uniform != null; quartZ++) {
                for (int quartX = minQuartX - 1; quartX <= minQuartX + QuartPos.SECTION_SIZE
                    && uniform != null; quartX++) {
                    if (resolver.getNoiseBiome(quartX, quartY, quartZ) != uniform) {
                        uniform = null;
                    }
                }
            }
        }

        if (uniform != null) {
            Arrays.fill(biomes, uniform);

            return biomes;
        }

        BiomeManager manager = new BiomeManager(resolver, WorldBiomes.zoomSeed(chunk.getWorld()));
        int minX = SectionPos.sectionToBlockCoord(chunk.x);
        int minY = SectionPos.sectionToBlockCoord(sectionY);
        int minZ = SectionPos.sectionToBlockCoord(chunk.z);

        for (int y = 0; y < SectionPos.SECTION_SIZE; y++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                    biomes[y << 8 | z << 4 | x] = manager.getBiome(minX + x, minY + y, minZ + z);
                }
            }
        }

        return biomes;
    }

    /**
     * Looks up the biome of a block in an unloaded chunk of a server world, from the biome source.
     *
     * @param world the server world using 3D biomes
     * @param pos the block position
     * @return the biome
     */
    public static Biome getUnloadedBiome(WorldServer world, BlockPos pos) {
        return new BiomeManager(WorldBiomes.source(world).createResolver(), WorldBiomes.zoomSeed(world)).getBiome(pos);
    }

    /**
     * Finds loaded chunks of a world without generating or loading any.
     *
     * @param world the world
     * @return the lookup
     */
    public static ChunkLookup loaded(World world) {
        return (chunkX, chunkZ) -> {
            try {
                return world.getChunkProvider().getLoadedChunk(chunkX, chunkZ);
            } catch (RuntimeException e) {
                return null;
            }
        };
    }

    /**
     * Returns the stored quart of the chunk nearest to the given quart, or its 2D column biome while quarts
     * are not set, for example on a client before the chunk data arrived.
     */
    private static Biome ownQuart(Chunk chunk, int quartX, int quartY, int quartZ) {
        int minQuartX = QuartPos.fromSection(chunk.x);
        int minQuartZ = QuartPos.fromSection(chunk.z);
        int clampedX = Math.clamp(quartX, minQuartX, minQuartX + QuartPos.SECTION_SIZE - 1);
        int clampedZ = Math.clamp(quartZ, minQuartZ, minQuartZ + QuartPos.SECTION_SIZE - 1);
        Biome stored = ChunkBiomes.getNoiseBiome(chunk, clampedX, quartY, clampedZ);

        if (stored != null) {
            return stored;
        }

        return ColumnBiomes.get(
            chunk,
            QuartPos.toBlock(clampedX - minQuartX) + 2,
            QuartPos.toBlock(clampedZ - minQuartZ) + 2
        );
    }
}
