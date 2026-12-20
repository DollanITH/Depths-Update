package sayys.ccapi.platform.generation;

import net.minecraft.world.World;
import net.minecraft.world.gen.IChunkGenerator;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.generation.GeneratorProfile;
import sayys.ccapi.api.generation.GeneratorProfiles;
import sayys.ccapi.api.height.DepthFill;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.mixin.EngineFeature;
import sayys.ccapi.platform.mixin.EngineRequirements;
import sayys.ccapi.platform.underground.UndergroundManager;

/**
 * What {@link ChunkSteps} decides the generation steps of a chunk from: plain values, gathered from a world and its
 * generator at the moment a step is about to run, never kept across chunks.
 *
 * @param kind what the generator is
 * @param fillsDepth whether its profile says it generates the range below {@code y = 0} itself
 * @param placesBedrock whether its profile says it places its own bedrock floor
 * @param runsUnderground whether its profile says it runs the primer processors itself
 * @param deep whether the world reaches below {@code y = 0}
 * @param policyFill whether the policy fills chunks below {@code y = 0} ({@code height/depth_fill}); {@code false}
 *     where the fill cannot apply anyway: in a world that is not deep, and for a generator that is not filled from
 *     outside
 * @param floorDiffers whether the policy's bedrock floor differs from vanilla's
 * @param ceilingDiffers whether the policy's bedrock ceiling differs from vanilla's
 * @param bedrockFilter whether the bedrock a generator writes can be dropped, which replacing vanilla's floor or ceiling
 *     needs ({@code EngineFeature#BEDROCK_FILTER})
 */
public record ChunkFacts(
    GeneratorKind kind,
    boolean fillsDepth,
    boolean placesBedrock,
    boolean runsUnderground,
    boolean deep,
    boolean policyFill,
    boolean floorDiffers,
    boolean ceilingDiffers,
    boolean bedrockFilter
) {
    /**
     * Gathers the facts of a world and its generator.
     *
     * @param world the server world
     * @param generator its chunk generator
     * @return the facts
     */
    public static ChunkFacts of(World world, @Nullable IChunkGenerator generator) {
        UndergroundSettings underground = UndergroundManager.get(world);

        return of(
            world,
            generator,
            !underground.bedrockFloor().equals(UndergroundSettings.BedrockFloor.VANILLA),
            !underground.bedrockCeiling().equals(UndergroundSettings.BedrockFloor.VANILLA)
        );
    }

    /**
     * Gathers the facts the fill below {@code y = 0} is decided from, without reading the policy's bedrock:
     * {@link #floorDiffers} and {@link #ceilingDiffers} are {@code false}. For the moments that run several times per
     * chunk, such as before each map generator.
     *
     * @param world the server world
     * @param generator its chunk generator
     * @return the facts
     */
    public static ChunkFacts forFill(World world, @Nullable IChunkGenerator generator) {
        return of(world, generator, false, false);
    }

    private static ChunkFacts of(
        World world,
        @Nullable IChunkGenerator generator,
        boolean floorDiffers,
        boolean ceilingDiffers
    ) {
        GeneratorKind kind = GeneratorKind.of(generator);
        GeneratorProfile profile = generator == null ? GeneratorProfile.NONE : GeneratorProfiles.of(generator);
        boolean deep = isDeep(world);
        // The policy is read only where its fill can apply.
        boolean filledFromOutside = deep
            && kind != GeneratorKind.VANILLA_OVERWORLD
            && kind != GeneratorKind.FLAT_OR_DEBUG
            && !profile.fillsDepth();

        return new ChunkFacts(
            kind,
            profile.fillsDepth(),
            profile.placesBedrock(),
            profile.runsUnderground(),
            deep,
            filledFromOutside && HeightManager.depthFill(world).mode() == DepthFill.Mode.EXTEND,
            floorDiffers,
            ceilingDiffers,
            EngineRequirements.isAvailable(EngineFeature.BEDROCK_FILTER)
        );
    }

    /**
     * Tests whether a world reaches below {@code y = 0}.
     *
     * @param world the world
     * @return {@code true} if it does
     */
    public static boolean isDeep(World world) {
        return HeightManager.isExtended(world) && HeightManager.get(world).minY() < 0;
    }
}
