package sayys.ccapi;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.placement.WritableArea;

/** A world without chunks: blocks by position, over which it keeps what was set. */
public final class TestWorld extends World {
    private final Function<BlockPos, IBlockState> terrain;
    private final @Nullable WritableArea area;
    private final Map<BlockPos, IBlockState> changed = new HashMap<>();
    private final Set<BlockPos> ticked = new HashSet<>();

    /**
     * Creates a world.
     *
     * @param terrain the blocks before anything is set
     */
    public TestWorld(Function<BlockPos, IBlockState> terrain) {
        this(terrain, null);
    }

    /**
     * Creates a world that fails the test when a block outside an area is read or set.
     *
     * @param terrain the blocks before anything is set
     * @param area the area, or {@code null} for no limit
     */
    public TestWorld(Function<BlockPos, IBlockState> terrain, @Nullable WritableArea area) {
        super(null, null, new WorldProviderSurface(), new Profiler(), false);
        this.terrain = terrain;
        this.area = area;
    }

    /** Sets a block's default state and returns this world. */
    public TestWorld with(BlockPos pos, Block block) {
        return this.with(pos, block.getDefaultState());
    }

    /** Sets a block and returns this world. */
    public TestWorld with(BlockPos pos, IBlockState state) {
        this.changed.put(pos.toImmutable(), state);

        return this;
    }

    /** The blocks set so far. */
    public Map<BlockPos, IBlockState> changed() {
        return this.changed;
    }

    /** The positions of a block among those set. */
    public Set<BlockPos> positionsOf(Block block) {
        Set<BlockPos> found = new HashSet<>();

        this.changed.forEach((pos, state) -> {
            if (state.getBlock() == block) {
                found.add(pos);
            }
        });

        return found;
    }

    /** The positions an update was scheduled for. */
    public Set<BlockPos> ticked() {
        return this.ticked;
    }

    private void checkArea(BlockPos pos) {
        if (this.area != null && !this.area.contains(pos)) {
            throw new AssertionError("Outside the writable area: " + pos);
        }
    }

    @Override
    protected IChunkProvider createChunkProvider() {
        throw new UnsupportedOperationException();
    }

    @Override
    protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
        return true;
    }

    @Override
    public IBlockState getBlockState(BlockPos pos) {
        this.checkArea(pos);
        IBlockState state = this.changed.get(pos);

        return state != null ? state : this.terrain.apply(pos);
    }

    @Override
    public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
        this.checkArea(pos);
        this.changed.put(pos.toImmutable(), state);

        return true;
    }

    @Override
    public boolean isAirBlock(BlockPos pos) {
        return this.getBlockState(pos).getBlock() == Blocks.AIR;
    }

    @Override
    public void scheduleUpdate(BlockPos pos, Block block, int delay) {
        this.ticked.add(pos.toImmutable());
    }
}
