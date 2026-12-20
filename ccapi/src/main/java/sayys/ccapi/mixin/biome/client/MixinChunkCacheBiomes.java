package sayys.ccapi.mixin.biome.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.biome.BiomeLookup;
import sayys.ccapi.platform.biome.ChunkBiomes;

/**
 * Looks up 3D biomes per block in chunk caches, which vanilla rendering uses for grass, foliage and water
 * colours, reading neighbours from the cache's own chunks. Client only, like {@code ChunkCache#getBiome}.
 */
@Mixin(ChunkCache.class)
public abstract class MixinChunkCacheBiomes {
    @Shadow
    protected int chunkX;

    @Shadow
    protected int chunkZ;

    @Shadow
    protected Chunk[][] chunkArray;

    /**
     * The 3D biome of each block asked for. Colour blending asks for every block about nine times, once from each of
     * its neighbours. A render chunk builds a cache per rebuild, but the worker of a cancelled rebuild goes on reading
     * the new one, so the map is synchronized.
     */
    @Unique
    private @Nullable Long2ObjectMap<Biome> ccapi$blockBiomes;

    @WrapMethod(method = "getBiome")
    private Biome ccapi$lookUp3dBiome(BlockPos pos, Operation<Biome> original) {
        Chunk chunk = this.ccapi$cached(
            SectionPos.blockToSectionCoord(pos.getX()),
            SectionPos.blockToSectionCoord(pos.getZ())
        );

        if (chunk == null || ChunkBiomes.sections(chunk) == null) {
            return original.call(pos);
        }

        Long2ObjectMap<Biome> blockBiomes = this.ccapi$blockBiomes;

        if (blockBiomes == null) {
            blockBiomes = Long2ObjectMaps.synchronize(new Long2ObjectOpenHashMap<>());
            this.ccapi$blockBiomes = blockBiomes;
        }

        long key = pos.toLong();
        Biome biome = blockBiomes.get(key);

        if (biome == null) {
            biome = BiomeLookup.getBiome(chunk, pos, this::ccapi$cached);
            blockBiomes.put(key, biome);
        }

        return biome;
    }

    @Unique
    private @Nullable Chunk ccapi$cached(int chunkX, int chunkZ) {
        int i = chunkX - this.chunkX;
        int j = chunkZ - this.chunkZ;

        if (i < 0 || i >= this.chunkArray.length || j < 0 || j >= this.chunkArray[i].length) {
            return null;
        }

        return this.chunkArray[i][j];
    }
}
