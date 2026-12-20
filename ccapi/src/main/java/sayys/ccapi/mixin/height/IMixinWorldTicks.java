package sayys.ccapi.mixin.height;

import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether a world runs scheduled block ticks at once, as {@code World#immediateBlockTick} sets it during population. */
@Mixin(World.class)
public interface IMixinWorldTicks {
    @Accessor("scheduledUpdatesAreImmediate")
    boolean ccapi$isScheduledUpdatesImmediate();

    @Accessor("scheduledUpdatesAreImmediate")
    void ccapi$setScheduledUpdatesImmediate(boolean immediate);
}
