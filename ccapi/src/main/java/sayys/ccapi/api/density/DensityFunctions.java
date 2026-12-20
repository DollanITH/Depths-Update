package sayys.ccapi.api.density;

import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.noise.Noise;
import sayys.ccapi.api.noise.NormalNoise;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.platform.density.GeneratorSurfaces;

/**
 * Factories of the density functions modern vanilla builds its generation from, plus {@link #depthBelowSurface()} and
 * {@link #generatorSurface} for classic terrain.
 *
 * <pre>{@code
 * // the cheese of modern vanilla's caves, with the consumer's own noise definition
 * DensityFunction cheese = DensityFunctions.noise(CAVE_CHEESE_ID, CAVE_CHEESE, 1.0, 0.6666666666666666).add(0.27F).clamp(-1.0F, 1.0F);
 * }</pre>
 */
public final class DensityFunctions {
    private static final DensityFunction ZERO = constant(0.0F);

    private DensityFunctions() {}

    /**
     * Returns {@code 0} everywhere.
     *
     * @return the function
     */
    public static DensityFunction zero() {
        return ZERO;
    }

    /**
     * Returns a constant.
     *
     * @return the function
     */
    public static DensityFunction constant(float value) {
        return new Constant(value);
    }

    /**
     * Returns a noise sampled at {@code (x * xzScale, y * yScale, z * xzScale)}, as vanilla's {@code noise}.
     *
     * @param id the noise id, which seeds it per world
     * @param noise the noise definition
     * @param xzScale the horizontal scale
     * @param yScale the vertical scale
     * @return the function
     */
    public static DensityFunction noise(ResourceLocation id, NormalNoise noise, double xzScale, double yScale) {
        return new NoiseFunction(id, noise, xzScale, yScale, null, null);
    }

    /**
     * Returns a noise at scale {@code 1}.
     *
     * @param id the noise id
     * @param noise the noise definition
     * @return the function
     */
    public static DensityFunction noise(ResourceLocation id, NormalNoise noise) {
        return noise(id, noise, 1.0, 1.0);
    }

    /**
     * Returns a noise mapped from {@code -1..1} to a range, as vanilla's {@code mappedNoise}.
     *
     * @param id the noise id
     * @param noise the noise definition
     * @param xzScale the horizontal scale
     * @param yScale the vertical scale
     * @param minTarget the value for {@code -1}
     * @param maxTarget the value for {@code 1}
     * @return the function
     */
    public static DensityFunction mappedNoise(
        ResourceLocation id,
        NormalNoise noise,
        double xzScale,
        double yScale,
        float minTarget,
        float maxTarget
    ) {
        return remap(noise(id, noise, xzScale, yScale), -1.0F, 1.0F, minTarget, maxTarget);
    }

    /**
     * Returns a noise mapped from {@code -1..1} to a range, at scale {@code 1}.
     *
     * @param id the noise id
     * @param noise the noise definition
     * @param minTarget the value for {@code -1}
     * @param maxTarget the value for {@code 1}
     * @return the function
     */
    public static DensityFunction mappedNoise(
        ResourceLocation id,
        NormalNoise noise,
        float minTarget,
        float maxTarget
    ) {
        return mappedNoise(id, noise, 1.0, 1.0, minTarget, maxTarget);
    }

    /**
     * Returns a 2D noise at {@code (x * xzScale + shiftX, 0, z * xzScale + shiftZ)}, as vanilla's
     * {@code shiftedNoise2d}.
     *
     * @param xzScale the horizontal scale
     * @param id the noise id
     * @param noise the noise definition
     * @return the function
     */
    public static DensityFunction shiftedNoise2d(
        DensityFunction shiftX,
        DensityFunction shiftZ,
        double xzScale,
        ResourceLocation id,
        NormalNoise noise
    ) {
        return new NoiseFunction(
            id,
            noise,
            xzScale,
            0.0,
            Objects.requireNonNull(shiftX, "shiftX"),
            Objects.requireNonNull(shiftZ, "shiftZ")
        );
    }

    /**
     * Returns {@link #yClampedGradient(int, int, float, float)} between heights that follow the world's height, such as
     * {@code VerticalAnchor.aboveBottom(24)}. The lower height must resolve below the upper one.
     *
     * @param fromY the lower height
     * @param toY the upper height
     * @param fromValue the value at and below {@code fromY}
     * @param toValue the value at and above {@code toY}
     */
    public static DensityFunction yClampedGradient(
        VerticalAnchor fromY,
        VerticalAnchor toY,
        float fromValue,
        float toValue
    ) {
        Objects.requireNonNull(fromY, "fromY");
        Objects.requireNonNull(toY, "toY");

        return new AnchoredYClampedGradient(fromY, toY, fromValue, toValue);
    }

    /**
     * Returns a value that goes linearly from {@code fromValue} at {@code fromY} to {@code toValue} at {@code toY} and
     * stays there beyond, as vanilla's {@code yClampedGradient}.
     *
     * @param fromY the lower height
     * @param toY the upper height, above {@code fromY}
     * @param fromValue the value at and below {@code fromY}
     * @param toValue the value at and above {@code toY}
     * @return the function
     * @throws IllegalArgumentException if {@code toY} is not above {@code fromY}
     */
    public static DensityFunction yClampedGradient(int fromY, int toY, float fromValue, float toValue) {
        if (toY <= fromY) {
            throw new IllegalArgumentException("toY must be above fromY: " + fromY + ", " + toY);
        }

        return new YClampedGradient(fromY, toY, fromValue, toValue);
    }

    /**
     * Returns the sum of two functions.
     *
     * @param left the first function
     * @param right the second function
     */
    public static DensityFunction add(DensityFunction left, DensityFunction right) {
        return new Binary(Binary.Type.ADD, left, right);
    }

    /**
     * Returns the product of two functions; the second is not sampled where the first is {@code 0}.
     *
     * @param left the first function
     * @param right the second function
     */
    public static DensityFunction mul(DensityFunction left, DensityFunction right) {
        return new Binary(Binary.Type.MUL, left, right);
    }

    /**
     * Returns the smaller of two functions.
     *
     * @param left the first function
     * @param right the second function
     */
    public static DensityFunction min(DensityFunction left, DensityFunction right) {
        return new Binary(Binary.Type.MIN, left, right);
    }

    /**
     * Returns the larger of two functions.
     *
     * @param left the first function
     * @param right the second function
     */
    public static DensityFunction max(DensityFunction left, DensityFunction right) {
        return new Binary(Binary.Type.MAX, left, right);
    }

    /**
     * Returns a function clamped to a range.
     *
     * @param min the lowest value
     * @param max the highest value
     */
    public static DensityFunction clamp(DensityFunction input, float min, float max) {
        if (max < min) {
            throw new IllegalArgumentException("max must be at least min: " + min + ", " + max);
        }

        return new Clamp(Objects.requireNonNull(input, "input"), min, max);
    }

    /**
     * Returns a function mapped linearly from one range onto another, as vanilla's {@code remap}.
     *
     * @param fromMin the value mapped to {@code toMin}
     * @param fromMax the value mapped to {@code toMax}
     * @param toMin the result for {@code fromMin}
     * @param toMax the result for {@code fromMax}
     */
    public static DensityFunction remap(DensityFunction input, float fromMin, float fromMax, float toMin, float toMax) {
        float factor = (toMax - toMin) / (fromMax - fromMin);
        float offset = toMin - fromMin * factor;

        return offset == 0.0F ? input.mul(factor) : input.mul(factor).add(offset);
    }

    /**
     * Returns a function clamped to one range and mapped onto another, as vanilla's {@code clampedMap}.
     *
     * @param fromMin the value mapped to {@code toMin}
     * @param fromMax the value mapped to {@code toMax}
     * @param toMin the result for {@code fromMin}
     * @param toMax the result for {@code fromMax}
     */
    public static DensityFunction clampedMap(
        DensityFunction input,
        float fromMin,
        float fromMax,
        float toMin,
        float toMax
    ) {
        return remap(input.clamp(fromMin, fromMax), fromMin, fromMax, toMin, toMax);
    }

    /**
     * Returns {@code whenInRange} where {@code input} lies in {@code [minInclusive, maxExclusive)} and
     * {@code whenOutOfRange} elsewhere, as vanilla's {@code rangeChoice}.
     *
     * @param input the function deciding
     * @param minInclusive the lowest value of the range
     * @param maxExclusive the upper bound of the range
     * @param whenInRange the function inside the range
     * @param whenOutOfRange the function outside it
     * @return the function
     */
    public static DensityFunction rangeChoice(
        DensityFunction input,
        float minInclusive,
        float maxExclusive,
        DensityFunction whenInRange,
        DensityFunction whenOutOfRange
    ) {
        return new RangeChoice(
            Objects.requireNonNull(input, "input"),
            minInclusive,
            maxExclusive,
            Objects.requireNonNull(whenInRange, "whenInRange"),
            Objects.requireNonNull(whenOutOfRange, "whenOutOfRange")
        );
    }

    /**
     * Returns one of several functions by the interval the input falls in, as vanilla's {@code intervalSelect}: the
     * first function below the first threshold, the next below the next, the last at and above the last.
     *
     * @param input the function deciding
     * @param thresholds the thresholds, ascending
     * @param functions one more function than thresholds
     */
    public static DensityFunction intervalSelect(
        DensityFunction input,
        float[] thresholds,
        List<DensityFunction> functions
    ) {
        if (functions.size() != thresholds.length + 1) {
            throw new IllegalArgumentException(
                "Need " + (thresholds.length + 1) + " functions for " + thresholds.length + " thresholds"
            );
        }

        for (int i = 1; i < thresholds.length; i++) {
            if (thresholds[i] < thresholds[i - 1]) {
                throw new IllegalArgumentException("Thresholds must ascend");
            }
        }

        return new IntervalSelect(Objects.requireNonNull(input, "input"), thresholds.clone(), List.copyOf(functions));
    }

    /**
     * Returns a function sampled at the corners of cells and interpolated inside them, so noises are sampled once per
     * corner instead of once per block.
     *
     * @param cellSizeXz the horizontal cell size, a divisor of 16
     * @param cellSizeY the vertical cell size
     */
    public static DensityFunction interpolated(DensityFunction input, int cellSizeXz, int cellSizeY) {
        if (cellSizeXz <= 0 || SectionPos.SECTION_SIZE % cellSizeXz != 0 || cellSizeY <= 0) {
            throw new IllegalArgumentException(
                "Cell sizes must be positive and divide 16 horizontally: " + cellSizeXz + ", " + cellSizeY
            );
        }

        return new Interpolated(Objects.requireNonNull(input, "input"), cellSizeXz, cellSizeY);
    }

    /**
     * Returns a function computed once per position however often it is used, as modern vanilla's {@code cache}:
     * wrap a subtree shared by several parts of a function.
     */
    public static DensityFunction cacheOnce(DensityFunction input) {
        return new CacheOnce(Objects.requireNonNull(input, "input"));
    }

    /**
     * Returns a function that varies only by column, sampled once per column at {@code y = 0}, as vanilla's
     * {@code cache2d}.
     *
     * @param input the function, not varying with Y
     */
    public static DensityFunction cache2d(DensityFunction input) {
        return new Cache2d(Objects.requireNonNull(input, "input"));
    }

    /**
     * Returns the terrain surface of the world's generator at a column, as modern vanilla's
     * {@code preliminary_surface_level}: the Y of the highest solid block before surface blocks and carvers. Vanilla's
     * Overworld generator is computed from its noises; other generators give theirs through their
     * {@link sayys.ccapi.api.generation.GeneratorProfile}. The value does not depend on the chunk being generated, so
     * it may feed an aquifer.
     *
     * @param fallback the surface elsewhere, which must not read the chunk either
     * @return the function
     */
    public static DensityFunction generatorSurface(DensityFunction fallback) {
        return new GeneratorSurfaceFunction(Objects.requireNonNull(fallback, "fallback"));
    }

    /**
     * Returns the depth of a block below its column's surface: {@code 1} for the topmost block that blocks motion,
     * negative above it. Useful to close caves near the surface.
     *
     * <p>It reads the chunk being generated, so it cannot be used inside {@link #interpolated}.</p>
     *
     * @return the function
     */
    public static DensityFunction depthBelowSurface() {
        return DepthBelowSurface.INSTANCE;
    }

    static DensityFunction unary(DensityFunction input, Unary type) {
        return new UnaryFunction(type, Objects.requireNonNull(input, "input"));
    }

    /** The unary maps of modern vanilla's {@code UnaryFunction}. */
    enum Unary {
        ABS,
        SQUARE,
        CUBE,
        HALF_NEGATIVE,
        QUARTER_NEGATIVE,
        NEGATE,
        SQUEEZE;

        float apply(float value) {
            return switch (this) {
                case ABS -> Math.abs(value);
                case SQUARE -> value * value;
                case CUBE -> value * value * value;
                case HALF_NEGATIVE -> value > 0.0F ? value : value * 0.5F;
                case QUARTER_NEGATIVE -> value > 0.0F ? value : value * 0.25F;
                case NEGATE -> -value;
                case SQUEEZE -> {
                    float clamped = Math.clamp(value, -1.0F, 1.0F);
                    yield clamped / 2.0F - clamped * clamped * clamped / 24.0F;
                }
            };
        }
    }

    private record Constant(float value) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            float value = this.value;

            return (sampler, x, y, z) -> value;
        }
    }

    private record NoiseFunction(
        ResourceLocation id,
        NormalNoise definition,
        double xzScale,
        double yScale,
        DensityFunction shiftX,
        DensityFunction shiftZ
    ) implements DensityFunction {
        NoiseFunction {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(definition, "definition");
        }

        @Override
        public DensitySampler compile(CompileContext context) {
            Noise noise = context.noise(this.id, this.definition);
            double xz = this.xzScale;
            double ys = this.yScale;

            if (this.shiftX == null) {
                return (sampler, x, y, z) -> noise.get(x * xz, y * ys, z * xz);
            }

            DensitySampler sx = this.shiftX.compile(context);
            DensitySampler sz = this.shiftZ.compile(context);

            return (sampler, x, y, z) -> noise.get(
                x * xz + sx.sample(sampler, x, y, z),
                y * ys,
                z * xz + sz.sample(sampler, x, y, z)
            );
        }
    }

    private record YClampedGradient(int fromY, int toY, float fromValue, float toValue) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            int from = this.fromY;
            int to = this.toY;
            float start = this.fromValue;
            float factor = (this.toValue - this.fromValue) / (to - from);

            return (sampler, x, y, z) -> start + (Math.clamp(y, from, to) - from) * factor;
        }
    }

    private record AnchoredYClampedGradient(VerticalAnchor fromY, VerticalAnchor toY, float fromValue, float toValue)
        implements
            DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            WorldGenerationContext generation = context.generation();

            return yClampedGradient(
                this.fromY.resolveY(generation),
                this.toY.resolveY(generation),
                this.fromValue,
                this.toValue
            ).compile(context);
        }
    }

    private record Binary(Type type, DensityFunction left, DensityFunction right) implements DensityFunction {
        enum Type {
            ADD,
            MUL,
            MIN,
            MAX
        }

        Binary {
            Objects.requireNonNull(left, "left");
            Objects.requireNonNull(right, "right");
        }

        @Override
        public DensitySampler compile(CompileContext context) {
            DensitySampler left = this.left.compile(context);
            DensitySampler right = this.right.compile(context);

            if (this.right instanceof Constant(float constant)) {
                return withConstant(this.type, left, constant);
            }

            if (this.left instanceof Constant(float constant) && this.type != Type.MUL) {
                return withConstant(this.type, right, constant);
            }

            if (this.left instanceof Constant(float constant)) {
                return constant == 0.0F
                    ? (sampler, x, y, z) -> 0.0F
                    : (sampler, x, y, z) -> constant * right.sample(sampler, x, y, z);
            }

            return switch (this.type) {
                case ADD -> (sampler, x, y, z) -> left.sample(sampler, x, y, z) + right.sample(sampler, x, y, z);
                case MUL -> (sampler, x, y, z) -> {
                    float value = left.sample(sampler, x, y, z);

                    return value == 0.0F ? 0.0F : value * right.sample(sampler, x, y, z);
                };
                case MIN -> (sampler, x, y, z) -> Math.min(
                    left.sample(sampler, x, y, z),
                    right.sample(sampler, x, y, z)
                );
                case MAX -> (sampler, x, y, z) -> Math.max(
                    left.sample(sampler, x, y, z),
                    right.sample(sampler, x, y, z)
                );
            };
        }

        private static DensitySampler withConstant(Type type, DensitySampler input, float constant) {
            return switch (type) {
                case ADD -> (sampler, x, y, z) -> input.sample(sampler, x, y, z) + constant;
                case MUL -> (sampler, x, y, z) -> input.sample(sampler, x, y, z) * constant;
                case MIN -> (sampler, x, y, z) -> Math.min(input.sample(sampler, x, y, z), constant);
                case MAX -> (sampler, x, y, z) -> Math.max(input.sample(sampler, x, y, z), constant);
            };
        }
    }

    private record Clamp(DensityFunction input, float min, float max) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            DensitySampler in = this.input.compile(context);
            float lo = this.min;
            float hi = this.max;

            return (sampler, x, y, z) -> Math.clamp(in.sample(sampler, x, y, z), lo, hi);
        }
    }

    private record UnaryFunction(Unary type, DensityFunction input) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            DensitySampler in = this.input.compile(context);
            Unary map = this.type;

            return (sampler, x, y, z) -> map.apply(in.sample(sampler, x, y, z));
        }
    }

    private record RangeChoice(
        DensityFunction input,
        float minInclusive,
        float maxExclusive,
        DensityFunction whenInRange,
        DensityFunction whenOutOfRange
    ) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            DensitySampler in = this.input.compile(context);
            DensitySampler inside = this.whenInRange.compile(context);
            DensitySampler outside = this.whenOutOfRange.compile(context);
            float lo = this.minInclusive;
            float hi = this.maxExclusive;

            return (sampler, x, y, z) -> {
                float value = in.sample(sampler, x, y, z);

                return value >= lo && value < hi ? inside.sample(sampler, x, y, z) : outside.sample(sampler, x, y, z);
            };
        }
    }

    private record IntervalSelect(DensityFunction input, float[] thresholds, List<DensityFunction> functions)
        implements
            DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            DensitySampler in = this.input.compile(context);
            DensitySampler[] samplers = this.functions.stream()
                .map(function -> function.compile(context))
                .toArray(DensitySampler[]::new);
            float[] limits = this.thresholds;

            return (sampler, x, y, z) -> {
                float value = in.sample(sampler, x, y, z);
                int index = limits.length;

                for (int i = 0; i < limits.length; i++) {
                    if (value < limits[i]) {
                        index = i;
                        break;
                    }
                }

                return samplers[index].sample(sampler, x, y, z);
            };
        }
    }

    private record Interpolated(DensityFunction input, int cellSizeXz, int cellSizeY) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            int slot = context.beginInterpolation();
            DensitySampler in;

            try {
                in = this.input.compile(context);
            } finally {
                context.endInterpolation();
            }

            int xz = this.cellSizeXz;
            int ys = this.cellSizeY;

            return (sampler, x, y, z) -> sampler.interpolate(slot, in, xz, ys, x, y, z);
        }
    }

    private record CacheOnce(DensityFunction input) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            DensitySampler in = this.input.compile(context);
            int slot = context.nextCacheSlot();

            return (sampler, x, y, z) -> sampler.cached(slot, in, x, y, z);
        }
    }

    private record Cache2d(DensityFunction input) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            DensitySampler in = this.input.compile(context);

            return new DensitySampler() {
                private final ThreadLocal<long[]> last = ThreadLocal.withInitial(() -> new long[]{Long.MIN_VALUE, 0L});

                @Override
                public float sample(SamplerContext sampler, int x, int y, int z) {
                    long[] cache = this.last.get();
                    long column = (long) x << 32 | z & 0xFFFFFFFFL;

                    if (cache[0] != column) {
                        cache[0] = column;
                        cache[1] = Float.floatToRawIntBits(in.sample(sampler, x, 0, z));
                    }

                    return Float.intBitsToFloat((int) cache[1]);
                }
            };
        }
    }

    private record GeneratorSurfaceFunction(DensityFunction fallback) implements DensityFunction {
        @Override
        public DensitySampler compile(CompileContext context) {
            World world = context.world();
            TerrainSurface surface = world == null ? null : GeneratorSurfaces.of(world);

            if (surface == null) {
                return this.fallback.compile(context);
            }

            return (sampler, x, y, z) -> surface.surfaceAt(x, z);
        }
    }

    private enum DepthBelowSurface implements DensityFunction {
        INSTANCE;

        @Override
        public DensitySampler compile(CompileContext context) {
            if (context.isInterpolating()) {
                throw new IllegalStateException(
                    "depthBelowSurface() reads the chunk being generated and cannot be interpolated"
                );
            }

            return (sampler, x, y, z) -> sampler.surfaceY(x, z) - y;
        }
    }
}
