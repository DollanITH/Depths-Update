package sayys.ccapi.api.density;

/**
 * A density function compiled for one world, ready to sample.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.densityfunction.DensitySampler}, without volume
 * sampling. Samplers are immutable and may be shared between threads; per-chunk state lives in the
 * {@link SamplerContext}.</p>
 */
@FunctionalInterface
public interface DensitySampler {
    /**
     * Samples the density at a block.
     *
     * @param context the sampling context of the chunk being generated, or {@link SamplerContext#unbounded()}
     * @param x the block X coordinate
     * @param y the block Y coordinate
     * @param z the block Z coordinate
     */
    float sample(SamplerContext context, int x, int y, int z);
}
