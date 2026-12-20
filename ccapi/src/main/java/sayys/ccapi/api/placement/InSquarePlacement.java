package sayys.ccapi.api.placement;

import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.math.BlockPos;

import sayys.ccapi.api.height.SectionPos;

/**
 * Moves a position to a random column of the 16 by 16 square that starts at it.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.InSquarePlacement}. Registered
 * features start at the population origin of their chunk, so this spreads them over the area that 1.12.2
 * populates.</p>
 */
public final class InSquarePlacement implements PlacementModifier {
    private static final InSquarePlacement INSTANCE = new InSquarePlacement();

    private InSquarePlacement() {}

    /** Returns the modifier. */
    public static InSquarePlacement spread() {
        return INSTANCE;
    }

    @Override
    public void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output) {
        int x = random.nextInt(SectionPos.SECTION_SIZE) + origin.getX();
        int z = random.nextInt(SectionPos.SECTION_SIZE) + origin.getZ();

        output.accept(new BlockPos(x, origin.getY(), z));
    }

    @Override
    public String toString() {
        return "InSquarePlacement";
    }
}
