package sayys.ccapi.api.policy;

/**
 * The resolved settings of underground generation in one world: for every key, the value of the most specific
 * layer that sets it (height range, dimension, world type, global; configuration before code within a layer), or
 * the key's default.
 */
public interface UndergroundPolicy {
    /**
     * Returns the value of a key for the whole height. For a ranged key this ignores height ranges.
     *
     * @param <T> the value type
     */
    <T> T get(PolicyKey<T> key);

    /**
     * Returns the value of a key at a height. For a key without height ranges this is {@link #get(PolicyKey)}.
     * Heights outside the world take the value at its nearest edge.
     *
     * @param <T> the value type
     */
    <T> T get(PolicyKey<T> key, int y);
}
