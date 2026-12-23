package thaumicenergistics.integration.appeng;

import appeng.api.AEApi;
import appeng.api.config.Upgrades;
import appeng.api.definitions.IItemDefinition;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.storage.data.IItemList;

import io.netty.buffer.ByteBuf;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import thaumcraft.api.aspects.Aspect;

import thaumicenergistics.api.EssentiaStack;
import thaumicenergistics.api.IThEItems;
import thaumicenergistics.api.ThEApi;
import thaumicenergistics.api.storage.IAEEssentiaStack;
import thaumicenergistics.api.storage.IEssentiaStorageChannel;
import thaumicenergistics.integration.IThEIntegration;
import thaumicenergistics.integration.appeng.cell.CreativeEssentiaCellHandler;
import thaumicenergistics.item.ItemDummyAspect;

import java.util.stream.Stream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * @author BrockWS
 */
public class ThEAppliedEnergistics implements IThEIntegration {

    @Override
    public void preInit() {
        AEApi.instance()
                .storage()
                .registerStorageChannel(
                        IEssentiaStorageChannel.class, new EssentiaStorageChannel());
    }

    @Override
    public void init() {
        AEApi.instance().registries().cell().addCellHandler(new CreativeEssentiaCellHandler());

        IThEItems items = ThEApi.instance().items();
        Stream.of(
                        items.wirelessEssentiaTerminal(),
                        items.wirelessArcaneTerminal(),
                        items.wirelessArcaneInscriber())
                .map(IItemDefinition::maybeItem)
                .forEach(
                        item ->
                                item.ifPresent(
                                        terminal ->
                                                AEApi.instance()
                                                        .registries()
                                                        .wireless()
                                                        .registerWirelessHandler(
                                                                (IWirelessTermHandler) terminal)));

        ThEApi.instance()
                .items()
                .essentiaImportBus()
                .maybeStack(1)
                .ifPresent(
                        stack -> {
                            Upgrades.REDSTONE.registerItem(stack, 1);
                            Upgrades.CAPACITY.registerItem(stack, 2);
                            Upgrades.SPEED.registerItem(stack, 4);
                        });
        ThEApi.instance()
                .items()
                .essentiaExportBus()
                .maybeStack(1)
                .ifPresent(
                        stack -> {
                            Upgrades.REDSTONE.registerItem(stack, 1);
                            Upgrades.CAPACITY.registerItem(stack, 2);
                            Upgrades.SPEED.registerItem(stack, 4);
                        });
        ThEApi.instance()
                .items()
                .essentiaStorageBus()
                .maybeStack(1)
                .ifPresent(
                        stack -> {
                            Upgrades.INVERTER.registerItem(stack, 1);
                            Upgrades.CAPACITY.registerItem(stack, 5);
                        });
    }

    @Override
    public void postInit() {}

    public static class EssentiaStorageChannel implements IEssentiaStorageChannel {

        @Nonnull
        @Override
        public IItemList<IAEEssentiaStack> createList() {
            return new EssentiaList();
        }

        @Nullable
        @Override
        public IAEEssentiaStack createStack(@Nonnull Object o) {
            if (o instanceof Aspect) {
                return this.createStack(new EssentiaStack((Aspect) o, Integer.MAX_VALUE));
            } else if (o instanceof ItemStack) {

                ItemStack itemStack = (ItemStack) o;

                Item item = itemStack.getItem();

                if (!(item instanceof ItemDummyAspect)) {
                    return null;
                }

                ItemDummyAspect dummyAspect = (ItemDummyAspect) item;

                return this.createStack(
                        new EssentiaStack(dummyAspect.getAspect(itemStack), Integer.MAX_VALUE));
            } else if (o instanceof EssentiaStack) {
                return AEEssentiaStack.fromEssentiaStack((EssentiaStack) o);
            } else if (o instanceof AEEssentiaStack) {
                return ((AEEssentiaStack) o).copy();
            }
            return null;
        }

        @Nullable
        @Override
        public IAEEssentiaStack readFromPacket(@Nonnull ByteBuf buf) {
            return AEEssentiaStack.fromPacket(buf);
        }

        @Nullable
        @Override
        public IAEEssentiaStack createFromNBT(@Nonnull NBTTagCompound tag) {
            return AEEssentiaStack.fromNBT(tag);
        }
    }
}
