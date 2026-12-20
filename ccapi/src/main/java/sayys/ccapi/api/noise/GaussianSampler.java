package sayys.ccapi.api.noise;

/** Marsaglia's polar method over a source's doubles, as modern vanilla's {@code MarsagliaPolarGaussian}. */
final class GaussianSampler {
    private final RandomSource source;
    private double nextNextGaussian;
    private boolean haveNextNextGaussian;

    GaussianSampler(RandomSource source) {
        this.source = source;
    }

    void reset() {
        this.haveNextNextGaussian = false;
    }

    double nextGaussian() {
        if (this.haveNextNextGaussian) {
            this.haveNextNextGaussian = false;

            return this.nextNextGaussian;
        }

        double x;
        double y;
        double radiusSquared;

        do {
            x = 2.0 * this.source.nextDouble() - 1.0;
            y = 2.0 * this.source.nextDouble() - 1.0;
            radiusSquared = x * x + y * y;
        } while (radiusSquared >= 1.0 || radiusSquared == 0.0);

        double multiplier = Math.sqrt(-2.0 * Math.log(radiusSquared) / radiusSquared);
        this.nextNextGaussian = y * multiplier;
        this.haveNextNextGaussian = true;

        return x * multiplier;
    }
}
