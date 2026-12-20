package sayys.ccapi.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.WorldInfo;
import org.junit.jupiter.api.Test;

/** Tests {@link Dimensions}: which worlds each form contains, and that the data forms print and compare. */
class DimensionsTest {
    /** A world of the default world type in a dimension. */
    private static World world(int dimension) {
        Bootstrap.register();
        WorldProviderSurface provider = new WorldProviderSurface();
        provider.setDimension(dimension);

        return new World(null, new WorldInfo(new NBTTagCompound()), provider, new Profiler(), false) {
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
    void eachFormContainsItsWorlds() {
        World overworld = world(0);
        World nether = world(-1);

        assertTrue(Dimensions.all().contains(nether));
        assertTrue(Dimensions.of(0).contains(overworld));
        assertFalse(Dimensions.of(0).contains(nether));
        assertTrue(Dimensions.of(0, -1).contains(nether));
        assertTrue(Dimensions.worldTypes("DEFAULT").contains(overworld));
        assertFalse(Dimensions.worldTypes("amplified").contains(overworld));
        assertTrue(Dimensions.matching(world -> world.provider.getDimension() < 0).contains(nether));
        assertFalse(Dimensions.matching(world -> world.provider.getDimension() < 0).contains(overworld));
    }

    @Test
    void theDataFormsPrintAndCompare() {
        assertEquals("all dimensions", Dimensions.all().toString());
        assertEquals("dimension 0", Dimensions.of(0).toString());
        assertEquals("dimensions -1, 0, 1", Dimensions.of(1, 0, -1).toString());
        assertEquals("world types amplified, default", Dimensions.worldTypes("Default", "AMPLIFIED").toString());
        assertEquals("dimensions the mod decides", Dimensions.matching(world -> true).toString());

        assertEquals(Dimensions.of(0, -1), Dimensions.of(-1, 0));
        assertEquals(Dimensions.worldTypes("default"), Dimensions.worldTypes("DEFAULT"));
    }

    @Test
    void aListNamesSomething() {
        assertThrows(IllegalArgumentException.class, Dimensions::of);
        assertThrows(IllegalArgumentException.class, Dimensions::worldTypes);
    }
}
