package thaumicenergistics.item;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerUnits;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.implementations.items.IAEItemPowerStorage;

import baubles.api.BaubleType;
import baubles.api.IBauble;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fml.common.Optional;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.dv.minecraft.thaumicenergistics.Reference;

import thaumicenergistics.api.ThEApi;
import thaumicenergistics.client.render.IThEModel;
import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.appeng.util.ThEConfigManager;

import java.text.MessageFormat;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * An item that opens one of our wireless terminals.
 *
 * @author Alex811
 */
@Optional.Interface(iface = "baubles.api.IBauble", modid = "baubles")
public class ItemWirelessTerminal extends ItemBase
        implements IAEItemPowerStorage, IWirelessTermHandler, IThEModel, IBauble {

    private static final String TAG_POWER = "internalCurrentPower";
    private static final String TAG_ENCRYPTION_KEY = "encryptionKey";

    /** Index of the off hand in the player inventory. */
    private static final int OFF_HAND_SLOT = 40;

    private final ModGUIs gui;

    public ItemWirelessTerminal(String id, ModGUIs gui) {
        super(id);
        this.gui = gui;
        this.setMaxStackSize(1);
    }

    @Override
    public void initModel() {
        ModelLoader.setCustomModelResourceLocation(
                this,
                0,
                new ModelResourceLocation(
                        Reference.MOD_ID + ":" + this.getRegistryName().getPath(), "inventory"));
    }

    @Nonnull
    @Override
    public ActionResult<ItemStack> onItemRightClick(
            World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) return new ActionResult<>(EnumActionResult.SUCCESS, stack);

        int slot = hand == EnumHand.MAIN_HAND ? player.inventory.currentItem : OFF_HAND_SLOT;
        boolean opened = WirelessTerminals.open(player, slot, false, this.gui);
        return new ActionResult<>(opened ? EnumActionResult.SUCCESS : EnumActionResult.FAIL, stack);
    }

    public ModGUIs getGui() {
        return this.gui;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(
            ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        super.addInformation(stack, world, lines, flag);

        double current = this.getAECurrentPower(stack);
        double max = this.getAEMaxPower(stack);
        double percent = max > 0 ? current / max : 0;
        lines.add(
                ThEApi.instance().lang().storedEnergy().getLocalizedKey()
                        + ':'
                        + MessageFormat.format(" {0,number,#} ", current)
                        + I18n.format(PowerUnits.AE.unlocalizedName)
                        + " - "
                        + MessageFormat.format(" {0,number,#.##%} ", percent));

        boolean linked = !this.getEncryptionKey(stack).isEmpty();
        lines.add(
                linked
                        ? ThEApi.instance().lang().deviceLinked().getLocalizedKey()
                        : ThEApi.instance().lang().deviceUnlinked().getLocalizedKey());
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (!this.isInCreativeTab(tab)) return;
        // Empty terminal.
        items.add(new ItemStack(this));
        // Fully charged terminal
        ItemStack charged = new ItemStack(this);
        this.setCurrentPower(charged, this.getAEMaxPower(charged));
        items.add(charged);
    }

    @Optional.Method(modid = "baubles")
    @Override
    public BaubleType getBaubleType(ItemStack itemStack) {
        return BaubleType.TRINKET;
    }

    @Override
    public boolean canHandle(ItemStack is) {
        return is.getItem() == this;
    }

    @Override
    public boolean usePower(EntityPlayer player, double amount, ItemStack is) {
        return this.extractAEPower(is, amount, Actionable.MODULATE) >= amount - 0.5;
    }

    @Override
    public boolean hasPower(EntityPlayer player, double amount, ItemStack is) {
        return this.getAECurrentPower(is) >= amount;
    }

    @Override
    public ThEConfigManager getConfigManager(ItemStack is) {
        ThEConfigManager cm = new ThEConfigManager();
        cm.registerSettings(WirelessTerminals.getSettingSubject(this.gui));
        if (is.hasTagCompound()) cm.readFromNBT(is.getTagCompound());
        return cm;
    }

    @Nullable
    @Override
    public IGuiHandler getGuiHandler(ItemStack is) {
        return null;
    }

    @Override
    public String getEncryptionKey(ItemStack item) {
        if (!item.hasTagCompound()) return "";
        return item.getTagCompound().getString(TAG_ENCRYPTION_KEY);
    }

    @Override
    public void setEncryptionKey(ItemStack item, String encKey, String name) {
        NBTTagCompound tag = item.hasTagCompound() ? item.getTagCompound() : new NBTTagCompound();
        tag.setString(TAG_ENCRYPTION_KEY, encKey);
        item.setTagCompound(tag);
    }

    @Override
    public double injectAEPower(ItemStack stack, double amount, Actionable mode) {
        double current = this.getAECurrentPower(stack);
        double newTotal = Math.min(this.getAEMaxPower(stack), current + amount);
        double accepted = newTotal - current;
        if (mode == Actionable.MODULATE) this.setCurrentPower(stack, newTotal);
        return amount - accepted;
    }

    @Override
    public double extractAEPower(ItemStack stack, double amount, Actionable mode) {
        double current = this.getAECurrentPower(stack);
        double extracted = Math.min(current, amount);
        if (mode == Actionable.MODULATE) this.setCurrentPower(stack, current - extracted);
        return extracted;
    }

    @Override
    public double getAEMaxPower(ItemStack stack) {
        return ThEApi.instance().config().wirelessEssentiaTerminalMaxPower();
    }

    @Override
    public double getAECurrentPower(ItemStack stack) {
        if (!stack.hasTagCompound()) return 0;
        return stack.getTagCompound().getDouble(TAG_POWER);
    }

    @Override
    public AccessRestriction getPowerFlow(ItemStack stack) {
        return AccessRestriction.READ_WRITE;
    }

    private void setCurrentPower(ItemStack stack, double power) {
        NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
        tag.setDouble(TAG_POWER, power);
        stack.setTagCompound(tag);
    }

    @Nullable
    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable NBTTagCompound nbt) {
        return new ForgeEnergyItemWrapper(stack, this);
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return this.getAECurrentPower(stack) < this.getAEMaxPower(stack);
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        double max = this.getAEMaxPower(stack);
        return max <= 0 ? 0 : 1.0 - (this.getAECurrentPower(stack) / max);
    }

    @Override
    public boolean shouldCauseReequipAnimation(
            ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }
}
