package thaumicenergistics.container;

import appeng.api.networking.security.IActionHost;
import appeng.api.util.AEPartLocation;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.items.IItemHandler;

import thaumicenergistics.init.ModGUIs;

/**
 * A terminal that owns a GUI, regardless of whether it is a part placed on a cable or an item held
 * by the player. {@link #getGuiPos()} and {@link #getGuiSide()} are what {@code GuiHandler} needs
 * to find the host again. They are NOT necessarily a position in the world: wireless hosts use the
 * side {@link AEPartLocation#INTERNAL} and store the inventory slot in the position. Anything that
 * happens in the world (vis, sounds) must use {@link #getHostWorld()} and {@link #getHostPos()}.
 */
public interface IThEGuiHost extends IThETerminalHost, IActionHost {

    /** The GUI of the terminal itself, used to return from a sub-GUI such as the craft amount. */
    ModGUIs getGui();

    /** The item shown on the "back to the terminal" tab. */
    ItemStack getRepr();

    BlockPos getGuiPos();

    AEPartLocation getGuiSide();

    World getHostWorld();

    BlockPos getHostPos();

    IItemHandler getInventoryByName(String name);

    /**
     * Called on the server every time the open container syncs.
     *
     * @return false if the terminal can no longer be used and its GUI has to close
     */
    boolean tickHost(EntityPlayerMP player);

    /** Whether the host is an item in the player inventory, which the client knows little about. */
    default boolean isWireless() {
        return false;
    }

    /** A stack inside one of the inventories was edited in place. */
    default void markInventoryDirty() {}

    /** Writes the pending changes, if there are any. */
    default void saveChanges() {}

    /** Index in the player inventory that must not be touched while the GUI is open, or -1. */
    default int getLockedPlayerSlot() {
        return -1;
    }
}
