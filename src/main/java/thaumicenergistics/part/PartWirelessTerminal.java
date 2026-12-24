package thaumicenergistics.part;

import appeng.api.networking.IGridNode;
import appeng.api.parts.IPartModel;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.IStorageChannel;
import appeng.api.storage.data.IAEStack;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.items.IItemHandler;

import thaumicenergistics.config.AESettings;
import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.integration.appeng.util.ThEConfigManager;
import thaumicenergistics.item.WirelessTerminals;

import javax.annotation.Nonnull;

/**
 * What a wireless terminal looks like to other mods. RandomComplement and AE2 Fluid Crafting reach
 * the network through the part of an open terminal and expect that there always is one, so a
 * wireless terminal hands them this. It is never placed in the world and has no tile.
 */
public class PartWirelessTerminal extends PartSharedTerminal {

    private final IThEGuiHost wireless;

    private PartWirelessTerminal(IThEGuiHost wireless) {
        super(null, wireless.getGui());
        this.wireless = wireless;
    }

    /** The host itself if it is a part, otherwise a stand-in for it. */
    public static PartSharedTerminal of(IThEGuiHost host) {
        return host instanceof PartSharedTerminal
                ? (PartSharedTerminal) host
                : new PartWirelessTerminal(host);
    }

    @Override
    protected AESettings.SUBJECT getAESettingSubject() {
        // Asked for by the super constructor, before there is a host.
        return AESettings.SUBJECT.ARCANE_TERMINAL;
    }

    @Override
    public ThEConfigManager getConfigManager() {
        return this.wireless == null ? super.getConfigManager() : this.wireless.getConfigManager();
    }

    @Override
    public ItemStack getRepr() {
        return WirelessTerminals.getRepresentation(this.gui);
    }

    /** Null while the terminal is out of range. */
    @Override
    public IGridNode getGridNode() {
        return this.wireless.getActionableNode();
    }

    @Nonnull
    @Override
    public IGridNode getActionableNode() {
        return this.wireless.getActionableNode();
    }

    @Override
    public boolean isPowered() {
        return this.wireless.isPowered();
    }

    @Override
    public boolean isActive() {
        return this.wireless.isActive();
    }

    @Override
    public <T extends IAEStack<T>> IMEMonitor<T> getInventory(IStorageChannel<T> channel) {
        return this.wireless.getInventory(channel);
    }

    @Override
    public IItemHandler getInventoryByName(String name) {
        return this.wireless.getInventoryByName(name);
    }

    @Override
    public boolean tickHost(EntityPlayerMP player) {
        return this.wireless.tickHost(player);
    }

    @Override
    public boolean onActivate(EntityPlayer player, EnumHand hand, Vec3d pos) {
        return false;
    }

    @Nonnull
    @Override
    public IPartModel getStaticModels() {
        return new IPartModel() {};
    }
}
