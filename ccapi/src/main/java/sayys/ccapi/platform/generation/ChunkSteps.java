package sayys.ccapi.platform.generation;

/**
 * Decides which generation steps a chunk gets, and when, from {@link ChunkFacts} and the steps that already ran
 * ({@link GenerationMarks}). One method per moment at which a Mixin or a generator stands; each is a function of
 * plain values, so the whole decision is tested without a game.
 *
 * <p>The five ways a chunk is completed, by {@link GeneratorKind} and profile:</p>
 *
 * <ul>
 *   <li>Vanilla's Overworld generator is completed from inside: its depths filled with its terrain, the primer
 *       processors run on its buffer before its carvers ({@link #inVanillaOverworld}).</li>
 *   <li>Any other generator is completed from outside: its bedrock dropped while it generates
 *       ({@link #whileGenerating}), its buffer filled before its first map generator ({@link #beforeMapGenerators}),
 *       the rest on its finished chunk ({@link #afterGenerating}).</li>
 *   <li>A generator with a profile keeps the parts it declares.</li>
 *   <li>A generator that calls the steps itself has them marked, and marked steps are skipped.</li>
 *   <li>Flat and debug generators get nothing.</li>
 * </ul>
 */
public final class ChunkSteps {
    private ChunkSteps() {}

    /** Which primer processors run. */
    public enum Processors {
        /** None. */
        NONE,
        /** Those registered for every height, if any is registered for the world. */
        EVERY_HEIGHT,
        /** All of the world's: those of extended dimensions and those registered for every height. */
        ALL
    }

    /**
     * The bedrock to drop while a generator generates.
     *
     * @param floor whether the bedrock it writes at {@code y = 0} to {@code 4} is dropped
     * @param ceiling whether the bedrock it writes at the Nether's ceiling is dropped
     */
    public record Filter(boolean floor, boolean ceiling) {
        /**
         * Tests whether anything is dropped.
         *
         * @return {@code true} if a floor or a ceiling is
         */
        public boolean any() {
            return this.floor || this.ceiling;
        }
    }

    /**
     * What vanilla's Overworld generator does on its own buffer.
     *
     * @param fillDepths whether its terrain is filled below {@code y = 0}, with the policy's floor
     * @param placeFloor whether the policy's floor replaces vanilla's at {@code y = 0}
     * @param processors the processors that run on the buffer, before its carvers
     */
    public record InOverworld(boolean fillDepths, boolean placeFloor, Processors processors) {}

    /**
     * What vanilla's Nether generator does on its own buffer.
     *
     * @param placeFloor whether the policy's floor replaces vanilla's at {@code y = 0}
     * @param placeCeiling whether the policy's ceiling replaces vanilla's
     */
    public record InNether(boolean placeFloor, boolean placeCeiling) {}

    /**
     * What a finished chunk still gets.
     *
     * @param fill whether it is filled below {@code y = 0}
     * @param processors the processors that run on it
     * @param relight whether its heightmap and sky light are rebuilt even if no processor ran
     */
    public record After(boolean fill, Processors processors, boolean relight) {}

    /**
     * Tests whether chunks of the generator are filled below {@code y = 0} from outside: in a deep world whose policy
     * fills, for a generator that is neither vanilla's Overworld one, which fills itself, nor flat or debug, nor
     * declares that it generates the depths.
     *
     * @param facts the facts
     * @return {@code true} if they are
     */
    public static boolean fills(ChunkFacts facts) {
        return facts.kind() != GeneratorKind.VANILLA_OVERWORLD
            && facts.kind() != GeneratorKind.FLAT_OR_DEBUG
            && !facts.fillsDepth()
            && facts.deep()
            && facts.policyFill();
    }

    /**
     * Decides the bedrock to drop while the generator generates a chunk, so that the policy's can take its place.
     *
     * @param facts the facts
     * @return the filter
     */
    public static Filter whileGenerating(ChunkFacts facts) {
        boolean vanillaOverworld = facts.kind() == GeneratorKind.VANILLA_OVERWORLD;
        boolean vanillaNether = facts.kind() == GeneratorKind.VANILLA_NETHER;
        // At vanilla height vanilla's own bedrock stays unless the policy asks for another floor; so does the floor of
        // a generator that places its own.
        boolean floor = isDeepWorld(facts)
            ? vanillaOverworld || fills(facts) && !facts.placesBedrock()
            : (vanillaOverworld || vanillaNether) && replacesFloor(facts);

        return new Filter(floor, vanillaNether && replacesCeiling(facts));
    }

    /**
     * Decides what vanilla's Overworld generator does on its own buffer. Nothing for any other generator, its
     * subclasses included, which are completed from outside.
     *
     * @param facts the facts
     * @return the steps
     */
    public static InOverworld inVanillaOverworld(ChunkFacts facts) {
        if (facts.kind() != GeneratorKind.VANILLA_OVERWORLD) {
            return new InOverworld(false, false, Processors.NONE);
        }

        return facts.deep()
            ? new InOverworld(true, false, Processors.ALL)
            : new InOverworld(false, replacesFloor(facts), Processors.EVERY_HEIGHT);
    }

    /**
     * Decides what vanilla's Nether generator does on its own buffer. Nothing for any other generator. The floor of
     * a deep Nether is placed with the fill instead.
     *
     * @param facts the facts
     * @return the steps
     */
    public static InNether inVanillaNether(ChunkFacts facts) {
        if (facts.kind() != GeneratorKind.VANILLA_NETHER) {
            return new InNether(false, false);
        }

        return new InNether(!facts.deep() && replacesFloor(facts), replacesCeiling(facts));
    }

    /**
     * Tests whether a primer processor step a generator calls on its own buffer runs
     * ({@code GenerationSteps#underground}), so that the step runs once, by the generator or by the path after
     * generation. With marks, it runs unless it ran already, and the path after generation sees that it ran. Without
     * them, neither can see the other, so only the profile decides: the generator's call runs if its profile says it
     * runs the underground itself, which the path after generation then leaves alone, and is left to that path
     * otherwise.
     *
     * @param marks whether buffers and chunks carry marks ({@code EngineFeature#GENERATION_MARKS})
     * @param runsUnderground whether the generator's profile says it runs the primer processors itself
     * @param marked the steps that ran on the buffer
     * @return {@code true} if the step runs now
     */
    public static boolean calledUnderground(boolean marks, boolean runsUnderground, int marked) {
        return marks ? !has(marked, GenerationMarks.UNDERGROUND) : runsUnderground;
    }

    /** Whether the policy's floor takes the place of vanilla's, which needs vanilla's to be dropped. */
    private static boolean replacesFloor(ChunkFacts facts) {
        return facts.floorDiffers() && facts.bedrockFilter();
    }

    /** Whether the policy's ceiling takes the place of vanilla's, which needs vanilla's to be dropped. */
    private static boolean replacesCeiling(ChunkFacts facts) {
        return facts.ceilingDiffers() && facts.bedrockFilter();
    }

    /**
     * Tests whether a buffer is filled below {@code y = 0} now, before a map generator runs on it, so that the
     * generator's own carvers cut the fill.
     *
     * @param facts the facts
     * @param marks the steps that ran on the buffer
     * @return {@code true} if it is filled
     */
    public static boolean beforeMapGenerators(ChunkFacts facts, int marks) {
        return fills(facts) && !has(marks, GenerationMarks.DEPTH_FILL);
    }

    /**
     * Tests whether a fill also places the policy's bedrock floor: not for a generator that places its own, nor where
     * the floor was placed already.
     *
     * @param facts the facts
     * @param marks the steps that ran on the buffer or chunk being filled
     * @return {@code true} if the fill places the floor
     */
    public static boolean floorWithFill(ChunkFacts facts, int marks) {
        return !facts.placesBedrock() && !has(marks, GenerationMarks.FLOOR);
    }

    /**
     * Decides what a chunk still gets once its generator has returned it.
     *
     * @param facts the facts
     * @param marks the steps that ran on the chunk's buffer
     * @return the steps
     */
    public static After afterGenerating(ChunkFacts facts, int marks) {
        // Vanilla's Overworld generator runs the processors itself, before its carvers, and so does a generator whose
        // profile says so or that ran them already.
        boolean runProcessors = facts.kind() != GeneratorKind.VANILLA_OVERWORLD
            && facts.kind() != GeneratorKind.FLAT_OR_DEBUG
            && !facts.runsUnderground()
            && !has(marks, GenerationMarks.UNDERGROUND);
        boolean fills = fills(facts);

        // A generator that generates the depths itself gets the processors of extended dimensions, as one filled from
        // outside. Any other gets only those registered for every height.
        if (!fills && !(isDeepWorld(facts) && facts.fillsDepth())) {
            return new After(false, runProcessors ? Processors.EVERY_HEIGHT : Processors.NONE, false);
        }

        // A chunk filled before its carvers ran keeps what they carved.
        return new After(
            fills && !has(marks, GenerationMarks.DEPTH_FILL),
            runProcessors ? Processors.ALL : Processors.NONE,
            true
        );
    }

    /**
     * Returns how far below their own range the carvers of other mods start in a world: the depth it gains below
     * {@code y = 0}, unless the generator generates the depths itself and adapts its carvers.
     *
     * @param deep whether the world reaches below {@code y = 0}
     * @param fillsDepth whether the generator's profile says it generates the depths itself
     * @param minY the lowest block of the world
     * @return the depth, {@code 0} where nothing changes
     */
    public static int addedDepth(boolean deep, boolean fillsDepth, int minY) {
        return deep && !fillsDepth ? -minY : 0;
    }

    /** A deep world whose generator is not flat or debug. */
    private static boolean isDeepWorld(ChunkFacts facts) {
        return facts.kind() != GeneratorKind.FLAT_OR_DEBUG && facts.deep();
    }

    private static boolean has(int marks, int mark) {
        return (marks & mark) == mark;
    }
}
