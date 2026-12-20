package sayys.ccapi.core;

import java.util.function.Consumer;

/**
 * Order of a chunk's sections in {@code Chunk#storageArrays} and {@code Chunk#entityLists}.
 *
 * <p>The order is an in-memory concern only. Saves store each section's signed Y, and chunk packets
 * always use {@link #LEGACY} positions, so server and client may use different orders and the order
 * may change between sessions.</p>
 */
public enum SectionOrder {
    /**
     * Sections {@code 0..15} keep their vanilla indices, upper sections follow with their own Y as
     * index, negative sections come last from {@code -1} downwards. Code indexing
     * {@code getBlockStorageArray()[y >> 4]} keeps working for {@code y} in {@code 0..255}.
     */
    LEGACY {
        @Override
        int indexOf(int sectionY, int minSection, int maxSection) {
            if (minSection >= 0) {
                return MODERN.indexOf(sectionY, minSection, maxSection);
            }

            int nonNegative = Math.max(0, maxSection + 1);

            return sectionY >= 0 ? sectionY : nonNegative + Math.min(-1, maxSection) - sectionY;
        }
    },

    /**
     * Index order equals Y order, as in modern vanilla: index {@code 0} is the lowest section. Code
     * scanning the array from its end for the highest section keeps working.
     */
    MODERN {
        @Override
        int indexOf(int sectionY, int minSection, int maxSection) {
            return sectionY - minSection;
        }
    };

    /**
     * Maps a section Y inside {@code minSection..maxSection} to its index.
     *
     * @param sectionY the section Y, inside the range
     * @param minSection the lowest section Y
     * @param maxSection the highest section Y
     * @return the index in {@code [0, maxSection - minSection]}
     */
    abstract int indexOf(int sectionY, int minSection, int maxSection);

    /**
     * Resolves the order to use from the configured one.
     *
     * <p>{@link #MODERN} falls back to {@link #LEGACY} when the Mixins that map chunk packets to
     * storage indices are disabled, because packets would then be read into the wrong sections;
     * {@link #LEGACY} needs no mapping.</p>
     *
     * @param configured the configured order
     * @param packetMappingEnabled whether the packet mapping Mixins of this side are applied
     * @param warnings receives a message when falling back
     * @return the order to use
     */
    public static SectionOrder resolve(
        SectionOrder configured,
        boolean packetMappingEnabled,
        Consumer<String> warnings
    ) {
        if (configured != LEGACY && !packetMappingEnabled) {
            warnings.accept(
                "Section order " + configured + " needs the chunk packet Mixins, which are disabled; using " + LEGACY
            );

            return LEGACY;
        }

        return configured;
    }
}
