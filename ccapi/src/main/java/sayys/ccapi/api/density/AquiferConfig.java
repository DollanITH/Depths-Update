package sayys.ccapi.api.density;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.placement.VerticalAnchor;

/**
 * The inputs of a dimension's aquifer, which decides whether carved space holds water, lava or air.
 *
 * <p>Mirrors modern vanilla's {@code Aquifer.Config}. Every function must give the same value whichever chunk is
 * generated, so {@link DensityFunctions#depthBelowSurface()} cannot be used here: {@code surfaceLevel} estimates the
 * surface instead, for example with {@link DensityFunctions#generatorSurface}.</p>
 *
 * @param barrier the barrier noise, separating aquifers of different levels
 * @param fluidLevelFloodedness decides which aquifers are flooded, partly flooded or dry
 * @param fluidLevelSpread varies the levels of partly flooded aquifers
 * @param lava turns deep aquifers into lava
 * @param exclusion keeps aquifers dry where positive; {@code null} for nowhere
 * @param surfaceLevel the estimated surface Y, sampled per column at {@code y = 0}
 * @param maxY the highest height the aquifer decides, resolved in each world, such as {@code VerticalAnchor.seaLevel()};
 *     above it carved space is air, as without an aquifer
 */
public record AquiferConfig(
    DensityFunction barrier,
    DensityFunction fluidLevelFloodedness,
    DensityFunction fluidLevelSpread,
    DensityFunction lava,
    @Nullable DensityFunction exclusion,
    DensityFunction surfaceLevel,
    VerticalAnchor maxY
) {
    public AquiferConfig {
        Objects.requireNonNull(barrier, "barrier");
        Objects.requireNonNull(fluidLevelFloodedness, "fluidLevelFloodedness");
        Objects.requireNonNull(fluidLevelSpread, "fluidLevelSpread");
        Objects.requireNonNull(lava, "lava");
        Objects.requireNonNull(surfaceLevel, "surfaceLevel");
        Objects.requireNonNull(maxY, "maxY");
    }
}
