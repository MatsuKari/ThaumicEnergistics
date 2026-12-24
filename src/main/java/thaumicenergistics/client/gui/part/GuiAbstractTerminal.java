package thaumicenergistics.client.gui.part;

import appeng.api.config.Settings;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.storage.IStorageChannel;
import appeng.api.storage.data.IAEStack;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.inventory.Slot;

import thaumicenergistics.client.gui.GuiConfigurable;
import thaumicenergistics.client.gui.helpers.MERepo;
import thaumicenergistics.client.gui.theme.TerminalTheme;
import thaumicenergistics.client.gui.theme.ThemedSettingButton;
import thaumicenergistics.container.ContainerBaseTerminal;
import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.container.slot.SlotME;
import thaumicenergistics.integration.appeng.grid.ThEWirelessTerminalHost;
import thaumicenergistics.integration.wut.UniversalTerminal;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

/**
 * @author BrockWS
 * @author Alex811
 */
public abstract class GuiAbstractTerminal<T extends IAEStack<T>, C extends IStorageChannel<T>>
        extends GuiConfigurable implements IPowerChannelState {

    private static final int SLOT_HIGHLIGHT = 0x80FFFFFF;

    protected ContainerBaseTerminal container;
    protected MERepo<T> repo;

    /** Only there if the terminal is a mode of the universal terminal. */
    @Nullable private UniversalTerminal.ModeButtons modeButtons;

    public GuiAbstractTerminal(ContainerBaseTerminal container) {
        super(container);
        this.container = container;
    }

    public MERepo<T> getRepo() {
        return this.repo;
    }

    /** The colour that sets this terminal apart from the others. */
    protected int getAccent() {
        return TerminalTheme.VIOLET;
    }

    protected ThemedSettingButton createSettingButton(int row, Settings setting, Enum<?> value) {
        return new ThemedSettingButton(
                this.guiLeft - 18, this.guiTop + 8 + 20 * row, setting, value, this.getAccent());
    }

    /** Vanilla highlights the slot under the mouse in white, which is too bright on dark slots. */
    @Override
    protected void drawGradientRect(
            int left, int top, int right, int bottom, int startColor, int endColor) {
        if (startColor == SLOT_HIGHLIGHT && endColor == SLOT_HIGHLIGHT) {
            startColor = endColor = TerminalTheme.withAlpha(this.getAccent(), 0.4f);
        }
        super.drawGradientRect(left, top, right, bottom, startColor, endColor);
    }

    /** Call it at the end of initGui, the position depends on the other buttons. */
    protected void addModeButtons() {
        IThEGuiHost host = this.container.getHost();
        this.modeButtons =
                host instanceof ThEWirelessTerminalHost
                        ? UniversalTerminal.createButtons(
                                (ThEWirelessTerminalHost) host,
                                this.guiLeft,
                                this.guiTop,
                                this.buttonList)
                        : null;
    }

    /**
     * @return whether the button was one of the mode buttons
     */
    protected boolean handleModeButton(GuiButton button) {
        return this.modeButtons != null && this.modeButtons.onClick(button);
    }

    /** The visible buttons that stick out of the GUI. */
    public List<Rectangle> getButtonAreas() {
        List<Rectangle> areas = new ArrayList<>();
        for (GuiButton button : this.buttonList) {
            if (button.visible && button.x < this.guiLeft) {
                areas.add(new Rectangle(button.x, button.y, button.width, button.height));
            }
        }
        return areas;
    }

    @Override
    public boolean isPowered() {
        return this.container.isPowered();
    }

    @Override
    public boolean isActive() {
        return this.container.isActive();
    }

    @Override
    public void drawSlot(Slot slot) {
        super.drawSlot(slot);
        if (slot instanceof SlotME && !this.isActive())
            drawRect(slot.xPos, slot.yPos, slot.xPos + 16, slot.yPos + 16, 0x66111111);
    }
}
