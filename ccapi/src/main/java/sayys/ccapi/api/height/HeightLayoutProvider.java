package sayys.ccapi.api.height;

import java.util.Optional;

import sayys.ccapi.api.Experimental;

/**
 * Decides the height of a world's dimensions from the world itself, such as a generator's preset. Register it per world
 * type with {@link HeightLayoutProviders}.
 *
 * <p>It is asked once per dimension, the first time the dimension loads, before the world exists: it may read files and
 * the request, never the world.</p>
 */
@Experimental
public interface HeightLayoutProvider {
    /**
     * Returns the layout of a dimension.
     *
     * @param request the dimension and its world
     * @return the layout, or empty to leave the dimension to the configuration and the registrations in code
     */
    Optional<HeightLayout> layout(HeightLayoutRequest request);

    /**
     * Tests whether the world type's generator supports a layout. If not, the dimension keeps its vanilla layout, with
     * an error in the log, until the configuration is corrected.
     *
     * @param layout the layout the dimension would get
     * @param request the dimension and its world
     * @return {@code true} if the generator supports it; by default every layout
     */
    default boolean supports(HeightLayout layout, HeightLayoutRequest request) {
        return true;
    }
}
