package sayys.ccapi.api.carver;

import java.util.Objects;
import java.util.Random;

import net.minecraft.util.math.ChunkPos;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.FloatProvider;
import sayys.ccapi.api.placement.HeightProvider;
import sayys.ccapi.api.placement.IntProvider;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.core.TunnelShape;

/**
 * Tunnels with rooms, as modern vanilla's {@code cave} and {@code cave_extra_underground} carvers: from a start
 * point a few branching tunnels wind outwards, a room sometimes at their start, their floors cut flat.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.carver.CaveWorldCarver}.</p>
 *
 * @param settings the numbers of the tunnels
 */
public record CaveCarver(Settings settings) implements Carver {
    public CaveCarver {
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
    public CaveCarver withProbability(float probability) {
        Settings settings = this.settings;

        return new CaveCarver(
            new Settings(
                probability,
                settings.y(),
                settings.count(),
                settings.thickness(),
                settings.weirdThicknessBias(),
                settings.roomVerticalRadiusMultiplier(),
                settings.horizontalRadiusMultiplier(),
                settings.verticalRadiusMultiplier(),
                settings.startVerticalRadiusMultiplier(),
                settings.floorLevel()
            )
        );
    }

    @Override
    public CaveCarver withHeight(HeightProvider height) {
        Settings settings = this.settings;

        return new CaveCarver(
            new Settings(
                settings.probability(),
                height,
                settings.count(),
                settings.thickness(),
                settings.weirdThicknessBias(),
                settings.roomVerticalRadiusMultiplier(),
                settings.horizontalRadiusMultiplier(),
                settings.verticalRadiusMultiplier(),
                settings.startVerticalRadiusMultiplier(),
                settings.floorLevel()
            )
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
        Settings settings = this.settings;
        int maxDistance = (this.range() * 2 - 1) * SectionPos.SECTION_SIZE;
        int caveCount = settings.count().sample(random);

        for (int cave = 0; cave < caveCount; cave++) {
            double x = source.getXStart() + random.nextInt(SectionPos.SECTION_SIZE);
            double y = settings.y().sample(random, context);
            double z = source.getZStart() + random.nextInt(SectionPos.SECTION_SIZE);
            double horizontalRadiusMultiplier = settings.horizontalRadiusMultiplier().sample(random);
            double verticalRadiusMultiplier = settings.verticalRadiusMultiplier().sample(random);
            double startVerticalRadiusMultiplier = settings.startVerticalRadiusMultiplier().sample(random);
            double floorLevel = settings.floorLevel().sample(random);
            SkipChecker skip = (relativeX, relativeY, relativeZ, worldY) -> shouldSkip(
                relativeX,
                relativeY,
                relativeZ,
                floorLevel
            );
            int tunnels = 1;

            if (random.nextInt(TunnelShape.ROOM_CHANCE) == 0) {
                double yScale = settings.roomVerticalRadiusMultiplier().sample(random);
                float thickness = 1.0F + random.nextFloat() * TunnelShape.ROOM_THICKNESS_RANGE;
                createRoom(chunk, x, y, z, thickness, yScale, output, skip);
                tunnels += random.nextInt(TunnelShape.ROOM_EXTRA_TUNNELS);
            }

            for (int i = 0; i < tunnels; i++) {
                float horizontalRotation = random.nextFloat() * ((float) Math.PI * 2.0F);
                float verticalRotation = (random.nextFloat() - 0.5F) / TunnelShape.START_PITCH_DIVISOR;
                float thickness = this.thickness(random);
                int distance = TunnelShape.length(random, maxDistance);
                createTunnel(
                    chunk,
                    random.nextLong(),
                    x,
                    y,
                    z,
                    horizontalRadiusMultiplier,
                    verticalRadiusMultiplier,
                    thickness,
                    horizontalRotation,
                    verticalRotation,
                    0,
                    distance,
                    startVerticalRadiusMultiplier,
                    output,
                    skip
                );
            }
        }
    }

    private float thickness(Random random) {
        float thickness = this.settings.thickness().sample(random);

        if (this.settings.weirdThicknessBias() && random.nextInt(TunnelShape.WIDE_CHANCE) == 0) {
            thickness *= random.nextFloat() * random.nextFloat() * TunnelShape.WIDE_THICKNESS_RANGE + 1.0F;
        }

        return thickness;
    }

    private static void createRoom(
        ChunkPos chunk,
        double x,
        double y,
        double z,
        float thickness,
        double yScale,
        CarverOutput output,
        SkipChecker skip
    ) {
        double horizontalRadius = TunnelShape.END_RADIUS + CarverMath.sin((float) Math.PI / 2.0F) * thickness;
        double verticalRadius = horizontalRadius * yScale;
        Carver.carveEllipsoid(chunk, x + 1.0, y, z, horizontalRadius, verticalRadius, output, skip);
    }

    private static void createTunnel(
        ChunkPos chunk,
        long tunnelSeed,
        double x,
        double y,
        double z,
        double horizontalRadiusMultiplier,
        double verticalRadiusMultiplier,
        float thickness,
        float horizontalRotation,
        float verticalRotation,
        int step,
        int distance,
        double yScale,
        CarverOutput output,
        SkipChecker skip
    ) {
        Random random = new Random(tunnelSeed);
        int splitStep = TunnelShape.splitStep(random, distance);
        boolean steep = random.nextInt(TunnelShape.STEEP_CHANCE) == 0;
        float yawTurn = 0.0F;
        float pitchTurn = 0.0F;

        for (int currentStep = step; currentStep < distance; currentStep++) {
            double horizontalRadius = TunnelShape.END_RADIUS + CarverMath.sin(
                (float) Math.PI * (float) currentStep / (float) distance
            ) * thickness;
            double verticalRadius = horizontalRadius * yScale;
            float cosX = CarverMath.cos(verticalRotation);
            x += CarverMath.cos(horizontalRotation) * cosX;
            y += CarverMath.sin(verticalRotation);
            z += CarverMath.sin(horizontalRotation) * cosX;
            verticalRotation *= steep ? TunnelShape.STEEP_PITCH_KEEP : TunnelShape.PITCH_KEEP;
            verticalRotation += pitchTurn * TunnelShape.TURN_RATE;
            horizontalRotation += yawTurn * TunnelShape.TURN_RATE;
            pitchTurn *= TunnelShape.PITCH_TURN_KEEP;
            yawTurn *= TunnelShape.YAW_TURN_KEEP;
            pitchTurn += TunnelShape.turnJitter(random, TunnelShape.PITCH_TURN_JITTER);
            yawTurn += TunnelShape.turnJitter(random, TunnelShape.YAW_TURN_JITTER);

            if (currentStep == splitStep && thickness > 1.0F) {
                createTunnel(
                    chunk,
                    random.nextLong(),
                    x,
                    y,
                    z,
                    horizontalRadiusMultiplier,
                    verticalRadiusMultiplier,
                    TunnelShape.branchThickness(random),
                    horizontalRotation - (float) Math.PI / 2.0F,
                    verticalRotation / TunnelShape.BRANCH_PITCH_DIVISOR,
                    currentStep,
                    distance,
                    1.0,
                    output,
                    skip
                );
                createTunnel(
                    chunk,
                    random.nextLong(),
                    x,
                    y,
                    z,
                    horizontalRadiusMultiplier,
                    verticalRadiusMultiplier,
                    TunnelShape.branchThickness(random),
                    horizontalRotation + (float) Math.PI / 2.0F,
                    verticalRotation / TunnelShape.BRANCH_PITCH_DIVISOR,
                    currentStep,
                    distance,
                    1.0,
                    output,
                    skip
                );

                return;
            }

            if (random.nextInt(TunnelShape.SKIPPED_STEP_CHANCE) != 0) {
                if (!Carver.canReach(chunk, x, z, currentStep, distance, thickness)) {
                    return;
                }

                Carver.carveEllipsoid(
                    chunk,
                    x,
                    y,
                    z,
                    horizontalRadius * horizontalRadiusMultiplier,
                    verticalRadius * verticalRadiusMultiplier,
                    output,
                    skip
                );
            }
        }
    }

    /** Below its floor level, or outside its ellipsoid, a block stays. */
    private static boolean shouldSkip(double relativeX, double relativeY, double relativeZ, double floorLevel) {
        return relativeY <= floorLevel || relativeX * relativeX + relativeY * relativeY + relativeZ * relativeZ >= 1.0;
    }

    /**
     * The numbers of a cave carver, as modern vanilla's {@code CaveWorldCarver}.
     *
     * @param probability the chance of a chunk to start caves
     * @param y the heights caves start at
     * @param count how many caves a start chunk has
     * @param thickness the thickness of tunnels
     * @param weirdThicknessBias whether one tunnel in ten is up to four times as thick
     * @param roomVerticalRadiusMultiplier how tall rooms are for their width
     * @param horizontalRadiusMultiplier how wide tunnels are
     * @param verticalRadiusMultiplier how tall tunnels are
     * @param startVerticalRadiusMultiplier how tall tunnels are at their start
     * @param floorLevel where the floor of a tunnel is cut, relative to its vertical radius, from {@code -1} to {@code 1}
     */
    public record Settings(
        float probability,
        HeightProvider y,
        IntProvider count,
        FloatProvider thickness,
        boolean weirdThicknessBias,
        FloatProvider roomVerticalRadiusMultiplier,
        FloatProvider horizontalRadiusMultiplier,
        FloatProvider verticalRadiusMultiplier,
        FloatProvider startVerticalRadiusMultiplier,
        FloatProvider floorLevel
    ) {
        /** Modern vanilla's {@code cave}: 15 % of chunks, from 8 above the bottom to {@code y = 180}. */
        public static final Settings CAVE = vanilla(0.15F, VerticalAnchor.absolute(180));

        /** Modern vanilla's {@code cave_extra_underground}: 7 % of chunks, from 8 above the bottom to {@code y = 47}. */
        public static final Settings CAVE_EXTRA_UNDERGROUND = vanilla(0.07F, VerticalAnchor.absolute(47));

        public Settings {
            Objects.requireNonNull(y, "y");
            Objects.requireNonNull(count, "count");
            Objects.requireNonNull(thickness, "thickness");
            Objects.requireNonNull(roomVerticalRadiusMultiplier, "roomVerticalRadiusMultiplier");
            Objects.requireNonNull(horizontalRadiusMultiplier, "horizontalRadiusMultiplier");
            Objects.requireNonNull(verticalRadiusMultiplier, "verticalRadiusMultiplier");
            Objects.requireNonNull(startVerticalRadiusMultiplier, "startVerticalRadiusMultiplier");
            Objects.requireNonNull(floorLevel, "floorLevel");

            if (probability < 0.0F || probability > 1.0F) {
                throw new IllegalArgumentException("probability must be from 0 to 1: " + probability);
            }
        }

        private static Settings vanilla(float probability, VerticalAnchor top) {
            return new Settings(
                probability,
                HeightProvider.uniform(VerticalAnchor.aboveBottom(8), top),
                IntProvider.veryBiasedToBottom(0, 14),
                FloatProvider.trapezoid(0.0F, 3.0F, 1.0F),
                true,
                FloatProvider.uniform(0.1F, 0.9F),
                FloatProvider.uniform(0.7F, 1.4F),
                FloatProvider.uniform(0.8F, 1.3F),
                FloatProvider.constant(1.0F),
                FloatProvider.uniform(-1.0F, -0.4F)
            );
        }
    }
}
