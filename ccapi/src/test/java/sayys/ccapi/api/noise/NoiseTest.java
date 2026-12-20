package sayys.ccapi.api.noise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class NoiseTest {
    @Test
    void legacySourceEqualsJavaRandom() {
        RandomSource legacy = RandomSource.legacy(42);
        Random reference = new Random(42);

        for (int i = 0; i < 1000; i++) {
            assertEquals(reference.nextInt(), legacy.nextInt());
            assertEquals(reference.nextInt(i % 300 + 1), legacy.nextInt(i % 300 + 1));
            assertEquals(reference.nextLong(), legacy.nextLong());
            assertEquals(reference.nextFloat(), legacy.nextFloat());
            assertEquals(reference.nextDouble(), legacy.nextDouble());
            assertEquals(reference.nextBoolean(), legacy.nextBoolean());
            // vanilla uses Math, java.util.Random StrictMath: equal up to rounding
            assertEquals(reference.nextGaussian(), legacy.nextGaussian(), 1.0E-12);
        }
    }

    @Test
    void xoroshiroFollowsTheAlgorithm() {
        XoroshiroRandomSource random = new XoroshiroRandomSource(1L, 2L);

        // rotl(s0 + s1, 17) + s0 for the state (1, 2)
        assertEquals((3L << 17) + 1L, random.nextLong());
        assertEquals(0xBF58476D1CE4E5B9L, -4658895280553007687L);
        assertNotEquals(0L, new XoroshiroRandomSource(0L, 0L).nextLong(), "an all-zero state is replaced");
    }

    @Test
    void sourcesAreDeterministicAndBounded() {
        for (RandomSource random : new RandomSource[]{RandomSource.xoroshiro(7), RandomSource.legacy(7)}) {
            RandomSource again = random instanceof XoroshiroRandomSource
                ? RandomSource.xoroshiro(7)
                : RandomSource.legacy(7);

            for (int i = 0; i < 10000; i++) {
                int bound = i % 97 + 1;
                int value = random.nextInt(bound);

                assertEquals(value, again.nextInt(bound));
                assertTrue(value >= 0 && value < bound);

                float fraction = random.nextFloat();
                again.nextFloat();
                assertTrue(fraction >= 0.0F && fraction < 1.0F);
            }

            assertThrows(IllegalArgumentException.class, () -> random.nextInt(0));
        }
    }

    @Test
    void positionalFactoriesDependOnPositionAndNameOnly() {
        PositionalRandomFactory first = RandomSource.xoroshiro(5).forkPositional();
        PositionalRandomFactory second = RandomSource.xoroshiro(5).forkPositional();

        assertEquals(first.at(1, 2, 3).nextLong(), second.at(1, 2, 3).nextLong());
        assertEquals(
            first.fromHashOf("minecraft:temperature").nextLong(),
            second.fromHashOf("minecraft:temperature").nextLong()
        );
        assertNotEquals(first.fromHashOf("a").nextLong(), first.fromHashOf("b").nextLong());
        assertNotEquals(first.at(1, 2, 3).nextLong(), first.at(1, 2, 4).nextLong());
    }

    @Test
    void perlinNoiseIsBoundedAndContinuous() {
        PerlinNoise noise = new PerlinNoise(RandomSource.xoroshiro(3));

        for (int i = 0; i < 2000; i++) {
            double x = i * 0.37;
            double y = i * 0.11;
            double z = -i * 0.29;
            float value = noise.get(x, y, z);

            assertTrue(Math.abs(value) <= noise.maxValue());
            assertTrue(Math.abs(value - noise.get(x + 1.0E-4, y, z)) < 1.0E-2);
        }

        assertEquals(noise.get(4.5, 0.0, -2.25), noise.get(4.5, -2.25));
    }

    @Test
    void normalNoiseHasTheTargetDeviation() {
        NormalNoise definition = NormalNoise.builder()
            .baseOctave(-8)
            .octaveCount(6)
            .baseAmplitude(0.9494731054427978)
            .amplitudeModifiers(1.0, 1.0, 0.0, 0.0, 0.0, 0.0)
            .build();
        Noise noise = definition.create(RandomSource.xoroshiro(11).forkPositional().fromHashOf("minecraft:vegetation"));
        double sum = 0.0;
        double sumOfSquares = 0.0;
        int samples = 0;

        for (int x = 0; x < 200; x++) {
            for (int z = 0; z < 200; z++) {
                double value = noise.get(x * 37.0, z * 37.0);
                sum += value;
                sumOfSquares += value * value;
                samples++;

                assertTrue(Math.abs(value) <= noise.maxValue());
            }
        }

        double mean = sum / samples;
        double deviation = Math.sqrt(sumOfSquares / samples - mean * mean);
        double target = 0.9494731054427978 * NormalNoise.TARGET_DEVIATION;

        assertEquals(0.0, mean, 0.05);
        assertEquals(target, deviation, target * 0.25);
    }

    @Test
    void parityReproducesTheFormerConstruction() {
        int firstOctave = -9;
        double[] amplitudes = {1.0, 1.0, 2.0, 2.0, 2.0, 1.0, 1.0, 1.0, 1.0};
        Noise parity = NormalNoise.createParity(firstOctave, amplitudes)
            .create(RandomSource.xoroshiro(13).forkPositional().fromHashOf("n"));
        RandomSource random = RandomSource.xoroshiro(13).forkPositional().fromHashOf("n");
        PositionalRandomFactory first = random.forkPositional();
        PositionalRandomFactory second = random.forkPositional();
        PerlinNoise[] firstOctaves = new PerlinNoise[amplitudes.length];
        PerlinNoise[] secondOctaves = new PerlinNoise[amplitudes.length];

        for (int i = 0; i < amplitudes.length; i++) {
            firstOctaves[i] = new PerlinNoise(first.fromHashOf("octave_" + (firstOctave + i)));
            secondOctaves[i] = new PerlinNoise(second.fromHashOf("octave_" + (firstOctave + i)));
        }

        // 1.18 to 1.21: valueFactor = 1/6 / expectedDeviation(span), octaves of a PerlinNoise summed with doubling
        // input and halving value factors starting at 2^(n-1) / (2^n - 1).
        double valueFactor = 1.0 / 6.0 / (0.1 * (1.0 + 1.0 / amplitudes.length));

        for (int i = 0; i < 300; i++) {
            double x = i * 13.7;
            double y = i * 3.1 - 40.0;
            double z = -i * 7.3;
            double expected = valueFactor * (octaves(firstOctaves, amplitudes, firstOctave, x, y, z) + octaves(
                secondOctaves,
                amplitudes,
                firstOctave,
                x * 1.0181268882175227,
                y * 1.0181268882175227,
                z * 1.0181268882175227
            ));

            assertEquals(expected, parity.get(x, y, z), 1.0E-4);
        }
    }

    private static double octaves(
        PerlinNoise[] octaves,
        double[] amplitudes,
        int firstOctave,
        double x,
        double y,
        double z
    ) {
        double inputFactor = Math.pow(2.0, firstOctave);
        double valueFactor = Math.pow(2.0, amplitudes.length - 1) / (Math.pow(2.0, amplitudes.length) - 1.0);
        double value = 0.0;

        for (int i = 0; i < octaves.length; i++) {
            value += amplitudes[i] * octaves[i].get(x * inputFactor, y * inputFactor, z * inputFactor) * valueFactor;
            inputFactor *= 2.0;
            valueFactor /= 2.0;
        }

        return value;
    }

    @Test
    void parametersAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> NormalNoise.builder().octaveCount(0).build());
        assertThrows(IllegalArgumentException.class, () -> NormalNoise.builder().baseAmplitude(0.0).build());
        assertThrows(
            IllegalArgumentException.class,
            () -> NormalNoise.builder().octaveCount(3).amplitudeModifiers(1.0).build()
        );
        assertEquals(NormalNoise.createParity(-3, 1.0, 1.0), NormalNoise.createParity(-3, 1.0, 1.0));
    }
}
