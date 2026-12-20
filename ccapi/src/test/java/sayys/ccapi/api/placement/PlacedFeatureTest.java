package sayys.ccapi.api.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.jupiter.api.Test;

class PlacedFeatureTest {
    private static final WorldGenerationContext MODERN = new WorldGenerationContext(-64, 384, 63);

    /** A world without chunks; the modifiers of these tests never touch it. */
    private static PlacementContext context() {
        World world = new World(null, null, new WorldProviderSurface(), new Profiler(), false) {
            @Override
            protected IChunkProvider createChunkProvider() {
                throw new UnsupportedOperationException();
            }

            @Override
            protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
                return false;
            }
        };

        return new PlacementContext(world, MODERN, null);
    }

    /** Yields {@code origin + (step, 0, 0)} for each step, in order. */
    private static PlacementModifier fanOut(int... steps) {
        return (context, random, origin, output) -> {
            for (int step : steps) {
                output.accept(origin.add(step, 0, 0));
            }
        };
    }

    @Test
    void modifiersRunDepthFirstInOutputOrder() {
        List<String> trace = new ArrayList<>();
        PlacementModifier tracing = (context, random, origin, output) -> {
            trace.add("modify " + origin.getX());
            output.accept(origin);
        };
        List<Integer> placed = new ArrayList<>();
        PlacedFeature feature = PlacedFeature.of((context, random, origin) -> {
            trace.add("place " + origin.getX());
            placed.add(origin.getX());

            return true;
        }, fanOut(0, 10), fanOut(0, 1), tracing);

        assertTrue(feature.place(context(), new Random(0), BlockPos.ORIGIN));
        assertEquals(List.of(0, 1, 10, 11), placed);
        assertEquals(
            List.of("modify 0", "place 0", "modify 1", "place 1", "modify 10", "place 10", "modify 11", "place 11"),
            trace
        );
    }

    @Test
    void featureWithoutModifiersPlacesAtOrigin() {
        List<BlockPos> placed = new ArrayList<>();
        PlacedFeature feature = PlacedFeature.of((context, random, origin) -> placed.add(origin));

        assertTrue(feature.place(context(), new Random(0), new BlockPos(3, 4, 5)));
        assertEquals(List.of(new BlockPos(3, 4, 5)), placed);
    }

    @Test
    void droppedPositionsPlaceNothing() {
        PlacedFeature feature = PlacedFeature.of(
            (context, random, origin) -> true,
            fanOut(1, 2),
            (PlacementFilter) (context, random, origin) -> false
        );

        assertFalse(feature.place(context(), new Random(0), BlockPos.ORIGIN));
    }

    @Test
    void countHeightAndSpreadSampleInModernOrder() {
        List<BlockPos> placed = new ArrayList<>();
        PlacedFeature feature = PlacedFeature.of(
            (context, random, origin) -> placed.add(origin),
            CountPlacement.of(3),
            InSquarePlacement.spread(),
            HeightRangePlacement.uniform(VerticalAnchor.bottom(), VerticalAnchor.absolute(0))
        );
        Random expected = new Random(42);

        feature.place(context(), new Random(42), new BlockPos(8, -64, 24));

        for (BlockPos pos : placed) {
            int x = expected.nextInt(16) + 8;
            int z = expected.nextInt(16) + 24;
            int y = expected.nextInt(65) - 64;

            assertEquals(new BlockPos(x, y, z), pos);
        }

        assertEquals(3, placed.size());
    }

    @Test
    void fixedPositionsOutsideTheChunkAreDropped() {
        List<BlockPos> placed = new ArrayList<>();
        PlacedFeature feature = PlacedFeature.of(
            (context, random, origin) -> placed.add(origin),
            FixedPlacement.of(new BlockPos(20, 5, 20), new BlockPos(40, 5, 20))
        );

        feature.place(context(), new Random(0), new BlockPos(24, 0, 24));
        assertEquals(List.of(new BlockPos(20, 5, 20)), placed);
    }

    @Test
    void biomeFilterNeedsARegisteredFeature() {
        PlacementContext context = context();

        assertThrows(
            IllegalStateException.class,
            () -> BiomeFilter.biome().shouldPlace(context, new Random(0), BlockPos.ORIGIN)
        );
    }
}
