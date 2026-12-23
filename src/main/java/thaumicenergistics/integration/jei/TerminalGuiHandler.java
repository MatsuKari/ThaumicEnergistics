package thaumicenergistics.integration.jei;

import mezz.jei.api.gui.IAdvancedGuiHandler;

import thaumicenergistics.client.gui.part.GuiAbstractTerminal;

import java.awt.Rectangle;
import java.util.List;

import javax.annotation.Nonnull;

/** Keeps JEI off the buttons next to a terminal. */
@SuppressWarnings("rawtypes")
public class TerminalGuiHandler implements IAdvancedGuiHandler<GuiAbstractTerminal> {

    @Nonnull
    @Override
    public Class<GuiAbstractTerminal> getGuiContainerClass() {
        return GuiAbstractTerminal.class;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Rectangle> getGuiExtraAreas(@Nonnull GuiAbstractTerminal gui) {
        return gui.getButtonAreas();
    }
}
