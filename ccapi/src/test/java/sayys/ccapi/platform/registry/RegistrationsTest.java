package sayys.ccapi.platform.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.carver.CarvingGuards;
import sayys.ccapi.api.generation.BaseStone;
import sayys.ccapi.api.generation.PrimerProcessors;
import sayys.ccapi.api.material.MaterialRule;
import sayys.ccapi.api.material.MaterialRules;
import sayys.ccapi.api.placement.FeatureScope;
import sayys.ccapi.api.policy.PolicyKeys;

class RegistrationsTest {
    private static final String NAMESPACE = "registrationstest";

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(NAMESPACE, path);
    }

    @Test
    void everyRegistrationShowsItsOwnerScopeAndSettings() {
        PrimerProcessors.register(
            id("rivers"),
            PrimerProcessors.Phase.CARVERS,
            Dimensions.of(0, -1),
            PrimerProcessors.Height.EVERY_HEIGHT,
            (context, primer) -> {}
        );
        CarvingGuards.register(id("rivers"), Dimensions.worldTypes("default"), (world, chunkX, chunkZ, marks) -> {});
        MaterialRules.register(
            id("slate"),
            MaterialRules.Stage.STRATA,
            MaterialRule.block(Blocks.STONE.getDefaultState()),
            Dimensions.all()
        );
        BaseStone.register(id("slate"), state -> false);

        List<Registrations.Registration> ours = Registrations.all()
            .stream()
            .filter(registration -> registration.owner().equals(NAMESPACE))
            .toList();

        assertEquals(
            List.of(
                Registrations.Kind.MATERIAL_RULE,
                Registrations.Kind.PRIMER_PROCESSOR,
                Registrations.Kind.CARVING_GUARD,
                Registrations.Kind.BASE_STONE
            ),
            ours.stream().map(Registrations.Registration::kind).toList()
        );

        Registrations.Registration processor = ours.get(1);
        assertEquals("dimensions -1, 0, at every height", processor.scope());
        assertEquals("phase=CARVERS height=EVERY_HEIGHT", processor.details());
        assertEquals(List.of(PolicyKeys.processorEnabled(id("rivers"))), processor.keys());
        assertEquals(
            "The primer processor registrationstest:rivers, registered by registrationstest for dimensions -1, 0, at "
                + "every height.",
            processor.describe()
        );

        assertEquals("world type default", ours.get(2).scope());
        assertEquals(List.of(PolicyKeys.materialEnabled(id("slate"))), ours.get(0).keys());
        assertEquals("all dimensions", ours.get(3).scope());
        assertTrue(ours.get(3).keys().isEmpty());

        assertEquals(processor, Registrations.of(PolicyKeys.processorEnabled(id("rivers"))).orElseThrow());
        assertTrue(Registrations.of(PolicyKeys.SEA_LEVEL).isEmpty());
    }

    @Test
    void aFeatureScopePrintsItsBiomesWhenItCan() {
        assertEquals("dimension 0", FeatureScope.dimensions(0).toString());
        assertEquals(
            "dimension 0, biomes minecraft:plains",
            FeatureScope.dimensions(0).inBiomes(Biomes.PLAINS).toString()
        );
        assertEquals("dimension 0, some biomes", FeatureScope.dimensions(0).withBiomes(biome -> true).toString());
    }
}
