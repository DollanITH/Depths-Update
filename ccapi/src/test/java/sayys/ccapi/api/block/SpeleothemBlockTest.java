package sayys.ccapi.api.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.TestWorld;

class SpeleothemBlockTest {
    private static final BlockPos CEILING = new BlockPos(0, 20, 0);

    private static TestSpeleothem dripstone;
    private static TestSpeleothem spike;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
        dripstone = new TestSpeleothem();
        spike = new TestSpeleothem();
    }

    private static IBlockState state(TestSpeleothem block, EnumFacing tipDirection, SpeleothemThickness thickness) {
        return block.getDefaultState()
            .withProperty(SpeleothemBlock.TIP_DIRECTION, tipDirection)
            .withProperty(SpeleothemBlock.THICKNESS, thickness);
    }

    @Test
    void metadataKeepsTheEncodingOfSavedWorlds() {
        for (EnumFacing direction : new EnumFacing[]{EnumFacing.UP, EnumFacing.DOWN}) {
            for (SpeleothemThickness thickness : SpeleothemThickness.values()) {
                IBlockState state = state(dripstone, direction, thickness);
                int meta = (direction == EnumFacing.UP ? 8 : 0) | thickness.ordinal();

                assertEquals(meta, dripstone.getMetaFromState(state));
                assertEquals(state, dripstone.getStateFromMeta(meta));
            }
        }
    }

    @Test
    void propertiesUseModernNames() {
        assertEquals("vertical_direction", SpeleothemBlock.TIP_DIRECTION.getName());
        assertEquals("thickness", SpeleothemBlock.THICKNESS.getName());
        assertEquals("tip_merge", SpeleothemThickness.TIP_MERGE.getName());
    }

    @Test
    void hangsFromSturdyFacesAndItsOwnKind() {
        TestAccess world = new TestAccess().set(CEILING, Blocks.STONE.getDefaultState());
        BlockPos below = CEILING.down();

        assertTrue(dripstone.isValidPlacement(world, below, EnumFacing.DOWN));
        assertFalse(dripstone.isValidPlacement(world, below, EnumFacing.UP));

        world.set(below, state(dripstone, EnumFacing.DOWN, SpeleothemThickness.TIP));

        assertTrue(dripstone.isValidPlacement(world, below.down(), EnumFacing.DOWN));
        assertFalse(spike.isValidPlacement(world, below.down(), EnumFacing.DOWN));
    }

    @Test
    void thicknessFollowsTheColumn() {
        TestAccess world = new TestAccess().set(CEILING, Blocks.STONE.getDefaultState());

        for (int i = 1; i <= 4; i++) {
            world.set(CEILING.down(i), state(dripstone, EnumFacing.DOWN, SpeleothemThickness.TIP));
        }

        // Recompute from the tip up, as neighbour updates do.
        for (int i = 4; i >= 1; i--) {
            BlockPos pos = CEILING.down(i);
            world.set(
                pos,
                state(dripstone, EnumFacing.DOWN, dripstone.calculateThickness(world, pos, EnumFacing.DOWN, true))
            );
        }

        assertEquals(
            SpeleothemThickness.BASE,
            world.getBlockState(CEILING.down(1)).getValue(SpeleothemBlock.THICKNESS)
        );
        assertEquals(
            SpeleothemThickness.MIDDLE,
            world.getBlockState(CEILING.down(2)).getValue(SpeleothemBlock.THICKNESS)
        );
        assertEquals(
            SpeleothemThickness.FRUSTUM,
            world.getBlockState(CEILING.down(3)).getValue(SpeleothemBlock.THICKNESS)
        );
        assertEquals(SpeleothemThickness.TIP, world.getBlockState(CEILING.down(4)).getValue(SpeleothemBlock.THICKNESS));
    }

    @Test
    void tipsMergeOnlyWithTheSameKind() {
        BlockPos tip = CEILING.down();
        TestAccess world = new TestAccess().set(tip.down(), state(dripstone, EnumFacing.UP, SpeleothemThickness.TIP));

        assertEquals(SpeleothemThickness.TIP_MERGE, dripstone.calculateThickness(world, tip, EnumFacing.DOWN, true));
        assertEquals(SpeleothemThickness.TIP, dripstone.calculateThickness(world, tip, EnumFacing.DOWN, false));
        assertEquals(SpeleothemThickness.TIP, spike.calculateThickness(world, tip, EnumFacing.DOWN, true));
    }

    @Test
    void otherKindsCountForThickness() {
        BlockPos pos = CEILING.down();
        TestAccess world = new TestAccess().set(pos.down(), state(spike, EnumFacing.DOWN, SpeleothemThickness.TIP));

        assertEquals(SpeleothemThickness.FRUSTUM, dripstone.calculateThickness(world, pos, EnumFacing.DOWN, true));
    }

    @Test
    void findsTheTipAlongItsOwnKind() {
        TestAccess world = new TestAccess().set(
            CEILING.down(1),
            state(dripstone, EnumFacing.DOWN, SpeleothemThickness.FRUSTUM)
        ).set(CEILING.down(2), state(dripstone, EnumFacing.DOWN, SpeleothemThickness.TIP));
        IBlockState start = world.getBlockState(CEILING.down(1));

        assertEquals(CEILING.down(2), SpeleothemBlock.findTip(start, world, CEILING.down(1), 7, false));
        assertNull(SpeleothemBlock.findTip(start, world, CEILING.down(1), 1, false));
        assertTrue(SpeleothemBlock.isStalactiteStartPos(start, world, CEILING.down(1)));
        assertFalse(SpeleothemBlock.isStalactiteStartPos(world.getBlockState(CEILING.down(2)), world, CEILING.down(2)));
    }

    @Test
    void pistonsBreakItAndNoMobSpawnsOnIt() {
        IBlockState stalagmite = state(dripstone, EnumFacing.UP, SpeleothemThickness.BASE);
        TestAccess world = new TestAccess().set(CEILING, stalagmite);

        assertEquals(EnumPushReaction.DESTROY, dripstone.getPushReaction(stalagmite));
        assertFalse(dripstone.canCreatureSpawn(stalagmite, world, CEILING, EntityLiving.SpawnPlacementType.ON_GROUND));
    }

    @Test
    void shapeGivesTheBlocksStates() {
        assertSame(dripstone, dripstone.shape().block());
        assertEquals(
            state(dripstone, EnumFacing.UP, SpeleothemThickness.BASE),
            dripstone.shape().state(EnumFacing.UP, SpeleothemThickness.BASE)
        );
    }

    @Test
    void growsBothWaysAndMergesTipsByDefault() {
        assertEquals(List.of(EnumFacing.UP, EnumFacing.DOWN), dripstone.getNaturalGrowthDirections());
        assertTrue(dripstone.shouldMergeTips());
        assertTrue(SpeleothemBlock.isStalagmite(state(dripstone, EnumFacing.UP, SpeleothemThickness.TIP)));
        assertFalse(SpeleothemBlock.isStalagmite(state(dripstone, EnumFacing.DOWN, SpeleothemThickness.TIP)));
    }

    @Test
    void pickingFromTheDefaultDirectionsDrawsAsTheOldCoinFlip() {
        // Worlds keep generating the same: DOWN, at index 1, comes up exactly when nextBoolean() was true.
        for (long seed = 0; seed < 1000; seed++) {
            assertEquals(new Random(seed).nextBoolean(), new Random(seed).nextInt(2) == 1);
        }
    }

    /** Grows a tip hanging from stone, with open blocks below it and then whatever the world holds. */
    private static TestWorld grow(TestSpeleothem block, TestWorld world, int times) {
        world.with(CEILING, Blocks.STONE).with(CEILING.down(), state(block, EnumFacing.DOWN, SpeleothemThickness.TIP));
        Random random = new Random(0L);

        for (int i = 0; i < times; i++) {
            block.growStalactiteOrStalagmiteIfPossible(
                world.getBlockState(CEILING.down()),
                world,
                CEILING.down(),
                random
            );
        }

        return world;
    }

    private static TestWorld floorAt(int y) {
        return new TestWorld(pos -> (pos.getY() <= y ? Blocks.STONE : Blocks.AIR).getDefaultState());
    }

    @Test
    void growsOnlyInTheDirectionsOfTheBlock() {
        int floor = CEILING.getY() - 5;
        BlockPos onFloor = new BlockPos(0, floor + 1, 0);
        TestSpeleothem down = new TestSpeleothem(List.of(EnumFacing.DOWN), true);
        TestSpeleothem up = new TestSpeleothem(List.of(EnumFacing.UP), true);
        TestSpeleothem never = new TestSpeleothem(List.of(), true);

        TestWorld lengthened = grow(down, floorAt(floor), 1);
        assertTrue(SpeleothemBlock.isStalactite(lengthened.getBlockState(CEILING.down(2))));
        assertTrue(lengthened.isAirBlock(onFloor));

        TestWorld answered = grow(up, floorAt(floor), 1);
        assertTrue(answered.isAirBlock(CEILING.down(2)));
        assertTrue(SpeleothemBlock.isStalagmite(answered.getBlockState(onFloor)));

        assertEquals(2, grow(never, floorAt(floor), 20).changed().size());
    }

    @Test
    void tipsThatDoNotMergeStayApart() {
        BlockPos stalagmite = CEILING.down(2);
        TestSpeleothem merging = new TestSpeleothem(List.of(EnumFacing.DOWN), true);
        TestSpeleothem apart = new TestSpeleothem(List.of(EnumFacing.DOWN), false);

        TestWorld merged = grow(
            merging,
            floorAt(0).with(stalagmite, state(merging, EnumFacing.UP, SpeleothemThickness.TIP)),
            1
        );
        assertEquals(
            state(merging, EnumFacing.DOWN, SpeleothemThickness.TIP_MERGE),
            merged.getBlockState(CEILING.down())
        );
        assertEquals(state(merging, EnumFacing.UP, SpeleothemThickness.TIP_MERGE), merged.getBlockState(stalagmite));

        TestWorld facing = grow(
            apart,
            floorAt(0).with(stalagmite, state(apart, EnumFacing.UP, SpeleothemThickness.TIP)),
            1
        );
        assertEquals(state(apart, EnumFacing.DOWN, SpeleothemThickness.TIP), facing.getBlockState(CEILING.down()));
        assertEquals(state(apart, EnumFacing.UP, SpeleothemThickness.TIP), facing.getBlockState(stalagmite));
    }

    private static final class TestSpeleothem extends SpeleothemBlock {
        private final @Nullable List<EnumFacing> directions;
        private final boolean mergesTips;

        /** Grows and merges as the base block. */
        TestSpeleothem() {
            this(null, true);
        }

        TestSpeleothem(@Nullable List<EnumFacing> directions, boolean mergesTips) {
            super(Material.ROCK, Blocks.STONE::getDefaultState);
            this.directions = directions;
            this.mergesTips = mergesTips;
        }

        @Override
        protected List<EnumFacing> getNaturalGrowthDirections() {
            return this.directions != null ? this.directions : super.getNaturalGrowthDirections();
        }

        @Override
        protected boolean shouldMergeTips() {
            return this.mergesTips && super.shouldMergeTips();
        }

        @Override
        protected SoundEvent getLandingSound() {
            return SoundEvents.BLOCK_STONE_BREAK;
        }
    }

    /** A few blocks in empty space. */
    private static final class TestAccess implements IBlockAccess {
        private final Map<BlockPos, IBlockState> states = new HashMap<>();

        TestAccess set(BlockPos pos, IBlockState state) {
            this.states.put(pos, state);

            return this;
        }

        @Override
        public @Nullable TileEntity getTileEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getCombinedLight(BlockPos pos, int lightValue) {
            return 0;
        }

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            return this.states.getOrDefault(pos, Blocks.AIR.getDefaultState());
        }

        @Override
        public boolean isAirBlock(BlockPos pos) {
            return this.getBlockState(pos).getBlock() == Blocks.AIR;
        }

        @Override
        public Biome getBiome(BlockPos pos) {
            return Biomes.PLAINS;
        }

        @Override
        public int getStrongPower(BlockPos pos, EnumFacing direction) {
            return 0;
        }

        @Override
        public WorldType getWorldType() {
            return WorldType.DEFAULT;
        }

        @Override
        public boolean isSideSolid(BlockPos pos, EnumFacing side, boolean defaultValue) {
            return this.getBlockState(pos).isSideSolid(this, pos, side);
        }
    }
}
