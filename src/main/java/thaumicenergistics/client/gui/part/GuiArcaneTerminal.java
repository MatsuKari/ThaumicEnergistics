package thaumicenergistics.client.gui.part;

import appeng.api.config.*;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.util.IConfigManager;
import appeng.client.gui.widgets.GuiImgButton;
import appeng.client.gui.widgets.GuiTabButton;
import appeng.core.localization.GuiText;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import thaumicenergistics.api.ThEApi;
import thaumicenergistics.client.gui.component.GuiSearchField;
import thaumicenergistics.client.gui.helpers.GuiScrollBar;
import thaumicenergistics.client.gui.helpers.MERepo;
import thaumicenergistics.client.gui.theme.TerminalTheme;
import thaumicenergistics.client.gui.theme.ThemedSettingButton;
import thaumicenergistics.client.gui.theme.ThemedStatusButton;
import thaumicenergistics.config.ThEConfig;
import thaumicenergistics.container.ActionType;
import thaumicenergistics.container.part.ContainerArcaneTerminal;
import thaumicenergistics.container.slot.SlotArmor;
import thaumicenergistics.container.slot.SlotME;
import thaumicenergistics.container.slot.SlotUpgrade;
import thaumicenergistics.container.slot.ThESlot;
import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.jei.ThEJEI;
import thaumicenergistics.network.PacketHandler;
import thaumicenergistics.network.packets.PacketOpenGUI;
import thaumicenergistics.network.packets.PacketUIAction;
import thaumicenergistics.util.AEUtil;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;

/**
 * @author BrockWS
 * @author Alex811
 */
public class GuiArcaneTerminal extends GuiAbstractTerminal<IAEItemStack, IItemStorageChannel> {

    protected ContainerArcaneTerminal container;

    private GuiSearchField searchField;
    protected GuiScrollBar scrollBar;
    private GuiImgButton sortByButton;
    private GuiImgButton viewItemsButton;
    private GuiImgButton sortDirButton;
    private GuiImgButton searchModeButton;
    private GuiImgButton terminalSizeButton;
    private GuiImgButton clearButton;
    private GuiTabButton craftingStatusBtn;
    private boolean isAutoFocus = false;
    private static String memoryText = "";

    protected int rows = 6;
    private float visAvailable = -1;
    protected float visRequired = -1;
    private float discount = 0f;

    public GuiArcaneTerminal(ContainerArcaneTerminal container) {
        super(container);
        this.container = container;
        this.fontRenderer = Minecraft.getMinecraft().fontRenderer;
        this.repo = new MERepo<>(IItemStorageChannel.class);
    }

    public void initSearchField() {
        SearchBoxMode searchModeSetting = ThEApi.instance().config().searchBoxMode();
        this.repo.setSearchBoxMode(searchModeSetting);
        this.isAutoFocus =
                Stream.of(
                                SearchBoxMode.AUTOSEARCH,
                                SearchBoxMode.JEI_AUTOSEARCH,
                                SearchBoxMode.AUTOSEARCH_KEEP,
                                SearchBoxMode.JEI_AUTOSEARCH_KEEP)
                        .anyMatch(m -> m == searchModeSetting);
        boolean isKeepFilter =
                Stream.of(
                                SearchBoxMode.AUTOSEARCH_KEEP,
                                SearchBoxMode.JEI_AUTOSEARCH_KEEP,
                                SearchBoxMode.MANUAL_SEARCH_KEEP,
                                SearchBoxMode.JEI_MANUAL_SEARCH_KEEP)
                        .anyMatch(m -> m == searchModeSetting);
        boolean isJEIEnabled =
                Stream.of(SearchBoxMode.JEI_AUTOSEARCH, SearchBoxMode.JEI_MANUAL_SEARCH)
                        .anyMatch(m -> m == searchModeSetting);
        this.searchField.setText("");
        this.searchField.setFocused(this.isAutoFocus);
        if (isJEIEnabled) memoryText = ThEJEI.getSearchText();
        if (isKeepFilter && !memoryText.isEmpty()) {
            this.searchField.setText(memoryText);
            this.searchField.selectAll();
            this.repo.setSearchString(memoryText);
            this.repo.updateView();
            this.updateScroll();
        }
    }

    @Override
    protected int getAccent() {
        return TerminalTheme.CYAN;
    }

    @Override
    public void initGui() {
        this.xSize = TerminalTheme.WIDTH;
        this.ySize = 190;

        double remainingY = this.height - this.ySize;
        int maxRows = (int) Math.floor(remainingY / 18);
        if (ThEApi.instance().config().terminalStyle() != TerminalStyle.TALL) {
            this.rows = Math.min(maxRows, 6);
        } else {
            this.rows = maxRows;
        }

        this.ySize += 18 * this.rows;
        this.scrollBar = new GuiScrollBar(175, 18, 18 * this.rows - 2);
        this.repo.setScrollBar(this.scrollBar);

        this.updateScroll();

        this.inventorySlots.inventorySlots.removeIf(slot -> slot instanceof SlotME);
        this.addTerminalSlots(8, 18);

        this.buttonList.clear();
        super.initGui();

        this.searchField =
                new GuiSearchField(
                        this.fontRenderer, this.getGuiLeft() + 100, this.getGuiTop() + 5, 67, 10);
        this.searchField.setVisible(true);
        this.searchField.setMaxStringLength(25);
        this.searchField.setEnableBackgroundDrawing(false);
        this.searchField.setTextColor(TerminalTheme.TEXT);
        this.searchField.setCursorColor(this.getAccent());

        this.initSearchField();

        IConfigManager cm = this.getConfigManager();

        this.sortByButton =
                this.createSettingButton(0, Settings.SORT_BY, cm.getSetting(Settings.SORT_BY));
        this.viewItemsButton =
                this.createSettingButton(1, Settings.VIEW_MODE, cm.getSetting(Settings.VIEW_MODE));
        this.sortDirButton =
                this.createSettingButton(
                        2, Settings.SORT_DIRECTION, cm.getSetting(Settings.SORT_DIRECTION));
        this.searchModeButton =
                this.createSettingButton(
                        3, Settings.SEARCH_MODE, ThEApi.instance().config().searchBoxMode());
        this.terminalSizeButton =
                this.createSettingButton(
                        4, Settings.TERMINAL_STYLE, ThEApi.instance().config().terminalStyle());
        this.clearButton =
                new ThemedSettingButton(
                        this.getGuiLeft() + 88,
                        this.getGuiTop() + this.getYSize() - 155,
                        Settings.ACTIONS,
                        ActionItems.STASH,
                        this.getAccent());
        this.clearButton.setHalfSize(true);
        this.craftingStatusBtn =
                new ThemedStatusButton(
                        this.guiLeft + 176,
                        this.guiTop + 2,
                        GuiText.CraftingStatus.getLocal(),
                        this.itemRender,
                        this.getAccent());

        this.addButton(this.sortByButton);
        this.addButton(this.viewItemsButton);
        this.addButton(this.sortDirButton);
        this.addButton(this.searchModeButton);
        this.addButton(this.terminalSizeButton);
        this.addButton(this.clearButton);
        this.addButton(this.craftingStatusBtn);

        this.inventorySlots.inventorySlots.forEach(this::recalcSlotY);

        this.addModeButtons();
    }

    protected void recalcSlotY(Slot slot) {
        if (slot instanceof ThESlot) ((ThESlot) slot).recalculateY(this.rows);
    }

    @Override
    protected void drawSlotHints() {
        this.drawDedicatedSlotHint(
                SlotArmor.class,
                s ->
                        EntityLiving.getSlotForItemStack(s).getSlotType()
                                == EntityEquipmentSlot.Type.ARMOR);
        this.drawDedicatedSlotHint(SlotUpgrade.class, s -> true);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        super.drawGuiContainerForegroundLayer(mouseX, mouseY);

        this.fontRenderer.drawString(
                ThEApi.instance()
                        .lang()
                        .guiVisRequiredOutOf()
                        .getLocalizedKey(
                                getVisIfSet(this.visRequired),
                                (int) (getVisIfSet(this.visAvailable))),
                35,
                this.getYSize() - 167,
                this.visRequired > this.visAvailable
                        ? TerminalTheme.WARNING
                        : this.visRequired > 0 ? TerminalTheme.TEXT : TerminalTheme.TEXT_DIM);

        if (this.discount > 0f) {
            String text =
                    ThEApi.instance()
                            .lang()
                            .guiVisDiscount()
                            .getLocalizedKey((int) (this.discount * 100));
            this.fontRenderer.drawString(
                    text,
                    169 - this.fontRenderer.getStringWidth(text),
                    this.getYSize() - 91,
                    TerminalTheme.GOLD);
        }

        this.drawLabels(ThEApi.instance().lang().guiArcaneTerminal().getLocalizedKey());
    }

    protected void drawLabels(String title) {
        this.fontRenderer.drawString(title, 8, 5, TerminalTheme.TEXT);
        this.fontRenderer.drawString(
                I18n.format("container.inventory"),
                8,
                this.getYSize() - 91,
                TerminalTheme.TEXT_DIM);

        if (this.scrollBar != null) this.scrollBar.draw(this.getAccent());
    }

    /** Whether the matrix holds something that can be made right now. */
    protected boolean isResultReady() {
        return !this.container.getInventory("result").getStackInSlot(0).isEmpty()
                && this.visRequired * (1f - this.discount) <= this.visAvailable;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int accent = this.getAccent();
        TerminalTheme.drawPanel(
                this.getGuiBackground(), this.guiLeft, this.guiTop, this.rows, 173, accent);
        TerminalTheme.drawResult(
                this.guiLeft + 116,
                this.guiTop + this.getYSize() - 136,
                this.isResultReady(),
                accent);
        TerminalTheme.drawConduit(
                this.guiLeft, this.guiTop + this.getYSize() - 82, this.isActive(), accent);

        boolean focused = this.searchField.isFocused();
        TerminalTheme.drawField(
                this.guiLeft + 97, this.guiTop + 2, 73, 12, focused ? accent : TerminalTheme.LINE);
        if (!focused && this.searchField.getText().isEmpty())
            this.fontRenderer.drawString(
                    this.fontRenderer.trimStringToWidth(
                            I18n.format("itemGroup.search"), this.searchField.width),
                    this.searchField.x,
                    this.searchField.y,
                    TerminalTheme.TEXT_DIM);
        this.searchField.drawTextBox();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        if (button == 1 && mouseWithin(searchField)) { // Right click should reset the search field
            this.searchField.setText("");
            this.repo.setSearchString("");
            this.repo.updateView();
        }
        this.searchField.mouseClicked(mouseX, mouseY, button);
        if (this.scrollBar != null) {
            if (mouseWithin(scrollBar)) this.scrollBar.click(mouseY - this.getGuiTop());
            this.repo.updateView();
            this.updateScroll();
        }

        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseClickMove(
            int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (this.scrollBar != null) {
            if (mouseWithin(scrollBar)) {
                this.scrollBar.click(mouseY - this.getGuiTop());
                this.repo.updateView();
                this.updateScroll();
            }
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void handleMouseClick(Slot slot, int slotId, int mouseButton, ClickType type) {
        EntityPlayer player = this.mc.player;
        if (slot instanceof SlotME) {
            // Send to server for processing
            ActionType action = null;
            IAEStack stack = null;

            switch (type) {
                case PICKUP:
                    action =
                            (mouseButton == 1)
                                    ? ActionType.SPLIT_OR_PLACE_SINGLE
                                    : ActionType.PICKUP_OR_SETDOWN;
                    stack = ((SlotME) slot).getAEStack();

                    if (stack != null
                            && action == ActionType.PICKUP_OR_SETDOWN
                            && stack.getStackSize() == 0
                            && player.inventory.getItemStack().isEmpty()
                            && sufficientVis()) action = ActionType.AUTO_CRAFT;
                    break;
                case QUICK_MOVE:
                    action = (mouseButton == 1) ? ActionType.PICKUP_SINGLE : ActionType.SHIFT_MOVE;
                    stack = ((SlotME) slot).getAEStack();
                    break;
                case CLONE:
                    action = ActionType.AUTO_CRAFT;
                    stack = ((SlotME) slot).getAEStack();
                    break;
                default:
            }
            if (action != null) {
                PacketHandler.sendToServer(new PacketUIAction(action, stack));
            }
            return;
        }
        super.handleMouseClick(slot, slotId, mouseButton, type);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (this.checkHotbarKeys(keyCode)
                && container.inventorySlots.stream()
                        .filter(slot -> !(slot instanceof SlotME))
                        .anyMatch(this::mouseWithin))
            return; // abort if it was a hotbar key and the mouse is over a normal slot

        if (typedChar == 'B' && this.scrollBar != null) this.scrollBar.wheel(1f);

        // Same keybindings as GuiMEMonitorable to keep consistency across all terminals
        if (AEUtil.getFocusKeyBinding().isActiveAndMatches(keyCode))
            this.searchField.setFocused(!this.searchField.isFocused());

        if (this.searchField.isFocused() && keyCode == Keyboard.KEY_RETURN) {
            this.searchField.setFocused(false);
            return;
        }

        if (this.isAutoFocus && !this.searchField.isFocused() && mouseWithin())
            this.searchField.setFocused(true);

        if (this.searchField.textboxKeyTyped(typedChar, keyCode)) {
            this.repo.setSearchString(this.searchField.getText());
            this.repo.updateView();
            this.updateScroll();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void reload() {
        this.initGui();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        memoryText = this.searchField.getText();
    }

    @Override
    public void updateSetting(Settings setting, Enum value) {
        super.updateSetting(setting, value);

        IConfigManager cm = this.getConfigManager();
        this.repo.setSortOrder((SortOrder) cm.getSetting(Settings.SORT_BY));
        this.repo.setViewMode((ViewItems) cm.getSetting(Settings.VIEW_MODE));
        this.repo.setSortDir((SortDir) cm.getSetting(Settings.SORT_DIRECTION));
        this.repo.updateView();
        this.updateScroll();
    }

    @Override
    protected ResourceLocation getGuiBackground() {
        return TerminalTheme.ARCANE;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (this.handleModeButton(button)) return;
        if (button == this.clearButton) {
            PacketHandler.sendToServer(new PacketUIAction(ActionType.CLEAR_GRID));
            return;
        }
        if (button == this.craftingStatusBtn) {
            PacketHandler.sendToServer(
                    new PacketOpenGUI(ModGUIs.AE2_CRAFT_STATUS, this.container.getHost()));
            return;
        }
        super.actionPerformed(button);
    }

    @Override
    protected boolean imgBtnActionOverride(GuiImgButton btn, Enum next) {
        if (btn.getSetting() == Settings.TERMINAL_STYLE) {
            ThEConfig.client.terminalStyle = (TerminalStyle) next;
            ThEConfig.save();
            this.reload();
            return true;
        } else if (btn.getSetting() == Settings.SEARCH_MODE) {
            ThEConfig.client.searchBoxMode = (SearchBoxMode) next;
            ThEConfig.save();
            this.initSearchField();
            return true;
        }
        return false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();

        int delta = Mouse.getEventDWheel();

        if (delta != 0) {
            if (isShiftKeyDown()) {
                Slot slot = this.getSlotUnderMouse();
                if (slot instanceof SlotME && slot.getHasStack()) {
                    delta = delta / Math.abs(delta);
                    for (int k = 0; k < Math.abs(delta); k++) {
                        PacketHandler.sendToServer(
                                new PacketUIAction(
                                        delta > 0 ? ActionType.SCROLL_DOWN : ActionType.SCROLL_UP,
                                        ((SlotME) slot).getAEStack()));
                    }
                }
            } else if (this.scrollBar != null) this.scrollBar.wheel(delta);
        }
    }

    private void addTerminalSlots(int offsetX, int offsetY) {
        for (int r = 0; r < this.rows; r++) {
            for (int c = 0; c < 9; c++) {
                this.addMESlot(
                        new SlotME<>(this.repo, c + r * 9, offsetX + c * 18, offsetY + r * 18));
            }
        }
    }

    public void onMEStorageUpdate(List<IAEItemStack> list) {
        for (IAEItemStack stack : list) this.repo.postUpdate(stack);
    }

    /** Sorts and filters at most once per tick, however many updates arrived. */
    @Override
    public void updateScreen() {
        super.updateScreen();
        this.repo.updateView();
        this.updateScroll();
    }

    public void setVisInfo(float chunkVis, float visRequired, float discount) {
        this.visAvailable = chunkVis;
        this.visRequired = visRequired;
        this.discount = discount;
    }

    public void updateScroll() {
        this.scrollBar.setRows(this.rows);
        this.scrollBar.setRange(
                0, (this.repo.size() + 8) / 9 - this.rows, Math.max(1, this.rows / 6));
    }

    private float getVisIfSet(float vis) {
        return vis > -1 ? vis : 0;
    }

    private boolean sufficientVis() {
        return visAvailable - (visRequired * (1f - discount)) > 0f;
    }
}
