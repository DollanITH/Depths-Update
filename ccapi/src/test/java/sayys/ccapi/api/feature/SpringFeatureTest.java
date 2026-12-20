package sayys.ccapi.api.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.Set;

import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.TestWorld;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.api.placement.WritableArea;

class SpringFeatureTest {
    private static final BlockPos ORIGIN = new BlockPos(0, 30, 0);

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    /** Packed ice everywhere. */
    private static TestWorld ice(@Nullable WritableArea area) {
        return new TestWorld(pos -> Blocks.PACKED_ICE.getDefaultState(), area);
    }

    private static PlacementContext context(TestWorld world, @Nullable WritableArea area) {
        return new PlacementContext(world, new WorldGenerationContext(0, 256, 63), null, area);
    }

    private static boolean place(TestWorld world, SpringFeature spring) {
        return spring.place(context(world, null), new Random(0L), ORIGIN);
    }

    private static SpringFeature water() {
        return new SpringFeature(
            Blocks.FLOWING_WATER.getDefaultState(),
            state -> state.getBlock() == Blocks.PACKED_ICE
        );
    }

    @Test
    void opensInAWallWithOneOpenSide() {
        TestWorld world = ice(null).with(ORIGIN.north(), Blocks.AIR);

        assertTrue(place(world, water()));
        assertEquals(Blocks.FLOWING_WATER, world.getBlockState(ORIGIN).getBlock());
        assertEquals(Set.of(ORIGIN), world.ticked());
    }

    @Test
    void needsExactlyOneOpenSide() {
        assertFalse(place(ice(null), water()), "buried");
        assertFalse(
            place(ice(null).with(ORIGIN.north(), Blocks.AIR).with(ORIGIN.south(), Blocks.AIR), water()),
            "a tunnel"
        );
    }

    @Test
    void needsItsRockAllAround() {
        assertFalse(
            place(ice(null).with(ORIGIN.north(), Blocks.AIR).with(ORIGIN.south(), Blocks.STONE), water()),
            "other rock beside"
        );
        assertFalse(
            place(ice(null).with(ORIGIN.north(), Blocks.AIR).with(ORIGIN.up(), Blocks.STONE), water()),
            "other rock above"
        );
        assertFalse(
            place(ice(null).with(ORIGIN.north(), Blocks.AIR).with(ORIGIN, Blocks.STONE), water()),
            "other rock in its place"
        );
    }

    @Test
    void opensDownwardsOnlyWhereTheBlockBelowMayBeOpen() {
        assertFalse(place(ice(null).with(ORIGIN.down(), Blocks.AIR), water()));
        assertTrue(
            place(
                ice(null).with(ORIGIN.down(), Blocks.AIR),
                new SpringFeature(Blocks.FLOWING_LAVA.getDefaultState(), water().validBlocks(), false, 4, 1)
            )
        );
    }

    @Test
    void refusesCountsThatNeverFit() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new SpringFeature(Blocks.FLOWING_WATER.getDefaultState(), state -> true, true, 5, 1)
        );
    }

    @Test
    void opensNoneBesideTheEdgeOfTheWritableArea() {
        WritableArea area = new WritableArea(0, -5, 5, 5);
        BlockPos inside = ORIGIN.east();

        assertFalse(water().place(context(ice(area).with(ORIGIN.north(), Blocks.AIR), area), new Random(0L), ORIGIN));
        assertTrue(water().place(context(ice(area).with(inside.north(), Blocks.AIR), area), new Random(0L), inside));
    }
}
