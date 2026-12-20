package sayys.ccapi.platform.registry;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.HeightLayoutProvider;
import sayys.ccapi.api.height.HeightLayoutProviders;

/** The height layout providers behind {@link HeightLayoutProviders}, one per world type: the first wins. */
public final class HeightLayoutProviderRegistry extends Registry {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private final Map<String, Registration> providers = new LinkedHashMap<>();

    /** Creates an empty, open registry. */
    public HeightLayoutProviderRegistry() {
        super("Height layout providers have to be registered before a server loads its worlds");
    }

    /**
     * Registers the provider of a world type, unless one is registered for it.
     *
     * @param worldType the world type's name, in any case
     * @param provider the provider
     * @param registrant the registering mod
     * @throws IllegalStateException if the registry is closed
     */
    public synchronized void register(String worldType, HeightLayoutProvider provider, String registrant) {
        Objects.requireNonNull(worldType, "worldType");
        Objects.requireNonNull(provider, "provider");
        checkOpen();

        String key = worldType.toLowerCase(Locale.ROOT);
        Registration existing = this.providers.get(key);

        if (existing != null) {
            LOGGER.warn(
                "Ignoring the height layout provider of {} for world type {}: {} registered one first",
                registrant,
                worldType,
                existing.registrant()
            );

            return;
        }

        this.providers.put(key, new Registration(provider, registrant));
    }

    /**
     * Returns the provider of a world type.
     *
     * @param worldType the world type's name, in any case
     * @return the provider, if one is registered
     */
    public synchronized Optional<HeightLayoutProvider> of(String worldType) {
        return Optional.ofNullable(this.providers.get(worldType.toLowerCase(Locale.ROOT))).map(Registration::provider);
    }

    /**
     * Returns the mod that registered the provider of a world type.
     *
     * @param worldType the world type's name, in any case
     * @return the mod id, if a provider is registered
     */
    public synchronized Optional<String> registrant(String worldType) {
        return Optional.ofNullable(this.providers.get(worldType.toLowerCase(Locale.ROOT)))
            .map(Registration::registrant);
    }

    private record Registration(HeightLayoutProvider provider, String registrant) {}
}
