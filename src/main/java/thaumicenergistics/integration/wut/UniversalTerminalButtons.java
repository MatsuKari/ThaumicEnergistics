package thaumicenergistics.integration.wut;

import appeng.api.AEApi;
import appeng.helpers.WirelessTerminalGuiObject;

import com.circulation.ae2wut.AE2UELWirelessUniversalTerminal;
import com.circulation.ae2wut.client.TooltipButton;
import com.circulation.ae2wut.handler.GuiHandler;

import it.unimi.dsi.fastutil.bytes.Byte2ObjectMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import thaumicenergistics.client.gui.theme.TerminalTheme;
import thaumicenergistics.integration.appeng.grid.ThEWirelessTerminalHost;

import java.util.List;
import java.util.Map;

/** The same buttons the universal terminal adds to the GUIs of AE2. */
@SideOnly(Side.CLIENT)
class UniversalTerminalButtons implements UniversalTerminal.ModeButtons {

    private static final byte TOGGLE = -1;

    private final ThEWirelessTerminalHost host;
    private final Byte2ObjectMap<TooltipButton> modes;
    private final TooltipButton toggle;
    private boolean expanded = false;

    UniversalTerminalButtons(
            ThEWirelessTerminalHost host, int guiLeft, int guiTop, List<GuiButton> buttons) {
        this.host = host;
        this.modes =
                GuiHandler.initGui(
                        guiTop,
                        guiLeft,
                        buttons,
                        ThEUniversalTerminal.getMode(host.getGui()),
                        host.getItemStack());
        byte current = ThEUniversalTerminal.getMode(host.getGui());
        for (Byte2ObjectMap.Entry<TooltipButton> mode : this.modes.byte2ObjectEntrySet()) {
            TooltipButton original = mode.getValue();
            TooltipButton themed = new ThemedModeButton(original, mode.getByteKey(), current);
            buttons.set(buttons.indexOf(original), themed);
            mode.setValue(themed);
        }
        this.toggle = this.modes.remove(TOGGLE);
    }

    @Override
    public boolean onClick(GuiButton button) {
        if (button == this.toggle) {
            this.expanded = !this.expanded;
            for (TooltipButton mode : this.modes.values()) mode.visible = this.expanded;
            return true;
        }
        for (Map.Entry<Byte, TooltipButton> mode : this.modes.entrySet()) {
            if (mode.getValue() != button) continue;
            this.switchTo(mode.getKey());
            return true;
        }
        return false;
    }

    private void switchTo(byte mode) {
        EntityPlayer player = Minecraft.getMinecraft().player;
        ItemStack stack = this.host.getItemStack();
        AE2UELWirelessUniversalTerminal.openWirelessTerminalGui(
                new WirelessTerminalGuiObject(
                        AEApi.instance().registries().wireless().getWirelessTerminalHandler(stack),
                        stack,
                        player,
                        player.world,
                        this.host.getInventorySlot(),
                        this.host.isBaubleSlot() ? 1 : 0,
                        Integer.MIN_VALUE),
                mode);
    }

    /** The button of the universal terminal on the background of our own buttons. */
    private static class ThemedModeButton extends TooltipButton {

        ThemedModeButton(TooltipButton original, byte mode, byte current) {
            super(original.x, original.y, mode, current);
            this.visible = original.visible;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
            this.hovered =
                    mouseX >= this.x
                            && mouseY >= this.y
                            && mouseX < this.x + this.width
                            && mouseY < this.y + this.height;
            super.drawButton(mc, mouseX, mouseY, partialTicks);
        }

        @Override
        protected void draw(String id) {
            if (id.equals("button")) {
                TerminalTheme.drawTile(this.x, this.y, true, this.hovered);
            } else {
                super.draw(id);
            }
        }
    }
}
