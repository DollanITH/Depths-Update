package sayys.ccapi.api.underground;

import java.util.Locale;
import java.util.Optional;

/**
 * Vanilla underground features that can be switched off per dimension. Each is matched through the
 * Forge event that vanilla, and most generators built on vanilla's, fire before generating it.
 */
public enum VanillaFeature {
    /** Cave carver. */
    CAVES,
    /** Ravine carver. */
    RAVINES,
    /** Abandoned mineshafts. */
    MINESHAFTS,
    /** Strongholds. Eyes of ender find none while they are switched off. */
    STRONGHOLDS,
    /** Cave carver of the Nether. */
    NETHER_CAVES,
    /** Water lakes. */
    LAKES,
    /** Lava lakes, above and below ground. */
    LAVA_LAKES,
    /** Single water source blocks in cave walls. */
    SPRINGS,
    /** Single lava source blocks in cave walls. */
    LAVA_SPRINGS,
    /** Monster rooms. */
    DUNGEONS,
    /** Fossils in deserts and swamps. */
    FOSSILS,
    /** Coal ore. */
    COAL_ORE,
    /** Iron ore. */
    IRON_ORE,
    /** Gold ore, including the extra gold of mesas. */
    GOLD_ORE,
    /** Redstone ore. */
    REDSTONE_ORE,
    /** Diamond ore. */
    DIAMOND_ORE,
    /** Lapis lazuli ore. */
    LAPIS_ORE,
    /** Emerald ore of extreme hills. */
    EMERALD_ORE,
    /** Nether quartz ore. */
    QUARTZ_ORE,
    /** Dirt blobs. */
    DIRT,
    /** Gravel blobs. */
    GRAVEL,
    /** Granite blobs. */
    GRANITE,
    /** Diorite blobs. */
    DIORITE,
    /** Andesite blobs. */
    ANDESITE,
    /** Monster egg blocks of extreme hills. */
    SILVERFISH;

    private final String key;

    VanillaFeature() {
        String[] words = name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder key = new StringBuilder(words[0]);

        for (int i = 1; i < words.length; i++) {
            key.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
        }

        this.key = key.toString();
    }

    /** Returns the configuration key, the name in lower camel case: {@code lavaLakes} for {@link #LAVA_LAKES}. */
    public String key() {
        return this.key;
    }

    /**
     * Returns the feature with a configuration key.
     *
     * @param key the key, case sensitive
     * @return the feature, if the key names one
     */
    public static Optional<VanillaFeature> byKey(String key) {
        for (VanillaFeature feature : values()) {
            if (feature.key.equals(key)) {
                return Optional.of(feature);
            }
        }

        return Optional.empty();
    }
}
