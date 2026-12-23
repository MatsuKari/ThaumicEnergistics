package thaumicenergistics.integration.appeng.grid;

import appeng.api.AEApi;
import appeng.api.config.Settings;
import appeng.api.definitions.IItemDefinition;
import appeng.api.features.ILocatable;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.implementations.guiobjects.IGuiItemObject;
import appeng.api.implementations.tiles.IWirelessAccessPoint;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.IStorageChannel;
import appeng.api.storage.data.IAEStack;
import appeng.api.util.AEPartLocation;
import appeng.api.util.DimensionalCoord;
import appeng.me.cluster.IAECluster;
import appeng.me.cluster.implementations.QuantumCluster;
import appeng.tile.networking.TileWireless;
import appeng.tile.qnb.TileQuantumBridge;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;

import thaumicenergistics.api.IThELangKey;
import thaumicenergistics.api.ThEApi;
import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.appeng.util.ThEConfigManager;
import thaumicenergistics.item.WirelessTerminals;
import thaumicenergistics.network.PacketHandler;
import thaumicenergistics.network.packets.PacketWirelessTerminalPowerUpdate;
import thaumicenergistics.util.inventory.ThEInternalInventory;
import thaumicenergistics.util.inventory.ThEKnowledgeCoreInventory;
import thaumicenergistics.util.inventory.ThEUpgradeInventory;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

/**
 * Host of every wireless terminal of this mod, whether it is one of our own items or a mode of the
 * Wireless Universal Terminal. It reaches the network of the linked security station the way
 * AE2-UEL does: through a wireless access point in range or, from any distance and any dimension,
 * through a quantum bridge that holds a Quantum Link Card.
 *
 * <p>All data lives in one compound of the item, split by terminal, so that several terminals
 * merged into one universal terminal never read or overwrite the data of one another or of AE2.
 */
public class ThEWirelessTerminalHost implements IThEGuiHost, IGuiItemObject {

    private static final String TAG_ROOT = "thaumicenergistics";
    private static final String TAG_SETTINGS = "settings";
    private static final String TAG_CRAFTING = "crafting";
    private static final String TAG_UPGRADES = "upgrades";

    /** Slot of the quantum link chamber's inventory that takes the card. */
    private static final int QUANTUM_CARD_SLOT = 1;

    private static final int POWER_DRAIN_INTERVAL = 10;
    private static final double POWER_DRAIN = 5.0;

    private final IWirelessTermHandler handler;
    private final ItemStack stack;
    private final EntityPlayer player;
    private final int slot;
    private final boolean isBauble;
    private final ModGUIs gui;
    private final ThEConfigManager configManager;

    private IItemHandler crafting;
    private IItemHandler upgrades;
    private ThEInternalInventory craftingInventory;
    private ThEInternalInventory upgradeInventory;
    private boolean loading;
    private boolean dirty;

    private IGrid targetGrid;
    private IStorageGrid storageGrid;
    private IWirelessAccessPoint accessPoint;
    private QuantumCluster quantumBridge;

    private long lastTick = -1;
    private long lastDrain;
    private boolean lastSentPowered = true;
    private boolean lastSentActive = true;

    private ThEWirelessTerminalHost(
            IWirelessTermHandler handler,
            ItemStack stack,
            EntityPlayer player,
            int slot,
            boolean isBauble,
            ModGUIs gui) {
        this.handler = handler;
        this.stack = stack;
        this.player = player;
        this.slot = slot;
        this.isBauble = isBauble;
        this.gui = gui;
        this.lastDrain = player.world.getTotalWorldTime();

        this.loading = true;
        this.configManager = this.createConfigManager();
        if (gui != ModGUIs.WIRELESS_ESSENTIA_TERMINAL) this.createInventories();
        this.loading = false;

        if (!player.world.isRemote) this.locateGrid();
    }

    /**
     * @return null if the slot no longer holds a terminal that can open this GUI
     */
    @Nullable
    public static ThEWirelessTerminalHost create(
            EntityPlayer player, int slot, boolean isBauble, ModGUIs gui) {
        ItemStack stack = WirelessTerminals.getStack(player, slot, isBauble);
        if (!WirelessTerminals.supports(stack, gui)) return null;
        IWirelessTermHandler handler =
                AEApi.instance().registries().wireless().getWirelessTerminalHandler(stack);
        if (handler == null) return null;
        return new ThEWirelessTerminalHost(handler, stack, player, slot, isBauble, gui);
    }

    // ---- Item data ----

    private ThEConfigManager createConfigManager() {
        ThEConfigManager manager =
                new ThEConfigManager() {
                    @Override
                    public Enum<?> putSetting(Settings setting, Enum<?> value) {
                        Enum<?> old = super.putSetting(setting, value);
                        ThEWirelessTerminalHost.this.markInventoryDirty();
                        return old;
                    }
                };
        manager.registerSettings(WirelessTerminals.getSettingSubject(this.gui));
        manager.readFromNBT(this.readData().getCompoundTag(TAG_SETTINGS));
        return manager;
    }

    private void createInventories() {
        ItemStack upgradable = WirelessTerminals.getRepresentation(this.gui);
        this.craftingInventory =
                new ThEInternalInventory("matrix", 15, 64) {
                    @Override
                    public void markDirty() {
                        ThEWirelessTerminalHost.this.markInventoryDirty();
                    }
                };
        this.upgradeInventory =
                this.gui == ModGUIs.WIRELESS_ARCANE_INSCRIBER
                        ? new ThEKnowledgeCoreInventory("upgrades", 1, 1, upgradable) {
                            @Override
                            public void markDirty() {
                                super.markDirty();
                                ThEWirelessTerminalHost.this.markInventoryDirty();
                            }
                        }
                        : new ThEUpgradeInventory("upgrades", 1, 1, upgradable) {
                            @Override
                            public void markDirty() {
                                super.markDirty();
                                ThEWirelessTerminalHost.this.markInventoryDirty();
                            }
                        };
        NBTTagCompound data = this.readData();
        this.craftingInventory.deserializeNBT(
                data.getTagList(TAG_CRAFTING, Constants.NBT.TAG_COMPOUND));
        this.upgradeInventory.deserializeNBT(
                data.getTagList(TAG_UPGRADES, Constants.NBT.TAG_COMPOUND));
        this.crafting = new InvWrapper(this.craftingInventory);
        this.upgrades = new InvWrapper(this.upgradeInventory);
    }

    /** A detached empty compound if the item has no data yet. */
    private NBTTagCompound readData() {
        return readData(this.stack, this.gui);
    }

    private static NBTTagCompound readData(ItemStack stack, ModGUIs gui) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) return new NBTTagCompound();
        return tag.getCompoundTag(TAG_ROOT).getCompoundTag(gui.name());
    }

    @Override
    public void markInventoryDirty() {
        if (!this.loading && !this.player.world.isRemote) this.dirty = true;
    }

    /**
     * Inventory changes are only flagged when they happen and written here once the whole action is
     * over: a shift-click craft touches the matrix hundreds of times, and each write serializes all
     * of it.
     */
    @Override
    public void saveChanges() {
        if (!this.dirty) return;
        this.dirty = false;

        NBTTagCompound data = new NBTTagCompound();
        NBTTagCompound settings = new NBTTagCompound();
        this.configManager.writeToNBT(settings);
        data.setTag(TAG_SETTINGS, settings);
        if (this.craftingInventory != null) {
            data.setTag(TAG_CRAFTING, this.craftingInventory.serializeNBT(true));
            data.setTag(TAG_UPGRADES, this.upgradeInventory.serializeNBT(true));
        }

        NBTTagCompound tag = this.stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            this.stack.setTagCompound(tag);
        }
        NBTTagCompound root = tag.getCompoundTag(TAG_ROOT);
        root.setTag(this.gui.name(), data);
        tag.setTag(TAG_ROOT, root);
    }

    /** Everything stored inside a terminal item: crafting matrix, upgrades and knowledge core. */
    public static List<ItemStack> getStoredItems(ItemStack terminal, ModGUIs gui) {
        List<ItemStack> items = new ArrayList<>();
        NBTTagCompound data = readData(terminal, gui);
        // The matrix of the inscriber only holds ghost items.
        String[] tags =
                gui == ModGUIs.WIRELESS_ARCANE_INSCRIBER
                        ? new String[] {TAG_UPGRADES}
                        : new String[] {TAG_CRAFTING, TAG_UPGRADES};
        for (String name : tags) {
            data.getTagList(name, Constants.NBT.TAG_COMPOUND)
                    .forEach(
                            nbt -> {
                                ItemStack item = new ItemStack((NBTTagCompound) nbt);
                                if (!item.isEmpty()) items.add(item);
                            });
        }
        return items;
    }

    // ---- Connection ----

    private void locateGrid() {
        ILocatable station = WirelessTerminals.getLinkedStation(this.handler, this.stack);
        if (!(station instanceof IActionHost)) return;
        IGridNode node = ((IActionHost) station).getActionableNode();
        //noinspection ConstantConditions
        if (node == null) return;
        this.targetGrid = node.getGrid();
        //noinspection ConstantConditions
        if (this.targetGrid != null) {
            this.storageGrid = this.targetGrid.getCache(IStorageGrid.class);
        }
    }

    /**
     * Checks the current connection first and only scans the network when it stopped working, so an
     * open terminal does not iterate every access point on every tick.
     */
    public boolean rangeCheck() {
        if (this.targetGrid == null) return false;

        if (this.accessPoint != null) {
            if (this.getDistanceSq(this.accessPoint) >= 0) return true;
            this.accessPoint = null;
        }
        if (this.quantumBridge != null) {
            if (canBridge(this.quantumBridge)) return true;
            this.quantumBridge = null;
        }

        double best = Double.MAX_VALUE;
        for (IGridNode node : this.targetGrid.getMachines(TileWireless.class)) {
            IWirelessAccessPoint wap = (IWirelessAccessPoint) node.getMachine();
            double distance = this.getDistanceSq(wap);
            if (distance >= 0 && distance < best) {
                best = distance;
                this.accessPoint = wap;
            }
        }
        if (this.accessPoint != null) return true;

        for (IGridNode node : this.targetGrid.getMachines(TileQuantumBridge.class)) {
            IAECluster cluster = ((TileQuantumBridge) node.getMachine()).getCluster();
            if (cluster instanceof QuantumCluster && canBridge((QuantumCluster) cluster)) {
                this.quantumBridge = (QuantumCluster) cluster;
                return true;
            }
        }
        return false;
    }

    /**
     * @return squared distance to the player, or -1 if the access point cannot serve them
     */
    private double getDistanceSq(IWirelessAccessPoint wap) {
        if (!wap.isActive() || wap.getGrid() != this.targetGrid) return -1;
        DimensionalCoord loc = wap.getLocation();
        if (loc.getWorld() != this.player.world) return -1;
        double x = loc.x - this.player.posX;
        double y = loc.y - this.player.posY;
        double z = loc.z - this.player.posZ;
        double distance = x * x + y * y + z * z;
        double range = wap.getRange();
        return distance < range * range ? distance : -1;
    }

    /** Whether the bridge is powered and holds the card that lets terminals in from anywhere. */
    private static boolean canBridge(QuantumCluster cluster) {
        TileQuantumBridge center = cluster.getCenter();
        if (center == null || center.isInvalid() || !center.isPowered()) return false;
        IItemDefinition card = AEApi.instance().definitions().materials().cardQuantumLink();
        return card.isSameAs(center.getInternalInventory().getStackInSlot(QUANTUM_CARD_SLOT));
    }

    @Override
    public boolean tickHost(EntityPlayerMP player) {
        if (WirelessTerminals.getStack(player, this.slot, this.isBauble) != this.stack) {
            return false;
        }

        // Containers sync several times per tick while the player crafts.
        long now = player.world.getTotalWorldTime();
        if (now == this.lastTick) return true;
        this.lastTick = now;

        if (now - this.lastDrain >= POWER_DRAIN_INTERVAL) {
            this.lastDrain = now;
            if (!this.handler.hasPower(player, POWER_DRAIN, this.stack)
                    || !this.handler.usePower(player, POWER_DRAIN, this.stack)) {
                return refuse(player, ThEApi.instance().lang().deviceNotPowered());
            }
        }
        if (!this.rangeCheck()) {
            return refuse(player, ThEApi.instance().lang().deviceOutOfRange());
        }

        this.saveChanges();
        this.syncPowerState(player);
        return true;
    }

    private static boolean refuse(EntityPlayerMP player, IThELangKey message) {
        player.sendMessage(new TextComponentTranslation(message.getUnlocalizedKey()));
        return false;
    }

    /** The client cannot see the grid, so it has to be told. */
    private void syncPowerState(EntityPlayerMP player) {
        boolean powered = this.isPowered();
        boolean active = this.isActive();
        if (powered == this.lastSentPowered && active == this.lastSentActive) return;
        this.lastSentPowered = powered;
        this.lastSentActive = active;
        PacketHandler.sendToPlayer(player, new PacketWirelessTerminalPowerUpdate(powered, active));
    }

    @Override
    public boolean isPowered() {
        if (this.targetGrid == null) return false;
        IEnergyGrid energy = this.targetGrid.getCache(IEnergyGrid.class);
        return energy != null && energy.isNetworkPowered();
    }

    @Override
    public boolean isActive() {
        if (this.accessPoint != null) return this.accessPoint.isActive();
        return this.quantumBridge != null;
    }

    @Nullable
    @Override
    public IGridNode getActionableNode() {
        if (!this.rangeCheck()) return null;
        if (this.accessPoint != null) return this.accessPoint.getActionableNode();
        return this.quantumBridge.getCenter().getActionableNode();
    }

    // ---- Host ----

    @Override
    public <T extends IAEStack<T>> IMEMonitor<T> getInventory(IStorageChannel<T> channel) {
        return this.storageGrid == null ? null : this.storageGrid.getInventory(channel);
    }

    @Override
    public ThEConfigManager getConfigManager() {
        return this.configManager;
    }

    @Override
    public ItemStack getItemStack() {
        return this.stack;
    }

    public boolean isBaubleSlot() {
        return this.isBauble;
    }

    public int getInventorySlot() {
        return this.slot;
    }

    @Override
    public boolean isWireless() {
        return true;
    }

    @Override
    public int getLockedPlayerSlot() {
        return this.isBauble ? -1 : this.slot;
    }

    @Override
    public ModGUIs getGui() {
        return this.gui;
    }

    @Override
    public ItemStack getRepr() {
        return WirelessTerminals.getRepresentation(this.gui);
    }

    @Override
    public BlockPos getGuiPos() {
        return WirelessTerminals.encodePos(this.slot, this.isBauble, this.gui);
    }

    @Override
    public AEPartLocation getGuiSide() {
        return AEPartLocation.INTERNAL;
    }

    /** A wireless terminal draws vis from the aura around whoever holds it. */
    @Override
    public World getHostWorld() {
        return this.player.world;
    }

    @Override
    public BlockPos getHostPos() {
        return new BlockPos(this.player);
    }

    @Override
    public IItemHandler getInventoryByName(String name) {
        if (name.equalsIgnoreCase("crafting")) return this.crafting;
        if (name.equalsIgnoreCase("upgrades")) return this.upgrades;
        return null;
    }
}
