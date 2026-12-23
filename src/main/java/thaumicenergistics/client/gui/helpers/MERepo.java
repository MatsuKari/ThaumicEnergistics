package thaumicenergistics.client.gui.helpers;

import static appeng.api.config.Settings.SEARCH_TOOLTIPS;
import static appeng.api.config.ViewItems.CRAFTABLE;
import static appeng.api.config.ViewItems.STORED;
import static appeng.api.config.YesNo.NO;

import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static java.util.regex.Pattern.UNICODE_CASE;

import appeng.api.config.SearchBoxMode;
import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.ViewItems;
import appeng.api.storage.IStorageChannel;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.core.AEConfig;
import appeng.util.Platform;

import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;

import thaumicenergistics.api.ThEApi;
import thaumicenergistics.api.config.PrefixSetting;
import thaumicenergistics.integration.jei.ThEJEI;
import thaumicenergistics.util.AEUtil;
import thaumicenergistics.util.TCUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Based on ItemRepo and FluidRepo
 *
 * @author BrockWS
 * @author Alex811
 */
public class MERepo<T extends IAEStack<T>> {

    private final IItemList<T> list;

    /** Contains all stacks currently in the view. */
    private ArrayList<T> view = new ArrayList<>();

    /** Keyed by the kind of stack, the amount is not part of its equality. */
    private final Map<T, String> names = new HashMap<>();

    /** All lines of each tooltip in one lower case text. */
    private final Map<T, String> tooltips = new HashMap<>();

    /** Characters that make a search a regular expression instead of plain text. */
    private static final Pattern REGEX_SYNTAX = Pattern.compile("[\\\\\\[\\](){}.*+?^$|\n]");

    /** What the current search found. Amounts change all the time, but they can't affect it. */
    private final Map<T, Boolean> matches = new HashMap<>();

    private String matchesSearch = "";

    private String searchString = "";
    private String innerSearch = "";
    private ViewItems viewMode;
    private SortDir sortDir;
    private SortOrder sortOrder;
    private SearchBoxMode searchBoxMode;
    private GuiScrollBar scrollBar;
    private int rowSize = 9;

    private ViewItems lastView;
    private SearchBoxMode lastSearchMode;
    private SortOrder lastSortBy;
    private SortDir lastSortDir;
    private String lastSearch = "";

    private boolean resort = true;
    private boolean changed = false;

    public MERepo(Class<? extends IStorageChannel<T>> clazz) {
        this.list = AEUtil.getList(clazz);
        this.viewMode = ViewItems.ALL;
        this.sortDir = SortDir.ASCENDING;
        this.sortOrder = SortOrder.NAME;
        this.searchBoxMode = ThEApi.instance().config().searchBoxMode();
    }

    public void updateView() {

        if (lastView != viewMode) {
            resort = true;
            lastView = viewMode;
        }

        if (lastSearchMode != searchBoxMode) {
            resort = true;
            lastSearchMode = searchBoxMode;
        }

        if (!lastSearch.equals(searchString)) {
            resort = true;
            lastSearch = searchString;
        }

        if (lastSortBy != sortOrder) {
            resort = true;
            lastSortBy = sortOrder;
        }

        if (lastSortDir != sortDir) {
            resort = true;
            lastSortDir = sortDir;
        }

        if (!changed && !resort) {
            return;
        }

        changed = false;
        resort = false;
        view = new ArrayList<>();

        innerSearch = searchString.toLowerCase();
        boolean searchMod = false;
        boolean searchAspect = false;
        boolean searchSpecific = false;

        PrefixSetting modSearchSetting = ThEApi.instance().config().modSearchSetting();
        PrefixSetting aspectSearchSetting = ThEApi.instance().config().aspectSearchSetting();

        if (Stream.of(
                        SearchBoxMode.JEI_AUTOSEARCH,
                        SearchBoxMode.JEI_MANUAL_SEARCH,
                        SearchBoxMode.JEI_AUTOSEARCH_KEEP,
                        SearchBoxMode.JEI_MANUAL_SEARCH_KEEP)
                .anyMatch(m -> m == this.searchBoxMode)) {
            // JEI filters everything again even if it is the same text
            if (!searchString.equals(ThEJEI.getSearchText())) ThEJEI.setSearchText(searchString);
        }

        // DISABLED = Don't search and ignore what it starts with
        // REQUIRE_PREFIX = If search starts with prefix, drop prefix and search ONLY by that search
        // ENABLED = Always search and add to result
        // ENABLED WITH SEARCH = Act like REQUIRE_PREFIX

        switch (modSearchSetting) {
            case ENABLED:
                searchMod = true;
            case REQUIRE_PREFIX:
                String modSearchPrefix = ThEApi.instance().config().modSearchPrefix();
                if (!innerSearch.startsWith(modSearchPrefix)) break;
                innerSearch = innerSearch.substring(modSearchPrefix.length());
                searchSpecific = true;
                searchMod = true;
            default:
        }

        if (!searchSpecific) {
            switch (aspectSearchSetting) {
                case ENABLED:
                    searchAspect = true;
                case REQUIRE_PREFIX:
                    String aspectSearchPrefix = ThEApi.instance().config().aspectSearchPrefix();
                    if (!innerSearch.startsWith(aspectSearchPrefix)) break;
                    innerSearch = innerSearch.substring(aspectSearchPrefix.length());
                    searchSpecific = true;
                    searchAspect = true;

                    searchMod =
                            false; // Set to false so when MOD is ENABLED but we want to only search
                // aspects
                default:
            }
        }

        Pattern pattern;
        try {
            pattern = Pattern.compile(innerSearch, CASE_INSENSITIVE | UNICODE_CASE);
        } catch (Throwable ignored) {
            try {
                pattern =
                        Pattern.compile(
                                Pattern.quote(innerSearch), CASE_INSENSITIVE | UNICODE_CASE);
            } catch (Throwable ignored2) {
                return;
            }
        }

        // An empty pattern matches every name
        final boolean showAll = !searchSpecific && innerSearch.isEmpty();
        final ViewItems mode = this.getViewMode();
        if (!searchString.equals(matchesSearch)) {
            matchesSearch = searchString;
            matches.clear();
        }

        for (T t : list) {
            if (mode == CRAFTABLE && !t.isCraftable()) continue;
            if (mode == STORED && t.getStackSize() < 1) continue;
            if (!showAll) {
                Boolean matched = matches.get(t);
                if (matched == null) {
                    matched = searchByQuery(searchSpecific, searchAspect, searchMod, t, pattern);
                    matches.put(t.copy(), matched);
                }
                if (!matched) continue;
            }
            T stack = t.copy();
            if (mode == CRAFTABLE) stack.setStackSize(0);
            view.add(stack);
        }

        ThEItemSorters.setDirection(sortDir);
        ThEItemSorters.init();

        view.sort(getComparator(sortOrder));
    }

    private Comparator<T> getComparator(SortOrder sortBy) {
        if (sortBy == SortOrder.AMOUNT) return ThEItemSorters.CONFIG_BASED_SORT_BY_SIZE::compare;
        if (sortBy == SortOrder.INVTWEAKS && ThEItemSorters.hasInvTweaks())
            return ThEItemSorters.CONFIG_BASED_SORT_BY_INV_TWEAKS::compare;

        Comparator<T> c = Comparator.comparing(this::getName, String.CASE_INSENSITIVE_ORDER);
        if (sortBy == SortOrder.MOD) {
            Comparator<T> byMod =
                    Comparator.comparing(AEUtil::getModID, String.CASE_INSENSITIVE_ORDER);
            c = byMod.thenComparing(c);
        }
        return sortDir == SortDir.ASCENDING ? c : c.reversed();
    }

    /** Asking an item for its name is slow, and sorting needs each name about a dozen times. */
    private String getName(T stack) {
        return this.names.computeIfAbsent(
                stack,
                s ->
                        s instanceof IAEItemStack
                                ? Platform.getItemDisplayName(s)
                                : AEUtil.getDisplayName(s));
    }

    public boolean searchByQuery(
            boolean searchSpecific,
            boolean searchByAspect,
            boolean searchByMod,
            T t,
            Pattern pattern) {
        if (searchSpecific) {
            if (searchByAspect) {
                return searchAspects(t, pattern);
            } else if (searchByMod) {
                return searchMod(t, pattern);
            }
        } else {
            if (searchByAspect && searchAspects(t, pattern)) return true;
            if (searchByMod && searchMod(t, pattern)) return true;
            return searchName(t, pattern) || searchTooltip(t, pattern);
        }

        return true;
    }

    public void postUpdate(T stack) {
        T existing = this.list.findPrecise(stack);
        if (existing != null) { // Already exists in the list
            existing.reset();
            existing.add(stack);
        } else { // Doesn't exist in the list yet
            this.list.add(stack);
        }

        changed = true;
    }

    public T getReferenceStack(int i) {
        int scroll =
                (int)
                        Math.max(
                                Math.min(
                                        this.scrollBar.getCurrentPosition(),
                                        Math.ceil((double) this.view.size() / this.rowSize)),
                                0);
        i += scroll * this.rowSize;
        if (i < this.view.size()) return this.view.get(i);
        return null;
    }

    public int size() {
        return this.view.size();
    }

    public void clear() {
        this.list.resetStatus();
    }

    public void setScrollBar(GuiScrollBar scrollBar) {
        this.scrollBar = scrollBar;
    }

    public GuiScrollBar getScrollBar() {
        return this.scrollBar;
    }

    public void setRowSize(int rowSize) {
        this.rowSize = rowSize;
    }

    public int getRowSize() {
        return this.rowSize;
    }

    public void setSearchString(String searchString) {
        this.searchString = searchString;
    }

    public String getSearchString() {
        return this.searchString;
    }

    public void setViewMode(ViewItems view) {
        this.viewMode = view;
    }

    public ViewItems getViewMode() {
        return this.viewMode;
    }

    public SortDir getSortDir() {
        return this.sortDir;
    }

    public void setSortDir(SortDir sortDir) {
        this.sortDir = sortDir;
    }

    public SortOrder getSortOrder() {
        return this.sortOrder;
    }

    public void setSortOrder(SortOrder sortOrder) {
        this.sortOrder = sortOrder;
    }

    public SearchBoxMode getSearchBoxMode() {
        return searchBoxMode;
    }

    public void setSearchBoxMode(SearchBoxMode searchBoxMode) {
        this.searchBoxMode = searchBoxMode;
    }

    private boolean searchName(T stack, Pattern p) {
        return p.matcher(this.getName(stack)).find();
    }

    private boolean searchTooltip(T stack, Pattern p) {
        boolean terminalSearchToolTips =
                AEConfig.instance().getConfigManager().getSetting(SEARCH_TOOLTIPS) != NO;

        // This is only reached if the name didn't match, so without tooltips it isn't a result
        if (!terminalSearchToolTips) {
            return false;
        }

        String tooltip =
                this.tooltips.computeIfAbsent(
                        stack, t -> String.join("\n", Platform.getTooltip(t)).toLowerCase());
        // Tooltips are by far the most text to go through, so skip the regex engine if possible
        if (!REGEX_SYNTAX.matcher(p.pattern()).find()) return tooltip.contains(p.pattern());
        for (String line : tooltip.split("\n")) {
            if (p.matcher(line).find()) {
                return true;
            }
        }
        return false;
    }

    private boolean searchMod(T stack, Pattern p) {
        if (stack instanceof IAEItemStack)
            return p.matcher(Platform.getModId((IAEItemStack) stack)).find();
        if (stack instanceof IAEFluidStack)
            return p.matcher(Platform.getModId((IAEFluidStack) stack)).find();
        return true;
    }

    private boolean searchAspects(T stack, Pattern p) {
        AspectList aspects = TCUtil.getItemAspects(stack.asItemStackRepresentation());
        if (aspects == null || aspects.size() < 1) return false;
        final Pattern pf = p;
        Stream<Aspect> stream = aspects.aspects.keySet().stream();
        return stream.anyMatch(aspect -> pf.matcher(aspect.getName()).find());
    }
}
