package sayys.ccapi.api.underground;

import java.util.List;
import java.util.Locale;

/**
 * The ores and stone blobs of vanilla's {@code BiomeDecorator}, whose numbers the policy can set.
 */
public enum VanillaOre {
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
    /** Coal ore. */
    COAL,
    /** Iron ore. */
    IRON,
    /** Gold ore. */
    GOLD,
    /** Redstone ore. */
    REDSTONE,
    /** Diamond ore. */
    DIAMOND,
    /** Lapis lazuli ore, distributed around a center height. */
    LAPIS;

    /**
     * A number of an ore's distribution.
     */
    public enum Property {
        /** Veins per chunk. */
        COUNT,
        /** Blocks per vein, roughly. */
        SIZE,
        /** The lowest height of veins. */
        MIN_Y,
        /** Veins lie below this height. */
        MAX_Y,
        /** The height lapis veins center on. */
        CENTER_Y,
        /** How far lapis veins spread around their center. */
        SPREAD;

        /**
         * Returns the name of the property in configuration files.
         *
         * @return the lower-case name
         */
        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Returns the properties vanilla has for this ore: count, size and a height range, or for lapis count, size, center
     * and spread.
     */
    public List<Property> properties() {
        return this == LAPIS
            ? List.of(Property.COUNT, Property.SIZE, Property.CENTER_Y, Property.SPREAD)
            : List.of(Property.COUNT, Property.SIZE, Property.MIN_Y, Property.MAX_Y);
    }

    /**
     * Returns the name of the ore in configuration files.
     *
     * @return the lower-case name
     */
    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
