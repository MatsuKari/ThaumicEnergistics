package thaumicenergistics.client.gui.helpers;

import appeng.api.config.SortDir;
import appeng.api.storage.data.IAEStack;
import appeng.integration.Integrations;
import appeng.integration.abstraction.IInvTweaks;

import java.util.Comparator;

public class ThEItemSorters {

    private static SortDir Direction = SortDir.ASCENDING;

    public static final Comparator<IAEStack<?>> CONFIG_BASED_SORT_BY_SIZE =
            (o1, o2) -> {
                final int cmp = Long.compare(o2.getStackSize(), o1.getStackSize());
                return applyDirection(cmp);
            };

    private static IInvTweaks api;

    public static final Comparator<IAEStack<?>> CONFIG_BASED_SORT_BY_INV_TWEAKS =
            (o1, o2) -> {
                final int cmp =
                        api.compareItems(
                                o1.asItemStackRepresentation(), o2.asItemStackRepresentation());
                return applyDirection(cmp);
            };

    public static void init() {
        if (api != null) {
            return;
        }

        if (Integrations.invTweaks().isEnabled()) {
            api = Integrations.invTweaks();
        } else {
            api = null;
        }
    }

    /** Whether {@link #CONFIG_BASED_SORT_BY_INV_TWEAKS} can be used. */
    public static boolean hasInvTweaks() {
        return api != null;
    }

    private static SortDir getDirection() {
        return Direction;
    }

    public static void setDirection(final SortDir direction) {
        Direction = direction;
    }

    private static int applyDirection(int cmp) {
        if (getDirection() == SortDir.ASCENDING) {
            return cmp;
        }
        return -cmp;
    }
}
