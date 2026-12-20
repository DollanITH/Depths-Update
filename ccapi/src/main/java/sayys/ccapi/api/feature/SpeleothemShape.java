package sayys.ccapi.api.feature;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.block.SpeleothemThickness;
import sayys.ccapi.api.placement.FeatureWrites;

/**
 * The pointed block of a speleothem. A {@link sayys.ccapi.api.block.SpeleothemBlock} gives its own with
 * {@link sayys.ccapi.api.block.SpeleothemBlock#shape()}; for other blocks, a mod maps the parts to its states here.
 */
public interface SpeleothemShape {
    /** Returns the block, so that features recognize speleothems already placed. */
    Block block();

    /**
     * Returns the state of one block of a speleothem.
     *
     * @param tipDirection the direction the speleothem points in, {@link EnumFacing#UP} or {@link EnumFacing#DOWN}
     * @param thickness the part of the speleothem
     */
    IBlockState state(EnumFacing tipDirection, SpeleothemThickness thickness);

    /**
     * Places one block of a speleothem, a state this shape gave. Modern vanilla waterlogs it where it replaces water; override this to waterlog it the mod's own way.
     *
     * @param state the block
     */
    default void place(World world, BlockPos pos, IBlockState state) {
        world.setBlockState(pos, state, FeatureWrites.FLAGS);
    }

    /** Tests whether a position holds water, for shapes that waterlog. */
    static boolean isWater(World world, BlockPos pos) {
        return world.getBlockState(pos).getMaterial() == Material.WATER;
    }
}
