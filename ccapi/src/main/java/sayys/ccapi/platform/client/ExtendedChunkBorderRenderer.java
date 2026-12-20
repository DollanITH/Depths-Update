package sayys.ccapi.platform.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * The chunk borders of the debug overlay ({@code F3 + G}) over the whole height of the world, as vanilla's
 * {@code DebugRendererChunkBorder} draws them over {@code 0..255}: the corners of the neighbouring chunks, marks along
 * the player's chunk, and its section borders.
 */
@SideOnly(Side.CLIENT)
public final class ExtendedChunkBorderRenderer {
    private static final float THIN_LINE = 1.0F;
    private static final float THICK_LINE = 2.0F;
    private static final int MARK_SPACING = 2;
    private static final LineColor NEIGHBOUR_CORNER = new LineColor(1.0F, 0.0F, 0.0F, 0.5F);
    private static final LineColor MARK = new LineColor(1.0F, 1.0F, 0.0F, 1.0F);
    private static final LineColor SECTION_BORDER = new LineColor(0.25F, 0.25F, 1.0F, 1.0F);

    private ExtendedChunkBorderRenderer() {}

    /**
     * Draws the borders around the player's chunk.
     *
     * @param minecraft the client
     * @param partialTicks the share of the tick passed since the last one
     */
    public static void render(Minecraft minecraft, float partialTicks) {
        HeightContext height = HeightManager.get(minecraft.world);
        int minY = height.minY();
        int maxY = height.topY();
        EntityPlayer player = minecraft.player;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        double cameraX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
        double cameraY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks;
        double cameraZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;
        double bottomY = minY - cameraY;
        double topY = maxY - cameraY;
        double chunkX = SectionPos.sectionToBlockCoord(player.chunkCoordX) - cameraX;
        double chunkZ = SectionPos.sectionToBlockCoord(player.chunkCoordZ) - cameraZ;
        int size = SectionPos.SECTION_SIZE;

        GlStateManager.disableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.glLineWidth(THIN_LINE);
        buffer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);

        for (int x = -size; x <= 2 * size; x += size) {
            for (int z = -size; z <= 2 * size; z += size) {
                verticalLine(buffer, chunkX + x, chunkZ + z, bottomY, topY, NEIGHBOUR_CORNER);
            }
        }

        for (int x = MARK_SPACING; x < size; x += MARK_SPACING) {
            verticalLine(buffer, chunkX + x, chunkZ, bottomY, topY, MARK);
            verticalLine(buffer, chunkX + x, chunkZ + size, bottomY, topY, MARK);
        }

        for (int z = MARK_SPACING; z < size; z += MARK_SPACING) {
            verticalLine(buffer, chunkX, chunkZ + z, bottomY, topY, MARK);
            verticalLine(buffer, chunkX + size, chunkZ + z, bottomY, topY, MARK);
        }

        for (int y = minY; y <= maxY; y += MARK_SPACING) {
            ring(buffer, chunkX, y - cameraY, chunkZ, MARK);
        }

        tessellator.draw();
        GlStateManager.glLineWidth(THICK_LINE);
        buffer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);

        for (int x = 0; x <= size; x += size) {
            for (int z = 0; z <= size; z += size) {
                verticalLine(buffer, chunkX + x, chunkZ + z, bottomY, topY, SECTION_BORDER);
            }
        }

        for (int y = minY; y <= maxY; y += size) {
            ring(buffer, chunkX, y - cameraY, chunkZ, SECTION_BORDER);
        }

        tessellator.draw();
        GlStateManager.glLineWidth(THIN_LINE);
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
    }

    /** A line from the bottom to the top, joined to the strip by invisible vertices at both ends. */
    private static void verticalLine(
        BufferBuilder buffer,
        double x,
        double z,
        double bottomY,
        double topY,
        LineColor color
    ) {
        vertex(buffer, x, bottomY, z, color, 0.0F);
        vertex(buffer, x, bottomY, z, color, color.alpha());
        vertex(buffer, x, topY, z, color, color.alpha());
        vertex(buffer, x, topY, z, color, 0.0F);
    }

    /** A square around the chunk at one height, joined to the strip by invisible vertices at its corner. */
    private static void ring(BufferBuilder buffer, double chunkX, double y, double chunkZ, LineColor color) {
        double size = SectionPos.SECTION_SIZE;
        vertex(buffer, chunkX, y, chunkZ, color, 0.0F);
        vertex(buffer, chunkX, y, chunkZ, color, color.alpha());
        vertex(buffer, chunkX, y, chunkZ + size, color, color.alpha());
        vertex(buffer, chunkX + size, y, chunkZ + size, color, color.alpha());
        vertex(buffer, chunkX + size, y, chunkZ, color, color.alpha());
        vertex(buffer, chunkX, y, chunkZ, color, color.alpha());
        vertex(buffer, chunkX, y, chunkZ, color, 0.0F);
    }

    private static void vertex(BufferBuilder buffer, double x, double y, double z, LineColor color, float alpha) {
        buffer.pos(x, y, z).color(color.red(), color.green(), color.blue(), alpha).endVertex();
    }

    private record LineColor(float red, float green, float blue, float alpha) {}
}
