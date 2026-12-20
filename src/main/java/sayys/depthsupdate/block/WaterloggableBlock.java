package sayys.depthsupdate.block;

import dev.dollanith.waterlogged.api.IWaterloggableBlock;
import dev.dollanith.waterlogged.api.WaterloggedApi;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;

/** Shared Waterlogged state contract for Depths Update's non-vanilla blocks. */
public interface WaterloggableBlock extends IWaterloggableBlock {
    PropertyBool WATERLOGGED = WaterloggedApi.universalWaterloggedProperty();

    @Override
    default boolean isWaterloggedState(IBlockState state) {
        return supportsWaterlogging(state) && state.getValue(WATERLOGGED);
    }

    @Override
    default IBlockState setWaterloggedState(IBlockState state, boolean waterlogged) {
        return supportsWaterlogging(state) ? state.withProperty(WATERLOGGED, waterlogged) : null;
    }

    @Override
    default boolean supportsWaterlogging(IBlockState state) {
        return state != null && state.getPropertyKeys().contains(WATERLOGGED);
    }
}
