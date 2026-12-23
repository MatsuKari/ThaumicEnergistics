package thaumicenergistics.part;

import appeng.api.parts.IPartCollisionHelper;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.IStorageChannel;
import appeng.api.storage.data.IAEStack;
import appeng.api.util.AEPartLocation;
import appeng.me.GridAccessException;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import thaumicenergistics.container.IThEGuiHost;
import thaumicenergistics.init.ModGUIs;
import thaumicenergistics.integration.appeng.grid.GridUtil;
import thaumicenergistics.item.ItemPartBase;

/**
 * @author BrockWS
 */
public abstract class PartSharedTerminal extends PartBase implements IThEGuiHost {

    protected final ModGUIs
            gui; // the GUI that corresponds to this terminal, mainly used to know where to return

    // to, from a different GUI

    public PartSharedTerminal(ItemPartBase item, ModGUIs gui) {
        super(item);
        this.gui = gui;
    }

    @Override
    public ModGUIs getGui() {
        return this.gui;
    }

    @Override
    public BlockPos getGuiPos() {
        return this.hostTile.getPos();
    }

    @Override
    public AEPartLocation getGuiSide() {
        return this.side;
    }

    @Override
    public World getHostWorld() {
        return this.hostTile.getWorld();
    }

    @Override
    public BlockPos getHostPos() {
        return this.hostTile.getPos();
    }

    @Override
    public boolean tickHost(EntityPlayerMP player) {
        TileEntity tile = this.getTile();
        if (tile == null) return true;
        if (tile.getWorld().getTileEntity(tile.getPos()) != tile) return false;
        return !(tile instanceof IInventory) || ((IInventory) tile).isUsableByPlayer(player);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        super.readFromNBT(nbt);
        this.getConfigManager().readFromNBT(nbt);
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        super.writeToNBT(nbt);
        this.getConfigManager().writeToNBT(nbt);
    }

    @Override
    public <T extends IAEStack<T>> IMEMonitor<T> getInventory(IStorageChannel<T> channel) {
        try {
            return GridUtil.getStorageGrid(this).getInventory(channel);
        } catch (GridAccessException e) {
            // Ignored
        }
        return null;
    }

    @Override
    public double getIdlePowerUsage() {
        return 0.5d;
    }

    @Override
    public final void getBoxes(final IPartCollisionHelper bch) {
        bch.addBox(2, 2, 14, 14, 14, 16);
        bch.addBox(4, 4, 13, 12, 12, 14);
    }

    @Override
    public int getLightLevel() {
        return this.blockLight(this.isPowered() ? 9 : 0);
    }

    @Override
    protected boolean emitsLight() {
        return true;
    }
}
