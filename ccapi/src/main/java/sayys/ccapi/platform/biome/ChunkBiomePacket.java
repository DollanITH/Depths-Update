package sayys.ccapi.platform.biome;

import java.util.List;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;

import sayys.ccapi.core.biome.QuartContainer;

/**
 * Network form of the quart biomes of a chunk, sent in a message of its own after the chunk's full chunk data.
 *
 * <p>A VarInt section count, then per section in height order either a single VarInt biome id or a palette
 * of VarInt biome ids followed by one palette index byte per quart. Numeric ids are those of the Forge
 * registry handshake.</p>
 */
public final class ChunkBiomePacket {
    private static final byte SINGLE = 0;
    private static final byte PALETTED = 1;

    private ChunkBiomePacket() {}

    /**
     * Encodes the quart biomes of a chunk.
     *
     * @param chunk the chunk
     * @return the encoded data, empty without 3D biomes
     */
    public static byte[] encode(Chunk chunk) {
        QuartContainer<Biome>[] sections = ChunkBiomes.sections(chunk);

        if (sections == null) {
            return new byte[0];
        }

        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        buf.writeVarInt(sections.length);

        for (QuartContainer<Biome> section : sections) {
            List<Biome> palette = section.compactPalette();

            if (palette.size() == 1 && section.isComplete()) {
                buf.writeByte(SINGLE);
                buf.writeVarInt(Biome.getIdForBiome(palette.getFirst()));

                continue;
            }

            buf.writeByte(PALETTED);
            buf.writeVarInt(palette.size());
            palette.forEach(biome -> buf.writeVarInt(Biome.getIdForBiome(biome)));

            for (int cell = 0; cell < QuartContainer.SIZE; cell++) {
                Biome biome = section.get(cell);

                buf.writeByte(biome == null ? -1 : palette.indexOf(biome));
            }
        }

        byte[] data = new byte[buf.readableBytes()];
        buf.readBytes(data);

        return data;
    }

    /**
     * Reads the quart biomes of a chunk, then fills any quarts left unset from the 2D biomes.
     *
     * @param chunk the chunk, with its 2D biomes already read
     * @param buf the encoded quarts
     */
    public static void read(Chunk chunk, PacketBuffer buf) {
        QuartContainer<Biome>[] sections = ChunkBiomes.sections(chunk);

        if (sections == null) {
            return;
        }

        if (buf.isReadable() && buf.readVarInt() == sections.length) {
            for (QuartContainer<Biome> section : sections) {
                readSection(section, buf);
            }
        }

        ChunkBiomes.fillUnsetFromColumns(chunk);
    }

    private static void readSection(QuartContainer<Biome> section, PacketBuffer buf) {
        if (buf.readByte() == SINGLE) {
            Biome biome = Biome.getBiome(buf.readVarInt());

            if (biome != null) {
                for (int cell = 0; cell < QuartContainer.SIZE; cell++) {
                    section.set(cell, biome);
                }
            }

            return;
        }

        Biome[] palette = new Biome[buf.readVarInt()];

        for (int i = 0; i < palette.length; i++) {
            palette[i] = Biome.getBiome(buf.readVarInt());
        }

        for (int cell = 0; cell < QuartContainer.SIZE; cell++) {
            int paletteIndex = buf.readByte();

            if (paletteIndex >= 0 && paletteIndex < palette.length && palette[paletteIndex] != null) {
                section.set(cell, palette[paletteIndex]);
            }
        }
    }
}
