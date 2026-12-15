package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.RecipeIndex.CatalogEntry;
import id.arunika.sfrecipes.data.RecipeIndex.FilterTab;
import id.arunika.sfrecipes.data.SlimefunData.AddonDef;
import id.arunika.sfrecipes.data.SlimefunData.ItemGroupDef;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.PanelLayout;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Shared JEI-style right item list + search bar + left bookmarks renderer & input handler.
 * Supports clean transparent floating mode (no opaque panel backgrounds) as well as solid Neo Brutalism panels.
 */
public final class ItemPanelsRenderer {
    private static String persistedSearch = "";

    private final Minecraft client;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;
    private final EditBox searchBox;

    private List<CatalogEntry> filtered;
    private int rightPage = 0;
    private int leftPage = 0;
    private Palette lastPalette = null;
    private Boolean lastTransparent = null;

    private PanelLayout lastRight = PanelLayout.HIDDEN;
    private PanelLayout lastLeft = PanelLayout.HIDDEN;

    public ItemPanelsRenderer(Minecraft client, RecipeIndex index, SlimefunStackFactory stackFactory, Font font) {
        this.client = client;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;

        String initQuery = config.keepSearchQuery ? persistedSearch : "";
        this.searchBox = new EditBox(font, 0, 0, 100, 12, Component.translatable("sfrecipes.search.placeholder")) {
            @Override
            public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
                return null;
            }
        };
        this.searchBox.setBordered(false);
        this.searchBox.setMaxLength(64);
        this.searchBox.visible = config.overlayVisible;
        this.searchBox.active = config.overlayVisible;
        this.searchBox.setValue(initQuery);
        this.searchBox.setFocused(false);
        this.filtered = index.searchCatalog(initQuery, activeAddonId());
        this.searchBox.setResponder(q -> {
            persistedSearch = q;
            refreshFiltered();
        });
    }

    private String activeAddonId() {
        String configured = config.activeAddonTab;
        if (configured == null || configured.isBlank()) {
            return "all";
        }
        for (FilterTab tab : index.filterTabs()) {
            if (tab.id().equalsIgnoreCase(configured)) {
                return tab.id();
            }
        }
        return "all";
    }

    private void refreshFiltered() {
        this.filtered = index.searchCatalog(searchBox.getValue(), activeAddonId());
        this.rightPage = 0;
    }

    public static void clearPersistedIfDisabled(ViewerConfig cfg) {
        if (!cfg.keepSearchQuery) {
            persistedSearch = "";
        }
    }

    public EditBox getSearchBox() {
        return searchBox;
    }

    public boolean isSearchFocused() {
        return searchBox.isFocused();
    }

    public boolean isOtherEditBoxFocused(Screen screen) {
        GuiEventListener focused = screen != null ? screen.getFocused() : null;
        return focused instanceof EditBox && focused != searchBox;
    }

    public void setSearchFocused(boolean focused, Screen screen) {
        if (focused) {
            searchBox.visible = true;
            searchBox.active = true;
            if (screen != null) {
                screen.setFocused(searchBox);
            }
            if (!searchBox.isFocused()) {
                searchBox.setFocused(true);
            }
        } else {
            if (screen != null && screen.getFocused() == searchBox) {
                screen.setFocused(null);
            }
            if (searchBox.isFocused()) {
                searchBox.setFocused(false);
            }
        }
    }

    public Palette resolvePalette() {
        var repo = client != null ? client.getResourcePackRepository() : null;
        return ViewerTheme.resolve(config.theme, repo != null ? repo.getSelectedIds() : null).palette();
    }

    public void render(
            GuiGraphicsExtractor graphics,
            Font font,
            int screenW,
            int screenH,
            int containerLeft,
            int containerRight,
            int mouseX,
            int mouseY,
            float tickDelta
    ) {
        searchBox.visible = config.overlayVisible;
        searchBox.active = config.overlayVisible;
        if (!config.overlayVisible) {
            if (isSearchFocused()) {
                setSearchFocused(false, client != null ? client.gui.screen() : null);
            }
            lastRight = PanelLayout.HIDDEN;
            lastLeft = PanelLayout.HIDDEN;
            return;
        }

        Palette p = resolvePalette();
        applyPaletteToSearch(p);

        int tabCount = index.filterTabs().size();
        lastRight = OverlayLayout.computeRightPanel(screenW, screenH, containerRight, config.maxColumns, tabCount);
        lastLeft = OverlayLayout.computeLeftBookmarks(screenW, screenH, containerLeft, config.maxColumns, config.bookmarks.size());

        if (lastRight.visible()) {
            renderRightPanel(graphics, font, p, lastRight, mouseX, mouseY, tickDelta);
        }
        if (lastLeft.visible()) {
            renderLeftPanel(graphics, font, p, lastLeft, mouseX, mouseY);
        }

        // Hover tooltip
        String hoveredKey = getHoveredKey(mouseX, mouseY);
        if (hoveredKey != null) {
            ItemStack st = hoveredKey.startsWith("minecraft:")
                    ? stackFactory.getStackForVanilla(hoveredKey, 1)
                    : stackFactory.getStackForSlimefun(hoveredKey, 1);
            if (!st.isEmpty()) {
                renderItemTooltip(graphics, font, st, hoveredKey, mouseX, mouseY);
            }
        } else {
            FilterTab hoveredTab = getHoveredTab(mouseX, mouseY);
            if (hoveredTab != null) {
                graphics.setComponentTooltipForNextFrame(
                        font,
                        List.of(
                                Component.translatable("sfrecipes.tab.tooltip_count", hoveredTab.name(), hoveredTab.itemCount())
                                        .withStyle(ChatFormatting.YELLOW),
                                Component.translatable("sfrecipes.tab.tooltip_hint")
                                        .withStyle(ChatFormatting.BLUE)
                        ),
                        mouseX, mouseY
                );
            } else if (lastRight.visible() && lastRight.planBtn().w() > 0 && lastRight.planBtn().contains(mouseX, mouseY)) {
                graphics.setComponentTooltipForNextFrame(font, List.of(Component.translatable("sfrecipes.planner.open_btn")), mouseX, mouseY);
            } else if (lastRight.visible() && lastRight.actionBtn().contains(mouseX, mouseY)) {
                graphics.setComponentTooltipForNextFrame(font, List.of(Component.translatable("sfrecipes.config.title")), mouseX, mouseY);
            }
        }
    }

    private void renderRightPanel(
            GuiGraphicsExtractor g,
            Font font,
            Palette p,
            PanelLayout lay,
            int mouseX,
            int mouseY,
            float tickDelta
    ) {
        boolean trans = config.transparentOverlay;
        if (!trans) {
            drawPanelBox(g, p, lay.panel(), lay.header());
        }

        int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) lay.perPage()));
        if (rightPage >= totalPages) {
            rightPage = totalPages - 1;
        }

        drawHeaderButton(g, font, p, lay.prevBtn(), "<", mouseX, mouseY, trans);
        drawHeaderButton(g, font, p, lay.nextBtn(), ">", mouseX, mouseY, trans);
        if (lay.planBtn().w() > 0) {
            drawHeaderButton(g, font, p, lay.planBtn(), "P", mouseX, mouseY, trans);
        }
        drawHeaderButton(g, font, p, lay.actionBtn(), "*", mouseX, mouseY, trans);

        String pageLabel = (rightPage + 1) + "/" + totalPages;
        int centerX = (lay.prevBtn().x() + lay.prevBtn().w() + lay.nextBtn().x()) / 2;
        int labelCol = trans ? 0xFFFFFFFF : p.textPrimary();
        drawCenteredLabel(g, font, pageLabel, centerX, lay.header().y() + 4, labelCol, trans || p.textShadow());

        if (lay.tabBar().w() > 0 && index.filterTabs().size() > 1) {
            renderFilterTabs(g, font, p, lay.tabBar(), mouseX, mouseY);
        }

        int start = rightPage * lay.perPage();
        int end = Math.min(filtered.size(), start + lay.perPage());
        for (int i = start; i < end; i++) {
            Rect slot = lay.slotRect(i - start);
            if (slot == null) {
                continue;
            }
            boolean hovered = slot.contains(mouseX, mouseY);
            drawOverlaySlot(g, p, slot, hovered, trans);
            ItemStack stack = stackFactory.getStackForSlimefun(filtered.get(i).key(), 1);
            g.fakeItem(stack, slot.x() + 1, slot.y() + 1);
        }

        // Footer search box
        Rect sb = lay.searchBar();
        g.fill(sb.x(), sb.y(), sb.x() + sb.w(), sb.y() + sb.h(), trans ? p.transparentSearchBg() : p.searchBg());
        g.outline(sb.x(), sb.y(), sb.w(), sb.h(), isSearchFocused() ? p.searchFocusBorder() : (trans ? 0x88555D6E : p.panelBorder()));
        g.enableScissor(sb.x() + 2, sb.y() + 1, sb.x() + sb.w() - 2, sb.y() + sb.h() - 1);
        searchBox.setRectangle(Math.max(10, sb.w() - 6), 10, sb.x() + 3, sb.y() + 4);
        searchBox.extractRenderState(g, mouseX, mouseY, tickDelta);
        g.disableScissor();

        drawHeaderButton(g, font, p, lay.clearBtn(), "x", mouseX, mouseY, trans);
    }

    private void renderLeftPanel(GuiGraphicsExtractor g, Font font, Palette p, PanelLayout lay, int mouseX, int mouseY) {
        boolean trans = config.transparentOverlay;
        if (!trans) {
            drawPanelBox(g, p, lay.panel(), lay.header());
        }

        int total = config.bookmarks.size();
        int totalPages = Math.max(1, (int) Math.ceil(total / (double) lay.perPage()));
        if (leftPage >= totalPages) {
            leftPage = totalPages - 1;
        }

        if (totalPages > 1) {
            drawHeaderButton(g, font, p, lay.prevBtn(), "<", mouseX, mouseY, trans);
            drawHeaderButton(g, font, p, lay.nextBtn(), ">", mouseX, mouseY, trans);
        }
        String title = totalPages > 1 ? "★ " + (leftPage + 1) + "/" + totalPages : "★ " + total;
        int labelCol = trans ? 0xFFFACC15 : p.textPrimary();
        drawCenteredLabel(g, font, title, lay.header().x() + lay.header().w() / 2, lay.header().y() + 4, labelCol, trans || p.textShadow());

        int start = leftPage * lay.perPage();
        int end = Math.min(total, start + lay.perPage());
        for (int i = start; i < end; i++) {
            Rect slot = lay.slotRect(i - start);
            if (slot == null) {
                continue;
            }
            boolean hovered = slot.contains(mouseX, mouseY);
            drawOverlaySlot(g, p, slot, hovered, trans);
            String key = config.bookmarks.get(i);
            ItemStack stack = key.startsWith("minecraft:")
                    ? stackFactory.getStackForVanilla(key, 1)
                    : stackFactory.getStackForSlimefun(key, 1);
            g.fakeItem(stack, slot.x() + 1, slot.y() + 1);
        }
    }

    private void renderFilterTabs(GuiGraphicsExtractor g, Font font, Palette p, Rect tabBar, int mouseX, int mouseY) {
        List<FilterTab> tabs = index.filterTabs();
        List<Rect> rects = OverlayLayout.computeTabRects(tabBar, tabs.size());
        String activeId = activeAddonId();
        boolean trans = config.transparentOverlay;

        for (int i = 0; i < tabs.size() && i < rects.size(); i++) {
            FilterTab tab = tabs.get(i);
            Rect r = rects.get(i);
            boolean active = tab.id().equals(activeId);
            boolean hov = r.contains(mouseX, mouseY);

            if (trans) {
                int bg = active ? 0x88141A24 : (hov ? p.transparentBtnHover() : 0x38000000);
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
                if (active) {
                    g.outline(r.x(), r.y(), r.w(), r.h(), 0xBBFACC15);
                    g.fill(r.x() + 1, r.y() + r.h() - 2, r.x() + r.w() - 1, r.y() + r.h() - 1, 0xFFFACC15);
                } else if (hov) {
                    g.outline(r.x(), r.y(), r.w(), r.h(), p.slotHoverBorder());
                }
            } else {
                int bg = active ? p.tabActiveBg() : (hov ? p.buttonHoverBg() : p.tabInactiveBg());
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
                g.outline(r.x(), r.y(), r.w(), r.h(), p.panelBorder());
                if (active && p.topAccent() != 0) {
                    g.fill(r.x() + 1, r.y() + r.h() - 2, r.x() + r.w() - 1, r.y() + r.h() - 1, p.topAccent());
                }
            }

            ItemStack icon = stackFactory.getStackForIcon(tab.icon());
            int fg = active ? (trans ? 0xFFFACC15 : p.textPrimary()) : (trans ? 0xFFE5E7EB : p.textMuted());
            boolean shadow = trans || p.textShadow();

            if (r.w() >= 40) {
                g.fakeItem(icon, r.x() + 2, r.y() + 1);
                int labelX = r.x() + 20;
                int maxLabelW = Math.max(8, r.x() + r.w() - labelX - 2);
                String lbl = font.plainSubstrByWidth(tab.shortLabel(), maxLabelW);
                g.text(font, lbl, labelX, r.y() + 5, fg, shadow);
            } else {
                g.fakeItem(icon, r.x() + (r.w() - 16) / 2, r.y() + 1);
            }
        }
    }

    private FilterTab getHoveredTab(double mx, double my) {
        if (!lastRight.visible() || lastRight.tabBar().w() <= 0 || !lastRight.tabBar().contains(mx, my)) {
            return null;
        }
        List<FilterTab> tabs = index.filterTabs();
        List<Rect> rects = OverlayLayout.computeTabRects(lastRight.tabBar(), tabs.size());
        for (int i = 0; i < tabs.size() && i < rects.size(); i++) {
            if (rects.get(i).contains(mx, my)) {
                return tabs.get(i);
            }
        }
        return null;
    }

    public static void drawPanelBox(GuiGraphicsExtractor g, Palette p, Rect panel, Rect header) {
        if (p.hardShadow() != 0) {
            g.fill(panel.x() + 2, panel.y() + 2, panel.x() + panel.w() + 2, panel.y() + panel.h() + 2, p.hardShadow());
        }
        g.fill(panel.x(), panel.y(), panel.x() + panel.w(), panel.y() + panel.h(), p.panelBg());
        if (header != null && header.w() > 0) {
            g.fill(panel.x() + 1, panel.y() + 1, panel.x() + panel.w() - 1, header.y() + header.h(), p.headerBg());
        }
        if (p.topAccent() != 0) {
            g.fill(panel.x() + 1, panel.y() + 1, panel.x() + panel.w() - 1, panel.y() + 3, p.topAccent());
        }
        g.outline(panel.x(), panel.y(), panel.w(), panel.h(), p.panelBorder());
    }

    public static void drawSmallButton(GuiGraphicsExtractor g, Font font, Palette p, Rect r, String label, int mx, int my) {
        boolean hov = r.contains(mx, my);
        g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), hov ? p.buttonHoverBg() : p.buttonBg());
        g.outline(r.x(), r.y(), r.w(), r.h(), p.panelBorder());
        drawCenteredLabel(g, font, label, r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, p.textPrimary(), p.textShadow());
    }

    private static void drawHeaderButton(GuiGraphicsExtractor g, Font font, Palette p, Rect r, String label, int mx, int my, boolean transparent) {
        if (!transparent) {
            drawSmallButton(g, font, p, r, label, mx, my);
            return;
        }
        boolean hov = r.contains(mx, my);
        g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), hov ? p.transparentBtnHover() : p.transparentBtnBg());
        if (hov) {
            g.outline(r.x(), r.y(), r.w(), r.h(), p.slotHoverBorder());
        }
        int fg = hov ? 0xFFFFFFFF : 0xFFE5E7EB;
        drawCenteredLabel(g, font, label, r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, fg, true);
    }

    private static void drawOverlaySlot(GuiGraphicsExtractor g, Palette p, Rect slot, boolean hovered, boolean transparent) {
        if (transparent) {
            if (hovered) {
                g.fill(slot.x(), slot.y(), slot.x() + slot.w(), slot.y() + slot.h(), p.slotHoverBg());
                g.outline(slot.x(), slot.y(), slot.w(), slot.h(), p.slotHoverBorder());
            }
            return;
        }
        g.fill(slot.x(), slot.y(), slot.x() + slot.w(), slot.y() + slot.h(), hovered ? p.slotHoverBg() : p.slotBg());
        if (hovered) {
            g.outline(slot.x(), slot.y(), slot.w(), slot.h(), p.slotHoverBorder());
        }
    }

    public static void drawCenteredLabel(GuiGraphicsExtractor g, Font font, String text, int cx, int y, int color, boolean shadow) {
        int w = font.width(text);
        g.text(font, text, cx - w / 2, y, color, shadow);
    }

    public static void drawCenteredLabel(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int color, boolean shadow) {
        int w = font.width(text);
        g.text(font, text, cx - w / 2, y, color, shadow);
    }

    public void renderItemTooltip(GuiGraphicsExtractor g, Font font, ItemStack stack, String itemKey, int mx, int my) {
        var sf = index.getItem(itemKey);
        List<Component> lines = new ArrayList<>();
        lines.add(SlimefunStackFactory.tooltipTitle(stack, sf));
        var lore = stack.get(net.minecraft.core.component.DataComponents.LORE);
        if (lore != null) {
            lines.addAll(lore.lines());
        }
        if (sf != null) {
            ItemGroupDef grp = index.getGroup(sf.group());
            String groupName = grp != null ? grp.name() : sf.group();
            AddonDef addon = index.getAddon(sf.addon());
            String addonName = addon != null ? addon.name() : "Slimefun";
            lines.add(Component.literal(addonName + ": " + sf.id() + "  [" + groupName + "]")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            lines.add(Component.literal(itemKey).withStyle(ChatFormatting.DARK_GRAY));
        }
        lines.add(Component.translatable("sfrecipes.tooltip.controls").withStyle(ChatFormatting.BLUE));
        g.setComponentTooltipForNextFrame(font, lines, mx, my);
    }

    private void applyPaletteToSearch(Palette p) {
        boolean trans = config.transparentOverlay;
        if (p == lastPalette && Boolean.valueOf(trans).equals(lastTransparent)) {
            return;
        }
        lastPalette = p;
        lastTransparent = trans;
        searchBox.setTextColor(trans ? 0xFFF9FAFB : p.textPrimary());
        searchBox.setTextColorUneditable(trans ? 0xFFF9FAFB : p.textPrimary());
        searchBox.setTextShadow(trans || p.textShadow());
        searchBox.setHint(Component.translatable("sfrecipes.search.placeholder")
                .withStyle(Style.EMPTY.withColor(trans ? 0xFF9CA3AF : p.hintColor())));
    }

    public String getHoveredKey(double mx, double my) {
        if (!config.overlayVisible) {
            return null;
        }
        if (lastRight.visible()) {
            int idx = lastRight.slotIndexAt(mx, my);
            if (idx >= 0) {
                int abs = rightPage * lastRight.perPage() + idx;
                if (abs >= 0 && abs < filtered.size()) {
                    return filtered.get(abs).key();
                }
            }
        }
        if (lastLeft.visible()) {
            int idx = lastLeft.slotIndexAt(mx, my);
            if (idx >= 0) {
                int abs = leftPage * lastLeft.perPage() + idx;
                if (abs >= 0 && abs < config.bookmarks.size()) {
                    return config.bookmarks.get(abs);
                }
            }
        }
        return null;
    }

    public boolean handleMouseClick(
            MouseButtonEvent event,
            Screen screen,
            BiConsumer<String, Boolean> onOpenItem,
            Runnable onOpenConfig,
            Runnable onOpenPlanner
    ) {
        if (!config.overlayVisible) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        int btn = event.button();

        if (lastRight.visible()) {
            if (lastRight.prevBtn().contains(mx, my)) {
                int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) lastRight.perPage()));
                rightPage = (rightPage - 1 + totalPages) % totalPages;
                return true;
            }
            if (lastRight.nextBtn().contains(mx, my)) {
                int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) lastRight.perPage()));
                rightPage = (rightPage + 1) % totalPages;
                return true;
            }
            if (lastRight.planBtn().w() > 0 && lastRight.planBtn().contains(mx, my)) {
                if (onOpenPlanner != null) {
                    onOpenPlanner.run();
                }
                return true;
            }
            if (lastRight.actionBtn().contains(mx, my)) {
                if (onOpenConfig != null) {
                    onOpenConfig.run();
                }
                return true;
            }
            FilterTab clickedTab = getHoveredTab(mx, my);
            if (clickedTab != null) {
                config.activeAddonTab = clickedTab.id();
                config.saveDefault();
                refreshFiltered();
                return true;
            }
            if (lastRight.clearBtn().contains(mx, my)) {
                searchBox.setValue("");
                setSearchFocused(false, screen);
                return true;
            }
            if (lastRight.searchBar().contains(mx, my)) {
                if (btn == 1) {
                    searchBox.setValue("");
                    setSearchFocused(true, screen);
                } else if (btn == 0) {
                    setSearchFocused(true, screen);
                    searchBox.mouseClicked(event, false);
                }
                return true;
            }
            int idx = lastRight.slotIndexAt(mx, my);
            if (idx >= 0) {
                int abs = rightPage * lastRight.perPage() + idx;
                if (abs >= 0 && abs < filtered.size()) {
                    String key = filtered.get(abs).key();
                    setSearchFocused(false, screen);
                    if (btn == 2) {
                        config.toggleBookmark(key);
                    } else {
                        onOpenItem.accept(key, btn == 1);
                    }
                    return true;
                }
            }
        }

        if (lastLeft.visible()) {
            if (lastLeft.prevBtn().contains(mx, my)) {
                int totalPages = Math.max(1, (int) Math.ceil(config.bookmarks.size() / (double) lastLeft.perPage()));
                leftPage = (leftPage - 1 + totalPages) % totalPages;
                return true;
            }
            if (lastLeft.nextBtn().contains(mx, my)) {
                int totalPages = Math.max(1, (int) Math.ceil(config.bookmarks.size() / (double) lastLeft.perPage()));
                leftPage = (leftPage + 1) % totalPages;
                return true;
            }
            int idx = lastLeft.slotIndexAt(mx, my);
            if (idx >= 0) {
                int abs = leftPage * lastLeft.perPage() + idx;
                if (abs >= 0 && abs < config.bookmarks.size()) {
                    String key = config.bookmarks.get(abs);
                    setSearchFocused(false, screen);
                    if (btn == 2) {
                        config.toggleBookmark(key);
                    } else {
                        onOpenItem.accept(key, btn == 1);
                    }
                    return true;
                }
            }
        }

        if (isSearchFocused()) {
            setSearchFocused(false, screen);
        }
        return false;
    }

    public boolean handleMouseScroll(double mx, double my, double scrollY) {
        if (!config.overlayVisible || scrollY == 0) {
            return false;
        }
        int delta = scrollY > 0 ? -1 : 1;
        if (lastRight.visible() && lastRight.tabBar().w() > 0 && lastRight.tabBar().contains(mx, my)) {
            List<FilterTab> tabs = index.filterTabs();
            if (tabs.size() > 1) {
                String curId = activeAddonId();
                int curIdx = 0;
                for (int i = 0; i < tabs.size(); i++) {
                    if (tabs.get(i).id().equals(curId)) {
                        curIdx = i;
                        break;
                    }
                }
                int nextIdx = (curIdx + delta + tabs.size()) % tabs.size();
                config.activeAddonTab = tabs.get(nextIdx).id();
                config.saveDefault();
                refreshFiltered();
            }
            return true;
        }
        if (lastRight.visible() && lastRight.panel().contains(mx, my)) {
            int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) lastRight.perPage()));
            rightPage = (rightPage + delta + totalPages) % totalPages;
            return true;
        }
        if (lastLeft.visible() && lastLeft.panel().contains(mx, my)) {
            int totalPages = Math.max(1, (int) Math.ceil(config.bookmarks.size() / (double) lastLeft.perPage()));
            leftPage = (leftPage + delta + totalPages) % totalPages;
            return true;
        }
        return false;
    }

    public boolean handleKeyPressed(KeyEvent event, Screen screen) {
        if (!isSearchFocused()) {
            return false;
        }
        if (isOtherEditBoxFocused(screen)) {
            setSearchFocused(false, screen);
            return false;
        }
        if (event.isEscape() || event.isConfirmation()) {
            setSearchFocused(false, screen);
            return true;
        }
        int k = event.key();
        if ((k >= InputConstants.KEY_F1 && k <= InputConstants.KEY_F12)
                || k == InputConstants.KEY_LSHIFT || k == InputConstants.KEY_RSHIFT
                || k == InputConstants.KEY_LCONTROL || k == InputConstants.KEY_RCONTROL) {
            return false;
        }
        searchBox.keyPressed(event);
        return true;
    }

    public boolean handleCharTyped(CharacterEvent event, Screen screen) {
        if (!isSearchFocused()) {
            return false;
        }
        if (isOtherEditBoxFocused(screen)) {
            setSearchFocused(false, screen);
            return false;
        }
        searchBox.charTyped(event);
        return true;
    }
}
