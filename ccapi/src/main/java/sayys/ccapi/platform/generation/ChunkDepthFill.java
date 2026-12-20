package sayys.ccapi.platform.generation;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkProviderServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.DepthFill;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.api.util.BlockStates;
import sayys.ccapi.core.DeepFillColumns;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.config.CCAPIConfig;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.mixin.EngineModule;
import sayys.ccapi.platform.underground.UndergroundManager;
import sayys.ccapi.platform.world.ChunkPrimerAdapter;

/**
 * The depth fill of chunks of generators other than the vanilla Overworld generator, which only fill {@code 0..255}.
 * Whether a chunk is filled is decided by {@link ChunkSteps}; this class does the filling.
 *
 * <p>A chunk is filled as soon as its generator runs a map generator on its buffer (caves, ravines, structures), so
 * that 1.12.2's carvers cut the filled rock as they do in vanilla's world type, and its tunnels continue below
 * {@code y = 0}. Chunks whose generator never runs one are filled after generation.</p>
 */
public final class ChunkDepthFill {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final IBlockState BEDROCK = Blocks.BEDROCK.getDefaultState();
    private static final IBlockState STONE = Blocks.STONE.getDefaultState();
    private static final UndergroundSettings.BedrockFloor NO_FLOOR = new UndergroundSettings.BedrockFloor(0, false);

    private static volatile @Nullable ResolvedFiller resolved;

    private ChunkDepthFill() {}

    /**
     * Fills the buffer of a chunk before a map generator runs on it, once per buffer.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param primer the buffer, or {@code null} where a structure generator runs without one
     */
    public static void beforeMapGen(World world, int chunkX, int chunkZ, @Nullable ChunkPrimer primer) {
        // Processors read finished chunks through an adapter; those were filled already.
        if (primer == null
            || world.isRemote
            || !(primer instanceof GenerationMarks)
            || GenerationMarks.has(primer, GenerationMarks.DEPTH_FILL)
            || primer instanceof ChunkPrimerAdapter
            || !CCAPIConfig.MIXINS.mapGenBase
            || !EngineModule.GENERATION.isEnabled()
            || !(world.getChunkProvider() instanceof ChunkProviderServer provider)) {
            return;
        }

        ChunkFacts facts = ChunkFacts.forFill(world, provider.chunkGenerator);

        if (ChunkSteps.beforeMapGenerators(facts, GenerationMarks.of(primer))) {
            fill(world, chunkX, chunkZ, primer, facts);
        }
    }

    /**
     * Fills a chunk below {@code y = 0} with the policy's fill, and with the policy's floor unless the generator
     * places its own or the floor was placed already.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param blocks the chunk's buffer, or an adapter of the finished chunk
     * @param facts the facts of the world and its generator, which say that the fill applies
     */
    public static void fill(World world, int chunkX, int chunkZ, ChunkPrimer blocks, ChunkFacts facts) {
        HeightContext height = HeightManager.get(world);
        boolean withFloor = ChunkSteps.floorWithFill(facts, GenerationMarks.of(blocks));
        UndergroundSettings.BedrockFloor floor = withFloor ? UndergroundManager.get(world).bedrockFloor() : NO_FLOOR;

        DeepFillColumns.fill(
            new PrimerBlocks(blocks),
            chunkX,
            chunkZ,
            height.minY(),
            height.topY(),
            floor,
            !withFloor,
            BEDROCK,
            filler(world, HeightManager.depthFill(world)),
            STONE
        );
        GenerationMarks.add(
            blocks,
            withFloor ? GenerationMarks.DEPTH_FILL | GenerationMarks.FLOOR : GenerationMarks.DEPTH_FILL
        );
    }

    /**
     * Fills a generator's buffer below {@code y = 0} on the generator's request: the policy's fill without a floor,
     * keeping what the generator placed. Nothing where the world does not reach below {@code y = 0}, the policy's
     * fill is {@link DepthFill#NONE}, or the buffer was filled already.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param primer the buffer
     */
    public static void fillDepth(World world, int chunkX, int chunkZ, ChunkPrimer primer) {
        if (!isDeep(world) || GenerationMarks.has(primer, GenerationMarks.DEPTH_FILL)) {
            return;
        }

        DepthFill fill = HeightManager.depthFill(world);

        if (fill.mode() == DepthFill.Mode.EXTEND) {
            HeightContext height = HeightManager.get(world);

            DeepFillColumns.fill(
                new PrimerBlocks(primer),
                chunkX,
                chunkZ,
                height.minY(),
                height.topY(),
                NO_FLOOR,
                true,
                BEDROCK,
                filler(world, fill),
                STONE
            );
            GenerationMarks.add(primer, GenerationMarks.DEPTH_FILL);
        }
    }

    /**
     * Places the policy's bedrock floor at the bottom of a generator's buffer, in every column with a block there.
     * Nothing where the world does not reach below {@code y = 0} or the floor was placed already.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param primer the buffer
     */
    public static void placeFloor(World world, int chunkX, int chunkZ, ChunkPrimer primer) {
        if (!isDeep(world) || GenerationMarks.has(primer, GenerationMarks.FLOOR)) {
            return;
        }

        DeepFillColumns.placeFloor(
            new PrimerBlocks(primer),
            chunkX,
            chunkZ,
            HeightManager.get(world).minY(),
            UndergroundManager.get(world).bedrockFloor(),
            BEDROCK
        );
        GenerationMarks.add(primer, GenerationMarks.FLOOR);
    }

    /**
     * Tests whether a world's chunks get the generation steps at all: a server world, with the {@code generation}
     * module enabled.
     *
     * @param world the world
     * @return {@code true} if they do
     */
    public static boolean generatesUnderground(World world) {
        return !world.isRemote && EngineModule.GENERATION.isEnabled();
    }

    /**
     * Tests whether a world is extended below {@code y = 0} and generates its underground.
     *
     * @param world the world
     * @return {@code true} if it is
     */
    public static boolean isDeep(World world) {
        return generatesUnderground(world) && ChunkFacts.isDeep(world);
    }

    /**
     * Resolves the configured filler block once per fill setting. Unknown blocks are reported once and fall back to
     * each column's base block.
     */
    private static @Nullable IBlockState filler(World world, DepthFill fill) {
        ResolvedFiller current = resolved;

        if (current == null || current.fill() != fill) {
            IBlockState state = fill.filler() != null ? BlockStates.parse(fill.filler()) : null;

            if (fill.filler() != null && state == null) {
                LOGGER.error(
                    "Unknown depth fill block '{}' in dimension {}, using each column's base block",
                    fill.filler().name(),
                    world.provider.getDimension()
                );
            }

            current = new ResolvedFiller(fill, state);
            resolved = current;
        }

        return current.state();
    }

    private record ResolvedFiller(DepthFill fill, @Nullable IBlockState state) {}

    private record PrimerBlocks(ChunkPrimer primer) implements DeepFillColumns.Blocks<IBlockState> {
        @Override
        public IBlockState get(int x, int y, int z) {
            return this.primer.getBlockState(x, y, z);
        }

        @Override
        public void set(int x, int y, int z, IBlockState block) {
            this.primer.setBlockState(x, y, z, block);
        }

        @Override
        public boolean isAir(IBlockState block) {
            return block.getMaterial() == Material.AIR;
        }

        @Override
        public boolean isBedrock(IBlockState block) {
            return block.getBlock() == Blocks.BEDROCK;
        }

        @Override
        public boolean isSolid(IBlockState block) {
            return block.getMaterial().isSolid();
        }
    }
}
