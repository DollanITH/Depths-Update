package sayys.ccapi.platform.biome;

import java.util.List;
import java.util.stream.Stream;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.BiomeOverlay;
import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.api.biome.ChunkTerrain;
import sayys.ccapi.platform.registry.Registries;

/** A dimension's biome source with the registered {@link BiomeOverlay}s over it. */
public final class OverlaidBiomeSource extends BiomeSource {
    private final World world;
    private final BiomeSource wrapped;
    private final List<BiomeOverlay> overlays;

    OverlaidBiomeSource(World world, BiomeSource wrapped, List<BiomeOverlay> overlays) {
        this.world = world;
        this.wrapped = wrapped;
        this.overlays = overlays;
    }

    /**
     * Puts the registered overlays over a source.
     *
     * @param world the world
     * @param source the source
     * @return the source with the overlays, or the source itself without any
     */
    public static BiomeSource wrap(World world, BiomeSource source) {
        List<BiomeOverlay> overlays = Registries.BIOME_OVERLAYS.applying(world);

        return overlays.isEmpty() ? source : new OverlaidBiomeSource(world, source, overlays);
    }

    /** The source the overlays lie over. */
    BiomeSource wrapped() {
        return this.wrapped;
    }

    @Override
    protected Stream<Biome> collectPossibleBiomes() {
        return Stream.concat(
            this.wrapped.possibleBiomes().stream(),
            this.overlays.stream().flatMap(overlay -> overlay.biomes(this.world).stream())
        );
    }

    @Override
    public BiomeResolver createResolver() {
        return this.overlay(this.wrapped.createResolver());
    }

    @Override
    public BiomeResolver createResolverForChunk(
        int minQuartX,
        int minQuartY,
        int minQuartZ,
        int quartSizeX,
        int quartSizeY,
        int quartSizeZ
    ) {
        return this.overlay(
            this.wrapped.createResolverForChunk(minQuartX, minQuartY, minQuartZ, quartSizeX, quartSizeY, quartSizeZ)
        );
    }

    @Override
    public BiomeResolver createResolverForChunk(ChunkTerrain terrain) {
        return this.overlay(this.wrapped.createResolverForChunk(terrain));
    }

    private BiomeResolver overlay(BiomeResolver chosen) {
        return new Resolver(chosen);
    }

    /** Applies the overlays to a resolver, asking them once per chunk, for the last chunk asked about. */
    private final class Resolver implements BiomeResolver {
        private final BiomeResolver chosen;
        private long chunk = Long.MIN_VALUE;
        private BiomeOverlay.@Nullable ChunkOverlay[] chunkOverlays = new BiomeOverlay.ChunkOverlay[0];

        Resolver(BiomeResolver chosen) {
            this.chosen = chosen;
        }

        @Override
        public Biome getNoiseBiome(int quartX, int quartY, int quartZ) {
            Biome biome = this.chosen.getNoiseBiome(quartX, quartY, quartZ);
            BiomeOverlay.@Nullable ChunkOverlay[] overlays = this.forChunk(quartX >> 2, quartZ >> 2);

            for (BiomeOverlay.ChunkOverlay overlay : overlays) {
                if (overlay != null) {
                    Biome replaced = overlay.biomeAt(quartX, quartY, quartZ, biome);

                    if (replaced != null) {
                        biome = replaced;
                    }
                }
            }

            return biome;
        }

        private BiomeOverlay.@Nullable ChunkOverlay[] forChunk(int chunkX, int chunkZ) {
            long key = (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;

            if (key != this.chunk) {
                List<BiomeOverlay> overlays = OverlaidBiomeSource.this.overlays;
                BiomeOverlay.@Nullable ChunkOverlay[] chunkOverlays = new BiomeOverlay.ChunkOverlay[overlays.size()];

                for (int i = 0; i < chunkOverlays.length; i++) {
                    chunkOverlays[i] = overlays.get(i).forChunk(OverlaidBiomeSource.this.world, chunkX, chunkZ);
                }

                this.chunkOverlays = chunkOverlays;
                this.chunk = key;
            }

            return this.chunkOverlays;
        }
    }
}
