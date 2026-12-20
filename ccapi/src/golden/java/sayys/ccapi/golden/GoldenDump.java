package sayys.ccapi.golden;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.function.ToIntFunction;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.BiasedToBottomInt;
import net.minecraft.util.valueproviders.ClampedInt;
import net.minecraft.util.valueproviders.TrapezoidInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.util.valueproviders.VeryBiasedToBottomInt;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.BiasedToBottomHeight;
import net.minecraft.world.level.levelgen.heightproviders.TrapezoidHeight;
import net.minecraft.world.level.levelgen.heightproviders.UniformHeight;
import net.minecraft.world.level.levelgen.heightproviders.VeryBiasedToBottomHeight;
import net.minecraft.world.level.levelgen.placement.RarityFilter;

/**
 * Dumps reference values of the official modern Minecraft jar as JSON test fixtures.
 *
 * <p>Runs only on the {@code golden} source set, whose classpath holds the reference jar and none of
 * the 1.12.2 classes. Inputs are drawn from fixed seeds, so dumps are reproducible.</p>
 */
public final class GoldenDump {
    private static final long INPUT_SEED = 0x5EED_CAFEL;
    private static final int POSITIONS_PER_SEED = 256;
    private static final int SAMPLES_PER_CASE = 64;

    private GoldenDump() {}

    /**
     * Writes all fixtures.
     *
     * @param args the output directory
     * @throws IOException if a fixture cannot be written
     */
    public static void main(String[] args) throws IOException {
        Path directory = Path.of(args[0]);
        Files.createDirectories(directory);
        write(directory.resolve("biome_manager_zoom.json"), biomeManagerZoom());
        // Vertical anchors reach the registries through DimensionType.
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        write(directory.resolve("placement_sampling.json"), placementSampling());
    }

    /**
     * Values sampled by height providers, int providers and random placement modifiers from a
     * {@link RandomSource#create(long)} random, which draws the same numbers as {@code java.util.Random}.
     * Anchors are absolute, so no world is needed.
     */
    private static JsonObject placementSampling() throws IOException {
        Random inputs = new Random(INPUT_SEED);
        JsonArray cases = new JsonArray();
        int[][] ranges = {{-64, 319}, {-24, 56}, {-16, 112}, {0, 0}, {5, 10}, {-80, 80}, {10, 5}};

        for (int[] range : ranges) {
            VerticalAnchor min = VerticalAnchor.absolute(range[0]);
            VerticalAnchor max = VerticalAnchor.absolute(range[1]);

            addCase(
                cases,
                "uniformHeight",
                new int[]{range[0], range[1]},
                inputs,
                random -> UniformHeight.of(min, max).sample(random, null)
            );

            for (int plateau : new int[]{0, 7, 40}) {
                addCase(
                    cases,
                    "trapezoidHeight",
                    new int[]{range[0], range[1], plateau},
                    inputs,
                    random -> TrapezoidHeight.of(min, max, plateau).sample(random, null)
                );
            }

            for (int inner : new int[]{1, 8}) {
                addCase(
                    cases,
                    "biasedToBottomHeight",
                    new int[]{range[0], range[1], inner},
                    inputs,
                    random -> BiasedToBottomHeight.of(min, max, inner).sample(random, null)
                );
                addCase(
                    cases,
                    "veryBiasedToBottomHeight",
                    new int[]{range[0], range[1], inner},
                    inputs,
                    random -> VeryBiasedToBottomHeight.of(min, max, inner).sample(random, null)
                );
            }

            if (range[0] <= range[1]) {
                addCase(
                    cases,
                    "uniformInt",
                    new int[]{range[0], range[1]},
                    inputs,
                    random -> UniformInt.of(range[0], range[1]).sample(random)
                );
                addCase(
                    cases,
                    "biasedToBottomInt",
                    new int[]{range[0], range[1]},
                    inputs,
                    random -> BiasedToBottomInt.of(range[0], range[1]).sample(random)
                );
                addCase(
                    cases,
                    "veryBiasedToBottomInt",
                    new int[]{range[0], range[1]},
                    inputs,
                    random -> VeryBiasedToBottomInt.of(range[0], range[1]).sample(random)
                );
                addCase(
                    cases,
                    "clampedUniformInt",
                    new int[]{range[0], range[1], range[0] / 2, range[1] / 2},
                    inputs,
                    random -> ClampedInt.of(UniformInt.of(range[0], range[1]), range[0] / 2, range[1] / 2)
                        .sample(random)
                );

                for (int plateau : new int[]{0, (range[1] - range[0]) / 2, range[1] - range[0]}) {
                    addCase(
                        cases,
                        "trapezoidInt",
                        new int[]{range[0], range[1], plateau},
                        inputs,
                        random -> TrapezoidInt.of(range[0], range[1], plateau).sample(random)
                    );
                }
            }
        }

        for (int chance : new int[]{1, 4, 24, 700}) {
            addCase(
                cases,
                "rarityFilter",
                new int[]{chance},
                inputs,
                random -> RarityFilter.onAverageOnceEvery(chance).shouldPlace(null, random, null) ? 1 : 0
            );
        }

        JsonObject root = header("kind, args, seed, samples (booleans as 0 or 1)");
        root.add("cases", cases);

        return root;
    }

    private static void addCase(
        JsonArray cases,
        String kind,
        int[] args,
        Random inputs,
        ToIntFunction<RandomSource> sampler
    ) {
        long seed = inputs.nextLong();
        RandomSource random = RandomSource.create(seed);
        JsonArray argArray = new JsonArray();
        JsonArray samples = new JsonArray();

        for (int arg : args) {
            argArray.add(arg);
        }

        for (int i = 0; i < SAMPLES_PER_CASE; i++) {
            samples.add(sampler.applyAsInt(random));
        }

        JsonObject entry = new JsonObject();
        entry.addProperty("kind", kind);
        entry.add("args", argArray);
        entry.addProperty("seed", seed);
        entry.add("samples", samples);
        cases.add(entry);
    }

    /**
     * Quart chosen by {@link BiomeManager#getBiome(int, int, int)} for random positions and seeds.
     */
    private static JsonObject biomeManagerZoom() throws IOException {
        Random random = new Random(INPUT_SEED);
        long[] seeds = {0L, 1L, -1L, 12345L, Long.MAX_VALUE, Long.MIN_VALUE, random.nextLong(), random.nextLong()};
        JsonArray cases = new JsonArray();

        for (long seed : seeds) {
            long zoomSeed = BiomeManager.obfuscateSeed(seed);
            int[] chosen = new int[3];
            BiomeManager manager = new BiomeManager((quartX, quartY, quartZ) -> {
                chosen[0] = quartX;
                chosen[1] = quartY;
                chosen[2] = quartZ;

                return Holder.direct(null);
            }, zoomSeed);

            JsonArray positions = new JsonArray();

            for (int i = 0; i < POSITIONS_PER_SEED; i++) {
                boolean nearOrigin = i < POSITIONS_PER_SEED / 2;
                int x = nearOrigin ? random.nextInt(64) - 32 : random.nextInt(60_000_000) - 30_000_000;
                int y = random.nextInt(4064) - 2032;
                int z = nearOrigin ? random.nextInt(64) - 32 : random.nextInt(60_000_000) - 30_000_000;
                manager.getBiome(x, y, z);
                JsonArray position = new JsonArray();

                for (int value : new int[]{x, y, z, chosen[0], chosen[1], chosen[2]}) {
                    position.add(value);
                }

                positions.add(position);
            }

            JsonObject entry = new JsonObject();
            entry.addProperty("seed", seed);
            entry.addProperty("zoomSeed", zoomSeed);
            entry.add("positions", positions);
            cases.add(entry);
        }

        JsonObject root = header("x, y, z, chosen quartX, quartY, quartZ");
        root.add("cases", cases);

        return root;
    }

    private static JsonObject header(String format) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("reference", referenceVersion());
        root.addProperty("format", format);

        return root;
    }

    /**
     * Version id from the {@code version.json} of the reference jar.
     */
    private static String referenceVersion() throws IOException {
        try (InputStream stream = GoldenDump.class.getClassLoader().getResourceAsStream("version.json")) {
            if (stream == null) {
                throw new IOException("version.json not found; is ccapi.referenceJar a Minecraft client jar?");
            }

            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                .getAsJsonObject()
                .get("id")
                .getAsString();
        }
    }

    private static void write(Path file, JsonObject content) throws IOException {
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            new GsonBuilder().create().toJson(content, writer);
            writer.write('\n');
        }

        System.out.println("Wrote " + file);
    }
}
