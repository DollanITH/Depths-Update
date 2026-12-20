package sayys.ccapi.platform.underground;

import java.util.Optional;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.MapGenCaves;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.MapGenStronghold;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.underground.VanillaFeature;
import sayys.ccapi.platform.generation.ChunkDepthFill;
import sayys.ccapi.platform.mixin.EngineModule;

/**
 * Switches vanilla underground features off per dimension through the Forge events fired before each
 * of them. Part of the generation module: with the module off, nothing is wrapped or denied.
 */
public final class FeatureToggles {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private FeatureToggles() {}

    /** Registers the listeners on the terrain and ore generation event buses. */
    public static void register() {
        MinecraftForge.TERRAIN_GEN_BUS.register(TerrainListener.class);
        MinecraftForge.ORE_GEN_BUS.register(OreListener.class);
    }

    /**
     * Returns the feature a map generator implements.
     *
     * @param type the generator type
     * @return the feature, if it can be switched off
     */
    public static Optional<VanillaFeature> of(InitMapGenEvent.EventType type) {
        return Optional.ofNullable(switch (type) {
            case CAVE -> VanillaFeature.CAVES;
            case RAVINE -> VanillaFeature.RAVINES;
            case MINESHAFT -> VanillaFeature.MINESHAFTS;
            case STRONGHOLD -> VanillaFeature.STRONGHOLDS;
            case NETHER_CAVE -> VanillaFeature.NETHER_CAVES;
            default -> null;
        });
    }

    /**
     * Returns the feature a populate step places.
     *
     * @param type the step
     * @return the feature, if it can be switched off
     */
    public static Optional<VanillaFeature> of(PopulateChunkEvent.Populate.EventType type) {
        return Optional.ofNullable(switch (type) {
            case LAKE -> VanillaFeature.LAKES;
            case LAVA -> VanillaFeature.LAVA_LAKES;
            case DUNGEON -> VanillaFeature.DUNGEONS;
            default -> null;
        });
    }

    /**
     * Returns the feature a biome decoration step places.
     *
     * @param type the step
     * @return the feature, if it can be switched off
     */
    public static Optional<VanillaFeature> of(DecorateBiomeEvent.Decorate.EventType type) {
        return Optional.ofNullable(switch (type) {
            case FOSSIL -> VanillaFeature.FOSSILS;
            case LAKE_WATER -> VanillaFeature.SPRINGS;
            case LAKE_LAVA -> VanillaFeature.LAVA_SPRINGS;
            default -> null;
        });
    }

    /**
     * Returns the feature an ore generation step places.
     *
     * @param type the step
     * @return the feature, if it can be switched off
     */
    public static Optional<VanillaFeature> of(OreGenEvent.GenerateMinable.EventType type) {
        return Optional.ofNullable(switch (type) {
            case COAL -> VanillaFeature.COAL_ORE;
            case IRON -> VanillaFeature.IRON_ORE;
            case GOLD -> VanillaFeature.GOLD_ORE;
            case REDSTONE -> VanillaFeature.REDSTONE_ORE;
            case DIAMOND -> VanillaFeature.DIAMOND_ORE;
            case LAPIS -> VanillaFeature.LAPIS_ORE;
            case EMERALD -> VanillaFeature.EMERALD_ORE;
            case QUARTZ -> VanillaFeature.QUARTZ_ORE;
            case DIRT -> VanillaFeature.DIRT;
            case GRAVEL -> VanillaFeature.GRAVEL;
            case GRANITE -> VanillaFeature.GRANITE;
            case DIORITE -> VanillaFeature.DIORITE;
            case ANDESITE -> VanillaFeature.ANDESITE;
            case SILVERFISH -> VanillaFeature.SILVERFISH;
            default -> null;
        });
    }

    /**
     * Tests whether a map generator is vanilla's cave generator itself, wrapped for the caves toggle, as Forge's event
     * hands it to other mods' generators.
     *
     * @param generator the generator
     * @return {@code true} for wrapped vanilla caves
     */
    public static boolean isWrappedVanillaCaves(@Nullable MapGenBase generator) {
        return generator instanceof ToggledMapGen toggled && toggled.delegate.getClass() == MapGenCaves.class;
    }

    private static boolean isDisabled(World world, Optional<VanillaFeature> feature) {
        return feature.isPresent()
            && EngineModule.GENERATION.isEnabled()
            && !UndergroundManager.get(world).isEnabled(feature.get());
    }

    /** Listeners of the terrain generation bus. */
    public static final class TerrainListener {
        private TerrainListener() {}

        /**
         * Wraps the map generators of switchable features, which run per world while the event carries
         * none. Runs last, so it wraps whatever generator other mods put in place.
         *
         * @param event the event
         */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onInitMapGen(InitMapGenEvent event) {
            Optional<VanillaFeature> feature = of(event.getType());

            if (feature.isEmpty() || !EngineModule.GENERATION.isEnabled()) {
                return;
            }

            MapGenBase generator = event.getNewGen();

            switch (feature.get()) {
                case MINESHAFTS -> {
                    if (generator.getClass() == MapGenMineshaft.class) {
                        event.setNewGen(new ToggledMineshaft());
                    } else {
                        LOGGER.warn(
                            "Mineshafts come from {}, so the mineshafts toggle does not apply",
                            generator.getClass().getName()
                        );
                    }
                }
                case STRONGHOLDS -> {
                    if (generator.getClass() == MapGenStronghold.class) {
                        event.setNewGen(new ToggledStronghold());
                    } else {
                        LOGGER.warn(
                            "Strongholds come from {}, so the strongholds toggle does not apply",
                            generator.getClass().getName()
                        );
                    }
                }
                default -> event.setNewGen(new ToggledMapGen(generator, feature.get()));
            }
        }

        /**
         * Denies populate steps of features switched off.
         *
         * @param event the event
         */
        @SubscribeEvent
        public static void onPopulate(PopulateChunkEvent.Populate event) {
            if (isDisabled(event.getWorld(), of(event.getType()))) {
                event.setResult(Event.Result.DENY);
            }
        }

        /**
         * Denies biome decoration steps of features switched off.
         *
         * @param event the event
         */
        @SubscribeEvent
        public static void onDecorate(DecorateBiomeEvent.Decorate event) {
            if (isDisabled(event.getWorld(), of(event.getType()))) {
                event.setResult(Event.Result.DENY);
            }
        }
    }

    /** Listeners of the ore generation bus. */
    public static final class OreListener {
        private OreListener() {}

        /**
         * Denies ore and stone blob generation of features switched off.
         *
         * @param event the event
         */
        @SubscribeEvent
        public static void onGenerateMinable(OreGenEvent.GenerateMinable event) {
            if (isDisabled(event.getWorld(), of(event.getType()))) {
                event.setResult(Event.Result.DENY);
            }
        }
    }

    /** A carver that runs only where its feature is switched on. */
    static final class ToggledMapGen extends MapGenBase {
        private final MapGenBase delegate;
        private final VanillaFeature feature;

        ToggledMapGen(MapGenBase delegate, VanillaFeature feature) {
            this.delegate = delegate;
            this.feature = feature;
        }

        @Override
        public void generate(World world, int x, int z, ChunkPrimer primer) {
            // The wrapped generator may replace generate, so the fill is not left to MapGenBase.
            ChunkDepthFill.beforeMapGen(world, x, z, primer);

            if (UndergroundManager.get(world).isEnabled(this.feature)) {
                this.delegate.generate(world, x, z, primer);
            }
        }
    }

    /** Vanilla mineshafts that do not start where they are switched off. */
    static final class ToggledMineshaft extends MapGenMineshaft {
        @Override
        protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
            return UndergroundManager.get(this.world).isEnabled(VanillaFeature.MINESHAFTS)
                && super.canSpawnStructureAtCoords(chunkX, chunkZ);
        }
    }

    /** Vanilla strongholds that neither start nor are found where they are switched off. */
    static final class ToggledStronghold extends MapGenStronghold {
        @Override
        protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
            return UndergroundManager.get(this.world).isEnabled(VanillaFeature.STRONGHOLDS)
                && super.canSpawnStructureAtCoords(chunkX, chunkZ);
        }

        @Override
        public @Nullable BlockPos getNearestStructurePos(World world, BlockPos pos, boolean findUnexplored) {
            return UndergroundManager.get(world).isEnabled(VanillaFeature.STRONGHOLDS)
                ? super.getNearestStructurePos(world, pos, findUnexplored)
                : null;
        }
    }
}
