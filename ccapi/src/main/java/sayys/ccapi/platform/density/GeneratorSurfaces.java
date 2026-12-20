package sayys.ccapi.platform.density;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.density.TerrainSurface;
import sayys.ccapi.api.generation.GeneratorProfile;
import sayys.ccapi.api.generation.GeneratorProfiles;

/**
 * The terrain surface estimate of each server world's generator: vanilla's Overworld generator's from its noises, any
 * other generator's from its {@link GeneratorProfile}. Created once per world.
 */
public final class GeneratorSurfaces {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final Map<World, Estimate> SURFACES = new WeakHashMap<>();

    private GeneratorSurfaces() {}

    /**
     * Returns the surface estimate of a world's generator.
     *
     * @param world the world
     * @return the estimate, or {@code null} for client worlds and generators without one
     */
    public static @Nullable TerrainSurface of(World world) {
        Estimate estimate = estimate(world);

        return estimate != null ? estimate.surface() : null;
    }

    /**
     * Describes where the surface estimate of a world's generator comes from.
     *
     * @param world the world
     * @return the description
     */
    public static String describe(World world) {
        Estimate estimate = estimate(world);

        return estimate != null ? estimate.source() : "none on the client";
    }

    private static @Nullable Estimate estimate(World world) {
        if (!(world instanceof WorldServer server)) {
            return null;
        }

        synchronized (SURFACES) {
            Estimate estimate = SURFACES.get(world);

            if (estimate != null) {
                return estimate;
            }

            ClassicSurface classic = ClassicSurface.of(world);
            String generator = server.getChunkProvider().chunkGenerator == null
                ? "no generator"
                : server.getChunkProvider().chunkGenerator.getClass().getName();

            if (classic != null) {
                estimate = new Estimate(classic::topAt, "from vanilla's Overworld generator");
            } else {
                TerrainSurface surface = GeneratorProfiles.of(world).surface(world);
                estimate = new Estimate(
                    surface,
                    surface != null ? "from the profile of " + generator : "unknown for " + generator
                );
            }

            LOGGER.info("Terrain surface of dimension {}: {}", world.provider.getDimension(), estimate.source());
            SURFACES.put(world, estimate);

            return estimate;
        }
    }

    private record Estimate(@Nullable TerrainSurface surface, String source) {}
}
