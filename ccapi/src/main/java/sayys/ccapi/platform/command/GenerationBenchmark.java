package sayys.ccapi.platform.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.ChunkProviderServer;

/**
 * Times chunk generation in a world: rounds of square areas of chunks that have never generated, each timed once with
 * the chunk generator alone and once loaded through the world, so that they generate and populate.
 *
 * <p>The chunks loaded through the world stay in it and are saved, so it is meant for test worlds. The first area is
 * a warm-up for the JIT and is not reported. Runs on the server thread, which stands still meanwhile.</p>
 */
final class GenerationBenchmark {
    static final int DEFAULT_RADIUS = 10;
    static final int MAX_RADIUS = 16;
    private static final int ROUNDS = 3;
    private static final double NANOS_PER_MILLI = TimeUnit.MILLISECONDS.toNanos(1);
    private static final int WARM_UP_RADIUS = 6;
    /** Chunks between areas, so that no area populates into another. */
    private static final int GAP = 4;

    private final WorldServer world;
    private final ChunkProviderServer provider;
    private final int originX;
    private final int originZ;
    private final int radius;

    /**
     * Creates a benchmark.
     *
     * @param world the world
     * @param originX the X coordinate of the first area's lowest chunk
     * @param originZ the Z coordinate of the first area's lowest chunk
     * @param radius the radius of each area in chunks
     */
    GenerationBenchmark(WorldServer world, int originX, int originZ, int radius) {
        this.world = world;
        this.provider = world.getChunkProvider();
        this.originX = originX;
        this.originZ = originZ;
        this.radius = radius;
    }

    /** The result of a run: milliseconds per chunk of each round. */
    record Result(String generator, int radius, List<double[]> rounds) {
        /** The lines reported for the result; the last starts with {@code Benchmark result}. */
        List<String> lines() {
            List<String> lines = new ArrayList<>();
            lines.add(
                String.format(
                    Locale.ROOT,
                    "Benchmark of %s, %d rounds of %d chunks",
                    this.generator,
                    this.rounds.size(),
                    (2 * this.radius + 1) * (2 * this.radius + 1)
                )
            );

            for (int round = 0; round < this.rounds.size(); round++) {
                lines.add(
                    String.format(
                        Locale.ROOT,
                        "  round %d: generation %.2f ms/chunk, generation and population %.2f ms/chunk",
                        round + 1,
                        this.rounds.get(round)[0],
                        this.rounds.get(round)[1]
                    )
                );
            }

            lines.add(
                String.format(
                    Locale.ROOT,
                    "Benchmark result: generation %.2f ms/chunk, generation and population %.2f ms/chunk"
                        + " (medians)",
                    median(0),
                    median(1)
                )
            );

            return lines;
        }

        private double median(int column) {
            return this.rounds.stream().mapToDouble(round -> round[column]).sorted().toArray()[this.rounds.size() / 2];
        }
    }

    /**
     * Tests whether every area of the run is still ungenerated, so that it times generation, not loading.
     *
     * @return {@code true} if no chunk of any area exists yet
     */
    boolean isUngenerated() {
        int areas = 2 + 2 * ROUNDS;

        for (int area = 0; area < areas; area++) {
            int centerX = this.centerX(area);
            int reach = this.radius + 1;

            for (int x = centerX - reach; x <= centerX + reach; x++) {
                for (int z = this.originZ + this.radius - reach; z <= this.originZ + this.radius + reach; z++) {
                    if (this.provider.isChunkGeneratedAt(x, z)) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    /** Runs the benchmark. */
    Result run() {
        this.generate(0, WARM_UP_RADIUS);
        this.load(1, WARM_UP_RADIUS);

        List<double[]> rounds = new ArrayList<>();
        double chunks = (2 * this.radius + 1) * (2 * this.radius + 1);

        for (int round = 0; round < ROUNDS; round++) {
            long generation = this.generate(2 + 2 * round, this.radius);
            long full = this.load(3 + 2 * round, this.radius);
            rounds.add(new double[]{generation / chunks / NANOS_PER_MILLI, full / chunks / NANOS_PER_MILLI});
        }

        return new Result(this.provider.chunkGenerator.getClass().getName(), this.radius, rounds);
    }

    private int centerX(int area) {
        return this.originX + this.radius + area * (2 * this.radius + 1 + GAP);
    }

    private long generate(int area, int areaRadius) {
        int centerX = this.centerX(area);
        int centerZ = this.originZ + this.radius;
        long started = System.nanoTime();

        for (int x = centerX - areaRadius; x <= centerX + areaRadius; x++) {
            for (int z = centerZ - areaRadius; z <= centerZ + areaRadius; z++) {
                this.provider.chunkGenerator.generateChunk(x, z);
            }
        }

        return System.nanoTime() - started;
    }

    private long load(int area, int areaRadius) {
        int centerX = this.centerX(area);
        int centerZ = this.originZ + this.radius;
        long started = System.nanoTime();

        for (int x = centerX - areaRadius; x <= centerX + areaRadius; x++) {
            for (int z = centerZ - areaRadius; z <= centerZ + areaRadius; z++) {
                this.world.getChunk(x, z);
            }
        }

        return System.nanoTime() - started;
    }
}
