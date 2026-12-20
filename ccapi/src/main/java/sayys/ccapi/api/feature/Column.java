package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A vertical run of open blocks, such as the air between a cave's floor and ceiling, with the Y of its floor and
 * ceiling where they were found.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.Column}: a range with both edges, a ray with
 * one, or a line with none.</p>
 *
 * @param floor the Y of the block below the run, if found
 * @param ceiling the Y of the block above the run, if found
 */
public record Column(OptionalInt floor, OptionalInt ceiling) {
    public Column {
        Objects.requireNonNull(floor, "floor");
        Objects.requireNonNull(ceiling, "ceiling");

        if (floor.isPresent() && ceiling.isPresent() && ceiling.getAsInt() - floor.getAsInt() - 1 < 0) {
            throw new IllegalArgumentException("Column of negative height: " + floor + " to " + ceiling);
        }
    }

    /**
     * Returns the number of open blocks between the edges.
     *
     * @return the height, if both edges were found
     */
    public OptionalInt height() {
        return this.floor.isPresent() && this.ceiling.isPresent()
            ? OptionalInt.of(this.ceiling.getAsInt() - this.floor.getAsInt() - 1)
            : OptionalInt.empty();
    }

    /** Returns this column with another floor. */
    public Column withFloor(OptionalInt floor) {
        return new Column(floor, this.ceiling);
    }

    /** Returns this column with another ceiling. */
    public Column withCeiling(OptionalInt ceiling) {
        return new Column(this.floor, ceiling);
    }

    /**
     * Scans up and down from a position through blocks inside the column, at most {@code searchRange - 1} blocks
     * each way, and keeps an edge where the scan stops on a valid edge block.
     *
     * @param pos the start, which must be inside the column
     * @param searchRange the range of the scan
     * @param inside tests the blocks of the column
     * @param validEdge tests the blocks that can end it
     * @return the column, or empty if the start is not inside
     */
    public static Optional<Column> scan(
        World world,
        BlockPos pos,
        int searchRange,
        Predicate<IBlockState> inside,
        Predicate<IBlockState> validEdge
    ) {
        if (!inside.test(world.getBlockState(pos))) {
            return Optional.empty();
        }

        OptionalInt ceiling = scanDirection(world, pos, searchRange, inside, validEdge, EnumFacing.UP);
        OptionalInt floor = scanDirection(world, pos, searchRange, inside, validEdge, EnumFacing.DOWN);

        return Optional.of(new Column(floor, ceiling));
    }

    private static OptionalInt scanDirection(
        World world,
        BlockPos start,
        int searchRange,
        Predicate<IBlockState> inside,
        Predicate<IBlockState> validEdge,
        EnumFacing direction
    ) {
        BlockPos pos = start;

        for (int i = 1; i < searchRange && inside.test(world.getBlockState(pos)); i++) {
            pos = pos.offset(direction);
        }

        return validEdge.test(world.getBlockState(pos)) ? OptionalInt.of(pos.getY()) : OptionalInt.empty();
    }
}
