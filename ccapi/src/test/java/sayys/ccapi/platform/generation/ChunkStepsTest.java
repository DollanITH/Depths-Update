package sayys.ccapi.platform.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import sayys.ccapi.platform.generation.ChunkSteps.After;
import sayys.ccapi.platform.generation.ChunkSteps.Filter;
import sayys.ccapi.platform.generation.ChunkSteps.InNether;
import sayys.ccapi.platform.generation.ChunkSteps.InOverworld;
import sayys.ccapi.platform.generation.ChunkSteps.Processors;

/**
 * The generation steps of a chunk, by generator, profile, height and policy: one named row per kind of generator.
 */
class ChunkStepsTest {
    private static final int NO_MARKS = 0;

    /** A generator without a profile, in a world of vanilla height with vanilla's bedrock. */
    private static ChunkFacts vanillaHeight(GeneratorKind kind) {
        return new ChunkFacts(kind, false, false, false, false, false, false, false, true);
    }

    /** A generator without a profile, in a world that reaches below {@code y = 0} and whose policy fills. */
    private static ChunkFacts deep(GeneratorKind kind) {
        return new ChunkFacts(kind, false, false, false, true, true, false, false, true);
    }

    private static ChunkFacts withProfile(
        ChunkFacts facts,
        boolean fillsDepth,
        boolean placesBedrock,
        boolean runsUnderground
    ) {
        return new ChunkFacts(
            facts.kind(),
            fillsDepth,
            placesBedrock,
            runsUnderground,
            facts.deep(),
            facts.policyFill(),
            facts.floorDiffers(),
            facts.ceilingDiffers(),
            facts.bedrockFilter()
        );
    }

    private static ChunkFacts withBedrock(ChunkFacts facts, boolean floorDiffers, boolean ceilingDiffers) {
        return new ChunkFacts(
            facts.kind(),
            facts.fillsDepth(),
            facts.placesBedrock(),
            facts.runsUnderground(),
            facts.deep(),
            facts.policyFill(),
            floorDiffers,
            ceilingDiffers,
            facts.bedrockFilter()
        );
    }

    @Test
    void vanillaOverworldIsCompletedFromInside() {
        ChunkFacts facts = deep(GeneratorKind.VANILLA_OVERWORLD);

        assertEquals(new InOverworld(true, false, Processors.ALL), ChunkSteps.inVanillaOverworld(facts));
        // Its own floor at y = 0 is dropped; nothing is left for after generation.
        assertEquals(new Filter(true, false), ChunkSteps.whileGenerating(facts));
        assertFalse(ChunkSteps.beforeMapGenerators(facts, NO_MARKS));
        assertEquals(new After(false, Processors.NONE, false), ChunkSteps.afterGenerating(facts, NO_MARKS));
    }

    @Test
    void vanillaOverworldAtVanillaHeightGetsEveryHeightProcessorsAndThePolicysFloor() {
        ChunkFacts facts = vanillaHeight(GeneratorKind.VANILLA_OVERWORLD);

        assertEquals(new InOverworld(false, false, Processors.EVERY_HEIGHT), ChunkSteps.inVanillaOverworld(facts));
        assertFalse(ChunkSteps.whileGenerating(facts).any());

        ChunkFacts otherFloor = withBedrock(facts, true, false);

        assertEquals(new InOverworld(false, true, Processors.EVERY_HEIGHT), ChunkSteps.inVanillaOverworld(otherFloor));
        assertEquals(new Filter(true, false), ChunkSteps.whileGenerating(otherFloor));
    }

    @Test
    void anUnawareGeneratorIsCompletedFromOutside() {
        // A subclass of vanilla's Overworld generator is such a generator too.
        ChunkFacts facts = deep(GeneratorKind.OTHER);

        assertEquals(new InOverworld(false, false, Processors.NONE), ChunkSteps.inVanillaOverworld(facts));
        assertEquals(new Filter(true, false), ChunkSteps.whileGenerating(facts));
        assertTrue(ChunkSteps.beforeMapGenerators(facts, NO_MARKS));
        assertTrue(ChunkSteps.floorWithFill(facts, NO_MARKS));
        // No map generator ran: the fill and the processors come after generation.
        assertEquals(new After(true, Processors.ALL, true), ChunkSteps.afterGenerating(facts, NO_MARKS));
        // A map generator ran: the buffer was filled, with its floor, before the generator's carvers.
        int filled = GenerationMarks.DEPTH_FILL | GenerationMarks.FLOOR;

        assertFalse(ChunkSteps.beforeMapGenerators(facts, filled));
        assertEquals(new After(false, Processors.ALL, true), ChunkSteps.afterGenerating(facts, filled));
    }

    @Test
    void anUnawareGeneratorAtVanillaHeightGetsEveryHeightProcessors() {
        ChunkFacts facts = vanillaHeight(GeneratorKind.OTHER);

        assertFalse(ChunkSteps.whileGenerating(facts).any());
        assertFalse(ChunkSteps.beforeMapGenerators(facts, NO_MARKS));
        assertEquals(new After(false, Processors.EVERY_HEIGHT, false), ChunkSteps.afterGenerating(facts, NO_MARKS));
        // The policy's floor at vanilla height is for vanilla's generators only.
        assertFalse(ChunkSteps.whileGenerating(withBedrock(facts, true, true)).any());
    }

    @Test
    void aProfileKeepsThePartsItDeclares() {
        ChunkFacts unaware = deep(GeneratorKind.OTHER);

        // It generates the depths: nothing is filled, its floor stays, the processors of extended dimensions run.
        ChunkFacts fillsDepth = withProfile(unaware, true, false, false);

        assertFalse(ChunkSteps.fills(fillsDepth));
        assertFalse(ChunkSteps.whileGenerating(fillsDepth).any());
        assertEquals(new After(false, Processors.ALL, true), ChunkSteps.afterGenerating(fillsDepth, NO_MARKS));

        // It places its own floor: the fill adds none and its bedrock is not dropped.
        ChunkFacts placesBedrock = withProfile(unaware, false, true, false);

        assertFalse(ChunkSteps.whileGenerating(placesBedrock).any());
        assertFalse(ChunkSteps.floorWithFill(placesBedrock, NO_MARKS));
        assertTrue(ChunkSteps.afterGenerating(placesBedrock, NO_MARKS).fill());

        // It runs the underground itself: no processors after generation, at either height.
        assertEquals(
            Processors.NONE,
            ChunkSteps.afterGenerating(withProfile(unaware, false, false, true), NO_MARKS).processors()
        );
        assertEquals(
            Processors.NONE,
            ChunkSteps.afterGenerating(withProfile(vanillaHeight(GeneratorKind.OTHER), false, false, true), NO_MARKS)
                .processors()
        );
    }

    @Test
    void aStepTheGeneratorCalledIsNotRunAgain() {
        ChunkFacts facts = deep(GeneratorKind.OTHER);

        assertEquals(Processors.NONE, ChunkSteps.afterGenerating(facts, GenerationMarks.UNDERGROUND).processors());
        assertFalse(ChunkSteps.afterGenerating(facts, GenerationMarks.DEPTH_FILL).fill());
        assertFalse(ChunkSteps.floorWithFill(facts, GenerationMarks.FLOOR));
        assertEquals(
            Processors.NONE,
            ChunkSteps.afterGenerating(vanillaHeight(GeneratorKind.OTHER), GenerationMarks.UNDERGROUND).processors()
        );
    }

    @Test
    void flatAndDebugGeneratorsGetNothing() {
        for (ChunkFacts facts : List.of(
            deep(GeneratorKind.FLAT_OR_DEBUG),
            vanillaHeight(GeneratorKind.FLAT_OR_DEBUG),
            withBedrock(deep(GeneratorKind.FLAT_OR_DEBUG), true, true)
        )) {
            assertFalse(ChunkSteps.whileGenerating(facts).any());
            assertFalse(ChunkSteps.beforeMapGenerators(facts, NO_MARKS));
            assertEquals(new After(false, Processors.NONE, false), ChunkSteps.afterGenerating(facts, NO_MARKS));
            assertEquals(new InOverworld(false, false, Processors.NONE), ChunkSteps.inVanillaOverworld(facts));
        }
    }

    @Test
    void vanillaNetherTakesThePolicysFloorAndCeiling() {
        ChunkFacts vanilla = vanillaHeight(GeneratorKind.VANILLA_NETHER);

        assertEquals(new InNether(false, false), ChunkSteps.inVanillaNether(vanilla));
        assertFalse(ChunkSteps.whileGenerating(vanilla).any());

        ChunkFacts both = withBedrock(vanilla, true, true);

        assertEquals(new InNether(true, true), ChunkSteps.inVanillaNether(both));
        assertEquals(new Filter(true, true), ChunkSteps.whileGenerating(both));

        // A deep Nether is filled like any other generator, and the fill places the floor at the bottom.
        ChunkFacts deepNether = withBedrock(deep(GeneratorKind.VANILLA_NETHER), true, true);

        assertEquals(new InNether(false, true), ChunkSteps.inVanillaNether(deepNether));
        assertEquals(new Filter(true, true), ChunkSteps.whileGenerating(deepNether));
        assertTrue(ChunkSteps.fills(deepNether));
        // Only vanilla's Nether generator itself.
        assertEquals(
            new InNether(false, false),
            ChunkSteps.inVanillaNether(withBedrock(vanillaHeight(GeneratorKind.OTHER), true, true))
        );
    }

    @Test
    void aDeepWorldWhosePolicyDoesNotFillGetsOnlyEveryHeightProcessors() {
        ChunkFacts facts = new ChunkFacts(GeneratorKind.OTHER, false, false, false, true, false, false, false, true);

        assertFalse(ChunkSteps.whileGenerating(facts).any());
        assertEquals(new After(false, Processors.EVERY_HEIGHT, false), ChunkSteps.afterGenerating(facts, NO_MARKS));
    }

    @Test
    void otherModsCarversStartLowerByTheDepthGained() {
        assertEquals(64, ChunkSteps.addedDepth(true, false, -64));
        assertEquals(0, ChunkSteps.addedDepth(true, true, -64));
        assertEquals(0, ChunkSteps.addedDepth(false, false, 0));
    }

    /** The facts with the filter of vanilla's bedrock unavailable (GH-D4a). */
    private static ChunkFacts withoutFilter(ChunkFacts facts) {
        return new ChunkFacts(
            facts.kind(),
            facts.fillsDepth(),
            facts.placesBedrock(),
            facts.runsUnderground(),
            facts.deep(),
            facts.policyFill(),
            facts.floorDiffers(),
            facts.ceilingDiffers(),
            false
        );
    }

    @Test
    void withoutTheFilterThePolicysBedrockIsNotPlacedAtVanillaHeight() {
        // Placed over vanilla's bedrock it would add to it instead of replacing it, so neither floor nor ceiling is placed.
        ChunkFacts overworld = withoutFilter(withBedrock(vanillaHeight(GeneratorKind.VANILLA_OVERWORLD), true, false));

        assertEquals(new InOverworld(false, false, Processors.EVERY_HEIGHT), ChunkSteps.inVanillaOverworld(overworld));
        assertFalse(ChunkSteps.whileGenerating(overworld).any());

        ChunkFacts nether = withoutFilter(withBedrock(vanillaHeight(GeneratorKind.VANILLA_NETHER), true, true));

        assertEquals(new InNether(false, false), ChunkSteps.inVanillaNether(nether));
        assertFalse(ChunkSteps.whileGenerating(nether).any());
    }

    @Test
    void aCalledUndergroundStepRunsOnce() {
        int ran = GenerationMarks.UNDERGROUND;

        // With marks: the call runs unless it ran, whatever the profile; the path after generation sees the mark.
        assertTrue(ChunkSteps.calledUnderground(true, false, NO_MARKS));
        assertTrue(ChunkSteps.calledUnderground(true, true, NO_MARKS));
        assertFalse(ChunkSteps.calledUnderground(true, false, ran));
        // Without: only a profile that runs the underground itself, which the path after generation leaves alone.
        assertTrue(ChunkSteps.calledUnderground(false, true, NO_MARKS));
        assertFalse(ChunkSteps.calledUnderground(false, false, NO_MARKS));
        assertEquals(
            new After(false, Processors.EVERY_HEIGHT, false),
            ChunkSteps.afterGenerating(vanillaHeight(GeneratorKind.OTHER), NO_MARKS)
        );
        assertEquals(
            new After(false, Processors.NONE, false),
            ChunkSteps.afterGenerating(withProfile(vanillaHeight(GeneratorKind.OTHER), false, false, true), NO_MARKS)
        );
    }
}
