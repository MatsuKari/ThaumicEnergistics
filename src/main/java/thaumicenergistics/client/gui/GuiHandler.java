package thaumicenergistics.client.gui;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.util.AEPartLocation;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

import thaumicenergistics.ThaumicEnergistics;
import thaumicenergistics.client.gui.block.GuiArcaneAssembler;
import thaumicenergistics.client.gui.crafting.GuiCraftAmountBridge;
import thaumicenergistics.client.gui.crafting.GuiCraftConfirmBridge;
import thaumicenergistics.client.gui.crafting.GuiCraftingStatusBridge;
import thaumicenergistics.client.gui.item.GuiKnowledgeCore;
import thaumicenergistics.client.gui.part.*;
import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.container.block.ContainerArcaneAssembler;
import thaumicenergistics.container.crafting.ContainerCraftAmountBridge;
import thaumicenergistics.container.crafting.ContainerCraftConfirmBridge;
import thaumicenergistics.container.crafting.ContainerCraftingStatusBridge;
import thaumicenergistics.container.item.ContainerKnowledgeCore;
import thaumicenergistics.container.part.*;
import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.item.WirelessTerminals;
import thaumicenergistics.part.*;
import thaumicenergistics.tile.TileArcaneAssembler;

import javax.annotation.Nullable;

/**
 * @author BrockWS
 */
public class GuiHandler implements IGuiHandler {

    public static void openGUI(ModGUIs gui, EntityPlayer player) {
        GuiHandler.openGUI(gui, player, (BlockPos) null);
    }

    public static void openGUI(ModGUIs gui, EntityPlayer player, BlockPos pos) {
        GuiHandler.openGUI(gui, player, pos, null);
    }

    /** Opens a GUI that belongs to a terminal, whatever kind of terminal it is. */
    public static void openGUI(ModGUIs gui, EntityPlayer player, IThEGuiHost host) {
        GuiHandler.openGUI(gui, player, host.getGuiPos(), host.getGuiSide());
    }

    public static void openGUI(
            ModGUIs gui, EntityPlayer player, BlockPos pos, AEPartLocation side) {
        if (gui == null) throw new IllegalArgumentException("gui cannot be null!");
        else if (player == null) throw new IllegalArgumentException("player cannot be null!");

        if (pos != null)
            player.openGui(
                    ThaumicEnergistics.INSTANCE,
                    GuiHandler.calculateOrdinal(gui, side),
                    player.getEntityWorld(),
                    pos.getX(),
                    pos.getY(),
                    pos.getZ());
        else
            player.openGui(
                    ThaumicEnergistics.INSTANCE,
                    GuiHandler.calculateOrdinal(gui, side),
                    player.getEntityWorld(),
                    0,
                    0,
                    0);
    }

    public static int calculateOrdinal(ModGUIs gui, AEPartLocation side) {
        if (side == null) side = AEPartLocation.UP;
        return (gui.ordinal() << 4) | side.ordinal();
    }

    public static ModGUIs getGUIFromOrdinal(int ordinal) {
        return ModGUIs.values()[ordinal >> 4];
    }

    public static AEPartLocation getSideFromOrdinal(int ordinal) {
        return AEPartLocation.fromOrdinal(ordinal & 7);
    }

    public static IPart getPartFromWorld(World world, BlockPos pos, AEPartLocation side) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof IPartHost) {
            return ((IPartHost) te).getPart(side);
        }
        return null;
    }

    /**
     * Finds the terminal a GUI belongs to. The position comes from the client and may be anything
     * by the time it is used here, so a request that makes no sense opens nothing.
     */
    @Nullable
    private static IThEGuiHost getHost(
            EntityPlayer player, @Nullable IPart part, int x, int y, int z, AEPartLocation side) {
        if (side != AEPartLocation.INTERNAL) {
            return part instanceof PartSharedTerminal ? (PartSharedTerminal) part : null;
        }
        return WirelessTerminals.decodeHost(player, x, y, z);
    }

    /** Whether a GUI is a terminal, or belongs to one. */
    private static boolean needsHost(ModGUIs gui) {
        switch (gui) {
            case ESSENTIA_TERMINAL:
            case ARCANE_TERMINAL:
            case ARCANE_INSCRIBER:
            case WIRELESS_ESSENTIA_TERMINAL:
            case WIRELESS_ARCANE_TERMINAL:
            case WIRELESS_ARCANE_INSCRIBER:
            case AE2_CRAFT_AMOUNT:
            case AE2_CRAFT_CONFIRM:
            case AE2_CRAFT_STATUS:
                return true;
            default:
                return false;
        }
    }

    /** Whether the terminal has this GUI, or it is one that every terminal can open. */
    private static boolean canOpen(IThEGuiHost host, ModGUIs gui) {
        return host.getGui() == gui
                || gui == ModGUIs.AE2_CRAFT_AMOUNT
                || gui == ModGUIs.AE2_CRAFT_CONFIRM
                || gui == ModGUIs.AE2_CRAFT_STATUS;
    }

    @Nullable
    @Override
    public Object getServerGuiElement(
            int ordinal, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity te = null;
        ModGUIs guiID = GuiHandler.getGUIFromOrdinal(ordinal);
        AEPartLocation side = GuiHandler.getSideFromOrdinal(ordinal);
        BlockPos pos = new BlockPos(x, y, z);
        IPart part = null;
        if (side != AEPartLocation.INTERNAL) { // otherwise it is not a position in the world
            part = GuiHandler.getPartFromWorld(world, pos, side);
            if (part == null) te = world.getTileEntity(pos);
        }
        IThEGuiHost host = GuiHandler.getHost(player, part, x, y, z, side);
        if (GuiHandler.needsHost(guiID) && (host == null || !GuiHandler.canOpen(host, guiID)))
            return null;

        switch (guiID) {
            case ARCANE_ASSEMBLER:
                return new ContainerArcaneAssembler(player, (TileArcaneAssembler) te);
            case ESSENTIA_IMPORT_BUS:
                return new ContainerEssentiaImportBus(player, (PartEssentiaImportBus) part);
            case ESSENTIA_EXPORT_BUS:
                return new ContainerEssentiaExportBus(player, (PartEssentiaExportBus) part);
            case ESSENTIA_STORAGE_BUS:
                return new ContainerEssentiaStorageBus(player, (PartEssentiaStorageBus) part);
            case ESSENTIA_LEVEL_EMITTER:
                return new ContainerEssentiaLevelEmitter(player, (PartEssentiaLevelEmitter) part);
            case ESSENTIA_TERMINAL:
            case WIRELESS_ESSENTIA_TERMINAL:
                return new ContainerEssentiaTerminal(player, host);
            case ARCANE_TERMINAL:
            case WIRELESS_ARCANE_TERMINAL:
                return new ContainerArcaneTerminal(player, host);
            case ARCANE_INSCRIBER:
            case WIRELESS_ARCANE_INSCRIBER:
                return new ContainerArcaneInscriber(player, host);
            case AE2_CRAFT_AMOUNT:
                return new ContainerCraftAmountBridge(player.inventory, host);
            case AE2_CRAFT_CONFIRM:
                return new ContainerCraftConfirmBridge(player.inventory, host);
            case AE2_CRAFT_STATUS:
                return new ContainerCraftingStatusBridge(player.inventory, host);
            case AE2_PRIORITY:
                return new ContainerPriorityBridge(player.inventory, (PartEssentiaStorageBus) part);
            case KNOWLEDGE_CORE_ADD:
            case KNOWLEDGE_CORE_DEL:
            case KNOWLEDGE_CORE_VIEW:
                return new ContainerKnowledgeCore(player, guiID, player.openContainer);
            default:
                return null;
        }
    }

    @Nullable
    @Override
    public Object getClientGuiElement(
            int ordinal, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity te = null;
        ModGUIs guiID = GuiHandler.getGUIFromOrdinal(ordinal);
        AEPartLocation side = GuiHandler.getSideFromOrdinal(ordinal);
        BlockPos pos = new BlockPos(x, y, z);
        IPart part = null;
        if (side != AEPartLocation.INTERNAL) { // otherwise it is not a position in the world
            part = GuiHandler.getPartFromWorld(world, pos, side);
            if (part == null) te = world.getTileEntity(pos);
        }
        IThEGuiHost host = GuiHandler.getHost(player, part, x, y, z, side);
        if (GuiHandler.needsHost(guiID) && (host == null || !GuiHandler.canOpen(host, guiID)))
            return null;

        switch (guiID) {
            case ARCANE_ASSEMBLER:
                return new GuiArcaneAssembler(
                        new ContainerArcaneAssembler(player, (TileArcaneAssembler) te));
            case ESSENTIA_IMPORT_BUS:
                return new GuiEssentiaImportBus(
                        new ContainerEssentiaImportBus(player, (PartEssentiaImportBus) part));
            case ESSENTIA_EXPORT_BUS:
                return new GuiEssentiaExportBus(
                        new ContainerEssentiaExportBus(player, (PartEssentiaExportBus) part));
            case ESSENTIA_STORAGE_BUS:
                return new GuiEssentiaStorageBus(
                        new ContainerEssentiaStorageBus(player, (PartEssentiaStorageBus) part));
            case ESSENTIA_LEVEL_EMITTER:
                return new GuiEssentiaLevelEmitter(
                        new ContainerEssentiaLevelEmitter(player, (PartEssentiaLevelEmitter) part));
            case ESSENTIA_TERMINAL:
            case WIRELESS_ESSENTIA_TERMINAL:
                return new GuiEssentiaTerminal(new ContainerEssentiaTerminal(player, host));
            case ARCANE_TERMINAL:
            case WIRELESS_ARCANE_TERMINAL:
                return new GuiArcaneTerminal(new ContainerArcaneTerminal(player, host));
            case ARCANE_INSCRIBER:
            case WIRELESS_ARCANE_INSCRIBER:
                return new GuiArcaneInscriber(new ContainerArcaneInscriber(player, host));
            case AE2_CRAFT_AMOUNT:
                return new GuiCraftAmountBridge(player, host);
            case AE2_CRAFT_CONFIRM:
                return new GuiCraftConfirmBridge(player.inventory, host);
            case AE2_CRAFT_STATUS:
                return new GuiCraftingStatusBridge(player.inventory, host);
            case AE2_PRIORITY:
                return new GuiPriorityBridge(player, (PartEssentiaStorageBus) part);
            case KNOWLEDGE_CORE_ADD:
            case KNOWLEDGE_CORE_DEL:
            case KNOWLEDGE_CORE_VIEW:
                return new GuiKnowledgeCore(
                        new ContainerKnowledgeCore(player, guiID, player.openContainer));
            default:
                return null;
        }
    }
}
