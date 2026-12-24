package thaumicenergistics.client.gui.theme;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

import org.dv.minecraft.thaumicenergistics.Reference;
import org.lwjgl.opengl.GL11;

/** Colours, textures and animated parts shared by the terminals. */
public final class TerminalTheme {

    public static final ResourceLocation ARCANE = texture("arcane");
    public static final ResourceLocation ESSENTIA = texture("essentia");
    public static final ResourceLocation WIDGETS = texture("widgets");

    /** One accent for each terminal, so that they can be told apart at a glance. */
    public static final int VIOLET = 0xFFA06CFF;

    public static final int CYAN = 0xFF4FD8FF;
    public static final int GOLD = 0xFFE8B656;

    public static final int TEXT = 0xFFECE9F5;
    public static final int TEXT_DIM = 0xFF9D96B0;
    public static final int WARNING = 0xFFFF6B7A;
    public static final int LINE = 0xFF3A3350;
    public static final int FIELD = 0xFF0E0D13;

    /** Width of every terminal. */
    public static final int WIDTH = 201;

    public static final int HEADER_HEIGHT = 17;

    /** Where the part below the rows starts in the textures. */
    private static final int BOTTOM_V = 35;

    private static final int CIRCLE_SIZE = 128;

    private TerminalTheme() {}

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(Reference.MOD_ID, "textures/gui/terminal/" + name + ".png");
    }

    /** The panel of a terminal, stretched to its number of rows. */
    public static void drawPanel(
            ResourceLocation texture, int x, int y, int rows, int bottomHeight, int accent) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GlStateManager.color(1f, 1f, 1f, 1f);
        startBlend();
        drawSprite(x, y, 0, 0, WIDTH, HEADER_HEIGHT);
        for (int i = 0; i < rows; i++)
            drawSprite(x, y + HEADER_HEIGHT + i * 18, 0, HEADER_HEIGHT, WIDTH, 18);
        drawSprite(x, y + HEADER_HEIGHT + rows * 18, 0, BOTTOM_V, WIDTH, bottomHeight);
        drawHeaderLight(x + 2, y + HEADER_HEIGHT - 2, WIDTH - 4, accent);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** A line of light under the header with a spark that travels along it. */
    private static void drawHeaderLight(int x, int y, int width, int accent) {
        drawHorizontalGradient(x, y, width, accent, withAlpha(accent, 0.12f));
        int spark = 26;
        float position = (Minecraft.getSystemTime() % 5000L) / 5000f * (width + 2 * spark) - spark;
        int middle = x + (int) position;
        int left = Math.max(x, middle - spark);
        int right = Math.min(x + width, middle + spark);
        if (left < middle && middle <= x + width)
            drawHorizontalGradient(left, y, middle - left, withAlpha(0xFFFFFFFF, 0f), 0xCCFFFFFF);
        if (right > middle && middle >= x)
            drawHorizontalGradient(middle, y, right - middle, 0xCCFFFFFF, withAlpha(-1, 0f));
    }

    /**
     * The runes beside the player inventory. They pulse one after another while the terminal is
     * connected and turn red when it is not.
     *
     * @param y top of the player inventory
     */
    public static void drawConduit(int x, int y, boolean active, int accent) {
        float time = (Minecraft.getSystemTime() % 2400L) / 2400f * 4f;
        for (int i = 0; i < 4; i++) {
            int centerX = x + 184;
            int centerY = y + 7 + 20 * i + (i == 3 ? 1 : 0);
            float distance = Math.abs(time - i);
            distance = Math.min(distance, 4f - distance);
            float light = active ? 0.55f + 0.45f * Math.max(0f, 1f - distance) : 0.7f;
            int color = withAlpha(active ? accent : WARNING, light);
            Gui.drawRect(centerX, centerY - 2, centerX + 1, centerY + 3, color);
            Gui.drawRect(centerX - 2, centerY, centerX, centerY + 1, color);
            Gui.drawRect(centerX + 1, centerY, centerX + 3, centerY + 1, color);
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** The magic circle around the result, which turns while there is something to craft. */
    public static void drawResult(int slotX, int slotY, boolean ready, int accent) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(WIDGETS);
        startBlend();
        float scale = 32f / CIRCLE_SIZE;
        GlStateManager.pushMatrix();
        GlStateManager.translate(slotX + 8, slotY + 8, 0f);
        if (ready) GlStateManager.rotate((Minecraft.getSystemTime() % 12000L) * 0.03f, 0f, 0f, 1f);
        GlStateManager.scale(scale, scale, 1f);
        setColor(withAlpha(accent, ready ? 0.9f : 0.22f));
        drawSprite(-CIRCLE_SIZE / 2, -CIRCLE_SIZE / 2, 0, 128, CIRCLE_SIZE, CIRCLE_SIZE);
        GlStateManager.popMatrix();
        GlStateManager.color(1f, 1f, 1f, 1f);
        drawSprite(slotX - 1, slotY - 1, 48, 0, 18, 18);
    }

    public static void drawScrollThumb(int x, int y, boolean usable, int accent) {
        int color = usable ? accent : LINE;
        Gui.drawRect(x, y, x + 5, y + 15, withAlpha(color, 0.45f));
        Gui.drawRect(x + 1, y + 1, x + 4, y + 14, color);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public static void drawField(int x, int y, int width, int height, int border) {
        Gui.drawRect(x, y, x + width, y + height, LINE);
        Gui.drawRect(x + 1, y + 1, x + width - 1, y + height - 1, FIELD);
        Gui.drawRect(x, y + height - 1, x + width, y + height, border);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** The background of a 16x16 button. */
    public static void drawTile(int x, int y, boolean enabled, boolean hovered) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(WIDGETS);
        startBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        drawSprite(x, y, !enabled ? 32 : hovered ? 16 : 0, 0, 16, 16);
    }

    public static void drawIcon(TerminalIcon icon, int x, int y, int color) {
        drawIcon(icon, x, y, 0, 16, color);
    }

    /**
     * @param inset how much to leave out at each side of the icon
     */
    public static void drawIcon(TerminalIcon icon, int x, int y, int inset, int size, int color) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(WIDGETS);
        startBlend();
        setColor(color);
        int u = icon.ordinal() % 16 * 16;
        int v = 32 + icon.ordinal() / 16 * 16;
        drawSprite(x, y, u + inset, v + inset, size, size);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public static int withAlpha(int color, float alpha) {
        return (color & 0xFFFFFF) | (int) (alpha * 255f) << 24;
    }

    private static void setColor(int color) {
        GlStateManager.color(
                (color >> 16 & 255) / 255f,
                (color >> 8 & 255) / 255f,
                (color & 255) / 255f,
                (color >>> 24) / 255f);
    }

    private static void startBlend() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
    }

    private static void drawSprite(int x, int y, int u, int v, int width, int height) {
        Gui.drawModalRectWithCustomSizedTexture(x, y, u, v, width, height, 256f, 256f);
    }

    private static void drawHorizontalGradient(int x, int y, int width, int left, int right) {
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        startBlend();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        vertex(buffer, x + width, y, right);
        vertex(buffer, x, y, left);
        vertex(buffer, x, y + 1, left);
        vertex(buffer, x + width, y + 1, right);
        tessellator.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }

    private static void vertex(BufferBuilder buffer, int x, int y, int color) {
        buffer.pos(x, y, 0)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24)
                .endVertex();
    }
}
