package sayys.ccapi.mixin.height;

import java.util.Arrays;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.compat.spongeforge.LoadEntityGuard;
import sayys.ccapi.platform.generation.PrimerTop;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Block storage of chunks over the extended height: one section per 16 blocks from the bottom of the world to its top,
 * stored in the order of {@link HeightContext} (vanilla's sections {@code 0..15} first, so that mods indexing
 * {@code getBlockStorageArray()[y >> 4]} keep working inside {@code 0..255}).
 *
 * <p>Vanilla's code runs unchanged; only its section index and its bounds are patched: every {@code y >> 4} that indexes
 * {@code storageArrays} becomes the storage index of that section, and the bounds {@code 0} and {@code 256} become the
 * world's own. In a world of vanilla height both are the identity.</p>
 *
 * <p>Required by extended heights. Light and heightmaps live in {@code MixinChunkLight}, entity lists in
 * {@code MixinChunkEntities}, the precipitation surface in {@code MixinChunkPrecipitation}.</p>
 */
@Mixin(Chunk.class)
public abstract class MixinChunk {

    /** Keep Sponge's extended-height entity filter scoped to chunk loading. */
    @WrapMethod(method = "onLoad")
    private void ccapi$guardEntitiesDuringLoad(Operation<Void> original) {
        LoadEntityGuard.beginLoad();

        try {
            original.call();
            LoadEntityGuard.activatePending();
        } finally {
            LoadEntityGuard.endLoad();
        }
    }

    @Shadow
    @Final
    private ExtendedBlockStorage[] storageArrays;

    @Shadow
    @Final
    private int[] heightMap;

    @Shadow
    private int queuedLightChecks;

    @Shadow
    public abstract void generateSkylightMap();

    /** The height of the chunk's world, fixed when the chunk is constructed. */
    @Unique
    private HeightContext ccapi$height = HeightContext.VANILLA;

    /** Vanilla's count for "no relight checks pending" per section: one per column. */
    @Unique
    private static final int ccapi$COLUMNS_PER_SECTION = 256;

    /**
     * Nesting of block changes, to bound immediate block ticks. With {@code World#scheduledUpdatesAreImmediate} set,
     * as {@code World#immediateBlockTick} sets it for a spring placed during population, a liquid's
     * {@code onBlockAdded} runs its tick at once, which flows into the next block and runs that block's tick, depth
     * first through the whole flow. In large caves that overflows the stack. Per thread, since it counts frames of the
     * thread's call stack.
     */
    @Unique
    private static final ThreadLocal<Integer> ccapi$setBlockDepth = ThreadLocal.withInitial(() -> 0);

    /** Nested block changes after which immediate block ticks are queued as normal ticks instead. */
    @Unique
    private static final int ccapi$MAX_IMMEDIATE_DEPTH = 16;

    /**
     * The storage index of a section, or {@link Integer#MAX_VALUE} for a section outside the world, so that vanilla's
     * {@code index < storageArrays.length} rejects it as it rejects {@code y >= 256}.
     */
    @Unique
    private int ccapi$storageIndex(int sectionY) {
        int index = this.ccapi$height.sectionToStorageIndex(sectionY);

        return index < 0 ? Integer.MAX_VALUE : index;
    }

    /** The section and entity list arrays hold every section of the world. */
    @ModifyConstant(
        method = "<init>(Lnet/minecraft/world/World;II)V",
        constant = @Constant(intValue = 16),
        require = 2,
        allow = 2
    )
    private int ccapi$sectionCount(int original, @Local(argsOnly = true) World world) {
        HeightContext height = HeightManager.get(world);

        return height.isExtended() ? height.totalStorageSections() : original;
    }

    @Inject(method = "<init>(Lnet/minecraft/world/World;II)V", at = @At("RETURN"))
    private void ccapi$attachHeight(World world, int x, int z, CallbackInfo ci) {
        this.ccapi$height = HeightManager.get(world);

        if (this.ccapi$height.isExtended()) {
            Arrays.fill(this.heightMap, this.ccapi$height.minY());
            // "No checks pending", like vanilla's 4096 for 16 sections.
            this.queuedLightChecks = this.ccapi$height.totalStorageSections() * ccapi$COLUMNS_PER_SECTION;
        }
    }

    /** {@code y >= 0} of {@code getBlockState}: blocks from the bottom of the world are stored. */
    @Expression("? >= @(0)")
    @ModifyExpressionValue(
        method = "getBlockState(III)Lnet/minecraft/block/state/IBlockState;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private int ccapi$blockMinY(int original) {
        return this.ccapi$height.minY();
    }

    /** Both {@code y >> 4} of {@code getBlockState}: the bound check against the array and the index itself. */
    @Expression("? >> 4")
    @ModifyExpressionValue(
        method = "getBlockState(III)Lnet/minecraft/block/state/IBlockState;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2
    )
    private int ccapi$blockSection(int sectionY) {
        return this.ccapi$storageIndex(sectionY);
    }

    /** The section {@code setBlockState} reads and, when it was empty, creates; the new section's base Y stays its own. */
    @Definition(
        id = "storageArrays",
        field = "Lnet/minecraft/world/chunk/Chunk;storageArrays:[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;"
    )
    @Expression({"this.storageArrays[@(?)]", "this.storageArrays[@(?)] = ?"})
    @ModifyExpressionValue(method = "setBlockState", at = @At("MIXINEXTRAS:EXPRESSION"), require = 2, allow = 2)
    private int ccapi$setSection(int sectionY) {
        return this.ccapi$storageIndex(sectionY);
    }

    /**
     * Beyond {@link #ccapi$MAX_IMMEDIATE_DEPTH} nested block changes in an extended world, runs {@code onBlockAdded}
     * with immediate block ticks switched off, so its tick is queued for the next server tick, as 26.4's springs
     * schedule theirs: the flow goes on, without growing the stack.
     */
    @WrapOperation(
        method = "setBlockState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;onBlockAdded(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V"
        )
    )
    private void ccapi$boundImmediateTicks(
        Block block,
        World world,
        BlockPos pos,
        IBlockState state,
        Operation<Void> original
    ) {
        if (!this.ccapi$height.isExtended()) {
            original.call(block, world, pos, state);

            return;
        }

        int depth = ccapi$setBlockDepth.get();
        IMixinWorldTicks ticks = (IMixinWorldTicks) world;
        boolean queue = depth >= ccapi$MAX_IMMEDIATE_DEPTH && ticks.ccapi$isScheduledUpdatesImmediate();
        ccapi$setBlockDepth.set(depth + 1);

        if (queue) {
            ticks.ccapi$setScheduledUpdatesImmediate(false);
        }

        try {
            original.call(block, world, pos, state);
        } finally {
            ccapi$setBlockDepth.set(depth);

            if (queue) {
                ticks.ccapi$setScheduledUpdatesImmediate(true);
            }
        }
    }

    @Expression("? < @(0)")
    @ModifyExpressionValue(method = "isEmptyBetween", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$emptyMinY(int original) {
        return this.ccapi$height.minY();
    }

    @Definition(id = "startY", local = @Local(type = int.class, argsOnly = true, ordinal = 0))
    @Expression("startY = @(0)")
    @ModifyExpressionValue(method = "isEmptyBetween", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$emptyClampMinY(int original) {
        return this.ccapi$height.minY();
    }

    @Expression("? >= @(256)")
    @ModifyExpressionValue(method = "isEmptyBetween", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$emptyTopY(int original) {
        return this.ccapi$height.topY();
    }

    @Definition(id = "endY", local = @Local(type = int.class, argsOnly = true, ordinal = 1))
    @Expression("endY = @(255)")
    @ModifyExpressionValue(method = "isEmptyBetween", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$emptyClampTopY(int original) {
        return this.ccapi$height.topY() - 1;
    }

    @Definition(
        id = "storageArrays",
        field = "Lnet/minecraft/world/chunk/Chunk;storageArrays:[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;"
    )
    @Expression("this.storageArrays[@(?)]")
    @ModifyExpressionValue(method = "isEmptyBetween", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$emptySection(int sectionY) {
        return this.ccapi$height.sectionToStorageIndex(sectionY);
    }

    /** A chunk without any section has its top filled segment at the bottom of the world. */
    @ModifyConstant(method = "getTopFilledSegment", constant = @Constant(intValue = 0), allow = 1)
    private int ccapi$emptyTopSegment(int original) {
        return this.ccapi$height.minY();
    }

    /**
     * The highest present section, walking section Ys downwards: in extended worlds the storage order is not the
     * order of heights, so vanilla's walk from the last array index down would not find the highest.
     */
    @WrapMethod(method = "getLastExtendedBlockStorage")
    private @Nullable ExtendedBlockStorage ccapi$highestSection(Operation<ExtendedBlockStorage> original) {
        HeightContext height = this.ccapi$height;

        if (!height.isExtended()) {
            return original.call();
        }

        for (int sectionY = height.maxSection(); sectionY >= height.minSection(); --sectionY) {
            ExtendedBlockStorage section = this.storageArrays[height.sectionToStorageIndex(sectionY)];

            if (section != Chunk.NULL_BLOCK_STORAGE) {
                return section;
            }
        }

        return null;
    }

    /**
     * Copies a generated chunk's sections from its generation buffer over the whole height, after vanilla's
     * constructor copied {@code 0..255} into the array indices {@code 0..15}. Where those are the sections' own
     * indices, vanilla's copies are kept and only the sections below and above are added; otherwise every section is
     * copied again. Blocks above the highest the buffer was written to are air and not read.
     */
    @Inject(
        method = "<init>(Lnet/minecraft/world/World;Lnet/minecraft/world/chunk/ChunkPrimer;II)V",
        at = @At("RETURN")
    )
    private void ccapi$copyWholeHeight(World world, ChunkPrimer primer, int x, int z, CallbackInfo ci) {
        HeightContext height = this.ccapi$height;

        if (!height.isExtended()) {
            return;
        }

        boolean skyLight = world.provider.hasSkyLight();
        int topY = PrimerTop.scanStart(primer, height.topY() - 1);
        Arrays.fill(this.heightMap, height.minY());

        if (height.vanillaSectionsInPlace()) {
            this.ccapi$copySections(primer, height, height.minY(), Math.min(topY, -1), skyLight);
            this.ccapi$copySections(primer, height, HeightLayout.VANILLA.height(), topY, skyLight);
        } else {
            Arrays.fill(this.storageArrays, null);
            this.ccapi$copySections(primer, height, height.minY(), topY, skyLight);
        }

        // The heightmap and skylight of the whole height.
        this.generateSkylightMap();
    }

    /** Copies the blocks of {@code fromY..toY} that are not air, column by column as vanilla's constructor does. */
    @Unique
    private void ccapi$copySections(ChunkPrimer primer, HeightContext height, int fromY, int toY, boolean skyLight) {
        for (int localX = 0; localX < SectionPos.SECTION_SIZE; ++localX) {
            for (int localZ = 0; localZ < SectionPos.SECTION_SIZE; ++localZ) {
                for (int y = fromY; y <= toY; ++y) {
                    IBlockState state = primer.getBlockState(localX, y, localZ);

                    if (state.getMaterial() != Material.AIR) {
                        int index = height.toStorageIndex(y);

                        if (this.storageArrays[index] == null) {
                            this.storageArrays[index] = new ExtendedBlockStorage(
                                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(y)),
                                skyLight
                            );
                        }

                        this.storageArrays[index].set(localX, SectionPos.sectionRelative(y), localZ, state);
                    }
                }
            }
        }
    }
}
