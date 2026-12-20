package sayys.ccapi.api.placement;

import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

/**
 * How features change blocks while a chunk is populated.
 *
 * <p>Write with {@link #FLAGS} in features of your own: it sends the change to clients without notifying neighbours or
 * observers. Notifying them at the edge of the loaded chunks generates the next chunk, which Forge reports as cascading
 * worldgen lag.</p>
 */
public final class FeatureWrites {
    /** The flags of {@link World#setBlockState(net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, int)}: send to clients, no observers. */
    public static final int FLAGS = Constants.BlockFlags.SEND_TO_CLIENTS | Constants.BlockFlags.NO_OBSERVERS;

    private FeatureWrites() {}
}
