package sayys.ccapi.api.generation;

import java.util.Objects;
import java.util.function.Function;

import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.api.density.TerrainSurface;

/**
 * What a chunk generator does itself in a world extended beyond {@code 0..255}. Caves &amp; Cliffs API does the rest:
 * it fills below {@code y = 0}, places the bedrock floor and runs the primer processors.
 *
 * <p>Build one with {@link #builder()} and register it with {@link GeneratorProfiles}. Every part is off unless
 * set.</p>
 */
@Experimental
public final class GeneratorProfile {
    /** Nothing declared: Caves &amp; Cliffs API completes the generator's chunks, as for any unknown generator. */
    public static final GeneratorProfile NONE = builder().build();

    private final boolean fillsDepth;
    private final boolean placesBedrock;
    private final boolean runsUnderground;
    private final @Nullable Function<? super World, ? extends TerrainSurface> surface;

    private GeneratorProfile(Builder builder) {
        this.fillsDepth = builder.fillsDepth;
        this.placesBedrock = builder.placesBedrock;
        this.runsUnderground = builder.runsUnderground;
        this.surface = builder.surface;
    }

    /**
     * Starts a profile with nothing declared.
     *
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Whether the generator fills the range below {@code y = 0} itself. Caves &amp; Cliffs API then fills nothing there
     * and leaves the generator's carvers alone.
     */
    public boolean fillsDepth() {
        return this.fillsDepth;
    }

    /**
     * Whether the generator places its own bedrock floor at the bottom of the world. Caves &amp; Cliffs API then keeps
     * the bedrock the generator writes and places no floor of its own.
     */
    public boolean placesBedrock() {
        return this.placesBedrock;
    }

    /**
     * Whether the generator runs the registered primer processors itself, at a moment of its choosing. Caves &amp;
     * Cliffs API then does not run them after generation.
     */
    public boolean runsUnderground() {
        return this.runsUnderground;
    }

    /** Whether the generator estimates its surface for aquifers and noise caves. */
    public boolean hasSurface() {
        return this.surface != null;
    }

    /**
     * Creates the generator's surface estimate for a world, as
     * {@link sayys.ccapi.api.density.DensityFunctions#generatorSurface} reads it; Caves &amp; Cliffs API asks once
     * per world.
     *
     * @return the estimate, or {@code null} if the generator gives none
     */
    public @Nullable TerrainSurface surface(World world) {
        return this.surface != null ? this.surface.apply(world) : null;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof GeneratorProfile profile
            && profile.fillsDepth == this.fillsDepth
            && profile.placesBedrock == this.placesBedrock
            && profile.runsUnderground == this.runsUnderground
            && Objects.equals(profile.surface, this.surface);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.fillsDepth, this.placesBedrock, this.runsUnderground, this.surface);
    }

    @Override
    public String toString() {
        return "GeneratorProfile[fillsDepth="
            + this.fillsDepth
            + ", placesBedrock="
            + this.placesBedrock
            + ", runsUnderground="
            + this.runsUnderground
            + ", surface="
            + this.hasSurface()
            + "]";
    }

    /** Builds a {@link GeneratorProfile}. */
    public static final class Builder {
        private boolean fillsDepth;
        private boolean placesBedrock;
        private boolean runsUnderground;
        private @Nullable Function<? super World, ? extends TerrainSurface> surface;

        private Builder() {}

        /**
         * Declares whether the generator generates the range below {@code y = 0} itself.
         *
         * @return this builder
         * @see GeneratorProfile#fillsDepth()
         */
        public Builder fillsDepth(boolean value) {
            this.fillsDepth = value;

            return this;
        }

        /**
         * Declares whether the generator places its own bedrock floor.
         *
         * @return this builder
         * @see GeneratorProfile#placesBedrock()
         */
        public Builder placesBedrock(boolean value) {
            this.placesBedrock = value;

            return this;
        }

        /**
         * Declares whether the generator runs the registered primer processors itself.
         *
         * @return this builder
         * @see GeneratorProfile#runsUnderground()
         */
        public Builder runsUnderground(boolean value) {
            this.runsUnderground = value;

            return this;
        }

        /**
         * Declares the generator's surface estimate, created once per world.
         *
         * @param factory creates the estimate for a world; may return {@code null} for worlds it has none for
         * @return this builder
         * @see GeneratorProfile#surface(World)
         */
        public Builder surface(Function<? super World, ? extends TerrainSurface> factory) {
            this.surface = Objects.requireNonNull(factory, "factory");

            return this;
        }

        /** Builds the profile. */
        public GeneratorProfile build() {
            return new GeneratorProfile(this);
        }
    }
}
