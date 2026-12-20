package sayys.ccapi.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import sayys.ccapi.api.height.DepthFill;
import sayys.ccapi.api.util.BlockSpec;

/**
 * Parses the per-dimension depth fill entries of the configuration.
 */
public final class DepthFillConfigParser {
    private DepthFillConfigParser() {}

    /**
     * Outcome of parsing.
     *
     * @param fills the valid entries by dimension id
     * @param errors entries that were ignored
     */
    public record Result(Map<Integer, DepthFill> fills, List<String> errors) {
        public Result {
            fills = Map.copyOf(fills);
            errors = List.copyOf(errors);
        }
    }

    /**
     * Parses entries of the form {@code <dimensionId>=<NONE|EXTEND>[,<block>]}.
     *
     * @param entries the configured entries
     * @return the parsed entries and the problems found
     */
    public static Result parse(String[] entries) {
        Map<Integer, DepthFill> fills = new HashMap<>();
        List<String> errors = new ArrayList<>();

        for (String entry : entries) {
            int equals = entry.indexOf('=');

            if (equals < 0) {
                errors.add("'" + entry + "': expected '<dimensionId>=<NONE|EXTEND>[,<block>]'");
                continue;
            }

            int dimensionId;

            try {
                dimensionId = Integer.parseInt(entry.substring(0, equals).trim());
            } catch (NumberFormatException e) {
                errors.add("'" + entry + "': dimension id is not a number");
                continue;
            }

            String value = entry.substring(equals + 1);
            int comma = value.indexOf(',');
            String modeName = (comma < 0 ? value : value.substring(0, comma)).trim().toUpperCase(Locale.ROOT);
            String filler = comma < 0 ? "" : value.substring(comma + 1).trim();

            DepthFill.Mode mode;

            try {
                mode = DepthFill.Mode.valueOf(modeName);
            } catch (IllegalArgumentException e) {
                errors.add("'" + entry + "': unknown mode '" + modeName + "'");
                continue;
            }

            if (mode == DepthFill.Mode.NONE) {
                if (!filler.isEmpty()) {
                    errors.add("'" + entry + "': NONE takes no block");
                    continue;
                }

                fills.put(dimensionId, DepthFill.NONE);
            } else {
                fills.put(
                    dimensionId,
                    filler.isEmpty() ? DepthFill.EXTEND : new DepthFill(mode, BlockSpec.parse(filler))
                );
            }
        }

        return new Result(fills, errors);
    }
}
