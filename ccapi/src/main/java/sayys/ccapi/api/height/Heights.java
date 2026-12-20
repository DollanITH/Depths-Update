package sayys.ccapi.api.height;

import java.util.Random;

import net.minecraft.world.World;

import sayys.ccapi.api.CCAPI;

/** Helpers for code written for 1.12.2's fixed height of {@code 0} to {@code 255}. */
public final class Heights {
    private Heights() {}

    /**
     * Returns a random Y over the whole height of a world, in place of 1.12.2's {@code rand.nextInt(256)}.
     *
     * @return a Y from the world's lowest to its highest block
     */
    public static int randomY(Random rand, World world) {
        return randomY(rand, CCAPI.getHeightInfo(world));
    }

    /**
     * Returns a random Y over a height.
     *
     * @return a Y from the lowest to the highest block
     */
    public static int randomY(Random rand, HeightInfo height) {
        return height.minY() + rand.nextInt(height.height());
    }
}
