package thaumicenergistics.client.gui.theme;

import appeng.client.gui.widgets.GuiTabButton;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.RenderItem;

/** Opens the crafting status, inside the header instead of a tab that sticks out of it. */
public class ThemedStatusButton extends GuiTabButton {

    private static final int WIDTH = 18;
    private static final int HEIGHT = 13;

    private final int accent;

    public ThemedStatusButton(int x, int y, String message, RenderItem renderer, int accent) {
        super(x, y, 0, message, renderer);
        this.width = WIDTH;
        this.height = HEIGHT;
        this.accent = accent;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        if (!this.visible) return;
        this.hovered =
                mouseX >= this.x
                        && mouseY >= this.y
                        && mouseX < this.x + this.width
                        && mouseY < this.y + this.height;
        if (this.hovered)
            Gui.drawRect(
                    this.x,
                    this.y,
                    this.x + this.width,
                    this.y + this.height,
                    TerminalTheme.withAlpha(this.accent, 0.35f));
        TerminalTheme.drawIcon(
                TerminalIcon.CRAFTING_STATUS,
                this.x + 1,
                this.y - 1,
                this.hovered ? TerminalTheme.TEXT : this.accent);
        this.mouseDragged(mc, mouseX, mouseY);
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }
}
