package sayys.ccapi.platform.underground;

import java.util.OptionalInt;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenLiquids;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.TerrainGen;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.HeightProvider;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.underground.SpringHeight;

/**
 * The springs of vanilla's biome decorator with the numbers and heights of the world's policy. Worlds whose policy
 * leaves the springs as they are keep vanilla's own code.
 */
public final class Springs {
    private static final int CLASSIC_WATER_COUNT = 50;
    private static final int CLASSIC_LAVA_COUNT = 20;
    private static final int BIAS_INNER = 8;
    /** The smallest bound of each of 1.12.2's nested draws of a spring's height. */
    private static final int CLASSIC_MIN_RANGE = 8;

    private Springs() {}

    /**
     * Tests whether a world's springs are 1.12.2's.
     *
     * @param world the world
     * @return {@code true} if the policy leaves them as they are
     */
    public static boolean areVanilla(World world) {
        UndergroundPolicy policy = CCAPI.getPolicy(world);

        return isVanilla(
            policy,
            PolicyKeys.SPRINGS_WATER_COUNT,
            PolicyKeys.SPRINGS_WATER_MIN_Y,
            PolicyKeys.SPRINGS_WATER_MAX_Y,
            PolicyKeys.SPRINGS_WATER_HEIGHT,
            SpringHeight.CLASSIC_WATER
        )
            && isVanilla(
                policy,
                PolicyKeys.SPRINGS_LAVA_COUNT,
                PolicyKeys.SPRINGS_LAVA_MIN_Y,
                PolicyKeys.SPRINGS_LAVA_MAX_Y,
                PolicyKeys.SPRINGS_LAVA_HEIGHT,
                SpringHeight.CLASSIC_LAVA
            );
    }

    private static boolean isVanilla(
        UndergroundPolicy policy,
        PolicyKey<OptionalInt> count,
        PolicyKey<Integer> minY,
        PolicyKey<Integer> maxY,
        PolicyKey<SpringHeight> height,
        SpringHeight classic
    ) {
        return policy.get(count).isEmpty()
            && policy.get(minY) == 0
            && policy.get(maxY) == HeightLayout.VANILLA.height()
            && policy.get(height) == classic;
    }

    /**
     * Places the springs of a chunk in place of vanilla's, in the same order and with the same events.
     *
     * @param world the world
     * @param random the decorator's random
     * @param chunkPos the decorator's chunk origin
     */
    public static void place(World world, Random random, BlockPos chunkPos) {
        UndergroundPolicy policy = CCAPI.getPolicy(world);
        ChunkPos forgeChunkPos = new ChunkPos(chunkPos);
        WorldGenerationContext context = WorldGenerationContext.of(world);

        if (TerrainGen.decorate(world, random, forgeChunkPos, DecorateBiomeEvent.Decorate.EventType.LAKE_WATER)) {
            placeAll(
                world,
                random,
                chunkPos,
                context,
                Blocks.FLOWING_WATER,
                policy.get(PolicyKeys.SPRINGS_WATER_COUNT).orElse(CLASSIC_WATER_COUNT),
                policy.get(PolicyKeys.SPRINGS_WATER_MIN_Y),
                policy.get(PolicyKeys.SPRINGS_WATER_MAX_Y),
                policy.get(PolicyKeys.SPRINGS_WATER_HEIGHT)
            );
        }

        if (TerrainGen.decorate(world, random, forgeChunkPos, DecorateBiomeEvent.Decorate.EventType.LAKE_LAVA)) {
            placeAll(
                world,
                random,
                chunkPos,
                context,
                Blocks.FLOWING_LAVA,
                policy.get(PolicyKeys.SPRINGS_LAVA_COUNT).orElse(CLASSIC_LAVA_COUNT),
                policy.get(PolicyKeys.SPRINGS_LAVA_MIN_Y),
                policy.get(PolicyKeys.SPRINGS_LAVA_MAX_Y),
                policy.get(PolicyKeys.SPRINGS_LAVA_HEIGHT)
            );
        }
    }

    private static void placeAll(
        World world,
        Random random,
        BlockPos chunkPos,
        WorldGenerationContext context,
        Block fluid,
        int count,
        int minY,
        int maxY,
        SpringHeight height
    ) {
        // Heights outside the world, such as an extended layout's bottom in a world of vanilla height, are cut off.
        minY = Math.max(minY, context.minY());
        maxY = Math.min(maxY, context.maxY() + 1);

        if (maxY <= minY) {
            return;
        }

        WorldGenLiquids spring = new WorldGenLiquids(fluid);

        for (int i = 0; i < count; i++) {
            int x = random.nextInt(SectionPos.SECTION_SIZE) + SectionPos.SECTION_HALF_SIZE;
            int z = random.nextInt(SectionPos.SECTION_SIZE) + SectionPos.SECTION_HALF_SIZE;
            int y = y(random, context, minY, maxY, height);

            if (y != Integer.MIN_VALUE) {
                spring.generate(world, random, chunkPos.add(x, y, z));
            }
        }
    }

    /** A height from {@code minY} inclusive to {@code maxY} exclusive, or {@code MIN_VALUE} for none. */
    static int y(Random random, WorldGenerationContext context, int minY, int maxY, SpringHeight height) {
        int range = maxY - minY;

        return switch (height) {
            // 1.12.2 draws nothing for its water when the inner bound is zero; with its 256 that never happens.
            case CLASSIC_WATER -> range <= CLASSIC_MIN_RANGE
                ? Integer.MIN_VALUE
                : minY + random.nextInt(random.nextInt(range - CLASSIC_MIN_RANGE) + CLASSIC_MIN_RANGE);
            case CLASSIC_LAVA -> range <= 2 * CLASSIC_MIN_RANGE
                ? Integer.MIN_VALUE
                : minY + random.nextInt(
                    random.nextInt(random.nextInt(range - 2 * CLASSIC_MIN_RANGE) + CLASSIC_MIN_RANGE)
                        + CLASSIC_MIN_RANGE
                );
            case UNIFORM -> minY + random.nextInt(range);
            case VERY_BIASED_TO_BOTTOM -> HeightProvider.veryBiasedToBottom(
                VerticalAnchor.absolute(minY),
                VerticalAnchor.absolute(maxY - 1),
                BIAS_INNER
            ).sample(random, context);
        };
    }
}
