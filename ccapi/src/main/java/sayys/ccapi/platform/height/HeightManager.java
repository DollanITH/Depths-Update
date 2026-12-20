package sayys.ccapi.platform.height;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.DepthFill;
import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.core.HeightConfigParser;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.HeightContextHolder;
import sayys.ccapi.core.HeightRequest;
import sayys.ccapi.core.PrimerGeometry;
import sayys.ccapi.core.SectionOrder;
import sayys.ccapi.platform.config.CCAPIConfig;
import sayys.ccapi.platform.mixin.EngineFeature;
import sayys.ccapi.platform.mixin.EngineRequirements;
import sayys.ccapi.platform.policy.PolicyManager;

/**
 * Entry point to the height state of worlds.
 *
 * <p>Every world carries its own {@link HeightContext}: server worlds resolve and lock theirs when
 * they are constructed ({@link ServerHeights}), client worlds receive it from the server. This class
 * reads those attachments and turns the {@code height} keys of the policy model into requests.</p>
 */
public final class HeightManager {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private static volatile PrimerGeometry primerGeometry = PrimerGeometry.VANILLA;

    private HeightManager() {}

    /**
     * Height state attached to a world.
     *
     * @param context the context
     * @param extended whether it differs from the dimension's vanilla layout
     */
    public record Attachment(HeightContext context, boolean extended) {
        /** State of a world using its vanilla layout. */
        public static final Attachment VANILLA = new Attachment(HeightContext.VANILLA, false);

        public Attachment {
            Objects.requireNonNull(context, "context");
        }
    }

    /**
     * Returns the context of a world: its locked layout on the server, the layout the server sent on
     * the client, the vanilla context otherwise.
     */
    public static HeightContext get(@Nullable World world) {
        return world instanceof HeightContextHolder holder ? holder.ccapi$heightContext() : HeightContext.VANILLA;
    }

    /**
     * Returns the context of a dimension: the one of its loaded server world, otherwise what the
     * policy requests for it, which may differ from a layout already locked in a world.
     */
    public static HeightContext get(int dimensionId) {
        World world = DimensionManager.getWorld(dimensionId);

        if (world != null) {
            return get(world);
        }

        return request(dimensionId).map(
            request -> new HeightContext(request.layoutFor(HeightLayout.VANILLA), request.voidDamageLevel())
        ).orElse(HeightContext.VANILLA);
    }

    /**
     * Returns the section order for a world being attached now: the configured order, or
     * {@link SectionOrder#LEGACY} when the Mixins that map chunk packets on this side are switched off
     * ({@link EngineFeature#SERVER_PACKET_MAPPING}, {@link EngineFeature#CLIENT_PACKET_MAPPING}).
     *
     * @param client whether the world is a client world, which reads chunk packets
     * @return the section order
     */
    public static SectionOrder sectionOrder(boolean client) {
        boolean packetMapping = EngineRequirements.isAvailable(
            client ? EngineFeature.CLIENT_PACKET_MAPPING : EngineFeature.SERVER_PACKET_MAPPING
        );

        return SectionOrder.resolve(CCAPIConfig.heightExtension.sectionOrder, packetMapping, LOGGER::warn);
    }

    /** Whether a world uses a layout other than the vanilla layout of its dimension. */
    public static boolean isExtended(@Nullable World world) {
        return world instanceof HeightContextHolder holder && holder.ccapi$isHeightExtended();
    }

    /** Whether a dimension's loaded world, or else its policy, extends the vanilla layout. */
    public static boolean isExtended(int dimensionId) {
        World world = DimensionManager.getWorld(dimensionId);

        return world != null ? isExtended(world) : request(dimensionId).isPresent();
    }

    /**
     * Returns the largest configured or loaded dimension layout. Compatibility APIs without a world argument use it
     * only for their global position-validity checks.
     */
    public static HeightContext getMaxContext() {
        HeightContext largest = HeightContext.VANILLA;

        for (int dimensionId : DimensionManager.getIDs()) {
            HeightContext context = get(dimensionId);

            if (context.height() > largest.height()) {
                largest = context;
            }
        }

        return largest;
    }

    /**
     * Returns the height the policy requests for a dimension, for the running server's world type.
     *
     * @param dimensionId the dimension id
     * @return the request, if the dimension is extended
     */
    public static Optional<HeightRequest> request(int dimensionId) {
        return fromPolicy(PolicyManager.heights(dimensionId));
    }

    /**
     * Returns the height the policy requests for a dimension of a world type.
     *
     * @param dimensionId the dimension id
     * @param worldType the world type's name
     * @return the request, if the dimension is extended
     */
    public static Optional<HeightRequest> request(int dimensionId, String worldType) {
        return fromPolicy(PolicyManager.heights(dimensionId, worldType));
    }

    /**
     * Returns the height a policy requests.
     *
     * @param policy the policy of a dimension
     * @return the request, if the policy extends the dimension
     */
    public static Optional<HeightRequest> fromPolicy(UndergroundPolicy policy) {
        if (!policy.get(PolicyKeys.HEIGHT_EXTENDED)) {
            return Optional.empty();
        }

        List<String> warnings = new ArrayList<>();
        int minY = HeightConfigParser.roundToSection(policy.get(PolicyKeys.MIN_Y), false, "min_y", warnings);
        int topY = HeightConfigParser.roundToSection(policy.get(PolicyKeys.MAX_Y), true, "max_y", warnings);
        warnings.forEach(LOGGER::warn);

        try {
            return Optional.of(
                new HeightRequest(
                    minY,
                    topY,
                    policy.get(PolicyKeys.LOGICAL_HEIGHT),
                    policy.get(PolicyKeys.VOID_DAMAGE_LEVEL)
                )
            );
        } catch (IllegalArgumentException e) {
            LOGGER.error("Ignoring the requested height {}..{}: {}", minY, topY, e.getMessage());

            return Optional.empty();
        }
    }

    /**
     * Returns the void damage level the policy sets for a dimension of a world type.
     *
     * @param dimensionId the dimension id
     * @param worldType the world type's name
     * @return the void damage level
     */
    public static int voidDamageLevel(int dimensionId, String worldType) {
        return PolicyManager.heights(dimensionId, worldType).get(PolicyKeys.VOID_DAMAGE_LEVEL);
    }

    /**
     * Returns the shape of every {@code ChunkPrimer}, covering every layout resolved so far.
     */
    public static PrimerGeometry primerGeometry() {
        return primerGeometry;
    }

    /**
     * Grows the primer geometry to hold a layout. Primers live for one chunk generation; worlds load
     * on the server thread between generations, so no primer of the old shape is in use.
     *
     * @param layout the layout of a world about to load
     */
    public static synchronized void includeInPrimers(HeightLayout layout) {
        PrimerGeometry current = primerGeometry;

        if (!current.covers(layout)) {
            PrimerGeometry grown = current.including(layout);
            primerGeometry = grown;
            LOGGER.info("Chunk generation buffers now cover {}..{}", grown.minY(), grown.maxY());
        }
    }

    public static int getMinY(@Nullable World world) {
        return get(world).minY();
    }

    public static int getTopY(@Nullable World world) {
        return get(world).topY();
    }

    /**
     * Returns how chunks of generators other than the vanilla overworld generator are completed
     * below {@code y = 0} in the given world.
     */
    public static DepthFill depthFill(World world) {
        UndergroundPolicy policy = PolicyManager.get(world);

        return switch (policy.get(PolicyKeys.DEPTH_FILL)) {
            case NONE -> DepthFill.NONE;
            case EXTEND -> policy.get(PolicyKeys.DEPTH_FILL_BLOCK).map(DepthFill::extend).orElse(DepthFill.EXTEND);
        };
    }

    public static int getVoidDamageLevel(@Nullable World world) {
        return get(world).voidDamageLevel();
    }
}
