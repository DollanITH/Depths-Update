package sayys.ccapi.platform.height;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.OptionalInt;
import java.util.Set;

import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldType;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.WorldInfo;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.height.HeightLayoutProvider;
import sayys.ccapi.api.height.HeightLayoutProviders;
import sayys.ccapi.api.height.HeightLayoutRequest;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.HeightRequest;
import sayys.ccapi.core.HeightResolver;
import sayys.ccapi.platform.mixin.EngineFeature;
import sayys.ccapi.platform.mixin.EngineModule;
import sayys.ccapi.platform.mixin.EngineRequirements;
import sayys.ccapi.platform.policy.PolicyManager;

/**
 * Resolves and locks the height layouts of server worlds.
 *
 * <p>Holds the {@link HeightStore} of the running server. Accessed from the server thread while
 * worlds load.</p>
 */
public final class ServerHeights {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    /** The size of a region file's header, its chunks' offsets and timestamps: all of a file of no chunk. */
    private static final long REGION_HEADER = 2 * 4096;

    private static @Nullable File storeFile;
    private static @Nullable HeightStore store;
    /** The dimensions of the store's world resolved so far. */
    private static final Set<Integer> resolved = new HashSet<>();

    private ServerHeights() {}

    /**
     * Resolves the context of a dimension and locks its layout in the world save if required.
     *
     * @param saveHandler the save handler of the world
     * @param dimensionId the dimension id
     * @param info the world's info: its type, name and generator options
     * @param provider the dimension's provider, still reporting its vanilla heights
     * @param hasSavedChunks whether the dimension already has chunks saved
     * @return the context and whether it extends the vanilla layout
     * @throws UncheckedIOException if the store cannot be read or written; loading has to stop
     *     rather than risk generating chunks with a wrong layout
     * @throws IllegalStateException if the world is locked to an extended layout that the disabled
     *     Mixins cannot store
     */
    public static synchronized HeightManager.Attachment resolve(
        ISaveHandler saveHandler,
        int dimensionId,
        WorldInfo info,
        WorldProvider provider,
        boolean hasSavedChunks
    ) {
        String worldType = info.getTerrainType().getName();
        HeightStore heights = store(saveHandler.getMapFileFromName(HeightStore.FILE_NAME));
        resolved.add(dimensionId);
        HeightLayout vanilla = vanillaLayout(provider);
        HeightLayout stored = heights.get(dimensionId).orElse(null);
        if (fixedVanillaHeight(info.getTerrainType())) {
            requireVanillaLayout(stored, dimensionId);
            if (stored == null) {
                heights.lock(dimensionId, HeightLayout.VANILLA);
                save(heights);
                LOGGER.info("Locked {} world dimension {} to {}", worldType, dimensionId, HeightLayout.VANILLA);
            }
            return HeightManager.Attachment.VANILLA;
        }
        HeightLayoutRequest layoutRequest = new HeightLayoutRequest(
            dimensionId,
            worldType,
            info.getWorldName(),
            info.getGeneratorOptions(),
            saveHandler.getWorldDirectory(),
            vanilla
        );
        HeightLayoutProvider layoutProvider = HeightLayoutProviders.of(worldType).orElse(null);

        // A provider is asked only while the dimension has no layout locked.
        if (stored == null && layoutProvider != null) {
            provide(layoutProvider, layoutRequest);
        }

        HeightRequest request = HeightManager.request(dimensionId, worldType).orElse(null);
        HeightLayout configured = request != null ? request.layoutFor(vanilla) : null;

        if (configured != null && configured.equals(vanilla)) {
            configured = null;
        }

        HeightResolver.Resolution resolution = HeightResolver.resolve(stored, configured, vanilla);
        HeightLayout layout = resolution.layout();

        if (resolution.source() == HeightResolver.Source.CONFIG
            && layoutProvider != null
            && !supports(layoutProvider, layout, layoutRequest)) {
            // Nothing locks while the height module is enabled, so a corrected configuration applies at the next start.
            LOGGER.error(
                "Dimension {} keeps its vanilla {}: the generator of world type {} does not support {}",
                dimensionId,
                vanilla,
                worldType,
                layout
            );

            if (locksVanilla(resolution, vanilla, hasSavedChunks, EngineModule.HEIGHT.isEnabled())) {
                lockVanilla(heights, dimensionId, vanilla);
            }

            return HeightManager.Attachment.VANILLA;
        }

        if (layout.equals(vanilla)) {
            // An extended height the policy asks for but HeightManager rejected, with its reason logged, is taken as a
            // mistake, as switched-off Mixins are: nothing locks, so the corrected setting applies at the next start.
            boolean rejected = request == null
                && stored == null
                && PolicyManager.heights(dimensionId, worldType).get(PolicyKeys.HEIGHT_EXTENDED);

            if (rejected) {
                LOGGER.error(
                    "Dimension {} keeps its vanilla {} until its height settings are corrected; nothing is locked",
                    dimensionId,
                    vanilla
                );
            } else if (locksVanilla(resolution, vanilla, hasSavedChunks, EngineModule.HEIGHT.isEnabled())) {
                // A dimension first loaded with Caves & Cliffs API keeps the height it was created with, vanilla
                // included, so a later setting cannot extend it behind the player's back. Dimensions with chunks
                // saved before have no record and take the configured height once.
                lockVanilla(heights, dimensionId, vanilla);
            }

            if (resolution.ignored() != null) {
                LOGGER.warn(
                    "Dimension {} is locked to its vanilla {} in this world, ignoring the configured {}",
                    dimensionId,
                    vanilla,
                    resolution.ignored()
                );
            }

            return HeightManager.Attachment.VANILLA;
        }

        if (!EngineRequirements.isAvailable(EngineFeature.EXTENDED_HEIGHTS)) {
            if (resolution.source() == HeightResolver.Source.STORED) {
                throw lockedButUnavailable(dimensionId, layout);
            }

            if (EngineModule.HEIGHT.isEnabled()) {
                // Switched-off Mixins are taken as a mistake: nothing locks, so the layout applies once they are on.
                LOGGER.error(
                    "Ignoring height layout {} of dimension {}: required Mixins {} are disabled",
                    layout,
                    dimensionId,
                    EngineRequirements.missing(EngineFeature.EXTENDED_HEIGHTS)
                );
            } else {
                LOGGER.warn(
                    "Ignoring height layout {} of dimension {}: the height module is disabled",
                    layout,
                    dimensionId
                );
            }

            if (locksVanilla(resolution, vanilla, hasSavedChunks, EngineModule.HEIGHT.isEnabled())) {
                lockVanilla(heights, dimensionId, vanilla);
            }

            return HeightManager.Attachment.VANILLA;
        }

        if (resolution.shouldLock() && hasSavedChunks && !layout.covers(vanilla)) {
            LOGGER.error(
                "Ignoring height layout {} of dimension {}: it has saved chunks, which the layout does not cover ({})",
                layout,
                dimensionId,
                vanilla
            );

            return HeightManager.Attachment.VANILLA;
        }

        HeightManager.includeInPrimers(layout);

        if (resolution.ignored() != null) {
            LOGGER.warn(
                "Dimension {} is locked to {} in this world, ignoring the configured {}",
                dimensionId,
                layout,
                resolution.ignored()
            );
        }

        if (resolution.shouldLock()) {
            heights.lock(dimensionId, layout);
            save(heights);
            LOGGER.info("Locked height layout of dimension {} to {}", dimensionId, layout);
        }

        HeightContext context = new HeightContext(
            layout,
            HeightManager.sectionOrder(false),
            request != null ? request.voidDamageLevel() : HeightManager.voidDamageLevel(dimensionId, worldType)
        );

        return new HeightManager.Attachment(context, true);
    }

    static boolean fixedVanillaHeight(WorldType type) {
        return type == WorldType.FLAT || type == WorldType.DEBUG_ALL_BLOCK_STATES;
    }

    /** Do not silently discard blocks in a world previously locked to extended heights. */
    static void requireVanillaLayout(@Nullable HeightLayout stored, int dimensionId) {
        if (stored != null && (stored.minY() != 0 || stored.height() != 256)) {
            throw new IllegalStateException("Flat or debug world dimension " + dimensionId + " is locked to " + stored
                + "; CCAPI now requires 0..256. Loading it could lose blocks outside that range.");
        }
    }

    /** Adds the layout a world type's provider gives a dimension to its policy. */
    private static void provide(HeightLayoutProvider layoutProvider, HeightLayoutRequest request) {
        String registrant = HeightLayoutProviders.registrant(request.worldType()).orElse("unknown");
        HeightLayout layout;

        try {
            layout = layoutProvider.layout(request).orElse(null);
        } catch (RuntimeException e) {
            LOGGER.error(
                "The height layout provider of {} for world type {} failed for dimension {}",
                registrant,
                request.worldType(),
                request.dimensionId(),
                e
            );

            return;
        }

        if (layout == null) {
            return;
        }

        PolicyValues values = new PolicyValues();
        values.set(PolicyKeys.HEIGHT_EXTENDED, true);
        values.set(PolicyKeys.MIN_Y, layout.minY());
        values.set(PolicyKeys.MAX_Y, layout.maxY() + 1);
        values.set(PolicyKeys.LOGICAL_HEIGHT, OptionalInt.of(layout.logicalHeight()));
        PolicyManager.provide(
            request.dimensionId(),
            "the height provider of " + registrant + " for world type " + request.worldType(),
            values
        );
        LOGGER.info(
            "Height provider of {} for world type {} gives dimension {} the layout {}",
            registrant,
            request.worldType(),
            request.dimensionId(),
            layout
        );
    }

    /** Whether a world type's provider supports a layout; a failing provider is taken to support it. */
    private static boolean supports(
        HeightLayoutProvider layoutProvider,
        HeightLayout layout,
        HeightLayoutRequest request
    ) {
        try {
            return layoutProvider.supports(layout, request);
        } catch (RuntimeException e) {
            LOGGER.error(
                "The height layout provider for world type {} failed to check {}",
                request.worldType(),
                layout,
                e
            );

            return true;
        }
    }

    /**
     * Resolves a dimension whose world did not resolve its layout while it was built, because the Mixins that do so
     * are switched off or the {@code height} module is disabled: such a dimension keeps its vanilla layout, which is
     * locked as {@link #resolve} locks it, so that switching extended heights on later does not extend it. Refuses a
     * dimension locked to an extended layout. Does nothing for a dimension already resolved. Runs before the
     * dimension's chunks are saved, and needs no Mixin.
     *
     * @param saveHandler the save handler of the world
     * @param dimensionId the dimension id
     * @param info the world's info: its type, name and generator options
     * @param provider the dimension's provider
     * @throws UncheckedIOException if the store cannot be read or written
     * @throws IllegalStateException if the dimension is locked to an extended layout
     */
    public static synchronized void resolveUnresolved(
        ISaveHandler saveHandler,
        int dimensionId,
        WorldInfo info,
        WorldProvider provider
    ) {
        // Reads the store first: opening another world's store forgets what was resolved in the last one.
        store(saveHandler.getMapFileFromName(HeightStore.FILE_NAME));

        if (!resolved.contains(dimensionId)) {
            resolve(saveHandler, dimensionId, info, provider, hasSavedChunks(saveHandler, provider));
        }
    }

    /**
     * Whether a dimension has a region file holding a chunk, in the folder of {@code AnvilSaveHandler#getChunkLoader}.
     * A region file of no chunk counts as none: vanilla creates one with its header alone as soon as it reads a chunk
     * it has not saved, as while a new world generates its spawn area.
     *
     * @param saveHandler the save handler of the world
     * @param provider the dimension's provider
     * @return {@code true} if the dimension has chunks saved
     */
    public static boolean hasSavedChunks(ISaveHandler saveHandler, WorldProvider provider) {
        String saveFolder = provider.getSaveFolder();
        File dimensionDirectory = saveFolder == null
            ? saveHandler.getWorldDirectory()
            : new File(saveHandler.getWorldDirectory(), saveFolder);
        File[] regions = new File(dimensionDirectory, "region").listFiles(
            (directory, name) -> name.endsWith(".mca") && new File(directory, name).length() > REGION_HEADER
        );

        return regions != null && regions.length > 0;
    }

    /**
     * Whether a resolution locks the dimension's vanilla layout: a dimension without saved chunks that keeps its
     * vanilla layout because nothing asks for another, or because the {@code height} module is disabled. Switched-off
     * Mixins of an enabled module lock nothing, so that the configured layout applies once they are switched on.
     *
     * @param resolution the resolution
     * @param vanilla the dimension's vanilla layout
     * @param hasSavedChunks whether the dimension has chunks saved
     * @param heightModule whether the {@code height} module is enabled
     * @return {@code true} if the vanilla layout is to be locked
     */
    static boolean locksVanilla(
        HeightResolver.Resolution resolution,
        HeightLayout vanilla,
        boolean hasSavedChunks,
        boolean heightModule
    ) {
        if (hasSavedChunks) {
            return false;
        }

        return switch (resolution.source()) {
            case FALLBACK -> true;
            case CONFIG -> !heightModule || resolution.layout().equals(vanilla);
            case STORED -> false;
        };
    }

    private static void lockVanilla(HeightStore heights, int dimensionId, HeightLayout vanilla) {
        heights.lock(dimensionId, vanilla);
        save(heights);
        LOGGER.info("Locked height layout of dimension {} to its vanilla {}", dimensionId, vanilla);
    }

    /**
     * Resolves whether a dimension uses 3D biomes, and records it in the world save the first time.
     *
     * @param saveHandler the save handler of the world
     * @param dimensionId the dimension id
     * @param requested whether the configuration or a mod asks for 3D biomes
     * @return {@code true} if the dimension uses 3D biomes: requested, or used by this world before
     * @throws UncheckedIOException if the store cannot be read or written
     */
    public static synchronized boolean resolveBiomes(ISaveHandler saveHandler, int dimensionId, boolean requested) {
        HeightStore heights = store(saveHandler.getMapFileFromName(HeightStore.FILE_NAME));

        if (heights.hasBiomes3d(dimensionId)) {
            if (!requested) {
                LOGGER.info("Dimension {} keeps 3D biomes, which this world has used", dimensionId);
            }

            return true;
        }

        if (requested) {
            heights.lockBiomes3d(dimensionId);
            save(heights);
            LOGGER.info("Dimension {} uses 3D biomes from now on", dimensionId);
        }

        return requested;
    }

    /**
     * Warns when a dimension that has used 3D biomes loads without the biomes module: it falls back to the
     * 2D surface biomes, and chunks saved now lose their 3D biomes.
     *
     * @param saveHandler the save handler of the world
     * @param dimensionId the dimension id
     */
    public static synchronized void checkBiomesAvailable(ISaveHandler saveHandler, int dimensionId) {
        if (!EngineModule.BIOMES.isEnabled()
            && store(saveHandler.getMapFileFromName(HeightStore.FILE_NAME)).hasBiomes3d(dimensionId)) {
            LOGGER.warn(
                "Dimension {} has used 3D biomes, but the biomes module is disabled: it uses its 2D surface"
                    + " biomes, and chunks saved now lose their 3D biomes",
                dimensionId
            );
        }
    }

    /**
     * Returns the layout a provider reports before an extended layout is attached: its height and
     * actual height. Providers reporting values that form no storable layout count as vanilla.
     *
     * @param provider the provider
     * @return the vanilla layout of the dimension
     */
    public static HeightLayout vanillaLayout(WorldProvider provider) {
        try {
            int height = provider.getHeight();
            HeightContext.checkSections(0, height);

            return new HeightLayout(0, height, Math.clamp(provider.getActualHeight(), 0, height));
        } catch (RuntimeException e) {
            LOGGER.warn(
                "World provider {} reports no storable height layout, assuming {}",
                provider.getClass().getName(),
                HeightLayout.VANILLA,
                e
            );

            return HeightLayout.VANILLA;
        }
    }

    private static IllegalStateException lockedButUnavailable(int dimensionId, HeightLayout layout) {
        String cause = EngineModule.HEIGHT.isEnabled()
            ? "the required Mixins " + EngineRequirements.missing(EngineFeature.EXTENDED_HEIGHTS) + " are disabled"
            : "the height module is disabled";

        return new IllegalStateException(
            "Dimension "
                + dimensionId
                + " is locked to "
                + layout
                + " but "
                + cause
                + ". Loading it would lose blocks outside the vanilla height."
        );
    }

    /** Forgets the store of the stopped server. */
    public static synchronized void reset() {
        storeFile = null;
        store = null;
        resolved.clear();
    }

    private static HeightStore store(File file) {
        if (store == null || !file.equals(storeFile)) {
            try {
                store = HeightStore.load(file);
                storeFile = file;
                resolved.clear();
            } catch (IOException e) {
                throw new UncheckedIOException(
                    "Cannot read height layouts from "
                        + file
                        + "; its version before the last"
                        + " save, if any, is "
                        + HeightStore.previous(file),
                    e
                );
            }
        }

        return store;
    }

    private static void save(HeightStore heights) {
        try {
            heights.save(storeFile);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write height layouts to " + storeFile, e);
        }
    }
}
