package sayys.ccapi.mixin.height.mod.fluidlogged;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import git.jbredwards.fluidlogged_api.api.capability.IFluidStateCapability;
import git.jbredwards.fluidlogged_api.api.capability.IFluidStateContainer;
import git.jbredwards.fluidlogged_api.mod.common.capability.FluidStateCapabilityVanilla;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.compat.FluidStateRanges;

/**
 * Fluidlogged API keeps the fluids of a chunk in one store whose positions carry eight bits of Y, so {@code y = -30}
 * and {@code y = 226} share an entry, and readers that decode positions, such as Celeritas' section copies, see every
 * fluid at {@code 0..255}. The chunk's store keeps {@code 0..255}; {@code getContainer(y)}, which every reader and
 * writer of Fluidlogged API calls with the block's Y, hands out a store per further range of 256 blocks, which
 * decodes positions into its range. The ranges are saved with the chunk's store under {@code ccapi_ranges}.
 * Worlds of vanilla height never leave {@code 0..255} and keep the single store.
 */
@Mixin(value = FluidStateCapabilityVanilla.class, remap = false)
public abstract class MixinFluidStateCapabilityVanilla implements FluidStateRanges {
    /** Clears the bits of a Y inside its range of 256 blocks, one vanilla store each. */
    @Unique
    private static final int ccapi$RANGE_MASK = ~(HeightLayout.VANILLA.height() - 1);

    @Unique
    private static final String ccapi$RANGES = "ccapi_ranges";

    @Shadow
    @Final
    protected int offsetX;

    @Shadow
    @Final
    protected int offsetZ;

    /** The first Y of this store's range: {@code 0} for the chunk's own store. */
    @Unique
    private int ccapi$baseY;

    /** Whether this store holds one range of another store. */
    @Unique
    private boolean ccapi$isRange;

    /** Renderers read stores from their own threads, so the ranges are created concurrently. */
    @Unique
    private final Map<Integer, IFluidStateCapability> ccapi$ranges = new ConcurrentHashMap<>();

    @Override
    public Map<Integer, IFluidStateCapability> ccapi$ranges() {
        return Collections.unmodifiableMap(this.ccapi$ranges);
    }

    @Override
    public void ccapi$asRange(int baseY) {
        this.ccapi$baseY = baseY;
        this.ccapi$isRange = true;
    }

    @Unique
    private IFluidStateCapability ccapi$range(int baseY) {
        return this.ccapi$ranges.computeIfAbsent(baseY, y -> {
            FluidStateCapabilityVanilla store = new FluidStateCapabilityVanilla(
                SectionPos.blockToSectionCoord(this.offsetX),
                SectionPos.blockToSectionCoord(this.offsetZ)
            );
            ((FluidStateRanges) store).ccapi$asRange(y);

            return store;
        });
    }

    /** The store of the range holding {@code y}. */
    @WrapMethod(method = "getContainer")
    private IFluidStateContainer ccapi$rangeContainer(int y, Operation<IFluidStateContainer> original) {
        int baseY = y & ccapi$RANGE_MASK;

        return this.ccapi$isRange || baseY == 0
            ? original.call(y)
            : (IFluidStateContainer) this.ccapi$range(baseY);
    }

    /** Positions decode into this store's range. */
    @ModifyReturnValue(method = "deserializeY", at = @At("RETURN"))
    private int ccapi$rangeY(int y) {
        return y + this.ccapi$baseY;
    }

    @ModifyReturnValue(method = "serializeNBT", at = @At("RETURN"))
    private NBTBase ccapi$saveRanges(NBTBase nbt) {
        if (this.ccapi$isRange || !(nbt instanceof NBTTagCompound tag)) {
            return nbt;
        }

        NBTTagList ranges = new NBTTagList();

        this.ccapi$ranges.forEach((baseY, store) -> {
            if (!((IFluidStateContainer) store).getSerializedPositions().isEmpty()) {
                NBTTagCompound range = new NBTTagCompound();
                range.setInteger("y", baseY);
                range.setTag("store", store.serializeNBT());
                ranges.appendTag(range);
            }
        });

        if (!ranges.isEmpty()) {
            tag.setTag(ccapi$RANGES, ranges);
        }

        return tag;
    }

    /** Both returns of {@code deserializeNBT}: the store of the current format and the one of the oldest. */
    @Inject(method = "deserializeNBT", at = @At("RETURN"), require = 2, allow = 2)
    private void ccapi$loadRanges(NBTBase nbt, CallbackInfo ci) {
        if (this.ccapi$isRange) {
            return;
        }

        this.ccapi$ranges.clear();

        if (nbt instanceof NBTTagCompound tag) {
            NBTTagList ranges = tag.getTagList(ccapi$RANGES, Constants.NBT.TAG_COMPOUND);

            for (int i = 0; i < ranges.tagCount(); i++) {
                NBTTagCompound range = ranges.getCompoundTagAt(i);
                this.ccapi$range(range.getInteger("y") & ccapi$RANGE_MASK).deserializeNBT(range.getTag("store"));
            }
        }
    }
}
