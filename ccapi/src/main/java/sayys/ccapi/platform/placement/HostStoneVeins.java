package sayys.ccapi.platform.placement;

import com.google.common.base.Predicate;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.HostStones;

/**
 * Host stones in 1.12.2 ore veins ({@code WorldGenMinable}).
 */
public final class HostStoneVeins {
    private HostStoneVeins() {}

    /**
     * Decides a block of a vein. Where the block is a registered host stone and the vein replaces stone, places
     * the host's variant of the ore itself and tells the vein to skip the block; elsewhere keeps the vein's own
     * decision.
     *
     * @param world the world
     * @param pos the position
     * @param replaced the block at the position
     * @param ore the ore of the vein
     * @param target the vein's test of blocks to replace
     * @param replaceable the vein's own decision
     * @return whether the vein places its ore unchanged
     */
    public static boolean place(
        World world,
        BlockPos pos,
        IBlockState replaced,
        IBlockState ore,
        Predicate<IBlockState> target,
        boolean replaceable
    ) {
        HostStones.Host host = HostStones.find(replaced);

        if (host == null || !replaceable && !target.apply(Blocks.STONE.getDefaultState())) {
            return replaceable;
        }

        IBlockState variant = host.variant().apply(ore);

        if (variant != null) {
            world.setBlockState(pos, variant, FeatureWrites.FLAGS);
        }

        return false;
    }
}
