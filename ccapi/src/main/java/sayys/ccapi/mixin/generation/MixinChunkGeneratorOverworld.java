package sayys.ccapi.mixin.generation;

import java.util.Random;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.ChunkGeneratorSettings;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.NoiseGeneratorOctaves;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.api.generation.PrimerContext;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.core.ChunkSeeds;
import sayys.ccapi.core.DeepFill;
import sayys.ccapi.platform.density.OverworldTerrainAccess;
import sayys.ccapi.platform.generation.ChunkFacts;
import sayys.ccapi.platform.generation.ChunkSteps;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.registry.Registries;
import sayys.ccapi.platform.underground.UndergroundManager;
import sayys.ccapi.platform.underground.VanillaBedrock;

/**
 * The depths of vanilla's Overworld generator in extended worlds: below {@code y = 0} the terrain is filled with stone
 * down to the world's floor, whose bedrock follows the policy, and the primer processors of extended dimensions run
 * before the carvers. At vanilla height the policy's floor replaces vanilla's bedrock when it asks for another one,
 * and the processors registered for every height run. Also exposes the terrain settings and noises for
 * {@code OverworldTerrainAccess}.
 */
@Mixin(ChunkGeneratorOverworld.class)
public abstract class MixinChunkGeneratorOverworld implements OverworldTerrainAccess {
    @Shadow
    private ChunkGeneratorSettings settings;

    @Shadow
    private NoiseGeneratorOctaves mainPerlinNoise;

    @Shadow
    private NoiseGeneratorOctaves minLimitPerlinNoise;

    @Shadow
    private NoiseGeneratorOctaves maxLimitPerlinNoise;

    @Shadow
    private World world;

    @Shadow
    @Final
    private Random rand;

    @Inject(method = "setBlocksInChunk", at = @At("RETURN"))
    private void ccapi$fillDeepUnderground(int x, int z, ChunkPrimer primer, CallbackInfo ci) {
        if (!ChunkSteps.inVanillaOverworld(ChunkFacts.forFill(this.world, (IChunkGenerator) (Object) this))
            .fillDepths()) {
            return;
        }

        int minY = HeightManager.get(this.world).minY();
        IBlockState stone = Blocks.STONE.getDefaultState();
        IBlockState bedrock = Blocks.BEDROCK.getDefaultState();
        UndergroundSettings.BedrockFloor floor = UndergroundManager.get(this.world).bedrockFloor();
        // The generator's random keeps its sequence; other floors take their pattern from one of their own.
        Random pattern = floor.equals(UndergroundSettings.BedrockFloor.VANILLA)
            ? this.rand
            : new Random(this.world.getSeed() ^ ChunkSeeds.mix(x, z));

        for (int bx = 0; bx < SectionPos.SECTION_SIZE; bx++) {
            for (int bz = 0; bz < SectionPos.SECTION_SIZE; bz++) {
                for (int by = minY; by < 0; by++) {
                    primer.setBlockState(
                        bx,
                        by,
                        bz,
                        DeepFill.floorAt(by, minY, this.rand, floor, pattern, bedrock, stone)
                    );
                }
            }
        }
    }

    @Inject(method = "replaceBiomeBlocks", at = @At("RETURN"))
    private void ccapi$processPrimer(int x, int z, ChunkPrimer primer, Biome[] biomesIn, CallbackInfo ci) {
        // Subclasses get no steps here: they are completed after they return their chunk.
        ChunkSteps.InOverworld steps = ChunkSteps.inVanillaOverworld(
            ChunkFacts.of(this.world, (IChunkGenerator) (Object) this)
        );

        // With the floor at y = 0, the floor the policy asks for in place of vanilla's, which the bedrock filter dropped.
        if (steps.placeFloor()) {
            VanillaBedrock.placeFloor(primer, this.world, x, z, UndergroundManager.get(this.world).bedrockFloor());
        }

        if (Registries.PRIMER_PROCESSORS.isDue(steps.processors(), this.world)) {
            Registries.PRIMER_PROCESSORS.run(
                new PrimerContext(this.world, x, z, HeightManager.get(this.world), biomesIn),
                primer,
                steps.processors() == ChunkSteps.Processors.ALL
            );
        }
    }

    @Override
    public @Nullable ChunkGeneratorSettings ccapi$terrainSettings() {
        return this.settings;
    }

    @Override
    public NoiseGeneratorOctaves ccapi$mainNoise() {
        return this.mainPerlinNoise;
    }

    @Override
    public NoiseGeneratorOctaves ccapi$minLimitNoise() {
        return this.minLimitPerlinNoise;
    }

    @Override
    public NoiseGeneratorOctaves ccapi$maxLimitNoise() {
        return this.maxLimitPerlinNoise;
    }
}
