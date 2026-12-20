package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * A value with a weight, for weighted random choices.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.util.random.Weighted}.</p>
 *
 * @param weight the weight, not negative
 * @param <T> the value type
 */
public record Weighted<T>(T value, int weight) {
    /**
     * Validates the arguments.
     *
     * @throws IllegalArgumentException if {@code weight} is negative
     */
    public Weighted {
        Objects.requireNonNull(value, "value");

        if (weight < 0) {
            throw new IllegalArgumentException("Weight must not be negative: " + weight);
        }
    }

    /**
     * Returns the sum of the weights of a list.
     *
     * @return the total weight
     */
    public static int totalWeight(List<? extends Weighted<?>> entries) {
        long total = 0;

        for (Weighted<?> entry : entries) {
            total += entry.weight();
        }

        if (total > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Total weight exceeds " + Integer.MAX_VALUE);
        }

        return (int) total;
    }

    /**
     * Chooses a value with a probability proportional to its weight, as modern vanilla's
     * {@code WeightedList#getRandomOrThrow} does.
     *
     * @param entries the entries, with a positive total weight
     * @param <T> the value type
     * @return the chosen value
     * @throws IllegalArgumentException if the total weight is 0
     */
    public static <T> T choose(List<Weighted<T>> entries, Random random) {
        int total = totalWeight(entries);

        if (total == 0) {
            throw new IllegalArgumentException("Weighted list is empty");
        }

        int selection = random.nextInt(total);

        for (Weighted<T> entry : entries) {
            selection -= entry.weight();

            if (selection < 0) {
                return entry.value();
            }
        }

        throw new IllegalStateException("Selection outside the total weight");
    }
}
