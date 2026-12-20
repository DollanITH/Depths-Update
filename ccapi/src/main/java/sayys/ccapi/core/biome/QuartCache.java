package sayys.ccapi.core.biome;

import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.api.height.SectionPos;

/**
 * The quart biomes the blocks of one chunk look up, each asked of another resolver once.
 *
 * <p>{@link BiomeManager} chooses among the quarts around a block, so the blocks of a chunk reach one quart beyond it
 * on every side. Quarts farther away go to the other resolver every time.</p>
 */
public final class QuartCache implements BiomeResolver {
    private static final int MARGIN = 1;
    private static final int WIDTH = QuartPos.SECTION_SIZE + 2 * MARGIN;
    private static final byte ALIKE = 1;
    private static final byte MIXED = 2;

    private final BiomeResolver source;
    private final int minQuartX;
    private final int minQuartY;
    private final int minQuartZ;
    private final Biome[] biomes;
    /** Whether the eight quarts from each quart upwards are alike or mixed; 0 until asked. */
    private final byte[] corners;

    /**
     * Creates the cache of a chunk.
     *
     * @param source the quart biomes; the same quart must always give the same biome
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param minY the lowest block Y of the chunk
     * @param maxY the highest block Y of the chunk
     */
    public QuartCache(BiomeResolver source, int chunkX, int chunkZ, int minY, int maxY) {
        this.source = source;
        this.minQuartX = QuartPos.fromBlock(SectionPos.sectionToBlockCoord(chunkX)) - MARGIN;
        this.minQuartY = QuartPos.fromBlock(minY) - MARGIN;
        this.minQuartZ = QuartPos.fromBlock(SectionPos.sectionToBlockCoord(chunkZ)) - MARGIN;
        this.biomes = new Biome[WIDTH * WIDTH * (QuartPos.fromBlock(maxY) + MARGIN - this.minQuartY + 1)];
        this.corners = new byte[this.biomes.length];
    }

    @Override
    public Biome getNoiseBiome(int quartX, int quartY, int quartZ) {
        int x = quartX - this.minQuartX;
        int z = quartZ - this.minQuartZ;
        int index = ((quartY - this.minQuartY) * WIDTH + z) * WIDTH + x;

        if (x < 0 || x >= WIDTH || z < 0 || z >= WIDTH || index < 0 || index >= this.biomes.length) {
            return this.source.getNoiseBiome(quartX, quartY, quartZ);
        }

        Biome biome = this.biomes[index];

        if (biome == null) {
            biome = this.source.getNoiseBiome(quartX, quartY, quartZ);
            this.biomes[index] = biome;
        }

        return biome;
    }

    /**
     * Returns the biome of a block of the chunk where the eight quarts {@link BiomeManager#getBiome(int, int, int)}
     * chooses among are all alike, which spares its jitter.
     *
     * @param x the block X coordinate
     * @param y the block Y coordinate
     * @param z the block Z coordinate
     * @return the biome, or {@code null} where the quarts differ
     */
    public @Nullable Biome commonBiome(int x, int y, int z) {
        int quartX = QuartPos.fromBlock(x - BiomeManager.CORNER_OFFSET);
        int quartY = QuartPos.fromBlock(y - BiomeManager.CORNER_OFFSET);
        int quartZ = QuartPos.fromBlock(z - BiomeManager.CORNER_OFFSET);
        int index = ((quartY - this.minQuartY) * WIDTH + quartZ - this.minQuartZ) * WIDTH + quartX - this.minQuartX;
        Biome biome = this.getNoiseBiome(quartX, quartY, quartZ);

        if (this.corners[index] == 0) {
            this.corners[index] = this.areCornersAlike(quartX, quartY, quartZ, biome) ? ALIKE : MIXED;
        }

        return this.corners[index] == ALIKE ? biome : null;
    }

    private boolean areCornersAlike(int quartX, int quartY, int quartZ, Biome biome) {
        for (int corner = 1; corner < 8; corner++) {
            if (this.getNoiseBiome(
                quartX + (corner >> 2),
                quartY + (corner >> 1 & 1),
                quartZ + (corner & 1)
            ) != biome) {
                return false;
            }
        }

        return true;
    }
}
