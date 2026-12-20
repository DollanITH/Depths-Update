package sayys.ccapi.api.placement;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

import net.minecraft.util.math.BlockPos;

/**
 * A feature with the modifiers that decide where it goes.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.PlacedFeature}. Each modifier turns one
 * position into zero or more, depth first; the feature is placed at every position that leaves the last one.</p>
 *
 * @param placement the modifiers, in order
 */
public record PlacedFeature(Feature feature, List<PlacementModifier> placement) {
    public PlacedFeature {
        Objects.requireNonNull(feature, "feature");
        placement = List.copyOf(placement);
    }

    /**
     * Creates a placed feature.
     *
     * @param placement the modifiers, in order
     */
    public static PlacedFeature of(Feature feature, PlacementModifier... placement) {
        return new PlacedFeature(feature, List.of(placement));
    }

    /**
     * Places the feature at every position its modifiers yield inside the context's {@link WritableArea}.
     *
     * @param context the world and its vertical extent
     * @param random the random of this placement
     * @param origin the position the first modifier starts from
     * @return {@code true} if the feature placed anything
     */
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        if (this.placement.isEmpty()) {
            return this.feature.place(context, random, origin);
        }

        boolean placedAny = false;
        List<BlockPos> positions = new ArrayList<>();
        List<Integer> modifierIndices = new ArrayList<>();
        List<BlockPos> modified = new ArrayList<>();

        positions.add(origin);
        modifierIndices.add(0);

        while (!positions.isEmpty()) {
            BlockPos pos = positions.removeLast();
            int modifierIndex = modifierIndices.removeLast();

            modified.clear();
            this.placement.get(modifierIndex).modify(context, random, pos, modified::add);

            int nextModifierIndex = modifierIndex + 1;

            if (nextModifierIndex < this.placement.size()) {
                for (int i = modified.size() - 1; i >= 0; i--) {
                    positions.add(modified.get(i));
                    modifierIndices.add(nextModifierIndex);
                }
            } else {
                for (BlockPos next : modified) {
                    if (context.isWritable(next)) {
                        placedAny |= this.feature.place(context, random, next);
                    }
                }
            }
        }

        return placedAny;
    }
}
