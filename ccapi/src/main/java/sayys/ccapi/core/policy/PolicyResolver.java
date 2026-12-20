package sayys.ccapi.core.policy;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.api.policy.UndergroundPolicy;

/**
 * Resolves the policy of a world from its sources.
 *
 * <p>Sources are given from most to least specific: dimension configuration, dimension code, world type
 * configuration, world type code, global configuration, global code. For each key and height, the first source
 * that has a value wins; within a source, a height range containing the height wins over the source's whole-height
 * value, and later ranges win over earlier ones.</p>
 */
public final class PolicyResolver {
    private PolicyResolver() {}

    /**
     * Resolves a policy.
     *
     * @param sources the sources, most specific first
     * @param keys the keys to resolve ahead; other keys resolve on first use
     * @param minY the lowest Y of the world
     * @param height the height of the world
     * @return the policy
     */
    public static UndergroundPolicy resolve(
        List<PolicyValues> sources,
        Collection<PolicyKey<?>> keys,
        int minY,
        int height
    ) {
        if (height <= 0) {
            throw new IllegalArgumentException("Height must be positive: " + height);
        }

        Resolved policy = new Resolved(List.copyOf(sources), minY, height);
        keys.forEach(policy::resolveKey);

        return policy;
    }

    private static final class Resolved implements UndergroundPolicy {
        private final List<PolicyValues> sources;
        private final int minY;
        private final int height;
        private final Map<PolicyKey<?>, Object> whole = new ConcurrentHashMap<>();
        private final Map<PolicyKey<?>, Object[]> byHeight = new ConcurrentHashMap<>();

        Resolved(List<PolicyValues> sources, int minY, int height) {
            this.sources = sources;
            this.minY = minY;
            this.height = height;
        }

        private synchronized void resolveKey(PolicyKey<?> key) {
            if (this.whole.containsKey(key)) {
                return;
            }

            // Heights first: get(key, y) relies on them once the whole value is visible.
            if (key.isRanged()) {
                this.byHeight.put(key, this.paint(key));
            }

            this.whole.put(key, this.wholeValue(key));
        }

        private <T> T wholeValue(PolicyKey<T> key) {
            for (PolicyValues source : this.sources) {
                Optional<T> value = source.value(key);

                if (value.isPresent()) {
                    return value.get();
                }
            }

            return key.defaultValue();
        }

        /** Paints the sources from least to most specific, so more specific values overwrite less specific ones. */
        private <T> Object[] paint(PolicyKey<T> key) {
            Object[] values = new Object[this.height];
            Arrays.fill(values, key.defaultValue());

            for (int index = this.sources.size() - 1; index >= 0; index--) {
                PolicyValues source = this.sources.get(index);
                Optional<T> value = source.value(key);

                if (value.isPresent()) {
                    Arrays.fill(values, value.get());
                }

                for (PolicyValues.Range<T> range : source.ranges(key)) {
                    int from = Math.max(range.fromY() - this.minY, 0);
                    int to = Math.min(range.toY() - this.minY, this.height - 1);

                    for (int i = from; i <= to; i++) {
                        values[i] = range.value();
                    }
                }
            }

            return values;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T get(PolicyKey<T> key) {
            Object value = this.whole.get(key);

            if (value == null) {
                this.resolveKey(key);
                value = this.whole.get(key);
            }

            return (T) value;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T get(PolicyKey<T> key, int y) {
            if (!key.isRanged()) {
                return this.get(key);
            }

            Object[] values = this.byHeight.get(key);

            if (values == null) {
                this.resolveKey(key);
                values = this.byHeight.get(key);
            }

            return (T) values[Math.clamp(y - this.minY, 0, this.height - 1)];
        }
    }
}
