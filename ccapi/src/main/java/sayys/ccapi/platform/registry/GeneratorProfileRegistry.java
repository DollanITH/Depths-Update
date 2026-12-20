package sayys.ccapi.platform.registry;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.gen.IChunkGenerator;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.generation.GeneratorProfile;
import sayys.ccapi.api.generation.GeneratorProfiles;

/**
 * The generator profiles behind {@link GeneratorProfiles}. A generator's own mod may replace another mod's profile of
 * it; any other second registration is ignored with a warning.
 */
public final class GeneratorProfileRegistry extends Registry {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private final Map<Class<?>, Registration> registered = new LinkedHashMap<>();
    private final Map<Class<?>, GeneratorProfile> resolved = new ConcurrentHashMap<>();

    /** Creates an empty, open registry. */
    public GeneratorProfileRegistry() {
        super("Generator profiles have to be registered before a server loads its worlds");
    }

    /**
     * Registers the profile of a generator class.
     *
     * @param generator the generator class
     * @param profile its profile
     * @param registrant the registering mod
     * @param ownsGenerator whether the registering mod's jar holds the generator class
     * @throws IllegalStateException if the registry is closed
     */
    public synchronized void register(
        Class<? extends IChunkGenerator> generator,
        GeneratorProfile profile,
        String registrant,
        boolean ownsGenerator
    ) {
        Objects.requireNonNull(generator, "generator");
        Objects.requireNonNull(profile, "profile");
        checkOpen();

        Registration existing = this.registered.get(generator);

        if (existing != null && (existing.ownsGenerator() || !ownsGenerator)) {
            LOGGER.warn(
                "Ignoring the profile {} of {} for {}: {} registered {} first",
                profile,
                registrant,
                generator.getName(),
                existing.registrant(),
                existing.profile()
            );

            return;
        }

        if (existing != null) {
            LOGGER.info(
                "The profile of {} from {} replaces the one from {}",
                generator.getName(),
                registrant,
                existing.registrant()
            );
        }

        this.registered.put(generator, new Registration(profile, registrant, ownsGenerator));
        this.resolved.clear();
    }

    /**
     * Returns the profile of a generator class: that of the nearest registered class among it and its superclasses.
     *
     * @param generator the generator class
     * @return the profile, {@link GeneratorProfile#NONE} if none is registered
     */
    public GeneratorProfile of(Class<?> generator) {
        return this.resolved.computeIfAbsent(generator, this::resolve);
    }

    /**
     * Returns the registered profiles, in registration order.
     *
     * @return the profiles by generator class
     */
    public synchronized Map<Class<?>, GeneratorProfile> registered() {
        Map<Class<?>, GeneratorProfile> profiles = new LinkedHashMap<>();

        this.registered.forEach((generator, registration) -> profiles.put(generator, registration.profile()));

        return profiles;
    }

    private synchronized GeneratorProfile resolve(Class<?> generator) {
        for (Class<?> type = generator; type != null; type = type.getSuperclass()) {
            Registration registration = this.registered.get(type);

            if (registration != null) {
                return registration.profile();
            }
        }

        return GeneratorProfile.NONE;
    }

    private record Registration(GeneratorProfile profile, String registrant, boolean ownsGenerator) {}
}
