package thaumicenergistics.item;

import appeng.api.AEApi;
import appeng.api.features.ILocatable;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.util.AEPartLocation;

import baubles.api.BaublesApi;
import baubles.api.cap.IBaublesItemHandler;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

import thaumicenergistics.api.IThELangKey;
import thaumicenergistics.api.ThEApi;
import thaumicenergistics.client.gui.GuiHandler;
import thaumicenergistics.config.AESettings;
import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.appeng.grid.ThEWirelessTerminalHost;
import thaumicenergistics.integration.wut.UniversalTerminal;

import javax.annotation.Nullable;

/** What our own wireless items and the Wireless Universal Terminal have in common. */
public final class WirelessTerminals {

    /** A terminal does not open with less than this, in AE. */
    private static final double MIN_POWER = 0.5;

    private static final ModGUIs[] GUIS = ModGUIs.values();

    private WirelessTerminals() {}

    public static boolean isWirelessTerminal(@Nullable ModGUIs gui) {
        return gui == ModGUIs.WIRELESS_ESSENTIA_TERMINAL
                || gui == ModGUIs.WIRELESS_ARCANE_TERMINAL
                || gui == ModGUIs.WIRELESS_ARCANE_INSCRIBER;
    }

    public static AESettings.SUBJECT getSettingSubject(ModGUIs gui) {
        return gui == ModGUIs.WIRELESS_ESSENTIA_TERMINAL
                ? AESettings.SUBJECT.ESSENTIA_TERMINAL
                : AESettings.SUBJECT.ARCANE_TERMINAL;
    }

    /** The plain item of a terminal, even when it is open as a mode of the universal terminal. */
    public static ItemStack getRepresentation(ModGUIs gui) {
        switch (gui) {
            case WIRELESS_ESSENTIA_TERMINAL:
                return ThEApi.instance()
                        .items()
                        .wirelessEssentiaTerminal()
                        .maybeStack(1)
                        .orElse(ItemStack.EMPTY);
            case WIRELESS_ARCANE_TERMINAL:
                return ThEApi.instance()
                        .items()
                        .wirelessArcaneTerminal()
                        .maybeStack(1)
                        .orElse(ItemStack.EMPTY);
            case WIRELESS_ARCANE_INSCRIBER:
                return ThEApi.instance()
                        .items()
                        .wirelessArcaneInscriber()
                        .maybeStack(1)
                        .orElse(ItemStack.EMPTY);
            default:
                return ItemStack.EMPTY;
        }
    }

    public static ItemStack getStack(EntityPlayer player, int slot, boolean isBauble) {
        if (slot < 0) return ItemStack.EMPTY;
        if (isBauble) {
            IBaublesItemHandler baubles = BaublesApi.getBaublesHandler(player);
            return slot < baubles.getSlots() ? baubles.getStackInSlot(slot) : ItemStack.EMPTY;
        }
        return slot < player.inventory.getSizeInventory()
                ? player.inventory.getStackInSlot(slot)
                : ItemStack.EMPTY;
    }

    /** Whether this item can open that terminal. */
    public static boolean supports(ItemStack stack, ModGUIs gui) {
        if (stack.isEmpty() || !isWirelessTerminal(gui)) return false;
        if (stack.getItem() instanceof ItemWirelessTerminal) {
            return ((ItemWirelessTerminal) stack.getItem()).getGui() == gui;
        }
        return UniversalTerminal.supports(stack, gui);
    }

    @Nullable
    public static ILocatable getLinkedStation(IWirelessTermHandler handler, ItemStack stack) {
        try {
            long key = Long.parseLong(handler.getEncryptionKey(stack));
            return AEApi.instance().registries().locatable().getLocatableBy(key);
        } catch (NumberFormatException e) {
            return null; // not linked
        }
    }

    /**
     * Opens a terminal for the player, or tells them why it cannot be opened. Server side only.
     *
     * @return whether the GUI was requested
     */
    public static boolean open(EntityPlayer player, int slot, boolean isBauble, ModGUIs gui) {
        ItemStack stack = getStack(player, slot, isBauble);
        if (!supports(stack, gui)) return false;
        IWirelessTermHandler handler =
                AEApi.instance().registries().wireless().getWirelessTerminalHandler(stack);
        if (handler == null) return false;

        IThELangKey problem = null;
        if (handler.getEncryptionKey(stack).isEmpty()) {
            problem = ThEApi.instance().lang().deviceNotLinked();
        } else if (getLinkedStation(handler, stack) == null) {
            problem = ThEApi.instance().lang().deviceStationNotFound();
        } else if (!handler.hasPower(player, MIN_POWER, stack)) {
            problem = ThEApi.instance().lang().deviceNotPowered();
        } else {
            ThEWirelessTerminalHost host =
                    ThEWirelessTerminalHost.create(player, slot, isBauble, gui);
            if (host == null || !host.rangeCheck()) {
                problem = ThEApi.instance().lang().deviceOutOfRange();
            }
        }
        if (problem != null) {
            player.sendMessage(new TextComponentTranslation(problem.getUnlocalizedKey()));
            return false;
        }

        GuiHandler.openGUI(gui, player, encodePos(slot, isBauble, gui), AEPartLocation.INTERNAL);
        return true;
    }

    /**
     * A GUI request only carries three integers. For a wireless terminal they are the slot, the
     * inventory and the terminal, the last one so that a sub-GUI knows which terminal it belongs
     * to.
     */
    public static BlockPos encodePos(int slot, boolean isBauble, ModGUIs gui) {
        return new BlockPos(slot, isBauble ? 1 : 0, gui.ordinal());
    }

    /** Inverse of {@link #encodePos}. Null if the request is not (or no longer) valid. */
    @Nullable
    public static ThEWirelessTerminalHost decodeHost(EntityPlayer player, int x, int y, int z) {
        if (z < 0 || z >= GUIS.length) return null;
        return ThEWirelessTerminalHost.create(player, x, y == 1, GUIS[z]);
    }
}
