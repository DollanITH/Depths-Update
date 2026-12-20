package sayys.ccapi.mixin.height;

import java.util.Arrays;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.ChunkColumns;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Light and heightmaps of chunks over the extended height: sky and block light per section, the heightmap and skylight
 * map below {@code y = 0} and above {@code y = 255}, and the background relight checks over every section.
 *
 * <p>Required by extended heights: vanilla's light code would index sections below {@code y = 0} with negative
 * indices. Its own toggle, {@code chunkLight}, so that a pack with a conflicting lighting mod can switch it off and
 * keep Caves &amp; Cliffs API at vanilla height.</p>
 */
@Mixin(Chunk.class)
public abstract class MixinChunkLight {
    @Shadow
    @Final
    private World world;

    @Shadow
    @Final
    private ExtendedBlockStorage[] storageArrays;

    @Shadow
    @Final
    private int[] precipitationHeightMap;

    @Shadow
    @Final
    public int x;

    @Shadow
    @Final
    public int z;

    @Shadow
    @Final
    private int[] heightMap;

    @Shadow
    private boolean dirty;

    @Shadow
    private int heightMapMinimum;

    @Shadow
    private int queuedLightChecks;

    @Shadow
    public abstract int getTopFilledSegment();

    @Shadow
    protected abstract int getBlockLightOpacity(int x, int y, int z);

    @Shadow
    private void relightBlock(int x, int y, int z) {}

    @Shadow
    public abstract void generateSkylightMap();

    @Shadow
    private void updateSkylightNeighborHeight(int blockX, int blockZ, int startY, int endY) {}

    @Shadow
    public abstract IBlockState getBlockState(int x, int y, int z);

    @Shadow
    public abstract int getLightFor(EnumSkyBlock type, @NonNull BlockPos pos);

    @Unique
    private static final int ccapi$RELIGHT_CHECKS_PER_CALL = 8;

    @Unique
    private static final int ccapi$OPAQUE = 255;

    @Unique
    private static final int ccapi$UNKNOWN_PRECIPITATION_HEIGHT = -999;

    @Unique
    private HeightContext ccapi$height() {
        return HeightManager.get(this.world);
    }

    @Unique
    private boolean ccapi$isExtended() {
        return HeightManager.isExtended(this.world);
    }

    /**
     * Background relight checks over every section. Vanilla cycles through 16 storage indices and would never revisit
     * the sections above {@code y = 255} or below {@code y = 0}, so light errors there would not heal. Checks are still
     * spread over ticks, a few columns per call.
     */
    @WrapMethod(method = "enqueueRelightChecks")
    private void ccapi$enqueueRelightChecks(Operation<Void> original) {
        if (!this.ccapi$isExtended()) {
            original.call();

            return;
        }

        HeightContext height = this.ccapi$height();
        int sections = height.totalStorageSections();
        int total = sections * ChunkColumns.COUNT;

        if (this.queuedLightChecks >= total) {
            return;
        }

        BlockPos origin = new BlockPos(
            SectionPos.sectionToBlockCoord(this.x),
            0,
            SectionPos.sectionToBlockCoord(this.z)
        );

        for (int check = 0; check < ccapi$RELIGHT_CHECKS_PER_CALL; check++) {
            if (this.queuedLightChecks >= total) {
                return;
            }

            int storageIndex = this.queuedLightChecks % sections;
            int localX = this.queuedLightChecks / sections % SectionPos.SECTION_SIZE;
            int localZ = this.queuedLightChecks / (sections * SectionPos.SECTION_SIZE);
            int baseY = SectionPos.sectionToBlockCoord(height.fromStorageIndex(storageIndex));
            ExtendedBlockStorage section = this.storageArrays[storageIndex];
            this.queuedLightChecks++;

            for (int localY = 0; localY < SectionPos.SECTION_SIZE; localY++) {
                BlockPos pos = origin.add(localX, baseY + localY, localZ);
                boolean edge = localY == 0
                    || localY == SectionPos.SECTION_MAX_INDEX
                    || localX == 0
                    || localX == SectionPos.SECTION_MAX_INDEX
                    || localZ == 0
                    || localZ == SectionPos.SECTION_MAX_INDEX;

                if (section == Chunk.NULL_BLOCK_STORAGE && edge
                    || section != Chunk.NULL_BLOCK_STORAGE
                        && section.get(localX, localY, localZ)
                            .getBlock()
                            .isAir(section.get(localX, localY, localZ), this.world, pos)) {
                    for (EnumFacing facing : EnumFacing.values()) {
                        BlockPos neighbour = pos.offset(facing);

                        if (this.world.getBlockState(neighbour).getLightValue(this.world, neighbour) > 0) {
                            this.world.checkLight(neighbour);
                        }
                    }

                    this.world.checkLight(pos);
                }
            }
        }
    }

    /**
     * Gap rechecks compare column heights through {@code World#getHeight}, which reports {@code 0} for unloaded chunks.
     * Light maintenance needs the world's bottom there, so the height comes from the column directly.
     */
    @WrapOperation(
        method = "checkSkylightNeighborHeight",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;getHeight(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;"
        )
    )
    private BlockPos ccapi$realColumnHeight(World world, BlockPos pos, Operation<BlockPos> original) {
        if (!this.ccapi$isExtended()) {
            return original.call(world, pos);
        }

        Chunk chunk = world.getChunkProvider()
            .getLoadedChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        int height = chunk != null
            ? chunk.getHeightValue(SectionPos.sectionRelative(pos.getX()), SectionPos.sectionRelative(pos.getZ()))
            : this.ccapi$height().minY();

        return new BlockPos(pos.getX(), height, pos.getZ());
    }

    @WrapMethod(method = "checkLight(II)Z")
    private boolean ccapi$checkLight(int localX, int localZ, Operation<Boolean> original) {
        if (!this.ccapi$isExtended()) {
            return original.call(localX, localZ);
        }

        int topSegment = this.getTopFilledSegment();
        boolean foundOpaque = false;
        boolean foundOpaqueBelowSea = false;
        int minY = this.ccapi$height().minY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(
            SectionPos.sectionToBlockCoord(this.x) + localX,
            0,
            SectionPos.sectionToBlockCoord(this.z) + localZ
        );

        for (int y = topSegment + SectionPos.SECTION_SIZE - 1; y > this.world.getSeaLevel()
            || y > minY && !foundOpaqueBelowSea; --y) {
            pos.setPos(pos.getX(), y, pos.getZ());
            int opacity = this.getBlockLightOpacity(pos.getX(), pos.getY(), pos.getZ());

            if (opacity == ccapi$OPAQUE && pos.getY() < this.world.getSeaLevel()) {
                foundOpaqueBelowSea = true;
            }

            if (!foundOpaque && opacity > 0) {
                foundOpaque = true;
            } else if (foundOpaque && opacity == 0 && !this.world.checkLight(pos)) {
                return false;
            }
        }

        for (int y = pos.getY(); y > minY; --y) {
            pos.setPos(pos.getX(), y, pos.getZ());

            if (this.getBlockState(pos.getX(), pos.getY(), pos.getZ()).getLightValue(this.world, pos) > 0) {
                this.world.checkLight(pos);
            }
        }

        return true;
    }

    /**
     * The section {@code getLightFor}, {@code getLightSubtracted} and {@code setLightFor} read, and the one
     * {@code setLightFor} creates when it was empty: storage indices, so that light below {@code y = 0} and above
     * {@code y = 255} has its own sections. The new section's base Y stays its own.
     */
    @Definition(
        id = "storageArrays",
        field = "Lnet/minecraft/world/chunk/Chunk;storageArrays:[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;"
    )
    @Expression({"this.storageArrays[@(?)]", "this.storageArrays[@(?)] = ?"})
    @ModifyExpressionValue(
        method = {"getLightFor", "getLightSubtracted", "setLightFor"},
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 4,
        allow = 4
    )
    private int ccapi$lightSection(int sectionY) {
        return this.ccapi$height().sectionToStorageIndex(sectionY);
    }

    /**
     * In extended worlds a column without an opaque block has its height at the bottom of the world: vanilla keeps the
     * previous value there. Optional: {@code generateHeightMap} is client-only in 1.12.2.
     */
    @Inject(method = "generateHeightMap", at = @At("HEAD"), require = 0)
    private void ccapi$resetHeightMap(CallbackInfo ci) {
        if (ccapi$isExtended()) {
            Arrays.fill(this.heightMap, this.ccapi$height().minY());
        }
    }

    /** {@code l > 0}: the column's scan for its top opaque block goes down to the bottom of the world. */
    @Expression("? > @(0)")
    @ModifyExpressionValue(method = "generateHeightMap", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0, allow = 1)
    private int ccapi$heightMapMinY(int original) {
        return this.ccapi$height().minY();
    }

    @WrapMethod(method = "generateSkylightMap")
    private void ccapi$generateSkylightMap(Operation<Void> original) {
        if (!this.ccapi$isExtended()) {
            original.call();

            return;
        }

        HeightContext height = this.ccapi$height();
        int topSegment = this.getTopFilledSegment();
        this.heightMapMinimum = Integer.MAX_VALUE;
        int minY = height.minY();
        int maxLight = EnumSkyBlock.SKY.defaultLightValue;

        for (int localX = 0; localX < SectionPos.SECTION_SIZE; ++localX) {
            for (int localZ = 0; localZ < SectionPos.SECTION_SIZE; ++localZ) {
                int column = ChunkColumns.index(localX, localZ);
                this.precipitationHeightMap[column] = ccapi$UNKNOWN_PRECIPITATION_HEIGHT;
                this.heightMap[column] = minY;

                for (int y = topSegment + SectionPos.SECTION_SIZE; y > minY; --y) {
                    if (this.getBlockLightOpacity(localX, y - 1, localZ) != 0) {
                        this.heightMap[column] = y;

                        if (y < this.heightMapMinimum) {
                            this.heightMapMinimum = y;
                        }

                        break;
                    }
                }

                if (this.world.provider.hasSkyLight()) {
                    int light = maxLight;
                    int y = topSegment + SectionPos.SECTION_SIZE - 1;

                    while (true) {
                        int opacity = this.getBlockLightOpacity(localX, y, localZ);

                        if (opacity == 0 && light != maxLight) {
                            opacity = 1;
                        }

                        light -= opacity;

                        if (light > 0) {
                            this.ccapi$setSkyLight(height, localX, y, localZ, light, true);
                        } else {
                            break;
                        }

                        --y;

                        if (y < minY || light <= 0) {
                            break;
                        }
                    }
                }
            }
        }

        this.dirty = true;
    }

    /** Sets the sky light of a block in its section, if the section exists, and tells the world when asked to. */
    @Unique
    private void ccapi$setSkyLight(HeightContext height, int localX, int y, int localZ, int light, boolean notify) {
        int storageIndex = height.toStorageIndex(y);

        if (storageIndex < 0 || storageIndex >= this.storageArrays.length) {
            return;
        }

        ExtendedBlockStorage section = this.storageArrays[storageIndex];

        if (section != Chunk.NULL_BLOCK_STORAGE) {
            section.setSkyLight(localX, SectionPos.sectionRelative(y), localZ, light);

            if (notify) {
                this.world.notifyLightSet(
                    new BlockPos(
                        SectionPos.sectionToBlockCoord(this.x) + localX,
                        y,
                        SectionPos.sectionToBlockCoord(this.z) + localZ
                    )
                );
            }
        }
    }

    @WrapMethod(method = "relightBlock")
    private void ccapi$relightBlock(int localX, int y, int localZ, Operation<Void> original) {
        if (!this.ccapi$isExtended()) {
            original.call(localX, y, localZ);

            return;
        }

        HeightContext height = this.ccapi$height();
        int column = ChunkColumns.index(localX, localZ);
        int oldHeight = this.heightMap[column];
        int newHeight = oldHeight;
        int minY = height.minY();
        int maxLight = EnumSkyBlock.SKY.defaultLightValue;

        if (y > oldHeight) {
            newHeight = y;
        }

        while (newHeight > minY && this.getBlockLightOpacity(localX, newHeight - 1, localZ) == 0) {
            --newHeight;
        }

        if (newHeight == oldHeight) {
            return;
        }

        int blockX = this.x * SectionPos.SECTION_SIZE + localX;
        int blockZ = this.z * SectionPos.SECTION_SIZE + localZ;
        this.world.markBlocksDirtyVertical(blockX, blockZ, newHeight, oldHeight);
        this.heightMap[column] = newHeight;

        if (this.world.provider.hasSkyLight()) {
            if (newHeight < oldHeight) {
                for (int lightY = newHeight; lightY < oldHeight; ++lightY) {
                    this.ccapi$setSkyLight(height, localX, lightY, localZ, maxLight, true);
                }
            } else {
                for (int darkY = oldHeight; darkY < newHeight; ++darkY) {
                    this.ccapi$setSkyLight(height, localX, darkY, localZ, 0, true);
                }
            }

            int light = maxLight;

            while (newHeight > minY && light > 0) {
                --newHeight;
                int opacity = this.getBlockLightOpacity(localX, newHeight, localZ);

                if (opacity == 0) {
                    opacity = 1;
                }

                light -= opacity;

                if (light < 0) {
                    light = 0;
                }

                this.ccapi$setSkyLight(height, localX, newHeight, localZ, light, false);
            }
        }

        int updatedHeight = this.heightMap[column];
        int lowY = oldHeight;
        int highY = updatedHeight;

        if (updatedHeight < oldHeight) {
            lowY = updatedHeight;
            highY = oldHeight;
        }

        if (updatedHeight < this.heightMapMinimum) {
            this.heightMapMinimum = updatedHeight;
        }

        if (this.world.provider.hasSkyLight()) {
            for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
                this.updateSkylightNeighborHeight(
                    blockX + facing.getXOffset(),
                    blockZ + facing.getZOffset(),
                    lowY,
                    highY
                );
            }

            this.updateSkylightNeighborHeight(blockX, blockZ, lowY, highY);
        }

        this.dirty = true;
    }
}
