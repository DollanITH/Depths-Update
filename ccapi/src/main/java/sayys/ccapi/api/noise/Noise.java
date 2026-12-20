package sayys.ccapi.api.noise;

/**
 * A continuous noise function in two or three dimensions.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.synth.Noise}, without the volume sampling
 * of the density pipeline. Values are {@code float}, as in modern vanilla.</p>
 */
public interface Noise {
    /**
     * Samples the noise in two dimensions, the plane {@code y = 0} of the three-dimensional noise.
     *
     * @param x the first coordinate, in X
     * @param z the second coordinate, in Z
     */
    float get(double x, double z);

    /** Samples the noise in three dimensions. */
    float get(double x, double y, double z);

    /**
     * Returns a bound of the noise's absolute value: every sample lies within {@code -maxValue()} and
     * {@code maxValue()}.
     */
    float maxValue();
}
