package sayys.ccapi.api.material;

import java.util.Objects;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.Biome;

import sayys.ccapi.api.density.SamplerContext;

/**
 * What material rules read while a chunk is generated: its density sampling and the biome at a block.
 *
 * <p>Mirrors the chunk side of modern vanilla {@code net.minecraft.world.level.levelgen.material.MaterialRuleContext}.</p>
 */
public final class MaterialContext {
    private final SamplerContext sampler;
    private final BiomeGetter biomes;
    private IBlockState block = Blocks.STONE.getDefaultState();

    /** The biome at a block. */
    @FunctionalInterface
    public interface BiomeGetter {
        /**
         * Returns the biome at a block.
         *
         * @param x the block X coordinate
         * @param y the block Y coordinate
         * @param z the block Z coordinate
         */
        Biome get(int x, int y, int z);
    }

    /**
     * Creates the context of a chunk.
     *
     * @param sampler the sampling of the chunk's density functions
     * @param biomes the biome at a block: the 3D biome in dimensions that have them
     */
    public MaterialContext(SamplerContext sampler, BiomeGetter biomes) {
        this.sampler = Objects.requireNonNull(sampler, "sampler");
        this.biomes = Objects.requireNonNull(biomes, "biomes");
    }

    /** Returns the block being decided, as it is before the rules. */
    public IBlockState block() {
        return this.block;
    }

    /** Sets the block being decided. Only code that applies rules itself, such as a test, has to call it. */
    public void setBlock(IBlockState block) {
        this.block = Objects.requireNonNull(block, "block");
    }

    /** Returns the sampling of the chunk's density functions. */
    public SamplerContext sampler() {
        return this.sampler;
    }

    /**
     * Returns the biome at a block.
     *
     * @param x the block X coordinate
     * @param y the block Y coordinate
     * @param z the block Z coordinate
     */
    public Biome biome(int x, int y, int z) {
        return this.biomes.get(x, y, z);
    }
}
