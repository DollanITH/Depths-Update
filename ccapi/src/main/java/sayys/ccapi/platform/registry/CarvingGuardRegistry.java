package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.carver.CarvingGuard;
import sayys.ccapi.api.carver.CarvingGuards;
import sayys.ccapi.api.carver.FluidMarks;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;

/** The carving guards behind {@link CarvingGuards}, asked in registration order. */
public final class CarvingGuardRegistry extends Registry {
    private final List<CarvingGuards.Entry> entries = new ArrayList<>();
    private volatile List<CarvingGuards.Entry> registered = List.of();

    /** Creates an empty, open registry. */
    public CarvingGuardRegistry() {
        super("Carving guards have to be registered before a server loads its worlds");
    }

    /**
     * Registers a guard, and the policy key that switches it.
     *
     * @param id its id
     * @param dimensions the dimensions it is asked in
     * @param guard the guard
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if a guard of the same id is registered
     */
    public synchronized void register(ResourceLocation id, Dimensions dimensions, CarvingGuard guard) {
        CarvingGuards.Entry entry = new CarvingGuards.Entry(id, dimensions, guard, PolicyKeys.carvingGuardEnabled(id));
        checkOpen();

        if (this.entries.stream().anyMatch(existing -> existing.id().equals(id))) {
            throw new IllegalArgumentException("Carving guard " + id + " is already registered");
        }

        PolicyKeys.register(entry.key());
        this.entries.add(entry);
        this.registered = List.copyOf(this.entries);
    }

    /**
     * Returns the guards, in registration order.
     *
     * @return the guards
     */
    public List<CarvingGuards.Entry> registered() {
        return this.registered;
    }

    /**
     * Collects the marks of the guards that apply to a chunk, before Caves &amp; Cliffs API carves it: those
     * registered for its world and switched on in its policy.
     *
     * @param world the world
     * @param chunkX the chunk's X coordinate
     * @param chunkZ the chunk's Z coordinate
     * @return the marks, empty without guards
     */
    public FluidMarks marks(World world, int chunkX, int chunkZ) {
        FluidMarks marks = new FluidMarks();
        UndergroundPolicy policy = null;

        for (CarvingGuards.Entry entry : this.registered) {
            if (!entry.dimensions().contains(world)) {
                continue;
            }

            if (policy == null) {
                policy = CCAPI.getPolicy(world);
            }

            if (policy.get(entry.key())) {
                entry.guard().guard(world, chunkX, chunkZ, marks);
            }
        }

        return marks;
    }
}
