package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.math.BlockPos;

/**
 * Moves a position onto a surface, dropping it where the column has none.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.HeightmapPlacement}.</p>
 *
 * @param heightmap the surface
 */
public record HeightmapPlacement(Heightmap heightmap) implements PlacementModifier {
    public HeightmapPlacement {
        Objects.requireNonNull(heightmap, "heightmap");
    }

    /**
     * Returns a modifier moving positions onto a surface.
     *
     * @param heightmap the surface
     */
    public static HeightmapPlacement onHeightmap(Heightmap heightmap) {
        return new HeightmapPlacement(heightmap);
    }

    @Override
    public void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output) {
        int height = context.getHeight(this.heightmap, origin.getX(), origin.getZ());

        if (height > context.getMinY()) {
            output.accept(new BlockPos(origin.getX(), height, origin.getZ()));
        }
    }
}
