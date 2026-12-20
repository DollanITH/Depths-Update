package sayys.ccapi.api.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.init.Bootstrap;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.WorldInfo;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.platform.generation.ChunkSteps;
import sayys.ccapi.platform.registry.PrimerProcessorRegistry;

class PrimerProcessorsTest {
    private static ResourceLocation id(String path) {
        return new ResourceLocation("test", path);
    }

    private static World overworld() {
        Bootstrap.register();
        WorldProviderSurface provider = new WorldProviderSurface();
        provider.setDimension(0);

        return new World(null, new WorldInfo(new net.minecraft.nbt.NBTTagCompound()), provider, new Profiler(), false) {
            @Override
            protected IChunkProvider createChunkProvider() {
                return null;
            }

            @Override
            protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
                return false;
            }
        };
    }

    @Test
    void processorsRunInPhaseOrderByScope() {
        PrimerProcessorRegistry processors = new PrimerProcessorRegistry();
        List<String> calls = new ArrayList<>();
        World world = overworld();
        PrimerContext context = new PrimerContext(
            world,
            0,
            0,
            new sayys.ccapi.core.HeightContext(HeightLayout.VANILLA, -64),
            new Biome[256]
        );

        processors.register(
            id("p1"),
            PrimerProcessors.Phase.CARVERS,
            Dimensions.all(),
            PrimerProcessors.Height.EXTENDED_ONLY,
            (c, primer) -> calls.add("carver 1")
        );
        processors.register(
            id("p2"),
            PrimerProcessors.Phase.STRATA,
            Dimensions.all(),
            PrimerProcessors.Height.EXTENDED_ONLY,
            (c, primer) -> calls.add("strata")
        );
        processors.register(
            id("p3"),
            PrimerProcessors.Phase.CARVERS,
            Dimensions.of(0),
            PrimerProcessors.Height.EVERY_HEIGHT,
            (c, primer) -> calls.add("carver 2")
        );
        processors.register(
            id("p4"),
            PrimerProcessors.Phase.CARVERS,
            Dimensions.of(-1),
            PrimerProcessors.Height.EVERY_HEIGHT,
            (c, primer) -> calls.add("nether")
        );

        processors.run(context, null, true);
        assertEquals(List.of("strata", "carver 1", "carver 2"), calls);

        calls.clear();
        processors.run(context, null, false);
        assertEquals(List.of("carver 2"), calls);
        assertTrue(processors.anyEveryHeight(world));

        // A generator's own underground step at vanilla height runs what is registered for every height, once.
        calls.clear();
        GenerationSteps.underground(processors, context, null, false);
        assertEquals(List.of("carver 2"), calls);

        calls.clear();
        GenerationSteps.underground(processors, context, null, true);
        assertEquals(List.of("strata", "carver 1", "carver 2"), calls);
    }

    @Test
    void processorsAreDueForAllOrForEveryHeightIfOneIsRegistered() {
        PrimerProcessorRegistry processors = new PrimerProcessorRegistry();
        World world = overworld();

        assertTrue(processors.isDue(ChunkSteps.Processors.ALL, world));
        assertFalse(processors.isDue(ChunkSteps.Processors.EVERY_HEIGHT, world));
        assertFalse(processors.isDue(ChunkSteps.Processors.NONE, world));

        processors.register(
            id("p5"),
            PrimerProcessors.Phase.CARVERS,
            Dimensions.of(-1),
            PrimerProcessors.Height.EVERY_HEIGHT,
            (c, primer) -> {}
        );
        assertFalse(processors.isDue(ChunkSteps.Processors.EVERY_HEIGHT, world));

        processors.register(
            id("p6"),
            PrimerProcessors.Phase.CARVERS,
            Dimensions.of(0),
            PrimerProcessors.Height.EVERY_HEIGHT,
            (c, primer) -> {}
        );
        assertTrue(processors.isDue(ChunkSteps.Processors.EVERY_HEIGHT, world));
        assertFalse(processors.isDue(ChunkSteps.Processors.NONE, world));
    }

    @Test
    void anIdIsRegisteredOnce() {
        PrimerProcessorRegistry processors = new PrimerProcessorRegistry();
        processors.register(
            id("once"),
            PrimerProcessors.Phase.STRATA,
            Dimensions.all(),
            PrimerProcessors.Height.EXTENDED_ONLY,
            (c, primer) -> {}
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> processors.register(
                id("once"),
                PrimerProcessors.Phase.CARVERS,
                Dimensions.of(0),
                PrimerProcessors.Height.EVERY_HEIGHT,
                (c, primer) -> {}
            )
        );
        assertEquals("test", processors.registered().get(0).owner());
    }

    @Test
    void registrationClosesBeforeServersLoad() {
        PrimerProcessorRegistry processors = new PrimerProcessorRegistry();
        processors.close();

        assertThrows(
            IllegalStateException.class,
            () -> processors.register(
                id("p7"),
                PrimerProcessors.Phase.STRATA,
                Dimensions.all(),
                PrimerProcessors.Height.EXTENDED_ONLY,
                (c, primer) -> {}
            )
        );
    }
}
