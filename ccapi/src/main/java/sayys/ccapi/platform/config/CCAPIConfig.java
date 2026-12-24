package sayys.ccapi.platform.config;

import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.SectionOrder;

/**
 * Config of Caves & Cliffs API, stored in {@code config/ccapi.cfg}.
 *
 * <p>Loaded during Mixin application, before mods are constructed, since the Mixin toggles decide
 * which Mixins apply. Its static initialization must not load game classes.</p>
 */
@Config(modid = Reference.MOD_ID)
public class CCAPIConfig {
    @Mod.EventBusSubscriber(modid = Reference.MOD_ID)
    private static class EventHandler {
        @SubscribeEvent
        public static void onConfigChanged(final ConfigChangedEvent.OnConfigChangedEvent event) {
            if (event.getModID().equals(Reference.MOD_ID)) {
                ConfigManager.sync(Reference.MOD_ID, Config.Type.INSTANCE);

            }
        }
    }

    public static class Debug {
        @Config.Name("Verify Mixins")
        @Config.Comment(
            {
                "Load every class patched by this mod during startup, so that a Mixin failing to apply crashes",
                "the game immediately instead of when the patched block, entity or command is first used.",
                "Logs 'Verified N Mixin targets'. Slows down startup slightly; leave disabled for normal play."}
        )
        @Config.RequiresMcRestart
        public boolean verifyMixins = false;

        @Config.Name("Depth Test Biomes")
        @Config.Comment(
            {
                "Enable 3D biomes in the Overworld with a diagnostic biome source: Hell below y = 0, Sky above y = 255,",
                "the normal biomes in between. For testing only; worlds keep 3D biomes once used."}
        )
        @Config.RequiresWorldRestart
        public boolean depthTestBiomes = false;

        @Config.Name("Test Cave Biomes")
        @Config.Comment(
            {
                "Register two vanilla biomes as cave biomes of the Overworld, at the climate of modern vanilla's caves:",
                "mesa where dripstone caves would be, jungle where lush caves would be. For testing only; the Overworld",
                "keeps 3D biomes once used."}
        )
        @Config.RequiresMcRestart
        public boolean testCaveBiomes = false;
    }

    @Config.Name("Debug")
    @Config.Comment("Debug Settings")
    public static final Debug DEBUG = new Debug();

    @Config.Name("Height Extension")
    @Config.Comment(
        {
            "Settings of extended heights that are read on both sides. The heights of dimensions are set in",
            "config/ccapi/: global.cfg, worldtypes/<name>.cfg and dimensions/<id>.cfg (see example.cfg)."}
    )
    public static final HeightExtension heightExtension = new HeightExtension();

    public static class HeightExtension {
        @Config.Name("Section Order")
        @Config.Comment(
            {
                "In-memory order of chunk sections in extended dimensions.",
                "  LEGACY: sections of y = 0..255 keep their vanilla array indices, sections below y = 0 come last.",
                "    For mods that read Chunk#getBlockStorageArray()[SectionPos.blockToSectionCoord(y)] directly. Mods that scan the array",
                "    from its end for the highest section may pick a section below y = 0.",
                "  MODERN: array order equals height order, as in Minecraft 1.18 and later. Mods that scan the",
                "    array in order work; mods that index it by y >> 4 read the wrong sections.",
                "Saves and network packets do not depend on it: it can be changed for existing worlds, and",
                "servers and clients may use different orders. Applies when a world loads."}
        )
        @Config.RequiresWorldRestart
        public SectionOrder sectionOrder = SectionOrder.MODERN;
    }

    @Config.Name("Biomes")
    @Config.Comment(
        {
            "3D biomes: one biome per 4x4x4 blocks instead of one per column. Needs the 'biomes' module.",
            "Once a world has used 3D biomes for a dimension, it keeps them; removing the dimension here has no",
            "effect on that world."}
    )
    public static final Biomes BIOMES = new Biomes();

    public static class Biomes {
        @Config.Name("Dimensions")
        @Config.Comment("Dimension IDs using 3D biomes, in addition to those enabled by mods.")
        @Config.RequiresWorldRestart
        public int[] dimensions = {};
    }

    @Config.Name("Modules")
    @Config.Comment(
        {
            "Modules of Caves & Cliffs API. A disabled module applies none of its Mixins.",
            "Turn 'generation' off when another mod generates the terrain below y = 0 itself."}
    )
    @Config.RequiresMcRestart
    public static final Modules MODULES = new Modules();

    public static class Modules {
        @Config.Name("height")
        @Config.Comment(
            {
                "Extended world height: storage, saving, network, lighting, gameplay bounds and rendering.",
                "Without it every dimension keeps the vanilla height, and worlds locked to an extended height",
                "refuse to load."}
        )
        public boolean height = true;

        @Config.Name("generation")
        @Config.Comment(
            {
                "The underground of new chunks: primer processors registered by mods and underground density, and",
                "below y = 0 the depth fill and the vanilla cave and ravine carvers. Without 'height' it works at",
                "vanilla height."}
        )
        public boolean generation = true;

        @Config.Name("compat")
        @Config.Comment("Compatibility with OptiFine, Nothirium, Celeritas, RLTweaker, RTG and OTG.")
        public boolean compat = true;

        @Config.Name("biomes")
        @Config.Comment(
            {
                "3D biomes: storage, saving, network and per-block lookup. Without it every dimension keeps 2D",
                "biomes, and worlds that have used 3D biomes fall back to their surface biomes."}
        )
        public boolean biomes = true;

        @Config.Name("placement")
        @Config.Comment(
            {
                "Placement of features that mods register, in the generation steps of modern vanilla, and the",
                "ores of registered host stones such as deepslate. Without it registered features do not generate."}
        )
        public boolean placement = true;
    }

    @Config.Name("Mixins")
    @Config.Comment(
        {
            "Individual Mixin toggles of Caves & Cliffs API, to resolve conflicts with other mods.",
            "Extended heights turn themselves off when a Mixin they require is disabled."}
    )
    @Config.RequiresMcRestart
    public static final Mixins MIXINS = new Mixins();

    /**
     * One toggle per Mixin of the {@code ccapi} Mixin configurations, named after the Mixin class
     * without its {@code Mixin} prefix. {@code MixinTogglesTest} keeps this list and the Mixin
     * configurations in sync. {@link sayys.ccapi.api.mixin.MixinToggles} reads these fields by
     * reflection, so direct-reference inspections may report them as unused.
     */
    @SuppressWarnings("unused")
    public static class Mixins {
        // Height: storage, I/O and network

        @Config.Comment("World bounds over the extended height. Required by extended heights.")
        public boolean world = true;

        @Config.Comment("Light lookups of worlds below y = 0 and above y = 255.")
        public boolean worldLight = true;

        @Config.Comment("Top solid block of a column below y = 0, for teleports, spawns and decoration.")
        public boolean worldSurface = true;

        @Config.Comment("Chunk section storage. Required by extended heights.")
        public boolean chunk = true;

        @Config.Comment(
            {
                "Chunk light and heightmaps below y = 0 and above y = 255. Required by extended heights; switch it off to keep",
                "a conflicting lighting mod, at vanilla height."}
        )
        public boolean chunkLight = true;

        @Config.Comment("Entity lists of chunk sections below y = 0 and above y = 255.")
        public boolean chunkEntities = true;

        @Config.Comment("Precipitation surface of columns below y = 0, for rain, snow and lightning in deep shafts.")
        public boolean chunkPrecipitation = true;

        @Config.Comment("Chunk generation buffer covering the extended height. Required by extended heights.")
        public boolean chunkPrimer = true;

        @Config.Comment("Fluidlogged API generation buffer covering the extended height.")
        public boolean iFluidStatePrimer = true;

        @Config.Comment(
            {
                "Fluidlogged API fluid storage of chunks below y = 0 and above y = 255, which it otherwise shares with the",
                "blocks 256 above or below them."}
        )
        public boolean fluidStateCapabilityVanilla = true;

        @Config.Comment("RoughlyEnoughIDs generation buffer covering the extended height.")
        public boolean reidChunkPrimer = true;

        @Config.Comment(
            {
                "Loading chunk sections of the extended height from disk, and keeping sections outside the height saved",
                "unchanged. Required by extended heights."}
        )
        public boolean anvilChunkLoader = true;

        @Config.Comment("Full chunk packets covering every section. Required by extended heights.")
        public boolean sPacketChunkData = true;

        @Config.Comment("Block change packets with full Y coordinates. Required by extended heights.")
        public boolean playerChunkMapEntry = true;

        @Config.Comment("Block and light snapshots used for meshes and pathfinding. Required by extended heights.")
        public boolean chunkCache = true;

        @Config.Comment("World height reported by the dimension provider. Required by extended heights.")
        public boolean worldProvider = true;

        @Config.Comment("Server build limit reaches the highest configured dimension height.")
        public boolean minecraftServerBuildLimit = true;

        @Config.Comment(
            "Resolves the height of server worlds and locks it in the world save. Required by extended heights."
        )
        public boolean worldServer = true;

        @Config.Comment("Lets players build up to the top of the extended world they are in.")
        public boolean netHandlerPlayServerBuildLimit = true;

        @Config.Comment(
            "Sends the height of each dimension to clients before they create its world. Required by extended heights."
        )
        public boolean netHandlerPlayServerHeightSync = true;

        // World generation

        @Config.Comment("Deep fill below y = 0 and noise caves for the vanilla overworld generator.")
        public boolean chunkGeneratorOverworld = true;

        @Config.Comment(
            {
                "Completes the chunks of every generator: drops vanilla's bedrock floor in extended dimensions, carries the",
                "generation marks over, and fills below y = 0 with noise caves for other generators, see 'Depth Fill'.",
                "Required by extended heights."}
        )
        public boolean chunkProviderServer = true;

        @Config.Comment("Legacy caves carved across the extended height.")
        public boolean mapGenCaves = true;

        @Config.Comment(
            "Deep fill for other generators before their caves, ravines and structures generate, so that legacy caves continue below y = 0."
        )
        public boolean mapGenBase = true;

        @Config.Comment("Fluid of aquifers that may flow gets a tick once its chunk populates.")
        public boolean chunkFluidTicks = true;

        @Config.Comment(
            "Caves that open beside water of the next chunk are sealed before population, so the water does not drain into them."
        )
        public boolean chunkBorderWater = true;

        @Config.Comment(
            {
                "Generation buffers remember the generation steps that ran on them, and drop vanilla bedrock where the policy replaces it.",
                "Required by extended heights while this module is enabled. Off at vanilla height: the policy's bedrock settings are not applied."}
        )
        public boolean chunkPrimerGeneration = true;

        @Config.Comment(
            {
                "Chunks remember the generation steps that ran on the buffer they were built from.",
                "Required by extended heights while this module is enabled."}
        )
        public boolean chunkMarks = true;

        @Config.Comment("Springs form in registered base stone such as deepslate, not only in stone.")
        public boolean worldGenLiquids = true;

        @Config.Comment("Legacy ravines carved across the extended height.")
        public boolean mapGenRavine = true;

        @Config.Comment(
            "Numbers and heights of lakes, lava lakes and dungeons of the vanilla overworld generator from the policy."
        )
        public boolean chunkGeneratorOverworldNumbers = true;

        @Config.Comment("Numbers of vanilla ores and stone blobs of biome decoration from the policy.")
        public boolean biomeDecoratorNumbers = true;

        @Config.Comment("The bedrock floor and ceiling of the vanilla nether generator from the policy.")
        public boolean chunkGeneratorHell = true;

        // Gameplay bounds

        @Config.Comment("Void damage starting at the configured void damage level.")
        public boolean entity = true;

        @Config.Comment("Natural spawning across the extended height.")
        public boolean worldEntitySpawner = true;

        @Config.Comment("Sand and gravel fall down to the bottom of the world.")
        public boolean blockFalling = true;

        @Config.Comment("Wither building and skull placement below y = 0.")
        public boolean blockSkull = true;

        @Config.Comment("Walking path nodes found down to the bottom of the world.")
        public boolean walkNodeProcessor = true;

        @Config.Comment("Boat buoyancy below y = 0.")
        public boolean entityBoat = true;

        @Config.Comment("Scheduled block and fluid ticks of the whole height are saved with their chunk.")
        public boolean worldServerTicks = true;

        @Config.Comment("Small mushrooms stay anywhere in the world height.")
        public boolean blockMushroom = true;

        @Config.Comment("Block positions of all commands accept the whole world height.")
        public boolean commandBase = true;

        @Config.Comment("/fill accepts the whole world height.")
        public boolean commandFill = true;

        @Config.Comment("/clone accepts the whole world height.")
        public boolean commandClone = true;

        @Config.Comment("/testforblocks accepts the whole world height.")
        public boolean commandCompare = true;

        @Config.Comment("/spreadplayers finds ground down to the bottom of the world.")
        public boolean commandSpreadPlayersPosition = true;

        @Config.Comment("Pistons push blocks down to the bottom of the world.")
        public boolean blockPistonBase = true;

        @Config.Comment("Portal zombie pigmen find ground down to the bottom of the world.")
        public boolean blockPortal = true;

        @Config.Comment("Nether portal frames are detected down to the bottom of the world.")
        public boolean blockPortalSize = true;

        @Config.Comment("Nether portals are found and placed down to the bottom of the world.")
        public boolean teleporter = true;

        @Config.Comment("Minecarts take void damage at the configured void damage level.")
        public boolean entityMinecart = true;

        @Config.Comment("New players stuck in blocks are moved up to the top of the world.")
        public boolean entityPlayerMP = true;

        @Config.Comment("Respawning players stuck in blocks are moved up to the top of the world.")
        public boolean playerList = true;

        @Config.Comment("Random teleports and the slow fall in unloaded chunks reach the bottom of the world.")
        public boolean entityLivingBase = true;

        @Config.Comment("Chorus fruit teleports down to the bottom of the world.")
        public boolean itemChorusFruit = true;

        @Config.Comment("Shulkers teleport down to the bottom of the world.")
        public boolean entityShulker = true;

        @Config.Comment("Bats fly down to the bottom of the world.")
        public boolean entityBat = true;

        @Config.Comment("Ground navigation finds the ground down to the bottom of the world.")
        public boolean pathNavigateGround = true;

        @Config.Comment("Falling blocks drop as items only outside the world height.")
        public boolean entityFallingBlock = true;

        @Config.Comment("Chorus plants grow up to the top of the world.")
        public boolean blockChorusFlower = true;

        @Config.Comment("Lava sets fire only in loaded chunks across the whole world height.")
        public boolean blockStaticLiquid = true;

        @Config.Comment("Grass spreads only into loaded chunks across the whole world height.")
        public boolean blockGrass = true;

        @Config.Comment("Lily pads stay on water anywhere in the world height.")
        public boolean blockLilyPad = true;

        @Config.Comment("Vines spread across the whole world height.")
        public boolean blockVine = true;

        @Config.Comment("Beacon beams are traced up to the top of the world.")
        public boolean tileEntityBeacon = true;

        @Config.Comment("The dragon egg falls down to the bottom of the world.")
        public boolean blockDragonEgg = true;

        @Config.Comment("Water freezes and snow settles across the whole world height.")
        public boolean worldGameplay = true;

        // Feature generators, used by saplings, bone meal and decoration

        @Config.Comment("Oak and jungle trees grow anywhere in the world height.")
        public boolean worldGenTrees = true;

        @Config.Comment("Birch trees grow anywhere in the world height.")
        public boolean worldGenBirchTree = true;

        @Config.Comment("Acacia trees grow anywhere in the world height.")
        public boolean worldGenSavannaTree = true;

        @Config.Comment("Swamp oaks grow anywhere in the world height.")
        public boolean worldGenSwamp = true;

        @Config.Comment("Pine trees grow anywhere in the world height.")
        public boolean worldGenTaiga1 = true;

        @Config.Comment("Spruce trees grow anywhere in the world height.")
        public boolean worldGenTaiga2 = true;

        @Config.Comment("Two by two trees grow anywhere in the world height.")
        public boolean worldGenHugeTrees = true;

        @Config.Comment("Huge mushrooms grow anywhere in the world height.")
        public boolean worldGenBigMushroom = true;

        @Config.Comment("Dark oaks grow anywhere in the world height.")
        public boolean worldGenCanopyTree = true;

        @Config.Comment("Desert wells find ground down to the bottom of the world.")
        public boolean worldGenDesertWells = true;

        @Config.Comment("Packed ice paths find ground down to the bottom of the world.")
        public boolean worldGenIcePath = true;

        @Config.Comment("Ice spikes find ground down to the bottom of the world.")
        public boolean worldGenIceSpike = true;

        @Config.Comment("Mossy boulders find ground down to the bottom of the world.")
        public boolean worldGenBlockBlob = true;

        @Config.Comment("Lakes find ground down to the bottom of the world.")
        public boolean worldGenLakes = true;

        @Config.Comment("Dungeon walls are checked down to the bottom of the world.")
        public boolean worldGenDungeons = true;

        @Config.Comment("The bonus chest may be placed down to the bottom of the world.")
        public boolean worldGeneratorBonusChest = true;

        @Config.Comment("Nether flowers keep clear of the top of the world.")
        public boolean worldGenFlowers = true;

        @Config.Comment("Nether double plants keep clear of the top of the world.")
        public boolean worldGenDoublePlant = true;

        @Config.Comment(
            "Plains, savannas and taigas place their double plants over surfaces below y = -32 without failing."
        )
        public boolean biomePlantBounds = true;

        @Config.Comment("Forests place their double plants over surfaces below y = -32 without failing.")
        public boolean biomeForestPlantBounds = true;

        // Client

        @Config.Comment("Client chunk sections created with their real Y.")
        public boolean chunkClient = true;

        @Config.Comment("Client spawn displacement covers the whole world height.")
        public boolean entityClient = true;

        @Config.Comment("Void fog measured from the bottom of the world (not used with OptiFine).")
        public boolean entityRenderer = true;

        @Config.Comment("F3 details across the whole world height (not used with OptiFine).")
        public boolean guiOverlayDebug = true;

        @Config.Comment(
            {
                "Entity rendering bounds across the world height (not used with OptiFine). Required to show extended",
                "heights."}
        )
        public boolean renderGlobalBounds = true;

        @Config.Comment(
            {
                "Render chunk search across the world height (not used with OptiFine or Celeritas). Required to show extended",
                "heights."}
        )
        public boolean renderGlobalTerrainBounds = true;

        @Config.Comment(
            {
                "Render chunk grid covering the extended height. Required to show extended heights, and anything at all",
                "in them."}
        )
        public boolean viewFrustum = true;

        @Config.Comment("Entity rendering across the extended height. Required to show extended heights.")
        public boolean renderGlobal = true;

        @Config.Comment(
            {
                "Render chunk culling across the extended height (not used with OptiFine). Required to show extended",
                "heights."}
        )
        public boolean renderGlobalChunkOffset = true;

        @Config.Comment(
            "Dark sky box below the horizon measured from the bottom of the world (not used with OptiFine)."
        )
        public boolean renderGlobalSky = true;

        @Config.Comment("Re-rendering of received chunks across the extended height.")
        public boolean netHandlerPlayClient = true;

        @Config.Comment("Re-rendering of unloaded chunks and ambient cave sounds across the extended height.")
        public boolean worldClient = true;

        @Config.Comment("Client neighbour light queries below y = 0.")
        public boolean worldLighting = true;

        @Config.Comment("Light in chunk mesh snapshots below y = 0.")
        public boolean chunkCacheLighting = true;

        @Config.Comment("Chunk border debug view (F3 + G) across the extended height.")
        public boolean debugRendererChunkBorder = true;

        // Mod compatibility, applied only when the mod is present

        @Config.Comment("OptiFine: render chunk neighbours across the extended height.")
        public boolean optiFineRenderChunk = true;

        @Config.Comment("OptiFine: render chunk grid links across the extended height.")
        public boolean optiFineViewFrustum = true;

        @Config.Comment("OptiFine: render chunk block counts of extended sections.")
        public boolean optiFineRenderChunkUtils = true;

        @Config.Comment("OptiFine: disable render regions, whose grouping does not include Y.")
        public boolean optiFineDisableRenderRegions = true;

        @Config.Comment("OptiFine shaders: offset camera Y to keep the extended world's sky visible.")
        public boolean optiFineShaders = true;

        @Config.Comment(
            "OptiFine: dark sky box below the horizon measured from the bottom of the world, where OptiFine keeps it."
        )
        public boolean optiFineRenderGlobalSky = true;

        @Config.Comment("Nothirium: section lookup across the extended height.")
        public boolean nothiriumWorldUtil = true;

        @Config.Comment("Nothirium: render chunk updates across the extended height.")
        public boolean nothiriumRenderChunk = true;

        @Config.Comment("Nothirium: face culling at the bottom of the world.")
        public boolean nothiriumDirectionDown = true;

        @Config.Comment("Nothirium: face culling at the top of the world.")
        public boolean nothiriumDirectionUp = true;

        @Config.Comment("Nothirium: renderer setup for the extended height.")
        public boolean nothiriumChunkRenderManager = true;

        @Config.Comment("Celeritas: minimum build height.")
        public boolean celeritasWorldRenderer = true;

        @Config.Comment("Celeritas: render sections across the extended height.")
        public boolean vintageRenderSectionManager = true;

        @Config.Comment("Celeritas: section storage access when building meshes.")
        public boolean celeritasWorldSlice = true;

        @Config.Comment("Celeritas: cloned sections of the extended height.")
        public boolean clonedChunkSection = true;

        @Config.Comment("Celeritas: 3D biomes captured with copied sections.")
        public boolean clonedChunkSectionBiomes = true;

        @Config.Comment("Celeritas: block colours from 3D biomes.")
        public boolean worldSliceBiomes = true;

        @Config.Comment("RLTweaker: faster block collisions below y = 0.")
        public boolean rLTweakerHookWorld = true;

        @Config.Comment("FutureMC: keep flower placement random bounds valid below y = -32.")
        public boolean futureMCFlowerWorldGen = true;

        @Config.Comment("RTG: caves start across the extended depth.")
        public boolean mapGenCavesRTG = true;

        @Config.Comment("RTG: ravines start across the extended depth.")
        public boolean mapGenRavineRTG = true;

        @Config.Comment("OTG: its own caves, not vanilla's, and the caves toggle switches them off.")
        public boolean forgeWorld = true;

        @Config.Comment("OTG: deep fill before its caves and ravines.")
        public boolean chunkProviderOTG = true;

        @Config.Comment("OTG: caves start and carve across the extended depth.")
        public boolean cavesGen = true;

        @Config.Comment("OTG: ravines start and carve across the extended depth.")
        public boolean ravinesGen = true;

        @Config.Comment("SpongeForge: primer buffers cover each world's configured height.")
        public boolean chunkBufferPrimer = true;

        @Config.Comment("SpongeForge: generation buffers and block access cover the configured height.")
        public boolean chunkPrimerBuffer = true;

        @Config.Comment("SpongeForge: chunk API bounds cover each world's height.")
        public boolean chunkSpongeApi = true;

        @Config.Comment("SpongeForge: preserve extended-height entities while chunks load.")
        public boolean entitySetDeadGuard = true;

        @Config.Comment("SpongeForge: copy generated blocks into extended chunk sections.")
        public boolean spongeChunkFill = true;

        @Config.Comment("SpongeForge: write blocks to extended-height chunk sections.")
        public boolean spongeChunkSetBlock = true;

        @Config.Comment("SpongeForge: mutable block positions accept the configured height range.")
        public boolean spongeMutableBlockPosHeight = true;

        @Config.Comment("SpongeForge: block positions accept the configured height range.")
        public boolean spongeVec3iHeight = true;

        @Config.Comment("SpongeForge: world position validity checks use the configured height range.")
        public boolean spongeVec3iValidPosition = true;

        @Config.Comment("SpongeForge: world API height bounds reflect the configured range.")
        public boolean spongeWorldApi = true;

        @Config.Comment("SpongeForge: light access covers extended-height blocks.")
        public boolean spongeWorldLightHeight = true;

        @Config.Comment("SpongeForge: WorldServer block writes reach extended-height sections.")
        public boolean spongeWorldServerSetBlock = true;

        @Config.Comment("JourneyMap: invalidate cached block data after block changes.")
        public boolean journeyMapChunkMonitorHandler = true;

        @Config.Comment("JourneyMap: allow low render-delay settings used by extended worlds.")
        public boolean journeyMapCoreProperties = true;

        @Config.Comment("JourneyMap: block access spans the configured height range.")
        public boolean journeyMapJmBlockAccess = true;

        @Config.Comment("JourneyMap: map player data uses the surface over the whole height range.")
        public boolean journeyMapPlayerData = true;

        @Config.Comment("JourneyMap: surface rendering reads precipitation height correctly.")
        public boolean journeyMapSurfaceRenderer = true;

        @Config.Comment("Extra Utilities 2: read potion predicate fields across mapping namespaces.")
        public boolean compatHelper112 = true;

        @Config.Comment("Extra Utilities 2: selection wand accepts the configured height range.")
        public boolean itemSelectionWand = true;

        @Config.Comment("MiniHUD: render-height overlays use the configured world bounds.")
        public boolean minihudRenderHandler = true;

        @Config.Comment("WorldEdit: world bounds use the configured height range.")
        public boolean worldEditForgeWorld = true;

        // 3D biomes

        @Config.Comment("3D biome state of worlds.")
        public boolean worldBiomes = true;

        @Config.Comment("3D biome state resolved and locked when a server world loads.")
        public boolean worldServerBiomes = true;

        @Config.Comment("3D biome state and quart biomes of chunks sent to clients.")
        public boolean netHandlerPlayServerBiomeSync = true;

        @Config.Comment("3D biome state of client worlds.")
        public boolean worldClientBiomes = true;

        @Config.Comment("Quart biome storage of chunks.")
        public boolean chunkBiomes = true;

        @Config.Comment("Quart biomes of new chunks filled from the biome source.")
        public boolean chunkProviderServerBiomes = true;

        @Config.Comment("Vanilla generators decorate with the surface biome instead of the biome at y = 0.")
        public boolean chunkGeneratorDecorationBiome = true;

        @Config.Comment("Vanilla cave and ravine carvers use the surface biome for top and filler blocks.")
        public boolean carverSurfaceBiome = true;

        @Config.Comment("Temples choose their kind from the surface biome.")
        public boolean scatteredFeatureSurfaceBiome = true;

        @Config.Comment("Quart biomes saved and loaded with their chunk; chunks without them are upgraded.")
        public boolean anvilChunkLoaderBiomes = true;

        @Config.Comment("Per-block 3D biome lookup in chunks, used by World#getBiome and the F3 screen.")
        public boolean chunkBiomeLookup = true;

        @Config.Comment("3D biome lookup of unloaded positions from the biome source.")
        public boolean worldBiomeLookup = true;

        @Config.Comment("Per-block 3D biome lookup in chunk caches, used for block colours.")
        public boolean chunkCacheBiomes = true;

        @Config.Comment(
            "Quarts of chunks received on the client filled from their 2D biomes until the server's arrive."
        )
        public boolean chunkClientBiomes = true;

        // Placement

        @Config.Comment("Registered features generate in the steps before and after the population of a chunk.")
        public boolean chunkPopulate = true;

        @Config.Comment(
            {
                "New chunks are marked for their region features (see 'placement/region_features' in the policy).",
                "Off: region features generate in population, within the 2x2 chunks it loads, as with the policy off."}
        )
        public boolean chunkProviderServerRegion = true;

        @Config.Comment(
            "Ore veins that replace stone also replace registered host stones, with the host's variant of the ore."
        )
        public boolean worldGenMinableHostStones = true;

        @Config.Comment(
            {
                "Gravel and other falling blocks that ore features place on solid ground schedule no block tick; those over air or fluid still fall.",
                "Off: every one schedules its tick, which does nothing for those on solid ground."}
        )
        public boolean blockFallingOreTicks = true;
    }

    static {
        ConfigManager.register(CCAPIConfig.class);
    }
}
