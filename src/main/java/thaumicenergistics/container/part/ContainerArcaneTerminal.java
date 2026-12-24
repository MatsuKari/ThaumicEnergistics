package thaumicenergistics.container.part;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IBaseMonitor;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.IMEMonitorHandlerReceiver;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;

import com.google.common.collect.Lists;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.PlayerArmorInvWrapper;
import net.minecraftforge.items.wrapper.PlayerInvWrapper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;

import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.aspects.IEssentiaContainerItem;
import thaumcraft.api.aura.AuraHelper;
import thaumcraft.api.crafting.IArcaneRecipe;
import thaumcraft.api.items.ItemsTC;

import thaumicenergistics.client.gui.GuiHandler;
import thaumicenergistics.config.AESettings;
import thaumicenergistics.container.ActionType;
import thaumicenergistics.container.ContainerBaseTerminal;
import thaumicenergistics.container.DummyContainer;
import thaumicenergistics.container.ICraftingContainer;
import thaumicenergistics.container.IPartContainer;
import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.container.ThETerminalNetworkSync;
import thaumicenergistics.container.crafting.ContainerCraftAmountBridge;
import thaumicenergistics.container.slot.SlotArcaneMatrix;
import thaumicenergistics.container.slot.SlotArcaneResult;
import thaumicenergistics.container.slot.SlotArmor;
import thaumicenergistics.container.slot.SlotUpgrade;
import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.appeng.util.ThEActionSource;
import thaumicenergistics.integration.thaumcraft.TCCraftingManager;
import thaumicenergistics.network.PacketHandler;
import thaumicenergistics.network.packets.PacketInvHeldUpdate;
import thaumicenergistics.network.packets.PacketMEItemUpdate;
import thaumicenergistics.network.packets.PacketUIAction;
import thaumicenergistics.network.packets.PacketVisUpdate;
import thaumicenergistics.part.PartBase;
import thaumicenergistics.part.PartSharedTerminal;
import thaumicenergistics.part.PartWirelessTerminal;
import thaumicenergistics.util.*;
import thaumicenergistics.util.inventory.ThEInternalInventory;

import java.util.Objects;

import javax.annotation.Nonnull;

/**
 * @author BrockWS
 * @author Alex811
 */
public class ContainerArcaneTerminal extends ContainerBaseTerminal
        implements IMEMonitorHandlerReceiver<IAEItemStack>, ICraftingContainer, IPartContainer {

    public IRecipe recipe;

    /** Other mods read this field, so it is never null: see {@link PartWirelessTerminal}. */
    protected PartSharedTerminal part;

    protected IItemStorageChannel channel;
    protected IMEMonitor<IAEItemStack> monitor;
    protected final IActionSource playerSource;
    private final IItemList<IAEItemStack> items =
            AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class).createList();
    private final ThETerminalNetworkSync<IAEItemStack, PacketMEItemUpdate> networkSync =
            new ThETerminalNetworkSync<>(PacketMEItemUpdate::new);
    protected IInventory craftingResult;
    protected SlotArcaneResult resultSlot;

    /** Vis changes slowly, and with an arcane charger reading it takes nine chunks. */
    private static final int VIS_SYNC_INTERVAL = 4;

    /** Repeats what was already sent, the client drops it while another screen (JEI) is open. */
    private static final int VIS_REPEAT_INTERVAL = 20;

    private boolean needsFullSync = false;

    /** What the current {@link #recipe} was looked up for. */
    private final NonNullList<ItemStack> lastMatrix = NonNullList.withSize(15, ItemStack.EMPTY);

    private long nextVisSync = 0;
    private long nextVisRepeat = 0;
    private float sentVis = Float.NaN;
    private float sentRequiredVis = Float.NaN;
    private float sentDiscount = Float.NaN;

    public ContainerArcaneTerminal(EntityPlayer player, IThEGuiHost host) {
        super(player, host);
        this.part = PartWirelessTerminal.of(host);
        this.playerSource = new ThEActionSource(player);

        if (ForgeUtil.isServer()) {
            this.channel = AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class);
            this.monitor = this.host.getInventory(this.channel);
            if (this.monitor != null) {
                this.monitor.addListener(this, null);
            }
        }

        this.addMatrixSlots(32, 36);
        this.addUpgradeSlots(177, 54);

        this.bindPlayerInventory(new PlayerMainInvWrapper(player.inventory), 0, 106);
        this.bindPlayerArmour(player, new PlayerArmorInvWrapper(player.inventory), 8, 19);
    }

    @Override
    protected AESettings.SUBJECT getAESettingSubject() {
        return AESettings.SUBJECT.ARCANE_TERMINAL;
    }

    @Override
    public PartBase getPart() {
        return this.part;
    }

    @Override
    public void onAction(EntityPlayerMP player, PacketUIAction packet) {
        if (this.monitor == null) return;
        IAEItemStack requestedStack = (IAEItemStack) packet.getStack(this.channel);
        if (packet.action == ActionType.PICKUP_OR_SETDOWN) { // Normal lmb
            if (player.inventory.getItemStack().isEmpty() && requestedStack != null) { // PICKUP
                IAEItemStack stack = requestedStack.copy();
                stack.setStackSize(stack.getDefinition().getMaxStackSize());
                stack = AEUtil.inventoryExtract(stack, this.monitor, this.playerSource);

                if (stack != null) player.inventory.setItemStack(stack.createItemStack());
                else player.inventory.setItemStack(ItemStack.EMPTY);
                PacketHandler.sendToPlayer(
                        player, new PacketInvHeldUpdate(player.inventory.getItemStack()));
            } else if (!player.inventory.getItemStack().isEmpty()) { // Set down
                IAEItemStack stack = this.channel.createStack(player.inventory.getItemStack());
                stack = AEUtil.inventoryInsert(stack, this.monitor, this.playerSource);

                if (stack != null) player.inventory.setItemStack(stack.createItemStack());
                else player.inventory.setItemStack(ItemStack.EMPTY);
                PacketHandler.sendToPlayer(
                        player, new PacketInvHeldUpdate(player.inventory.getItemStack()));
            }
        } else if (packet.action == ActionType.SPLIT_OR_PLACE_SINGLE) { // Normal rmb
            if (player.inventory.getItemStack().isEmpty() && requestedStack != null) { // Grab half
                IAEItemStack stack = requestedStack.copy();
                stack.setStackSize(
                        stack.getDefinition().getMaxStackSize()); // Cap it to max stack size
                stack =
                        AEUtil.inventoryExtract(
                                stack,
                                this.monitor,
                                this.playerSource,
                                Actionable.SIMULATE); // Double check how much we have available

                if (stack != null) {
                    long toPull = (long) Math.ceil((double) stack.getStackSize() / 2);
                    stack =
                            AEUtil.inventoryExtract(
                                    stack.setStackSize(toPull), this.monitor, this.playerSource);
                }

                if (stack != null) player.inventory.setItemStack(stack.createItemStack());
                else player.inventory.setItemStack(ItemStack.EMPTY);
                PacketHandler.sendToPlayer(
                        player, new PacketInvHeldUpdate(player.inventory.getItemStack()));
            } else if (!player.inventory.getItemStack().isEmpty()) { // Drop single
                IAEItemStack stack = this.channel.createStack(player.inventory.getItemStack());
                Objects.requireNonNull(stack).setStackSize(1);
                stack = AEUtil.inventoryInsert(stack, this.monitor, this.playerSource);
                if (stack == null) {
                    ItemStack stack2 = player.inventory.getItemStack();
                    stack2.setCount(stack2.getCount() - 1);
                    if (stack2.isEmpty()) player.inventory.setItemStack(ItemStack.EMPTY);
                    PacketHandler.sendToPlayer(
                            player, new PacketInvHeldUpdate(player.inventory.getItemStack()));
                }
            }
        } else if ((packet.action == ActionType.SCROLL_UP
                        || packet.action == ActionType.PICKUP_SINGLE)
                && requestedStack != null) { // Shift rmb
            ItemStack held = player.inventory.getItemStack();
            if (!held.isEmpty()
                    && (held.getCount() >= held.getMaxStackSize()
                            || !ForgeUtil.areItemStacksEqual(requestedStack.getDefinition(), held)))
                return;
            IAEItemStack stack = requestedStack.copy();
            stack.setStackSize(1);
            stack = AEUtil.inventoryExtract(stack, this.monitor, this.playerSource);
            if (stack != null) {
                if (!held.isEmpty()) held.grow(1);
                else held = stack.createItemStack();
            }
            player.inventory.setItemStack(held);
            PacketHandler.sendToPlayer(
                    player, new PacketInvHeldUpdate(player.inventory.getItemStack()));
        } else if (packet.action == ActionType.SCROLL_DOWN
                && !player.inventory.getItemStack().isEmpty()) {
            ItemStack held = player.inventory.getItemStack();
            IAEItemStack is = this.channel.createStack(held);
            Objects.requireNonNull(is);
            is.setStackSize(1);
            is = AEUtil.inventoryInsert(is, this.monitor, this.playerSource, Actionable.MODULATE);
            // Failed to insert one item
            if (is != null) {
                return;
            }
            if (held.getCount() > 1) {
                held.shrink(1);
            } else {
                held = ItemStack.EMPTY;
            }
            player.inventory.setItemStack(held);
            PacketHandler.sendToPlayer(
                    player, new PacketInvHeldUpdate(player.inventory.getItemStack()));
        } else if (packet.action == ActionType.SHIFT_MOVE && requestedStack != null) {
            IAEItemStack stack = requestedStack.copy();
            ItemStack is = stack.createItemStack();

            // Cap to max stack size
            stack.setStackSize(is.getMaxStackSize());
            is.setCount((int) stack.getStackSize());

            is = ForgeUtil.addStackToPlayerInventory(player, is, true);
            if (!is.isEmpty()) stack.setStackSize(stack.getStackSize() - is.getCount());
            stack = AEUtil.inventoryExtract(stack, this.monitor, this.playerSource);
            if (stack != null)
                ForgeUtil.addStackToPlayerInventory(player, stack.createItemStack(), false);
        } else if (packet.action == ActionType.AUTO_CRAFT) {
            if (requestedStack == null || !requestedStack.isCraftable()) return;
            GuiHandler.openGUI(ModGUIs.AE2_CRAFT_AMOUNT, player, this.host);
            if (player.openContainer instanceof ContainerCraftAmountBridge) {
                ContainerCraftAmountBridge cca = (ContainerCraftAmountBridge) player.openContainer;
                cca.getCraftingItem().putStack(requestedStack.asItemStackRepresentation());
                cca.setItemToCraft(requestedStack);
            }
        } else if (packet.action == ActionType.CLEAR_GRID) {
            clearCrafting();
        }
        this.onMatrixChanged();
        this.saveHost();
    }

    protected void clearCrafting() {
        AEUtil.clearIntoMEInventory(this.getInventory("crafting"), this.monitor, this.playerSource);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer playerIn, int index) {
        if (ForgeUtil.isClient() || index < 0 || index >= this.inventorySlots.size())
            return super.transferStackInSlot(playerIn, index);
        ItemStack armorHandled =
                this.routeDedicatedSlot(
                        index,
                        SlotArmor.class,
                        s ->
                                EntityLiving.getSlotForItemStack(s).getSlotType()
                                        == EntityEquipmentSlot.Type.ARMOR);
        if (armorHandled != null) return armorHandled;
        // Route upgrade cards to/from the upgrade slot instead of the ME network
        ItemStack upgradeHandled = this.routeDedicatedSlot(index, SlotUpgrade.class, s -> true);
        if (upgradeHandled != null) return upgradeHandled;
        Slot slot = this.inventorySlots.get(index);
        if (this.monitor != null && slot.getHasStack() && !slot.getStack().isEmpty()) {
            IAEItemStack remaining =
                    AEUtil.inventoryInsert(
                            this.channel.createStack(slot.getStack()),
                            this.monitor,
                            this.playerSource,
                            Actionable.MODULATE);
            slot.putStack(remaining == null ? ItemStack.EMPTY : remaining.createItemStack());
            this.detectAndSendChanges();
        }

        return super.transferStackInSlot(playerIn, index);
    }

    @Override
    public void detectAndSendChanges() {
        if (!ForgeUtil.isServer()) return;

        if (this.isValidContainer()) {
            // RandomComplement hooks into this call to getTile, it has to stay in this method.
            TileEntity terminal = this.part.getTile();
            if (terminal != null
                    && terminal.getWorld().getTileEntity(terminal.getPos()) != terminal) {
                this.setValidContainer(false);
            }
            this.tickHost();
            // Mirrors AE2's own ContainerMEMonitorable: if the grid handed us back a different
            // monitor instance than the one we're subscribed to (or none at all), don't try to
            // hot-swap the subscription - just invalidate the container so canInteractWith()
            // makes vanilla close the GUI. Reopening constructs a fresh container against
            // whatever the current monitor is.
            if (this.monitor != this.host.getInventory(this.channel)) {
                this.setValidContainer(false);
            }

            this.syncVis(false);

            this.networkSync.sendDelta(this.items, this.monitor, this.listeners);
            if (this.needsFullSync) {
                this.needsFullSync = false;
                for (IContainerListener listener : this.listeners) this.sendInventory(listener);
            }
        }

        super.detectAndSendChanges();
    }

    @Override
    public void handleJEITransfer(EntityPlayer player, NBTTagCompound tag) {
        NBTBase normal = tag.getTag("normal");
        NBTBase crystals = tag.getTag("crystal");
        if (this.monitor == null) return;

        boolean clearSuccess =
                AEUtil.clearIntoMEInventory(
                        this.getInventory("crafting"), this.monitor, this.playerSource);
        this.onMatrixChanged();
        if (!clearSuccess) return;

        handleJEITag(0, normal);
        handleJEITag(9, crystals);

        this.onMatrixChanged();
        this.saveHost();
    }

    private void handleJEITag(int startAtSlot, NBTBase ingredientGroup) {
        IItemHandler crafting = this.getInventory("crafting");
        IItemHandler playerInv = this.getInventory("player");

        if (ingredientGroup == null || ingredientGroup.isEmpty()) {
            // TODO: Probably check if its already in the slot
            return;
        }
        NBTTagList subs = (NBTTagList) ingredientGroup;
        for (int i = 0; i < subs.tagCount(); i++) {
            int slot = startAtSlot + i;
            NBTTagList alternatives = (NBTTagList) subs.get(i);

            // Try each OreDict-equivalent alternative in turn until one actually pulls something
            for (int alt = 0; alt < alternatives.tagCount(); alt++) {
                NBTTagCompound ingredient = alternatives.getCompoundTagAt(alt);
                ItemStack stack = new ItemStack(ingredient);
                if (stack.isEmpty()) continue;

                ThELog.debug("Adding {} for {}", stack.getDisplayName(), slot);
                IAEItemStack aeStack = this.channel.createStack(stack);
                if (aeStack == null) {
                    ThELog.warn(
                            "Failed to create IAEItemStack for {}, report to developer!",
                            stack.toString());
                    continue;
                }
                IAEItemStack aeExtract =
                        AEUtil.inventoryExtract(aeStack, this.monitor, this.playerSource);
                if (aeExtract != null && aeExtract.getStackSize() > 0)
                    crafting.insertItem(slot, aeExtract.createItemStack(), false);

                // We managed to pull everything from the system
                if (crafting.getStackInSlot(slot).getCount() >= stack.getCount()) {
                    break;
                }

                // Try pull from player
                ThELog.debug("Failed to pull item from ae inv, trying player inventory");
                ItemStack remainder = stack.copy();
                remainder.shrink(crafting.getStackInSlot(slot).getCount());

                ItemStack invExtract = ItemHandlerUtil.extract(playerInv, remainder, false);
                if (!invExtract.isEmpty()) crafting.insertItem(slot, invExtract, false);

                // Got at least some of this alternative, stop trying the rest.
                // Otherwise, nothing was available for it - fall through to the next alternative.
                if (!crafting.getStackInSlot(slot).isEmpty()) {
                    break;
                }
            }
        }
    }

    @Override
    public boolean isValid(Object verificationToken) {
        return true;
    }

    @Override
    public void postChange(
            IBaseMonitor<IAEItemStack> monitor,
            Iterable<IAEItemStack> change,
            IActionSource actionSource) {
        for (IAEItemStack itemStack : change) {
            items.add(itemStack);
        }
    }

    @Override
    public void onListUpdate() {
        // The grid can report this several times per tick, once per change is enough for us.
        this.needsFullSync = true;
    }

    @Override
    public void addListener(IContainerListener listener) {
        super.addListener(listener);
        this.syncVis(true);
        this.sendInventory(listener);
        this.onMatrixChanged();
    }

    @Override
    public void onContainerClosed(EntityPlayer playerIn) {
        super.onContainerClosed(playerIn);
        if (this.monitor != null) {
            this.monitor.removeListener(this);
        }
    }

    @Override
    public void onMatrixChanged() {
        if (ForgeUtil.isClient()) return;
        IItemHandler matrix = this.getInventory("crafting");
        boolean sameItems = true;
        boolean sameCounts = true;
        boolean isEmpty = true;
        for (int i = 0; i < this.lastMatrix.size(); i++) {
            ItemStack now = matrix.getStackInSlot(i);
            ItemStack before = this.lastMatrix.get(i);
            isEmpty &= now.isEmpty();
            if (ItemStack.areItemStacksEqual(before, now)) continue;
            sameCounts = false;
            sameItems &=
                    ItemStack.areItemsEqual(before, now)
                            && ItemStack.areItemStackTagsEqual(before, now);
            this.lastMatrix.set(i, now.copy());
        }

        // Every click in the terminal ends up here, and finding a recipe means asking every recipe
        // of the pack, twice. Most clicks don't touch the matrix at all, and crafting mostly just
        // changes how many of the same items are in it.
        if (!sameCounts) {
            this.host.markInventoryDirty();
            if (isEmpty) {
                this.setRecipe(null, null);
            } else if (this.recipe == null || !sameItems || !this.refreshRecipe(matrix)) {
                this.findRecipe(matrix);
            }
            this.syncVis(true);
        }
        this.detectAndSendChanges();
    }

    /**
     * @return false if the current recipe does not match the matrix any more
     */
    private boolean refreshRecipe(IItemHandler matrix) {
        InventoryCrafting inventory = this.getInvCrafting(matrix, this.recipe);
        if (!this.recipe.matches(inventory, this.player.world)) return false;
        this.setRecipe(this.recipe, inventory);
        return true;
    }

    private void findRecipe(IItemHandler matrix) {
        IArcaneRecipe arcane = TCCraftingManager.findArcaneRecipe(matrix, this.player);
        if (arcane != null) {
            this.setRecipe(arcane, this.getInvCrafting(matrix, arcane));
            return;
        }
        InventoryCrafting inventory = this.getInvCrafting(matrix, null);
        this.setRecipe(CraftingManager.findMatchingRecipe(inventory, this.player.world), inventory);
    }

    private void setRecipe(IRecipe recipe, InventoryCrafting inventory) {
        this.recipe = recipe;
        this.craftingResult.setInventorySlotContents(
                0, recipe == null ? ItemStack.EMPTY : recipe.getCraftingResult(inventory));
    }

    @Override
    public int tryCraft(int amount) {
        this.onMatrixChanged();
        if (this.recipe == null || ForgeUtil.isClient()) return 0;
        float canCraft = amount;
        if (this.recipe instanceof IArcaneRecipe) {
            float visRequired =
                    ((IArcaneRecipe) this.recipe).getVis() * (1f - this.getDiscount(this.player));
            canCraft = this.getWorldVis() / visRequired;
        }

        return Math.min(amount, (int) canCraft);
    }

    @Override
    public ItemStack onCraft(ItemStack toCraft) {
        if (toCraft.isEmpty()) return ItemStack.EMPTY;
        IItemHandler crafting = this.getInventory("crafting");
        InventoryCrafting inv = this.getInvCrafting(crafting, this.recipe);
        // Crafting eats what is in inv, but listeners expect to see what was used, like in vanilla
        InventoryCrafting used = this.getInvCrafting(crafting, this.recipe);
        ItemStack crafted = this.recipe.getCraftingResult(inv);
        int roomLeft = Math.min(crafted.getMaxStackSize(), toCraft.getCount() * crafted.getCount());
        int timesCrafted = 0;
        boolean craftAgain = true;
        do {
            roomLeft -= crafted.getCount();
            NonNullList<ItemStack> remaining = this.getRemaining(this.recipe, inv);

            for (int j = 0; j < remaining.size(); j++) {
                // The slot is empty so ignore it
                if (crafting.getStackInSlot(j).isEmpty()) {
                    continue;
                }
                ItemStack extract = crafting.extractItem(j, Integer.MAX_VALUE, false);
                if (!remaining.get(j).isEmpty()) { // We still have some remaining
                    crafting.insertItem(j, remaining.get(j), false);
                } else {
                    crafting.insertItem(j, this.getRefill(extract), false);
                }
            }
            if (this.getCurrentRequiredVis() > 0)
                TCUtil.drainVis(
                        this.host.getHostWorld(),
                        this.host.getHostPos(),
                        this.getCurrentRequiredVis(),
                        this.getInventory("upgrades").getStackInSlot(0).isEmpty() ? 0 : 1);

            // Re-craft safety checks
            inv = this.getInvCrafting(crafting, this.recipe);

            // Check if we can craft again
            if (!this.recipe.matches(inv, this.player.world)) {
                craftAgain = false;
            }

            if (this.getWorldVis() < this.getCurrentRequiredVis()) craftAgain = false;

            timesCrafted++;
        } while (roomLeft > 0 && roomLeft >= crafted.getCount() && craftAgain);
        crafted.setCount(timesCrafted * crafted.getCount());
        this.onMatrixChanged();
        this.detectAndSendChanges();
        if (crafted.getCount() > 0) {
            crafted.onCrafting(this.player.world, this.player, crafted.getCount());
            FMLCommonHandler.instance().firePlayerCraftingEvent(this.player, crafted, used);

            if (this.recipe != null && !this.recipe.isDynamic()) {
                this.player.unlockRecipes(Lists.newArrayList(this.recipe));
            }
        }
        return crafted;
    }

    @Override
    public IItemHandler getInventory(String name) {
        switch (name.toLowerCase()) {
            case "crafting":
            case "upgrades":
                return this.host.getInventoryByName(name);
            case "result":
                return new InvWrapper(this.craftingResult);
            case "player":
                return this.getPlayerInventory();
        }
        return null;
    }

    public EntityPlayer getPlayer() {
        return this.player;
    }

    /** Everything the player carries, except for the terminal itself. */
    private IItemHandler getPlayerInventory() {
        int locked = this.host.getLockedPlayerSlot();
        return new PlayerInvWrapper(this.player.inventory) {
            @Nonnull
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return slot == locked ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
            }
        };
    }

    @SuppressWarnings("SameParameterValue")
    protected void addMatrixSlots(int offsetX, int offsetY) {
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                this.addSlotToContainer(
                        new SlotArcaneMatrix(
                                this, i * 3 + j, offsetX + (j * 18), offsetY + (i * 18)));
            }
        }
        offsetX += 104;
        for (int i = 0; i < 3; i++) { // Y
            for (int j = 0; j < 2; j++) { // X
                this.addSlotToContainer(
                        new SlotArcaneMatrix(
                                this, 9 + (i * 2 + j), offsetX + (j * 18), offsetY + (i * 18)));
            }
        }
        offsetX -= 104;
        this.craftingResult = new ThEInternalInventory("Result", 1, 64);
        this.addSlotToContainer(
                this.resultSlot =
                        new SlotArcaneResult(this, this.player, 0, offsetX + 84, offsetY + 18));
        this.onMatrixChanged();
    }

    protected void addUpgradeSlots(int offsetX, int offsetY) {
        this.addSlotToContainer(
                new SlotUpgrade(this.getInventory("upgrades"), 0, offsetX, offsetY) /* {
            @Override
            public boolean isItemValid(ItemStack stack) {
                return ThEApi.instance().items().upgradeArcane().isSameAs(stack);
            }
        }*/);
    }

    private void syncVis(boolean force) {
        if (!(this.player instanceof EntityPlayerMP) || this.listeners.isEmpty()) return;
        long now = this.player.world.getTotalWorldTime();
        if (!force && now < this.nextVisSync) return;
        this.nextVisSync = now + VIS_SYNC_INTERVAL;

        float vis = this.getWorldVis();
        float required = this.getCurrentRequiredVis();
        float discount = this.getDiscount(this.player);
        if (now < this.nextVisRepeat
                && vis == this.sentVis
                && required == this.sentRequiredVis
                && discount == this.sentDiscount) return;
        this.nextVisRepeat = now + VIS_REPEAT_INTERVAL;
        this.sentVis = vis;
        this.sentRequiredVis = required;
        this.sentDiscount = discount;
        PacketHandler.sendToPlayer(
                (EntityPlayerMP) this.player, new PacketVisUpdate(vis, required, discount));
    }

    protected float getWorldVis() {
        World world = this.host.getHostWorld();
        BlockPos pos = this.host.getHostPos();
        if (this.getInventory("upgrades").getStackInSlot(0).isEmpty()) {
            return AuraHelper.getVis(world, pos);
        }
        float vis = 0;
        for (int x = -16; x <= 16; x += 16) {
            for (int z = -16; z <= 16; z += 16) {
                vis += AuraHelper.getVis(world, pos.add(x, 0, z));
            }
        }
        return vis;
    }

    protected float getRequiredVis(IRecipe recipe, EntityPlayer player) {
        if (!(recipe instanceof IArcaneRecipe)) return -1;
        return ((IArcaneRecipe) recipe).getVis() * (1f - this.getDiscount(player));
    }

    public float getCurrentRequiredVis() {
        return this.getRequiredVis(this.recipe, this.player);
    }

    protected float getDiscount(EntityPlayer player) {
        return TCCraftingManager.getDiscount(player);
    }

    private NonNullList<ItemStack> getRemaining(IRecipe recipe, InventoryCrafting inv) {
        NonNullList<ItemStack> remaining = recipe.getRemainingItems(inv);
        AspectList crystals =
                this.recipe instanceof IArcaneRecipe
                        ? ((IArcaneRecipe) this.recipe).getCrystals()
                        : null;
        for (int i = 0; i < remaining.size(); i++) {
            if (i < 9) {
                boolean hasLeftover = !remaining.get(i).isEmpty();
                ItemStack existing = inv.getStackInSlot(i);
                if (existing.getCount() > 1) { // We had more than one
                    if (!hasLeftover) existing.shrink(1);
                    remaining.set(i, existing);
                }
            } else {
                // We don't require crystals in this recipe
                if (crystals == null || crystals.size() < 1) {
                    break;
                }
                ItemStack crystalStack = inv.getStackInSlot(i);
                if (crystalStack.isEmpty()) continue;
                Aspect crystalAspect = TCUtil.getCrystalAspect(crystalStack);
                // We require X aspects in this recipe
                if (crystals.getAmount(crystalAspect) > 0) {
                    crystalStack.shrink(crystals.getAmount(crystalAspect));
                }
                if (crystalStack.getCount() > 0) remaining.set(i, crystalStack);
            }
        }
        return remaining;
    }

    private ItemStack getRefill(ItemStack stack) {
        // TODO: Fuzzy selection
        IAEItemStack aeStack =
                this.monitor.extractItems(
                        this.channel.createStack(stack), Actionable.SIMULATE, this.playerSource);
        if (aeStack != null
                && aeStack.getStackSize()
                        == stack.getCount()) { // Make sure we actually have enough to pull
            return this.monitor
                    .extractItems(aeStack, Actionable.MODULATE, this.playerSource)
                    .createItemStack();
        }
        return ItemStack.EMPTY;
    }

    protected void sendInventory(IContainerListener listener) {
        if (ForgeUtil.isClient() || this.monitor == null) return;
        this.networkSync.sendFull(listener, this.monitor);
    }

    private InventoryCrafting getInvCrafting(IItemHandler handler, IRecipe recipe) {
        if (recipe instanceof IArcaneRecipe)
            return TCCraftingManager.getInvFromItemHandler(handler);
        InventoryCrafting inv = new InventoryCrafting(new DummyContainer(), 3, 3);
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            inv.setInventorySlotContents(i, this.getInventory("crafting").getStackInSlot(i).copy());
        }
        return inv;
    }

    private boolean isCrystalRequired(IRecipe recipe, ItemStack stack) {
        if (!(recipe instanceof IArcaneRecipe)
                || stack.isEmpty()
                || !(stack.getItem() instanceof IEssentiaContainerItem)
                || stack.getItem() != ItemsTC.crystalEssence) return false;
        AspectList aspect = ((IEssentiaContainerItem) stack.getItem()).getAspects(stack);
        return ((IArcaneRecipe) recipe).getCrystals().getAmount(aspect.getAspects()[0]) > 0;
    }
}
