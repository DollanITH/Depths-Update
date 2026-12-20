package sayys.ccapi.api.height;

import java.util.Optional;

import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of {@link HeightLayoutProvider}s, one per world type.
 *
 * <pre>{@code
 * HeightLayoutProviders.register("OTG", new HeightLayoutProvider() {
 *     public Optional<HeightLayout> layout(HeightLayoutRequest request) {
 *         return OtgPresets.read(request.worldDirectory()).map(preset -> HeightLayout.of(preset.minY(), preset.height()));
 *     }
 *
 *     public boolean supports(HeightLayout layout, HeightLayoutRequest request) {
 *         return layout.minY() >= -256 && layout.maxY() < 512;
 *     }
 * });
 * }</pre>
 *
 * <p>The configuration files come before the provider, registrations in code ({@link HeightLayouts},
 * {@link sayys.ccapi.api.policy.Policies}) after it. The provider fills in each height setting the files leave unset;
 * {@code extended=false} in a file keeps the dimension at vanilla height. A layout locked in a world save is never
 * asked for again.</p>
 *
 * <p>Register during mod loading, at the latest in post-initialization.</p>
 */
@Experimental
public final class HeightLayoutProviders {
    private HeightLayoutProviders() {}

    /**
     * Registers the provider of a world type, on behalf of the mod being loaded.
     *
     * @param worldType the world type's name, as {@code WorldType#getName()} returns it; case does not matter
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(String worldType, HeightLayoutProvider provider) {
        ModContainer mod = Loader.instance().activeModContainer();

        Registries.HEIGHT_LAYOUT_PROVIDERS.register(worldType, provider, mod != null ? mod.getModId() : "unknown");
    }

    /**
     * Returns the provider of a world type.
     *
     * @param worldType the world type's name; case does not matter
     * @return the provider, if one is registered
     */
    public static Optional<HeightLayoutProvider> of(String worldType) {
        return Registries.HEIGHT_LAYOUT_PROVIDERS.of(worldType);
    }

    /**
     * Returns the id of the mod that registered the provider of a world type.
     *
     * @param worldType the world type's name; case does not matter
     */
    public static Optional<String> registrant(String worldType) {
        return Registries.HEIGHT_LAYOUT_PROVIDERS.registrant(worldType);
    }
}
