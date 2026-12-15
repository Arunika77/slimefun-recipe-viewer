package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimeTinkerData;
import id.arunika.sfrecipes.data.SlimeTinkerData.AlloyPart;
import id.arunika.sfrecipes.data.SlimeTinkerData.BuildSlotSummary;
import id.arunika.sfrecipes.data.SlimeTinkerData.BuildSummary;
import id.arunika.sfrecipes.data.SlimeTinkerData.MaterialInfo;
import id.arunika.sfrecipes.data.SlimeTinkerData.ModifierInfo;
import id.arunika.sfrecipes.data.SlimeTinkerData.PartCostInfo;
import id.arunika.sfrecipes.data.SlimeTinkerData.PartSlot;
import id.arunika.sfrecipes.data.SlimeTinkerData.TraitInfo;
import id.arunika.sfrecipes.data.SlimeTinkerData.TraitMatch;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.RecipeViewerScreen.ViewRequest;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive SlimeTinker Trait Builder, Reverse Effect Finder, and Material/Modifier Wiki.
 * Lets players compose 3-part Tool/Armor builds by desired effects and see required materials & alloys.
 */
public final class SlimeTinkerWikiScreen extends Screen {
    public enum WikiTab {
        BUILDER("Builder"),
        EFFECTS("Effects"),
        MATERIALS("Materials");

        final String baseLabel;

        WikiTab(String baseLabel) {
            this.baseLabel = baseLabel;
        }
    }

    private static final int PICKER_ROW_H = 22;
    private static final int EFFECT_ROW_H = 23;
    private static final int MAT_ROW_H = 19;

    private final Screen returnScreen;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;
    private final SlimeTinkerData tinkerData;

    private ItemPanelsRenderer panels;
    private EditBox filterBox;

    private WikiTab activeTab = WikiTab.BUILDER;

    // Builder state
    private boolean armourMode = false;
    private int activeSlotIdx = 0;
    private String[] toolSelection = new String[]{"REINFORCED_ALLOY", "WARPED_ROOT", "HARDENED_METAL"};
    private String[] armorSelection = new String[]{"HARDENED_METAL", "SLIME", "REINFORCED_ALLOY"};
    private int pickerScroll = 0;
    private int detailScroll = 0;

    // Effects reverse-finder state
    private PartSlot effectSlotFilter = null;
    private int effectScroll = 0;
    private int effectDetailScroll = 0;
    private String selectedEffectKey = "";

    // Materials dossier state
    private String matAddonFilter = ""; // "", "Core", "DynaTech", "Networks", "MODIFIERS"
    private int matScroll = 0;
    private int matDetailScroll = 0;
    private String selectedMatId = "REINFORCED_ALLOY";

    private int boxX;
    private int boxY;
    private int boxW;
    private int boxH;

    public SlimeTinkerWikiScreen(
            Screen returnScreen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            String initialItemKey
    ) {
        super(Component.literal("SlimeTinker Trait Builder & Wiki"));
        this.returnScreen = returnScreen;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;
        this.tinkerData = SlimeTinkerData.loadFromClasspath();

        normalizeSelections();

        MaterialInfo initialMat = tinkerData.findMaterialForItemKey(initialItemKey);
        if (initialMat != null) {
            this.activeTab = WikiTab.MATERIALS;
            this.selectedMatId = initialMat.id();
        } else if (tinkerData.materialById(this.selectedMatId) == null && !tinkerData.allMaterials().isEmpty()) {
            this.selectedMatId = tinkerData.allMaterials().get(0).id();
        }
        List<TraitMatch> allEffects = tinkerData.searchTraits("", null, null);
        if (!allEffects.isEmpty()) {
            TraitMatch first = allEffects.get(0);
            this.selectedEffectKey = first.material().id() + "|" + first.slot().name();
        }
    }

    private void normalizeSelections() {
        PartSlot[] toolSlots = {PartSlot.HEAD, PartSlot.BINDER, PartSlot.ROD};
        for (int i = 0; i < 3; i++) {
            MaterialInfo m = tinkerData.materialById(toolSelection[i]);
            if (m == null || !m.hasTraitFor(toolSlots[i])) {
                List<MaterialInfo> eligible = tinkerData.materialsForSlot(toolSlots[i]);
                toolSelection[i] = eligible.isEmpty() ? null : eligible.get(0).id();
            }
        }
        PartSlot[] armSlots = {PartSlot.PLATES, PartSlot.GAMBESON, PartSlot.LINKS};
        for (int i = 0; i < 3; i++) {
            MaterialInfo m = tinkerData.materialById(armorSelection[i]);
            if (m == null || !m.hasTraitFor(armSlots[i])) {
                List<MaterialInfo> eligible = tinkerData.materialsForSlot(armSlots[i]);
                armorSelection[i] = eligible.isEmpty() ? null : eligible.get(0).id();
            }
        }
    }

    @Override
    protected void init() {
        this.panels = new ItemPanelsRenderer(this.minecraft, index, stackFactory, this.font);
        this.addWidget(this.panels.getSearchBox());

        this.filterBox = new EditBox(this.font, 0, 0, 120, 14, Component.literal("Filter traits or materials...")) {
            @Override
            public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
                return null;
            }
        };
        this.filterBox.setBordered(false);
        this.filterBox.setMaxLength(48);
        this.filterBox.setFocused(false);
        this.filterBox.setResponder(q -> {
            pickerScroll = 0;
            effectScroll = 0;
            matScroll = 0;
            clampScrolls();
        });
        this.addWidget(this.filterBox);

        this.boxW = Math.min(410, Math.max(306, this.width - 24));
        this.boxH = Math.min(264, Math.max(204, this.height - 24));
        this.boxX = (this.width - this.boxW) / 2;
        this.boxY = (this.height - this.boxH) / 2;
        clampScrolls();
    }

    private String filterQuery() {
        return filterBox != null ? filterBox.getValue() : "";
    }

    private PartSlot activeBuilderPartSlot() {
        if (armourMode) {
            return switch (activeSlotIdx) {
                case 0 -> PartSlot.PLATES;
                case 1 -> PartSlot.GAMBESON;
                default -> PartSlot.LINKS;
            };
        }
        return switch (activeSlotIdx) {
            case 0 -> PartSlot.HEAD;
            case 1 -> PartSlot.BINDER;
            default -> PartSlot.ROD;
        };
    }

    private String[] activeSelectionArray() {
        return armourMode ? armorSelection : toolSelection;
    }

    private BuildSummary currentBuildSummary() {
        String[] sel = activeSelectionArray();
        return tinkerData.buildSummary(armourMode, sel[0], sel[1], sel[2]);
    }

    private List<TraitMatch> filteredBuilderPicker() {
        return tinkerData.searchTraits(filterQuery(), activeBuilderPartSlot(), null);
    }

    private List<TraitMatch> filteredEffects() {
        return tinkerData.searchTraits(filterQuery(), effectSlotFilter, null);
    }

    private List<MaterialInfo> filteredMaterials() {
        if ("MODIFIERS".equals(matAddonFilter)) {
            return List.of();
        }
        return tinkerData.searchMaterials(filterQuery(), matAddonFilter);
    }

    private TraitMatch selectedEffectMatch() {
        List<TraitMatch> list = filteredEffects();
        if (list.isEmpty()) {
            return null;
        }
        for (TraitMatch m : list) {
            if ((m.material().id() + "|" + m.slot().name()).equals(selectedEffectKey)) {
                return m;
            }
        }
        return list.get(0);
    }

    private MaterialInfo selectedMaterial() {
        MaterialInfo m = tinkerData.materialById(selectedMatId);
        if (m != null) {
            return m;
        }
        List<MaterialInfo> list = tinkerData.allMaterials();
        return list.isEmpty() ? null : list.get(0);
    }

    private ItemStack iconForMaterial(MaterialInfo mat) {
        if (mat == null) {
            return ItemStack.EMPTY;
        }
        String key = mat.itemKey();
        if (key != null && !key.isBlank()) {
            if (key.startsWith("minecraft:")) {
                return stackFactory.getStackForVanilla(key, 1);
            }
            if (index.getItem(key) != null) {
                return stackFactory.getStackForSlimefun(key, 1);
            }
        }
        if (mat.liquidKey() != null && index.getItem(mat.liquidKey()) != null) {
            return stackFactory.getStackForSlimefun(mat.liquidKey(), 1);
        }
        return ItemStack.EMPTY;
    }

    private ItemStack iconForKey(String key) {
        if (key == null || key.isBlank()) {
            return ItemStack.EMPTY;
        }
        if (key.startsWith("minecraft:")) {
            return stackFactory.getStackForVanilla(key, 1);
        }
        return stackFactory.getStackForSlimefun(key, 1);
    }

    private void clampScrolls() {
        if (boxW <= 0) {
            return;
        }
        Rect pList = builderPickerListRect();
        int pTotal = filteredBuilderPicker().size() * PICKER_ROW_H + 4;
        pickerScroll = Math.max(0, Math.min(pickerScroll, Math.max(0, pTotal - pList.h())));

        Rect dPane = builderDetailRect();
        int dTotal = computeBuilderDetailHeight(currentBuildSummary(), dPane.w() - 10);
        detailScroll = Math.max(0, Math.min(detailScroll, Math.max(0, dTotal - dPane.h())));

        Rect eList = effectListRect();
        int eTotal = filteredEffects().size() * EFFECT_ROW_H + 4;
        effectScroll = Math.max(0, Math.min(effectScroll, Math.max(0, eTotal - eList.h())));

        Rect edPane = effectDetailRect();
        TraitMatch em = selectedEffectMatch();
        int edTotal = em != null ? 160 + countWrappedHeight(em.trait().description(), edPane.w() - 12) : 60;
        effectDetailScroll = Math.max(0, Math.min(effectDetailScroll, Math.max(0, edTotal - edPane.h())));

        Rect mList = matListRect();
        int mTotal = filteredMaterials().size() * MAT_ROW_H + 4;
        matScroll = Math.max(0, Math.min(matScroll, Math.max(0, mTotal - mList.h())));

        Rect mdPane = matDetailRect();
        int mdTotal = "MODIFIERS".equals(matAddonFilter)
                ? computeModifiersHeight(bodyRect().w() - 16)
                : computeMaterialDetailHeight(selectedMaterial(), mdPane.w() - 12);
        int availH = "MODIFIERS".equals(matAddonFilter) ? modifiersPaneRect().h() : mdPane.h();
        matDetailScroll = Math.max(0, Math.min(matDetailScroll, Math.max(0, mdTotal - availH)));
    }

    private int countWrappedHeight(String text, int maxW) {
        if (text == null || text.isBlank()) {
            return 10;
        }
        List<FormattedCharSequence> lines = this.font.split(Component.literal(text), Math.max(60, maxW));
        return Math.max(1, lines.size()) * 10;
    }

    private int computeBuilderDetailHeight(BuildSummary summary, int maxW) {
        int h = 6;
        for (BuildSlotSummary s : summary.slots()) {
            h += 24;
            if (s.trait() != null) {
                h += countWrappedHeight(s.trait().description(), maxW);
            }
            h += 14;
            h += 8;
        }
        if (!summary.planItemKeys().isEmpty()) {
            h += 18 + summary.planItemKeys().size() * 14;
        }
        return h + 8;
    }

    private int computeMaterialDetailHeight(MaterialInfo mat, int maxW) {
        if (mat == null) {
            return 40;
        }
        int h = 52;
        if (mat.alloyIngredients() != null && !mat.alloyIngredients().isEmpty()) {
            h += 16;
        }
        for (PartSlot slot : PartSlot.values()) {
            TraitInfo tr = mat.traitFor(slot);
            if (tr != null) {
                h += 14 + countWrappedHeight(tr.description(), maxW) + 6;
            } else {
                h += 13;
            }
        }
        return h + 10;
    }

    private int computeModifiersHeight(int maxW) {
        int h = 24;
        for (ModifierInfo m : tinkerData.modifiers()) {
            h += 38 + countWrappedHeight(m.description(), maxW);
        }
        h += 20 + tinkerData.partCosts().size() * 13;
        return h + 12;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float tickDelta) {
        super.render(g, mouseX, mouseY, tickDelta);
        Palette p = panels.resolvePalette();

        g.fill(0, 0, this.width, this.height, config.transparentOverlay ? 0x44000000 : 0x77000000);
        panels.render(g, this.font, this.width, this.height, boxX, boxX + boxW, mouseX, mouseY, tickDelta);

        Rect box = new Rect(boxX, boxY, boxW, boxH);
        Rect hdr = new Rect(boxX + 4, boxY + 4, boxW - 8, 19);
        ItemPanelsRenderer.drawPanelBox(g, p, box, hdr);

        Rect backBtn = backBtnRect();
        Rect closeBtn = closeBtnRect();
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, backBtn, "<-", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, closeBtn, "x", mouseX, mouseY);

        ItemStack icon = iconForKey("TINKERS_SMELTERY_CORE");
        g.renderFakeItem(icon, boxX + 25, boxY + 5);
        g.drawString(this.font, this.font.plainSubstrByWidth("SlimeTinker Trait Builder & Wiki", boxW - 70),
                boxX + 44, boxY + 9, p.accentText(), p.textShadow());

        WikiTab[] tabVals = WikiTab.values();
        for (int i = 0; i < tabVals.length; i++) {
            WikiTab wt = tabVals[i];
            Rect tr = modeTabRect(i);
            boolean active = activeTab == wt;
            boolean hov = tr.contains(mouseX, mouseY);
            g.fill(tr.x(), tr.y(), tr.x() + tr.w(), tr.y() + tr.h(),
                    active ? p.tabActiveBg() : (hov ? p.buttonHoverBg() : p.tabInactiveBg()));
            g.renderOutline(tr.x(), tr.y(), tr.w(), tr.h(), active ? p.selectedBorder() : p.panelBorder());
            if (active) {
                g.fill(tr.x() + 1, tr.y() + tr.h() - 2, tr.x() + tr.w() - 1, tr.y() + tr.h() - 1, p.selectedBorder());
            }
            String lbl = switch (wt) {
                case BUILDER -> wt.baseLabel;
                case EFFECTS -> "Effects (" + tinkerData.totalTraitCount() + ")";
                case MATERIALS -> "Materials (" + tinkerData.allMaterials().size() + ")";
            };
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, lbl, tr.x() + tr.w() / 2, tr.y() + 4,
                    active ? p.accentText() : p.textPrimary(), p.textShadow());
        }

        boolean showFilter = activeTab == WikiTab.BUILDER
                || activeTab == WikiTab.EFFECTS
                || (activeTab == WikiTab.MATERIALS && !"MODIFIERS".equals(matAddonFilter));
        if (filterBox != null) {
            filterBox.visible = showFilter;
            filterBox.active = showFilter;
        }

        switch (activeTab) {
            case BUILDER -> renderBuilderTab(g, p, mouseX, mouseY, tickDelta);
            case EFFECTS -> renderEffectsTab(g, p, mouseX, mouseY, tickDelta);
            case MATERIALS -> renderMaterialsTab(g, p, mouseX, mouseY, tickDelta);
        }

        String hint = switch (activeTab) {
            case BUILDER -> "Click Slot -> Pick Desired Effect/Material  |  [Plan All] queues materials in Multi-Planner";
            case EFFECTS -> "Search any effect (smelt, 3x3, haste, heal, exp)  |  Click [Use in Builder] to equip it";
            case MATERIALS -> "Inspect Alloys, Smelt Units & all 6 Part Traits  |  Switch to [Modifiers] for Mod costs";
        };
        g.drawString(this.font, this.font.plainSubstrByWidth(hint, boxW - 14),
                boxX + 7, boxY + boxH - 12, p.hintColor(), p.textShadow());

        if (backBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.viewer.back")), mouseX, mouseY);
        } else if (closeBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.viewer.close")), mouseX, mouseY);
        } else {
            String panelHov = panels.getHoveredKey(mouseX, mouseY);
            if (panelHov != null) {
                ItemStack st = iconForKey(panelHov);
                panels.renderItemTooltip(g, this.font, st, panelHov, mouseX, mouseY);
            }
        }
    }

    private void renderFilterBox(GuiGraphics g, Palette p, Rect searchRect, Rect clearRect,
                                 int mx, int my, float tickDelta, String placeholder) {
        g.fill(searchRect.x(), searchRect.y(), searchRect.x() + searchRect.w(), searchRect.y() + searchRect.h(), p.searchBg());
        g.renderOutline(searchRect.x(), searchRect.y(), searchRect.w(), searchRect.h(),
                filterBox.isFocused() ? p.searchFocusBorder() : p.panelBorder());
        filterBox.setX(searchRect.x() + 4);
        filterBox.setY(searchRect.y() + 3);
        filterBox.setWidth(Math.max(20, searchRect.w() - 8));
        filterBox.setHeight(12);
        filterBox.setTextColor(p.textPrimary());
        filterBox.render(g, mx, my, tickDelta);
        if (filterBox.getValue().isEmpty() && !filterBox.isFocused()) {
            g.drawString(this.font, this.font.plainSubstrByWidth(placeholder, searchRect.w() - 10),
                    searchRect.x() + 4, searchRect.y() + 4, p.textMuted(), p.textShadow());
        }
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, clearRect, "x", mx, my);
    }

    private void renderBuilderTab(GuiGraphics g, Palette p, int mx, int my, float tickDelta) {
        BuildSummary summary = currentBuildSummary();

        // Top controls: Tool vs Armor toggle + Plan All button
        Rect modeBtn = builderModeToggleRect();
        boolean modeHov = modeBtn.contains(mx, my);
        g.fill(modeBtn.x(), modeBtn.y(), modeBtn.x() + modeBtn.w(), modeBtn.y() + modeBtn.h(),
                modeHov ? p.buttonHoverBg() : p.headerBg());
        g.renderOutline(modeBtn.x(), modeBtn.y(), modeBtn.w(), modeBtn.h(), p.selectedBorder());
        String modeLbl = armourMode ? "Mode: Armor (Plates / Gambeson / Links)" : "Mode: Tool (Head / Binder / Rod)";
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, this.font.plainSubstrByWidth(modeLbl, modeBtn.w() - 8),
                modeBtn.x() + modeBtn.w() / 2, modeBtn.y() + 4, p.accentText(), p.textShadow());

        Rect planBtn = builderPlanAllRect();
        boolean hasPlanKeys = !summary.planItemKeys().isEmpty();
        boolean planHov = hasPlanKeys && planBtn.contains(mx, my);
        g.fill(planBtn.x(), planBtn.y(), planBtn.x() + planBtn.w(), planBtn.y() + planBtn.h(),
                hasPlanKeys ? (planHov ? p.okColor() : p.buttonBg()) : p.headerBg());
        g.renderOutline(planBtn.x(), planBtn.y(), planBtn.w(), planBtn.h(), hasPlanKeys ? p.okColor() : p.panelBorder());
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, "Plan All (" + summary.planItemKeys().size() + ")",
                planBtn.x() + planBtn.w() / 2, planBtn.y() + 4,
                planHov ? p.onAccentText() : (hasPlanKeys ? p.okColor() : p.textMuted()),
                planHov || p.textShadow());

        // Left: 3 clickable Slot Cards
        List<BuildSlotSummary> slots = summary.slots();
        for (int i = 0; i < slots.size(); i++) {
            BuildSlotSummary bs = slots.get(i);
            Rect card = builderSlotCardRect(i);
            boolean active = activeSlotIdx == i;
            boolean hov = card.contains(mx, my);
            g.fill(card.x(), card.y(), card.x() + card.w(), card.y() + card.h(),
                    active ? p.selectedBg() : (hov ? p.slotHoverBg() : p.headerBg()));
            g.renderOutline(card.x(), card.y(), card.w(), card.h(),
                    active ? p.selectedBorder() : p.panelBorder());

            if (bs.material() != null) {
                g.renderFakeItem(iconForMaterial(bs.material()), card.x() + 3, card.y() + 3);
            }
            String slotHdr = bs.slot().displayName() + ": " + (bs.material() != null ? bs.material().name() : "-");
            String trName = bs.trait() != null ? bs.trait().name() : "None";
            int textX = card.x() + 21;
            int maxTW = Math.max(20, card.w() - 25);
            g.drawString(this.font, this.font.plainSubstrByWidth(slotHdr, maxTW), textX, card.y() + 2,
                    active ? p.accentText() : p.textPrimary(), p.textShadow());
            g.drawString(this.font, this.font.plainSubstrByWidth(trName, maxTW), textX, card.y() + 12,
                    p.infoText(), p.textShadow());
        }

        // Left filter box + scrollable effect picker for activeSlotIdx
        renderFilterBox(g, p, builderFilterRect(), builderFilterClearRect(), mx, my, tickDelta,
                "Filter " + activeBuilderPartSlot().displayName() + " effects...");

        Rect picker = builderPickerListRect();
        g.fill(picker.x(), picker.y(), picker.x() + picker.w(), picker.y() + picker.h(), p.headerBg());
        g.renderOutline(picker.x(), picker.y(), picker.w(), picker.h(), p.panelBorder());

        List<TraitMatch> choices = filteredBuilderPicker();
        String curMatId = activeSelectionArray()[activeSlotIdx];

        g.enableScissor(picker.x() + 1, picker.y() + 1, picker.x() + picker.w() - 1, picker.y() + picker.h() - 1);
        int py = picker.y() + 2 - pickerScroll;
        for (TraitMatch m : choices) {
            if (py + PICKER_ROW_H >= picker.y() && py <= picker.y() + picker.h()) {
                Rect row = new Rect(picker.x() + 2, py, picker.w() - 4, PICKER_ROW_H - 1);
                boolean sel = m.material().id().equals(curMatId);
                boolean hov = picker.contains(mx, my) && row.contains(mx, my);
                g.fill(row.x(), row.y(), row.x() + row.w(), row.y() + row.h(),
                        sel ? p.selectedBg() : (hov ? p.slotHoverBg() : p.slotBg()));
                g.renderOutline(row.x(), row.y(), row.w(), row.h(), sel ? p.selectedBorder() : p.panelBorder());
                g.renderFakeItem(iconForMaterial(m.material()), row.x() + 2, row.y() + 3);
                String top = m.trait().name() + " - " + m.material().name();
                g.drawString(this.font, this.font.plainSubstrByWidth(top, row.w() - 22),
                        row.x() + 20, row.y() + 2, sel ? p.accentText() : p.textPrimary(), p.textShadow());
                g.drawString(this.font, this.font.plainSubstrByWidth(m.trait().description(), row.w() - 22),
                        row.x() + 20, row.y() + 11, p.textMuted(), p.textShadow());
            }
            py += PICKER_ROW_H;
        }
        g.disableScissor();

        // Right: Live Combined Build Breakdown
        Rect det = builderDetailRect();
        g.fill(det.x(), det.y(), det.x() + det.w(), det.y() + det.h(), p.headerBg());
        g.renderOutline(det.x(), det.y(), det.w(), det.h(), p.panelBorder());

        g.enableScissor(det.x() + 1, det.y() + 1, det.x() + det.w() - 1, det.y() + det.h() - 1);
        int dy = det.y() + 5 - detailScroll;
        int innerW = Math.max(80, det.w() - 10);

        for (BuildSlotSummary bs : slots) {
            MaterialInfo mat = bs.material();
            TraitInfo tr = bs.trait();
            if (mat == null) {
                continue;
            }
            if (mat.colorRgb() != 0) {
                g.fill(det.x() + 4, dy, det.x() + 7, dy + 22, mat.colorRgb());
            }
            g.renderFakeItem(iconForMaterial(mat), det.x() + 9, dy + 2);
            String title = "[" + bs.slot().displayName() + "] " + mat.name();
            g.drawString(this.font, this.font.plainSubstrByWidth(title, innerW - 58),
                    det.x() + 27, dy + 1, p.accentText(), p.textShadow());
            g.drawString(this.font, this.font.plainSubstrByWidth("Effect: " + (tr != null ? tr.name() : "-"), innerW - 58),
                    det.x() + 27, dy + 11, p.infoText(), p.textShadow());

            // [Recipe] pill
            String rKey = recipeLookupKey(mat);
            if (rKey != null) {
                Rect rBtn = new Rect(det.x() + det.w() - 40, dy + 2, 34, 13);
                boolean rHov = det.contains(mx, my) && rBtn.contains(mx, my);
                g.fill(rBtn.x(), rBtn.y(), rBtn.x() + rBtn.w(), rBtn.y() + rBtn.h(),
                        rHov ? p.buttonHoverBg() : p.buttonBg());
                g.renderOutline(rBtn.x(), rBtn.y(), rBtn.w(), rBtn.h(), p.panelBorder());
                ItemPanelsRenderer.drawCenteredLabel(g, this.font, "Rec", rBtn.x() + rBtn.w() / 2, rBtn.y() + 3,
                        p.textPrimary(), p.textShadow());
            }
            dy += 23;

            if (tr != null) {
                dy = drawWrappedText(g, tr.description(), det.x() + 7, dy, innerW - 4, p.textPrimary(), p.textShadow());
            }
            g.drawString(this.font, this.font.plainSubstrByWidth(bs.sourceFormula(), innerW - 4),
                    det.x() + 7, dy + 1, p.okColor(), p.textShadow());
            dy += 15;
            g.fill(det.x() + 6, dy - 3, det.x() + det.w() - 6, dy - 2, p.panelBorder());
        }

        if (!summary.planItemKeys().isEmpty()) {
            g.drawString(this.font, "Materials queued on [Plan All]:", det.x() + 6, dy + 2, p.warnColor(), p.textShadow());
            dy += 13;
            for (String pk : summary.planItemKeys()) {
                g.drawString(this.font, this.font.plainSubstrByWidth(" - " + index.getDisplayName(pk), innerW),
                        det.x() + 6, dy, p.textMuted(), p.textShadow());
                dy += 12;
            }
        }
        g.disableScissor();
    }

    private void renderEffectsTab(GuiGraphics g, Palette p, int mx, int my, float tickDelta) {
        // Slot filter pills: All | Head | Bind | Rod | Plate | Gamb | Link
        PartSlot[] pillSlots = {null, PartSlot.HEAD, PartSlot.BINDER, PartSlot.ROD, PartSlot.PLATES, PartSlot.GAMBESON, PartSlot.LINKS};
        for (int i = 0; i < pillSlots.length; i++) {
            Rect pr = effectSlotPillRect(i, pillSlots.length);
            boolean active = effectSlotFilter == pillSlots[i];
            boolean hov = pr.contains(mx, my);
            g.fill(pr.x(), pr.y(), pr.x() + pr.w(), pr.y() + pr.h(),
                    active ? p.tabActiveBg() : (hov ? p.buttonHoverBg() : p.headerBg()));
            g.renderOutline(pr.x(), pr.y(), pr.w(), pr.h(), active ? p.selectedBorder() : p.panelBorder());
            String lbl = pillSlots[i] == null ? "All" : shortSlotLabel(pillSlots[i]);
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, lbl, pr.x() + pr.w() / 2, pr.y() + 4,
                    active ? p.accentText() : p.textPrimary(), p.textShadow());
        }

        renderFilterBox(g, p, topFilterRect(), topFilterClearRect(), mx, my, tickDelta,
                "Search effect (smelt, 3x3, haste, fortune, heal, poison, exp)...");

        Rect list = effectListRect();
        g.fill(list.x(), list.y(), list.x() + list.w(), list.y() + list.h(), p.headerBg());
        g.renderOutline(list.x(), list.y(), list.w(), list.h(), p.panelBorder());

        List<TraitMatch> matches = filteredEffects();
        TraitMatch selected = selectedEffectMatch();

        g.enableScissor(list.x() + 1, list.y() + 1, list.x() + list.w() - 1, list.y() + list.h() - 1);
        int ey = list.y() + 2 - effectScroll;
        for (TraitMatch m : matches) {
            if (ey + EFFECT_ROW_H >= list.y() && ey <= list.y() + list.h()) {
                Rect row = new Rect(list.x() + 2, ey, list.w() - 4, EFFECT_ROW_H - 1);
                boolean isSel = selected != null
                        && selected.material().id().equals(m.material().id())
                        && selected.slot() == m.slot();
                boolean hov = list.contains(mx, my) && row.contains(mx, my);
                g.fill(row.x(), row.y(), row.x() + row.w(), row.y() + row.h(),
                        isSel ? p.selectedBg() : (hov ? p.slotHoverBg() : p.slotBg()));
                g.renderOutline(row.x(), row.y(), row.w(), row.h(), isSel ? p.selectedBorder() : p.panelBorder());
                g.renderFakeItem(iconForMaterial(m.material()), row.x() + 2, row.y() + 3);
                String top = m.trait().name() + " [" + shortSlotLabel(m.slot()) + "]";
                String sub = m.material().name() + ": " + m.trait().description();
                g.drawString(this.font, this.font.plainSubstrByWidth(top, row.w() - 22),
                        row.x() + 20, row.y() + 2, isSel ? p.accentText() : p.textPrimary(), p.textShadow());
                g.drawString(this.font, this.font.plainSubstrByWidth(sub, row.w() - 22),
                        row.x() + 20, row.y() + 12, p.textMuted(), p.textShadow());
            }
            ey += EFFECT_ROW_H;
        }
        if (matches.isEmpty()) {
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, "No traits match.",
                    list.x() + list.w() / 2, list.y() + list.h() / 2 - 4, p.textMuted(), p.textShadow());
        }
        g.disableScissor();

        Rect det = effectDetailRect();
        g.fill(det.x(), det.y(), det.x() + det.w(), det.y() + det.h(), p.headerBg());
        g.renderOutline(det.x(), det.y(), det.w(), det.h(), p.panelBorder());
        if (selected == null) {
            return;
        }

        g.enableScissor(det.x() + 1, det.y() + 1, det.x() + det.w() - 1, det.y() + det.h() - 1);
        int dy = det.y() + 6 - effectDetailScroll;
        int innerW = Math.max(80, det.w() - 12);
        MaterialInfo mat = selected.material();
        TraitInfo tr = selected.trait();

        g.drawString(this.font, this.font.plainSubstrByWidth(tr.name(), innerW), det.x() + 6, dy, p.accentText(), p.textShadow());
        dy += 12;
        String slotKind = (selected.slot().isToolSlot() ? "Tool Part: " : "Armor Part: ") + selected.slot().displayName();
        g.drawString(this.font, slotKind, det.x() + 6, dy, p.infoText(), p.textShadow());
        dy += 14;

        g.drawString(this.font, "Effect:", det.x() + 6, dy, p.warnColor(), p.textShadow());
        dy += 11;
        dy = drawWrappedText(g, tr.description(), det.x() + 6, dy, innerW, p.textPrimary(), p.textShadow());
        dy += 6;

        if (!tr.events().isEmpty()) {
            String evLine = "Trigger: " + String.join(", ", tr.events());
            g.drawString(this.font, this.font.plainSubstrByWidth(evLine, innerW), det.x() + 6, dy, p.textMuted(), p.textShadow());
            dy += 13;
        }

        g.fill(det.x() + 6, dy, det.x() + det.w() - 6, dy + 1, p.panelBorder());
        dy += 5;
        g.renderFakeItem(iconForMaterial(mat), det.x() + 6, dy);
        g.drawString(this.font, this.font.plainSubstrByWidth(mat.name() + " (" + mat.addon() + ")", innerW - 22),
                det.x() + 26, dy + 4, p.accentText(), p.textShadow());
        dy += 20;
        dy = drawWrappedText(g, mat.formatSourceFormula(), det.x() + 6, dy, innerW, p.okColor(), p.textShadow());
        dy += 8;

        Rect useBtn = new Rect(det.x() + 6, dy, Math.min(112, (det.w() - 16) / 2 + 12), 16);
        boolean uHov = det.contains(mx, my) && useBtn.contains(mx, my);
        g.fill(useBtn.x(), useBtn.y(), useBtn.x() + useBtn.w(), useBtn.y() + useBtn.h(),
                uHov ? p.okColor() : p.buttonBg());
        g.renderOutline(useBtn.x(), useBtn.y(), useBtn.w(), useBtn.h(), p.okColor());
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, "Use in Builder",
                useBtn.x() + useBtn.w() / 2, useBtn.y() + 4, uHov ? p.onAccentText() : p.okColor(),
                uHov || p.textShadow());

        String rKey = recipeLookupKey(mat);
        if (rKey != null) {
            Rect recBtn = new Rect(useBtn.x() + useBtn.w() + 6, dy, Math.min(90, det.x() + det.w() - useBtn.x() - useBtn.w() - 12), 16);
            boolean rHov = det.contains(mx, my) && recBtn.contains(mx, my);
            g.fill(recBtn.x(), recBtn.y(), recBtn.x() + recBtn.w(), recBtn.y() + recBtn.h(),
                    rHov ? p.buttonHoverBg() : p.buttonBg());
            g.renderOutline(recBtn.x(), recBtn.y(), recBtn.w(), recBtn.h(), p.panelBorder());
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, "View Recipe",
                    recBtn.x() + recBtn.w() / 2, recBtn.y() + 4, p.textPrimary(), p.textShadow());
        }
        g.disableScissor();
    }

    private void renderMaterialsTab(GuiGraphics g, Palette p, int mx, int my, float tickDelta) {
        String[] pills = {"", "Core", "DynaTech", "Networks", "MODIFIERS"};
        String[] labels = {"All", "Core", "DynaTech", "Networks", "Modifiers"};
        for (int i = 0; i < pills.length; i++) {
            Rect pr = effectSlotPillRect(i, pills.length);
            boolean active = matAddonFilter.equals(pills[i]);
            boolean hov = pr.contains(mx, my);
            g.fill(pr.x(), pr.y(), pr.x() + pr.w(), pr.y() + pr.h(),
                    active ? p.tabActiveBg() : (hov ? p.buttonHoverBg() : p.headerBg()));
            g.renderOutline(pr.x(), pr.y(), pr.w(), pr.h(), active ? p.selectedBorder() : p.panelBorder());
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, labels[i], pr.x() + pr.w() / 2, pr.y() + 4,
                    active ? p.accentText() : p.textPrimary(), p.textShadow());
        }

        if ("MODIFIERS".equals(matAddonFilter)) {
            renderModifiersAndPartCosts(g, p, mx, my);
            return;
        }

        renderFilterBox(g, p, topFilterRect(), topFilterClearRect(), mx, my, tickDelta,
                "Filter material name or trait keyword...");

        Rect list = matListRect();
        g.fill(list.x(), list.y(), list.x() + list.w(), list.y() + list.h(), p.headerBg());
        g.renderOutline(list.x(), list.y(), list.w(), list.h(), p.panelBorder());

        List<MaterialInfo> mats = filteredMaterials();
        MaterialInfo sel = selectedMaterial();

        g.enableScissor(list.x() + 1, list.y() + 1, list.x() + list.w() - 1, list.y() + list.h() - 1);
        int myY = list.y() + 2 - matScroll;
        for (MaterialInfo mat : mats) {
            if (myY + MAT_ROW_H >= list.y() && myY <= list.y() + list.h()) {
                Rect row = new Rect(list.x() + 2, myY, list.w() - 4, MAT_ROW_H - 1);
                boolean isSel = sel != null && sel.id().equals(mat.id());
                boolean hov = list.contains(mx, my) && row.contains(mx, my);
                g.fill(row.x(), row.y(), row.x() + row.w(), row.y() + row.h(),
                        isSel ? p.selectedBg() : (hov ? p.slotHoverBg() : p.slotBg()));
                g.renderOutline(row.x(), row.y(), row.w(), row.h(), isSel ? p.selectedBorder() : p.panelBorder());
                g.renderFakeItem(iconForMaterial(mat), row.x() + 1, row.y() + 1);
                String tag = switch (mat.addon()) {
                    case "DynaTech" -> "Dyna";
                    case "Networks" -> "Ntw";
                    default -> "Core";
                };
                int tw = this.font.width(tag);
                g.drawString(this.font, tag, row.x() + row.w() - tw - 4, row.y() + 5, p.textMuted(), p.textShadow());
                g.drawString(this.font, this.font.plainSubstrByWidth(mat.name(), row.w() - tw - 26),
                        row.x() + 20, row.y() + 5, isSel ? p.accentText() : p.textPrimary(), p.textShadow());
            }
            myY += MAT_ROW_H;
        }
        g.disableScissor();

        Rect det = matDetailRect();
        g.fill(det.x(), det.y(), det.x() + det.w(), det.y() + det.h(), p.headerBg());
        g.renderOutline(det.x(), det.y(), det.w(), det.h(), p.panelBorder());
        if (sel == null) {
            return;
        }

        g.enableScissor(det.x() + 1, det.y() + 1, det.x() + det.w() - 1, det.y() + det.h() - 1);
        int dy = det.y() + 6 - matDetailScroll;
        int innerW = Math.max(80, det.w() - 12);

        g.renderFakeItem(iconForMaterial(sel), det.x() + 6, dy);
        g.drawString(this.font, this.font.plainSubstrByWidth(sel.name() + " (" + sel.addon() + ")", innerW - 96),
                det.x() + 26, dy + 4, p.accentText(), p.textShadow());

        String rKey = recipeLookupKey(sel);
        if (rKey != null) {
            Rect recBtn = new Rect(det.x() + det.w() - 78, dy + 1, 36, 14);
            boolean rHov = det.contains(mx, my) && recBtn.contains(mx, my);
            g.fill(recBtn.x(), recBtn.y(), recBtn.x() + recBtn.w(), recBtn.y() + recBtn.h(),
                    rHov ? p.buttonHoverBg() : p.buttonBg());
            g.renderOutline(recBtn.x(), recBtn.y(), recBtn.w(), recBtn.h(), p.panelBorder());
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, "Recipe", recBtn.x() + recBtn.w() / 2, recBtn.y() + 3,
                    p.textPrimary(), p.textShadow());

            String planK = sel.preferredPlannerKey();
            if (planK != null && !planK.startsWith("minecraft:") && index.getItem(planK) != null) {
                Rect planBtn = new Rect(det.x() + det.w() - 40, dy + 1, 34, 14);
                boolean pHov = det.contains(mx, my) && planBtn.contains(mx, my);
                g.fill(planBtn.x(), planBtn.y(), planBtn.x() + planBtn.w(), planBtn.y() + planBtn.h(),
                        pHov ? p.okColor() : p.buttonBg());
                g.renderOutline(planBtn.x(), planBtn.y(), planBtn.w(), planBtn.h(), p.okColor());
                ItemPanelsRenderer.drawCenteredLabel(g, this.font, "Plan", planBtn.x() + planBtn.w() / 2, planBtn.y() + 3,
                        pHov ? p.onAccentText() : p.okColor(), pHov || p.textShadow());
            }
        }
        dy += 20;

        dy = drawWrappedText(g, sel.formatSourceFormula(), det.x() + 6, dy, innerW, p.okColor(), p.textShadow());
        dy += 4;
        g.fill(det.x() + 6, dy, det.x() + det.w() - 6, dy + 1, p.panelBorder());
        dy += 5;

        for (PartSlot slot : PartSlot.values()) {
            TraitInfo tr = sel.traitFor(slot);
            if (tr != null) {
                String hdr = slot.displayName() + ": " + tr.name();
                g.drawString(this.font, this.font.plainSubstrByWidth(hdr, innerW - 36), det.x() + 6, dy + 1, p.infoText(), p.textShadow());

                Rect useBtn = new Rect(det.x() + det.w() - 36, dy, 30, 12);
                boolean uHov = det.contains(mx, my) && useBtn.contains(mx, my);
                g.fill(useBtn.x(), useBtn.y(), useBtn.x() + useBtn.w(), useBtn.y() + useBtn.h(),
                        uHov ? p.okColor() : p.buttonBg());
                g.renderOutline(useBtn.x(), useBtn.y(), useBtn.w(), useBtn.h(), p.okColor());
                ItemPanelsRenderer.drawCenteredLabel(g, this.font, "Use", useBtn.x() + useBtn.w() / 2, useBtn.y() + 2,
                        uHov ? p.onAccentText() : p.okColor(), uHov || p.textShadow());

                dy += 14;
                dy = drawWrappedText(g, tr.description(), det.x() + 10, dy, innerW - 6, p.textPrimary(), p.textShadow());
                dy += 5;
            } else {
                g.drawString(this.font, slot.displayName() + ": - (no trait)", det.x() + 6, dy, p.textMuted(), p.textShadow());
                dy += 13;
            }
        }
        g.disableScissor();
    }

    private void renderModifiersAndPartCosts(GuiGraphics g, Palette p, int mx, int my) {
        Rect pane = modifiersPaneRect();
        g.fill(pane.x(), pane.y(), pane.x() + pane.w(), pane.y() + pane.h(), p.headerBg());
        g.renderOutline(pane.x(), pane.y(), pane.w(), pane.h(), p.panelBorder());

        g.enableScissor(pane.x() + 1, pane.y() + 1, pane.x() + pane.w() - 1, pane.y() + pane.h() - 1);
        int y = pane.y() + 6 - matDetailScroll;
        int innerW = Math.max(80, pane.w() - 14);

        g.drawString(this.font, "Modifiers (installed in Modification Station; +1 slot per Gear Level)",
                pane.x() + 6, y, p.accentText(), p.textShadow());
        y += 15;

        for (ModifierInfo m : tinkerData.modifiers()) {
            g.renderFakeItem(iconForKey(m.itemKey()), pane.x() + 6, y);
            g.drawString(this.font, this.font.plainSubstrByWidth(m.name() + "  [" + m.appliesTo() + "]", innerW - 66),
                    pane.x() + 26, y + 3, p.infoText(), p.textShadow());

            Rect recBtn = new Rect(pane.x() + pane.w() - 44, y + 1, 36, 13);
            boolean rHov = pane.contains(mx, my) && recBtn.contains(mx, my);
            g.fill(recBtn.x(), recBtn.y(), recBtn.x() + recBtn.w(), recBtn.y() + recBtn.h(),
                    rHov ? p.buttonHoverBg() : p.buttonBg());
            g.renderOutline(recBtn.x(), recBtn.y(), recBtn.w(), recBtn.h(), p.panelBorder());
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, "Rec", recBtn.x() + recBtn.w() / 2, recBtn.y() + 3,
                    p.textPrimary(), p.textShadow());

            y += 18;
            y = drawWrappedText(g, m.description(), pane.x() + 10, y, innerW - 8, p.textPrimary(), p.textShadow());
            StringBuilder csb = new StringBuilder("Levels: ");
            for (int i = 0; i < m.levelCosts().size(); i++) {
                if (i > 0) {
                    csb.append("  ");
                }
                csb.append("Lv").append(i + 1).append('=').append(m.levelCosts().get(i));
            }
            g.drawString(this.font, this.font.plainSubstrByWidth(csb.toString(), innerW - 8),
                    pane.x() + 10, y + 1, p.okColor(), p.textShadow());
            y += 15;
        }

        y += 4;
        g.drawString(this.font, "Smeltery & Part Material Costs (1 Ingot = 9 units, 1 Block = 81u)",
                pane.x() + 6, y, p.accentText(), p.textShadow());
        y += 14;
        for (PartCostInfo pc : tinkerData.partCosts()) {
            g.drawString(this.font, this.font.plainSubstrByWidth("[" + pc.category() + "] " + pc.name() + ": " + pc.costLabel(), innerW),
                    pane.x() + 6, y, p.textMuted(), p.textShadow());
            y += 13;
        }
        g.disableScissor();
    }

    private int drawWrappedText(GuiGraphics g, String text, int x, int y, int maxW, int color, boolean shadow) {
        if (text == null || text.isBlank()) {
            return y + 10;
        }
        List<FormattedCharSequence> lines = this.font.split(Component.literal(text), Math.max(60, maxW));
        for (FormattedCharSequence line : lines) {
            g.drawString(this.font, line, x, y, color, shadow);
            y += 10;
        }
        return y;
    }

    private String recipeLookupKey(MaterialInfo mat) {
        if (mat == null) {
            return null;
        }
        if (mat.alloyKey() != null && index.getItem(mat.alloyKey()) != null) {
            return mat.alloyKey();
        }
        if (mat.liquidKey() != null && index.getItem(mat.liquidKey()) != null) {
            return mat.liquidKey();
        }
        if (mat.itemKey() != null && (mat.itemKey().startsWith("minecraft:") || index.getItem(mat.itemKey()) != null)) {
            return mat.itemKey();
        }
        return null;
    }

    private void applyMaterialToBuilder(MaterialInfo mat, PartSlot slot) {
        if (mat == null || slot == null || !mat.hasTraitFor(slot)) {
            return;
        }
        armourMode = slot.isArmorSlot();
        if (armourMode) {
            int idx = switch (slot) {
                case PLATES -> 0;
                case GAMBESON -> 1;
                default -> 2;
            };
            armorSelection[idx] = mat.id();
            activeSlotIdx = idx;
        } else {
            int idx = switch (slot) {
                case HEAD -> 0;
                case BINDER -> 1;
                default -> 2;
            };
            toolSelection[idx] = mat.id();
            activeSlotIdx = idx;
        }
        activeTab = WikiTab.BUILDER;
        pickerScroll = 0;
        detailScroll = 0;
        clampScrolls();
    }

    private void openMultiPlannerForBuild(BuildSummary summary) {
        List<String> keys = summary.planItemKeys();
        if (keys.isEmpty()) {
            return;
        }
        boolean first = true;
        for (String k : keys) {
            if (first) {
                PlannerState.setTarget(config, k, 1, false);
                first = false;
            } else {
                PlannerState.addTarget(config, k, 1, true);
            }
        }
        PlannerState.markDirty();
        this.minecraft.setScreen(new CraftPlannerScreen(this, index, stackFactory, null, 1));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (panels.handleMouseClick(event, this,
                (key, uses) -> this.minecraft.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(key, uses))),
                () -> this.minecraft.setScreen(new ViewerConfigScreen(this)),
                () -> this.minecraft.setScreen(new CraftPlannerScreen(this, index, stackFactory, null, 1)))) {
            blurFilterBox();
            return true;
        }
        double mx = event.x();
        double my = event.y();

        if (backBtnRect().contains(mx, my) || closeBtnRect().contains(mx, my)) {
            onClose();
            return true;
        }
        for (int i = 0; i < WikiTab.values().length; i++) {
            if (modeTabRect(i).contains(mx, my)) {
                activeTab = WikiTab.values()[i];
                blurFilterBox();
                clampScrolls();
                return true;
            }
        }

        if (activeTab == WikiTab.BUILDER) {
            return handleBuilderClick(event, mx, my);
        }
        if (activeTab == WikiTab.EFFECTS) {
            return handleEffectsClick(event, mx, my);
        }
        return handleMaterialsClick(event, mx, my);
    }

    private boolean handleBuilderClick(MouseButtonEvent event, double mx, double my) {
        if (builderFilterClearRect().contains(mx, my)) {
            if (filterBox != null) {
                filterBox.setValue("");
                blurFilterBox();
            }
            return true;
        }
        if (builderFilterRect().contains(mx, my) && filterBox != null) {
            this.setFocused(filterBox);
            filterBox.setFocused(true);
            panels.getSearchBox().setFocused(false);
            return filterBox.mouseClicked(event, false) || true;
        }
        blurFilterBox();

        if (builderModeToggleRect().contains(mx, my)) {
            armourMode = !armourMode;
            pickerScroll = 0;
            detailScroll = 0;
            clampScrolls();
            return true;
        }
        BuildSummary summary = currentBuildSummary();
        if (!summary.planItemKeys().isEmpty() && builderPlanAllRect().contains(mx, my)) {
            openMultiPlannerForBuild(summary);
            return true;
        }
        for (int i = 0; i < 3; i++) {
            if (builderSlotCardRect(i).contains(mx, my)) {
                activeSlotIdx = i;
                pickerScroll = 0;
                clampScrolls();
                return true;
            }
        }
        Rect picker = builderPickerListRect();
        if (picker.contains(mx, my)) {
            List<TraitMatch> choices = filteredBuilderPicker();
            int idx = (int) ((my - picker.y() - 2 + pickerScroll) / PICKER_ROW_H);
            if (idx >= 0 && idx < choices.size()) {
                activeSelectionArray()[activeSlotIdx] = choices.get(idx).material().id();
                detailScroll = 0;
                clampScrolls();
                return true;
            }
        }
        Rect det = builderDetailRect();
        if (det.contains(mx, my)) {
            int dy = det.y() + 5 - detailScroll;
            int innerW = Math.max(80, det.w() - 10);
            for (BuildSlotSummary bs : summary.slots()) {
                MaterialInfo mat = bs.material();
                if (mat == null) {
                    continue;
                }
                String rKey = recipeLookupKey(mat);
                if (rKey != null) {
                    Rect rBtn = new Rect(det.x() + det.w() - 40, dy + 2, 34, 13);
                    if (rBtn.contains(mx, my)) {
                        this.minecraft.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(rKey, false)));
                        return true;
                    }
                }
                dy += 23;
                if (bs.trait() != null) {
                    dy += countWrappedHeight(bs.trait().description(), innerW - 4);
                }
                dy += 15;
            }
        }
        return super.mouseClicked(event, false);
    }

    private boolean handleEffectsClick(MouseButtonEvent event, double mx, double my) {
        if (topFilterClearRect().contains(mx, my)) {
            if (filterBox != null) {
                filterBox.setValue("");
                blurFilterBox();
            }
            return true;
        }
        if (topFilterRect().contains(mx, my) && filterBox != null) {
            this.setFocused(filterBox);
            filterBox.setFocused(true);
            panels.getSearchBox().setFocused(false);
            return filterBox.mouseClicked(event, false) || true;
        }
        blurFilterBox();

        PartSlot[] pillSlots = {null, PartSlot.HEAD, PartSlot.BINDER, PartSlot.ROD, PartSlot.PLATES, PartSlot.GAMBESON, PartSlot.LINKS};
        for (int i = 0; i < pillSlots.length; i++) {
            if (effectSlotPillRect(i, pillSlots.length).contains(mx, my)) {
                effectSlotFilter = pillSlots[i];
                effectScroll = 0;
                effectDetailScroll = 0;
                clampScrolls();
                return true;
            }
        }

        Rect list = effectListRect();
        if (list.contains(mx, my)) {
            List<TraitMatch> matches = filteredEffects();
            int idx = (int) ((my - list.y() - 2 + effectScroll) / EFFECT_ROW_H);
            if (idx >= 0 && idx < matches.size()) {
                TraitMatch m = matches.get(idx);
                selectedEffectKey = m.material().id() + "|" + m.slot().name();
                effectDetailScroll = 0;
                clampScrolls();
                return true;
            }
        }

        Rect det = effectDetailRect();
        TraitMatch selected = selectedEffectMatch();
        if (selected != null && det.contains(mx, my)) {
            int innerW = Math.max(80, det.w() - 12);
            int dy = det.y() + 6 - effectDetailScroll + 12 + 14 + 11
                    + countWrappedHeight(selected.trait().description(), innerW) + 6;
            if (!selected.trait().events().isEmpty()) {
                dy += 13;
            }
            dy += 5 + 20 + countWrappedHeight(selected.material().formatSourceFormula(), innerW) + 8;

            Rect useBtn = new Rect(det.x() + 6, dy, Math.min(112, (det.w() - 16) / 2 + 12), 16);
            if (useBtn.contains(mx, my)) {
                applyMaterialToBuilder(selected.material(), selected.slot());
                return true;
            }
            String rKey = recipeLookupKey(selected.material());
            if (rKey != null) {
                Rect recBtn = new Rect(useBtn.x() + useBtn.w() + 6, dy, Math.min(90, det.x() + det.w() - useBtn.x() - useBtn.w() - 12), 16);
                if (recBtn.contains(mx, my)) {
                    this.minecraft.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(rKey, false)));
                    return true;
                }
            }
        }
        return super.mouseClicked(event, false);
    }

    private boolean handleMaterialsClick(MouseButtonEvent event, double mx, double my) {
        String[] pills = {"", "Core", "DynaTech", "Networks", "MODIFIERS"};
        for (int i = 0; i < pills.length; i++) {
            if (effectSlotPillRect(i, pills.length).contains(mx, my)) {
                matAddonFilter = pills[i];
                matScroll = 0;
                matDetailScroll = 0;
                if ("MODIFIERS".equals(matAddonFilter)) {
                    blurFilterBox();
                }
                clampScrolls();
                return true;
            }
        }

        if ("MODIFIERS".equals(matAddonFilter)) {
            Rect pane = modifiersPaneRect();
            if (pane.contains(mx, my)) {
                int y = pane.y() + 6 - matDetailScroll + 15;
                int innerW = Math.max(80, pane.w() - 14);
                for (ModifierInfo m : tinkerData.modifiers()) {
                    Rect recBtn = new Rect(pane.x() + pane.w() - 44, y + 1, 36, 13);
                    if (recBtn.contains(mx, my)) {
                        this.minecraft.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(m.id(), false)));
                        return true;
                    }
                    y += 18 + countWrappedHeight(m.description(), innerW - 8) + 15;
                }
            }
            return true;
        }

        if (topFilterClearRect().contains(mx, my)) {
            if (filterBox != null) {
                filterBox.setValue("");
                blurFilterBox();
            }
            return true;
        }
        if (topFilterRect().contains(mx, my) && filterBox != null) {
            this.setFocused(filterBox);
            filterBox.setFocused(true);
            panels.getSearchBox().setFocused(false);
            return filterBox.mouseClicked(event, false) || true;
        }
        blurFilterBox();

        Rect list = matListRect();
        if (list.contains(mx, my)) {
            List<MaterialInfo> mats = filteredMaterials();
            int idx = (int) ((my - list.y() - 2 + matScroll) / MAT_ROW_H);
            if (idx >= 0 && idx < mats.size()) {
                selectedMatId = mats.get(idx).id();
                matDetailScroll = 0;
                clampScrolls();
                return true;
            }
        }

        Rect det = matDetailRect();
        MaterialInfo sel = selectedMaterial();
        if (sel != null && det.contains(mx, my)) {
            int dy = det.y() + 6 - matDetailScroll;
            int innerW = Math.max(80, det.w() - 12);
            String rKey = recipeLookupKey(sel);
            if (rKey != null) {
                Rect recBtn = new Rect(det.x() + det.w() - 78, dy + 1, 36, 14);
                if (recBtn.contains(mx, my)) {
                    this.minecraft.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(rKey, false)));
                    return true;
                }
                String planK = sel.preferredPlannerKey();
                if (planK != null && !planK.startsWith("minecraft:") && index.getItem(planK) != null) {
                    Rect planBtn = new Rect(det.x() + det.w() - 40, dy + 1, 34, 14);
                    if (planBtn.contains(mx, my)) {
                        this.minecraft.setScreen(new CraftPlannerScreen(this, index, stackFactory, planK, 1));
                        return true;
                    }
                }
            }
            dy += 20 + countWrappedHeight(sel.formatSourceFormula(), innerW) + 4 + 5;
            for (PartSlot slot : PartSlot.values()) {
                TraitInfo tr = sel.traitFor(slot);
                if (tr != null) {
                    Rect useBtn = new Rect(det.x() + det.w() - 36, dy, 30, 12);
                    if (useBtn.contains(mx, my)) {
                        applyMaterialToBuilder(sel, slot);
                        return true;
                    }
                    dy += 14 + countWrappedHeight(tr.description(), innerW - 6) + 5;
                } else {
                    dy += 13;
                }
            }
        }
        return super.mouseClicked(event, false);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (panels.handleMouseScroll(mx, my, scrollY)) {
            return true;
        }
        int step = (int) (-scrollY * 18);
        if (activeTab == WikiTab.BUILDER) {
            if (builderPickerListRect().contains(mx, my)) {
                pickerScroll += step;
                clampScrolls();
                return true;
            }
            if (builderDetailRect().contains(mx, my)) {
                detailScroll += step;
                clampScrolls();
                return true;
            }
        } else if (activeTab == WikiTab.EFFECTS) {
            if (effectListRect().contains(mx, my)) {
                effectScroll += step;
                clampScrolls();
                return true;
            }
            if (effectDetailRect().contains(mx, my)) {
                effectDetailScroll += step;
                clampScrolls();
                return true;
            }
        } else {
            if ("MODIFIERS".equals(matAddonFilter)) {
                if (modifiersPaneRect().contains(mx, my)) {
                    matDetailScroll += step;
                    clampScrolls();
                    return true;
                }
            } else if (matListRect().contains(mx, my)) {
                matScroll += step;
                clampScrolls();
                return true;
            } else if (matDetailRect().contains(mx, my)) {
                matDetailScroll += step;
                clampScrolls();
                return true;
            }
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    private void blurFilterBox() {
        if (filterBox != null) {
            filterBox.setFocused(false);
            if (this.getFocused() == filterBox) {
                this.setFocused(null);
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (filterBox != null && filterBox.isFocused()) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                blurFilterBox();
                return true;
            }
            if (filterBox.keyPressed(event)) {
                return true;
            }
            return true;
        }
        if (panels.handleKeyPressed(event, this)) {
            return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_BACKSPACE) {
            onClose();
            return true;
        }
        if (SlimefunRecipeViewerClient.isShowRecipesKey(event) || SlimefunRecipeViewerClient.isShowUsesKey(event)
                || SlimefunRecipeViewerClient.isBookmarkKey(event) || SlimefunRecipeViewerClient.isPlanKey(event)) {
            double mx = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
            double my = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
            String hov = panels.getHoveredKey(mx, my);
            if (hov != null) {
                if (SlimefunRecipeViewerClient.isBookmarkKey(event)) {
                    config.toggleBookmark(hov);
                } else if (SlimefunRecipeViewerClient.isPlanKey(event)) {
                    this.minecraft.setScreen(new CraftPlannerScreen(this, index, stackFactory, hov, 1, event.hasShiftDown()));
                } else {
                    boolean uses = SlimefunRecipeViewerClient.isShowUsesKey(event);
                    this.minecraft.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(hov, uses)));
                }
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (filterBox != null && filterBox.isFocused()) {
            return filterBox.charTyped(event);
        }
        if (panels.handleCharTyped(event, this)) {
            return true;
        }
        return super.charTyped(event);
    }

    private static String shortSlotLabel(PartSlot slot) {
        return switch (slot) {
            case HEAD -> "Head";
            case BINDER -> "Bind";
            case ROD -> "Rod";
            case PLATES -> "Plate";
            case GAMBESON -> "Gamb";
            case LINKS -> "Link";
        };
    }

    private Rect backBtnRect() { return new Rect(boxX + 6, boxY + 7, 16, 14); }
    private Rect closeBtnRect() { return new Rect(boxX + boxW - 21, boxY + 7, 14, 14); }
    private Rect bodyRect() { return new Rect(boxX + 6, boxY + 45, boxW - 12, boxH - 61); }

    private Rect modeTabRect(int idx) {
        int tabW = (boxW - 16) / 3;
        return new Rect(boxX + 6 + idx * (tabW + 2), boxY + 26, tabW, 16);
    }

    private Rect builderModeToggleRect() {
        Rect b = bodyRect();
        return new Rect(b.x(), b.y(), b.w() - 78, 16);
    }

    private Rect builderPlanAllRect() {
        Rect b = bodyRect();
        return new Rect(b.x() + b.w() - 74, b.y(), 74, 16);
    }

    private Rect builderSlotCardRect(int idx) {
        Rect b = bodyRect();
        int lw = Math.max(134, (b.w() * 44) / 100);
        return new Rect(b.x(), b.y() + 20 + idx * 23, lw, 21);
    }

    private Rect builderFilterRect() {
        Rect b = bodyRect();
        int lw = Math.max(134, (b.w() * 44) / 100);
        return new Rect(b.x(), b.y() + 90, lw - 16, 15);
    }

    private Rect builderFilterClearRect() {
        Rect b = bodyRect();
        int lw = Math.max(134, (b.w() * 44) / 100);
        return new Rect(b.x() + lw - 14, b.y() + 90, 14, 15);
    }

    private Rect builderPickerListRect() {
        Rect b = bodyRect();
        int lw = Math.max(134, (b.w() * 44) / 100);
        return new Rect(b.x(), b.y() + 108, lw, Math.max(36, b.h() - 108));
    }

    private Rect builderDetailRect() {
        Rect b = bodyRect();
        int lw = Math.max(134, (b.w() * 44) / 100);
        int rx = b.x() + lw + 5;
        return new Rect(rx, b.y() + 20, Math.max(80, b.x() + b.w() - rx), Math.max(60, b.h() - 20));
    }

    private Rect effectSlotPillRect(int idx, int count) {
        Rect b = bodyRect();
        int gap = 2;
        int pw = Math.max(24, (b.w() - gap * (count - 1)) / count);
        int x = b.x() + idx * (pw + gap);
        int w = (idx == count - 1) ? Math.max(24, b.x() + b.w() - x) : pw;
        return new Rect(x, b.y(), w, 15);
    }

    private Rect topFilterRect() {
        Rect b = bodyRect();
        return new Rect(b.x(), b.y() + 18, b.w() - 17, 15);
    }

    private Rect topFilterClearRect() {
        Rect b = bodyRect();
        return new Rect(b.x() + b.w() - 15, b.y() + 18, 15, 15);
    }

    private Rect effectListRect() {
        Rect b = bodyRect();
        int lw = Math.max(130, (b.w() * 46) / 100);
        return new Rect(b.x(), b.y() + 36, lw, Math.max(40, b.h() - 36));
    }

    private Rect effectDetailRect() {
        Rect b = bodyRect();
        int lw = Math.max(130, (b.w() * 46) / 100);
        int rx = b.x() + lw + 5;
        return new Rect(rx, b.y() + 36, Math.max(80, b.x() + b.w() - rx), Math.max(40, b.h() - 36));
    }

    private Rect matListRect() {
        Rect b = bodyRect();
        int lw = Math.max(118, (b.w() * 41) / 100);
        return new Rect(b.x(), b.y() + 36, lw, Math.max(40, b.h() - 36));
    }

    private Rect matDetailRect() {
        Rect b = bodyRect();
        int lw = Math.max(118, (b.w() * 41) / 100);
        int rx = b.x() + lw + 5;
        return new Rect(rx, b.y() + 36, Math.max(80, b.x() + b.w() - rx), Math.max(40, b.h() - 36));
    }

    private Rect modifiersPaneRect() {
        Rect b = bodyRect();
        return new Rect(b.x(), b.y() + 18, b.w(), Math.max(60, b.h() - 18));
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.returnScreen);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
