package sayys.ccapi.core;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.height.HeightLayout;

/**
 * Resolves the height layout of a dimension from its candidate sources.
 */
public final class HeightResolver {
    private HeightResolver() {}

    /** Origin of a resolved layout. */
    public enum Source {
        /** Locked in the world save. */
        STORED,
        /** Requested by the configuration. */
        CONFIG,
        /** Vanilla layout of the dimension. */
        FALLBACK
    }

    /**
     * Result of a resolution.
     *
     * @param layout the resolved layout
     * @param source the origin of the layout
     * @param ignored a configured layout overridden by the locked one, or {@code null}
     */
    public record Resolution(HeightLayout layout, Source source, @Nullable HeightLayout ignored) {
        public Resolution {
            Objects.requireNonNull(layout, "layout");
            Objects.requireNonNull(source, "source");
        }

        /** Whether the layout has to be locked in the world save: only configured ones are. */
        public boolean shouldLock() {
            return this.source == Source.CONFIG;
        }
    }

    /**
     * Resolves a layout. Precedence: stored, configured, fallback. The vanilla fallback is locked by the
     * caller only for dimensions without saved chunks, so a world from before Caves &amp; Cliffs API can still be
     * extended once.
     *
     * @param stored the layout locked in the world save, or {@code null}
     * @param configured the configured layout, or {@code null}
     * @param fallback the vanilla layout of the dimension
     * @return the resolution
     */
    public static Resolution resolve(
        @Nullable HeightLayout stored,
        @Nullable HeightLayout configured,
        HeightLayout fallback
    ) {
        if (stored != null) {
            return new Resolution(
                stored,
                Source.STORED,
                configured != null && !configured.equals(stored) ? configured : null
            );
        }

        if (configured != null) {
            return new Resolution(configured, Source.CONFIG, null);
        }

        return new Resolution(fallback, Source.FALLBACK, null);
    }
}
