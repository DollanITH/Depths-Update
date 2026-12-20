package sayys.ccapi.api.material;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.density.CompileContext;
import sayys.ccapi.api.density.DensityFunctions;
import sayys.ccapi.api.density.SamplerContext;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.placement.WorldGenerationContext;

class MaterialRuleTest {
    private static final long SEED = 12345L;
    private static final MaterialContext CONTEXT = new MaterialContext(SamplerContext.unbounded(), (x, y, z) -> null);

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static MaterialSetup setup() {
        return new MaterialSetup(SEED, null, new CompileContext(SEED), new WorldGenerationContext(-64, 384, 63));
    }

    @Test
    void theFirstRuleThatAnswersWins() {
        IBlockState granite = Blocks.STONE.getDefaultState()
            .withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE);
        MaterialRule rule = MaterialRule.sequence(
            MaterialRule.ifTrue(MaterialCondition.yAtOrAbove(VerticalAnchor.absolute(10)), MaterialRule.block(granite)),
            MaterialRule.block(Blocks.COBBLESTONE.getDefaultState())
        );
        MaterialRule.Evaluator evaluator = rule.compile(setup());

        assertEquals(granite, evaluator.apply(CONTEXT, 0, 10, 0));
        assertEquals(Blocks.COBBLESTONE.getDefaultState(), evaluator.apply(CONTEXT, 0, 9, 0));
        assertNull(
            MaterialRule.ifTrue(
                MaterialCondition.not(MaterialCondition.yAtOrAbove(VerticalAnchor.bottom())),
                MaterialRule.block(granite)
            ).compile(setup()).apply(CONTEXT, 0, 0, 0)
        );
    }

    @Test
    void theVerticalGradientFallsLinearlyBetweenItsHeights() {
        MaterialCondition.Test gradient = MaterialCondition.verticalGradient(
            new ResourceLocation("minecraft", "deepslate"),
            VerticalAnchor.absolute(0),
            VerticalAnchor.absolute(8)
        ).compile(setup());

        assertTrue(gradient.test(CONTEXT, 5, 0, 7));
        assertFalse(gradient.test(CONTEXT, 5, 8, 7));

        for (int y = 1; y < 8; y++) {
            int hits = 0;

            for (int x = 0; x < 100; x++) {
                for (int z = 0; z < 100; z++) {
                    if (gradient.test(CONTEXT, x, y, z)) {
                        hits++;
                    }
                }
            }

            assertEquals(1.0 - y / 8.0, hits / 10000.0, 0.02, "y " + y);
        }
    }

    @Test
    void oreVeinsChooseOreRawOreAndFiller() {
        IBlockState ore = Blocks.IRON_ORE.getDefaultState();
        IBlockState raw = Blocks.IRON_BLOCK.getDefaultState();
        IBlockState filler = Blocks.GRAVEL.getDefaultState();
        MaterialRule.Evaluator rich = new OreVeinRule(
            ore,
            raw,
            filler,
            0.02F,
            DensityFunctions.constant(1.0F),
            DensityFunctions.constant(1.0F),
            DensityFunctions.constant(-1.0F)
        ).compile(setup());
        MaterialRule.Evaluator gapped = new OreVeinRule(
            ore,
            raw,
            filler,
            0.02F,
            DensityFunctions.constant(1.0F),
            DensityFunctions.constant(1.0F),
            DensityFunctions.constant(1.0F)
        ).compile(setup());
        MaterialRule.Evaluator none = new OreVeinRule(
            ore,
            raw,
            filler,
            0.02F,
            DensityFunctions.constant(0.0F),
            DensityFunctions.constant(1.0F),
            DensityFunctions.constant(-1.0F)
        ).compile(setup());
        int raws = 0;

        for (int x = 0; x < 100; x++) {
            for (int z = 0; z < 100; z++) {
                IBlockState state = rich.apply(CONTEXT, x, -30, z);
                assertTrue(state == ore || state == raw, "ore or raw ore");
                raws += state == raw ? 1 : 0;
                assertEquals(filler, gapped.apply(CONTEXT, x, -30, z));
                assertNull(none.apply(CONTEXT, x, -30, z));
            }
        }

        assertEquals(0.02, raws / 10000.0, 0.006);
    }
}
