package sayys.ccapi.api.material;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.density.CompileContext;
import sayys.ccapi.api.noise.PositionalRandomFactory;
import sayys.ccapi.api.noise.RandomSource;
import sayys.ccapi.api.placement.WorldGenerationContext;

/**
 * What material rules compile against, once per world: its density functions and noises, its randoms by name and
 * its vertical extent.
 *
 * <p>Mirrors the compile side of modern vanilla {@code net.minecraft.world.level.levelgen.material.MaterialRuleContext}.</p>
 */
public final class MaterialSetup {
    private final @Nullable World world;
    private final CompileContext density;
    private final PositionalRandomFactory random;
    private final WorldGenerationContext generation;

    /**
     * Creates the setup of a world.
     *
     * @param seed the world seed
     * @param world the world, or {@code null} outside one
     * @param density the context density functions compile in, which also seeds noises by their ids
     * @param generation the world's vertical extent
     */
    public MaterialSetup(long seed, @Nullable World world, CompileContext density, WorldGenerationContext generation) {
        this.world = world;
        this.density = Objects.requireNonNull(density, "density");
        this.generation = Objects.requireNonNull(generation, "generation");
        this.random = RandomSource.xoroshiro(seed).forkPositional();
    }

    /**
     * Returns the world.
     *
     * @return the world, or {@code null} outside one
     */
    public @Nullable World world() {
        return this.world;
    }

    /** Returns the context density functions and noises compile in. */
    public CompileContext density() {
        return this.density;
    }

    /** Returns the world's vertical extent, against which anchors resolve. */
    public WorldGenerationContext generation() {
        return this.generation;
    }

    /**
     * Returns the positional random of a name, as modern vanilla's {@code RandomState.getOrCreateRandomFactory}: the
     * world seed's random forked by the name's hash.
     *
     * @param name the name, such as {@code minecraft:deepslate}
     */
    public PositionalRandomFactory random(ResourceLocation name) {
        return this.random.fromHashOf(name.toString()).forkPositional();
    }
}
