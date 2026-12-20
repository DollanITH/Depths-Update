package sayys.ccapi.api.height;

import java.io.File;
import java.util.Objects;

import sayys.ccapi.api.Experimental;

/**
 * What a {@link HeightLayoutProvider} knows about a dimension when it is asked for a layout: the world it belongs to,
 * before that world exists.
 *
 * @param worldType the name of the world's type
 * @param worldName the world's name, as in its {@code level.dat}
 * @param generatorOptions the world's generator options, empty if it has none
 * @param worldDirectory the directory of the world save
 * @param vanillaLayout the dimension's layout without Caves &amp; Cliffs API
 */
@Experimental
public record HeightLayoutRequest(
    int dimensionId,
    String worldType,
    String worldName,
    String generatorOptions,
    File worldDirectory,
    HeightLayout vanillaLayout
) {
    public HeightLayoutRequest {
        Objects.requireNonNull(worldType, "worldType");
        Objects.requireNonNull(worldName, "worldName");
        Objects.requireNonNull(generatorOptions, "generatorOptions");
        Objects.requireNonNull(worldDirectory, "worldDirectory");
        Objects.requireNonNull(vanillaLayout, "vanillaLayout");
    }
}
