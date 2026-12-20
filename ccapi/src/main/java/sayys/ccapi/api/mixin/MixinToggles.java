package sayys.ccapi.api.mixin;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.api.CCAPI;

/**
 * Reads the configuration toggles of a Mixin configuration.
 *
 * <p>The toggles are the public boolean instance fields of a configuration object. Every Mixin whose simple name starts
 * with {@code Mixin} has exactly one, named by {@link #keyOf(String)}. Accessors and invokers, named {@code IMixin...},
 * are always applied.</p>
 */
public final class MixinToggles {
    private static final Logger LOGGER = LogManager.getLogger(CCAPI.MOD_ID);
    private static final String PREFIX = "Mixin";
    private static final String ACCESSOR_PREFIX = "IMixin";

    private final Object holder;

    /**
     * Creates toggles backed by a configuration object.
     *
     * @param holder the object whose boolean fields are the toggles
     */
    public MixinToggles(Object holder) {
        this.holder = Objects.requireNonNull(holder, "holder");
    }

    /**
     * Tests whether a Mixin is an accessor or invoker interface without a toggle.
     *
     * @param mixinClassName the fully qualified Mixin class name
     * @return {@code true} for {@code IMixin...} classes
     */
    public static boolean isAccessor(String mixinClassName) {
        return simpleName(mixinClassName).startsWith(ACCESSOR_PREFIX);
    }

    /**
     * Derives the toggle key of a Mixin: its simple class name without the {@code Mixin} prefix,
     * starting lowercase. {@code sayys.ccapi.mixin.height.MixinChunkPrimer} maps to {@code chunkPrimer}.
     *
     * @param mixinClassName the fully qualified Mixin class name
     * @throws IllegalArgumentException if the simple name does not start with {@code Mixin}
     */
    public static String keyOf(String mixinClassName) {
        String simpleName = simpleName(mixinClassName);

        if (!simpleName.startsWith(PREFIX) || simpleName.length() == PREFIX.length()) {
            throw new IllegalArgumentException(
                "Mixin class name has to start with '" + PREFIX + "': " + mixinClassName
            );
        }

        String rest = simpleName.substring(PREFIX.length());

        return rest.substring(0, 1).toLowerCase(Locale.ROOT) + rest.substring(1);
    }

    /**
     * Returns the toggle keys of a configuration class: its public boolean instance fields.
     *
     * @param holderClass the configuration class
     * @return the toggle keys, sorted
     */
    public static Set<String> keysOf(Class<?> holderClass) {
        Set<String> keys = new TreeSet<>();

        for (Field field : holderClass.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && field.getType() == boolean.class) {
                keys.add(field.getName());
            }
        }

        return keys;
    }

    /**
     * Tests whether a Mixin is enabled in the configuration. Accessors are always enabled.
     *
     * @param mixinClassName the fully qualified Mixin class name
     * @return {@code true} if the Mixin should be applied
     */
    public boolean isEnabled(String mixinClassName) {
        return isAccessor(mixinClassName) || isKeyEnabled(keyOf(mixinClassName));
    }

    /**
     * Tests whether the Mixin with the given toggle key is enabled.
     *
     * <p>A missing toggle is a development error. It is logged and treated as enabled.</p>
     *
     * @param key the toggle key, see {@link #keyOf(String)}
     * @return {@code true} if the Mixin should be applied
     */
    public boolean isKeyEnabled(String key) {
        try {
            Field field = this.holder.getClass().getField(key);

            return field.getBoolean(this.holder);
        } catch (NoSuchFieldException | IllegalAccessException | IllegalArgumentException e) {
            LOGGER.error(
                "No configuration toggle '{}' in {}, treating the Mixin as enabled",
                key,
                this.holder.getClass().getName(),
                e
            );

            return true;
        }
    }

    private static String simpleName(String mixinClassName) {
        return mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
    }
}
