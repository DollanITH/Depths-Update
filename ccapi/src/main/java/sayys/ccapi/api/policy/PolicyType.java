package sayys.ccapi.api.policy;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.stream.Collectors;

import sayys.ccapi.api.util.BlockSpec;

/**
 * The type of a policy value: how it is written in and read from configuration files.
 *
 * @param <T> the value type
 */
public interface PolicyType<T> {
    /** {@code true} or {@code false}. */
    PolicyType<Boolean> BOOLEAN = of("boolean", value -> switch (value.trim().toLowerCase(Locale.ROOT)) {
        case "true" -> Boolean.TRUE;
        case "false" -> Boolean.FALSE;
        default -> throw new IllegalArgumentException("Expected true or false: " + value);
    }, String::valueOf);

    /** A whole number. */
    PolicyType<Integer> INTEGER = of("integer", value -> parseInt(value), String::valueOf);

    /** A whole number, or {@code auto} for a value derived from the world. */
    PolicyType<OptionalInt> AUTO_INTEGER = of(
        "integer or auto",
        value -> value.trim().equalsIgnoreCase("auto") ? OptionalInt.empty() : OptionalInt.of(parseInt(value)),
        value -> value.isPresent() ? String.valueOf(value.getAsInt()) : "auto"
    );

    /** A decimal number. */
    PolicyType<Double> DECIMAL = of("decimal", value -> {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected a number: " + value, e);
        }
    }, String::valueOf);

    /** A decimal number, or {@code auto} for a value derived from the world or a registration. */
    PolicyType<OptionalDouble> AUTO_DECIMAL = of(
        "decimal or auto",
        value -> value.trim().equalsIgnoreCase("auto")
            ? OptionalDouble.empty()
            : OptionalDouble.of(DECIMAL.parse(value)),
        value -> value.isPresent() ? String.valueOf(value.getAsDouble()) : "auto"
    );

    /** A block, as {@code modid:name} or {@code modid:name:meta}, or nothing when empty. */
    PolicyType<Optional<BlockSpec>> OPTIONAL_BLOCK = of(
        "block or empty",
        value -> value.isBlank() ? Optional.empty() : Optional.of(BlockSpec.parse(value.trim())),
        value -> value.map(spec -> spec.hasMeta() ? spec.name() + ":" + spec.meta() : spec.name()).orElse("")
    );

    /**
     * Returns the type of an enum, written by constant name in any case.
     *
     * @param type the enum class
     * @param <E> the enum type
     */
    static <E extends Enum<E>> PolicyType<E> enumType(Class<E> type) {
        String names = Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "));

        return of("one of " + names, value -> {
            for (E constant : type.getEnumConstants()) {
                if (constant.name().equalsIgnoreCase(value.trim())) {
                    return constant;
                }
            }

            throw new IllegalArgumentException("Expected one of " + names + ": " + value);
        }, Enum::name);
    }

    /**
     * Returns a type from its parsing and printing functions.
     *
     * @param description what values look like, for comments and errors
     * @param parse reads a value, throwing {@link IllegalArgumentException} if it is malformed
     * @param print writes a value so that {@code parse} reads it back
     * @param <T> the value type
     */
    static <T> PolicyType<T> of(String description, Function<String, T> parse, Function<T, String> print) {
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(parse, "parse");
        Objects.requireNonNull(print, "print");

        return new PolicyType<>() {
            @Override
            public String description() {
                return description;
            }

            @Override
            public T parse(String value) {
                return Objects.requireNonNull(parse.apply(value), "parsed value");
            }

            @Override
            public String print(T value) {
                return print.apply(value);
            }

            @Override
            public String toString() {
                return description;
            }
        };
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected a whole number: " + value, e);
        }
    }

    /**
     * Describes what values look like.
     *
     * @return the description
     */
    String description();

    /**
     * Reads a value.
     *
     * @param value the text
     * @throws IllegalArgumentException if the text is malformed
     */
    T parse(String value);

    /**
     * Writes a value.
     *
     * @return the text
     */
    String print(T value);
}
