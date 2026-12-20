package sayys.ccapi.api.util;

import org.jspecify.annotations.Nullable;

/**
 * A block reference from config, optionally pinning one metadata variant.
 * Accepts {@code modid:name}, {@code modid:name@meta} and {@code modid:name:meta}.
 *
 * <p>Pure syntax: whether the block exists and whether it accepts the metadata is
 * {@link BlockStates#parse(BlockSpec)} to decide.</p>
 *
 * @param name the block name, {@code modid:name}
 * @param meta the metadata, or {@link #NO_META} for every variant
 */
public record BlockSpec(String name, int meta) {
    /** The metadata of a reference to every variant. */
    public static final int NO_META = -1;

    /** Tests whether the reference pins one metadata variant. */
    public boolean hasMeta() {
        return this.meta != NO_META;
    }

    /**
     * Parses a reference. Text that names no valid metadata stays part of the name.
     *
     * @param spec the text, {@code null} read as empty
     */
    public static BlockSpec parse(@Nullable String spec) {
        String trimmed = spec == null ? "" : spec.trim();
        int separator = trimmed.lastIndexOf('@');

        if (separator < 0 && trimmed.indexOf(':') != trimmed.lastIndexOf(':')) {
            separator = trimmed.lastIndexOf(':');
        }

        if (separator <= 0 || separator == trimmed.length() - 1) {
            return new BlockSpec(trimmed, NO_META);
        }

        int meta;

        try {
            meta = Integer.parseInt(trimmed.substring(separator + 1));
        } catch (NumberFormatException notMetadata) {
            return new BlockSpec(trimmed, NO_META);
        }

        if (meta < 0) {
            return new BlockSpec(trimmed, NO_META);
        }

        return new BlockSpec(trimmed.substring(0, separator), meta);
    }
}
