package sayys.ccapi.api.placement;

import java.util.Random;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.feature.WorldGenerator;

/**
 * Something generated at a position, such as an ore blob, a tree or a patch of moss, configured and ready to
 * place.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.Feature}, which is a configured
 * instance like 1.12.2's {@link WorldGenerator}. Features are placed with a {@link PlacedFeature}.</p>
 */
@FunctionalInterface
public interface Feature {
    /**
     * Places this feature.
     *
     * @param context the world and its vertical extent
     * @param random the random of this placement
     * @return {@code true} if anything was placed
     */
    boolean place(PlacementContext context, Random random, BlockPos origin);

    /**
     * Adapts a 1.12.2 world generator, so that vanilla and modded generators can be placed with placement
     * modifiers.
     *
     * @return the feature
     */
    static Feature of(WorldGenerator generator) {
        return (context, random, origin) -> generator.generate(context.world(), random, origin);
    }
}
