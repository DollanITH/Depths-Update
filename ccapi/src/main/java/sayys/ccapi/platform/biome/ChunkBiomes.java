package sayys.ccapi.platform.biome;

import net.minecraft.block.material.Material;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.api.biome.ChunkTerrain;
import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.biome.BiomeManager;
import sayys.ccapi.core.biome.QuartContainer;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Reads and fills the quart biomes of chunks.
 */
public final class ChunkBiomes {
    private static final int QUART_MASK = QuartPos.SECTION_SIZE - 1;

    private ChunkBiomes() {}

    /**
     * Returns the quart biome containers of a chunk.
     *
     * @param chunk the chunk
     * @return the containers in height order, or {@code null} without 3D biomes
     */
    public static QuartContainer<Biome> @Nullable [] sections(Chunk chunk) {
        return chunk instanceof ChunkBiomeHolder holder ? holder.ccapi$biomeSections() : null;
    }

    /**
     * Returns the stored biome of a quart of a chunk. The quart Y coordinate is clamped to the world's height,
     * like modern {@code ChunkAccess#getNoiseBiome}.
     *
     * @param chunk the chunk
     * @param quartX the quart X coordinate, only its position within the chunk is used
     * @param quartY the quart Y coordinate
     * @param quartZ the quart Z coordinate, only its position within the chunk is used
     * @return the biome, or {@code null} without 3D biomes or if the quart is not set yet
     */
    public static @Nullable Biome getNoiseBiome(Chunk chunk, int quartX, int quartY, int quartZ) {
        QuartContainer<Biome>[] sections = sections(chunk);

        if (sections == null) {
            return null;
        }

        HeightContext height = HeightManager.get(chunk.getWorld());
        int minQuartY = QuartPos.fromBlock(height.minY());
        int clampedQuartY = Math.clamp(quartY, minQuartY, minQuartY + QuartPos.fromBlock(height.height()) - 1);
        QuartContainer<Biome> section = sections[QuartPos.toSection(clampedQuartY) - height.minSection()];

        return section.get(quartX & QUART_MASK, clampedQuartY & QUART_MASK, quartZ & QUART_MASK);
    }

    /**
     * Fills all quarts of a chunk from a resolver, like modern {@code ChunkAccess#fillBiomesFromNoise}.
     *
     * @param chunk the chunk
     * @param resolver the resolver
     */
    public static void fill(Chunk chunk, BiomeResolver resolver) {
        QuartContainer<Biome>[] sections = sections(chunk);

        if (sections == null) {
            return;
        }

        HeightContext height = HeightManager.get(chunk.getWorld());
        int minQuartX = QuartPos.fromSection(chunk.x);
        int minQuartZ = QuartPos.fromSection(chunk.z);

        for (int index = 0; index < sections.length; index++) {
            int minQuartY = QuartPos.fromSection(height.minSection() + index);

            for (int y = 0; y < QuartContainer.EDGE; y++) {
                for (int z = 0; z < QuartContainer.EDGE; z++) {
                    for (int x = 0; x < QuartContainer.EDGE; x++) {
                        sections[index].set(
                            x,
                            y,
                            z,
                            resolver.getNoiseBiome(minQuartX + x, minQuartY + y, minQuartZ + z)
                        );
                    }
                }
            }
        }
    }

    /**
     * Sets unset quarts of a chunk to the 2D biome of the column at the quart's center, as modern vanilla did
     * when upgrading 2D biomes.
     *
     * @param chunk the chunk
     */
    public static void fillUnsetFromColumns(Chunk chunk) {
        QuartContainer<Biome>[] sections = sections(chunk);

        if (sections == null) {
            return;
        }

        Biome[] columns = ColumnBiomes.getAll(chunk);

        for (QuartContainer<Biome> section : sections) {
            for (int y = 0; y < QuartContainer.EDGE; y++) {
                for (int z = 0; z < QuartContainer.EDGE; z++) {
                    for (int x = 0; x < QuartContainer.EDGE; x++) {
                        if (section.get(x, y, z) == null) {
                            section.set(x, y, z, columns[(QuartPos.toBlock(z) + 2) << 4 | QuartPos.toBlock(x) + 2]);
                        }
                    }
                }
            }
        }
    }

    /**
     * Returns the terrain of a chunk as biome sources see it, with column surfaces scanned on first use.
     *
     * @param chunk the chunk
     * @return the terrain
     */
    public static ChunkTerrain terrain(Chunk chunk) {
        return new ChunkTerrainView(chunk, HeightManager.get(chunk.getWorld()));
    }

    /**
     * Fills the quarts of a newly generated chunk from its world's biome source and sets its 2D biome array to
     * the surface biomes.
     *
     * @param chunk the newly generated chunk of a world using 3D biomes
     */
    public static void generate(Chunk chunk) {
        World world = chunk.getWorld();
        BiomeSource source = WorldBiomes.source(world);

        fill(chunk, source.createResolverForChunk(terrain(chunk)));
        writeSurfaceBiomes(chunk, source.createResolver());
    }

    /**
     * Sets the 2D biome array of a chunk to the biome at the topmost block of each column, looked up through
     * the per-block zoom, so that code reading the array sees what players see at the surface. Quarts outside
     * the chunk come from {@code outside}.
     *
     * @param chunk the chunk with filled quarts
     * @param outside the resolver for quarts of neighbouring chunks
     */
    public static void writeSurfaceBiomes(Chunk chunk, BiomeResolver outside) {
        int chunkX = chunk.x;
        int chunkZ = chunk.z;
        BiomeManager manager = new BiomeManager((quartX, quartY, quartZ) -> {
            if (QuartPos.toSection(quartX) == chunkX && QuartPos.toSection(quartZ) == chunkZ) {
                Biome stored = getNoiseBiome(chunk, quartX, quartY, quartZ);

                if (stored != null) {
                    return stored;
                }
            }

            return outside.getNoiseBiome(quartX, quartY, quartZ);
        }, WorldBiomes.zoomSeed(chunk.getWorld()));

        int minY = HeightManager.get(chunk.getWorld()).minY();
        int topY = chunk.getTopFilledSegment() + SectionPos.SECTION_MAX_INDEX;

        for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
            for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                int y = topY;

                while (y > minY && chunk.getBlockState(x, y, z).getMaterial() == Material.AIR) {
                    y--;
                }

                ColumnBiomes.set(
                    chunk,
                    x,
                    z,
                    manager.getBiome(
                        SectionPos.sectionToBlockCoord(chunkX) + x,
                        y,
                        SectionPos.sectionToBlockCoord(chunkZ) + z
                    )
                );
            }
        }
    }
}
