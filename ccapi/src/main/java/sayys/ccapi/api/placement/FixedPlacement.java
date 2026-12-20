package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.math.BlockPos;

import sayys.ccapi.api.height.SectionPos;

/**
 * Replaces a position with fixed positions, those inside the chunk of the position.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.FixedPlacement}.</p>
 */
public record FixedPlacement(List<BlockPos> positions) implements PlacementModifier {
    public FixedPlacement {
        positions = List.copyOf(positions);
    }

    /** Returns a modifier yielding fixed positions. */
    public static FixedPlacement of(BlockPos... positions) {
        return new FixedPlacement(List.of(positions));
    }

    @Override
    public void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output) {
        int chunkX = SectionPos.blockToSectionCoord(origin.getX());
        int chunkZ = SectionPos.blockToSectionCoord(origin.getZ());

        for (BlockPos position : this.positions) {
            if (position.getX() >> 4 == chunkX && position.getZ() >> 4 == chunkZ) {
                output.accept(position);
            }
        }
    }
}
