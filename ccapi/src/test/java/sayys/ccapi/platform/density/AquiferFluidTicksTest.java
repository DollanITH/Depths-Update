package sayys.ccapi.platform.density;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Field;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.junit.jupiter.api.Test;

class AquiferFluidTicksTest {
    @Test
    void waitingFluidSurvivesASaveRoundTrip() throws ReflectiveOperationException {
        long[] positions = {new BlockPos(3, -60, -7).toLong(), new BlockPos(-30_000_000, 319, 29_999_999).toLong()};
        AquiferFluidTicks.Waiting saved = new AquiferFluidTicks.Waiting("test");
        chunks(saved).put(ChunkPos.asLong(-2, 5), positions);

        AquiferFluidTicks.Waiting loaded = new AquiferFluidTicks.Waiting("test");
        loaded.readFromNBT(saved.writeToNBT(new NBTTagCompound()));

        assertEquals(1, chunks(loaded).size());
        assertArrayEquals(positions, chunks(loaded).get(ChunkPos.asLong(-2, 5)));
    }

    @SuppressWarnings("unchecked")
    private static Map<Long, long[]> chunks(AquiferFluidTicks.Waiting waiting) throws ReflectiveOperationException {
        Field field = AquiferFluidTicks.Waiting.class.getDeclaredField("chunks");
        field.setAccessible(true);

        return (Map<Long, long[]>) field.get(waiting);
    }
}
