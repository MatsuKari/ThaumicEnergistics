package thaumicenergistics.client.gui.crafting;

import appeng.client.gui.implementations.GuiCraftingStatus;
import appeng.client.gui.widgets.GuiTabButton;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.network.PacketHandler;
import thaumicenergistics.network.packets.PacketOpenGUI;

import java.io.IOException;

/**
 * @author BrockWS
 */
public class GuiCraftingStatusBridge extends GuiCraftingStatus {

    private final IThEGuiHost host;
    private GuiTabButton backButton;

    public GuiCraftingStatusBridge(InventoryPlayer inventoryPlayer, IThEGuiHost host) {
        super(inventoryPlayer, host);
        this.host = host;
        ReflectionHelper.setPrivateValue(GuiCraftingStatus.class, this, host.getRepr(), "myIcon");
    }

    @Override
    public void initGui() {
        super.initGui();
        this.backButton =
                ReflectionHelper.getPrivateValue(GuiCraftingStatus.class, this, "originalGuiBtn");
    }

    @Override
    protected void actionPerformed(GuiButton btn) throws IOException {
        if (btn == this.backButton) {
            PacketHandler.sendToServer(new PacketOpenGUI(this.host.getGui(), this.host));
            return;
        }
        super.actionPerformed(btn);
    }
}
