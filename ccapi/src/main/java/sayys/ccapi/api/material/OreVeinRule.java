package sayys.ccapi.api.material;

import java.util.Objects;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.density.DensityFunction;
import sayys.ccapi.api.density.DensitySampler;
import sayys.ccapi.api.noise.PositionalRandomFactory;
import sayys.ccapi.api.noise.RandomSource;

/**
 * A large ore vein, as modern vanilla's {@code OreVeinRule}: where its density is positive, blocks become ore,
 * sometimes raw ore blocks, and filler.
 *
 * <p>The density functions are the mod's own, like modern vanilla's vein functions in {@code NoiseRouterData}.</p>
 *
 * @param ore the ore block
 * @param rawOre the raw ore block
 * @param filler the block between the ore
 * @param rawOreChance the share of ore that is a raw ore block; modern vanilla 0.02
 * @param density the chance of a block to be part of the vein, at most 1; none where 0 or below
 * @param richness the chance of a vein block to be ore
 * @param fillerGap ore only where this is below 0
 */
public record OreVeinRule(
    IBlockState ore,
    IBlockState rawOre,
    IBlockState filler,
    float rawOreChance,
    DensityFunction density,
    DensityFunction richness,
    DensityFunction fillerGap
) implements MaterialRule {
    private static final ResourceLocation RANDOM = new ResourceLocation("minecraft", "ore");

    public OreVeinRule {
        Objects.requireNonNull(ore, "ore");
        Objects.requireNonNull(rawOre, "rawOre");
        Objects.requireNonNull(filler, "filler");
        Objects.requireNonNull(density, "density");
        Objects.requireNonNull(richness, "richness");
        Objects.requireNonNull(fillerGap, "fillerGap");

        if (rawOreChance < 0.0F || rawOreChance > 1.0F) {
            throw new IllegalArgumentException("rawOreChance must be from 0 to 1: " + rawOreChance);
        }
    }

    @Override
    public Evaluator compile(MaterialSetup setup) {
        DensitySampler densitySampler = this.density.compile(setup.density());
        DensitySampler richnessSampler = this.richness.compile(setup.density());
        DensitySampler gapSampler = this.fillerGap.compile(setup.density());
        PositionalRandomFactory randomFactory = setup.random(RANDOM);

        return (context, x, y, z) -> {
            float veinDensity = densitySampler.sample(context.sampler(), x, y, z);

            if (veinDensity <= 0.0F) {
                return null;
            }

            RandomSource random = randomFactory.at(x, y, z);

            if (random.nextFloat() > veinDensity) {
                return null;
            }

            float veinRichness = richnessSampler.sample(context.sampler(), x, y, z);

            if (random.nextFloat() < veinRichness && gapSampler.sample(context.sampler(), x, y, z) < 0.0F) {
                return random.nextFloat() < this.rawOreChance ? this.rawOre : this.ore;
            }

            return this.filler;
        };
    }
}
