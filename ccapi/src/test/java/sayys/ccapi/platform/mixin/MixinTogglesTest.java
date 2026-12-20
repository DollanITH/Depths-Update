package sayys.ccapi.platform.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.mixin.MixinToggles;
import sayys.ccapi.platform.config.CCAPIConfig;

/**
 * Keeps the Mixin toggles in {@link CCAPIConfig} and the Caves & Cliffs API Mixin configurations
 * in sync.
 */
class MixinTogglesTest {
    private static final List<String> CONFIGS = List.of(
        "ccapi.height.mixin.json",
        "ccapi.generation.mixin.json",
        "ccapi.compat.mixin.json",
        "ccapi.biomes.mixin.json",
        "ccapi.placement.mixin.json"
    );
    private static final Pattern PACKAGE = Pattern.compile("\"package\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern LIST = Pattern.compile("\"(mixins|client|server)\"\\s*:\\s*\\[([^\\]]*)]");
    private static final Pattern ENTRY = Pattern.compile("\"([^\"]+)\"");

    private static String read(String config) throws IOException {
        try (InputStream in = MixinTogglesTest.class.getResourceAsStream("/" + config)) {
            assertNotNull(in, config);

            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static List<String> mixinClassNames() throws IOException {
        List<String> names = new ArrayList<>();

        for (String config : CONFIGS) {
            String json = read(config);
            Matcher pkg = PACKAGE.matcher(json);
            assertTrue(pkg.find(), "package of " + config);

            Matcher list = LIST.matcher(json);

            while (list.find()) {
                Matcher entry = ENTRY.matcher(list.group(2));

                while (entry.find()) {
                    names.add(pkg.group(1) + "." + entry.group(1));
                }
            }
        }

        return names;
    }

    @Test
    void everyMixinHasExactlyOneToggleAndEveryToggleAMixin() throws IOException {
        Set<String> keys = new TreeSet<>();

        for (String mixin : mixinClassNames()) {
            if (MixinToggles.isAccessor(mixin)) {
                continue;
            }

            assertTrue(keys.add(MixinToggles.keyOf(mixin)), "toggle key used twice: " + mixin);
        }

        assertEquals(keys, MixinToggles.keysOf(CCAPIConfig.Mixins.class));
    }

    @Test
    void everyConfigurationBelongsToItsOwnModule() throws IOException {
        Set<EngineModule> modules = EnumSet.noneOf(EngineModule.class);

        for (String config : CONFIGS) {
            Matcher pkg = PACKAGE.matcher(read(config));
            assertTrue(pkg.find(), "package of " + config);

            EngineModule module = EngineModule.ofPackage(pkg.group(1));
            assertEquals("ccapi." + module.name().toLowerCase(Locale.ROOT) + ".mixin.json", config);
            assertTrue(modules.add(module), "module used twice: " + config);
        }

        assertEquals(EnumSet.allOf(EngineModule.class), modules);
    }

    @Test
    void everyModuleSwitchedOnIsEnabledAlone() {
        CCAPIConfig.Modules config = new CCAPIConfig.Modules();

        assertEquals(EnumSet.allOf(EngineModule.class), EngineModule.resolve(config));

        config.height = false;

        assertEquals(EnumSet.complementOf(EnumSet.of(EngineModule.HEIGHT)), EngineModule.resolve(config));

        config.height = true;
        config.compat = false;
        config.biomes = false;
        config.placement = false;

        assertEquals(Set.of(EngineModule.HEIGHT, EngineModule.GENERATION), EngineModule.resolve(config));

        config.height = false;

        assertEquals(Set.of(EngineModule.GENERATION), EngineModule.resolve(config));
    }
    @Test
    void everyToggleDefaultsToEnabled() {
        MixinToggles defaults = new MixinToggles(new CCAPIConfig.Mixins());

        for (String key : MixinToggles.keysOf(CCAPIConfig.Mixins.class)) {
            assertTrue(defaults.isKeyEnabled(key), key);
        }
    }

    @Test
    void everyNeedNamesAToggleOfItsModule() throws IOException {
        for (EngineFeature feature : EngineFeature.values()) {
            for (EngineRequirements.Need need : EngineRequirements.needs(feature)) {
                Set<String> keys = new TreeSet<>();
                String config = "ccapi." + need.module().name().toLowerCase(Locale.ROOT) + ".mixin.json";

                for (String mixin : mixinClassNames()) {
                    if (mixin.startsWith(need.module().mixinPackage() + ".") && !MixinToggles.isAccessor(mixin)) {
                        keys.add(MixinToggles.keyOf(mixin));
                    }
                }

                assertTrue(
                    keys.contains(need.toggle()),
                    feature + " needs " + need.toggle() + ", not a Mixin of " + config
                );
            }
        }
    }

    @Test
    void togglesReadTheirHolder() {
        CCAPIConfig.Mixins holder = new CCAPIConfig.Mixins();
        holder.chunkPrimer = false;
        MixinToggles toggles = new MixinToggles(holder);

        assertFalse(toggles.isEnabled("sayys.ccapi.mixin.height.MixinChunkPrimer"));
        assertTrue(toggles.isEnabled("sayys.ccapi.mixin.height.MixinChunk"));
        assertTrue(toggles.isEnabled("sayys.ccapi.mixin.height.client.IMixinViewFrustum"));
    }

    @Test
    void keysDropThePrefixAndStartLowercase() {
        assertEquals("chunkPrimer", MixinToggles.keyOf("sayys.ccapi.mixin.height.MixinChunkPrimer"));
        assertEquals("sPacketChunkData", MixinToggles.keyOf("sayys.ccapi.mixin.height.MixinSPacketChunkData"));
        assertTrue(MixinToggles.isAccessor("sayys.ccapi.mixin.height.client.IMixinViewFrustum"));
        assertFalse(MixinToggles.isAccessor("sayys.ccapi.mixin.height.MixinWorld"));
        assertThrows(IllegalArgumentException.class, () -> MixinToggles.keyOf("sayys.ccapi.mixin.Mixin"));
        assertThrows(IllegalArgumentException.class, () -> MixinToggles.keyOf("sayys.ccapi.mixin.ChunkHelper"));
    }
}
