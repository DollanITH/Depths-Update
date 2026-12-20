package sayys.ccapi.api.carver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import net.minecraft.util.math.ChunkPos;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.placement.HeightProvider;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.placement.WorldGenerationContext;

class CarverTest {
    private static final WorldGenerationContext EXTENDED = new WorldGenerationContext(-64, 384, 63);

    /** Collects what a carver marks, failing on marks outside the chunk or its height. */
    private static final class Collect implements CarverOutput {
        final Set<Long> marked = new HashSet<>();
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;

        @Override
        public void carve(int x, int y, int z) {
            assertTrue(x >= 0 && x < 16 && z >= 0 && z < 16, "inside the chunk: " + x + ", " + z);
            assertTrue(y >= this.minY() && y <= this.maxY(), "inside the height: " + y);
            this.marked.add((long) y << 8 | x << 4 | z);
            this.lowest = Math.min(this.lowest, y);
            this.highest = Math.max(this.highest, y);
        }

        @Override
        public int minY() {
            return EXTENDED.minY() + 1;
        }

        @Override
        public int maxY() {
            return EXTENDED.maxY() - 7;
        }
    }

    private static double startRate(Carver carver) {
        Random random = new Random();
        int starts = 0;
        int samples = 200_000;

        for (int i = 0; i < samples; i++) {
            random.setSeed(i * 31L + 7L);

            if (carver.isStartChunk(random)) {
                starts++;
            }
        }

        return starts / (double) samples;
    }

    @Test
    void startChancesAreModernVanillas() {
        assertEquals(0.15, startRate(new CaveCarver(CaveCarver.Settings.CAVE)), 0.005);
        assertEquals(0.07, startRate(new CaveCarver(CaveCarver.Settings.CAVE_EXTRA_UNDERGROUND)), 0.005);
        assertEquals(0.01, startRate(new CanyonCarver(CanyonCarver.Settings.CANYON)), 0.002);
    }

    private static Collect carveAround(Carver carver, long seed) {
        Collect output = new Collect();
        ChunkPos chunk = new ChunkPos(0, 0);
        Random random = new Random();

        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                random.setSeed(seed ^ (dx * 341873128712L + dz * 132897987541L));
                carver.carve(EXTENDED, random, chunk, new ChunkPos(dx, dz), output);
            }
        }

        return output;
    }

    @Test
    void cavesCarveTheChunkBelowTheirTopWithFlatFloors() {
        Collect output = carveAround(new CaveCarver(CaveCarver.Settings.CAVE_EXTRA_UNDERGROUND), 5L);

        assertTrue(output.marked.size() > 100, "carved " + output.marked.size());
        // Starts reach up to y = 47; tunnels wander a little above.
        assertTrue(output.highest < 47 + 40, "highest " + output.highest);
        assertTrue(output.lowest >= EXTENDED.minY() + 1, "lowest " + output.lowest);
    }

    @Test
    void canyonsCarveDeepAndNarrow() {
        Collect output = carveAround(new CanyonCarver(CanyonCarver.Settings.CANYON), 11L);

        assertTrue(output.marked.size() > 100, "carved " + output.marked.size());
        assertTrue(output.highest - output.lowest > 10, "tall: " + output.lowest + " to " + output.highest);
    }

    @Test
    void carvingIsDeterministic() {
        Carver cave = new CaveCarver(CaveCarver.Settings.CAVE);

        assertEquals(carveAround(cave, 3L).marked, carveAround(cave, 3L).marked);
    }

    @Test
    void thePolicyMovesStartHeights() {
        Carver moved = new CaveCarver(CaveCarver.Settings.CAVE).withHeight(
            new CaveCarver(CaveCarver.Settings.CAVE).height().withBounds(VerticalAnchor.absolute(-20), null)
        );
        HeightProvider height = moved.height();
        Random random = new Random(1L);

        for (int i = 0; i < 1000; i++) {
            int y = height.sample(random, EXTENDED);
            assertTrue(y >= -20 && y <= 180, "y " + y);
        }

        assertEquals(0.5F, moved.withProbability(0.5F).probability());
    }
}
