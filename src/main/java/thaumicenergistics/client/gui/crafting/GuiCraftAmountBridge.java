package thaumicenergistics.client.gui.crafting;

import appeng.client.gui.MathExpressionParser;
import appeng.client.gui.implementations.GuiCraftAmount;
import appeng.client.gui.widgets.GuiTabButton;
import appeng.core.localization.GuiText;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.mixin.ae2.CraftAmountAccessor;
import thaumicenergistics.network.PacketHandler;
import thaumicenergistics.network.packets.PacketCraftRequest;
import thaumicenergistics.network.packets.PacketOpenGUI;

import java.io.IOException;

/**
 * @author BrockWS
 */
public class GuiCraftAmountBridge extends GuiCraftAmount {

    private final EntityPlayer player;
    private final IThEGuiHost host;

    public GuiCraftAmountBridge(EntityPlayer player, IThEGuiHost host) {
        super(player.inventory, host);
        this.player = player;
        this.host = host;
    }

    @Override
    public void initGui() {
        super.initGui();

        ItemStack icon = host.getRepr();
        if (!icon.isEmpty())
            this.buttonList.add(
                    new GuiTabButton(
                            this.guiLeft + 154,
                            this.guiTop,
                            icon,
                            icon.getDisplayName(),
                            this.itemRender));
    }

    @Override
    protected void actionPerformed(GuiButton btn) throws IOException {
        if (btn.displayString.equals(GuiText.Next.getLocal())
                || btn.displayString.equals(GuiText.Start.getLocal())) {
            PacketHandler.sendToServer(
                    new PacketCraftRequest(getAmountToCraft(), isShiftKeyDown()));
            return;
        }

        String name = host.getRepr().getDisplayName();
        if (btn instanceof GuiTabButton && ((GuiTabButton) btn).getMessage().equals(name)) {
            PacketHandler.sendToServer(new PacketOpenGUI(this.host.getGui(), this.host));
            return;
        }

        super.actionPerformed(btn);
    }

    private int getAmountToCraft() {
        String craftQuantityExpression = ((CraftAmountAccessor) this).getAmountToCraft().getText();
        double resultD = MathExpressionParser.parse(craftQuantityExpression);
        int result;
        if (resultD <= 0 || Double.isNaN(resultD)) {
            result = 1;
        } else {
            result = (int) MathExpressionParser.round(resultD, 0);
        }
        return result;
    }
}
