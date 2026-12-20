package sayys.ccapi.api.feature;

import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.block.SpeleothemThickness;
import sayys.ccapi.api.placement.FeatureWrites;

/** Helpers of the speleothem features, as modern vanilla's {@code SpeleothemUtils}. */
final class Speleothems {
    private Speleothems() {}

    /**
     * Returns a uniform integer between two bounds, as {@code Mth#randomBetweenInclusive}.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value, at least {@code minInclusive}
     */
    static int between(Random random, int minInclusive, int maxInclusive) {
        return random.nextInt(maxInclusive - minInclusive + 1) + minInclusive;
    }

    /**
     * Returns a normally distributed float, as {@code Mth#normal}.
     *
     * @param deviation the standard deviation
     */
    static float normal(Random random, float mean, float deviation) {
        return mean + (float) random.nextGaussian() * deviation;
    }

    static boolean isEmptyOrWater(IBlockState state) {
        Material material = state.getMaterial();

        return material == Material.AIR || material == Material.WATER;
    }

    static boolean isNeitherEmptyNorWater(IBlockState state) {
        return !isEmptyOrWater(state);
    }

    static boolean isEmptyOrWaterOrLava(IBlockState state) {
        return isEmptyOrWater(state) || state.getMaterial() == Material.LAVA;
    }

    static boolean isBase(IBlockState state, IBlockState baseBlock, Predicate<IBlockState> replaceable) {
        return state.getBlock() == baseBlock.getBlock() || replaceable.test(state);
    }

    static boolean placeBaseBlockIfPossible(
        World world,
        BlockPos pos,
        IBlockState baseBlock,
        Predicate<IBlockState> replaceable
    ) {
        if (!replaceable.test(world.getBlockState(pos))) {
            return false;
        }

        world.setBlockState(pos, baseBlock, FeatureWrites.FLAGS);

        return true;
    }

    /**
     * Grows a speleothem from its base position towards its tip, if the block behind the base is a base block, as
     * modern vanilla's {@code SpeleothemUtils#growSpeleothem}.
     *
     * @param start the position of the speleothem's base
     * @param tipDirection the direction it points in
     * @param height its length
     * @param mergedTip whether its tip meets another
     * @param shape the pointed block
     * @param replaceable the blocks base blocks may replace
     */
    static void grow(
        World world,
        BlockPos start,
        EnumFacing tipDirection,
        int height,
        boolean mergedTip,
        IBlockState baseBlock,
        SpeleothemShape shape,
        Predicate<IBlockState> replaceable
    ) {
        if (!isBase(world.getBlockState(start.offset(tipDirection.getOpposite())), baseBlock, replaceable)) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(start);

        for (int remaining = height; remaining > 0; remaining--) {
            shape.place(world, pos, shape.state(tipDirection, thickness(remaining, height, mergedTip)));
            pos.move(tipDirection);
        }
    }

    /** The part of a speleothem at a number of blocks from its tip, the tip itself being 1. */
    private static SpeleothemThickness thickness(int remaining, int height, boolean mergedTip) {
        if (remaining == 1) {
            return mergedTip ? SpeleothemThickness.TIP_MERGE : SpeleothemThickness.TIP;
        }

        if (remaining == 2) {
            return SpeleothemThickness.FRUSTUM;
        }

        return remaining == height ? SpeleothemThickness.BASE : SpeleothemThickness.MIDDLE;
    }

    static boolean isAir(IBlockState state) {
        return state.getMaterial() == Material.AIR;
    }

    /**
     * Maps a value from one range to another, clamped to the target range, as {@code Mth#clampedMap}.
     *
     * @param fromMin the start of the source range
     * @param fromMax the end of the source range
     * @param toMin the start of the target range
     * @param toMax the end of the target range
     * @return the mapped value
     */
    static double clampedMap(double value, double fromMin, double fromMax, double toMin, double toMax) {
        double factor = (value - fromMin) / (fromMax - fromMin);

        return factor < 0.0 ? toMin : factor > 1.0 ? toMax : toMin + factor * (toMax - toMin);
    }

    static float clampedMap(float value, float fromMin, float fromMax, float toMin, float toMax) {
        float factor = (value - fromMin) / (fromMax - fromMin);

        return factor < 0.0F ? toMin : factor > 1.0F ? toMax : toMin + factor * (toMax - toMin);
    }
}
