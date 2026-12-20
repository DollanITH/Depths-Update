package sayys.ccapi.api.noise;

import java.util.ArrayList;
import java.util.List;

/**
 * A sum of noises, each sampled at its own frequency and scaled by its own amplitude.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.synth.NoiseStack}, which replaced the octave
 * array of the former {@code PerlinNoise}.</p>
 */
public final class NoiseStack implements Noise {
    private final List<Layer> layers;
    private final float maxValue;

    private NoiseStack(List<Layer> layers) {
        this.layers = List.copyOf(layers);
        float maxValue = 0.0F;

        for (Layer layer : this.layers) {
            maxValue += layer.noise().maxValue() * Math.abs(layer.amplitude());
        }

        this.maxValue = maxValue;
    }

    /**
     * Starts an empty stack.
     *
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the layers of this stack.
     *
     * @return the layers, in the order they were added
     */
    public List<Layer> layers() {
        return this.layers;
    }

    @Override
    public float get(double x, double z) {
        float value = 0.0F;

        for (Layer layer : this.layers) {
            value += layer.amplitude() * layer.noise().get(x * layer.frequency(), z * layer.frequency());
        }

        return value;
    }

    @Override
    public float get(double x, double y, double z) {
        float value = 0.0F;

        for (Layer layer : this.layers) {
            double frequency = layer.frequency();
            value += layer.amplitude() * layer.noise().get(x * frequency, y * frequency, z * frequency);
        }

        return value;
    }

    @Override
    public float maxValue() {
        return this.maxValue;
    }

    /**
     * One noise of a stack.
     *
     * @param frequency the factor of its coordinates
     * @param amplitude the factor of its values
     */
    public record Layer(Noise noise, double frequency, float amplitude) {}

    /** Collects the layers of a stack. */
    public static final class Builder {
        private final List<Layer> layers = new ArrayList<>();

        private Builder() {}

        /**
         * Adds a noise.
         *
         * @param frequency the factor of its coordinates
         * @param amplitude the factor of its values
         * @return this builder
         */
        public Builder add(Noise noise, double frequency, float amplitude) {
            this.layers.add(new Layer(noise, frequency, amplitude));

            return this;
        }

        /**
         * Adds every layer of a stack, with their frequencies and amplitudes scaled.
         *
         * @param frequency the factor of the layers' frequencies
         * @param amplitude the factor of the layers' amplitudes
         * @return this builder
         */
        public Builder addStack(NoiseStack stack, double frequency, float amplitude) {
            for (Layer layer : stack.layers) {
                this.layers.add(new Layer(layer.noise(), layer.frequency() * frequency, layer.amplitude() * amplitude));
            }

            return this;
        }

        /** Builds the stack. */
        public NoiseStack build() {
            return new NoiseStack(this.layers);
        }
    }
}
