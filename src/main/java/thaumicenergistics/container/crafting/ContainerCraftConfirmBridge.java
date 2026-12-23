package thaumicenergistics.container.crafting;

import appeng.container.implementations.ContainerCraftConfirm;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.IThreadListener;

import thaumicenergistics.client.gui.GuiHandler;
import thaumicenergistics.container.IThEGuiHost;

/**
 * @author BrockWS
 * @author Alex811
 */
public class ContainerCraftConfirmBridge extends ContainerCraftConfirm {

    private final IThEGuiHost host;

    public ContainerCraftConfirmBridge(InventoryPlayer ip, IThEGuiHost host) {
        super(ip, host);
        this.host = host;
    }

    @Override
    public void startJob() {
        super.startJob();
        ((IThreadListener) this.host.getHostWorld())
                .addScheduledTask(
                        () ->
                                GuiHandler.openGUI(
                                        this.host.getGui(), this.getPlayerInv().player, this.host));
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
