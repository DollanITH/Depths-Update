package sayys.ccapi.platform.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyType;
import sayys.ccapi.api.policy.PolicyValues;

class PolicyFilesTest {
    private static final PolicyKey<Integer> LEVEL = PolicyKey.of(
        new ResourceLocation("test", "fluids/level"),
        PolicyType.INTEGER,
        7,
        "The level."
    );
    private static final PolicyKey<Boolean> FLAG = PolicyKey.of(
        new ResourceLocation("test", "flag"),
        PolicyType.BOOLEAN,
        true,
        "A flag."
    );
    private static final PolicyKey<String> FILL = PolicyKey.ranged(
        new ResourceLocation("test", "fluids/fill"),
        PolicyType.of("text", value -> value, value -> value),
        "air",
        "The fill."
    );
    private static final List<PolicyKey<?>> KEYS = List.of(LEVEL, FLAG, FILL);

    @TempDir
    Path directory;

    /** Forge configuration files name themselves relative to the game directory, which tests do not have. */
    @BeforeAll
    static void setGameDirectory(@TempDir Path game) throws ReflectiveOperationException {
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);

        if (home.get(null) == null) {
            home.set(null, game.toFile());
        }
    }

    private void write(String relative, String content) throws IOException {
        Path file = this.directory.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    @Test
    void filesOfAllLayersAreRead() throws IOException {
        this.write("global.cfg", "test {\n    B:flag=false\n    fluids {\n        I:level=-40\n    }\n}\n");
        this.write("worldtypes/largeBiomes.cfg", "test {\n    fluids {\n        I:level=3\n    }\n}\n");
        this.write(
            "dimensions/-1.cfg",
            "test {\n    fluids {\n        S:fill <\n            lava\n            -64..-41=water\n         >\n    }\n}\n"
        );
        this.write("dimensions/nether.cfg", "test {\n    B:flag=true\n}\n");
        List<String> errors = new ArrayList<>();

        PolicyFiles.Loaded loaded = PolicyFiles.load(this.directory.toFile(), KEYS, errors::add);

        assertEquals(Optional.of(false), loaded.global().value(FLAG));
        assertEquals(Optional.of(-40), loaded.global().value(LEVEL));
        assertEquals(Optional.of(3), loaded.worldType("largebiomes").value(LEVEL));
        assertEquals(Optional.of("lava"), loaded.dimension(-1).value(FILL));
        assertEquals(List.of(new PolicyValues.Range<>(-64, -41, "water")), loaded.dimension(-1).ranges(FILL));
        assertTrue(loaded.dimension(0).isEmpty());
        assertEquals(1, errors.size(), errors.toString());
    }

    @Test
    void malformedFilesAreIgnoredAndLeftAsTheyAre() throws IOException {
        String broken = "test {\n    fluids {\n        I:level=3\n    },\n}\n";
        this.write("dimensions/0.cfg", broken);
        this.write("global.cfg", "test {\n    B:flag=false\n}\n");
        List<String> errors = new ArrayList<>();

        PolicyFiles.Loaded loaded = PolicyFiles.load(this.directory.toFile(), KEYS, errors::add);

        assertTrue(loaded.dimension(0).isEmpty());
        assertEquals(Optional.of(false), loaded.global().value(FLAG));
        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.getFirst().contains("0.cfg line 4: Unknown character ','"), errors.getFirst());
        assertEquals(broken, Files.readString(this.directory.resolve("dimensions/0.cfg"), StandardCharsets.UTF_8));

        try (var files = Files.list(this.directory.resolve("dimensions"))) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void malformedAndUnknownSettingsAreReported() throws IOException {
        this.write(
            "global.cfg",
            "test {\n    S:flag=maybe\n    I:unknown=1\n    fluids {\n        S:level <\n            1\n         >\n    }\n}\n"
        );
        List<String> errors = new ArrayList<>();

        PolicyValues global = PolicyFiles.load(this.directory.toFile(), KEYS, errors::add).global();

        assertTrue(global.isEmpty());
        assertEquals(3, errors.size(), errors.toString());
    }

    @Test
    void theExampleListsEveryKeyAndReadsBackAsDefaults() throws IOException {
        Path example = this.directory.resolve("example.cfg");
        PolicyFiles.writeExample(example.toFile(), KEYS);
        String text = Files.readString(example, StandardCharsets.UTF_8);
        List<String> errors = new ArrayList<>();

        assertTrue(text.contains("I:level=7"), text);
        assertTrue(text.contains("B:flag=true"), text);
        assertTrue(text.contains("S:fill <"), text);

        Files.move(example, this.directory.resolve("global.cfg"));
        PolicyValues global = PolicyFiles.load(this.directory.toFile(), KEYS, errors::add).global();

        assertEquals(Optional.of(7), global.value(LEVEL));
        assertEquals(Optional.of(true), global.value(FLAG));
        assertEquals(Optional.of("air"), global.value(FILL));
        assertTrue(errors.isEmpty(), errors.toString());
    }
}
