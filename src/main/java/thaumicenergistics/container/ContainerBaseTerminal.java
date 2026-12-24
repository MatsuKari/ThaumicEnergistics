package thaumicenergistics.container;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import thaumicenergistics.part.PartBase;
import thaumicenergistics.part.PartWirelessTerminal;
import thaumicenergistics.util.ForgeUtil;

/**
 * Everything a terminal needs whether its host is a part or a wireless item: keeping the host
 * alive, telling the client about its power state and protecting the item it was opened from.
 */
public abstract class ContainerBaseTerminal extends ContainerBaseConfigurable {

    protected final IThEGuiHost host;

    private boolean isValidContainer = true;

    // What the server last told the client. Only used for wireless hosts, parts sync themselves.
    private boolean syncedPowered = true;
    private boolean syncedActive = true;

    public ContainerBaseTerminal(EntityPlayer player, IThEGuiHost host) {
        super(player, host.getConfigManager());
        this.host = host;
    }

    public IThEGuiHost getHost() {
        return this.host;
    }

    /** AE2 Fluid Crafting reaches the network through this. */
    public PartBase getPart() {
        return PartWirelessTerminal.of(this.host);
    }

    /**
     * Server side. Invalidates the container once the host is gone, which makes vanilla close the
     * GUI.
     */
    protected void tickHost() {
        if (this.isValidContainer
                && this.player instanceof EntityPlayerMP
                && !this.host.tickHost((EntityPlayerMP) this.player)) {
            this.setValidContainer(false);
        }
    }

    private boolean usesSyncedState() {
        return ForgeUtil.isClient() && this.host.isWireless();
    }

    public boolean isPowered() {
        return this.usesSyncedState() ? this.syncedPowered : this.host.isPowered();
    }

    public boolean isActive() {
        return this.usesSyncedState() ? this.syncedActive : this.host.isActive();
    }

    public void setSyncedPowerState(boolean powered, boolean active) {
        this.syncedPowered = powered;
        this.syncedActive = active;
    }

    public boolean isValidContainer() {
        return this.isValidContainer;
    }

    public void setValidContainer(boolean validContainer) {
        this.isValidContainer = validContainer;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return this.isValidContainer;
    }

    @Override
    public ItemStack slotClick(int slotID, int dragType, ClickType clickType, EntityPlayer player) {
        if (this.wouldMoveTerminal(slotID, dragType, clickType)) return ItemStack.EMPTY;
        ItemStack result = super.slotClick(slotID, dragType, clickType, player);
        this.saveHost();
        return result;
    }

    @Override
    public void handleJEITransfer(EntityPlayer player, NBTTagCompound tag) {
        super.handleJEITransfer(player, tag);
        this.saveHost();
    }

    @Override
    public void onContainerClosed(EntityPlayer playerIn) {
        super.onContainerClosed(playerIn);
        this.saveHost();
    }

    /**
     * A wireless host writes to the item it was opened from. This has to happen before the player
     * can move, drop or log out with the item, or its contents would be lost or duplicated.
     */
    protected void saveHost() {
        if (ForgeUtil.isServer()) this.host.saveChanges();
    }

    /** The item the GUI was opened from has to stay where it is. */
    private boolean wouldMoveTerminal(int slotID, int dragType, ClickType clickType) {
        int locked = this.host.getLockedPlayerSlot();
        if (locked < 0) return false;
        if (clickType == ClickType.SWAP && dragType == locked) return true;
        if (slotID < this.playerSlotStart || slotID >= this.playerSlotEnd) return false;
        Slot slot = this.inventorySlots.get(slotID);
        return slot.getSlotIndex() == locked;
    }
}
