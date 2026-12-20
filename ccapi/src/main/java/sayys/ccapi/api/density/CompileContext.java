package sayys.ccapi.api.density;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.noise.Noise;
import sayys.ccapi.api.noise.NormalNoise;
import sayys.ccapi.api.noise.PositionalRandomFactory;
import sayys.ccapi.api.noise.RandomSource;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.api.underground.UndergroundSettings;

/**
 * What compiling density functions for one world needs: its noises, seeded from the world seed by name as modern
 * vanilla's {@code RandomState} seeds them, and the interpolated subtrees.
 */
public final class CompileContext {
    private final PositionalRandomFactory random;
    private final @Nullable World world;
    private final Map<ResourceLocation, NoiseEntry> noises = new HashMap<>();
    private int interpolationSlots;
    private int cacheSlots;
    private int interpolationDepth;

    /**
     * Creates the context of a world seed.
     *
     * @param seed the world seed
     */
    public CompileContext(long seed) {
        this(seed, null);
    }

    /**
     * Creates the context of a world, which functions such as {@link DensityFunctions#generatorSurface} read.
     *
     * @param seed the world seed
     * @param world the world, or {@code null} to compile without one
     */
    public CompileContext(long seed, @Nullable World world) {
        this.random = RandomSource.xoroshiro(seed).forkPositional();
        this.world = world;
    }

    /**
     * Returns the world the functions are compiled for.
     *
     * @return the world, or {@code null} without one
     */
    public @Nullable World world() {
        return this.world;
    }

    /**
     * Returns the vertical extent anchored heights resolve in: the world's, or modern vanilla's Overworld without a
     * world.
     */
    public WorldGenerationContext generation() {
        return this.world == null
            ? new WorldGenerationContext(
                HeightLayout.MODERN_OVERWORLD.minY(),
                HeightLayout.MODERN_OVERWORLD.height(),
                UndergroundSettings.DEFAULT_SEA_LEVEL
            )
            : WorldGenerationContext.of(this.world);
    }

    /**
     * Returns the noise of an id in this world, created from its definition on first use.
     *
     * @param id the noise id, which seeds it
     * @throws IllegalArgumentException if the id was used with another definition
     */
    public Noise noise(ResourceLocation id, NormalNoise definition) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(definition, "definition");
        NoiseEntry entry = this.noises.computeIfAbsent(
            id,
            key -> new NoiseEntry(definition, definition.create(this.random.fromHashOf(key.toString())))
        );

        if (!entry.definition().equals(definition)) {
            throw new IllegalArgumentException(
                "Noise " + id + " is defined twice: " + entry.definition() + " and " + definition
            );
        }

        return entry.noise();
    }

    /** Returns the number of interpolation slots handed out, the size {@link SamplerContext}s need. */
    public int interpolationSlots() {
        return this.interpolationSlots;
    }

    /**
     * Tests whether the function being compiled lies inside an {@link DensityFunctions#interpolated} subtree, where
     * only positions, not per-block inputs of the chunk, may be used.
     */
    public boolean isInterpolating() {
        return this.interpolationDepth > 0;
    }

    /**
     * Compiles a function that must give the same value whichever chunk is being generated, such as the inputs of an
     * aquifer: like an interpolated subtree, it may not read the chunk.
     *
     * @return the sampler
     * @throws IllegalStateException if the function reads the chunk, as {@link DensityFunctions#depthBelowSurface()}
     */
    public DensitySampler compileChunkIndependent(DensityFunction function) {
        this.interpolationDepth++;

        try {
            return function.compile(this);
        } finally {
            this.interpolationDepth--;
        }
    }

    int nextCacheSlot() {
        return this.cacheSlots++;
    }

    int beginInterpolation() {
        this.interpolationDepth++;

        return this.interpolationSlots++;
    }

    void endInterpolation() {
        this.interpolationDepth--;
    }

    private record NoiseEntry(NormalNoise definition, Noise noise) {}
}
