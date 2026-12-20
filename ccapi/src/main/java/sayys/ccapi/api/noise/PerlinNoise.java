package sayys.ccapi.api.noise;

/**
 * One octave of gradient noise, from {@code -2} to {@code 2}.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.synth.PerlinNoise}: for the same random sequence
 * it returns the same values.</p>
 */
public final class PerlinNoise implements Noise {
    /** The standard deviation of the noise's values, used to normalize sums of octaves. */
    public static final double STANDARD_DEVIATION = 0.2702247831245211;

    private static final float MAX_VALUE = 2.0F;
    private static final int[][] GRADIENTS = {
        {1, 1, 0},
        {-1, 1, 0},
        {1, -1, 0},
        {-1, -1, 0},
        {1, 0, 1},
        {-1, 0, 1},
        {1, 0, -1},
        {-1, 0, -1},
        {0, 1, 1},
        {0, -1, 1},
        {0, 1, -1},
        {0, -1, -1},
        {1, 1, 0},
        {0, -1, 1},
        {-1, 1, 0},
        {0, -1, -1}};
    private static final int GRADIENT_MASK = GRADIENTS.length - 1;
    private static final double ROUND_OFF = 3.3554432E7;
    private static final double HALF_ROUND_OFF = Math.nextDown(1.6777216E7);

    private static final int PERMUTATIONS = 256;
    private static final int PERMUTATION_MASK = PERMUTATIONS - 1;
    private static final float FADE_CUBIC = 10.0F;
    private static final float FADE_QUARTIC = 15.0F;
    private static final float FADE_QUINTIC = 6.0F;

    private final byte[] permutations = new byte[PERMUTATIONS];
    private final double offsetX;
    private final double offsetY;
    private final double offsetZ;

    /** Creates an octave, drawing its offsets and permutation table from a source. */
    public PerlinNoise(RandomSource random) {
        this.offsetX = random.nextDouble() * PERMUTATIONS;
        this.offsetY = random.nextDouble() * PERMUTATIONS;
        this.offsetZ = random.nextDouble() * PERMUTATIONS;

        for (int i = 0; i < PERMUTATIONS; i++) {
            this.permutations[i] = (byte) i;
        }

        for (int i = 0; i < PERMUTATIONS; i++) {
            int offset = random.nextInt(PERMUTATIONS - i);
            byte swapped = this.permutations[i];
            this.permutations[i] = this.permutations[offset + i];
            this.permutations[offset + i] = swapped;
        }
    }

    @Override
    public float get(double x, double z) {
        return this.get(wrap(x), 0.0, wrap(z));
    }

    @Override
    public float get(double x, double y, double z) {
        double shiftedX = wrap(x) + this.offsetX;
        double shiftedY = wrap(y) + this.offsetY;
        double shiftedZ = wrap(z) + this.offsetZ;
        int floorX = (int) Math.floor(shiftedX);
        int floorY = (int) Math.floor(shiftedY);
        int floorZ = (int) Math.floor(shiftedZ);

        return this.sampleAndLerp(
            floorX,
            floorY,
            floorZ,
            (float) (shiftedX - floorX),
            (float) (shiftedY - floorY),
            (float) (shiftedZ - floorZ)
        );
    }

    @Override
    public float maxValue() {
        return MAX_VALUE;
    }

    private int permute(int index) {
        return this.permutations[index & PERMUTATION_MASK] & PERMUTATION_MASK;
    }

    private float sampleAndLerp(int x, int y, int z, float relativeX, float relativeY, float relativeZ) {
        int hashX = this.permute(x);
        int hashNextX = this.permute(x + 1);
        int xy00 = this.permute(hashX + y);
        int xy01 = this.permute(hashX + y + 1);
        int xy10 = this.permute(hashNextX + y);
        int xy11 = this.permute(hashNextX + y + 1);
        float d000 = gradDot(this.permute(xy00 + z), relativeX, relativeY, relativeZ);
        float d100 = gradDot(this.permute(xy10 + z), relativeX - 1.0F, relativeY, relativeZ);
        float d010 = gradDot(this.permute(xy01 + z), relativeX, relativeY - 1.0F, relativeZ);
        float d110 = gradDot(this.permute(xy11 + z), relativeX - 1.0F, relativeY - 1.0F, relativeZ);
        float d001 = gradDot(this.permute(xy00 + z + 1), relativeX, relativeY, relativeZ - 1.0F);
        float d101 = gradDot(this.permute(xy10 + z + 1), relativeX - 1.0F, relativeY, relativeZ - 1.0F);
        float d011 = gradDot(this.permute(xy01 + z + 1), relativeX, relativeY - 1.0F, relativeZ - 1.0F);
        float d111 = gradDot(this.permute(xy11 + z + 1), relativeX - 1.0F, relativeY - 1.0F, relativeZ - 1.0F);
        float alphaX = smoothstep(relativeX);
        float alphaY = smoothstep(relativeY);
        float alphaZ = smoothstep(relativeZ);

        return lerp(
            alphaZ,
            lerp(alphaY, lerp(alphaX, d000, d100), lerp(alphaX, d010, d110)),
            lerp(alphaY, lerp(alphaX, d001, d101), lerp(alphaX, d011, d111))
        );
    }

    private static float gradDot(int hash, float x, float y, float z) {
        int[] gradient = GRADIENTS[hash & GRADIENT_MASK];

        return gradient[0] * x + gradient[1] * y + gradient[2] * z;
    }

    private static float smoothstep(float x) {
        return x * x * x * (x * (x * FADE_QUINTIC - FADE_QUARTIC) + FADE_CUBIC);
    }

    private static float lerp(float alpha, float from, float to) {
        return from + alpha * (to - from);
    }

    private static double wrap(double x) {
        return x >= -HALF_ROUND_OFF && x < HALF_ROUND_OFF ? x : x - Math.floor(x / ROUND_OFF + 0.5) * ROUND_OFF;
    }
}
