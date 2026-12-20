package sayys.ccapi.api.policy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The values one source sets in one layer of the policy model, such as the configuration file of a dimension or
 * the code registrations for a world type: whole values per key, and for ranged keys, values per height range.
 */
public final class PolicyValues {
    private final Map<PolicyKey<?>, Object> values = new LinkedHashMap<>();
    private final Map<PolicyKey<?>, List<Range<?>>> ranges = new LinkedHashMap<>();

    /** Creates empty values. */
    public PolicyValues() {}

    /**
     * A value for a height range.
     *
     * @param fromY the lowest Y, inclusive
     * @param toY the highest Y, inclusive
     * @param <T> the value type
     */
    public record Range<T>(int fromY, int toY, T value) {
        public Range {
            Objects.requireNonNull(value, "value");

            if (toY < fromY) {
                throw new IllegalArgumentException("Range ends below its start: " + fromY + ".." + toY);
            }
        }

        /**
         * Tests whether the range contains a height.
         *
         * @return {@code true} if inside
         */
        public boolean contains(int y) {
            return y >= this.fromY && y <= this.toY;
        }
    }

    /**
     * Sets the value of a key for the whole height, replacing an earlier one.
     *
     * @param <T> the value type
     */
    public synchronized <T> void set(PolicyKey<T> key, T value) {
        this.values.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
    }

    /**
     * Adds a value for a height range. Ranges added later win where they overlap earlier ones.
     *
     * @param fromY the lowest Y, inclusive
     * @param toY the highest Y, inclusive
     * @param <T> the value type
     * @throws IllegalArgumentException if the key does not take height ranges
     */
    public synchronized <T> void setRange(PolicyKey<T> key, int fromY, int toY, T value) {
        if (!key.isRanged()) {
            throw new IllegalArgumentException("Key " + key + " does not take height ranges");
        }

        this.ranges.computeIfAbsent(key, ignored -> new ArrayList<>()).add(new Range<>(fromY, toY, value));
    }

    /**
     * Returns the whole-height value of a key.
     *
     * @param <T> the value type
     * @return the value, if set
     */
    @SuppressWarnings("unchecked")
    public synchronized <T> Optional<T> value(PolicyKey<T> key) {
        return Optional.ofNullable((T) this.values.get(key));
    }

    /**
     * Returns the height ranges of a key, in the order they were added.
     *
     * @param <T> the value type
     */
    @SuppressWarnings("unchecked")
    public synchronized <T> List<Range<T>> ranges(PolicyKey<T> key) {
        List<Range<?>> list = this.ranges.get(key);

        return list == null ? List.of() : List.copyOf((List<Range<T>>) (List<?>) list);
    }

    /** Returns the keys this source sets, as whole values or in ranges. */
    public synchronized Set<PolicyKey<?>> keys() {
        Set<PolicyKey<?>> keys = new LinkedHashSet<>(this.values.keySet());
        keys.addAll(this.ranges.keySet());

        return keys;
    }

    /**
     * Tests whether this source sets nothing.
     *
     * @return {@code true} if empty
     */
    public synchronized boolean isEmpty() {
        return this.values.isEmpty() && this.ranges.isEmpty();
    }

    /** Returns a copy that later changes to this source do not affect. */
    public synchronized PolicyValues copy() {
        PolicyValues copy = new PolicyValues();
        copy.values.putAll(this.values);
        this.ranges.forEach((key, list) -> copy.ranges.put(key, new ArrayList<>(list)));

        return copy;
    }

    @Override
    public synchronized String toString() {
        return "PolicyValues[values=" + this.values + ", ranges=" + this.ranges + "]";
    }
}
