package sayys.ccapi.api.biome;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The climate parameters modern vanilla chooses biomes by, quantized to integers, and the search for the nearest
 * parameter point.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.biome.Climate}, so parameter points from its
 * {@code OverworldBiomeBuilder} behave the same. Depth is about {@code (surface - y) / 128}.</p>
 *
 * <b>Experimental:</b> this type may change in a minor release.
 */
public final class Climate {
    private static final float QUANTIZATION_FACTOR = 10000.0F;

    private Climate() {}

    /**
     * Quantizes a parameter value.
     *
     * @return the quantized value
     */
    public static long quantizeCoord(float coord) {
        return (long) (coord * QUANTIZATION_FACTOR);
    }

    /**
     * Reverses {@link #quantizeCoord(float)}.
     *
     * @param coord the quantized value
     */
    public static float unquantizeCoord(long coord) {
        return coord / QUANTIZATION_FACTOR;
    }

    /**
     * Returns a sampled target.
     *
     * @param humidity the humidity, vanilla's vegetation noise
     * @param depth the depth below the surface
     * @param weirdness the weirdness, vanilla's ridge noise
     */
    public static TargetPoint target(
        float temperature,
        float humidity,
        float continentalness,
        float erosion,
        float depth,
        float weirdness
    ) {
        return new TargetPoint(
            quantizeCoord(temperature),
            quantizeCoord(humidity),
            quantizeCoord(continentalness),
            quantizeCoord(erosion),
            quantizeCoord(depth),
            quantizeCoord(weirdness)
        );
    }

    /**
     * Returns a parameter point of spans.
     *
     * @param depth the depth below the surface
     * @param offset a penalty added to the distance, from {@code 0} to {@code 1}
     */
    public static ParameterPoint parameters(
        Parameter temperature,
        Parameter humidity,
        Parameter continentalness,
        Parameter erosion,
        Parameter depth,
        Parameter weirdness,
        float offset
    ) {
        return new ParameterPoint(
            temperature,
            humidity,
            continentalness,
            erosion,
            depth,
            weirdness,
            quantizeCoord(offset)
        );
    }

    /**
     * A sampled climate, quantized.
     *
     * @param depth the depth below the surface
     */
    public record TargetPoint(
        long temperature,
        long humidity,
        long continentalness,
        long erosion,
        long depth,
        long weirdness
    ) {
        /**
         * Returns this target at another depth.
         *
         * @param depth the depth parameter
         */
        public TargetPoint withDepth(float depth) {
            return new TargetPoint(
                this.temperature,
                this.humidity,
                this.continentalness,
                this.erosion,
                quantizeCoord(depth),
                this.weirdness
            );
        }

        @Override
        public String toString() {
            return String.format(
                Locale.ROOT,
                "T %.3f H %.3f C %.3f E %.3f D %.3f W %.3f",
                unquantizeCoord(this.temperature),
                unquantizeCoord(this.humidity),
                unquantizeCoord(this.continentalness),
                unquantizeCoord(this.erosion),
                unquantizeCoord(this.depth),
                unquantizeCoord(this.weirdness)
            );
        }
    }

    /**
     * The climate a biome is placed at: a span or a point per parameter, and an offset.
     *
     * @param depth the depth below the surface
     * @param offset a quantized penalty added to the distance
     */
    public record ParameterPoint(
        Parameter temperature,
        Parameter humidity,
        Parameter continentalness,
        Parameter erosion,
        Parameter depth,
        Parameter weirdness,
        long offset
    ) {
        public ParameterPoint {
            Objects.requireNonNull(temperature, "temperature");
            Objects.requireNonNull(humidity, "humidity");
            Objects.requireNonNull(continentalness, "continentalness");
            Objects.requireNonNull(erosion, "erosion");
            Objects.requireNonNull(depth, "depth");
            Objects.requireNonNull(weirdness, "weirdness");
        }

        /** Returns the squared distance of a target to this point; {@code 0} inside every span. */
        public long fitness(TargetPoint target) {
            return square(this.temperature.distance(target.temperature())) + square(
                this.humidity.distance(target.humidity())
            ) + square(this.continentalness.distance(target.continentalness())) + square(
                this.erosion.distance(target.erosion())
            ) + square(this.depth.distance(target.depth())) + square(this.weirdness.distance(target.weirdness()))
                + square(this.offset);
        }

        private static long square(long value) {
            return value * value;
        }
    }

    /**
     * A quantized span of one parameter, a point when {@code min == max}.
     *
     * @param min the lowest value
     * @param max the highest value
     */
    public record Parameter(long min, long max) {
        public Parameter {
            if (min > max) {
                throw new IllegalArgumentException("min > max: " + min + " " + max);
            }
        }

        /**
         * Returns a point.
         *
         * @return the parameter
         */
        public static Parameter point(float value) {
            return span(value, value);
        }

        /**
         * Returns a span.
         *
         * @param min the lowest value
         * @param max the highest value
         * @return the parameter
         */
        public static Parameter span(float min, float max) {
            if (min > max) {
                throw new IllegalArgumentException("min > max: " + min + " " + max);
            }

            return new Parameter(quantizeCoord(min), quantizeCoord(max));
        }

        /**
         * Returns the span from the lowest value of one parameter to the highest of another.
         *
         * @param min the parameter giving the lowest value
         * @param max the parameter giving the highest value
         */
        public static Parameter span(Parameter min, Parameter max) {
            return new Parameter(min.min(), max.max());
        }

        /** Returns the distance of a quantized value to this span; {@code 0} inside it. */
        public long distance(long target) {
            long above = target - this.max;
            long below = this.min - target;

            return above > 0L ? above : Math.max(below, 0L);
        }

        @Override
        public String toString() {
            return this.min == this.max
                ? String.format(Locale.ROOT, "%d", this.min)
                : String.format(Locale.ROOT, "[%d-%d]", this.min, this.max);
        }
    }

    /**
     * Values placed at parameter points, searched for the nearest point to a target; the first of equally near points
     * wins.
     *
     * @param <T> the type of the values
     * @param values the points and their values, in order of precedence
     */
    public record ParameterList<T>(List<Entry<T>> values) {
        public ParameterList {
            values = List.copyOf(values);

            if (values.isEmpty()) {
                throw new IllegalArgumentException("Need at least one value");
            }
        }

        /** Returns the value of the nearest point. */
        public T findValue(TargetPoint target) {
            Entry<T> best = this.values.getFirst();
            long bestFitness = best.parameters().fitness(target);

            for (int i = 1; i < this.values.size(); i++) {
                Entry<T> entry = this.values.get(i);
                long fitness = entry.parameters().fitness(target);

                if (fitness < bestFitness) {
                    best = entry;
                    bestFitness = fitness;
                }
            }

            return best.value();
        }
    }

    /**
     * A value at a parameter point.
     *
     * @param <T> the type of the value
     */
    public record Entry<T>(ParameterPoint parameters, T value) {
        public Entry {
            Objects.requireNonNull(parameters, "parameters");
            Objects.requireNonNull(value, "value");
        }
    }
}
