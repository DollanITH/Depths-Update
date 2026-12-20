package sayys.ccapi.api.biome;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;

import sayys.ccapi.api.height.QuartPos;

/** Biome source over any 1.12.2 {@link BiomeProvider}: every quart of a column takes the column's biome. */
public final class LegacyBiomeSource extends BiomeSource {
    private static final int CACHED_CHUNKS = 1024;
    private static final float DEFAULT_LOAD_FACTOR = 0.75F;

    private final BiomeProvider provider;

    /** The 1:4 maps of recently used chunks, as vanilla's {@code BiomeCache} keeps them. */
    private final Map<Long, Biome[]> chunkAreas = new LinkedHashMap<>(CACHED_CHUNKS, DEFAULT_LOAD_FACTOR, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Biome[]> eldest) {
            return this.size() > CACHED_CHUNKS;
        }
    };

    /** Creates a source. */
    public LegacyBiomeSource(BiomeProvider provider) {
        this.provider = Objects.requireNonNull(provider, "provider");
    }

    /** Returns the wrapped provider. */
    public BiomeProvider provider() {
        return this.provider;
    }

    @Override
    protected Stream<Biome> collectPossibleBiomes() {
        return StreamSupport.stream(Biome.REGISTRY.spliterator(), false);
    }

    @Override
    public BiomeResolver createResolver() {
        return (quartX, quartY, quartZ) -> this.cachedQuart(quartX, quartZ);
    }

    @Override
    public BiomeResolver createResolverForChunk(
        int minQuartX,
        int minQuartY,
        int minQuartZ,
        int quartSizeX,
        int quartSizeY,
        int quartSizeZ
    ) {
        Biome[] area = this.provider.getBiomesForGeneration(null, minQuartX, minQuartZ, quartSizeX, quartSizeZ);
        BiomeResolver fallback = this.createResolver();

        return (quartX, quartY, quartZ) -> {
            int localX = quartX - minQuartX;
            int localZ = quartZ - minQuartZ;

            if (localX < 0 || localX >= quartSizeX || localZ < 0 || localZ >= quartSizeZ) {
                return fallback.getNoiseBiome(quartX, quartY, quartZ);
            }

            return area[localZ * quartSizeX + localX];
        };
    }

    private synchronized Biome cachedQuart(int quartX, int quartZ) {
        int chunkX = QuartPos.toSection(quartX);
        int chunkZ = QuartPos.toSection(quartZ);
        int minQuartX = QuartPos.fromSection(chunkX);
        int minQuartZ = QuartPos.fromSection(chunkZ);
        Biome[] area = this.chunkAreas.computeIfAbsent(
            ChunkPos.asLong(chunkX, chunkZ),
            key -> this.provider.getBiomesForGeneration(
                null,
                minQuartX,
                minQuartZ,
                QuartPos.SECTION_SIZE,
                QuartPos.SECTION_SIZE
            )
        );

        return area[(quartZ - minQuartZ) * QuartPos.SECTION_SIZE + quartX - minQuartX];
    }
}
