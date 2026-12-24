package thaumicenergistics.client.gui.theme;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

/** A plain button with an icon. */
public class ThemedIconButton extends GuiButton {

    private final TerminalIcon icon;
    private final int accent;

    public ThemedIconButton(int id, int x, int y, TerminalIcon icon, int accent) {
        super(id, x, y, 16, 16, "");
        this.icon = icon;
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
        TerminalTheme.drawTile(this.x, this.y, this.enabled, this.hovered);
        int color = this.hovered ? TerminalTheme.TEXT : this.accent;
        TerminalTheme.drawIcon(
                this.icon, this.x, this.y, this.enabled ? color : TerminalTheme.LINE);
        this.mouseDragged(mc, mouseX, mouseY);
    }

    public boolean isHovered() {
        return this.hovered;
    }
}
