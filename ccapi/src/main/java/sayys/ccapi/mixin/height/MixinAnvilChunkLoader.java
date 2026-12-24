package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.height.OutsideSections;

/**
 * Chunks read from and written to region files over the extended height. Saved sections keep their section Y; read,
 * each goes to its storage index, and the section array covers every section of the world.
 *
 * <p>Every injector reads the world from {@code readChunkFromNBT}'s own argument, and the sections left outside the
 * world's height pass from the section list to the returned chunk through a variable shared within the call.</p>
 */
@Mixin(AnvilChunkLoader.class)
public abstract class MixinAnvilChunkLoader {
    @Unique
    private static final Logger ccapi$LOGGER = LogManager.getLogger(Reference.MOD_ID);

    /** Keeps the sections outside the world's height with the chunk read, for {@link OutsideSections}. */
    @Inject(method = "readChunkFromNBT", at = @At("RETURN"))
    private void ccapi$keepOutsideSections(
        World worldIn,
        NBTTagCompound compound,
        CallbackInfoReturnable<Chunk> cir,
        @Share("outside") LocalRef<NBTTagList> outside
    ) {
        if (outside.get() != null && cir.getReturnValue() != null) {
            OutsideSections.keep(cir.getReturnValue(), outside.get());
        }
    }

    /** Repairs stale persisted heightmaps before an extended chunk is exposed to world generation. */
    @Inject(method = "readChunkFromNBT", at = @At("RETURN"))
    private void ccapi$repairExtendedHeightMap(
        World worldIn,
        NBTTagCompound compound,
        CallbackInfoReturnable<Chunk> cir
    ) {
        Chunk chunk = cir.getReturnValue();
        if (chunk == null) {
            return;
        }

        HeightContext height = HeightManager.get(worldIn);
        if (!height.isExtended() || !ccapi$hasStaleHeightMap(chunk, worldIn, height)) {
            return;
        }

        chunk.generateSkylightMap();
        ccapi$LOGGER.warn(
            "Rebuilt stale heightmap for extended chunk [{}, {}] in dimension {}",
            chunk.x,
            chunk.z,
            worldIn.provider.getDimension()
        );
    }

    @Unique
    private static boolean ccapi$hasStaleHeightMap(Chunk chunk, World world, HeightContext height) {
        int topY = height.topY();
        int minY = height.minY();

        for (int localX = 0; localX < SectionPos.SECTION_SIZE; localX++) {
            for (int localZ = 0; localZ < SectionPos.SECTION_SIZE; localZ++) {
                int expected = minY;
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(
                    SectionPos.sectionToBlockCoord(chunk.x) + localX,
                    topY - 1,
                    SectionPos.sectionToBlockCoord(chunk.z) + localZ
                );
                for (int y = topY; y > minY; y--) {
                    pos.setY(y - 1);
                    if (chunk.getBlockState(pos).getLightOpacity(world, pos) != 0) {
                        expected = y;
                        break;
                    }
                }

                if (chunk.getHeightValue(localX, localZ) != expected) {
                    return true;
                }
            }
        }

        return false;
    }

    /** Saves the sections kept outside the world's height with the chunk, after vanilla wrote the loaded ones. */
    @Inject(method = "writeChunkToNBT", at = @At("TAIL"))
    private void ccapi$writeOutsideSections(Chunk chunk, World world, NBTTagCompound level, CallbackInfo ci) {
        OutsideSections.write(chunk, level);
    }

    /** Both {@code 16}s, the section count and the section array's size: every section of the world. */
    @ModifyConstant(method = "readChunkFromNBT", constant = @Constant(intValue = 16), require = 2, allow = 2)
    private int ccapi$storageSections(int original, @Local(argsOnly = true) World world) {
        HeightContext heightContext = HeightManager.get(world);

        return heightContext.isExtended() ? heightContext.totalStorageSections() : original;
    }

    /** A section's {@code Y} becomes its storage index, the slot vanilla stores the section in. */
    @WrapOperation(
        method = "readChunkFromNBT",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagCompound;getByte(Ljava/lang/String;)B"),
        allow = 1
    )
    private byte ccapi$sectionStorageIndex(
        NBTTagCompound compound,
        String key,
        Operation<Byte> original,
        @Local(argsOnly = true) World world
    ) {
        byte sectionY = original.call(compound, key);
        HeightContext heightContext = HeightManager.get(world);

        if ("Y".equals(key)
            && heightContext.isExtended()
            && (compound.hasKey("Blocks") || compound.hasKey("Palette"))) {
            return (byte) heightContext.sectionToStorageIndex(sectionY);
        }

        return sectionY;
    }

    /** The new section's base Y stays its own: vanilla derives it from the storage index. */
    @WrapOperation(
        method = "readChunkFromNBT",
        at = @At(value = "NEW", target = "net/minecraft/world/chunk/storage/ExtendedBlockStorage"),
        allow = 1
    )
    private ExtendedBlockStorage ccapi$sectionBaseY(
        int y,
        boolean storeSkylight,
        Operation<ExtendedBlockStorage> original,
        @Local(argsOnly = true) World world
    ) {
        HeightContext heightContext = HeightManager.get(world);

        return original.call(
            heightContext.isExtended()
                ? SectionPos.sectionToBlockCoord(heightContext.fromStorageIndex(SectionPos.blockToSectionCoord(y)))
                : y,
            storeSkylight
        );
    }

    /**
     * Leaves sections outside the world's height out of the chunk, with a warning, instead of indexing past
     * the section array, and keeps them for {@link OutsideSections}, which saves them unchanged with the
     * chunk. Locked layouts never shrink, so this only guards saves that lost their lock, were edited by
     * other tools or were written before layouts were locked.
     */
    @ModifyExpressionValue(
        method = "readChunkFromNBT",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/nbt/NBTTagCompound;getTagList(Ljava/lang/String;I)Lnet/minecraft/nbt/NBTTagList;"
        ),
        allow = 1
    )
    private NBTTagList ccapi$dropOutsideSections(
        NBTTagList sections,
        @Local(argsOnly = true) World world,
        @Local(argsOnly = true) NBTTagCompound compound,
        @Share("outside") LocalRef<NBTTagList> kept
    ) {
        HeightContext heightContext = HeightManager.get(world);
        NBTTagList inside = null;
        NBTTagList outside = null;

        for (int index = 0; index < sections.tagCount(); index++) {
            NBTTagCompound section = sections.getCompoundTagAt(index);
            int sectionY = section.getByte("Y");

            if (sectionY >= heightContext.minSection() && sectionY <= heightContext.maxSection()) {
                if (inside != null) {
                    inside.appendTag(section);
                }

                continue;
            }

            if (inside == null) {
                inside = new NBTTagList();

                for (int earlier = 0; earlier < index; earlier++) {
                    inside.appendTag(sections.getCompoundTagAt(earlier));
                }
            }

            if (outside == null) {
                outside = new NBTTagList();
            }

            outside.appendTag(section);
        }

        if (outside != null) {
            kept.set(outside);
            ccapi$LOGGER.warn(
                "Keeping {} sections of chunk [{}, {}] outside the world height {} unloaded; they are saved unchanged",
                outside.tagCount(),
                compound.getInteger("xPos"),
                compound.getInteger("zPos"),
                heightContext
            );
        }

        return inside != null ? inside : sections;
    }
}
