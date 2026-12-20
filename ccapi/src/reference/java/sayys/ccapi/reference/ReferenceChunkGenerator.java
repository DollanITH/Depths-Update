package sayys.ccapi.reference;

import java.util.List;
import java.util.Random;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.MapGenCaves;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.generation.GenerationSteps;
import sayys.ccapi.api.generation.PrimerContext;
import sayys.ccapi.api.height.HeightInfo;
import sayys.ccapi.api.height.SectionPos;

/**
 * Generates a reference world over its whole height, in the order the generator guide recommends: terrain from the
 * bottom of the world, the bedrock floor, surface blocks, the underground of the installed mods, then 1.12.2's caves.
 */
public class ReferenceChunkGenerator implements IChunkGenerator {
    private static final IBlockState STONE = Blocks.STONE.getDefaultState();
    private static final IBlockState WATER = Blocks.WATER.getDefaultState();
    private static final IBlockState GRASS = Blocks.GRASS.getDefaultState();
    private static final IBlockState DIRT = Blocks.DIRT.getDefaultState();
    private static final IBlockState SAND = Blocks.SAND.getDefaultState();
    private static final long CHUNK_SEED_X = 341873128712L;
    private static final long CHUNK_SEED_Z = 132897987541L;
    private static final int SURFACE_DEPTH = 3;
    private static final int SIZE = SectionPos.SECTION_SIZE;

    private final World world;
    private final Random rand;
    private final MapGenBase caves = TerrainGen.getModdedMapGen(new MapGenCaves(), InitMapGenEvent.EventType.CAVE);
    private Biome @Nullable [] biomes;

    public ReferenceChunkGenerator(World world) {
        this.world = world;
        this.rand = new Random(world.getSeed());
    }

    @Override
    public Chunk generateChunk(int chunkX, int chunkZ) {
        this.rand.setSeed(chunkX * CHUNK_SEED_X + chunkZ * CHUNK_SEED_Z);

        HeightInfo height = CCAPI.getHeightInfo(this.world);
        ChunkPrimer primer = new ChunkPrimer();
        this.biomes = this.world.getBiomeProvider().getBiomes(this.biomes, chunkX * SIZE, chunkZ * SIZE, SIZE, SIZE);
        PrimerContext context = new PrimerContext(this.world, chunkX, chunkZ, height, this.biomes);
        ReferenceTerrain terrain = ReferenceTerrain.of(this.world);
        int seaLevel = CCAPI.getUnderground(this.world).seaLevel();

        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int top = terrain.heightAt(chunkX * SIZE + x, chunkZ * SIZE + z);

                // The terrain starts at the bottom of the world, not at y = 0: the profile says it fills the depths.
                for (int y = height.minY(); y <= top; y++) {
                    primer.setBlockState(x, y, z, STONE);
                }

                for (int y = top + 1; y < seaLevel; y++) {
                    primer.setBlockState(x, y, z, WATER);
                }
            }
        }

        GenerationSteps.placeFloor(context, primer);

        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int top = terrain.heightAt(chunkX * SIZE + x, chunkZ * SIZE + z);
                boolean dry = top >= seaLevel - 1;

                for (int y = Math.max(top - SURFACE_DEPTH, height.minY()); y <= top; y++) {
                    primer.setBlockState(x, y, z, !dry ? SAND : y == top ? GRASS : DIRT);
                }
            }
        }

        GenerationSteps.underground(context, primer);
        this.caves.generate(this.world, chunkX, chunkZ, primer);

        Chunk chunk = new Chunk(this.world, primer, chunkX, chunkZ);
        byte[] biomeArray = chunk.getBiomeArray();

        for (int i = 0; i < biomeArray.length; i++) {
            biomeArray[i] = (byte) Biome.getIdForBiome(this.biomes[i]);
        }

        chunk.generateSkylightMap();

        return chunk;
    }

    @Override
    public void populate(int chunkX, int chunkZ) {
        BlockPos origin = new BlockPos(chunkX * SIZE, 0, chunkZ * SIZE);
        Biome biome = this.world.getBiome(origin.add(SIZE, 0, SIZE));

        this.rand.setSeed(this.world.getSeed() ^ chunkX * CHUNK_SEED_X ^ chunkZ * CHUNK_SEED_Z);
        biome.decorate(this.world, this.rand, origin);
    }

    @Override
    public boolean generateStructures(Chunk chunk, int chunkX, int chunkZ) {
        return false;
    }

    @Override
    public List<Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, BlockPos pos) {
        return this.world.getBiome(pos).getSpawnableList(type);
    }

    @Override
    public @Nullable BlockPos getNearestStructurePos(
        World world,
        String structureName,
        BlockPos position,
        boolean findUnexplored
    ) {
        return null;
    }

    @Override
    public void recreateStructures(Chunk chunk, int chunkX, int chunkZ) {}

    @Override
    public boolean isInsideStructure(World world, String structureName, BlockPos pos) {
        return false;
    }
}
