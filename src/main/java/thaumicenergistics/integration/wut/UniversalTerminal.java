package thaumicenergistics.integration.wut;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.appeng.grid.ThEWirelessTerminalHost;

import java.util.List;

import javax.annotation.Nullable;

/**
 * The only class outside of this package that knows about the AE2UEL Wireless Universal Terminal.
 * It is safe to use without that mod, in which case nothing is ever a universal terminal.
 */
public final class UniversalTerminal {

    public static final String MOD_ID = "ae2wut";

    /** Implemented by the class that links against the other mod. */
    interface Bridge {
        boolean supports(ItemStack stack, ModGUIs gui);

        @SideOnly(Side.CLIENT)
        ModeButtons createButtons(
                ThEWirelessTerminalHost host, int guiLeft, int guiTop, List<GuiButton> buttons);
    }

    /** The buttons that switch to the other terminals inside the universal terminal. */
    public interface ModeButtons {
        /**
         * @return whether the button was one of these
         */
        boolean onClick(GuiButton button);
    }

    @Nullable private static Bridge bridge;

    private UniversalTerminal() {}

    static void setBridge(Bridge bridge) {
        UniversalTerminal.bridge = bridge;
    }

    /** Whether this is a universal terminal that contains the terminal of the given GUI. */
    public static boolean supports(ItemStack stack, ModGUIs gui) {
        return bridge != null && bridge.supports(stack, gui);
    }

    /**
     * Adds the mode buttons to a GUI. Call it once every other button is in place.
     *
     * @return null if the terminal is not a universal terminal
     */
    @Nullable
    @SideOnly(Side.CLIENT)
    public static ModeButtons createButtons(
            ThEWirelessTerminalHost host, int guiLeft, int guiTop, List<GuiButton> buttons) {
        if (!supports(host.getItemStack(), host.getGui())) return null;
        return bridge.createButtons(host, guiLeft, guiTop, buttons);
    }
}
