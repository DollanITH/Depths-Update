package sayys.ccapi.api.noise;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The definition of a normalized fractal noise: octaves of {@link PerlinNoise}, each sampled twice at slightly
 * different frequencies.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.synth.NormalNoise} and the parameters of its
 * noise files in {@code data/minecraft/worldgen/noise}: for the same random source, {@link #create(RandomSource)}
 * builds the same noise.</p>
 *
 * <pre>{@code
 * // data/minecraft/worldgen/noise/vegetation.json
 * NormalNoise vegetation = NormalNoise.builder().baseOctave(-8).octaveCount(6).baseAmplitude(0.9494731054427978)
 *     .amplitudeModifiers(1.0, 1.0, 0.0, 0.0, 0.0, 0.0).build();
 * Noise noise = vegetation.create(factory.fromHashOf("minecraft:vegetation"));
 * }</pre>
 */
public final class NormalNoise {
    /** The standard deviation a normalized noise aims for, relative to its amplitude. */
    public static final double TARGET_DEVIATION = 1.0 / 3.0;

    private static final double INPUT_FACTOR = 1.0181268882175227;
    private static final int MAX_OCTAVE_COUNT = 32;
    /** The deviations from zero a value can reach at most. */
    private static final double MAX_DEVIATIONS = 6.0;
    private static final double EXPECTED_DEVIATION_PER_OCTAVE = 0.1;

    private final Parameters parameters;
    private final List<Octave> octaves;
    private final double normalizationFactor;
    private final float maxValue;

    private NormalNoise(Parameters parameters) {
        this.parameters = parameters;
        this.octaves = buildOctaves(
            parameters.baseOctave(),
            parameters.baseAmplitude(),
            parameters.octaveCount(),
            parameters.normalize(),
            parameters.amplitudeModifiers()
        );
        double targetAmplitude = this.octaves.stream().mapToDouble(Octave::absAmplitude).sum();
        this.normalizationFactor = normalizationFactor(targetAmplitude, this.octaves);
        this.maxValue = (float) (targetAmplitude * TARGET_DEVIATION * MAX_DEVIATIONS);
    }

    /**
     * Starts a definition with one octave at octave 0, amplitude 1, normalized.
     *
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Creates the definition with the octaves and amplitudes of the noise parameters before modern vanilla's
     * rewrite ({@code firstOctave} and an amplitude per octave), whose values it reproduces.
     *
     * @param firstOctave the lowest octave, typically negative
     * @param amplitudes the amplitude of each octave from the lowest, {@code 0} to leave an octave out
     */
    public static NormalNoise createParity(int firstOctave, double... amplitudes) {
        if (amplitudes.length == 0) {
            throw new IllegalArgumentException("Need at least 1 amplitude");
        }

        List<Double> modifiers = new ArrayList<>(amplitudes.length);

        for (double amplitude : amplitudes) {
            modifiers.add(amplitude);
        }

        List<Octave> octaves = buildOctaves(firstOctave, 1.0, amplitudes.length, true, modifiers);
        double targetAmplitude = octaves.stream().mapToDouble(Octave::absAmplitude).sum();
        double newFactor = normalizationFactor(targetAmplitude, octaves);
        double baseAmplitude = newFactor == 0.0 ? 1.0 : parityNormalizationFactor(modifiers) / newFactor;

        Builder builder = builder().baseOctave(firstOctave).octaveCount(amplitudes.length).baseAmplitude(baseAmplitude);

        if (modifiers.stream().anyMatch(modifier -> modifier != 1.0)) {
            builder.amplitudeModifiers(amplitudes);
        }

        return builder.build();
    }

    private static List<Octave> buildOctaves(
        int baseOctave,
        double baseAmplitude,
        int octaveCount,
        boolean normalize,
        List<Double> amplitudeModifiers
    ) {
        double frequency = Math.pow(2.0, baseOctave);
        double amplitude = normalize
            ? baseAmplitude * (Math.pow(0.5, -(octaveCount - 1)) / (Math.pow(0.5, -octaveCount) - 1.0))
            : baseAmplitude;
        List<Octave> octaves = new ArrayList<>(octaveCount);

        for (int i = 0; i < octaveCount; i++) {
            double modifier = amplitudeModifiers.isEmpty() ? 1.0 : amplitudeModifiers.get(i);

            if (modifier != 0.0) {
                octaves.add(new Octave(baseOctave + i, frequency, amplitude * modifier));
            }

            frequency *= 2.0;
            amplitude *= 0.5;
        }

        return List.copyOf(octaves);
    }

    private static double normalizationFactor(double targetAmplitude, List<Octave> octaves) {
        double variance = 0.0;

        for (Octave octave : octaves) {
            double deviation = PerlinNoise.STANDARD_DEVIATION * octave.absAmplitude();
            variance += deviation * deviation;
        }

        double inputDeviation = Math.sqrt(variance);

        return inputDeviation == 0.0 ? 0.0 : targetAmplitude * TARGET_DEVIATION / (inputDeviation * Math.sqrt(2.0));
    }

    private static double parityNormalizationFactor(List<Double> amplitudes) {
        int minOctave = Integer.MAX_VALUE;
        int maxOctave = Integer.MIN_VALUE;

        for (int i = 0; i < amplitudes.size(); i++) {
            if (amplitudes.get(i) != 0.0) {
                minOctave = Math.min(minOctave, i);
                maxOctave = Math.max(maxOctave, i);
            }
        }

        return 0.5 * TARGET_DEVIATION / (EXPECTED_DEVIATION_PER_OCTAVE * (1.0 + 1.0 / (maxOctave - minOctave + 1)));
    }

    /** Returns the parameters of this definition. */
    public Parameters parameters() {
        return this.parameters;
    }

    /**
     * Returns the nominal bound of the noise's values, six target deviations; the bound of a created noise's
     * {@link Noise#maxValue()} is wider but rarely approached.
     */
    public float maxValue() {
        return this.maxValue;
    }

    /**
     * Creates the noise, seeding each octave by name from two positional factories forked from a source, as
     * modern vanilla does.
     *
     * @param random the source, typically {@code factory.fromHashOf(noiseId)}
     */
    public Noise create(RandomSource random) {
        PositionalRandomFactory first = random.forkPositional();
        PositionalRandomFactory second = random.forkPositional();
        NoiseStack.Builder stack = NoiseStack.builder();

        for (Octave octave : this.octaves) {
            String seed = "octave_" + octave.index();
            float valueFactor = (float) (this.normalizationFactor * octave.amplitude());
            stack.add(new PerlinNoise(first.fromHashOf(seed)), octave.frequency(), valueFactor);
            stack.add(new PerlinNoise(second.fromHashOf(seed)), octave.frequency() * INPUT_FACTOR, valueFactor);
        }

        return stack.build();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof NormalNoise noise && this.parameters.equals(noise.parameters);
    }

    @Override
    public int hashCode() {
        return this.parameters.hashCode();
    }

    @Override
    public String toString() {
        return "NormalNoise" + this.parameters;
    }

    private record Octave(int index, double frequency, double amplitude) {
        double absAmplitude() {
            return Math.abs(this.amplitude);
        }
    }

    /**
     * The parameters of a definition, as in modern vanilla's noise files.
     *
     * @param baseAmplitude the amplitude of the whole noise
     * @param baseOctave the lowest octave; octave {@code n} has frequency {@code 2^n}
     * @param octaveCount the number of octaves
     * @param normalize whether the amplitude is spread over the octaves instead of given to the lowest
     * @param amplitudeModifiers a factor per octave, {@code 0} to leave it out; empty for {@code 1} everywhere
     */
    public record Parameters(
        double baseAmplitude,
        int baseOctave,
        int octaveCount,
        boolean normalize,
        List<Double> amplitudeModifiers
    ) {
        public Parameters {
            if (baseAmplitude <= 0.0) {
                throw new IllegalArgumentException("baseAmplitude must be positive: " + baseAmplitude);
            }

            if (octaveCount < 1 || octaveCount > MAX_OCTAVE_COUNT) {
                throw new IllegalArgumentException(
                    "octaveCount must be within 1.." + MAX_OCTAVE_COUNT + ": " + octaveCount
                );
            }

            amplitudeModifiers = List.copyOf(Objects.requireNonNull(amplitudeModifiers, "amplitudeModifiers"));

            if (!amplitudeModifiers.isEmpty() && amplitudeModifiers.size() != octaveCount) {
                throw new IllegalArgumentException(
                    "amplitudeModifiers had size " + amplitudeModifiers.size() + ", but octaveCount was " + octaveCount
                );
            }
        }
    }

    /** Collects the parameters of a definition. */
    public static final class Builder {
        private double baseAmplitude = 1.0;
        private int baseOctave;
        private int octaveCount = 1;
        private boolean normalize = true;
        private List<Double> amplitudeModifiers = List.of();

        private Builder() {}

        /**
         * Sets the amplitude of the whole noise.
         *
         * @param baseAmplitude the amplitude, positive
         * @return this builder
         */
        public Builder baseAmplitude(double baseAmplitude) {
            this.baseAmplitude = baseAmplitude;

            return this;
        }

        /**
         * Sets the lowest octave.
         *
         * @return this builder
         */
        public Builder baseOctave(int baseOctave) {
            this.baseOctave = baseOctave;

            return this;
        }

        /**
         * Sets the number of octaves.
         *
         * @param octaveCount the number, from 1 to 32
         * @return this builder
         */
        public Builder octaveCount(int octaveCount) {
            this.octaveCount = octaveCount;

            return this;
        }

        /**
         * Sets whether the amplitude is spread over the octaves.
         *
         * @param normalize {@code true} by default
         * @return this builder
         */
        public Builder normalize(boolean normalize) {
            this.normalize = normalize;

            return this;
        }

        /**
         * Sets a factor per octave.
         *
         * @param modifiers one factor per octave, {@code 0} to leave an octave out
         * @return this builder
         */
        public Builder amplitudeModifiers(double... modifiers) {
            List<Double> list = new ArrayList<>(modifiers.length);

            for (double modifier : modifiers) {
                list.add(modifier);
            }

            this.amplitudeModifiers = list;

            return this;
        }

        /**
         * Builds the definition.
         *
         * @throws IllegalArgumentException if the parameters are invalid
         */
        public NormalNoise build() {
            return new NormalNoise(
                new Parameters(
                    this.baseAmplitude,
                    this.baseOctave,
                    this.octaveCount,
                    this.normalize,
                    this.amplitudeModifiers
                )
            );
        }
    }
}
