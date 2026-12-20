package sayys.ccapi.platform.compat;

import net.minecraft.world.World;

import sayys.ccapi.api.generation.GeneratorProfiles;
import sayys.ccapi.platform.generation.ChunkFacts;
import sayys.ccapi.platform.generation.ChunkSteps;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Start heights of other mods' carvers in extended worlds: their own range, with its bottom moved down by the depth the
 * world gains below {@code y = 0}, so that their caves also start in the depths. The top of the range stays. Nothing
 * changes for a generator whose profile says it generates the depths itself.
 */
public final class CarverStarts {
    private CarverStarts() {}

    /**
     * Returns how far a world reaches below {@code y = 0}.
     *
     * @param world the world
     * @return the depth below {@code y = 0}, {@code 0} at vanilla height
     */
    public static int addedDepth(World world) {
        // A generator that generates the depths itself has its carvers adapted by its own mod.
        return ChunkFacts.isDeep(world)
            ? ChunkSteps.addedDepth(true, GeneratorProfiles.of(world).fillsDepth(), HeightManager.get(world).minY())
            : 0;
    }
}
