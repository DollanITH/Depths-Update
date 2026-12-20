package sayys.ccapi.platform.placement;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.placement.FeatureReach;
import sayys.ccapi.api.placement.PlacedFeatures;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.platform.mixin.EngineFeature;
import sayys.ccapi.platform.mixin.EngineRequirements;
import sayys.ccapi.platform.policy.PolicyManager;

/**
 * Runs the {@linkplain FeatureReach#REGION region features} of a chunk once the 8 chunks around it are loaded, as
 * modern vanilla runs a chunk's features once its neighbours have their terrain. A chunk generated where region
 * features apply is marked pending ({@link RegionPending}); whenever a chunk loads, every pending chunk among the 3x3
 * around it whose neighbours are now all loaded gets its features, over all 3x3 chunks. Nothing is loaded or
 * generated for it, so it never causes cascading worldgen.
 */
public final class RegionFeatures {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final Map<World, Boolean> APPLIES = new WeakHashMap<>();
    private static final ArrayDeque<Loaded> QUEUE = new ArrayDeque<>();
    private static boolean running;
    private static @Nullable Loaded decorating;

    private RegionFeatures() {}

    /** A chunk that loaded. */
    private record Loaded(World world, int chunkX, int chunkZ) {}

    /**
     * Whether region features generate over 3x3 chunks in a world: its policy lets them, and the Mixin that marks new
     * chunks for them is on. Otherwise they generate in population, so that they are never left out.
     *
     * @param world the world
     * @return {@code true} if they do
     */
    public static boolean isEnabled(World world) {
        return EngineRequirements.isAvailable(EngineFeature.REGION_FEATURES)
            && PolicyManager.get(world).get(PolicyKeys.REGION_FEATURES);
    }

    /** Whether region features apply in a world: enabled, with at least one registered for its dimension. */
    private static boolean applies(World world) {
        synchronized (APPLIES) {
            return APPLIES.computeIfAbsent(world, RegionFeatures::resolve);
        }
    }

    private static boolean resolve(World world) {
        if (world.isRemote || world.getWorldType() == WorldType.DEBUG_ALL_BLOCK_STATES) {
            return false;
        }

        boolean any = PlacedFeatures.registered()
            .stream()
            .anyMatch(entry -> entry.reach() == FeatureReach.REGION && entry.scope().dimensions().contains(world));

        if (!isEnabled(world)) {
            // Marks left from a time the policy enabled them would otherwise run once it is enabled again.
            RegionPending.of(world).clear();

            return false;
        }

        return any;
    }

    /**
     * Marks a newly generated chunk as pending. Called by Caves &amp; Cliffs API once a chunk generates.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     */
    public static void generated(World world, int chunkX, int chunkZ) {
        Loaded current = decorating;

        // Forge reports cascading worldgen only in 1.12.2's own population; region features must never cause it either.
        if (current != null) {
            LOGGER.warn(
                "Region features of chunk [{}, {}] in dimension {} generated chunk [{}, {}], causing cascading worldgen",
                current.chunkX(),
                current.chunkZ(),
                world.provider.getDimension(),
                chunkX,
                chunkZ
            );
        }

        if (applies(world)) {
            RegionPending.of(world).add(chunkX, chunkZ);
        }
    }

    /**
     * Runs the region features of the pending chunks around a chunk that just loaded, where all their neighbours are
     * loaded. Called by Caves &amp; Cliffs API after every chunk load.
     *
     * @param world the world
     * @param chunkX the loaded chunk's X coordinate
     * @param chunkZ the loaded chunk's Z coordinate
     */
    public static void loaded(World world, int chunkX, int chunkZ) {
        if (!applies(world)) {
            return;
        }

        QUEUE.add(new Loaded(world, chunkX, chunkZ));

        // A chunk loaded while features run, which they avoid, is checked once they finish.
        if (running) {
            return;
        }

        running = true;

        try {
            Loaded next;

            while ((next = QUEUE.poll()) != null) {
                RegionPending pending = RegionPending.of(next.world());

                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int x = next.chunkX() + dx;
                        int z = next.chunkZ() + dz;

                        if (pending.contains(x, z)
                            && isSurrounded(next.world().getChunkProvider(), x, z)
                            && pending.remove(x, z)) {
                            decorating = new Loaded(next.world(), x, z);

                            try {
                                FeaturePopulator.populateRegion(next.world(), x, z);
                            } finally {
                                decorating = null;
                            }
                        }
                    }
                }
            }
        } finally {
            QUEUE.clear();
            running = false;
        }
    }

    /** Whether a chunk and the 8 around it are loaded. */
    static boolean isSurrounded(IChunkProvider provider, int chunkX, int chunkZ) {
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                if (provider.getLoadedChunk(x, z) == null) {
                    return false;
                }
            }
        }

        return true;
    }
}
