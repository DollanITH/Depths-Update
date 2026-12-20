package sayys.ccapi.platform.density;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.ChunkGeneratorSettings;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.NoiseGeneratorOctaves;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.generation.GeneratorKind;

/**
 * The stone surface of vanilla's Overworld generator at the quart corners of a world, computed from the generator's
 * own noises and the world's biomes as {@code generateHeightmap} and {@code setBlocksInChunk} compute them, without
 * generating a chunk: the same answer whichever chunks exist.
 *
 * <p>The counterpart of modern vanilla's {@code preliminary_surface_level}, which its aquifer reads.</p>
 */
public final class ClassicSurface {
    private static final Map<World, ClassicSurface> SURFACES = new WeakHashMap<>();
    private static final int CACHED_CHUNKS = 1024;
    private static final float DEFAULT_LOAD_FACTOR = 0.75F;
    private static final int NO_STONE = -1;

    /** The noise columns along each axis of a chunk's height map, one per quart corner and one past the last. */
    private static final int NOISE_COLUMNS = QuartPos.SECTION_SIZE + 1;
    /** The noise values of each column, one per cell layer and one past the top. */
    private static final int NOISE_LAYERS = 33;
    private static final int CELL_HEIGHT = 8;
    private static final double CELL_HEIGHT_STEP = 1.0 / CELL_HEIGHT;
    /** The blocks along each horizontal side of a cell, which is a quart column. */
    private static final int CELL_WIDTH = QuartPos.toBlock(1);
    private static final double CELL_WIDTH_STEP = 1.0 / CELL_WIDTH;

    /** The biomes around each column whose height blends into its own: this many in each direction. */
    private static final int BIOME_RADIUS = 2;
    private static final int BIOME_KERNEL = BIOME_RADIUS * 2 + 1;
    private static final int BIOME_AREA = NOISE_COLUMNS + BIOME_RADIUS * 2 + 1;
    private static final float BIOME_WEIGHT_SCALE = 10.0F;
    private static final float BIOME_WEIGHT_SOFTENING = 0.2F;
    private static final float BIOME_DEPTH_WEIGHT_OFFSET = 2.0F;
    private static final float AMPLIFIED_DEPTH_SCALE = 2.0F;
    private static final float AMPLIFIED_VARIATION_SCALE = 4.0F;
    private static final float VARIATION_SHARE = 0.9F;
    private static final float VARIATION_OFFSET = 0.1F;
    private static final float DEPTH_SCALE = 4.0F;
    private static final float DEPTH_DIVISOR = 8.0F;

    private static final double DEPTH_NOISE_DIVISOR = 8000.0;
    private static final double NEGATIVE_DEPTH_NOISE_SHARE = 0.3;
    private static final double DEPTH_NOISE_SCALE = 3.0;
    private static final double DEPTH_NOISE_OFFSET = 2.0;
    private static final double LOW_DEPTH_NOISE_DIVISOR = 1.4;
    private static final double HIGH_DEPTH_NOISE_DIVISOR = 8.0;
    private static final double DEPTH_NOISE_WEIGHT = 0.2;
    private static final double BASE_SIZE_DIVISOR = 8.0;
    private static final double DEPTH_LAYER_SCALE = 4.0;
    private static final double STRETCH_NUMERATOR = 128.0;
    private static final double STRETCH_DENOMINATOR = 256.0;
    private static final double BELOW_BASE_FALLOFF = 4.0;
    private static final double MAIN_NOISE_DIVISOR = 10.0;

    /** The layer above which the density slides towards {@link #TOP_SLIDE_TARGET} over the top layers. */
    private static final int TOP_SLIDE_START = 29;
    private static final float TOP_SLIDE_LAYERS = 3.0F;
    private static final double TOP_SLIDE_TARGET = -10.0;

    // The pieces of terrain generation, never the world or its generator: the map of surfaces is weak on worlds.
    private final BiomeProvider biomes;
    private final NoiseGeneratorOctaves depthNoise;
    private final NoiseGeneratorOctaves mainNoise;
    private final NoiseGeneratorOctaves minLimitNoise;
    private final NoiseGeneratorOctaves maxLimitNoise;
    private final ChunkGeneratorSettings settings;
    private final boolean amplified;
    private final float[] biomeWeights = new float[BIOME_KERNEL * BIOME_KERNEL];
    private final Map<Long, ChunkSurface> chunks = new LinkedHashMap<>(CACHED_CHUNKS, DEFAULT_LOAD_FACTOR, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, ChunkSurface> eldest) {
            return this.size() > CACHED_CHUNKS;
        }
    };

    private ClassicSurface(
        World world,
        ChunkGeneratorOverworld generator,
        OverworldTerrainAccess access,
        ChunkGeneratorSettings settings
    ) {
        this.biomes = world.getBiomeProvider();
        this.depthNoise = generator.depthNoise;
        this.mainNoise = access.ccapi$mainNoise();
        this.minLimitNoise = access.ccapi$minLimitNoise();
        this.maxLimitNoise = access.ccapi$maxLimitNoise();
        this.settings = settings;
        this.amplified = world.getWorldInfo().getTerrainType() == WorldType.AMPLIFIED;

        for (int offsetX = -BIOME_RADIUS; offsetX <= BIOME_RADIUS; offsetX++) {
            for (int offsetZ = -BIOME_RADIUS; offsetZ <= BIOME_RADIUS; offsetZ++) {
                this.biomeWeights[offsetX + BIOME_RADIUS + (offsetZ + BIOME_RADIUS) * BIOME_KERNEL] = BIOME_WEIGHT_SCALE
                    / MathHelper.sqrt(offsetX * offsetX + offsetZ * offsetZ + BIOME_WEIGHT_SOFTENING);
            }
        }
    }

    /**
     * Returns the surface of a world, if its generator is exactly vanilla's Overworld generator.
     *
     * @param world the world
     * @return the surface, or {@code null} for other generators
     */
    public static @Nullable ClassicSurface of(World world) {
        if (!(world instanceof WorldServer server)) {
            return null;
        }

        synchronized (SURFACES) {
            if (SURFACES.containsKey(world)) {
                return SURFACES.get(world);
            }

            IChunkGenerator generator = server.getChunkProvider().chunkGenerator;
            ClassicSurface surface = null;

            if (GeneratorKind.of(generator) == GeneratorKind.VANILLA_OVERWORLD
                && generator instanceof OverworldTerrainAccess access
                && access.ccapi$terrainSettings() != null) {
                surface = new ClassicSurface(
                    world,
                    (ChunkGeneratorOverworld) generator,
                    access,
                    access.ccapi$terrainSettings()
                );
            }

            SURFACES.put(world, surface);

            return surface;
        }
    }

    /**
     * Returns the Y of the top stone block at the quart corner of a column, before surface blocks and carvers.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the Y, or {@code -1} where the column holds no stone
     */
    public int topAt(int x, int z) {
        int localX = QuartPos.toBlock(QuartPos.fromBlock(SectionPos.sectionRelative(x)));
        int localZ = QuartPos.toBlock(QuartPos.fromBlock(SectionPos.sectionRelative(z)));

        return this.chunk(x, z).tops()[columnIndex(localX, localZ)];
    }

    /**
     * Returns the surface of the quart column holding a block as the biome source measures it in generated terrain:
     * the mean of its 4x4 columns' first Y above their top stone, before surface blocks and carvers.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the Y
     */
    public float quartSurfaceAt(int x, int z) {
        return this.chunk(x, z).quartSurfaces()[
            QuartPos.fromBlock(SectionPos.sectionRelative(x)) * QuartPos.SECTION_SIZE
                + QuartPos.fromBlock(SectionPos.sectionRelative(z))
        ];
    }

    private ChunkSurface chunk(int x, int z) {
        int chunkX = SectionPos.blockToSectionCoord(x);
        int chunkZ = SectionPos.blockToSectionCoord(z);

        synchronized (this.chunks) {
            return this.chunks.computeIfAbsent(ChunkPos.asLong(chunkX, chunkZ), key -> this.compute(chunkX, chunkZ));
        }
    }

    private static int columnIndex(int localX, int localZ) {
        return localX * SectionPos.SECTION_SIZE + localZ;
    }

    private ChunkSurface compute(int chunkX, int chunkZ) {
        int[] tops = topStones(this.heightMap(chunkX, chunkZ));

        return new ChunkSurface(tops, quartSurfaces(tops));
    }

    /** The mean first Y above the top stone of each quart column, indexed by quart X, then quart Z. */
    static float[] quartSurfaces(int[] tops) {
        float[] surfaces = new float[QuartPos.SECTION_SIZE * QuartPos.SECTION_SIZE];

        for (int localX = 0; localX < SectionPos.SECTION_SIZE; localX++) {
            for (int localZ = 0; localZ < SectionPos.SECTION_SIZE; localZ++) {
                surfaces[QuartPos.fromBlock(localX) * QuartPos.SECTION_SIZE + QuartPos.fromBlock(localZ)] +=
                    tops[columnIndex(localX, localZ)] + 1;
            }
        }

        for (int quart = 0; quart < surfaces.length; quart++) {
            surfaces[quart] /= CELL_WIDTH * CELL_WIDTH;
        }

        return surfaces;
    }

    /**
     * The top block {@code setBlocksInChunk} makes stone in each column of a chunk, with its interpolation and
     * arithmetic, so that the result is exact where the density is close to zero.
     *
     * @return the Y, or {@code -1} for a column without stone, indexed by local X, then local Z
     */
    static int[] topStones(double[] heightMap) {
        int[] tops = new int[SectionPos.SECTION_SIZE * SectionPos.SECTION_SIZE];
        Arrays.fill(tops, NO_STONE);

        for (int cellX = 0; cellX < QuartPos.SECTION_SIZE; cellX++) {
            for (int cellZ = 0; cellZ < QuartPos.SECTION_SIZE; cellZ++) {
                int corner = (cellX * NOISE_COLUMNS + cellZ) * NOISE_LAYERS;
                int nextZ = corner + NOISE_LAYERS;
                int nextX = corner + NOISE_COLUMNS * NOISE_LAYERS;
                int nextXZ = nextX + NOISE_LAYERS;

                for (int cell = 0; cell < NOISE_LAYERS - 1; cell++) {
                    double density = heightMap[corner + cell];
                    double nextZDensity = heightMap[nextZ + cell];
                    double nextXDensity = heightMap[nextX + cell];
                    double nextXZDensity = heightMap[nextXZ + cell];
                    double densityStep = (heightMap[corner + cell + 1] - density) * CELL_HEIGHT_STEP;
                    double nextZDensityStep = (heightMap[nextZ + cell + 1] - nextZDensity) * CELL_HEIGHT_STEP;
                    double nextXDensityStep = (heightMap[nextX + cell + 1] - nextXDensity) * CELL_HEIGHT_STEP;
                    double nextXZDensityStep = (heightMap[nextXZ + cell + 1] - nextXZDensity) * CELL_HEIGHT_STEP;

                    for (int layer = 0; layer < CELL_HEIGHT; layer++) {
                        double row = density;
                        double nextZRow = nextZDensity;
                        double rowStep = (nextXDensity - density) * CELL_WIDTH_STEP;
                        double nextZRowStep = (nextXZDensity - nextZDensity) * CELL_WIDTH_STEP;

                        for (int x = 0; x < CELL_WIDTH; x++) {
                            double zStep = (nextZRow - row) * CELL_WIDTH_STEP;
                            double value = row - zStep;

                            for (int z = 0; z < CELL_WIDTH; z++) {
                                value += zStep;

                                if (value > 0.0) {
                                    tops[columnIndex(QuartPos.toBlock(cellX) + x, QuartPos.toBlock(cellZ) + z)] =
                                        cell * CELL_HEIGHT + layer;
                                }
                            }

                            row += rowStep;
                            nextZRow += nextZRowStep;
                        }

                        density += densityStep;
                        nextZDensity += nextZDensityStep;
                        nextXDensity += nextXDensityStep;
                        nextXZDensity += nextXZDensityStep;
                    }
                }
            }
        }

        return tops;
    }

    /** The top stone of each column of a chunk and the mean surface of each of its quart columns. */
    private record ChunkSurface(int[] tops, float[] quartSurfaces) {}

    /** As vanilla's {@code ChunkGeneratorOverworld#generateHeightmap}, into arrays of its own. */
    private double[] heightMap(int chunkX, int chunkZ) {
        int noiseX = chunkX * QuartPos.SECTION_SIZE;
        int noiseZ = chunkZ * QuartPos.SECTION_SIZE;
        ChunkGeneratorSettings settings = this.settings;
        Biome[] biomes = this.biomes.getBiomesForGeneration(
            null,
            noiseX - BIOME_RADIUS,
            noiseZ - BIOME_RADIUS,
            BIOME_AREA,
            BIOME_AREA
        );
        double[] depthRegion = this.depthNoise.generateNoiseOctaves(
            null,
            noiseX,
            noiseZ,
            NOISE_COLUMNS,
            NOISE_COLUMNS,
            settings.depthNoiseScaleX,
            settings.depthNoiseScaleZ,
            settings.depthNoiseScaleExponent
        );
        float coordinateScale = settings.coordinateScale;
        float heightScale = settings.heightScale;
        double[] mainNoiseRegion = this.mainNoise.generateNoiseOctaves(
            null,
            noiseX,
            0,
            noiseZ,
            NOISE_COLUMNS,
            NOISE_LAYERS,
            NOISE_COLUMNS,
            coordinateScale / settings.mainNoiseScaleX,
            heightScale / settings.mainNoiseScaleY,
            coordinateScale / settings.mainNoiseScaleZ
        );
        double[] minLimitRegion = this.minLimitNoise.generateNoiseOctaves(
            null,
            noiseX,
            0,
            noiseZ,
            NOISE_COLUMNS,
            NOISE_LAYERS,
            NOISE_COLUMNS,
            coordinateScale,
            heightScale,
            coordinateScale
        );
        double[] maxLimitRegion = this.maxLimitNoise.generateNoiseOctaves(
            null,
            noiseX,
            0,
            noiseZ,
            NOISE_COLUMNS,
            NOISE_LAYERS,
            NOISE_COLUMNS,
            coordinateScale,
            heightScale,
            coordinateScale
        );
        double[] heightMap = new double[NOISE_COLUMNS * NOISE_COLUMNS * NOISE_LAYERS];
        int densityIndex = 0;
        int columnIndex = 0;

        for (int columnX = 0; columnX < NOISE_COLUMNS; columnX++) {
            for (int columnZ = 0; columnZ < NOISE_COLUMNS; columnZ++) {
                float averageVariation = 0.0F;
                float averageDepth = 0.0F;
                float totalWeight = 0.0F;
                Biome centerBiome = biomes[columnX + BIOME_RADIUS + (columnZ + BIOME_RADIUS) * BIOME_AREA];

                for (int offsetX = -BIOME_RADIUS; offsetX <= BIOME_RADIUS; offsetX++) {
                    for (int offsetZ = -BIOME_RADIUS; offsetZ <= BIOME_RADIUS; offsetZ++) {
                        Biome biome = biomes[columnX + offsetX + BIOME_RADIUS + (columnZ + offsetZ + BIOME_RADIUS)
                            * BIOME_AREA];
                        float biomeDepth = settings.biomeDepthOffSet + biome.getBaseHeight()
                            * settings.biomeDepthWeight;
                        float biomeVariation = settings.biomeScaleOffset + biome.getHeightVariation()
                            * settings.biomeScaleWeight;

                        if (this.amplified && biomeDepth > 0.0F) {
                            biomeDepth = 1.0F + biomeDepth * AMPLIFIED_DEPTH_SCALE;
                            biomeVariation = 1.0F + biomeVariation * AMPLIFIED_VARIATION_SCALE;
                        }

                        float weight = this.biomeWeights[offsetX + BIOME_RADIUS + (offsetZ + BIOME_RADIUS)
                            * BIOME_KERNEL] / (biomeDepth + BIOME_DEPTH_WEIGHT_OFFSET);

                        if (biome.getBaseHeight() > centerBiome.getBaseHeight()) {
                            weight /= 2.0F;
                        }

                        averageVariation += biomeVariation * weight;
                        averageDepth += biomeDepth * weight;
                        totalWeight += weight;
                    }
                }

                averageVariation /= totalWeight;
                averageDepth /= totalWeight;
                averageVariation = averageVariation * VARIATION_SHARE + VARIATION_OFFSET;
                averageDepth = (averageDepth * DEPTH_SCALE - 1.0F) / DEPTH_DIVISOR;
                double depthNoise = depthRegion[columnIndex] / DEPTH_NOISE_DIVISOR;

                if (depthNoise < 0.0) {
                    depthNoise = -depthNoise * NEGATIVE_DEPTH_NOISE_SHARE;
                }

                depthNoise = depthNoise * DEPTH_NOISE_SCALE - DEPTH_NOISE_OFFSET;

                if (depthNoise < 0.0) {
                    depthNoise /= 2.0;

                    if (depthNoise < -1.0) {
                        depthNoise = -1.0;
                    }

                    depthNoise /= LOW_DEPTH_NOISE_DIVISOR;
                    depthNoise /= 2.0;
                } else {
                    if (depthNoise > 1.0) {
                        depthNoise = 1.0;
                    }

                    depthNoise /= HIGH_DEPTH_NOISE_DIVISOR;
                }

                columnIndex++;
                double depth = averageDepth;
                double variation = averageVariation;
                depth += depthNoise * DEPTH_NOISE_WEIGHT;
                depth = depth * settings.baseSize / BASE_SIZE_DIVISOR;
                double baseLayer = settings.baseSize + depth * DEPTH_LAYER_SCALE;

                for (int layer = 0; layer < NOISE_LAYERS; layer++) {
                    double falloff = (layer - baseLayer) * settings.stretchY * STRETCH_NUMERATOR / STRETCH_DENOMINATOR
                        / variation;

                    if (falloff < 0.0) {
                        falloff *= BELOW_BASE_FALLOFF;
                    }

                    double lowLimit = minLimitRegion[densityIndex] / settings.lowerLimitScale;
                    double highLimit = maxLimitRegion[densityIndex] / settings.upperLimitScale;
                    double blend = (mainNoiseRegion[densityIndex] / MAIN_NOISE_DIVISOR + 1.0) / 2.0;
                    double density = MathHelper.clampedLerp(lowLimit, highLimit, blend) - falloff;

                    if (layer > TOP_SLIDE_START) {
                        double slide = (layer - TOP_SLIDE_START) / TOP_SLIDE_LAYERS;
                        density = density * (1.0 - slide) + TOP_SLIDE_TARGET * slide;
                    }

                    heightMap[densityIndex] = density;
                    densityIndex++;
                }
            }
        }

        return heightMap;
    }
}
