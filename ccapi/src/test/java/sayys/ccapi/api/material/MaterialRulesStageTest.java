package sayys.ccapi.api.material;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.Dimensions;

class MaterialRulesStageTest {
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation("stagetest", path);
    }

    @Test
    void rulesRunByStageThenByRegistration() {
        MaterialRule rule = MaterialRule.block(Blocks.STONE.getDefaultState());

        MaterialRules.register(id("deepslate"), MaterialRules.Stage.STRATA, rule, Dimensions.of(0));
        MaterialRules.register(id("sulfur_bands"), MaterialRules.Stage.CAVE_BIOMES, rule, Dimensions.of(0));
        MaterialRules.register(id("copper_vein"), MaterialRules.Stage.ORE_VEINS, rule, Dimensions.of(0));
        MaterialRules.register(id("iron_vein"), MaterialRules.Stage.ORE_VEINS, rule, Dimensions.of(0));
        MaterialRules.register(id("marble_bands"), MaterialRules.Stage.CAVE_BIOMES, rule, Dimensions.of(0));

        List<String> order = MaterialRules.registered()
            .stream()
            .filter(entry -> entry.id().getNamespace().equals("stagetest"))
            .map(entry -> entry.id().getPath())
            .toList();

        assertEquals(List.of("copper_vein", "iron_vein", "sulfur_bands", "marble_bands", "deepslate"), order);
    }
}
