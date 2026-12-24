package thaumicenergistics.client.gui.theme;

import appeng.client.gui.widgets.GuiImgButton;

import net.minecraft.client.Minecraft;

/** A setting button of AE2 in the look of the terminals. */
public class ThemedSettingButton extends GuiImgButton {

    private final int accent;

    public ThemedSettingButton(int x, int y, Enum<?> setting, Enum<?> value, int accent) {
        super(x, y, setting, value);
        this.accent = accent;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        TerminalIcon icon = TerminalIcon.of(this.getCurrentValue());
        if (icon == null) {
            super.drawButton(mc, mouseX, mouseY, partialTicks);
            return;
        }
        if (!this.visible) return;
        if (this.isHalfSize()) this.width = this.height = 8;
        this.hovered =
                mouseX >= this.x
                        && mouseY >= this.y
                        && mouseX < this.x + this.width
                        && mouseY < this.y + this.height;
        int color = this.hovered ? TerminalTheme.TEXT : this.accent;
        if (this.isHalfSize()) {
            if (this.hovered) color = TerminalTheme.WARNING;
            else color = TerminalTheme.TEXT_DIM;
            TerminalTheme.drawIcon(icon, this.x, this.y, 4, 8, color);
        } else {
            TerminalTheme.drawTile(this.x, this.y, this.enabled, this.hovered);
            TerminalTheme.drawIcon(icon, this.x, this.y, color);
        }
        this.mouseDragged(mc, mouseX, mouseY);
    }
}
