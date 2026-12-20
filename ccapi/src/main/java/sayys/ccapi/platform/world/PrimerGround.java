package sayys.ccapi.platform.world;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.ChunkPrimer;

import sayys.ccapi.core.PrimerGeometry;

/** Vanilla's ground search of a generation buffer, for every primer geometry. */
public final class PrimerGround {
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();

    private PrimerGround() {}

    /**
     * Finds what {@code ChunkPrimer.findGroundBlockIdx} finds. Vanilla's offset is off by one column: it searches the
     * column after the requested one and returns the block above its ground. End cities and woodland mansions take
     * their height from it.
     */
    public static int find(ChunkPrimer primer, PrimerGeometry geometry, int x, int z) {
        int column = (x << 4 | z) + 1;
        int searchedX = column >> 4 & 15;
        int searchedZ = column & 15;

        for (int y = geometry.maxY() - 2; y >= geometry.minY(); --y) {
            IBlockState state = primer.getBlockState(searchedX, y, searchedZ);

            if (state != null && state != AIR) {
                return y + 1;
            }
        }

        return geometry.minY();
    }
}
