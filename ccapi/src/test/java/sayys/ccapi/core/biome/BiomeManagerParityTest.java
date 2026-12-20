package sayys.ccapi.core.biome;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * Compares the zoom of {@link BiomeManager} with values dumped from the reference version.
 */
class BiomeManagerParityTest {
    private static final String FIXTURE = "golden/biome_manager_zoom.json";

    @Test
    void obfuscatedSeedsMatchReference() throws IOException {
        for (JsonElement element : fixture().getAsJsonArray("cases")) {
            JsonObject entry = element.getAsJsonObject();
            assertEquals(entry.get("zoomSeed").getAsLong(), BiomeManager.obfuscateSeed(entry.get("seed").getAsLong()));
        }
    }

    @Test
    void zoomChoosesReferenceQuarts() throws IOException {
        int compared = 0;

        for (JsonElement element : fixture().getAsJsonArray("cases")) {
            JsonObject entry = element.getAsJsonObject();
            int[] chosen = new int[3];
            BiomeManager manager = new BiomeManager((quartX, quartY, quartZ) -> {
                chosen[0] = quartX;
                chosen[1] = quartY;
                chosen[2] = quartZ;

                return null;
            }, entry.get("zoomSeed").getAsLong());

            for (JsonElement positionElement : entry.getAsJsonArray("positions")) {
                int[] position = new int[6];

                for (int i = 0; i < position.length; i++) {
                    position[i] = positionElement.getAsJsonArray().get(i).getAsInt();
                }

                manager.getBiome(position[0], position[1], position[2]);
                assertArrayEquals(
                    new int[]{position[3], position[4], position[5]},
                    chosen,
                    () -> "seed " + entry.get("seed") + " at " + position[0] + ", " + position[1] + ", " + position[2]
                );
                compared++;
            }
        }

        assertEquals(2048, compared);
    }

    private static JsonObject fixture() throws IOException {
        try (InputStream stream = BiomeManagerParityTest.class.getClassLoader().getResourceAsStream(FIXTURE)) {
            assertNotNull(stream, FIXTURE + " not found");

            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
