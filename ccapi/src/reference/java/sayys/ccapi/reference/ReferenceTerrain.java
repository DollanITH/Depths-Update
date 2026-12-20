package sayys.ccapi.reference;

import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.world.World;
import net.minecraft.world.gen.NoiseGeneratorPerlin;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.HeightInfo;

/**
 * The height map of a reference world: rolling terrain around the options' base height whose hills reach further the
 * more room the world has above them, so that a world taller than 256 gets peaks above {@code y = 255}. Computed from
 * the seed alone, so it doubles as the generator's surface estimate.
 */
public final class ReferenceTerrain {
    private static final Map<World, ReferenceTerrain> TERRAINS = new WeakHashMap<>();
    private static final int OCTAVES = 4;
    /** The share of the room above the base the highest hills fill. */
    private static final double HILL_ROOM_SHARE = 0.9;
    /** The blocks of one cycle of the noise's largest octave. */
    private static final double HORIZONTAL_SCALE = 128.0;
    /** About the largest sum of the octaves, which scales the noise to -1..1. */
    private static final double NOISE_RANGE = 1.9;
    private static final double HILL_STEEPNESS = 1.8;
    private static final double HILL_CURVE = 1.5;
    private static final double VALLEY_DEPTH = 24.0;

    private final NoiseGeneratorPerlin noise;
    private final HeightInfo height;
    private final int base;
    private final double amplitude;

    private ReferenceTerrain(World world) {
        this.noise = new NoiseGeneratorPerlin(new Random(world.getSeed()), OCTAVES);
        this.height = CCAPI.getHeightInfo(world);
        this.base = ReferenceOptions.parse(world.getWorldInfo().getGeneratorOptions())
            .base()
            .resolveY(this.height, CCAPI.getUnderground(world).seaLevel());
        this.amplitude = (this.height.maxY() - this.base) * HILL_ROOM_SHARE;
    }

    /**
     * Returns the height map of a world.
     *
     * @param world the world
     * @return the height map
     */
    public static synchronized ReferenceTerrain of(World world) {
        return TERRAINS.computeIfAbsent(world, ReferenceTerrain::new);
    }

    /**
     * Returns the Y of the top stone block of a column.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the Y
     */
    public int heightAt(int x, int z) {
        // Most values lie within half of the range; hills rise higher than valleys sink.
        double value = this.noise.getValue(x / HORIZONTAL_SCALE, z / HORIZONTAL_SCALE) / NOISE_RANGE;
        double hill = Math.min(1.0, value * HILL_STEEPNESS);
        double shaped = value > 0 ? Math.pow(hill, HILL_CURVE) * this.amplitude : value * VALLEY_DEPTH;

        return this.height.clamp(this.base + (int) shaped);
    }
}
