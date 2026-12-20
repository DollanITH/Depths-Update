package sayys.ccapi.platform.command;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import net.minecraft.command.ICommandSender;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.core.biome.CaveBiomeSource;
import sayys.ccapi.platform.density.ClassicSurface;

/**
 * A search for the nearest quart of a cave biome, run on the server thread a few milliseconds per tick, since the
 * surface estimate reads 1.12.2's biome layers, whose caches are not thread-safe: square rings every
 * {@value #STEP} blocks around the origin, each column from below its estimated surface down to the bottom.
 */
final class CaveBiomeSearch {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    static final int STEP = 32;
    private static final int VERTICAL_STEP = 8;
    private static final long BUDGET_NANOS = 10_000_000L;
    private static final List<CaveBiomeSearch> ACTIVE = new ArrayList<>();
    private static boolean listening;

    private final ICommandSender sender;
    private final String name;
    private final CaveBiomeSource layer;
    private final Biome biome;
    private final @Nullable ClassicSurface surface;
    private final int fallbackSurface;
    private final int minY;
    private final BlockPos origin;
    private final int radius;
    private int ring;
    private int[][] perimeter = {{0, 0}};
    private int index;
    private @Nullable BlockPos found;
    private double nearest = Double.MAX_VALUE;

    CaveBiomeSearch(
        ICommandSender sender,
        String name,
        CaveBiomeSource layer,
        Biome biome,
        @Nullable ClassicSurface surface,
        int fallbackSurface,
        int minY,
        BlockPos origin,
        int radius
    ) {
        this.sender = sender;
        this.name = name;
        this.layer = layer;
        this.biome = biome;
        this.surface = surface;
        this.fallbackSurface = fallbackSurface;
        this.minY = minY;
        this.origin = origin;
        this.radius = radius;
    }

    /** Starts the search; it reports to its sender when done. */
    void start() {
        synchronized (ACTIVE) {
            ACTIVE.add(this);

            if (!listening) {
                MinecraftForge.EVENT_BUS.register(CaveBiomeSearch.class);
                listening = true;
            }
        }
    }

    /** Advances the searches still running, within a shared budget per tick. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        long deadline = System.nanoTime() + BUDGET_NANOS;

        synchronized (ACTIVE) {
            for (Iterator<CaveBiomeSearch> searches = ACTIVE.iterator(); searches.hasNext()
                && System.nanoTime() < deadline;) {
                if (searches.next().advance(deadline)) {
                    searches.remove();
                }
            }
        }
    }

    /** Searches until the deadline; reports and returns {@code true} when done. */
    private boolean advance(long deadline) {
        while (System.nanoTime() < deadline) {
            if (this.index == this.perimeter.length) {
                // A ring is complete: the nearest hit on it, if any, is the answer.
                if (this.found != null || this.ring + STEP > this.radius) {
                    this.report();

                    return true;
                }

                this.ring += STEP;
                this.perimeter = perimeter(this.ring);
                this.index = 0;
            }

            int[] offset = this.perimeter[this.index++];
            this.searchColumn(offset[0], offset[1]);
        }

        return false;
    }

    private void searchColumn(int dx, int dz) {
        int x = this.origin.getX() + dx;
        int z = this.origin.getZ() + dz;
        float surfaceY = this.surface == null ? this.fallbackSurface : this.surface.quartSurfaceAt(x, z);

        for (int y = (int) surfaceY - VERTICAL_STEP; y > this.minY; y -= VERTICAL_STEP) {
            CaveBiomeSource.Choice choice = this.layer.explain(
                QuartPos.fromBlock(x),
                QuartPos.fromBlock(y),
                QuartPos.fromBlock(z),
                surfaceY
            );

            if (choice.caveBiome() == this.biome) {
                double distance = (double) dx * dx + (double) dz * dz;

                if (distance < this.nearest) {
                    this.nearest = distance;
                    this.found = new BlockPos(x, y, z);
                }

                return;
            }
        }
    }

    /** The columns of a square ring, every {@value #STEP} blocks. */
    private static int[][] perimeter(int ring) {
        List<int[]> offsets = new ArrayList<>();

        for (int dx = -ring; dx <= ring; dx += STEP) {
            offsets.add(new int[]{dx, -ring});
            offsets.add(new int[]{dx, ring});
        }

        for (int dz = -ring + STEP; dz < ring; dz += STEP) {
            offsets.add(new int[]{-ring, dz});
            offsets.add(new int[]{ring, dz});
        }

        return offsets.toArray(new int[0][]);
    }

    /** Answers the sender, and the server log, which an RCON client reads, since its answer comes later. */
    private void report() {
        BlockPos hit = this.found;
        String answer = hit == null
            ? "No " + this.name + " within " + this.radius + " blocks"
            : String.format(
                Locale.ROOT,
                "%s at %d %d %d, %d blocks away (surface %s)",
                this.name,
                hit.getX(),
                hit.getY(),
                hit.getZ(),
                (int) Math.sqrt(this.nearest),
                this.surface == null ? "assumed at the sea level" : "of vanilla's generator"
            );
        this.sender.sendMessage(new TextComponentString(answer));
        LOGGER.info("Locate: {}", answer);
    }

    /** The world a search runs in, for messages before it starts. */
    static String describe(World world, String name, int radius) {
        return "Searching for "
            + name
            + " within "
            + radius
            + " blocks in dimension "
            + world.provider.getDimension()
            + "...";
    }
}
