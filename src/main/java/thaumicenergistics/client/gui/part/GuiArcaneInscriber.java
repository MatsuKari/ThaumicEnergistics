package thaumicenergistics.client.gui.part;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

import thaumicenergistics.api.ThEApi;
import thaumicenergistics.client.gui.theme.TerminalIcon;
import thaumicenergistics.client.gui.theme.TerminalTheme;
import thaumicenergistics.client.gui.theme.ThemedIconButton;
import thaumicenergistics.container.ActionType;
import thaumicenergistics.container.part.ContainerArcaneInscriber;
import thaumicenergistics.container.slot.SlotKnowledgeCore;
import thaumicenergistics.container.slot.ThEGhostSlot;
import thaumicenergistics.item.ItemKnowledgeCore;
import thaumicenergistics.network.PacketHandler;
import thaumicenergistics.network.packets.PacketUIAction;
import thaumicenergistics.util.KnowledgeCoreUtil;

/**
 * @author Alex811
 */
public class GuiArcaneInscriber extends GuiArcaneTerminal {

    private ThemedIconButton coreAddButton;
    private ThemedIconButton coreDelButton;
    private ThemedIconButton coreViewButton;

    public GuiArcaneInscriber(ContainerArcaneInscriber container) {
        super(container);
    }

    @Override
    protected int getAccent() {
        return TerminalTheme.GOLD;
    }

    @Override
    public void initGui() {
        super.initGui();
        int y = this.guiTop + this.getYSize() - 110;
        this.coreAddButton = this.addCoreButton(1000, 87, y, TerminalIcon.CORE_ADD);
        this.coreDelButton = this.addCoreButton(1001, 103, y, TerminalIcon.CORE_DELETE);
        this.coreViewButton = this.addCoreButton(1002, 119, y, TerminalIcon.CORE_VIEW);
    }

    private ThemedIconButton addCoreButton(int id, int x, int y, TerminalIcon icon) {
        return this.addButton(
                new ThemedIconButton(id, this.guiLeft + x, y, icon, this.getAccent()));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        super.actionPerformed(button);
        ItemStack knowledgeCore = this.container.getInventory("upgrades").getStackInSlot(0);
        boolean currentIsBlank = knowledgeCore.getItem().getClass() != ItemKnowledgeCore.class;
        ItemStack result = this.container.getInventory("result").getStackInSlot(0);
        boolean hasRecipe = !result.isEmpty();
        boolean recipeExists = KnowledgeCoreUtil.hasRecipe(knowledgeCore, result.getItem());
        if (button == coreAddButton
                && !knowledgeCore.isEmpty()
                && hasRecipe
                && ((ContainerArcaneInscriber) this.container).recipeIsArcane
                && !recipeExists) {
            PacketHandler.sendToServer(new PacketUIAction(ActionType.KNOWLEDGE_CORE_ADD));
        } else if (button == coreDelButton && !knowledgeCore.isEmpty() && !currentIsBlank) {
            PacketHandler.sendToServer(new PacketUIAction(ActionType.KNOWLEDGE_CORE_DEL));
        } else if (button == coreViewButton && !knowledgeCore.isEmpty() && !currentIsBlank) {
            PacketHandler.sendToServer(new PacketUIAction(ActionType.KNOWLEDGE_CORE_VIEW));
        }
    }

    public void setIsArcane(boolean isArcane) {
        ((ContainerArcaneInscriber) this.container).recipeIsArcane = isArcane;
    }

    @Override
    protected void recalcSlotY(Slot slot) {
        super.recalcSlotY(slot);
        if (slot instanceof ThEGhostSlot) ((ThEGhostSlot) slot).recalculateY(this.rows);
    }

    @Override
    protected void drawSlotHints() {
        super.drawSlotHints();
        this.drawDedicatedSlotHint(
                SlotKnowledgeCore.class, s -> s.getItem() instanceof ItemKnowledgeCore);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        this.setCurrMousePos(mouseX, mouseY);

        this.fontRenderer.drawString(
                ThEApi.instance()
                        .lang()
                        .guiVisRequired()
                        .getLocalizedKey(this.visRequired > -1 ? this.visRequired : 0),
                35,
                this.getYSize() - 167,
                this.visRequired > 0 ? TerminalTheme.TEXT : TerminalTheme.TEXT_DIM);
        this.drawLabels(ThEApi.instance().lang().guiArcaneInscriber().getLocalizedKey());

        ItemStack knowledgeCore = this.container.getInventory("upgrades").getStackInSlot(0);
        boolean hasArcaneRecipe = ((ContainerArcaneInscriber) this.container).recipeIsArcane;
        ItemStack result = this.container.getInventory("result").getStackInSlot(0);
        boolean hasRecipe = !result.isEmpty();
        boolean recipeExists = KnowledgeCoreUtil.hasRecipe(knowledgeCore, result.getItem());
        boolean currentIsBlank = knowledgeCore.getItem().getClass() != ItemKnowledgeCore.class;
        if (!knowledgeCore.isEmpty()) {
            coreAddButton.enabled = hasRecipe && hasArcaneRecipe && !recipeExists;
            if (currentIsBlank) {
                coreViewButton.enabled = false;
                coreDelButton.enabled = false;
                if ((coreViewButton.isHovered() || coreDelButton.isHovered()))
                    renderText(
                            ThEApi.instance().lang().guiKnowledgeCoreBlank().getLocalizedKey(),
                            mouseX,
                            mouseY);
            } else {
                coreViewButton.enabled = true;
                coreDelButton.enabled = true;
            }
            if (coreAddButton.isHovered()) {
                if (hasRecipe) {
                    if (!hasArcaneRecipe)
                        renderText(
                                ThEApi.instance().lang().guiRecipeNotArcane().getLocalizedKey(),
                                mouseX,
                                mouseY);
                    else if (recipeExists)
                        renderText(
                                ThEApi.instance().lang().guiRecipeAlreadyStored().getLocalizedKey(),
                                mouseX,
                                mouseY);
                } else
                    renderText(
                            ThEApi.instance().lang().guiNoRecipe().getLocalizedKey(),
                            mouseX,
                            mouseY);
            }
        } else {
            coreAddButton.enabled = false;
            coreViewButton.enabled = false;
            coreDelButton.enabled = false;
            if ((coreViewButton.isHovered()
                    || coreDelButton.isHovered()
                    || coreAddButton.isHovered()))
                renderText(
                        ThEApi.instance().lang().guiInsertKnowledgeCore().getLocalizedKey(),
                        mouseX,
                        mouseY);
        }
    }

    /** Only an arcane recipe can be written into a knowledge core. */
    @Override
    protected boolean isResultReady() {
        return ((ContainerArcaneInscriber) this.container).recipeIsArcane
                && !this.container.getInventory("result").getStackInSlot(0).isEmpty();
    }

    protected void renderText(String text, int x, int y) {
        this.drawHoveringText(text, x - this.getGuiLeft(), y - this.getGuiTop());
        RenderHelper.disableStandardItemLighting();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }
}
