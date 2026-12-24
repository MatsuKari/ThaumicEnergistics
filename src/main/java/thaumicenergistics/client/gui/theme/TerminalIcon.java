package thaumicenergistics.client.gui.theme;

import appeng.api.config.ActionItems;
import appeng.api.config.SearchBoxMode;
import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.TerminalStyle;
import appeng.api.config.ViewItems;

import javax.annotation.Nullable;

/** The icons of the widget texture, in the order they have there. */
public enum TerminalIcon {
    SORT_NAME(SortOrder.NAME),
    SORT_AMOUNT(SortOrder.AMOUNT),
    SORT_MOD(SortOrder.MOD),
    SORT_INVTWEAKS(SortOrder.INVTWEAKS),
    VIEW_ALL(ViewItems.ALL),
    VIEW_STORED(ViewItems.STORED),
    VIEW_CRAFTABLE(ViewItems.CRAFTABLE),
    ASCENDING(SortDir.ASCENDING),
    DESCENDING(SortDir.DESCENDING),
    STYLE_TALL(TerminalStyle.TALL),
    STYLE_FULL(TerminalStyle.FULL),
    STYLE_SMALL(TerminalStyle.SMALL),
    AUTOSEARCH(SearchBoxMode.AUTOSEARCH),
    AUTOSEARCH_KEEP(SearchBoxMode.AUTOSEARCH_KEEP),
    MANUAL_SEARCH(SearchBoxMode.MANUAL_SEARCH),
    MANUAL_SEARCH_KEEP(SearchBoxMode.MANUAL_SEARCH_KEEP),
    JEI_AUTOSEARCH(SearchBoxMode.JEI_AUTOSEARCH),
    JEI_AUTOSEARCH_KEEP(SearchBoxMode.JEI_AUTOSEARCH_KEEP),
    JEI_MANUAL_SEARCH(SearchBoxMode.JEI_MANUAL_SEARCH),
    JEI_MANUAL_SEARCH_KEEP(SearchBoxMode.JEI_MANUAL_SEARCH_KEEP),
    CLEAR(ActionItems.STASH),
    CRAFTING_STATUS(null),
    CORE_ADD(null),
    CORE_DELETE(null),
    CORE_VIEW(null);

    @Nullable private final Enum<?> setting;

    TerminalIcon(@Nullable Enum<?> setting) {
        this.setting = setting;
    }

    /** Null for a value this mod does not know, which AE2 or an addon may add. */
    @Nullable
    public static TerminalIcon of(@Nullable Enum<?> setting) {
        if (setting == null) return null;
        for (TerminalIcon icon : values()) if (icon.setting == setting) return icon;
        return null;
    }
}
