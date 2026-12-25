package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeCard;
import id.arunika.sfrecipes.data.NetworksWiki;
import id.arunika.sfrecipes.data.SlimefunWiki;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.RecipeTypeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * Center JEI-style 3x3 Recipe & Uses viewer screen with RecipeType tabs,
 * Ancient Altar catalyst highlight, Multiblock world info, clickable ingredient drill-down,
 * navigation history (Backspace), and live right/left JEI panels.
 */
public final class RecipeViewerScreen extends Screen {
    public record ViewRequest(String itemKey, boolean usesMode) {
    }

    private static final int BOX_W = 214;
    private static final int BOX_H = 190;
    private static final int BOX_W_6X6 = 228;
    private static final int BOX_H_6X6 = 226;
    private static final int TAB_W = 24;
    private static final int TAB_H = 22;
    private static final int MAX_VISIBLE_TABS = 7;

    private final Screen returnScreen;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;
    private final Deque<ViewRequest> history = new ArrayDeque<>();

    private ItemPanelsRenderer panels;
    private ViewRequest current;
    private List<Map.Entry<String, List<RecipeDef>>> tabs = List.of();
    private int tabIndex = 0;
    private int tabScroll = 0;
    private int recipeIndex = 0;
    /** [hud-resep-pin] jumlah untuk Pin; pinQtyFor = resep yang jumlahnya sedang diatur. */
    private int pinQty = 1;
    private RecipeDef pinQtyFor = null;

    public RecipeViewerScreen(
            Screen returnScreen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            ViewRequest initial
    ) {
        super(Component.literal("Slimefun Recipe Viewer"));
        this.returnScreen = returnScreen;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;
        loadRequest(initial, false);
    }

    @Override
    protected void init() {
        this.panels = new ItemPanelsRenderer(this.minecraft, index, stackFactory, this.font);
        this.addWidget(this.panels.getSearchBox());
    }

    private RecipeDef activeRecipe() {
        if (tabs.isEmpty() || tabIndex < 0 || tabIndex >= tabs.size()) {
            return null;
        }
        List<RecipeDef> list = tabs.get(tabIndex).getValue();
        if (list.isEmpty()) {
            return null;
        }
        int safeIdx = recipeIndex >= list.size() ? 0 : recipeIndex;
        return list.get(safeIdx);
    }

    private boolean isActiveRecipe6x6() {
        RecipeDef r = activeRecipe();
        return r != null && r.grid() != null && r.grid().size() == 36;
    }

    private int currentBoxW() {
        return isActiveRecipe6x6() ? BOX_W_6X6 : BOX_W;
    }

    private int currentBoxH() {
        return isActiveRecipe6x6() ? BOX_H_6X6 : BOX_H;
    }

    private int currentBoxX() {
        return (this.width - currentBoxW()) / 2;
    }

    private int currentBoxY() {
        return Math.max(TAB_H + 4, (this.height - currentBoxH()) / 2 + 8);
    }

    private void loadRequest(ViewRequest req, boolean pushHistory) {
        if (req == null || req.itemKey() == null) {
            return;
        }
        List<RecipeDef> found = req.usesMode()
                ? index.getUsesFor(req.itemKey())
                : index.getRecipesFor(req.itemKey());
        if (found.isEmpty()) {
            // If no recipes found for the clicked mode, try the opposite mode gracefully
            List<RecipeDef> alt = req.usesMode()
                    ? index.getRecipesFor(req.itemKey())
                    : index.getUsesFor(req.itemKey());
            if (alt.isEmpty()) {
                return;
            }
            req = new ViewRequest(req.itemKey(), !req.usesMode());
            found = alt;
        }
        if (pushHistory && this.current != null && !this.current.equals(req)) {
            this.history.push(this.current);
        }
        this.current = req;
        Map<String, List<RecipeDef>> grouped = index.groupByRecipeType(found);
        this.tabs = new ArrayList<>(grouped.entrySet());
        this.tabIndex = 0;
        this.tabScroll = 0;
        this.recipeIndex = 0;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tickDelta) {
        super.extractRenderState(g, mouseX, mouseY, tickDelta);
        Palette p = panels.resolvePalette();

        if (config.transparentOverlay) {
            g.fill(0, 0, this.width, this.height, 0x44000000);
        } else {
            g.fill(0, 0, this.width, this.height, 0x77000000);
        }

        int bx = currentBoxX();
        int by = currentBoxY();
        int bw = currentBoxW();
        int bh = currentBoxH();

        // Render left/right JEI panels around the center recipe box
        panels.render(g, this.font, this.width, this.height, bx, bx + bw, mouseX, mouseY, tickDelta);

        // Render inactive RecipeType tabs behind the main panel border, then fuse active tab on top
        renderTabsPass(g, p, mouseX, mouseY, false);

        // Main recipe box
        Rect box = new Rect(bx, by, bw, bh);
        Rect hdr = new Rect(bx + 4, by + 4, bw - 8, 22);
        ItemPanelsRenderer.drawPanelBox(g, p, box, hdr);

        renderTabsPass(g, p, mouseX, mouseY, true);

        // Header controls: Back, Title, [DNA / Breed / Tinker Wiki], Plan button, Bookmark star, Close
        boolean gceCtx = isGceContext();
        boolean cltCtx = !gceCtx && isCultivationContext();
        boolean stCtx = !gceCtx && !cltCtx && isSlimeTinkerContext();
        boolean sfCtx = isBasicMachineContext();
        boolean ntwCtx = isNetworksContext();
        Rect backBtn = backBtnRect();
        Rect wikiBtn = wikiBtnRect();
        Rect cltWikiBtn = cltWikiBtnRect();
        Rect stWikiBtn = stWikiBtnRect();
        Rect planBtn = planBtnRect();
        Rect starBtn = starBtnRect();
        Rect closeBtn = closeBtnRect();
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, backBtn, "<-", mouseX, mouseY);
        if (gceCtx) {
            ItemPanelsRenderer.drawSmallButton(g, this.font, p, wikiBtn,
                    Component.translatable("sfrecipes.gce.wiki_btn").getString(), mouseX, mouseY);
        } else if (cltCtx) {
            ItemPanelsRenderer.drawSmallButton(g, this.font, p, cltWikiBtn,
                    Component.translatable("sfrecipes.clt.wiki_btn").getString(), mouseX, mouseY);
        } else if (stCtx) {
            ItemPanelsRenderer.drawSmallButton(g, this.font, p, stWikiBtn,
                    Component.translatable("sfrecipes.st.wiki_btn").getString(), mouseX, mouseY);
        } else if (ntwCtx || sfCtx) {
            ItemPanelsRenderer.drawSmallButton(g, this.font, p, ntwWikiBtnRect(),
                    Component.translatable("sfrecipes.ntw.wiki_btn").getString(), mouseX, mouseY);
        }
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, planBtn, "P", mouseX, mouseY);
        boolean starred = config.isBookmarked(current.itemKey());
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, starBtn, starred ? "★" : "☆", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, closeBtn, "x", mouseX, mouseY);

        String itemName = index.getDisplayName(current.itemKey());
        String titleStr = Component.translatable(
                current.usesMode() ? "sfrecipes.viewer.uses_of" : "sfrecipes.viewer.recipes_of",
                itemName
        ).getString();
        String trimmedTitle = this.font.plainSubstrByWidth(titleStr, bw - ((cltCtx || stCtx) ? 122 : ((gceCtx || ntwCtx) ? 114 : 86)));
        g.text(this.font, trimmedTitle, backBtn.x() + backBtn.w() + 5, by + 10, p.textPrimary(), p.textShadow());

        if (tabs.isEmpty()) {
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, Component.translatable("sfrecipes.viewer.no_recipes"),
                    bx + bw / 2, by + bh / 2, p.textMuted(), p.textShadow());
            return;
        }

        var activeTab = tabs.get(tabIndex);
        RecipeTypeDef rt = index.getRecipeType(activeTab.getKey());
        List<RecipeDef> tabRecipes = activeTab.getValue();
        if (recipeIndex >= tabRecipes.size()) {
            recipeIndex = 0;
        }
        RecipeDef recipe = tabRecipes.get(recipeIndex);
        boolean is6x6 = recipe.grid().size() == 36;

        // Sub-header: machine name & recipe page counter (< 1/N >)
        int subY = by + 30;
        String machineName = rt != null ? rt.name() : activeTab.getKey();
        g.text(this.font, this.font.plainSubstrByWidth(machineName, bw - 76), bx + 8, subY + 3, p.textPrimary(), p.textShadow());

        Rect prevRec = prevRecipeRect();
        Rect nextRec = nextRecipeRect();
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, prevRec, "<", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, nextRec, ">", mouseX, mouseY);
        String recPage = (recipeIndex + 1) + "/" + tabRecipes.size();
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, recPage, (prevRec.x() + prevRec.w() + nextRec.x()) / 2, subY + 3, p.textMuted(), p.textShadow());

        // 3x3 or 6x6 Crafting Grid + Process Arrow + Output Slot
        long nowMs = System.currentTimeMillis();
        int gridDim = is6x6 ? 6 : 3;
        int cell = is6x6 ? 19 : 22;
        int slotSz = is6x6 ? 18 : 20;
        int itemPad = is6x6 ? 1 : 2;
        int gridX = bx + (is6x6 ? 12 : 14);
        int gridY = by + (is6x6 ? 50 : 54);
        int gridSpan = cell * gridDim;

        // Grid backdrop
        MinecraftGuiDraw.drawInsetPanel(g, p, new Rect(gridX - 3, gridY - 3, gridSpan + 6, gridSpan + 6),
                p.headerBg(), p.panelBorder());

        SlotIngredient hoveredIng = null;
        int hoveredSlotIdx = -1;

        int maxSlots = Math.min(gridDim * gridDim, recipe.grid().size());
        for (int i = 0; i < maxSlots; i++) {
            int col = i % gridDim;
            int row = i / gridDim;
            Rect sr = new Rect(gridX + col * cell, gridY + row * cell, slotSz, slotSz);
            boolean isCatalyst = "ANCIENT_ALTAR".equals(recipe.recipeType()) && i == 4;
            boolean hov = sr.contains(mouseX, mouseY);

            MinecraftGuiDraw.drawItemSlot(g, p, sr, hov, isCatalyst, false);

            SlotIngredient ing = recipe.grid().get(i);
            if (ing != null) {
                ItemStack st = stackFactory.getStackForSlot(ing, nowMs);
                g.fakeItem(st, sr.x() + itemPad, sr.y() + itemPad);
                if (ing.count() > 1) {
                    String qtyLbl = ing.count() > 999 ? PlannerState.compactQty(ing.count()) : Integer.toString(ing.count());
                    g.itemDecorations(this.font, st, sr.x() + itemPad, sr.y() + itemPad, qtyLbl);
                }
                if (hov) {
                    hoveredIng = ing;
                    hoveredSlotIdx = i;
                }
            }
        }

        // Machine icon + arrow in middle column
        int arrowCx = gridX + gridSpan + (is6x6 ? 24 : 31);
        int arrowCy = gridY + gridSpan / 2;
        if (rt != null) {
            ItemStack rtIcon = stackFactory.getStackForIcon(rt.icon());
            g.fakeItem(rtIcon, arrowCx - 8, arrowCy - 20);
        }
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, "-->", arrowCx, arrowCy - 1, p.textPrimary(), p.textShadow());

        // Output slot
        Rect outRect = outputSlotRect();
        boolean outHov = outRect.contains(mouseX, mouseY);
        if (p.minecraftNative()) {
            MinecraftGuiDraw.drawItemSlot(g, p, outRect, outHov, false, false);
        } else {
            if (p.hardShadow() != 0) {
                g.fill(outRect.x() + 2, outRect.y() + 2, outRect.x() + outRect.w() + 2, outRect.y() + outRect.h() + 2, p.hardShadow());
            }
            g.fill(outRect.x(), outRect.y(), outRect.x() + outRect.w(), outRect.y() + outRect.h(), outHov ? p.slotHoverBg() : p.outputBg());
            g.outline(outRect.x(), outRect.y(), outRect.w(), outRect.h(), outHov ? p.slotHoverBorder() : p.outputBorder());
        }

        SlotIngredient out = recipe.output();
        ItemStack outStack = stackFactory.getStackForSlot(out, nowMs);
        g.fakeItem(outStack, outRect.x() + 5, outRect.y() + 5);
        if (out.count() > 1) {
            g.itemDecorations(this.font, outStack, outRect.x() + 5, outRect.y() + 5, Integer.toString(out.count()));
        }
        if (outHov) {
            hoveredIng = out;
        }

        // [hud-resep-pin] - jumlah + Pin
        syncPinQty(recipe);
        boolean pinned = RecipeCard.isPinned(config, recipe);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, pinMinusRect(), "-", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, pinPlusRect(), "+", mouseX, mouseY);
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, "x" + pinQty,
                (pinMinusRect().x() + 12 + pinPlusRect().x()) / 2, pinMinusRect().y() + 3, p.textPrimary(), p.textShadow());
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, pinBtnRect(),
                Component.translatable(pinned ? "sfrecipes.viewer.unpin" : "sfrecipes.viewer.pin").getString(), mouseX, mouseY);

        // Footer info inside recipe box (shape mode, meta_note, output note, control hints)
        int infoY = gridY + gridSpan + (is6x6 ? 8 : 12);
        String shapeBadge = shapeLabel(recipe.shapeMode());
        if (recipe.metaNote() != null && !recipe.metaNote().isBlank()) {
            shapeBadge += " | " + recipe.metaNote();
        }
        g.text(this.font, this.font.plainSubstrByWidth(shapeBadge, bw - 16), bx + 8, infoY, p.textPrimary(), p.textShadow());

        if (out.note() != null && !out.note().isBlank()) {
            g.text(this.font, this.font.plainSubstrByWidth(out.note(), bw - 16), bx + 8, infoY + 12, p.textMuted(), p.textShadow());
        } else if ("MULTIBLOCK".equals(recipe.recipeType())) {
            g.text(this.font, "Build 3x3 structure in the world", bx + 8, infoY + 12, p.textMuted(), p.textShadow());
        } else if ("ANCIENT_ALTAR".equals(recipe.recipeType())) {
            g.text(this.font, "Center = Catalyst | 8 outer = Pedestals", bx + 8, infoY + 12, p.textMuted(), p.textShadow());
        }

        g.text(this.font, Component.translatable("sfrecipes.tooltip.left_right"), bx + 8, by + bh - 15, p.hintColor(), p.textShadow());

        // Tooltip for center grid / output / tabs
        if (hoveredIng != null) {
            renderIngredientTooltip(g, hoveredIng, nowMs, hoveredSlotIdx == 4 && "ANCIENT_ALTAR".equals(recipe.recipeType()), mouseX, mouseY);
        } else if (backBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.viewer.back")), mouseX, mouseY);
        } else if (gceCtx && wikiBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.gce.wiki_btn_tip")), mouseX, mouseY);
        } else if (cltCtx && cltWikiBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.clt.wiki_btn_tip")), mouseX, mouseY);
        } else if (stCtx && stWikiBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.st.wiki_btn_tip")), mouseX, mouseY);
        } else if (ntwCtx && ntwWikiBtnRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.ntw.wiki_btn_tip")), mouseX, mouseY);
        } else if (sfCtx && ntwWikiBtnRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.sf.wiki_btn_tip")), mouseX, mouseY);
        } else if (planBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.planner.open_btn")), mouseX, mouseY);
        } else if (pinBtnRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.viewer.pin.tooltip")), mouseX, mouseY);
        } else if (pinQtyRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.viewer.pin_qty.tooltip")), mouseX, mouseY);
        } else if (closeBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.viewer.close")), mouseX, mouseY);
        } else {
            renderTabTooltip(g, mouseX, mouseY);
        }
    }

    private void renderTabsPass(GuiGraphicsExtractor g, Palette p, int mx, int my, boolean activePass) {
        if (tabs.isEmpty()) {
            return;
        }
        int visible = Math.min(MAX_VISIBLE_TABS, tabs.size() - tabScroll);
        int startX = currentBoxX() + 8;
        int ty = currentBoxY() - TAB_H + 2;

        if (tabs.size() > MAX_VISIBLE_TABS) {
            if (!activePass) {
                ItemPanelsRenderer.drawSmallButton(g, this.font, p, tabPrevRect(), "<", mx, my);
                ItemPanelsRenderer.drawSmallButton(g, this.font, p, tabNextRect(), ">", mx, my);
            }
            startX += 16;
        }

        for (int i = 0; i < visible; i++) {
            int tIdx = tabScroll + i;
            boolean active = tIdx == tabIndex;
            if (active != activePass) {
                continue;
            }
            Rect tr = new Rect(startX + i * (TAB_W + 2), ty, TAB_W, TAB_H);
            boolean hov = tr.contains(mx, my);
            MinecraftGuiDraw.drawTopTab(g, p, tr, active, hov, false);

            String rtKey = tabs.get(tIdx).getKey();
            RecipeTypeDef rt = index.getRecipeType(rtKey);
            ItemStack icon = stackFactory.getStackForIcon(rt != null ? rt.icon() : null);
            g.fakeItem(icon, tr.x() + 4, tr.y() + (active ? 3 : 4));
        }
    }

    private void renderTabTooltip(GuiGraphicsExtractor g, int mx, int my) {
        int visible = Math.min(MAX_VISIBLE_TABS, tabs.size() - tabScroll);
        int startX = currentBoxX() + 8 + (tabs.size() > MAX_VISIBLE_TABS ? 16 : 0);
        int ty = currentBoxY() - TAB_H + 2;
        for (int i = 0; i < visible; i++) {
            int tIdx = tabScroll + i;
            Rect tr = new Rect(startX + i * (TAB_W + 2), ty, TAB_W, TAB_H);
            if (tr.contains(mx, my)) {
                var e = tabs.get(tIdx);
                RecipeTypeDef rt = index.getRecipeType(e.getKey());
                String name = rt != null ? rt.name() : e.getKey();
                g.setComponentTooltipForNextFrame(
                        this.font,
                        List.of(Component.literal(name + " (" + e.getValue().size() + ")")),
                        mx, my
                );
                return;
            }
        }
    }

    private void renderIngredientTooltip(
            GuiGraphicsExtractor g,
            SlotIngredient ing,
            long nowMs,
            boolean isCatalyst,
            int mx,
            int my
    ) {
        ItemStack st = stackFactory.getStackForSlot(ing, nowMs);
        var sf = "sf".equals(ing.kind()) ? index.getItem(ing.id()) : null;
        List<Component> lines = new ArrayList<>();
        lines.add(SlimefunStackFactory.tooltipTitle(st, sf));
        var lore = st.get(net.minecraft.core.component.DataComponents.LORE);
        if (lore != null) {
            lines.addAll(lore.lines());
        }
        if ("tag".equals(ing.kind())) {
            lines.add(Component.translatable("sfrecipes.tooltip.tag", ing.name()).withStyle(ChatFormatting.YELLOW));
        }
        if (isCatalyst) {
            lines.add(Component.translatable("sfrecipes.tooltip.catalyst").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (ing.count() > 1) {
            lines.add(Component.literal("Count: " + CraftPlanner.formatStacks(ing.count())).withStyle(ChatFormatting.YELLOW));
        }
        if (ing.note() != null && !ing.note().isBlank()) {
            lines.add(Component.literal(ing.note()).withStyle(ChatFormatting.GOLD));
        }
        lines.add(Component.translatable("sfrecipes.tooltip.controls").withStyle(ChatFormatting.BLUE));
        g.setComponentTooltipForNextFrame(this.font, lines, mx, my);
    }

    private String shapeLabel(String mode) {
        return switch (mode) {
            case "shaped" -> Component.translatable("sfrecipes.viewer.shaped").getString();
            case "shaped_6x6" -> Component.translatable("sfrecipes.viewer.shaped_6x6").getString();
            case "shapeless" -> Component.translatable("sfrecipes.viewer.shapeless").getString();
            case "altar_ring" -> Component.translatable("sfrecipes.viewer.altar").getString();
            case "multiblock_3x3" -> Component.translatable("sfrecipes.viewer.multiblock").getString();
            case "drop" -> Component.translatable("sfrecipes.viewer.drop").getString();
            case "breeding" -> Component.translatable("sfrecipes.viewer.breeding").getString();
            default -> Component.translatable("sfrecipes.viewer.process").getString();
        };
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (panels.handleMouseClick(event, this, (key, uses) -> loadRequest(new ViewRequest(key, uses), true),
                () -> this.minecraft.gui.setScreen(new ViewerConfigScreen(this)),
                () -> this.minecraft.gui.setScreen(new CraftPlannerScreen(this, index, stackFactory, current.itemKey(), 1)))) {
            return true;
        }
        double mx = event.x();
        double my = event.y();
        int btn = event.button();

        if (backBtnRect().contains(mx, my)) {
            goBack();
            return true;
        }
        if (isGceContext() && wikiBtnRect().contains(mx, my)) {
            this.minecraft.gui.setScreen(new GceGeneticsWikiScreen(this, index, stackFactory, current.itemKey()));
            return true;
        }
        if (!isGceContext() && isCultivationContext() && cltWikiBtnRect().contains(mx, my)) {
            this.minecraft.gui.setScreen(new CultivationBreedingWikiScreen(this, index, stackFactory, current.itemKey()));
            return true;
        }
        if (!isGceContext() && !isCultivationContext() && isSlimeTinkerContext() && stWikiBtnRect().contains(mx, my)) {
            this.minecraft.gui.setScreen(new SlimeTinkerWikiScreen(this, index, stackFactory, current.itemKey()));
            return true;
        }
        if (isNetworksContext() && ntwWikiBtnRect().contains(mx, my)) {
            this.minecraft.gui.setScreen(new NetworksWikiScreen(this, index, stackFactory, current.itemKey()));
            return true;
        }
        if (isBasicMachineContext() && ntwWikiBtnRect().contains(mx, my)) {
            this.minecraft.gui.setScreen(new SlimefunWikiScreen(this, index, stackFactory, current.itemKey()));
            return true;
        }
        if (planBtnRect().contains(mx, my)) {
            this.minecraft.gui.setScreen(new CraftPlannerScreen(this, index, stackFactory, current.itemKey(), 1, event.hasShiftDown()));
            return true;
        }
        if (closeBtnRect().contains(mx, my)) {
            onClose();
            return true;
        }
        if (starBtnRect().contains(mx, my)) {
            config.toggleBookmark(current.itemKey());
            return true;
        }
        if (activeRecipe() != null) {
            if (pinBtnRect().contains(mx, my)) {
                togglePin();
                return true;
            }
            if (pinMinusRect().contains(mx, my) || pinPlusRect().contains(mx, my)) {
                changePinQty(pinPlusRect().contains(mx, my) ? 1 : -1, event.hasShiftDown());
                return true;
            }
        }
        if (!tabs.isEmpty()) {
            if (prevRecipeRect().contains(mx, my)) {
                int sz = tabs.get(tabIndex).getValue().size();
                recipeIndex = (recipeIndex - 1 + sz) % sz;
                return true;
            }
            if (nextRecipeRect().contains(mx, my)) {
                int sz = tabs.get(tabIndex).getValue().size();
                recipeIndex = (recipeIndex + 1) % sz;
                return true;
            }
            if (tabs.size() > MAX_VISIBLE_TABS) {
                if (tabPrevRect().contains(mx, my)) {
                    tabScroll = Math.max(0, tabScroll - 1);
                    return true;
                }
                if (tabNextRect().contains(mx, my)) {
                    tabScroll = Math.min(tabs.size() - MAX_VISIBLE_TABS, tabScroll + 1);
                    return true;
                }
            }
            int visible = Math.min(MAX_VISIBLE_TABS, tabs.size() - tabScroll);
            int startX = currentBoxX() + 8 + (tabs.size() > MAX_VISIBLE_TABS ? 16 : 0);
            int ty = currentBoxY() - TAB_H + 2;
            for (int i = 0; i < visible; i++) {
                Rect tr = new Rect(startX + i * (TAB_W + 2), ty, TAB_W, TAB_H);
                if (tr.contains(mx, my)) {
                    tabIndex = tabScroll + i;
                    recipeIndex = 0;
                    return true;
                }
            }

            // Click on 3x3 ingredients or output slot
            SlotIngredient clicked = getIngredientAt(mx, my);
            if (clicked != null) {
                String targetKey = lookupKeyForIngredient(clicked);
                if (targetKey != null) {
                    if (btn == 2) {
                        config.toggleBookmark(targetKey);
                    } else {
                        loadRequest(new ViewRequest(targetKey, btn == 1), true);
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (panels.handleMouseScroll(mx, my, scrollY)) {
            return true;
        }
        if (activeRecipe() != null && scrollY != 0 && pinQtyRect().contains(mx, my)) {
            changePinQty(scrollY > 0 ? 1 : -1, false);
            return true;
        }
        if (!tabs.isEmpty() && scrollY != 0
                && new Rect(currentBoxX(), currentBoxY(), currentBoxW(), currentBoxH()).contains(mx, my)) {
            int sz = tabs.get(tabIndex).getValue().size();
            recipeIndex = (recipeIndex + (scrollY > 0 ? -1 : 1) + sz) % sz;
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (panels.handleKeyPressed(event, this)) {
            return true;
        }
        if (event.key() == InputConstants.KEY_BACKSPACE) {
            goBack();
            return true;
        }
        boolean wantPlan = SlimefunRecipeViewerClient.isPlanKey(event) || SlimefunRecipeViewerClient.isOpenPlannerKey(event);
        if (SlimefunRecipeViewerClient.isShowRecipesKey(event) || SlimefunRecipeViewerClient.isShowUsesKey(event)
                || SlimefunRecipeViewerClient.isBookmarkKey(event) || wantPlan) {
            double mx = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
            double my = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
            String key = panels.getHoveredKey(mx, my);
            if (key == null) {
                SlotIngredient ing = getIngredientAt(mx, my);
                key = ing != null ? lookupKeyForIngredient(ing) : null;
            }
            if (wantPlan) {
                String planKey = key != null ? key : (current != null ? current.itemKey() : null);
                this.minecraft.gui.setScreen(new CraftPlannerScreen(this, index, stackFactory, planKey, 1, event.hasShiftDown()));
                return true;
            }
            if (key != null) {
                if (SlimefunRecipeViewerClient.isBookmarkKey(event)) {
                    config.toggleBookmark(key);
                } else {
                    loadRequest(new ViewRequest(key, SlimefunRecipeViewerClient.isShowUsesKey(event)), true);
                }
                return true;
            }
        }
        if (SlimefunRecipeViewerClient.isToggleOverlayKey(event)) {
            config.overlayVisible = !config.overlayVisible;
            config.saveDefault();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (panels.handleCharTyped(event, this)) {
            return true;
        }
        return super.charTyped(event);
    }

    // [hud-resep-pin] resep yang sudah disematkan dibuka dengan jumlahnya; resep lain mulai dari satu kali craft
    private void syncPinQty(RecipeDef recipe) {
        if (recipe != pinQtyFor) {
            pinQtyFor = recipe;
            pinQty = RecipeCard.isPinned(config, recipe) ? config.pinnedRecipeQty : Math.max(1, recipe.output().count());
        }
    }

    private void changePinQty(int dir, boolean shift) {
        RecipeDef recipe = activeRecipe();
        syncPinQty(recipe);
        pinQty = RecipeCard.stepQty(pinQty, recipe.output().count(), dir, shift);
        if (RecipeCard.isPinned(config, recipe)) {
            RecipeCard.pin(config, recipe, pinQty);
            config.saveDefault();
        }
    }

    private void togglePin() {
        RecipeDef recipe = activeRecipe();
        syncPinQty(recipe);
        if (RecipeCard.isPinned(config, recipe)) {
            RecipeCard.unpin(config);
        } else {
            RecipeCard.pin(config, recipe, pinQty);
            config.plannerHudVisible = true; // kartu yang baru disematkan harus langsung terlihat
        }
        config.saveDefault();
    }

    private void goBack() {
        if (!history.isEmpty()) {
            this.current = history.pop();
            Map<String, List<RecipeDef>> grouped = index.groupByRecipeType(
                    this.current.usesMode() ? index.getUsesFor(this.current.itemKey()) : index.getRecipesFor(this.current.itemKey())
            );
            this.tabs = new ArrayList<>(grouped.entrySet());
            this.tabIndex = 0;
            this.tabScroll = 0;
            this.recipeIndex = 0;
        } else {
            onClose();
        }
    }

    private SlotIngredient getIngredientAt(double mx, double my) {
        RecipeDef recipe = activeRecipe();
        if (recipe == null) {
            return null;
        }
        boolean is6x6 = recipe.grid().size() == 36;
        int gridDim = is6x6 ? 6 : 3;
        int cell = is6x6 ? 19 : 22;
        int slotSz = is6x6 ? 18 : 20;
        int gridX = currentBoxX() + (is6x6 ? 12 : 14);
        int gridY = currentBoxY() + (is6x6 ? 50 : 54);
        int maxSlots = Math.min(gridDim * gridDim, recipe.grid().size());
        for (int i = 0; i < maxSlots; i++) {
            Rect sr = new Rect(gridX + (i % gridDim) * cell, gridY + (i / gridDim) * cell, slotSz, slotSz);
            if (sr.contains(mx, my)) {
                return recipe.grid().get(i);
            }
        }
        if (outputSlotRect().contains(mx, my)) {
            return recipe.output();
        }
        return null;
    }

    private String lookupKeyForIngredient(SlotIngredient ing) {
        if (ing == null) {
            return null;
        }
        if ("tag".equals(ing.kind()) && !ing.tagItems().isEmpty()) {
            int idx = (int) ((System.currentTimeMillis() / 1000L) % ing.tagItems().size());
            return ing.tagItems().get(idx);
        }
        return ing.id();
    }

    private boolean isGceContext() {
        var it = current != null ? index.getItem(current.itemKey()) : null;
        if (it != null && "gce".equals(it.addon())) {
            return true;
        }
        RecipeDef active = activeRecipe();
        return active != null && active.recipeType() != null && active.recipeType().startsWith("GCE_");
    }

    private boolean isCultivationContext() {
        var it = current != null ? index.getItem(current.itemKey()) : null;
        if (it != null && "cultivation".equals(it.addon())) {
            return true;
        }
        RecipeDef active = activeRecipe();
        return active != null && active.recipeType() != null && active.recipeType().startsWith("CLT_");
    }

    private boolean isSlimeTinkerContext() {
        var it = current != null ? index.getItem(current.itemKey()) : null;
        if (it != null && "slimetinker".equals(it.addon())) {
            return true;
        }
        RecipeDef active = activeRecipe();
        return active != null && active.recipeType() != null && active.recipeType().startsWith("ST_");
    }

    /** [wiki-networks] Hanya item Networks sendiri; resepnya memakai mesin yang juga dipakai addon lain. */
    private boolean isNetworksContext() {
        return current != null && NetworksWiki.get().familyOf(current.itemKey()) != null;
    }

    private boolean isBasicMachineContext() {
        return current != null && (SlimefunWiki.machine(current.itemKey()) != null || SlimefunWiki.network(current.itemKey()) != null);
    }

    private Rect backBtnRect() { return new Rect(currentBoxX() + 6, currentBoxY() + 7, 16, 14); }
    private Rect wikiBtnRect() { return new Rect(currentBoxX() + currentBoxW() - 80, currentBoxY() + 7, 24, 14); }
    private Rect cltWikiBtnRect() { return new Rect(currentBoxX() + currentBoxW() - 86, currentBoxY() + 7, 30, 14); }
    private Rect stWikiBtnRect() { return new Rect(currentBoxX() + currentBoxW() - 90, currentBoxY() + 7, 34, 14); }
    private Rect ntwWikiBtnRect() { return new Rect(currentBoxX() + currentBoxW() - 82, currentBoxY() + 7, 26, 14); }
    private Rect planBtnRect() { return new Rect(currentBoxX() + currentBoxW() - 54, currentBoxY() + 7, 14, 14); }
    private Rect starBtnRect() { return new Rect(currentBoxX() + currentBoxW() - 38, currentBoxY() + 7, 14, 14); }
    private Rect closeBtnRect() { return new Rect(currentBoxX() + currentBoxW() - 21, currentBoxY() + 7, 14, 14); }
    private Rect prevRecipeRect() { return new Rect(currentBoxX() + currentBoxW() - 62, currentBoxY() + 30, 14, 14); }
    private Rect nextRecipeRect() { return new Rect(currentBoxX() + currentBoxW() - 20, currentBoxY() + 30, 14, 14); }
    private Rect pinQtyRect() {
        return new Rect(currentBoxX() + currentBoxW() - 100, currentBoxY() + (isActiveRecipe6x6() ? 128 : 106), 60, 14);
    }
    private Rect pinMinusRect() { return new Rect(pinQtyRect().x(), pinQtyRect().y(), 12, 14); }
    private Rect pinPlusRect() { return new Rect(pinQtyRect().x() + 48, pinQtyRect().y(), 12, 14); }
    private Rect pinBtnRect() { return new Rect(pinQtyRect().x() + 62, pinQtyRect().y(), 32, 14); }
    private Rect tabPrevRect() { return new Rect(currentBoxX() + 6, currentBoxY() - TAB_H + 5, 14, 16); }
    private Rect tabNextRect() { return new Rect(currentBoxX() + currentBoxW() - 20, currentBoxY() - TAB_H + 5, 14, 16); }
    private Rect outputSlotRect() {
        boolean is6x6 = isActiveRecipe6x6();
        int gridDim = is6x6 ? 6 : 3;
        int cell = is6x6 ? 19 : 22;
        int gridX = currentBoxX() + (is6x6 ? 12 : 14);
        int gridY = currentBoxY() + (is6x6 ? 50 : 54);
        int gridSpan = cell * gridDim;
        return new Rect(gridX + gridSpan + (is6x6 ? 48 : 56), gridY + gridSpan / 2 - 13, 26, 26);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.returnScreen);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
