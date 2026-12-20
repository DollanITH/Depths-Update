package sayys.ccapi.platform.world;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;

/**
 * A ChunkPrimer subclass that delegates getBlockState/setBlockState to an existing Chunk's storage arrays.
 */
public class ChunkPrimerAdapter extends ChunkPrimer {
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();

    private final Chunk chunk;
    private final HeightContext height;

    public ChunkPrimerAdapter(Chunk chunk, HeightContext height) {
        this.chunk = chunk;
        this.height = height;
    }

    @Override
    public IBlockState getBlockState(int x, int y, int z) {
        int storageIdx = height.toStorageIndex(y);
        ExtendedBlockStorage[] arrays = chunk.getBlockStorageArray();

        if (storageIdx < 0 || storageIdx >= arrays.length) {
            return AIR;
        }

        ExtendedBlockStorage section = arrays[storageIdx];

        if (section == Chunk.NULL_BLOCK_STORAGE) {
            return AIR;
        }

        return section.get(x, SectionPos.sectionRelative(y), z);
    }

    @Override
    public void setBlockState(int x, int y, int z, IBlockState state) {
        int storageIdx = height.toStorageIndex(y);
        ExtendedBlockStorage[] arrays = chunk.getBlockStorageArray();

        if (storageIdx < 0 || storageIdx >= arrays.length) {
            return;
        }

        ExtendedBlockStorage section = arrays[storageIdx];

        if (section == Chunk.NULL_BLOCK_STORAGE) {
            if (state.getBlock() == Blocks.AIR) {
                return;
            }

            section = new ExtendedBlockStorage(
                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(y)),
                chunk.getWorld().provider.hasSkyLight()
            );
            arrays[storageIdx] = section;
        }

        section.set(x, SectionPos.sectionRelative(y), z, state);
    }
}
