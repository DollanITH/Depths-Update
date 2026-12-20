package sayys.ccapi.platform.mixin;

/**
 * A feature of Caves &amp; Cliffs API that needs certain modules and Mixins to work. What each needs is written once,
 * in {@link EngineRequirements}.
 */
public enum EngineFeature {
    /**
     * Dimensions taller than vanilla's {@code 0..255}. Without it, blocks outside that range would not be stored,
     * saved or sent to clients, so every dimension keeps its vanilla height.
     */
    EXTENDED_HEIGHTS,

    /**
     * Large features generated over the 3x3 chunks around a chunk once those are loaded. Without it, they generate in
     * population, within the 2x2 chunks it loads, as with the policy's {@code placement/region_features} off.
     */
    REGION_FEATURES,

    /**
     * Dropping the bedrock a generator writes, so that the policy's floor and ceiling can take its place. Without it,
     * the policy's bedrock settings are not applied at vanilla height, rather than added to vanilla's bedrock.
     */
    BEDROCK_FILTER,

    /**
     * The marks of the generation steps that ran on a buffer and on the chunk built from it. Without them, a step a
     * generator calls cannot be told from one it did not call, so only the generator's profile decides who runs it.
     */
    GENERATION_MARKS,

    /**
     * A server sending chunk packets in the configured section order. Without it, extended dimensions send them in
     * {@link sayys.ccapi.core.SectionOrder#LEGACY} order.
     */
    SERVER_PACKET_MAPPING,

    /**
     * A client reading chunk packets in the configured section order. Without it, the client reads them in
     * {@link sayys.ccapi.core.SectionOrder#LEGACY} order.
     */
    CLIENT_PACKET_MAPPING,

    /**
     * A client rendering the blocks and entities of an extended dimension. Without it, the client still receives and
     * stores them, but draws nothing outside {@code 0..255}, or nothing at all without the render chunk grid. A client
     * cannot change the height a server sends, so it only warns when it receives an extended dimension.
     */
    CLIENT_EXTENDED_RENDERING
}
