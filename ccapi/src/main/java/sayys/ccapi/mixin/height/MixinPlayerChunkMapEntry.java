package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Arrays;

import net.minecraft.block.state.IBlockState;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.ForgeModContainer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Block changes sent to players over the extended height. Full chunk packets carry every section of the world. Vanilla
 * packs a changed block's Y into eight bits, so extended worlds keep their own list with sixteen bits of Y and send the
 * changes as single block packets, or the changed sections when there are many. Worlds of vanilla height run vanilla's
 * code, with its batching.
 */
@Mixin(PlayerChunkMapEntry.class)
public abstract class MixinPlayerChunkMapEntry {
    @Shadow
    private boolean sentToPlayers;

    @Shadow
    private int changes;

    @Shadow
    private int changedSectionFilter;

    @Shadow
    @Final
    private PlayerChunkMap playerChunkMap;

    @Shadow
    @Final
    private ChunkPos pos;

    @Shadow
    @Nullable
    private Chunk chunk;

    @Unique
    private static final int ccapi$INITIAL_CHANGED_BLOCKS = 64;

    @Unique
    private static final int ccapi$X_SHIFT = 28;

    @Unique
    private static final int ccapi$Z_SHIFT = 24;

    @Unique
    private static final int ccapi$Y_MASK = 0xFFFF;

    @Unique
    private int[] ccapi$changedBlocks = new int[ccapi$INITIAL_CHANGED_BLOCKS];

    @Shadow
    public abstract void sendPacket(Packet<?> packetIn);

    @Shadow
    protected abstract void sendBlockEntity(@Nullable TileEntity blockEntity);

    @Unique
    private HeightContext ccapi$height() {
        return this.chunk != null ? HeightManager.get(this.chunk.getWorld()) : HeightContext.VANILLA;
    }

    @Unique
    private boolean ccapi$isExtended() {
        return this.chunk != null && HeightManager.isExtended(this.chunk.getWorld());
    }

    @ModifyConstant(method = "sendToPlayers", constant = @Constant(intValue = 65535))
    private int ccapi$modifySendToPlayersMask(int original) {
        return this.ccapi$isExtended() ? this.ccapi$height().fullChunkSectionMask() : original;
    }

    @ModifyConstant(method = "sendToPlayer", constant = @Constant(intValue = 65535))
    private int ccapi$modifySendToPlayerMask(int original) {
        return this.ccapi$isExtended() ? this.ccapi$height().fullChunkSectionMask() : original;
    }

    /**
     * Replaces blockChanged for extended dimensions only: vanilla packs Y into 8 bits, which cannot address negative or
     * upper-extension coordinates. Vanilla dimensions keep the vanilla path, including its changedBlocks field and
     * SPacketMultiBlockChange batching.
     */
    @WrapMethod(method = "blockChanged")
    private void ccapi$blockChanged(int x, int y, int z, Operation<Void> original) {
        if (!this.ccapi$isExtended()) {
            original.call(x, y, z);

            return;
        }

        if (this.sentToPlayers) {
            if (this.changes == 0) {
                this.playerChunkMap.entryChanged((PlayerChunkMapEntry) (Object) this);
            }

            HeightContext height = this.ccapi$height();
            // The filter is sent as the packet's section mask, so it holds wire bits.
            this.changedSectionFilter |= 1 << height.wireBit(height.clampSectionY(SectionPos.blockToSectionCoord(y)));
            int packed = ccapi$pack(x, y, z);

            for (int change = 0; change < this.changes; ++change) {
                if (this.ccapi$changedBlocks[change] == packed) {
                    return;
                }
            }

            if (this.changes == this.ccapi$changedBlocks.length) {
                this.ccapi$changedBlocks = Arrays.copyOf(
                    this.ccapi$changedBlocks,
                    this.ccapi$changedBlocks.length << 1
                );
            }

            this.ccapi$changedBlocks[this.changes++] = packed;
        }
    }

    /**
     * Replaces update for extended dimensions only, unpacking the 16-bit Y coordinates of the changed blocks. Single
     * SPacketBlockChange packets stand in for SPacketMultiBlockChange, whose wire format has no room for Y outside
     * 0..255.
     */
    @WrapMethod(method = "update")
    private void ccapi$update(Operation<Void> original) {
        if (!this.ccapi$isExtended()) {
            original.call();

            return;
        }

        if (this.sentToPlayers && this.chunk != null && this.changes != 0) {
            if (this.changes == 1 || this.changes < ForgeModContainer.clumpingThreshold) {
                for (int change = 0; change < this.changes; ++change) {
                    this.ccapi$sendBlock(this.ccapi$unpack(this.ccapi$changedBlocks[change]));
                }
            } else {
                this.sendPacket(new SPacketChunkData(this.chunk, this.changedSectionFilter));
            }

            this.changes = 0;
            this.changedSectionFilter = 0;
        }
    }

    /** Packs a changed block: X in the top 4 bits, Z in the next 4, Y in the bottom 16. */
    @Unique
    private static int ccapi$pack(int localX, int y, int localZ) {
        return localX << ccapi$X_SHIFT | localZ << ccapi$Z_SHIFT | y & ccapi$Y_MASK;
    }

    @Unique
    private BlockPos ccapi$unpack(int packed) {
        int x = (packed >> ccapi$X_SHIFT & SectionPos.SECTION_MASK) + this.pos.x * SectionPos.SECTION_SIZE;
        int z = (packed >> ccapi$Z_SHIFT & SectionPos.SECTION_MASK) + this.pos.z * SectionPos.SECTION_SIZE;
        int y = (short) (packed & ccapi$Y_MASK);

        return new BlockPos(x, y, z);
    }

    @Unique
    private void ccapi$sendBlock(BlockPos pos) {
        this.sendPacket(new SPacketBlockChange(this.playerChunkMap.getWorldServer(), pos));
        IBlockState state = this.playerChunkMap.getWorldServer().getBlockState(pos);

        if (state.getBlock().hasTileEntity(state)) {
            this.sendBlockEntity(this.playerChunkMap.getWorldServer().getTileEntity(pos));
        }
    }
}
