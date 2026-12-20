package sayys.ccapi.api.policy;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;

/**
 * A setting that resolves through the layers of the policy: global, world type, dimension and, for ranged keys, height
 * range.
 *
 * <p>The id names the setting in configuration files: {@code examplemod:caves/enabled} is the property {@code enabled}
 * in category {@code examplemod.caves}. Declare keys with {@link PolicyKeys#register}.</p>
 *
 * @param <T> the value type
 */
public final class PolicyKey<T> {
    private final ResourceLocation id;
    private final PolicyType<T> type;
    private final T defaultValue;
    private final boolean ranged;
    private final String comment;

    private PolicyKey(ResourceLocation id, PolicyType<T> type, T defaultValue, boolean ranged, String comment) {
        this.id = Objects.requireNonNull(id, "id");
        this.type = Objects.requireNonNull(type, "type");
        this.defaultValue = Objects.requireNonNull(defaultValue, "defaultValue");
        this.ranged = ranged;
        this.comment = Objects.requireNonNull(comment, "comment");

        if (id.getPath().isEmpty()
            || id.getPath().startsWith("/")
            || id.getPath().endsWith("/")
            || id.getPath().contains("//")) {
            throw new IllegalArgumentException("Malformed key path: " + id);
        }
    }

    /**
     * Creates a key that takes one value per world.
     *
     * @param defaultValue the value when no layer sets one
     * @param comment what the setting does, for configuration files
     * @param <T> the value type
     */
    public static <T> PolicyKey<T> of(ResourceLocation id, PolicyType<T> type, T defaultValue, String comment) {
        return new PolicyKey<>(id, type, defaultValue, false, comment);
    }

    /**
     * Creates a key that can also take values per height range.
     *
     * @param defaultValue the value when no layer sets one
     * @param comment what the setting does, for configuration files
     * @param <T> the value type
     */
    public static <T> PolicyKey<T> ranged(ResourceLocation id, PolicyType<T> type, T defaultValue, String comment) {
        return new PolicyKey<>(id, type, defaultValue, true, comment);
    }

    /** Returns the id. */
    public ResourceLocation id() {
        return this.id;
    }

    /** Returns the value type. */
    public PolicyType<T> type() {
        return this.type;
    }

    /**
     * Returns the value used when no layer sets one.
     *
     * @return the default
     */
    public T defaultValue() {
        return this.defaultValue;
    }

    /**
     * Tests whether the key takes values per height range.
     *
     * @return {@code true} if ranged
     */
    public boolean isRanged() {
        return this.ranged;
    }

    /**
     * Returns what the setting does.
     *
     * @return the comment
     */
    public String comment() {
        return this.comment;
    }

    /**
     * Returns the configuration category of the key: its namespace and the parent segments of its path, joined
     * with dots.
     */
    public String category() {
        String path = this.id.getPath();
        int last = path.lastIndexOf('/');

        return last < 0
            ? this.id.getNamespace()
            : this.id.getNamespace() + "." + path.substring(0, last).replace('/', '.');
    }

    /** Returns the property name of the key in its category: the last segment of its path. */
    public String name() {
        String path = this.id.getPath();

        return path.substring(path.lastIndexOf('/') + 1);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PolicyKey<?> key && key.id.equals(this.id);
    }

    @Override
    public int hashCode() {
        return this.id.hashCode();
    }

    @Override
    public String toString() {
        return this.id.toString();
    }
}
