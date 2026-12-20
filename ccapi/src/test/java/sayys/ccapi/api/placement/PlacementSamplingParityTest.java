package sayys.ccapi.api.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.function.ToIntFunction;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * Checks height providers, int providers and random filters against values sampled by the reference version
 * (see {@code GoldenDump}). The reference drew from {@code RandomSource.create(seed)}, which produces the same
 * numbers as {@code java.util.Random}.
 */
class PlacementSamplingParityTest {
    private static final String FIXTURE = "golden/placement_sampling.json";
    private static final WorldGenerationContext UNUSED = new WorldGenerationContext(-64, 384, 63);

    @Test
    void samplesMatchReference() throws IOException {
        int compared = 0;

        for (JsonElement element : fixture().getAsJsonArray("cases")) {
            JsonObject entry = element.getAsJsonObject();
            String kind = entry.get("kind").getAsString();
            JsonArray argArray = entry.getAsJsonArray("args");
            int[] args = new int[argArray.size()];

            for (int i = 0; i < args.length; i++) {
                args[i] = argArray.get(i).getAsInt();
            }

            ToIntFunction<Random> sampler = sampler(kind, args);
            Random random = new Random(entry.get("seed").getAsLong());
            JsonArray samples = entry.getAsJsonArray("samples");

            for (int i = 0; i < samples.size(); i++) {
                int index = i;
                assertEquals(
                    samples.get(i).getAsInt(),
                    sampler.applyAsInt(random),
                    () -> kind + " " + argArray + " sample " + index
                );
                compared++;
            }
        }

        assertTrue(compared > 1000, "Too few samples compared: " + compared);
    }

    private static ToIntFunction<Random> sampler(String kind, int[] args) {
        return switch (kind) {
            case "uniformHeight" -> height(HeightProvider.uniform(anchor(args[0]), anchor(args[1])));
            case "trapezoidHeight" -> height(HeightProvider.trapezoid(anchor(args[0]), anchor(args[1]), args[2]));
            case "biasedToBottomHeight" -> height(
                HeightProvider.biasedToBottom(anchor(args[0]), anchor(args[1]), args[2])
            );
            case "veryBiasedToBottomHeight" -> height(
                HeightProvider.veryBiasedToBottom(anchor(args[0]), anchor(args[1]), args[2])
            );
            case "uniformInt" -> IntProvider.uniform(args[0], args[1])::sample;
            case "biasedToBottomInt" -> IntProvider.biasedToBottom(args[0], args[1])::sample;
            case "veryBiasedToBottomInt" -> IntProvider.veryBiasedToBottom(args[0], args[1])::sample;
            case "clampedUniformInt" -> IntProvider.clamped(
                IntProvider.uniform(args[0], args[1]),
                args[2],
                args[3]
            )::sample;
            case "trapezoidInt" -> IntProvider.trapezoid(args[0], args[1], args[2])::sample;
            case "rarityFilter" -> random -> RarityFilter.onAverageOnceEvery(args[0]).shouldPlace(null, random, null)
                ? 1
                : 0;
            default -> throw new IllegalArgumentException("Unknown kind " + kind);
        };
    }

    private static VerticalAnchor anchor(int y) {
        return VerticalAnchor.absolute(y);
    }

    private static ToIntFunction<Random> height(HeightProvider provider) {
        return random -> provider.sample(random, UNUSED);
    }

    private static JsonObject fixture() throws IOException {
        try (InputStream stream = PlacementSamplingParityTest.class.getClassLoader().getResourceAsStream(FIXTURE)) {
            assertNotNull(stream, FIXTURE + " missing");

            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
