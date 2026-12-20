package sayys.ccapi.core;

import java.util.Random;

import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.underground.UndergroundSettings;

/**
 * The fill of the deep underground: a bedrock floor and a filler block up to {@code y = 0}. Stone
 * types such as deepslate layers are added afterwards by {@link sayys.ccapi.api.generation.PrimerProcessor}s.
 */
public final class DeepFill {
    /** Number of layers the bedrock floor is spread over. */
    public static final int BEDROCK_LAYERS = 5;

    private DeepFill() {}

    /**
     * Returns the block of the fill at a height: a bedrock floor and a single filler below
     * {@code y = 0}.
     *
     * @param y the block Y coordinate
     * @param minY the bottom of the world
     * @param rand the source of the bedrock pattern
     * @param bedrock the floor block
     * @param filler the filler block
     * @param <T> the block type
     * @return the block, or {@code null} at or above {@code y = 0} where the existing terrain is kept
     */
    public static <T> @Nullable T floorAt(int y, int minY, Random rand, T bedrock, T filler) {
        return floorAt(y, minY, rand, UndergroundSettings.BedrockFloor.VANILLA, rand, bedrock, filler);
    }

    /**
     * Returns the block of the fill at a height, with a configured bedrock floor. {@code rand} is drawn from exactly as
     * for the vanilla floor, so a generator's random keeps its sequence whatever the floor; other floors draw their
     * pattern from {@code pattern}.
     *
     * @param y the block Y coordinate
     * @param minY the bottom of the world
     * @param rand the source of the vanilla bedrock pattern
     * @param floor the bedrock floor
     * @param pattern the source of the pattern of other floors
     * @param bedrock the floor block
     * @param filler the filler block
     * @param <T> the block type
     * @return the block, or {@code null} at or above {@code y = 0} where the existing terrain is kept
     */
    public static <T> @Nullable T floorAt(
        int y,
        int minY,
        Random rand,
        UndergroundSettings.BedrockFloor floor,
        Random pattern,
        T bedrock,
        T filler
    ) {
        int vanilla = rand.nextInt(BEDROCK_LAYERS);
        int top;

        if (floor.equals(UndergroundSettings.BedrockFloor.VANILLA)) {
            top = minY + vanilla;
        } else if (floor.layers() == 0) {
            top = minY - 1;
        } else if (floor.flat()) {
            top = minY + floor.layers() - 1;
        } else {
            top = minY + pattern.nextInt(floor.layers());
        }

        if (y <= top) {
            return bedrock;
        }

        return y < 0 ? filler : null;
    }

    /**
     * Tests whether a configured bedrock ceiling covers a height: the bedrock mirrors a floor downwards from
     * {@code topY}.
     *
     * @param y the block Y coordinate
     * @param topY the highest Y of the ceiling
     * @param ceiling the ceiling
     * @param pattern the source of its pattern
     * @return {@code true} for bedrock
     */
    public static boolean ceilingAt(int y, int topY, UndergroundSettings.BedrockFloor ceiling, Random pattern) {
        if (ceiling.layers() == 0 || y > topY) {
            return false;
        }

        if (ceiling.flat()) {
            return y > topY - ceiling.layers();
        }

        return y >= topY - pattern.nextInt(ceiling.layers());
    }
}
