package sayys.ccapi.api.biome;

import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.common.base.Suppliers;
import net.minecraft.world.biome.Biome;

import sayys.ccapi.api.height.QuartPos;

/**
 * Supplies the biomes of a dimension at quart resolution.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.biome.BiomeSource}, with {@link Biome} in place of
 * {@code Holder<Biome>} and without climate samplers.</p>
 */
public abstract class BiomeSource {
    private final Supplier<Set<Biome>> possibleBiomes = Suppliers.memoize(
        () -> this.collectPossibleBiomes().distinct().collect(Collectors.toUnmodifiableSet())
    );

    /** Creates a source. */
    protected BiomeSource() {}

    /**
     * Lists every biome this source can return.
     *
     * @return the biomes, possibly with duplicates
     */
    protected abstract Stream<Biome> collectPossibleBiomes();

    /** Returns every biome this source can return. */
    public Set<Biome> possibleBiomes() {
        return this.possibleBiomes.get();
    }

    /** Creates a resolver for any quart. */
    public abstract BiomeResolver createResolver();

    /**
     * Creates a resolver for the quarts of a box, typically one chunk, so that a source can compute the box
     * in one go. Quarts outside the box are still answered.
     *
     * @param minQuartX the lowest quart X coordinate of the box
     * @param minQuartY the lowest quart Y coordinate of the box
     * @param minQuartZ the lowest quart Z coordinate of the box
     * @param quartSizeX the size of the box along X, in quarts
     * @param quartSizeY the size of the box along Y, in quarts
     * @param quartSizeZ the size of the box along Z, in quarts
     */
    public BiomeResolver createResolverForChunk(
        int minQuartX,
        int minQuartY,
        int minQuartZ,
        int quartSizeX,
        int quartSizeY,
        int quartSizeZ
    ) {
        return this.createResolver();
    }

    /**
     * Creates a resolver for a generated chunk whose biomes are being filled. Override it to place biomes by the
     * terrain, such as by the depth below the surface.
     */
    public BiomeResolver createResolverForChunk(ChunkTerrain terrain) {
        return this.createResolverForChunk(
            QuartPos.fromSection(terrain.chunkX()),
            QuartPos.fromBlock(terrain.minY()),
            QuartPos.fromSection(terrain.chunkZ()),
            QuartPos.SECTION_SIZE,
            QuartPos.fromBlock(terrain.height()),
            QuartPos.SECTION_SIZE
        );
    }
}
