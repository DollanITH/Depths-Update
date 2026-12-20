package sayys.ccapi.platform.placement;

import net.minecraft.block.BlockFalling;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Falling blocks that ore features place on solid ground book no block tick: the tick would find them supported and
 * do nothing, and ore features place many, gravel above all. Those placed over air or fluid book theirs and fall, as
 * before. Applied by {@code MixinBlockFallingOreTicks}; without it every one books its tick.
 */
public final class OreFalls {
    /** Set on the server thread while an ore feature places blocks, as vanilla's {@link BlockFalling#fallInstantly}. */
    private static boolean placingOres;

    private OreFalls() {}

    static void setPlacingOres(boolean placing) {
        placingOres = placing;
    }

    /**
     * Tests whether a falling block an ore feature just placed rests on ground it cannot fall through. A block below
     * in a chunk that is not loaded counts as unknown, so the block books its tick.
     *
     * @param world the world
     * @param pos the falling block's position
     * @return {@code true} if its tick can be left out
     */
    public static boolean settled(World world, BlockPos pos) {
        if (!placingOres) {
            return false;
        }

        BlockPos below = pos.down();

        return world.isBlockLoaded(below)
            && !world.isAirBlock(below)
            && !BlockFalling.canFallThrough(world.getBlockState(below));
    }
}
