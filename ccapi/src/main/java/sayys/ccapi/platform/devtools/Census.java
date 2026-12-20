package sayys.ccapi.platform.devtools;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.HeightInfo;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.ChunkColumns;

/**
 * A census of a dimension, the Overworld unless another is named: every block of a square of chunks, one character per block, so that two builds can be
 * compared block for block. The square is generated with a ring of chunks around it, so that its chunks populate.
 *
 * <p>The file {@code census/<label>.txt} in the server folder starts with {@code #} lines (generator, height, area),
 * then one line per chunk and Y: {@code <chunk x> <chunk z> <y> <256 characters>}, Z major and X minor. The characters
 * group blocks by kind: {@code a} air, {@code w} water source, {@code W} flowing water, {@code l} lava source,
 * {@code L} flowing lava, {@code s} stone, {@code g} granite, diorite or andesite, {@code d} deepslate, {@code b}
 * bedrock, {@code r} ores, {@code o} anything else.</p>
 */
final class Census {
    static final int DEFAULT_CENTER = 0;
    static final int DEFAULT_RADIUS = 4;
    static final int MAX_RADIUS = 16;

    private Census() {}

    static int write(MinecraftServer server, String label, int dimension, int centerX, int centerZ, int radius)
        throws IOException {
        World world = server.getWorld(dimension);
        HeightInfo height = CCAPI.getHeightInfo(world);
        File file = server.getFile("census/" + label + ".txt");
        File parent = file.getParentFile();

        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Cannot create " + parent);
        }

        for (int chunkX = centerX - radius - 1; chunkX <= centerX + radius + 1; chunkX++) {
            for (int chunkZ = centerZ - radius - 1; chunkZ <= centerZ + radius + 1; chunkZ++) {
                world.getChunk(chunkX, chunkZ);
            }
        }

        int rows = 0;

        try (PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8)) {
            out.println(
                "# generator " + ((ChunkProviderServer) world.getChunkProvider()).chunkGenerator.getClass().getName()
            );
            out.println("# height " + height.minY() + " " + height.maxY());
            out.println("# area " + centerX + " " + centerZ + " " + radius);

            for (int chunkX = centerX - radius; chunkX <= centerX + radius; chunkX++) {
                for (int chunkZ = centerZ - radius; chunkZ <= centerZ + radius; chunkZ++) {
                    Chunk chunk = world.getChunk(chunkX, chunkZ);

                    for (int y = height.minY(); y <= height.maxY(); y++) {
                        StringBuilder row = new StringBuilder(ChunkColumns.COUNT);

                        for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                            for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                                row.append(
                                    kind(chunk.getBlockState(new BlockPos((chunkX << 4) + x, y, (chunkZ << 4) + z)))
                                );
                            }
                        }

                        out.println(chunkX + " " + chunkZ + " " + y + " " + row);
                        rows++;
                    }
                }
            }
        }

        return rows;
    }

    private static char kind(IBlockState state) {
        Block block = state.getBlock();

        if (block == Blocks.AIR) {
            return 'a';
        } else if (block == Blocks.WATER) {
            return state.getValue(BlockLiquid.LEVEL) == 0 ? 'w' : 'W';
        } else if (block == Blocks.FLOWING_WATER) {
            return 'W';
        } else if (block == Blocks.LAVA) {
            return state.getValue(BlockLiquid.LEVEL) == 0 ? 'l' : 'L';
        } else if (block == Blocks.FLOWING_LAVA) {
            return 'L';
        } else if (block == Blocks.STONE) {
            return block.getMetaFromState(state) == 0 ? 's' : 'g';
        } else if (block == Blocks.BEDROCK) {
            return 'b';
        }

        String name = String.valueOf(block.getRegistryName());

        if (name.endsWith(":deepslate")) {
            return 'd';
        }

        return name.contains("ore") ? 'r' : 'o';
    }
}
