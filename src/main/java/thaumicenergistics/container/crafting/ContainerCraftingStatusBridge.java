package thaumicenergistics.container.crafting;

import appeng.container.implementations.ContainerCraftingStatus;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;

import thaumicenergistics.container.IThEGuiHost;

/**
 * @author BrockWS
 */
public class ContainerCraftingStatusBridge extends ContainerCraftingStatus {

    private final IThEGuiHost host;

    public ContainerCraftingStatusBridge(InventoryPlayer ip, IThEGuiHost host) {
        super(ip, host);
        this.host = host;
    }

    @Override
    public void detectAndSendChanges() {
        EntityPlayer player = this.getPlayerInv().player;
        if (player instanceof EntityPlayerMP && !this.host.tickHost((EntityPlayerMP) player)) {
            this.setValidContainer(false);
            return;
        }
        super.detectAndSendChanges();
    }
}
