package sayys.ccapi.mixin.height.gameplay;

import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Nether portals are searched for and placed down to the bottom of the world. The upper bound
 * already follows the logical height through {@code getActualHeight()}.
 *
 * <p>Ordinals were read from the Cleanroom 1.12.2 bytecode: in {@code placeInExistingPortal} the
 * downward scan is the first {@code >= 0} jump; in {@code makePortal} the two downward scans are the
 * {@code >= 0} jumps 0 and 6 and the {@code > 0} jumps 0 and 1, each right after
 * {@code getActualHeight()}. The other zero jumps compare relative offsets or distances.</p>
 */
@Mixin(Teleporter.class)
public abstract class MixinTeleporter {
    @Shadow
    @Final
    public WorldServer world;

    @Unique
    private int ccapi$minY() {
        return HeightManager.getMinY(this.world);
    }

    @ModifyConstant(
        method = "placeInExistingPortal",
        constant = @Constant(expandZeroConditions = Constant.Condition.GREATER_THAN_OR_EQUAL_TO_ZERO, ordinal = 0)
    )
    private int ccapi$searchFloor(int original) {
        return this.ccapi$minY();
    }

    @ModifyConstant(
        method = "makePortal",
        constant = {
            @Constant(expandZeroConditions = Constant.Condition.GREATER_THAN_OR_EQUAL_TO_ZERO, ordinal = 0),
            @Constant(expandZeroConditions = Constant.Condition.GREATER_THAN_OR_EQUAL_TO_ZERO, ordinal = 6),
            @Constant(expandZeroConditions = Constant.Condition.GREATER_THAN_ZERO, ordinal = 0),
            @Constant(expandZeroConditions = Constant.Condition.GREATER_THAN_ZERO, ordinal = 1)}
    )
    private int ccapi$placementFloor(int original) {
        return this.ccapi$minY();
    }

    /**
     * Forced portals are placed at least at {@code y = 70}, or just above the bottom of a world
     * starting higher.
     */
    @ModifyConstant(method = "makePortal", constant = @Constant(intValue = 70))
    private int ccapi$forcedPortalMinY(int original) {
        return Math.max(original, this.ccapi$minY() + 1);
    }
}
