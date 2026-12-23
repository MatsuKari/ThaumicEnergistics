package thaumicenergistics.network.packets;

import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.me.GridAccessException;

import io.netty.buffer.ByteBuf;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.IThreadListener;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import thaumicenergistics.client.gui.GuiHandler;
import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.container.crafting.ContainerCraftAmountBridge;
import thaumicenergistics.container.crafting.ContainerCraftConfirmBridge;
import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.appeng.grid.GridUtil;

import java.util.concurrent.Future;

/**
 * @author BrockWS
 */
public class PacketCraftRequest implements IMessage {

    private int amount;
    private boolean shift;

    public PacketCraftRequest() {}

    public PacketCraftRequest(int amount, boolean shift) {
        this.amount = amount;
        this.shift = shift;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.amount = buf.readInt();
        this.shift = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.amount);
        buf.writeBoolean(this.shift);
    }

    public static class Handler implements IMessageHandler<PacketCraftRequest, IMessage> {
        @Override
        public IMessage onMessage(PacketCraftRequest message, MessageContext ctx) {
            NetHandlerPlayServer handler = ctx.getServerHandler();
            EntityPlayerMP player = handler.player;
            IThreadListener thread = (IThreadListener) player.world;
            thread.addScheduledTask(
                    () -> {
                        if (!(player.openContainer instanceof ContainerCraftAmountBridge)) return;
                        ContainerCraftAmountBridge ca =
                                (ContainerCraftAmountBridge) player.openContainer;
                        if (!(ca.getTarget() instanceof IThEGuiHost) || ca.getItemToCraft() == null)
                            return;
                        IThEGuiHost host = (IThEGuiHost) ca.getTarget();
                        IGridNode node = host.getActionableNode();
                        if (node == null) return; // out of range
                        ca.getItemToCraft().setStackSize(message.amount);
                        Future<ICraftingJob> job = null;

                        try {
                            ICraftingGrid cg = GridUtil.getCraftingGrid(node);
                            job =
                                    cg.beginCraftingJob(
                                            ca.getWorld(),
                                            ca.getGrid(),
                                            ca.getActionSrc(),
                                            ca.getItemToCraft(),
                                            null);
                            GuiHandler.openGUI(ModGUIs.AE2_CRAFT_CONFIRM, player, host);
                            if (player.openContainer instanceof ContainerCraftConfirmBridge) {
                                ContainerCraftConfirmBridge cc =
                                        (ContainerCraftConfirmBridge) player.openContainer;
                                cc.setAutoStart(message.shift);
                                cc.setJob(job);
                                cc.detectAndSendChanges();
                            }
                        } catch (GridAccessException ignored) {
                            if (job != null) job.cancel(true);
                        }
                    });
            return null;
        }
    }
}
