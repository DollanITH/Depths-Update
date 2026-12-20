package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.density.AquiferConfig;
import sayys.ccapi.api.density.DensityFunction;
import sayys.ccapi.api.density.UndergroundDensity;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyType;

/** The density functions and aquifers behind {@link UndergroundDensity}. */
public final class DensityRegistry extends Registry {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private final List<UndergroundDensity.Entry> entries = new ArrayList<>();
    private final List<UndergroundDensity.Aquifer> aquifers = new ArrayList<>();

    /** Creates an empty, open registry. */
    public DensityRegistry() {
        super("Underground density has to be registered before a server loads its worlds");
    }

    /**
     * Registers a density function, and the policy key that switches it.
     *
     * @param id its id
     * @param kind what it does
     * @param dimensions the dimensions it applies in
     * @param function the function
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if a function of the same id is registered
     */
    public synchronized void register(
        ResourceLocation id,
        UndergroundDensity.Kind kind,
        Dimensions dimensions,
        DensityFunction function
    ) {
        Objects.requireNonNull(id, "id");
        checkOpen();

        if (this.entries.stream().anyMatch(entry -> entry.id().equals(id))) {
            throw new IllegalArgumentException("Underground density " + id + " is already registered");
        }

        PolicyKey<Boolean> key = PolicyKeys.register(
            PolicyKey.of(
                new ResourceLocation(
                    CCAPI.MOD_ID,
                    "underground_density/" + id.getNamespace() + "/" + id.getPath() + "/enabled"
                ),
                PolicyType.BOOLEAN,
                true,
                "Whether the underground density " + id + " applies."
            )
        );

        this.entries.add(new UndergroundDensity.Entry(id, kind, dimensions, function, key));
    }

    /**
     * Registers an aquifer.
     *
     * @param aquifer the aquifer
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if an aquifer of the same id is registered
     */
    public synchronized void aquifer(UndergroundDensity.Aquifer aquifer) {
        checkOpen();

        if (this.aquifers.stream().anyMatch(existing -> existing.id().equals(aquifer.id()))) {
            throw new IllegalArgumentException("Aquifer " + aquifer.id() + " is already registered");
        }

        this.aquifers.add(aquifer);
    }

    /**
     * Returns the aquifer of a world: of several registered for it, the last, with a warning.
     *
     * @param world the world
     * @return the aquifer, or {@code null} if none applies
     */
    public synchronized @Nullable AquiferConfig aquifer(World world) {
        List<UndergroundDensity.Aquifer> matching = this.aquifers.stream()
            .filter(entry -> entry.dimensions().contains(world))
            .toList();

        if (matching.isEmpty()) {
            return null;
        }

        if (matching.size() > 1) {
            LOGGER.warn(
                "Dimension {} has {} aquifers registered, by {}; the last applies",
                world.provider.getDimension(),
                matching.size(),
                matching.stream().map(UndergroundDensity.Aquifer::id).toList()
            );
        }

        return matching.get(matching.size() - 1).config();
    }

    /**
     * Returns the functions that apply in a world, in registration order.
     *
     * @param world the world
     * @return the functions
     */
    public synchronized List<UndergroundDensity.Entry> registered(World world) {
        return this.entries.stream().filter(entry -> entry.dimensions().contains(world)).toList();
    }

    /**
     * Returns every function, in registration order.
     *
     * @return the functions
     */
    public synchronized List<UndergroundDensity.Entry> registered() {
        return List.copyOf(this.entries);
    }

    /**
     * Returns every aquifer, in registration order.
     *
     * @return the aquifers
     */
    public synchronized List<UndergroundDensity.Aquifer> aquifers() {
        return List.copyOf(this.aquifers);
    }
}
