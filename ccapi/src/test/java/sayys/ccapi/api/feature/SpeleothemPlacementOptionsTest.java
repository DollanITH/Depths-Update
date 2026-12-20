package sayys.ccapi.api.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.TestWorld;
import sayys.ccapi.api.block.SpeleothemThickness;
import sayys.ccapi.api.feature.SpeleothemClusterFeature.PlacementMode;
import sayys.ccapi.api.feature.SpeleothemClusterFeature.PlacementOptions;
import sayys.ccapi.api.placement.FloatProvider;
import sayys.ccapi.api.placement.IntProvider;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.WorldGenerationContext;

class SpeleothemPlacementOptionsTest {
    private static final int FLOOR = 10;
    private static final int CEILING = 20;
    private static final BlockPos ORIGIN = new BlockPos(0, 15, 0);
    private static final Column BOTH = new Column(OptionalInt.of(FLOOR), OptionalInt.of(CEILING));

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    /** A cave between two stone layers, filled with a block. */
    private static TestWorld cave(Block filling) {
        return new TestWorld(
            pos -> (pos.getY() > FLOOR && pos.getY() < CEILING ? filling : Blocks.STONE).getDefaultState()
        );
    }

    /** Places dense clusters: glass hangs, glowstone stands, both on packed ice. */
    private static TestWorld grow(Block filling, PlacementMode mode, boolean allowWaterPlacement) {
        SpeleothemClusterFeature.Settings settings = new SpeleothemClusterFeature.Settings(
            12,
            IntProvider.constant(5),
            IntProvider.constant(4),
            1,
            3,
            IntProvider.constant(1),
            FloatProvider.constant(1.0F),
            FloatProvider.constant(0.0F),
            1.0F,
            3,
            8
        );
        SpeleothemClusterFeature cluster = new SpeleothemClusterFeature(
            Blocks.PACKED_ICE.getDefaultState(),
            new TwoBlocks(),
            state -> state.getBlock() == Blocks.STONE,
            settings,
            new PlacementOptions(mode, allowWaterPlacement)
        );
        TestWorld world = cave(filling);

        cluster.place(
            new PlacementContext(world, new WorldGenerationContext(0, 256, 63), null, null),
            new Random(1L),
            ORIGIN
        );

        return world;
    }

    private static void assertRooted(TestWorld world, Set<BlockPos> speleothems, EnumFacing root) {
        assertFalse(speleothems.isEmpty());

        for (BlockPos pos : speleothems) {
            Block behind = world.getBlockState(pos.offset(root)).getBlock();

            assertTrue(
                behind == Blocks.PACKED_ICE || behind == world.getBlockState(pos).getBlock(),
                pos + " hangs on " + behind
            );
        }
    }

    @Test
    void aCeilingOnlyClusterLeavesTheFloorAlone() {
        TestWorld world = grow(Blocks.AIR, PlacementMode.CEILING_ONLY, false);

        assertRooted(world, world.positionsOf(Blocks.GLASS), EnumFacing.UP);
        assertTrue(world.positionsOf(Blocks.GLOWSTONE).isEmpty());
        assertTrue(world.changed().keySet().stream().allMatch(pos -> pos.getY() > FLOOR));
    }

    @Test
    void aFloorOnlyClusterLeavesTheCeilingAlone() {
        TestWorld world = grow(Blocks.AIR, PlacementMode.FLOOR_ONLY, false);

        assertRooted(world, world.positionsOf(Blocks.GLOWSTONE), EnumFacing.DOWN);
        assertTrue(world.positionsOf(Blocks.GLASS).isEmpty());
        assertTrue(world.changed().keySet().stream().allMatch(pos -> pos.getY() < CEILING));
    }

    @Test
    void aClusterOnBothGrowsFromBoth() {
        TestWorld world = grow(Blocks.AIR, PlacementMode.FLOOR_AND_CEILING, true);

        assertRooted(world, world.positionsOf(Blocks.GLASS), EnumFacing.UP);
        assertRooted(world, world.positionsOf(Blocks.GLOWSTONE), EnumFacing.DOWN);
    }

    @Test
    void onlyAClusterThatMayGrowsThroughWater() {
        assertTrue(grow(Blocks.WATER, PlacementMode.CEILING_ONLY, false).changed().isEmpty());
        assertFalse(grow(Blocks.WATER, PlacementMode.CEILING_ONLY, true).positionsOf(Blocks.GLASS).isEmpty());
    }

    @Test
    void placementModesKeepTheirEnds() {
        assertEquals(BOTH, PlacementMode.FLOOR_AND_CEILING.filter(BOTH));
        assertEquals(new Column(OptionalInt.of(FLOOR), OptionalInt.empty()), PlacementMode.FLOOR_ONLY.filter(BOTH));
        assertEquals(new Column(OptionalInt.empty(), OptionalInt.of(CEILING)), PlacementMode.CEILING_ONLY.filter(BOTH));
    }

    @Test
    void defaultIsTheDripstoneCluster() {
        assertEquals(new PlacementOptions(PlacementMode.FLOOR_AND_CEILING, true), PlacementOptions.DEFAULT);
    }

    /** Glass for a stalactite, glowstone for a stalagmite. */
    private static final class TwoBlocks implements SpeleothemShape {
        @Override
        public Block block() {
            return Blocks.GLASS;
        }

        @Override
        public IBlockState state(EnumFacing tipDirection, SpeleothemThickness thickness) {
            return (tipDirection == EnumFacing.DOWN ? Blocks.GLASS : Blocks.GLOWSTONE).getDefaultState();
        }
    }
}
