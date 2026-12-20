package sayys.ccapi.api.placement;

import java.util.Locale;
import java.util.Objects;

import net.minecraft.world.World;

import sayys.ccapi.api.height.HeightInfo;

/**
 * A Y coordinate given absolutely or relative to the bottom, top or sea level of the world, as modern vanilla's
 * {@code VerticalAnchor}.
 *
 * <p>In configuration files it is written as {@code -64}, {@code bottom}, {@code bottom+8}, {@code top},
 * {@code top-10}, {@code sea}, {@code sea+4} or {@code sea-20}.</p>
 */
public sealed interface VerticalAnchor {
    /** The lowest Y of the world. */
    VerticalAnchor BOTTOM = aboveBottom(0);
    /** The highest Y of the world. */
    VerticalAnchor TOP = belowTop(0);

    /**
     * Returns an absolute Y.
     *
     * @return the anchor
     */
    static VerticalAnchor absolute(int y) {
        return new Absolute(y);
    }

    /**
     * Returns a Y above the bottom of the world.
     *
     * @param offset the distance above the lowest Y
     * @return the anchor
     */
    static VerticalAnchor aboveBottom(int offset) {
        return new AboveBottom(offset);
    }

    /**
     * Returns a Y below the top of the world.
     *
     * @param offset the distance below the highest Y
     * @return the anchor
     */
    static VerticalAnchor belowTop(int offset) {
        return new BelowTop(offset);
    }

    /**
     * Returns the lowest Y of the world.
     *
     * @return the anchor
     */
    static VerticalAnchor bottom() {
        return BOTTOM;
    }

    /**
     * Returns the highest Y of the world.
     *
     * @return the anchor
     */
    static VerticalAnchor top() {
        return TOP;
    }

    /**
     * Returns a Y relative to the sea level.
     *
     * @param offset the distance above the sea level, negative below it
     * @return the anchor
     */
    static VerticalAnchor relativeToSeaLevel(int offset) {
        return new RelativeToSeaLevel(offset);
    }

    /**
     * Returns the sea level.
     *
     * @return the anchor
     */
    static VerticalAnchor seaLevel() {
        return relativeToSeaLevel(0);
    }

    /**
     * Reads an anchor from its text form.
     *
     * @param text the text, such as {@code -64}, {@code bottom+8}, {@code top-10} or {@code sea}
     * @throws IllegalArgumentException if the text is no anchor
     */
    static VerticalAnchor parse(String text) {
        String compact = Objects.requireNonNull(text, "text").replace(" ", "").toLowerCase(Locale.ROOT);
        String[] references = {"bottom", "top", "sea"};

        for (String reference : references) {
            if (!compact.startsWith(reference)) {
                continue;
            }

            String rest = compact.substring(reference.length());
            int offset;

            try {
                offset = rest.isEmpty() ? 0 : Integer.parseInt(rest);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Not a height anchor: '" + text + "'", e);
            }

            if (!rest.isEmpty() && rest.charAt(0) != '+' && rest.charAt(0) != '-') {
                throw new IllegalArgumentException("Not a height anchor: '" + text + "'");
            }

            return switch (reference) {
                case "bottom" -> aboveBottom(offset);
                case "top" -> belowTop(-offset);
                default -> relativeToSeaLevel(offset);
            };
        }

        try {
            return absolute(Integer.parseInt(compact));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a height anchor: '" + text + "'", e);
        }
    }

    /** Returns the text form of this anchor, as {@link #parse(String)} reads it. */
    default String format() {
        return switch (this) {
            case Absolute absolute -> Integer.toString(absolute.y());
            case AboveBottom above -> "bottom" + signed(above.offset());
            case BelowTop below -> "top" + signed(-below.offset());
            case RelativeToSeaLevel sea -> "sea" + signed(sea.offset());
        };
    }

    /**
     * Resolves this anchor in a world.
     *
     * @param context the world's vertical extent
     * @return the Y coordinate
     */
    int resolveY(WorldGenerationContext context);

    /**
     * Resolves this anchor for a height and a sea level.
     *
     * @param height the world's height
     * @param seaLevel the world's sea level
     * @return the Y coordinate
     */
    default int resolveY(HeightInfo height, int seaLevel) {
        return resolveY(new WorldGenerationContext(height.minY(), height.height(), seaLevel));
    }

    /**
     * Resolves this anchor in a world, with its height and its policy's sea level.
     *
     * @return the Y coordinate
     */
    default int resolveY(World world) {
        return resolveY(WorldGenerationContext.of(world));
    }

    /** An offset as text after a reference: nothing for {@code 0}, otherwise with its sign. */
    private static String signed(int offset) {
        return offset == 0 ? "" : offset > 0 ? "+" + offset : Integer.toString(offset);
    }

    /** An absolute Y. */
    record Absolute(int y) implements VerticalAnchor {
        @Override
        public int resolveY(WorldGenerationContext context) {
            return this.y;
        }

        @Override
        public String toString() {
            return this.y + " absolute";
        }
    }

    /**
     * A Y above the bottom of the world.
     *
     * @param offset the distance above the lowest Y
     */
    record AboveBottom(int offset) implements VerticalAnchor {
        @Override
        public int resolveY(WorldGenerationContext context) {
            return context.minY() + this.offset;
        }

        @Override
        public String toString() {
            return this.offset + " above bottom";
        }
    }

    /**
     * A Y below the top of the world.
     *
     * @param offset the distance below the highest Y
     */
    record BelowTop(int offset) implements VerticalAnchor {
        @Override
        public int resolveY(WorldGenerationContext context) {
            return context.height() - 1 + context.minY() - this.offset;
        }

        @Override
        public String toString() {
            return this.offset + " below top";
        }
    }

    /**
     * A Y relative to the sea level.
     *
     * @param offset the distance above the sea level, negative below it
     */
    record RelativeToSeaLevel(int offset) implements VerticalAnchor {
        @Override
        public int resolveY(WorldGenerationContext context) {
            return context.seaLevel() + this.offset;
        }

        @Override
        public String toString() {
            return this.offset + " relative to sea level";
        }
    }
}
