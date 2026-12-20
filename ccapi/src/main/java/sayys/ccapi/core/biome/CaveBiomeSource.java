package sayys.ccapi.core.biome;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;

import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.api.biome.CaveBiomes;
import sayys.ccapi.api.biome.ChunkTerrain;
import sayys.ccapi.api.biome.ClassicClimate;
import sayys.ccapi.api.biome.Climate;
import sayys.ccapi.api.height.QuartPos;

/**
 * Places cave biomes below the biomes of another source, by the climate of {@link ClassicClimate} and the depth
 * below the terrain's surface, choosing per quart the nearest parameter point as modern vanilla does.
 *
 * <p>The wrapped source stands for the surface biomes as two points, at depth {@code 0} and {@code 1} with every
 * other parameter at full range, listed first so that ties keep the wrapped biome.</p>
 */
public final class CaveBiomeSource extends BiomeSource {
    private static final Object SURFACE = new Object();

    private final BiomeSource wrapped;
    private final ClassicClimate climate;
    private final List<Climate.Entry<Biome>> caveBiomes;
    private final Climate.ParameterList<Object> parameters;
    private final Map<Biome, Predicate<Biome>> surfaceConditions;
    private final float defaultSurfaceY;

    /**
     * Creates the layer.
     *
     * @param wrapped the source of the surface biomes
     * @param climate the climate
     * @param caveBiomes the cave biomes at their points
     * @param surfaceConditions the surface biomes that cave biomes with a condition generate under
     * @param defaultSurfaceY the surface assumed where no terrain is at hand, typically the sea level
     */
    public CaveBiomeSource(
        BiomeSource wrapped,
        ClassicClimate climate,
        List<Climate.Entry<Biome>> caveBiomes,
        Map<Biome, ? extends Predicate<Biome>> surfaceConditions,
        float defaultSurfaceY
    ) {
        this.wrapped = wrapped;
        this.climate = climate;
        this.caveBiomes = List.copyOf(caveBiomes);
        this.surfaceConditions = Map.copyOf(surfaceConditions);
        this.defaultSurfaceY = defaultSurfaceY;

        List<Climate.Entry<Object>> entries = new ArrayList<>();
        entries.add(new Climate.Entry<>(surfacePoint(0.0F), SURFACE));
        entries.add(new Climate.Entry<>(surfacePoint(1.0F), SURFACE));

        for (Climate.Entry<Biome> entry : this.caveBiomes) {
            entries.add(new Climate.Entry<>(entry.parameters(), entry.value()));
        }

        this.parameters = new Climate.ParameterList<>(entries);
    }

    private static Climate.ParameterPoint surfacePoint(float depth) {
        Climate.Parameter full = CaveBiomes.FULL_RANGE;

        return Climate.parameters(full, full, full, full, Climate.Parameter.point(depth), full, 0.0F);
    }

    /**
     * Returns the source of the surface biomes.
     *
     * @return the source
     */
    public BiomeSource wrapped() {
        return this.wrapped;
    }

    @Override
    protected Stream<Biome> collectPossibleBiomes() {
        return Stream.concat(
            this.wrapped.possibleBiomes().stream(),
            this.caveBiomes.stream().map(Climate.Entry::value)
        );
    }

    @Override
    public BiomeResolver createResolver() {
        BiomeResolver surface = this.wrapped.createResolver();

        return (quartX, quartY, quartZ) -> this.choose(
            this.climate.sample(quartX, quartZ),
            this.defaultSurfaceY,
            quartX,
            quartY,
            quartZ,
            surface
        );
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
        BiomeResolver surface = this.wrapped.createResolverForChunk(
            minQuartX,
            minQuartY,
            minQuartZ,
            quartSizeX,
            quartSizeY,
            quartSizeZ
        );

        return (quartX, quartY, quartZ) -> this.choose(
            this.climate.sample(quartX, quartZ),
            this.defaultSurfaceY,
            quartX,
            quartY,
            quartZ,
            surface
        );
    }

    @Override
    public BiomeResolver createResolverForChunk(ChunkTerrain terrain) {
        BiomeResolver surface = this.wrapped.createResolverForChunk(terrain);
        int minQuartX = QuartPos.fromSection(terrain.chunkX());
        int minQuartZ = QuartPos.fromSection(terrain.chunkZ());
        Climate.TargetPoint[] columns = new Climate.TargetPoint[QuartPos.SECTION_SIZE * QuartPos.SECTION_SIZE];
        float[] surfaces = new float[columns.length];

        for (int z = 0; z < QuartPos.SECTION_SIZE; z++) {
            for (int x = 0; x < QuartPos.SECTION_SIZE; x++) {
                columns[z * QuartPos.SECTION_SIZE + x] = this.climate.sample(minQuartX + x, minQuartZ + z);
                surfaces[z * QuartPos.SECTION_SIZE + x] = quartSurface(terrain, x, z);
            }
        }

        return (quartX, quartY, quartZ) -> {
            int x = quartX - minQuartX;
            int z = quartZ - minQuartZ;

            if (x < 0 || z < 0 || x >= QuartPos.SECTION_SIZE || z >= QuartPos.SECTION_SIZE) {
                return this.choose(
                    this.climate.sample(quartX, quartZ),
                    this.defaultSurfaceY,
                    quartX,
                    quartY,
                    quartZ,
                    surface
                );
            }

            int index = z * QuartPos.SECTION_SIZE + x;

            return this.choose(columns[index], surfaces[index], quartX, quartY, quartZ, surface);
        };
    }

    /**
     * Returns the surface of a quart column: the average surface of its 4x4 block columns.
     *
     * @param terrain the chunk's terrain
     * @param quartX the quart X coordinate within the chunk
     * @param quartZ the quart Z coordinate within the chunk
     * @return the surface Y
     */
    public static float quartSurface(ChunkTerrain terrain, int quartX, int quartZ) {
        int sum = 0;

        for (int z = 0; z < QuartPos.SECTION_SIZE; z++) {
            for (int x = 0; x < QuartPos.SECTION_SIZE; x++) {
                sum += terrain.surfaceY(QuartPos.toBlock(quartX) + x, QuartPos.toBlock(quartZ) + z);
            }
        }

        return sum / (float) (QuartPos.SECTION_SIZE * QuartPos.SECTION_SIZE);
    }

    /**
     * Tests whether this layer places a biome anywhere.
     *
     * @param biome the biome
     * @return {@code true} if it is one of its cave biomes
     */
    public boolean places(Biome biome) {
        for (Climate.Entry<Biome> entry : this.caveBiomes) {
            if (entry.value() == biome) {
                return true;
            }
        }

        return false;
    }

    /**
     * Returns the climate and choice of a quart, for diagnostics.
     *
     * @param quartX the quart X coordinate
     * @param quartY the quart Y coordinate
     * @param quartZ the quart Z coordinate
     * @param surfaceY the surface of the quart's column
     * @return the target and the chosen cave biome, or {@code null} for the wrapped source's biome
     */
    public Choice explain(int quartX, int quartY, int quartZ, float surfaceY) {
        Climate.TargetPoint target = this.climate.sample(quartX, quartZ)
            .withDepth(ClassicClimate.depth(surfaceY, QuartPos.toBlock(quartY)));
        Object nearest = this.parameters.findValue(target);

        if (!(nearest instanceof Biome nearestBiome) || !this.surfaceConditions.containsKey(nearestBiome)) {
            return new Choice(target, nearest instanceof Biome biome ? biome : null, null);
        }

        Biome surfaceBiome = surfaceBiome(this.wrapped.createResolver(), quartX, surfaceY, quartZ);
        Object value = this.findAllowed(target, surfaceBiome, nearestBiome);

        return new Choice(target, value instanceof Biome biome ? biome : null, value == nearest ? null : nearestBiome);
    }

    private Biome choose(
        Climate.TargetPoint column,
        float surfaceY,
        int quartX,
        int quartY,
        int quartZ,
        BiomeResolver surface
    ) {
        Climate.TargetPoint target = column.withDepth(ClassicClimate.depth(surfaceY, QuartPos.toBlock(quartY)));
        Object value = this.parameters.findValue(target);

        if (value instanceof Biome biome && this.surfaceConditions.containsKey(biome)) {
            value = this.findAllowed(target, surfaceBiome(surface, quartX, surfaceY, quartZ), biome);
        }

        return value instanceof Biome biome ? biome : surface.getNoiseBiome(quartX, quartY, quartZ);
    }

    private static Biome surfaceBiome(BiomeResolver surface, int quartX, float surfaceY, int quartZ) {
        return surface.getNoiseBiome(quartX, QuartPos.fromBlock(MathHelper.floor(surfaceY)), quartZ);
    }

    /**
     * Returns the nearest value whose surface condition holds, as a list without the others would: the first of
     * equally near points wins. The surface points have no condition, so one always remains.
     */
    private Object findAllowed(Climate.TargetPoint target, Biome surfaceBiome, Biome nearest) {
        if (this.surfaceConditions.get(nearest).test(surfaceBiome)) {
            return nearest;
        }

        Object best = null;
        long bestFitness = Long.MAX_VALUE;

        for (Climate.Entry<Object> entry : this.parameters.values()) {
            Predicate<Biome> condition = entry.value() instanceof Biome biome
                ? this.surfaceConditions.get(biome)
                : null;

            if (condition != null && !condition.test(surfaceBiome)) {
                continue;
            }

            long fitness = entry.parameters().fitness(target);

            if (fitness < bestFitness) {
                best = entry.value();
                bestFitness = fitness;
            }
        }

        return Objects.requireNonNull(best);
    }

    /**
     * The climate of a quart and the cave biome chosen there.
     *
     * @param target the sampled climate
     * @param caveBiome the cave biome, or {@code null} for the wrapped source's biome
     * @param refusedBySurface the cave biome nearest by climate, where the surface above refused it; otherwise {@code null}
     */
    public record Choice(Climate.TargetPoint target, @Nullable Biome caveBiome, @Nullable Biome refusedBySurface) {}
}
