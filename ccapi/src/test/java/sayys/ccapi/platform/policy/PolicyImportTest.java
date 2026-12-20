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
import java.util.OptionalInt;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import sayys.ccapi.api.height.DepthFill;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.api.underground.VanillaFeature;
import sayys.ccapi.api.util.BlockSpec;

class PolicyImportTest {
    private static final String OLD = """
        general {
            underground {
                S:"Cave Fluid"=minecraft:water
                S:"Dimension Settings" <
                    0: fluid=minecraft:air; lavaLevel=-40; disable=ravines,lakes; enable=dungeons
                    -1: seaLevel=31
                    nonsense
                 >
                S:"Disabled Features" <
                    dungeons
                    notAFeature
                 >
                I:"Lava Level"=-54
                I:"Sea Level"=63
            }
            placement {
                S:"Disabled Features" <
                    examplemod:ore_tin
                 >
            }
        }
        """;

    @TempDir
    Path directory;

    @BeforeAll
    static void setGameDirectory(@TempDir Path game) throws ReflectiveOperationException {
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);

        if (home.get(null) == null) {
            home.set(null, game.toFile());
        }
    }

    @Test
    void oldHeightSettingsImport() throws IOException {
        Path old = this.directory.resolve("heights.cfg");
        Files.writeString(old, """
            general {
                "height extension" {
                    S:"Depth Fill" <
                        7=EXTEND,minecraft:netherrack
                        3=NONE
                     >
                    S:"Dimension Overrides" <
                        -1:-64:256:-40:-200
                     >
                    B:"Extend Custom World Types"=false
                    I:"Extended Dimensions" <
                        0
                     >
                    I:"Global Maximum Y"=384
                    I:"Global Minimum Y"=-64
                    I:"Void Damage Level"=-128
                }
                underground {
                    S:"Dimension Settings" <
                        -1: lavaLevel=-50
                     >
                }
            }
            """, StandardCharsets.UTF_8);
        List<String> errors = new ArrayList<>();

        PolicyImport.Imported imported = PolicyImport.read(old.toFile(), errors::add);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(Optional.of(DepthFill.Mode.NONE), imported.global().value(PolicyKeys.DEPTH_FILL));
        assertEquals(Optional.empty(), imported.global().value(PolicyKeys.VOID_DAMAGE_LEVEL));

        PolicyValues overworld = imported.dimensions().get(0);

        assertEquals(Optional.of(true), overworld.value(PolicyKeys.HEIGHT_EXTENDED));
        assertEquals(Optional.empty(), overworld.value(PolicyKeys.MIN_Y));
        assertEquals(Optional.of(384), overworld.value(PolicyKeys.MAX_Y));

        PolicyValues nether = imported.dimensions().get(-1);

        assertEquals(Optional.of(-64), nether.value(PolicyKeys.MIN_Y));
        assertEquals(Optional.of(256), nether.value(PolicyKeys.MAX_Y));
        assertEquals(Optional.of(-200), nether.value(PolicyKeys.VOID_DAMAGE_LEVEL));
        assertEquals(Optional.of(OptionalInt.of(-50)), nether.value(PolicyKeys.LAVA_LEVEL));
        assertEquals(Optional.of(DepthFill.Mode.NONE), imported.dimensions().get(3).value(PolicyKeys.DEPTH_FILL));
        assertEquals(
            Optional.of(Optional.of(new BlockSpec("minecraft:netherrack", BlockSpec.NO_META))),
            imported.dimensions().get(7).value(PolicyKeys.DEPTH_FILL_BLOCK)
        );
    }

    @Test
    void oldCategoriesImportAndReadBack() throws IOException {
        Path old = this.directory.resolve("ccapi.cfg");
        Files.writeString(old, OLD, StandardCharsets.UTF_8);
        List<String> errors = new ArrayList<>();

        PolicyImport.Imported imported = PolicyImport.read(old.toFile(), errors::add);

        assertEquals(2, errors.size(), errors.toString());
        assertEquals(Optional.empty(), imported.global().value(PolicyKeys.LAVA_LEVEL));
        assertEquals(Optional.empty(), imported.global().value(PolicyKeys.SEA_LEVEL));
        assertEquals(
            Optional.of(Optional.of(new BlockSpec("minecraft:water", BlockSpec.NO_META))),
            imported.global().value(PolicyKeys.CAVE_FLUID)
        );
        assertEquals(Optional.of(false), imported.global().value(PolicyKeys.feature(VanillaFeature.DUNGEONS)));
        assertEquals(
            Optional.of(false),
            imported.global().value(PolicyKeys.placement(new ResourceLocation("examplemod", "ore_tin")))
        );

        PolicyValues overworld = imported.dimensions().get(0);

        assertEquals(Optional.of(OptionalInt.of(-40)), overworld.value(PolicyKeys.LAVA_LEVEL));
        assertEquals(Optional.of(false), overworld.value(PolicyKeys.feature(VanillaFeature.RAVINES)));
        assertEquals(Optional.of(true), overworld.value(PolicyKeys.feature(VanillaFeature.DUNGEONS)));
        assertEquals(Optional.of(31), imported.dimensions().get(-1).value(PolicyKeys.SEA_LEVEL));

        Path policies = this.directory.resolve("ccapi");
        PolicyFiles.write(policies.resolve("global.cfg").toFile(), imported.global(), "Imported.");
        PolicyFiles.write(policies.resolve("dimensions/0.cfg").toFile(), overworld, "Imported.");
        errors.clear();

        List<PolicyKey<?>> keys = new ArrayList<>(PolicyKeys.registered());
        keys.add(PolicyKeys.placement(new ResourceLocation("examplemod", "ore_tin")));
        PolicyFiles.Loaded loaded = PolicyFiles.load(policies.toFile(), keys, errors::add);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(imported.global().value(PolicyKeys.CAVE_FLUID), loaded.global().value(PolicyKeys.CAVE_FLUID));
        assertEquals(
            Optional.of(false),
            loaded.global().value(PolicyKeys.placement(new ResourceLocation("examplemod", "ore_tin")))
        );
        assertEquals(
            Optional.of(Optional.of(new BlockSpec("minecraft:air", BlockSpec.NO_META))),
            loaded.dimension(0).value(PolicyKeys.CAVE_FLUID)
        );
        assertEquals(Optional.of(OptionalInt.of(-40)), loaded.dimension(0).value(PolicyKeys.LAVA_LEVEL));
        assertEquals(Optional.of(false), loaded.dimension(0).value(PolicyKeys.feature(VanillaFeature.LAKES)));
    }
}
