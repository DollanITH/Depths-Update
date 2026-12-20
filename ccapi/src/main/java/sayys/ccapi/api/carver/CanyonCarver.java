package sayys.ccapi.api.carver;

import java.util.Objects;
import java.util.Random;

import net.minecraft.util.math.ChunkPos;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.FloatProvider;
import sayys.ccapi.api.placement.HeightProvider;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.core.RavineShape;
import sayys.ccapi.core.TunnelShape;

/**
 * Canyons, as modern vanilla's {@code canyon} carver: one long ravine from a start point, tall and narrow, its width
 * varying from layer to layer.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.carver.CanyonWorldCarver}.</p>
 *
 * @param settings the numbers of the canyon
 */
public record CanyonCarver(Settings settings) implements Carver {
    public CanyonCarver {
        Objects.requireNonNull(settings, "settings");
    }

    @Override
    public float probability() {
        return this.settings.probability();
    }

    @Override
    public HeightProvider height() {
        return this.settings.y();
    }

    @Override
    public CanyonCarver withProbability(float probability) {
        return new CanyonCarver(
            new Settings(probability, this.settings.y(), this.settings.verticalRotation(), this.settings.shape())
        );
    }

    @Override
    public CanyonCarver withHeight(HeightProvider height) {
        return new CanyonCarver(
            new Settings(this.settings.probability(), height, this.settings.verticalRotation(), this.settings.shape())
        );
    }

    @Override
    public void carve(
        WorldGenerationContext context,
        Random random,
        ChunkPos chunk,
        ChunkPos source,
        CarverOutput output
    ) {
        Shape shape = this.settings.shape();
        int maxDistance = (this.range() * 2 - 1) * SectionPos.SECTION_SIZE;
        double x = source.getXStart() + random.nextInt(SectionPos.SECTION_SIZE);
        int y = this.settings.y().sample(random, context);
        double z = source.getZStart() + random.nextInt(SectionPos.SECTION_SIZE);
        float horizontalRotation = random.nextFloat() * ((float) Math.PI * 2.0F);
        float verticalRotation = this.settings.verticalRotation().sample(random);
        double yScale = shape.yScale().sample(random);
        float thickness = shape.thickness().sample(random);
        int distance = (int) (maxDistance * shape.distanceFactor().sample(random));
        this.doCarve(
            context,
            chunk,
            random.nextLong(),
            x,
            y,
            z,
            thickness,
            horizontalRotation,
            verticalRotation,
            distance,
            yScale,
            output
        );
    }

    private void doCarve(
        WorldGenerationContext context,
        ChunkPos chunk,
        long tunnelSeed,
        double x,
        double y,
        double z,
        float thickness,
        float horizontalRotation,
        float verticalRotation,
        int distance,
        double yScale,
        CarverOutput output
    ) {
        Shape shape = this.settings.shape();
        Random random = new Random(tunnelSeed);
        float[] widthFactorPerHeight = this.initWidthFactors(context, random);
        float yawTurn = 0.0F;
        float pitchTurn = 0.0F;

        for (int currentStep = 0; currentStep < distance; currentStep++) {
            double horizontalRadius = TunnelShape.END_RADIUS + CarverMath.sin(
                (float) currentStep * (float) Math.PI / (float) distance
            ) * thickness;
            double verticalRadius = horizontalRadius * yScale;
            horizontalRadius *= shape.horizontalRadiusFactor().sample(random);
            verticalRadius = this.updateVerticalRadius(random, verticalRadius, distance, currentStep);
            float cosPitch = CarverMath.cos(verticalRotation);
            float sinPitch = CarverMath.sin(verticalRotation);
            x += CarverMath.cos(horizontalRotation) * cosPitch;
            y += sinPitch;
            z += CarverMath.sin(horizontalRotation) * cosPitch;
            verticalRotation *= RavineShape.PITCH_KEEP;
            verticalRotation += pitchTurn * RavineShape.TURN_RATE;
            horizontalRotation += yawTurn * RavineShape.TURN_RATE;
            pitchTurn *= RavineShape.PITCH_TURN_KEEP;
            yawTurn *= RavineShape.YAW_TURN_KEEP;
            pitchTurn += TunnelShape.turnJitter(random, TunnelShape.PITCH_TURN_JITTER);
            yawTurn += TunnelShape.turnJitter(random, TunnelShape.YAW_TURN_JITTER);

            if (random.nextInt(TunnelShape.SKIPPED_STEP_CHANCE) != 0) {
                if (!Carver.canReach(chunk, x, z, currentStep, distance, thickness)) {
                    return;
                }

                Carver.carveEllipsoid(
                    chunk,
                    x,
                    y,
                    z,
                    horizontalRadius,
                    verticalRadius,
                    output,
                    (relativeX, relativeY, relativeZ, blockY) -> shouldSkip(
                        context,
                        widthFactorPerHeight,
                        relativeX,
                        relativeY,
                        relativeZ,
                        blockY
                    )
                );
            }
        }
    }

    /** The width of the canyon on each layer of the world, changing every few layers. */
    private float[] initWidthFactors(WorldGenerationContext context, Random random) {
        float[] widthFactorPerHeight = new float[context.height()];
        float widthFactor = 1.0F;

        for (int yIndex = 0; yIndex < widthFactorPerHeight.length; yIndex++) {
            if (yIndex == 0 || random.nextInt(this.settings.shape().widthSmoothness()) == 0) {
                widthFactor = 1.0F + random.nextFloat() * random.nextFloat();
            }

            widthFactorPerHeight[yIndex] = widthFactor * widthFactor;
        }

        return widthFactorPerHeight;
    }

    private double updateVerticalRadius(Random random, double verticalRadius, float distance, float currentStep) {
        Shape shape = this.settings.shape();
        float verticalMultiplier = 1.0F - Math.abs(0.5F - currentStep / distance) * 2.0F;
        float factor = shape.verticalRadiusDefaultFactor() + shape.verticalRadiusCenterFactor() * verticalMultiplier;

        return factor * verticalRadius * (random.nextFloat() * RavineShape.RADIUS_SHARE_RANGE
            + RavineShape.RADIUS_MIN_SHARE);
    }

    private static boolean shouldSkip(
        WorldGenerationContext context,
        float[] widthFactorPerHeight,
        double relativeX,
        double relativeY,
        double relativeZ,
        int y
    ) {
        int yIndex = y - context.minY();

        return (relativeX * relativeX + relativeZ * relativeZ) * widthFactorPerHeight[yIndex - 1] + relativeY
            * relativeY / RavineShape.VERTICAL_SQUASH >= 1.0;
    }

    /**
     * The numbers of a canyon carver, as modern vanilla's {@code CanyonWorldCarver}.
     *
     * @param probability the chance of a chunk to start a canyon
     * @param y the heights canyons start at
     * @param verticalRotation how steeply they start
     * @param shape their shape
     */
    public record Settings(float probability, HeightProvider y, FloatProvider verticalRotation, Shape shape) {
        /** Modern vanilla's {@code canyon}: 1 % of chunks, from {@code y = 10} to {@code 67}. */
        public static final Settings CANYON = new Settings(
            0.01F,
            HeightProvider.uniform(VerticalAnchor.absolute(10), VerticalAnchor.absolute(67)),
            FloatProvider.uniform(-0.125F, 0.125F),
            new Shape(
                FloatProvider.uniform(0.75F, 1.0F),
                FloatProvider.trapezoid(0.0F, 6.0F, 2.0F),
                3,
                FloatProvider.uniform(0.75F, 1.0F),
                1.0F,
                0.0F,
                FloatProvider.constant(3.0F)
            )
        );

        public Settings {
            Objects.requireNonNull(y, "y");
            Objects.requireNonNull(verticalRotation, "verticalRotation");
            Objects.requireNonNull(shape, "shape");

            if (probability < 0.0F || probability > 1.0F) {
                throw new IllegalArgumentException("probability must be from 0 to 1: " + probability);
            }
        }
    }

    /**
     * The shape of a canyon.
     *
     * @param distanceFactor how far it reaches, relative to the carver's range
     * @param thickness how wide it is at its middle
     * @param widthSmoothness how many layers its width keeps on average
     * @param horizontalRadiusFactor how its width varies along it
     * @param verticalRadiusDefaultFactor how tall it is at its ends
     * @param verticalRadiusCenterFactor how much taller it is at its middle
     * @param yScale how tall it is for its width
     */
    public record Shape(
        FloatProvider distanceFactor,
        FloatProvider thickness,
        int widthSmoothness,
        FloatProvider horizontalRadiusFactor,
        float verticalRadiusDefaultFactor,
        float verticalRadiusCenterFactor,
        FloatProvider yScale
    ) {
        public Shape {
            Objects.requireNonNull(distanceFactor, "distanceFactor");
            Objects.requireNonNull(thickness, "thickness");
            Objects.requireNonNull(horizontalRadiusFactor, "horizontalRadiusFactor");
            Objects.requireNonNull(yScale, "yScale");

            if (widthSmoothness < 1) {
                throw new IllegalArgumentException("widthSmoothness must be positive: " + widthSmoothness);
            }
        }
    }
}
