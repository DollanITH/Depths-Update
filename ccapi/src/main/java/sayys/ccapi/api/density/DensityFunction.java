package sayys.ccapi.api.density;

/**
 * A density field over block positions, built from {@link DensityFunctions} and the operators below, and compiled per
 * world into a {@link DensitySampler}.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.densityfunction.DensityFunction}, with the same
 * {@code float} arithmetic, so functions from vanilla's {@code NoiseRouterData} can be written unchanged.</p>
 */
public interface DensityFunction {
    /**
     * Compiles this function for a world.
     *
     * @param context the world's compile context
     * @return the sampler
     */
    DensitySampler compile(CompileContext context);

    /** Returns this function plus another. */
    default DensityFunction add(DensityFunction other) {
        return DensityFunctions.add(this, other);
    }

    /**
     * Returns this function plus a constant.
     *
     * @param value the constant
     */
    default DensityFunction add(float value) {
        return DensityFunctions.add(this, DensityFunctions.constant(value));
    }

    /** Returns this function minus another. */
    default DensityFunction sub(DensityFunction other) {
        return DensityFunctions.add(this, other.negate());
    }

    /** Returns this function times another. */
    default DensityFunction mul(DensityFunction other) {
        return DensityFunctions.mul(this, other);
    }

    /**
     * Returns this function times a constant.
     *
     * @param value the constant
     */
    default DensityFunction mul(float value) {
        return DensityFunctions.mul(this, DensityFunctions.constant(value));
    }

    /**
     * Returns this function clamped to a range.
     *
     * @param min the lowest value
     * @param max the highest value
     */
    default DensityFunction clamp(float min, float max) {
        return DensityFunctions.clamp(this, min, max);
    }

    /** Returns the absolute value of this function. */
    default DensityFunction abs() {
        return DensityFunctions.unary(this, DensityFunctions.Unary.ABS);
    }

    /** Returns the square of this function. */
    default DensityFunction square() {
        return DensityFunctions.unary(this, DensityFunctions.Unary.SQUARE);
    }

    /** Returns the cube of this function. */
    default DensityFunction cube() {
        return DensityFunctions.unary(this, DensityFunctions.Unary.CUBE);
    }

    /** Returns this function with negative values halved. */
    default DensityFunction halfNegative() {
        return DensityFunctions.unary(this, DensityFunctions.Unary.HALF_NEGATIVE);
    }

    /** Returns this function with negative values quartered. */
    default DensityFunction quarterNegative() {
        return DensityFunctions.unary(this, DensityFunctions.Unary.QUARTER_NEGATIVE);
    }

    /** Returns the negation of this function. */
    default DensityFunction negate() {
        return DensityFunctions.unary(this, DensityFunctions.Unary.NEGATE);
    }

    /**
     * Returns this function clamped to {@code -1..1} and squeezed as modern vanilla's {@code squeeze},
     * {@code x / 2 - x^3 / 24}.
     */
    default DensityFunction squeeze() {
        return DensityFunctions.unary(this, DensityFunctions.Unary.SQUEEZE);
    }
}
