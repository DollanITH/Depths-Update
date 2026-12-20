package sayys.ccapi.api.biome;

import java.util.Arrays;

import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.api.noise.Noise;
import sayys.ccapi.api.noise.NormalNoise;
import sayys.ccapi.api.noise.PositionalRandomFactory;
import sayys.ccapi.api.noise.RandomSource;

/**
 * The climate of a dimension with classic terrain, from its world seed.
 *
 * <p>Temperature, humidity, continentalness, erosion and weirdness are modern vanilla's Overworld noises, seeded and
 * sampled the same way. Classic terrain does not follow them, so continentalness and erosion are regions of the map
 * here, not oceans and mountains. The caller supplies the depth.</p>
 *
 * <p>Modern vanilla has land only where continentalness exceeds {@link #LAND_CONTINENTALNESS}, so its cave biomes meet
 * only those values. Classic terrain has land anywhere, so each value is mapped to the same rank among the values above
 * that threshold.</p>
 *
 * <b>Experimental:</b> this type may change in a minor release.
 */
public final class ClassicClimate {
    /** Vanilla's {@code minecraft:temperature}. */
    public static final NormalNoise TEMPERATURE = NormalNoise.builder()
        .baseOctave(-10)
        .octaveCount(6)
        .baseAmplitude(1.2453007926713473)
        .amplitudeModifiers(1.5, 0.0, 1.0, 0.0, 0.0, 0.0)
        .build();
    /** Vanilla's {@code minecraft:vegetation}, the humidity parameter. */
    public static final NormalNoise VEGETATION = NormalNoise.builder()
        .baseOctave(-8)
        .octaveCount(6)
        .baseAmplitude(0.9494731054427978)
        .amplitudeModifiers(1.0, 1.0, 0.0, 0.0, 0.0, 0.0)
        .build();
    /** Vanilla's {@code minecraft:continentalness}. */
    public static final NormalNoise CONTINENTALNESS = NormalNoise.builder()
        .baseOctave(-9)
        .octaveCount(9)
        .baseAmplitude(0.8880832896205223)
        .amplitudeModifiers(1.0, 1.0, 2.0, 2.0, 2.0, 1.0, 1.0, 1.0, 1.0)
        .build();
    /** Vanilla's {@code minecraft:erosion}. */
    public static final NormalNoise EROSION = NormalNoise.builder()
        .baseOctave(-9)
        .octaveCount(5)
        .baseAmplitude(1.063180125160734)
        .amplitudeModifiers(1.0, 1.0, 0.0, 1.0, 1.0)
        .build();
    /** Vanilla's {@code minecraft:ridge}, the weirdness parameter. */
    public static final NormalNoise RIDGE = NormalNoise.builder()
        .baseOctave(-7)
        .octaveCount(6)
        .baseAmplitude(0.9147152149950137)
        .amplitudeModifiers(1.0, 2.0, 1.0, 0.0, 0.0, 0.0)
        .build();
    /** Vanilla's {@code minecraft:offset}, which shifts the coordinates of the others. */
    public static final NormalNoise SHIFT = NormalNoise.builder()
        .baseOctave(-3)
        .octaveCount(4)
        .baseAmplitude(0.9381732587751005)
        .amplitudeModifiers(1.0, 1.0, 1.0, 0.0)
        .build();

    /** The blocks of depth per unit of the depth parameter. */
    public static final float BLOCKS_PER_DEPTH = 128.0F;

    /** Where modern vanilla's land begins: the lower end of its coast. */
    public static final float LAND_CONTINENTALNESS = -0.19F;

    private static final double XZ_SCALE = 0.25;
    /** Samples per side of the grid the distribution of continentalness is read from, 256 blocks apart. */
    private static final int DISTRIBUTION_SIDE = 128;
    private static final int DISTRIBUTION_SPACING = 256;
    private static final float SHIFT_FACTOR = 4.0F;

    private final Noise temperature;
    private final Noise vegetation;
    private final Noise continentalness;
    private final Noise erosion;
    private final Noise ridge;
    private final Noise shift;
    private final double[] continentalnessDistribution;
    private final double landRank;

    /**
     * Creates the climate of a world seed.
     *
     * @param seed the world seed
     */
    public ClassicClimate(long seed) {
        PositionalRandomFactory random = RandomSource.xoroshiro(seed).forkPositional();
        this.temperature = TEMPERATURE.create(random.fromHashOf("minecraft:temperature"));
        this.vegetation = VEGETATION.create(random.fromHashOf("minecraft:vegetation"));
        this.continentalness = CONTINENTALNESS.create(random.fromHashOf("minecraft:continentalness"));
        this.erosion = EROSION.create(random.fromHashOf("minecraft:erosion"));
        this.ridge = RIDGE.create(random.fromHashOf("minecraft:ridge"));
        this.shift = SHIFT.create(random.fromHashOf("minecraft:offset"));
        this.continentalnessDistribution = this.readDistribution();
        this.landRank = rank(this.continentalnessDistribution, LAND_CONTINENTALNESS);
    }

    /**
     * Returns the depth parameter of a height below a surface.
     *
     * @return the depth, {@code 0} at the surface and positive below it
     */
    public static float depth(float surfaceY, int y) {
        return (surfaceY - y) / BLOCKS_PER_DEPTH;
    }

    /**
     * Samples the climate of a quart, as modern vanilla's {@code Climate.Sampler} at the quart's lowest corner.
     *
     * @param depth the depth parameter of the quart, see {@link #depth(float, int)}
     * @return the target
     */
    public Climate.TargetPoint sample(int quartX, int quartZ, float depth) {
        return this.sample(quartX, quartZ).withDepth(depth);
    }

    /**
     * Samples the climate of a quart column at the surface, depth {@code 0}. The other parameters do not vary with
     * height, so {@link Climate.TargetPoint#withDepth(float)} gives the climate of each quart of the column.
     */
    public Climate.TargetPoint sample(int quartX, int quartZ) {
        int blockX = QuartPos.toBlock(quartX);
        int blockZ = QuartPos.toBlock(quartZ);
        double shiftX = this.shift.get(blockX * XZ_SCALE, 0.0, blockZ * XZ_SCALE) * SHIFT_FACTOR;
        double shiftZ = this.shift.get(blockZ * XZ_SCALE, blockX * XZ_SCALE, 0.0) * SHIFT_FACTOR;
        double x = blockX * XZ_SCALE + shiftX;
        double z = blockZ * XZ_SCALE + shiftZ;

        return Climate.target(
            this.temperature.get(x, 0.0, z),
            this.vegetation.get(x, 0.0, z),
            (float) this.asOnLand(this.continentalness.get(x, 0.0, z)),
            this.erosion.get(x, 0.0, z),
            0.0F,
            this.ridge.get(x, 0.0, z)
        );
    }

    /** The continentalness of a world over a grid far wider than its noise's lowest octave, sorted. */
    private double[] readDistribution() {
        double[] values = new double[DISTRIBUTION_SIDE * DISTRIBUTION_SIDE];
        int half = DISTRIBUTION_SIDE / 2;

        for (int i = 0; i < DISTRIBUTION_SIDE; i++) {
            for (int j = 0; j < DISTRIBUTION_SIDE; j++) {
                double x = (i - half) * DISTRIBUTION_SPACING * XZ_SCALE;
                double z = (j - half) * DISTRIBUTION_SPACING * XZ_SCALE;
                values[i * DISTRIBUTION_SIDE + j] = this.continentalness.get(x, 0.0, z);
            }
        }

        Arrays.sort(values);

        return values;
    }

    /** The share of a sorted distribution below a value, interpolated between its samples. */
    private static double rank(double[] sorted, double value) {
        int index = Arrays.binarySearch(sorted, value);

        if (index >= 0) {
            return (double) index / (sorted.length - 1);
        }

        int above = -index - 1;

        if (above == 0) {
            return 0.0;
        }

        if (above == sorted.length) {
            return 1.0;
        }

        double below = sorted[above - 1];
        double share = (value - below) / (sorted[above] - below);

        return (above - 1 + share) / (sorted.length - 1);
    }

    /** The value of a sorted distribution at a share, interpolated between its samples. */
    private static double quantile(double[] sorted, double share) {
        double position = share * (sorted.length - 1);
        int index = (int) Math.floor(position);

        if (index >= sorted.length - 1) {
            return sorted[sorted.length - 1];
        }

        return sorted[index] + (position - index) * (sorted[index + 1] - sorted[index]);
    }

    /**
     * Maps a continentalness of the noise to the one of the same rank above {@link #LAND_CONTINENTALNESS}.
     *
     * @param value the noise's value
     * @return the value as on land
     */
    double asOnLand(double value) {
        double share = rank(this.continentalnessDistribution, value);

        return quantile(this.continentalnessDistribution, this.landRank + (1.0 - this.landRank) * share);
    }
}
