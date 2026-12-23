package thaumicenergistics.client.gui.crafting;

import appeng.client.gui.implementations.GuiCraftConfirm;
import appeng.core.localization.GuiText;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.entity.player.InventoryPlayer;

import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.network.PacketHandler;
import thaumicenergistics.network.packets.PacketOpenGUI;

import java.io.IOException;
import java.util.Objects;

/**
 * @author BrockWS
 */
public class GuiCraftConfirmBridge extends GuiCraftConfirm {

    private final IThEGuiHost host;

    public GuiCraftConfirmBridge(InventoryPlayer inventoryPlayer, IThEGuiHost host) {
        super(inventoryPlayer, host);
        this.host = host;
    }

    @Override
    public void initGui() {
        super.initGui();
        this.buttonList.removeIf(Objects::isNull);
        this.buttonList.add(
                new GuiButton(
                        0,
                        this.guiLeft + 6,
                        this.guiTop + this.ySize - 25,
                        50,
                        20,
                        GuiText.Cancel.getLocal()));
    }

    @Override
    protected void actionPerformed(GuiButton btn) throws IOException {
        if (btn.displayString.equals(GuiText.Cancel.getLocal())) {
            PacketHandler.sendToServer(new PacketOpenGUI(this.host.getGui(), this.host));
            return;
        }

        super.actionPerformed(btn);

        if (btn.displayString.equals(GuiText.Start.getLocal())) {
            PacketHandler.sendToServer(new PacketOpenGUI(this.host.getGui(), this.host));
        }
    }
}
