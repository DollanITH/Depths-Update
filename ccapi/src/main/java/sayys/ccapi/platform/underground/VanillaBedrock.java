package sayys.ccapi.platform.underground;

import java.util.Random;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.underground.UndergroundSettings.BedrockFloor;
import sayys.ccapi.core.BedrockFilter;
import sayys.ccapi.core.ChunkSeeds;
import sayys.ccapi.core.DeepFill;

/**
 * The bedrock floor and ceiling Caves & Cliffs API places at vanilla height, in place of those of vanilla's
 * Overworld and Nether generators, which {@link BedrockFilter} drops while they generate. Patterns come from a random
 * of their own, so the generators' randoms keep their sequences.
 */
public final class VanillaBedrock {
    private static final long CEILING_SALT = 0x5DEECE66DL;

    private VanillaBedrock() {}

    /**
     * Places a floor from {@code y = 0} up.
     *
     * @param primer the chunk's primer
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param floor the floor
     */
    public static void placeFloor(ChunkPrimer primer, World world, int chunkX, int chunkZ, BedrockFloor floor) {
        Random pattern = pattern(world, chunkX, chunkZ, 0L);
        IBlockState bedrock = Blocks.BEDROCK.getDefaultState();
        long filter = BedrockFilter.suspend();

        try {
            for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                    for (int y = 0; y < SectionPos.SECTION_SIZE; y++) {
                        if (DeepFill.floorAt(y, 0, pattern, floor, pattern, bedrock, null) != null) {
                            primer.setBlockState(x, y, z, bedrock);
                        }
                    }
                }
            }
        } finally {
            BedrockFilter.resume(filter);
        }
    }

    /**
     * Places a ceiling from {@code topY} down.
     *
     * @param primer the chunk's primer
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param ceiling the ceiling
     * @param topY the highest Y of the ceiling
     */
    public static void placeCeiling(
        ChunkPrimer primer,
        World world,
        int chunkX,
        int chunkZ,
        BedrockFloor ceiling,
        int topY
    ) {
        Random pattern = pattern(world, chunkX, chunkZ, CEILING_SALT);
        IBlockState bedrock = Blocks.BEDROCK.getDefaultState();
        long filter = BedrockFilter.suspend();

        try {
            for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                    for (int y = topY; y > topY - SectionPos.SECTION_SIZE; y--) {
                        if (DeepFill.ceilingAt(y, topY, ceiling, pattern)) {
                            primer.setBlockState(x, y, z, bedrock);
                        }
                    }
                }
            }
        } finally {
            BedrockFilter.resume(filter);
        }
    }

    private static Random pattern(World world, int chunkX, int chunkZ, long salt) {
        return new Random(world.getSeed() ^ ChunkSeeds.mix(chunkX, chunkZ) ^ salt);
    }
}
