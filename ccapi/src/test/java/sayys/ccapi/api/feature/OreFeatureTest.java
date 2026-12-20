package sayys.ccapi.api.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.TestWorld;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.WorldGenerationContext;

class OreFeatureTest {
    /** Low enough that the blob reaches the bottom of the world, which needs no heightmap. */
    private static final BlockPos ORIGIN = new BlockPos(0, 2, 0);

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static TestWorld stone() {
        return new TestWorld(pos -> Blocks.STONE.getDefaultState());
    }

    private static boolean place(TestWorld world, OreFeature ore, long seed) {
        return ore.place(
            new PlacementContext(world, new WorldGenerationContext(0, 256, 63), null, null),
            new Random(seed),
            ORIGIN
        );
    }

    @Test
    void fillsEachColumnFromItsLowestToItsHighestBlock() {
        for (int size : new int[]{2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 17, 33, 64})
            for (long seed = 0; seed < 300; seed++) {
                TestWorld world = stone();

                place(world, new OreFeature(OreFeature.NATURAL_STONE, Blocks.IRON_ORE.getDefaultState(), size), seed);

                Map<Long, TreeSet<Integer>> columns = new HashMap<>();

                for (BlockPos pos : world.positionsOf(Blocks.IRON_ORE)) {
                    assertTrue(pos.getY() >= 0, "inside the world: " + pos);
                    columns.computeIfAbsent(
                        ((long) pos.getX() << 32) ^ (pos.getZ() & 0xFFFFFFFFL),
                        key -> new TreeSet<>()
                    ).add(pos.getY());
                }

                for (TreeSet<Integer> ys : columns.values()) {
                    assertEquals(
                        ys.last() - ys.first() + 1,
                        ys.size(),
                        "one run per column, size " + size + " seed " + seed + ": " + ys
                    );
                }
            }
    }

    @Test
    void skipsEveryBlockNextToAirWhenTheDiscardChanceIsOne() {
        TestWorld world = new TestWorld(
            pos -> pos.getX() >= 0 ? Blocks.AIR.getDefaultState() : Blocks.STONE.getDefaultState()
        );
        OreFeature ore = new OreFeature(
            List.of(BlockReplacement.replace(OreFeature.NATURAL_STONE, Blocks.COAL_ORE.getDefaultState())),
            20,
            1.0F
        );

        place(world, ore, 7L);

        assertFalse(world.positionsOf(Blocks.COAL_ORE).isEmpty(), "some ore away from the air");
        assertTrue(world.positionsOf(Blocks.COAL_ORE).stream().allMatch(pos -> pos.getX() < -1), "none beside the air");
    }

    @Test
    void aBlockThatFailsTheAirCheckTriesNoFurtherTarget() {
        OreFeature ore = new OreFeature(
            List.of(
                BlockReplacement.replace(OreFeature.NATURAL_STONE, Blocks.COAL_ORE.getDefaultState()),
                BlockReplacement.replace(OreFeature.NATURAL_STONE, Blocks.IRON_ORE.getDefaultState())
            ),
            20,
            0.5F
        );

        for (long seed = 0; seed < 50; seed++) {
            TestWorld world = new TestWorld(
                pos -> pos.getX() % 2 == 0 ? Blocks.AIR.getDefaultState() : Blocks.STONE.getDefaultState()
            );

            place(world, ore, seed);

            assertTrue(
                world.positionsOf(Blocks.IRON_ORE).isEmpty(),
                "the first target matches all stone, seed " + seed
            );
        }
    }
}
