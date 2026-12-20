package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Places a short speleothem, one or two blocks long, hanging from a ceiling or standing on a floor, with a patch of
 * base blocks around its root.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.SpeleothemFeature}, which places the
 * scattered pointed dripstone of dripstone caves.</p>
 *
 * @param baseBlock the base block, such as dripstone block
 * @param replaceable the blocks base blocks may replace
 * @param settings the numbers of the speleothem
 */
public record SpeleothemFeature(
    IBlockState baseBlock,
    SpeleothemShape pointedBlock,
    Predicate<IBlockState> replaceable,
    Settings settings
) implements Feature {
    public SpeleothemFeature {
        Objects.requireNonNull(baseBlock, "baseBlock");
        Objects.requireNonNull(pointedBlock, "pointedBlock");
        Objects.requireNonNull(replaceable, "replaceable");
        Objects.requireNonNull(settings, "settings");
    }

    /**
     * Returns the feature with the numbers of modern vanilla's {@code pointed_dripstone}.
     *
     * @param replaceable the blocks base blocks may replace
     */
    public static SpeleothemFeature of(
        IBlockState baseBlock,
        SpeleothemShape pointedBlock,
        Predicate<IBlockState> replaceable
    ) {
        return new SpeleothemFeature(baseBlock, pointedBlock, replaceable, Settings.DRIPSTONE);
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();
        EnumFacing tipDirection = this.tipDirection(world, origin, random);

        if (tipDirection == null) {
            return false;
        }

        this.createPatchOfBaseBlocks(context, random, origin.offset(tipDirection.getOpposite()));
        int height = random.nextFloat() < this.settings.chanceOfTallerGeneration()
            && Speleothems.isEmptyOrWater(world.getBlockState(origin.offset(tipDirection))) ? 2 : 1;
        Speleothems.grow(
            world,
            origin,
            tipDirection,
            height,
            false,
            this.baseBlock,
            this.pointedBlock,
            this.replaceable
        );

        return true;
    }

    private @Nullable EnumFacing tipDirection(World world, BlockPos pos, Random random) {
        boolean above = Speleothems.isBase(world.getBlockState(pos.up()), this.baseBlock, this.replaceable);
        boolean below = Speleothems.isBase(world.getBlockState(pos.down()), this.baseBlock, this.replaceable);

        if (above && below) {
            return random.nextBoolean() ? EnumFacing.DOWN : EnumFacing.UP;
        }

        return above ? EnumFacing.DOWN : below ? EnumFacing.UP : null;
    }

    private void createPatchOfBaseBlocks(PlacementContext context, Random random, BlockPos pos) {
        this.placeBaseBlock(context, pos);

        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            if (random.nextFloat() > this.settings.chanceOfDirectionalSpread()) {
                continue;
            }

            BlockPos pos1 = pos.offset(direction);
            this.placeBaseBlock(context, pos1);

            if (random.nextFloat() > this.settings.chanceOfSpreadRadius2()) {
                continue;
            }

            BlockPos pos2 = pos1.offset(EnumFacing.random(random));
            this.placeBaseBlock(context, pos2);

            if (random.nextFloat() > this.settings.chanceOfSpreadRadius3()) {
                continue;
            }

            this.placeBaseBlock(context, pos2.offset(EnumFacing.random(random)));
        }
    }

    private void placeBaseBlock(PlacementContext context, BlockPos pos) {
        if (context.isWritable(pos)) {
            Speleothems.placeBaseBlockIfPossible(context.world(), pos, this.baseBlock, this.replaceable);
        }
    }

    /**
     * The numbers of a speleothem, as modern vanilla's {@code PointedDripstoneConfiguration}.
     *
     * @param chanceOfTallerGeneration the chance of two blocks instead of one
     * @param chanceOfDirectionalSpread the chance of a base block beside the root, per side
     * @param chanceOfSpreadRadius2 the chance of one more base block beyond
     * @param chanceOfSpreadRadius3 the chance of a third
     */
    public record Settings(
        float chanceOfTallerGeneration,
        float chanceOfDirectionalSpread,
        float chanceOfSpreadRadius2,
        float chanceOfSpreadRadius3
    ) {
        /** Modern vanilla's {@code pointed_dripstone}. */
        public static final Settings DRIPSTONE = new Settings(0.2F, 0.7F, 0.5F, 0.5F);
    }
}
