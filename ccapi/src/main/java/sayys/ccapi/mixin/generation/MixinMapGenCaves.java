package sayys.ccapi.mixin.generation;

import com.google.common.base.MoreObjects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.MapGenCaves;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.api.generation.BaseStone;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.TunnelShape;
import sayys.ccapi.platform.biome.WorldBiomes;
import sayys.ccapi.platform.density.ChunkCarving;
import sayys.ccapi.platform.density.DensityCarver;
import sayys.ccapi.platform.density.MaterialPlacements;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.underground.UndergroundCache;

/**
 * 1.12.2's caves with the world's policy and aquifer. At vanilla height with every setting at its default, vanilla's
 * code runs; otherwise the starts come from the policy and, in extended worlds, tunnels carve down to the bottom of the
 * world, scan their whole box for water instead of its shell and stop five blocks below the top. Where the world's
 * aquifer decides, each carved block becomes what the aquifer leaves there, and only water the chunk had before carving
 * stops tunnels. Below the lava level the policy's cave fluid replaces lava.
 *
 * <p>The replacements are {@code @WrapMethod}s, which run vanilla's methods wherever they hand over. Their counterpart
 * in 26.4 is the {@code cave} carver, which Depths Update registers through the carver engine.</p>
 */
@Mixin(MapGenCaves.class)
public abstract class MixinMapGenCaves extends MapGenBase {
    @Shadow(remap = false)
    protected abstract boolean isOceanBlock(ChunkPrimer data, int x, int y, int z, int chunkX, int chunkZ);

    @Shadow(remap = false)
    protected abstract boolean isTopBlock(ChunkPrimer data, int x, int y, int z, int chunkX, int chunkZ);

    @Shadow
    protected abstract boolean canReplaceBlock(IBlockState state, IBlockState above);

    @Unique
    private final UndergroundCache ccapi$underground = new UndergroundCache();

    @Unique
    private @Nullable World ccapi$aquiferWorld;

    @Unique
    private boolean ccapi$aquifer;

    /** Vanilla's fill rule {@code y - 1 < 10} in dimensions with the vanilla height: becomes {@code y < lavaLevel}. */
    @ModifyConstant(method = "digBlock", constant = @Constant(intValue = 10), remap = false)
    private int ccapi$vanillaLavaLevel(int original) {
        return this.ccapi$underground.get(this.world).lavaLevel() - 1;
    }

    /** Vanilla's lava in dimensions with the vanilla height: the configured cave fluid, if any. */
    @ModifyExpressionValue(
        method = "digBlock",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/world/gen/MapGenCaves;BLK_LAVA:Lnet/minecraft/block/state/IBlockState;",
            opcode = Opcodes.GETSTATIC,
            remap = true
        ),
        remap = false
    )
    private IBlockState ccapi$vanillaCaveFluid(IBlockState original, @Local(argsOnly = true, ordinal = 1) int y) {
        return this.ccapi$underground.get(this.world).caveFluidOr(original, y);
    }

    /**
     * Cave fluid placed below the lava level does not stop later tunnels the way ocean water does, so
     * caves keep their size with water as cave fluid.
     */
    @WrapMethod(method = "isOceanBlock", remap = false)
    private boolean ccapi$ignoreCaveFluid(
        ChunkPrimer data,
        int x,
        int y,
        int z,
        int chunkX,
        int chunkZ,
        Operation<Boolean> original
    ) {
        ChunkCarving carving = this.ccapi$carving(data, chunkX, chunkZ);

        // With an aquifer, only the chunk's water before carving stops tunnels, not the water carvers placed.
        if (carving != null) {
            return carving.wasWater(x, y, z);
        }

        UndergroundSettings underground = this.ccapi$underground.get(this.world);

        if (underground.hasCaveFluid(y) && y < underground.lavaLevel()) {
            return false;
        }

        return original.call(data, x, y, z, chunkX, chunkZ);
    }

    @WrapMethod(method = "digBlock", remap = false)
    private void ccapi$digBlock(
        ChunkPrimer data,
        int x,
        int y,
        int z,
        int chunkX,
        int chunkZ,
        boolean foundTop,
        IBlockState state,
        IBlockState up,
        Operation<Void> original
    ) {
        if (!this.ccapi$underground.get(this.world).isCarvingAllowed(y)) {
            return;
        }

        ChunkCarving carving = this.ccapi$carving(data, chunkX, chunkZ);

        // Vanilla's own digBlock stays at vanilla height unless the aquifer decides what tunnels leave.
        if (!HeightManager.isExtended(this.world) && carving == null) {
            original.call(data, x, y, z, chunkX, chunkZ, foundTop, state, up);

            return;
        }

        Biome biome = WorldBiomes.getSurfaceBiome(
            this.world,
            x + chunkX * SectionPos.SECTION_SIZE,
            z + chunkZ * SectionPos.SECTION_SIZE
        );
        IBlockState top = biome.topBlock;
        IBlockState filler = biome.fillerBlock;

        if (this.canReplaceBlock(state, up)
            || state.getBlock() == top.getBlock()
            || state.getBlock() == filler.getBlock()
            || BaseStone.test(state)
            || MaterialPlacements.contains(this.world, chunkX, chunkZ, x, y, z)) {
            UndergroundSettings underground = this.ccapi$underground.get(this.world);
            IBlockState substance;

            if (y < underground.lavaLevel()) {
                substance = underground.caveFluidOr(Blocks.LAVA.getDefaultState(), y);
            } else if (carving != null && carving.decides(y)) {
                substance = carving.substance(x, y, z);

                // The aquifer keeps the rock as a barrier between waters.
                if (substance == null) {
                    return;
                }
            } else {
                substance = Blocks.AIR.getDefaultState();
            }

            data.setBlockState(x, y, z, substance);

            if (y >= underground.lavaLevel()
                && substance.getMaterial() == Material.AIR
                && foundTop
                && data.getBlockState(x, y - 1, z).getBlock() == filler.getBlock()) {
                data.setBlockState(x, y - 1, z, top.getBlock().getDefaultState());
            }
        }
    }

    /** The carving of the chunk, where the world's aquifer decides what tunnels leave; read once per world. */
    @Unique
    private @Nullable ChunkCarving ccapi$carving(ChunkPrimer data, int chunkX, int chunkZ) {
        if (this.ccapi$aquiferWorld != this.world) {
            this.ccapi$aquiferWorld = this.world;
            this.ccapi$aquifer = DensityCarver.INSTANCE.usesCarverAquifer(this.world);
        }

        return this.ccapi$aquifer
            ? DensityCarver.INSTANCE.carvingForCarvers(this.world, chunkX, chunkZ, data)
            : null;
    }

    @WrapMethod(method = "addTunnel")
    private void ccapi$addTunnel(
        long seed,
        int originChunkX,
        int originChunkZ,
        ChunkPrimer primer,
        double x,
        double y,
        double z,
        float thickness,
        float yaw,
        float pitch,
        int step,
        int length,
        double yScale,
        Operation<Void> original
    ) {
        if (!HeightManager.isExtended(this.world)) {
            original.call(
                seed,
                originChunkX,
                originChunkZ,
                primer,
                x,
                y,
                z,
                thickness,
                yaw,
                pitch,
                step,
                length,
                yScale
            );

            return;
        }

        int originX = originChunkX * SectionPos.SECTION_SIZE;
        int originZ = originChunkZ * SectionPos.SECTION_SIZE;
        double centerX = (double) (originX + SectionPos.SECTION_HALF_SIZE);
        double centerZ = (double) (originZ + SectionPos.SECTION_HALF_SIZE);
        float yawTurn = 0.0F;
        float pitchTurn = 0.0F;
        Random random = new Random(seed);

        if (length <= 0) {
            length = TunnelShape.length(random, (this.range - 1) * SectionPos.SECTION_SIZE);
        }

        boolean room = false;

        if (step == TunnelShape.LEGACY_ROOM_STEP) {
            step = length / 2;
            room = true;
        }

        int splitStep = TunnelShape.splitStep(random, length);

        for (boolean steep = random.nextInt(TunnelShape.STEEP_CHANCE) == 0; step < length; ++step) {
            double horizontalRadius = TunnelShape.END_RADIUS + (double) (MathHelper.sin(
                (float) step * (float) Math.PI / (float) length
            ) * thickness);
            double verticalRadius = horizontalRadius * yScale;
            float cosPitch = MathHelper.cos(pitch);
            float sinPitch = MathHelper.sin(pitch);
            x += (double) (MathHelper.cos(yaw) * cosPitch);
            y += (double) sinPitch;
            z += (double) (MathHelper.sin(yaw) * cosPitch);
            pitch *= steep ? TunnelShape.STEEP_PITCH_KEEP : TunnelShape.PITCH_KEEP;
            pitch += pitchTurn * TunnelShape.TURN_RATE;
            yaw += yawTurn * TunnelShape.TURN_RATE;
            pitchTurn *= TunnelShape.PITCH_TURN_KEEP;
            yawTurn *= TunnelShape.YAW_TURN_KEEP;
            pitchTurn += TunnelShape.turnJitter(random, TunnelShape.PITCH_TURN_JITTER);
            yawTurn += TunnelShape.turnJitter(random, TunnelShape.YAW_TURN_JITTER);

            if (!room && step == splitStep && thickness > 1.0F && length > 0) {
                this.addTunnel(
                    random.nextLong(),
                    originChunkX,
                    originChunkZ,
                    primer,
                    x,
                    y,
                    z,
                    TunnelShape.branchThickness(random),
                    yaw - ((float) Math.PI / 2F),
                    pitch / TunnelShape.BRANCH_PITCH_DIVISOR,
                    step,
                    length,
                    1.0D
                );
                this.addTunnel(
                    random.nextLong(),
                    originChunkX,
                    originChunkZ,
                    primer,
                    x,
                    y,
                    z,
                    TunnelShape.branchThickness(random),
                    yaw + ((float) Math.PI / 2F),
                    pitch / TunnelShape.BRANCH_PITCH_DIVISOR,
                    step,
                    length,
                    1.0D
                );

                return;
            }

            if (!room && random.nextInt(TunnelShape.SKIPPED_STEP_CHANCE) == 0) {
                continue;
            }

            double offsetX = x - centerX;
            double offsetZ = z - centerZ;
            double remainingSteps = (double) (length - step);
            double reach = (double) (thickness + TunnelShape.REACH_PADDING + SectionPos.SECTION_SIZE);

            if (offsetX * offsetX + offsetZ * offsetZ - remainingSteps * remainingSteps > reach * reach) {
                return;
            }

            if (x < centerX - SectionPos.SECTION_SIZE - horizontalRadius * 2.0D
                || z < centerZ - SectionPos.SECTION_SIZE - horizontalRadius * 2.0D
                || x > centerX + SectionPos.SECTION_SIZE + horizontalRadius * 2.0D
                || z > centerZ + SectionPos.SECTION_SIZE + horizontalRadius * 2.0D) {
                continue;
            }

            HeightContext height = HeightManager.get(this.world);
            int worldMinY = height.minY();
            int worldTopY = height.topY();
            int minLocalX = Math.max(MathHelper.floor(x - horizontalRadius) - originX - 1, 0);
            int maxLocalX = Math.min(MathHelper.floor(x + horizontalRadius) - originX + 1, SectionPos.SECTION_SIZE);
            int minY = Math.max(MathHelper.floor(y - verticalRadius) - 1, worldMinY + 1);
            int maxY = Math.min(
                MathHelper.floor(y + verticalRadius) + 1,
                worldTopY - TunnelShape.LEGACY_EXTENDED_TOP_MARGIN
            );
            int minLocalZ = Math.max(MathHelper.floor(z - horizontalRadius) - originZ - 1, 0);
            int maxLocalZ = Math.min(MathHelper.floor(z + horizontalRadius) - originZ + 1, SectionPos.SECTION_SIZE);

            // Vanilla scans only the shell of this box, skipping from each interior column's top to its bottom. Water
            // bodies underground lie mid-depth, where the skip would miss them and the tunnel would cut into the water.
            if (this.ccapi$hasWater(
                primer,
                originChunkX,
                originChunkZ,
                minLocalX,
                maxLocalX,
                minY,
                maxY,
                minLocalZ,
                maxLocalZ,
                worldMinY,
                worldTopY
            )) {
                continue;
            }

            for (int localX = minLocalX; localX < maxLocalX; ++localX) {
                double relativeX = ((double) (localX + originX) + 0.5D - x) / horizontalRadius;

                for (int localZ = minLocalZ; localZ < maxLocalZ; ++localZ) {
                    double relativeZ = ((double) (localZ + originZ) + 0.5D - z) / horizontalRadius;
                    boolean foundTop = false;

                    if (relativeX * relativeX + relativeZ * relativeZ >= 1.0D) {
                        continue;
                    }

                    for (int blockY = maxY; blockY > minY; --blockY) {
                        double relativeY = ((double) (blockY - 1) + 0.5D - y) / verticalRadius;

                        if (relativeY > TunnelShape.LEGACY_FLOOR_LEVEL
                            && relativeX * relativeX + relativeY * relativeY + relativeZ * relativeZ < 1.0D) {
                            IBlockState state = primer.getBlockState(localX, blockY, localZ);
                            IBlockState above = MoreObjects.firstNonNull(
                                primer.getBlockState(localX, blockY + 1, localZ),
                                Blocks.AIR.getDefaultState()
                            );

                            if (this.isTopBlock(primer, localX, blockY, localZ, originChunkX, originChunkZ)) {
                                foundTop = true;
                            }

                            this.digBlock(
                                primer,
                                localX,
                                blockY,
                                localZ,
                                originChunkX,
                                originChunkZ,
                                foundTop,
                                state,
                                above
                            );
                        }
                    }
                }
            }

            if (room) {
                break;
            }
        }
    }

    /** Tests whether the box a tunnel step carves holds ocean water, scanning it in full. */
    @Unique
    private boolean ccapi$hasWater(
        ChunkPrimer primer,
        int originChunkX,
        int originChunkZ,
        int minLocalX,
        int maxLocalX,
        int minY,
        int maxY,
        int minLocalZ,
        int maxLocalZ,
        int worldMinY,
        int worldTopY
    ) {
        for (int localX = minLocalX; localX < maxLocalX; ++localX) {
            for (int localZ = minLocalZ; localZ < maxLocalZ; ++localZ) {
                for (int blockY = maxY + 1; blockY >= minY - 1; --blockY) {
                    if (blockY >= worldMinY
                        && blockY < worldTopY
                        && this.isOceanBlock(primer, localX, blockY, localZ, originChunkX, originChunkZ)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    @Shadow
    protected abstract void addTunnel(
        long seed,
        int originChunkX,
        int originChunkZ,
        ChunkPrimer primer,
        double x,
        double y,
        double z,
        float thickness,
        float yaw,
        float pitch,
        int step,
        int length,
        double yScale
    );

    @Shadow(remap = false)
    protected abstract void digBlock(
        ChunkPrimer data,
        int x,
        int y,
        int z,
        int chunkX,
        int chunkZ,
        boolean foundTop,
        IBlockState state,
        IBlockState up
    );

    /**
     * Cave starts with the settings of the world's policy. Vanilla's own code runs at vanilla height while every
     * setting is vanilla's; this reproduces it exactly with the same settings, so either path places the same caves.
     */
    @WrapMethod(method = "recursiveGenerate")
    private void ccapi$recursiveGenerate(
        World world,
        int chunkX,
        int chunkZ,
        int originalX,
        int originalZ,
        ChunkPrimer primer,
        Operation<Void> original
    ) {
        UndergroundSettings.Carver caves = this.ccapi$underground.get(world).caves();

        if (!HeightManager.isExtended(world) && caves.vanilla()) {
            original.call(world, chunkX, chunkZ, originalX, originalZ, primer);

            return;
        }

        int tunnels = this.rand.nextInt(this.rand.nextInt(this.rand.nextInt(caves.maxTunnels()) + 1) + 1);

        if (this.rand.nextInt(caves.chance()) != 0) {
            tunnels = 0;
        }

        float radius = (float) caves.radiusMultiplier();

        for (int start = 0; start < tunnels; ++start) {
            double x = chunkX * SectionPos.SECTION_SIZE + this.rand.nextInt(SectionPos.SECTION_SIZE);
            double y = this.rand.nextInt(this.rand.nextInt(caves.startRange()) + TunnelShape.LEGACY_MIN_START_RANGE)
                + caves.minY();
            double z = chunkZ * SectionPos.SECTION_SIZE + this.rand.nextInt(SectionPos.SECTION_SIZE);
            int branches = 1;

            if (this.rand.nextInt(caves.roomChance()) == 0) {
                // Vanilla's addRoom, with the room's width scaled.
                long seed = this.rand.nextLong();
                float width = 1.0F + this.rand.nextFloat() * TunnelShape.ROOM_THICKNESS_RANGE;
                this.addTunnel(
                    seed,
                    originalX,
                    originalZ,
                    primer,
                    x,
                    y,
                    z,
                    width * radius,
                    0.0F,
                    0.0F,
                    TunnelShape.LEGACY_ROOM_STEP,
                    TunnelShape.LEGACY_ROOM_STEP,
                    TunnelShape.LEGACY_ROOM_HEIGHT_SCALE
                );
                branches += this.rand.nextInt(TunnelShape.ROOM_EXTRA_TUNNELS);
            }

            for (int branch = 0; branch < branches; ++branch) {
                float yaw = this.rand.nextFloat() * ((float) Math.PI * 2F);
                float pitch = (this.rand.nextFloat() - 0.5F) / TunnelShape.START_PITCH_DIVISOR;
                float width = this.rand.nextFloat() * TunnelShape.LEGACY_START_THICKNESS_RANGE + this.rand.nextFloat();

                if (this.rand.nextInt(TunnelShape.WIDE_CHANCE) == 0) {
                    width *= this.rand.nextFloat() * this.rand.nextFloat() * TunnelShape.WIDE_THICKNESS_RANGE + 1.0F;
                }

                // Length 0 lets addTunnel derive vanilla's length. A longer tunnel cannot generate fully: only chunks
                // whose origin scan reaches it carve it, and that scan stops at MapGenBase.range chunks.
                this.addTunnel(
                    this.rand.nextLong(),
                    originalX,
                    originalZ,
                    primer,
                    x,
                    y,
                    z,
                    width * radius,
                    yaw,
                    pitch,
                    0,
                    0,
                    1.0D
                );
            }
        }
    }
}
