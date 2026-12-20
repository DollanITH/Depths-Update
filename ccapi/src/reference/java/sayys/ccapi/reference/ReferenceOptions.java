package sayys.ccapi.reference;

import java.util.HashMap;
import java.util.Map;

import sayys.ccapi.api.placement.VerticalAnchor;

/**
 * The generator options of a reference world, {@code key=value} pairs separated by {@code ;}:
 *
 * <ul>
 *   <li>{@code height=vanilla} keeps the world at vanilla height; otherwise {@code min} and {@code top} give the lowest
 *   Y and the first Y above, by default {@code -64} and {@code 320};</li>
 *   <li>{@code base} is the terrain's mean height as a height anchor, by default {@code sea+4}.</li>
 * </ul>
 *
 * @param vanilla whether the world keeps vanilla height
 * @param minY the lowest Y
 * @param topY the first Y above
 * @param base the terrain's mean height
 */
public record ReferenceOptions(boolean vanilla, int minY, int topY, VerticalAnchor base) {
    /**
     * Reads options.
     *
     * @param text the options, possibly empty
     * @return the options
     * @throws IllegalArgumentException if an option is malformed
     */
    public static ReferenceOptions parse(String text) {
        Map<String, String> values = new HashMap<>();

        for (String pair : text.split(";")) {
            int separator = pair.indexOf('=');

            if (separator > 0) {
                values.put(pair.substring(0, separator).trim(), pair.substring(separator + 1).trim());
            }
        }

        return new ReferenceOptions(
            "vanilla".equals(values.get("height")),
            Integer.parseInt(values.getOrDefault("min", "-64")),
            Integer.parseInt(values.getOrDefault("top", "320")),
            VerticalAnchor.parse(values.getOrDefault("base", "sea+4"))
        );
    }
}
