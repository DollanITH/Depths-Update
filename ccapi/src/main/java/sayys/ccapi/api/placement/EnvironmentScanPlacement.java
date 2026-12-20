package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.HeightInfo;

/**
 * Walks up or down from a position to the first block matching a target, for example to find a cave floor or
 * ceiling, and drops the position if none is found.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.EnvironmentScanPlacement}.</p>
 *
 * @param directionOfSearch {@link EnumFacing#UP} or {@link EnumFacing#DOWN}
 * @param targetCondition the block to find
 * @param allowedSearchCondition the blocks the walk may pass through
 * @param maxSteps the longest walk, from 1 to 32
 */
public record EnvironmentScanPlacement(
    EnumFacing directionOfSearch,
    BlockPredicate targetCondition,
    BlockPredicate allowedSearchCondition,
    int maxSteps
) implements PlacementModifier {
    private static final int MAX_STEPS = 32;

    /**
     * Validates the arguments.
     *
     * @throws IllegalArgumentException if the direction is horizontal or the step count is outside 1 to 32
     */
    public EnvironmentScanPlacement {
        Objects.requireNonNull(targetCondition, "targetCondition");
        Objects.requireNonNull(allowedSearchCondition, "allowedSearchCondition");

        if (directionOfSearch.getAxis() != EnumFacing.Axis.Y) {
            throw new IllegalArgumentException("Direction must be vertical: " + directionOfSearch);
        }

        if (maxSteps < 1 || maxSteps > MAX_STEPS) {
            throw new IllegalArgumentException("Steps must lie within 1 and " + MAX_STEPS + ": " + maxSteps);
        }
    }

    /**
     * Returns a modifier walking through blocks matching {@code allowedSearchCondition}.
     *
     * @param directionOfSearch {@link EnumFacing#UP} or {@link EnumFacing#DOWN}
     * @param targetCondition the block to find
     * @param allowedSearchCondition the blocks the walk may pass through
     * @param maxSteps the longest walk, from 1 to 32
     */
    public static EnvironmentScanPlacement scanningFor(
        EnumFacing directionOfSearch,
        BlockPredicate targetCondition,
        BlockPredicate allowedSearchCondition,
        int maxSteps
    ) {
        return new EnvironmentScanPlacement(directionOfSearch, targetCondition, allowedSearchCondition, maxSteps);
    }

    /**
     * Returns a modifier walking through any block.
     *
     * @param directionOfSearch {@link EnumFacing#UP} or {@link EnumFacing#DOWN}
     * @param targetCondition the block to find
     * @param maxSteps the longest walk, from 1 to 32
     */
    public static EnvironmentScanPlacement scanningFor(
        EnumFacing directionOfSearch,
        BlockPredicate targetCondition,
        int maxSteps
    ) {
        return scanningFor(directionOfSearch, targetCondition, BlockPredicate.alwaysTrue(), maxSteps);
    }

    @Override
    public void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output) {
        World world = context.world();
        HeightInfo height = CCAPI.getHeightInfo(world);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(origin);

        if (!this.allowedSearchCondition.test(world, pos)) {
            return;
        }

        for (int i = 0; i < this.maxSteps; i++) {
            if (this.targetCondition.test(world, pos)) {
                output.accept(pos.toImmutable());

                return;
            }

            pos.move(this.directionOfSearch);

            if (!height.isInBounds(pos.getY())) {
                return;
            }

            if (!this.allowedSearchCondition.test(world, pos)) {
                break;
            }
        }

        if (this.targetCondition.test(world, pos)) {
            output.accept(pos.toImmutable());
        }
    }
}
