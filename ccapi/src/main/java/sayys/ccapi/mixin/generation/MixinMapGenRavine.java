package sayys.ccapi.mixin.generation;

import java.util.Random;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.MapGenRavine;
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
import sayys.ccapi.core.RavineShape;
import sayys.ccapi.core.TunnelShape;
import sayys.ccapi.platform.biome.WorldBiomes;
import sayys.ccapi.platform.density.ChunkCarving;
import sayys.ccapi.platform.density.DensityCarver;
import sayys.ccapi.platform.density.MaterialPlacements;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.underground.UndergroundCache;

/**
 * 1.12.2's ravines with the world's policy and aquifer, as {@link MixinMapGenCaves} does for caves. The default start
 * band stays vanilla's absolute one in extended worlds, as 26.4's canyons keep theirs; the deep band belongs to noise
 * caves.
 */
@Mixin(MapGenRavine.class)
public abstract class MixinMapGenRavine extends MapGenBase {
    @Shadow
    private float[] rs;

    @Shadow(remap = false)
    protected abstract boolean isOceanBlock(ChunkPrimer data, int x, int y, int z, int chunkX, int chunkZ);

    @Shadow(remap = false)
    protected abstract boolean isExceptionBiome(Biome biome);

    @Shadow(remap = false)
    protected abstract boolean isTopBlock(ChunkPrimer data, int x, int y, int z, int chunkX, int chunkZ);

    @Shadow(remap = false)
    protected abstract void digBlock(ChunkPrimer data, int x, int y, int z, int chunkX, int chunkZ, boolean foundTop);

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
            target = "Lnet/minecraft/world/gen/MapGenRavine;FLOWING_LAVA:Lnet/minecraft/block/state/IBlockState;",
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

        // With an aquifer, only the chunk's water before carving stops ravines, not the water carvers placed.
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
        Operation<Void> original
    ) {
        if (!this.ccapi$underground.get(this.world).isCarvingAllowed(y)) {
            return;
        }

        ChunkCarving carving = this.ccapi$carving(data, chunkX, chunkZ);

        // Vanilla's own digBlock stays at vanilla height unless the aquifer decides what ravines leave.
        if (!HeightManager.isExtended(this.world) && carving == null) {
            original.call(data, x, y, z, chunkX, chunkZ, foundTop);

            return;
        }

        Biome biome = WorldBiomes.getSurfaceBiome(
            this.world,
            x + chunkX * SectionPos.SECTION_SIZE,
            z + chunkZ * SectionPos.SECTION_SIZE
        );
        IBlockState state = data.getBlockState(x, y, z);
        IBlockState top = isExceptionBiome(biome) ? Blocks.GRASS.getDefaultState() : biome.topBlock;
        IBlockState filler = isExceptionBiome(biome) ? Blocks.DIRT.getDefaultState() : biome.fillerBlock;

        if (state.getBlock() == Blocks.STONE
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

    /** The carving of the chunk, where the world's aquifer decides what ravines leave; read once per world. */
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

        Random random = new Random(seed);
        int originX = originChunkX * SectionPos.SECTION_SIZE;
        int originZ = originChunkZ * SectionPos.SECTION_SIZE;
        double centerX = (double) (originX + SectionPos.SECTION_HALF_SIZE);
        double centerZ = (double) (originZ + SectionPos.SECTION_HALF_SIZE);
        float yawTurn = 0.0F;
        float pitchTurn = 0.0F;

        if (length <= 0) {
            length = TunnelShape.length(random, (this.range - 1) * SectionPos.SECTION_SIZE);
        }

        boolean single = false;

        if (step == TunnelShape.LEGACY_ROOM_STEP) {
            step = length / 2;
            single = true;
        }

        HeightContext height = HeightManager.get(this.world);
        int worldMinY = height.minY();
        int worldTopY = height.topY();
        this.ccapi$fillWidthFactors(random, worldTopY - worldMinY);

        for (; step < length; ++step) {
            double horizontalRadius = TunnelShape.END_RADIUS + (double) (MathHelper.sin(
                (float) step * (float) Math.PI / (float) length
            ) * thickness);
            double verticalRadius = horizontalRadius * yScale;
            horizontalRadius *= (double) random.nextFloat() * RavineShape.RADIUS_SHARE_RANGE
                + RavineShape.RADIUS_MIN_SHARE;
            verticalRadius *= (double) random.nextFloat() * RavineShape.RADIUS_SHARE_RANGE
                + RavineShape.RADIUS_MIN_SHARE;
            float cosPitch = MathHelper.cos(pitch);
            float sinPitch = MathHelper.sin(pitch);
            x += (double) (MathHelper.cos(yaw) * cosPitch);
            y += (double) sinPitch;
            z += (double) (MathHelper.sin(yaw) * cosPitch);
            pitch *= RavineShape.PITCH_KEEP;
            pitch += pitchTurn * RavineShape.TURN_RATE;
            yaw += yawTurn * RavineShape.TURN_RATE;
            pitchTurn *= RavineShape.PITCH_TURN_KEEP;
            yawTurn *= RavineShape.YAW_TURN_KEEP;
            pitchTurn += TunnelShape.turnJitter(random, TunnelShape.PITCH_TURN_JITTER);
            yawTurn += TunnelShape.turnJitter(random, TunnelShape.YAW_TURN_JITTER);

            if (!single && random.nextInt(TunnelShape.SKIPPED_STEP_CHANCE) == 0) {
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

            int minLocalX = Math.max(MathHelper.floor(x - horizontalRadius) - originX - 1, 0);
            int maxLocalX = Math.min(MathHelper.floor(x + horizontalRadius) - originX + 1, SectionPos.SECTION_SIZE);
            int minY = Math.max(MathHelper.floor(y - verticalRadius) - 1, worldMinY + 1);
            int maxY = Math.min(
                MathHelper.floor(y + verticalRadius) + 1,
                worldTopY - TunnelShape.LEGACY_EXTENDED_TOP_MARGIN
            );
            int minLocalZ = Math.max(MathHelper.floor(z - horizontalRadius) - originZ - 1, 0);
            int maxLocalZ = Math.min(MathHelper.floor(z + horizontalRadius) - originZ + 1, SectionPos.SECTION_SIZE);

            // A full scan rather than vanilla's shell, as in MixinMapGenCaves: water bodies underground lie mid-depth.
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
                        int layer = blockY - worldMinY;

                        if (layer >= 0
                            && layer < this.rs.length
                            && (relativeX * relativeX + relativeZ * relativeZ) * (double) this.rs[layer] + relativeY
                                * relativeY / RavineShape.VERTICAL_SQUASH < 1.0D) {
                            if (this.isTopBlock(primer, localX, blockY, localZ, originChunkX, originChunkZ)) {
                                foundTop = true;
                            }

                            this.digBlock(primer, localX, blockY, localZ, originChunkX, originChunkZ, foundTop);
                        }
                    }
                }
            }

            if (single) {
                break;
            }
        }
    }

    /**
     * Fills vanilla's width factors per layer, which change every few layers. Vanilla's array holds 1024 layers, so
     * worlds taller than that fill only those.
     */
    @Unique
    private void ccapi$fillWidthFactors(Random random, int worldHeight) {
        float widthFactor = 1.0F;
        int layers = Math.min(worldHeight, this.rs.length);

        for (int layer = 0; layer < layers; ++layer) {
            if (layer == 0 || random.nextInt(RavineShape.LEGACY_WIDTH_CHANGE_CHANCE) == 0) {
                widthFactor = 1.0F + random.nextFloat() * random.nextFloat();
            }

            this.rs[layer] = widthFactor * widthFactor;
        }
    }

    /** Tests whether the box a ravine step carves holds ocean water, scanning it in full. */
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

    /**
     * Ravine starts with the settings of the world's policy. Vanilla's own code runs at vanilla height while every
     * setting is vanilla's; this reproduces it exactly with the same settings. The default start band is vanilla's
     * absolute one, also in extended dimensions: modern canyons run at y 10..67 regardless of world depth, and the
     * deep band belongs to noise caves.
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
        UndergroundSettings.Carver ravines = this.ccapi$underground.get(world).ravines();

        if (!HeightManager.isExtended(world) && ravines.vanilla()) {
            original.call(world, chunkX, chunkZ, originalX, originalZ, primer);

            return;
        }

        if (this.rand.nextInt(ravines.chance()) == 0) {
            double x = chunkX * SectionPos.SECTION_SIZE + this.rand.nextInt(SectionPos.SECTION_SIZE);
            double y = this.rand.nextInt(this.rand.nextInt(ravines.startRange()) + TunnelShape.LEGACY_MIN_START_RANGE)
                + ravines.minY();
            double z = chunkZ * SectionPos.SECTION_SIZE + this.rand.nextInt(SectionPos.SECTION_SIZE);
            float yaw = this.rand.nextFloat() * ((float) Math.PI * 2F);
            float pitch = (this.rand.nextFloat() - 0.5F) / TunnelShape.START_PITCH_DIVISOR;
            float width = (this.rand.nextFloat() * TunnelShape.LEGACY_START_THICKNESS_RANGE + this.rand.nextFloat())
                * RavineShape.LEGACY_THICKNESS_SCALE;

            this.addTunnel(
                this.rand.nextLong(),
                originalX,
                originalZ,
                primer,
                x,
                y,
                z,
                width * (float) ravines.radiusMultiplier(),
                yaw,
                pitch,
                0,
                0,
                RavineShape.LEGACY_Y_SCALE
            );
        }
    }
}
