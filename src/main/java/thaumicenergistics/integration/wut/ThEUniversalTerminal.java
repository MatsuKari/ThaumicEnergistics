package thaumicenergistics.integration.wut;

import com.circulation.ae2wut.AE2UELWirelessUniversalTerminal;
import com.circulation.ae2wut.client.model.ItemWUTBakedModel;
import com.circulation.ae2wut.item.ItemWirelessUniversalTerminal;
import com.circulation.ae2wut.recipes.AllWUTRecipe;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.ItemHandlerHelper;

import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.IThEIntegration;
import thaumicenergistics.integration.appeng.grid.ThEWirelessTerminalHost;
import thaumicenergistics.item.ItemWirelessTerminal;
import thaumicenergistics.item.WirelessTerminals;
import thaumicenergistics.util.ForgeUtil;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Makes our wireless terminals modes of the AE2UEL Wireless Universal Terminal. That mod does the
 * recipes, the item and the mode switching; the GUIs stay ours, since they are not based on the
 * ones of AE2.
 */
public class ThEUniversalTerminal implements IThEIntegration, UniversalTerminal.Bridge {

    /** Mode ids are shared by every mod with a universal terminal mode and saved in its item. */
    private static final Map<ModGUIs, Byte> MODES = new EnumMap<>(ModGUIs.class);

    static {
        MODES.put(ModGUIs.WIRELESS_ESSENTIA_TERMINAL, (byte) 40);
        MODES.put(ModGUIs.WIRELESS_ARCANE_TERMINAL, (byte) 41);
        MODES.put(ModGUIs.WIRELESS_ARCANE_INSCRIBER, (byte) 42);
    }

    @Override
    public void preInit() {}

    @Override
    public void init() {
        UniversalTerminal.setBridge(this);
        MODES.forEach(ThEUniversalTerminal::registerMode);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void postInit() {}

    private static void registerMode(ModGUIs gui, byte mode) {
        ItemStack icon = WirelessTerminals.getRepresentation(gui);
        // Their recipes are created from this list in postInit
        AllWUTRecipe.addIngredient(mode, icon);
        AE2UELWirelessUniversalTerminal.instance.registryContainer(
                mode,
                (stack, player, slot, isBauble) -> {
                    // They only take AE2 containers, but this runs on the server right when the
                    // GUI should open: open ours, and tell them that there is nothing to do.
                    WirelessTerminals.open(player, slot, isBauble == 1, gui);
                    return null;
                });
        if (ForgeUtil.isClient()) registerIcon(mode, icon);
    }

    @SideOnly(Side.CLIENT)
    private static void registerIcon(byte mode, ItemStack icon) {
        ItemWUTBakedModel.regIcon(mode, icon);
    }

    static byte getMode(ModGUIs gui) {
        return MODES.get(gui);
    }

    @Override
    public boolean supports(ItemStack stack, ModGUIs gui) {
        return stack.getItem() == ItemWirelessUniversalTerminal.INSTANCE
                && MODES.containsKey(gui)
                && ItemWirelessUniversalTerminal.INSTANCE.hasMode(stack, getMode(gui));
    }

    @SideOnly(Side.CLIENT)
    @Override
    public UniversalTerminal.ModeButtons createButtons(
            ThEWirelessTerminalHost host, int guiLeft, int guiTop, List<GuiButton> buttons) {
        return new UniversalTerminalButtons(host, guiLeft, guiTop, buttons);
    }

    /**
     * Combining terminals only keeps the data of the universal terminal, so whatever was inside
     * ours (matrix, upgrades and knowledge core) goes back to the player.
     */
    @SubscribeEvent
    public void onTerminalCombined(PlayerEvent.ItemCraftedEvent event) {
        EntityPlayer player = event.player;
        IInventory matrix = event.craftMatrix;
        if (player.world.isRemote
                || matrix == null
                || event.crafting.getItem() != ItemWirelessUniversalTerminal.INSTANCE) return;
        for (int i = 0; i < matrix.getSizeInventory(); i++) {
            ItemStack stack = matrix.getStackInSlot(i);
            if (!(stack.getItem() instanceof ItemWirelessTerminal)) continue;
            ModGUIs gui = ((ItemWirelessTerminal) stack.getItem()).getGui();
            for (ItemStack stored : ThEWirelessTerminalHost.getStoredItems(stack, gui)) {
                ItemHandlerHelper.giveItemToPlayer(player, stored);
            }
        }
    }
}
