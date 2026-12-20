package sayys.ccapi.api.height;

import java.util.Objects;
import java.util.function.IntPredicate;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.generation.PrimerProcessor;
import sayys.ccapi.api.util.BlockSpec;

/**
 * How chunks of generators other than the vanilla overworld generator, which only fill
 * {@code 0..255}, are completed below {@code y = 0}.
 *
 * @param mode the fill mode
 * @param filler the block to fill with, or {@code null} for each column's own base block (stone in
 *     stone columns). Stone types such as deepslate are added afterwards by {@link PrimerProcessor}s.
 */
public record DepthFill(Mode mode, @Nullable BlockSpec filler) {
    /** Leaves the range below {@code y = 0} empty. */
    public static final DepthFill NONE = new DepthFill(Mode.NONE, null);

    /** Fills below {@code y = 0} and carves caves into it. */
    public static final DepthFill EXTEND = new DepthFill(Mode.EXTEND, null);

    /** Height of the window above {@code y = 0} that decides whether a column has terrain. */
    public static final int TERRAIN_PROBE_HEIGHT = 16;

    public DepthFill {
        Objects.requireNonNull(mode, "mode");

        if (mode == Mode.NONE && filler != null) {
            throw new IllegalArgumentException("NONE takes no filler block");
        }
    }

    /**
     * Creates an {@link Mode#EXTEND} fill with a fixed filler block.
     *
     * @param filler the block reference
     * @return the depth fill
     */
    public static DepthFill extend(BlockSpec filler) {
        return new DepthFill(Mode.EXTEND, Objects.requireNonNull(filler, "filler"));
    }

    /**
     * Creates an {@link Mode#EXTEND} fill with a fixed filler block state.
     *
     * @param filler the block state; its metadata selects the variant
     * @return the depth fill
     */
    public static DepthFill extend(IBlockState filler) {
        Block block = filler.getBlock();

        return extend(new BlockSpec(String.valueOf(block.getRegistryName()), block.getMetaFromState(filler)));
    }

    /**
     * Tests whether a column has terrain to extend downwards. Columns that are empty near {@code y = 0}, as in void or
     * sky worlds, are left alone.
     *
     * @param isFilledAt whether the column holds a non-air block at a Y coordinate
     */
    public static boolean columnHasTerrain(IntPredicate isFilledAt) {
        for (int y = 0; y < TERRAIN_PROBE_HEIGHT; y++) {
            if (isFilledAt.test(y)) {
                return true;
            }
        }

        return false;
    }

    /** Fill mode. */
    public enum Mode {
        /** Nothing is placed below {@code y = 0}. */
        NONE,
        /** Columns with terrain are filled down to {@code minY} on a bedrock floor. */
        EXTEND
    }
}
