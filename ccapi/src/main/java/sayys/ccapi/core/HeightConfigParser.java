package sayys.ccapi.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import sayys.ccapi.api.height.SectionPos;

/**
 * Parses the per-dimension height overrides of the configuration.
 *
 * <p>Pure: it reports problems instead of logging them, so it can be tested without a game.</p>
 */
public final class HeightConfigParser {
    private static final int DIMENSION_FIELD = 0;
    private static final int MIN_Y_FIELD = 1;
    private static final int MAX_Y_FIELD = 2;
    private static final int LAVA_LEVEL_FIELD = 3;
    private static final int VOID_DAMAGE_LEVEL_FIELD = 4;
    private static final int LOGICAL_HEIGHT_FIELD = 5;
    private static final int SHORT_FIELDS = MAX_Y_FIELD + 1;
    private static final int LEVEL_FIELDS = VOID_DAMAGE_LEVEL_FIELD + 1;
    private static final int ALL_FIELDS = LOGICAL_HEIGHT_FIELD + 1;

    private HeightConfigParser() {}

    /**
     * Outcome of parsing.
     *
     * @param requests the valid overrides by dimension id
     * @param lavaLevels lava levels given in the legacy lava field, by dimension id
     * @param warnings adjustments made to valid entries, such as rounding
     * @param errors entries that were ignored
     */
    public record Result(
        Map<Integer, HeightRequest> requests,
        Map<Integer, Integer> lavaLevels,
        List<String> warnings,
        List<String> errors
    ) {
        public Result {
            requests = Map.copyOf(requests);
            lavaLevels = Map.copyOf(lavaLevels);
            warnings = List.copyOf(warnings);
            errors = List.copyOf(errors);
        }
    }

    /**
     * Parses entries of the form {@code dimId:minY:maxY}, {@code dimId:minY:maxY:lavaLevel:voidDamageLevel}
     * or {@code dimId:minY:maxY:lavaLevel:voidDamageLevel:logicalHeight}. The lava level belongs to the
     * underground settings; it is still accepted here and returned separately, with a warning.
     *
     * @param entries the configured entries
     * @param defaultVoidDamageLevel the void damage level of entries without one
     * @return the parsed overrides and the problems found
     */
    public static Result parse(String[] entries, int defaultVoidDamageLevel) {
        Map<Integer, HeightRequest> requests = new HashMap<>();
        Map<Integer, Integer> lavaLevels = new HashMap<>();
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (String entry : entries) {
            String[] parts = entry.split(":");

            if (parts.length != SHORT_FIELDS && parts.length != LEVEL_FIELDS && parts.length != ALL_FIELDS) {
                errors.add("'" + entry + "': expected 'dimId:minY:maxY[:lavaLevel:voidDamageLevel[:logicalHeight]]'");
                continue;
            }

            try {
                int dimensionId = Integer.parseInt(parts[DIMENSION_FIELD].trim());
                int minY = roundToSection(
                    Integer.parseInt(parts[MIN_Y_FIELD].trim()),
                    false,
                    "minY of dimension " + dimensionId,
                    warnings
                );
                int maxY = roundToSection(
                    Integer.parseInt(parts[MAX_Y_FIELD].trim()),
                    true,
                    "maxY of dimension " + dimensionId,
                    warnings
                );
                int voidDamageLevel = parts.length >= LEVEL_FIELDS
                    ? Integer.parseInt(parts[VOID_DAMAGE_LEVEL_FIELD].trim())
                    : defaultVoidDamageLevel;
                OptionalInt logicalHeight = parts.length == ALL_FIELDS
                    ? OptionalInt.of(Integer.parseInt(parts[LOGICAL_HEIGHT_FIELD].trim()))
                    : OptionalInt.empty();

                requests.put(dimensionId, new HeightRequest(minY, maxY, logicalHeight, voidDamageLevel));

                if (parts.length >= LEVEL_FIELDS) {
                    lavaLevels.put(dimensionId, Integer.parseInt(parts[LAVA_LEVEL_FIELD].trim()));
                    warnings.add(
                        "lava level of dimension "
                            + dimensionId
                            + " in Dimension Overrides: set it with"
                            + " lavaLevel= in Underground > Dimension Settings instead"
                    );
                }
            } catch (NumberFormatException e) {
                errors.add("'" + entry + "': not a number");
            } catch (IllegalArgumentException e) {
                errors.add("'" + entry + "': " + e.getMessage());
            }
        }

        return new Result(requests, lavaLevels, warnings, errors);
    }

    /**
     * Rounds a Y coordinate to a section boundary. Floors are rounded down and ceilings up, so
     * rounding never makes the world shallower than configured.
     *
     * @param value the configured value
     * @param roundUp whether to round up instead of down
     * @param name the name of the value, for the warning
     * @param warnings receives a warning if the value was rounded
     * @return the rounded value
     */
    public static int roundToSection(int value, boolean roundUp, String name, List<String> warnings) {
        int rounded = roundUp
            ? -SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(-value))
            : SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(value));

        if (rounded != value) {
            warnings.add(name + " (" + value + ") is not a multiple of 16, rounding to " + rounded);
        }

        return rounded;
    }
}
