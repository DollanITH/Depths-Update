package sayys.ccapi.core.policy;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyValues;

/**
 * The text form of policy values in configuration files. A key without height ranges takes one value. A ranged
 * key takes a list of entries, each either a value for the whole height or {@code <fromY>..<toY>=<value>}.
 */
public final class PolicyText {
    private static final Pattern RANGE = Pattern.compile("^\\s*(-?\\d+)\\s*\\.\\.\\s*(-?\\d+)\\s*=(.*)$");
    private static final Pattern RANGE_LIKE = Pattern.compile("^[^=]*\\.\\.[^=]*=.*$");

    private PolicyText() {}

    /**
     * Reads the value of a key without height ranges into a source.
     *
     * @param target the source
     * @param key the key
     * @param text the value
     * @param errors receives a message if the value is malformed
     * @param <T> the value type
     */
    public static <T> void readValue(PolicyValues target, PolicyKey<T> key, String text, List<String> errors) {
        try {
            target.set(key, key.type().parse(text));
        } catch (IllegalArgumentException e) {
            errors.add(key + ": " + e.getMessage());
        }
    }

    /**
     * Reads the entries of a ranged key into a source. Malformed entries are skipped.
     *
     * @param target the source
     * @param key the ranged key
     * @param entries the entries
     * @param errors receives a message for every malformed entry
     * @param <T> the value type
     */
    public static <T> void readEntries(
        PolicyValues target,
        PolicyKey<T> key,
        List<String> entries,
        List<String> errors
    ) {
        for (String entry : entries) {
            Matcher range = RANGE.matcher(entry);

            try {
                if (range.matches()) {
                    target.setRange(
                        key,
                        Integer.parseInt(range.group(1)),
                        Integer.parseInt(range.group(2)),
                        key.type().parse(range.group(3).trim())
                    );
                } else if (RANGE_LIKE.matcher(entry).matches()) {
                    errors.add(key + " entry '" + entry + "': expected <fromY>..<toY>=<value>");
                } else {
                    target.set(key, key.type().parse(entry.trim()));
                }
            } catch (IllegalArgumentException e) {
                errors.add(key + " entry '" + entry + "': " + e.getMessage());
            }
        }
    }

    /**
     * Writes a range entry.
     *
     * @param key the key
     * @param range the range
     * @param <T> the value type
     * @return the entry
     */
    public static <T> String printRange(PolicyKey<T> key, PolicyValues.Range<T> range) {
        return String.format(Locale.ROOT, "%d..%d=%s", range.fromY(), range.toY(), key.type().print(range.value()));
    }
}
