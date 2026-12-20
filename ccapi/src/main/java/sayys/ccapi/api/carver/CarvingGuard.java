package sayys.ccapi.api.carver;

import net.minecraft.world.World;

/**
 * Tells carvers about fluid a mod places in a chunk after they run, such as the water of a river, so that they keep
 * clear of it.
 *
 * <p>Register guards with {@link CarvingGuards}. A guard is asked once per chunk, on the thread that generates the
 * chunk.</p>
 */
@FunctionalInterface
public interface CarvingGuard {
    /**
     * Marks the fluid the guard's mod will place in a chunk, or that it places beside the chunk, close to its border.
     *
     * @param marks where the fluid lies
     */
    void guard(World world, int chunkX, int chunkZ, FluidMarks marks);
}
