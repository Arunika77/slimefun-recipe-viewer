package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CultivationBreeding;
import id.arunika.sfrecipes.data.CultivationBreeding.BreedingChain;
import id.arunika.sfrecipes.data.CultivationBreeding.BreedingRule;
import id.arunika.sfrecipes.data.CultivationBreeding.ChainStep;
import id.arunika.sfrecipes.data.CultivationBreeding.CrossResult;
import id.arunika.sfrecipes.data.CultivationBreeding.FloraStats;
import id.arunika.sfrecipes.data.CultivationBreeding.OffspringOutcome;
import id.arunika.sfrecipes.data.CultivationBreeding.PlantEntry;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.RecipeViewerScreen.ViewRequest;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive Cultivation Breeding Wiki, 89-plant Genealogy Tree, and Crop Sticks / Propagation Simulator.
 */
public final class CultivationBreedingWikiScreen extends Screen {
    public enum WikiTab {
        GUIDE("Guide"),
        TREE("Tree (89)"),
        BREEDER("Breeder");

        final String label;

        WikiTab(String label) {
            this.label = label;
        }
    }

    private static final int STARTER_CARD_H = 22;
    private static final int TREE_ROW_H = 19;
    private static final int LINEAGE_ROW_H = 24;
    private static final int LINEAGE_HDR_H = 13;
    private static final int OUTCOME_ROW_H = 19;

    private final Screen returnScreen;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;
    private final CultivationBreeding breeding;

    private ItemPanelsRenderer panels;
    private WikiTab activeTab = WikiTab.GUIDE;
    private int tierFilter = -1; // -1 = All, 0..maxTier
    private String selectedPlantKey = "CLT_PLANT_DIAMOND";
    private String p1Key = "CLT_PLANT_COAL";
    private String p2Key = "CLT_PLANT_EARTH";
    private FloraStats p1Stats = new FloraStats(1, 1, 1);
    private FloraStats p2Stats = new FloraStats(1, 1, 1);
    private CrossResult crossResult;

    private int boxX;
    private int boxY;
    private int boxW;
    private int boxH;
    private int guideScroll = 0;
    private int treeScroll = 0;
    private int lineageScroll = 0;
    private int breederScroll = 0;

    public CultivationBreedingWikiScreen(
            Screen returnScreen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            String initialItemKey
    ) {
        super(Component.literal("Cultivation Breeding Wiki"));
        this.returnScreen = returnScreen;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;
        this.breeding = CultivationBreeding.fromIndex(index);

        PlantEntry initial = breeding.byKey(initialItemKey);
        if (initial != null) {
            this.activeTab = WikiTab.TREE;
            this.selectedPlantKey = initial.itemKey();
            List<BreedingRule> incoming = breeding.rulesForChild(initial.itemKey());
            if (!incoming.isEmpty()) {
                this.p1Key = incoming.get(0).parent1Key();
                this.p2Key = incoming.get(0).parent2Key();
            } else {
                this.p1Key = initial.itemKey();
                this.p2Key = initial.itemKey();
            }
        } else if (breeding.byKey(this.selectedPlantKey) == null && !breeding.allPlants().isEmpty()) {
            this.selectedPlantKey = breeding.allPlants().get(0).itemKey();
        }
        recomputeCross();
    }

    @Override
    protected void init() {
        this.panels = new ItemPanelsRenderer(this.minecraft, index, stackFactory, this.font);
        this.addWidget(this.panels.getSearchBox());
        this.boxW = Math.min(390, Math.max(296, this.width - 24));
        this.boxH = Math.min(258, Math.max(198, this.height - 24));
        this.boxX = (this.width - this.boxW) / 2;
        this.boxY = (this.height - this.boxH) / 2;
        clampScrolls();
    }

    private void recomputeCross() {
        this.crossResult = breeding.simulateCross(p1Key, p2Key, p1Stats, p2Stats);
        this.breederScroll = 0;
    }

    private int starterRows() {
        int count = breeding.plantsByTier(0).size();
        return Math.max(1, (count + 1) / 2);
    }

    private int computeGuideContentHeight() {
        Rect body = bodyRect();
        int w = body.w() - 12;
        int y = 4;
        y += 14 + starterRows() * STARTER_CARD_H + 8;
        y += 14 + countWrappedLines(List.of(
                "Place 2 mature plants with 1 air block between them, and double Crop Sticks.",
                "Roll per pair: 5% Child plant (Lv 1/1/1) | 5% Spread Mother | 90% Nothing.",
                "Shared-parent combos (e.g. Coal + Earth) shuffle evenly (~4.75% per child).",
                "Identical plants ALWAYS spread a copy (95% or 100%) and roll stat mutations!"
        ), w) + 6;
        y += 14 + countWrappedLines(List.of(
                "Propagation (750 J/t, 1 Genetic Nectar): 25% Child / 75% Parent copy (averages stats).",
                "Propagation speed scales by avg Strength: 180s at Str 1 down to 30s at Str 10.",
                "Note: Propagation does not unlock Plant Codex entries (use Crop Sticks or Record).",
                "Genetic Recombinator (500 J/t, 15s): mutates 1-3 random stats by +1..+3 up to 10."
        ), w) + 6;
        y += 14 + countWrappedLines(List.of(
                "Level (1-10): multiplies growth rate (base * Lv) & drop count (2x Lv5+, 3x Lv10).",
                "Strength (1-10): Crop Sticks mutation chance = 10% + avgStr * 10% (100% at Str 9+).",
                "Garden Cloche (100 J/harvest) & Compressed Cloches (x8-x64): auto-harvest at Lv rate."
        ), w) + 6;
        return y;
    }

    private int countWrappedLines(List<String> lines, int maxWidth) {
        int h = 0;
        int w = Math.max(80, maxWidth);
        for (String line : lines) {
            List<FormattedCharSequence> wrapped = this.font.split(Component.literal(line), w);
            h += Math.max(1, wrapped.size()) * 11 + 2;
        }
        return h;
    }

    private int computeLineageContentHeight(PlantEntry sel) {
        if (sel == null) {
            return 0;
        }
        int y = 4;
        List<BreedingRule> parents = breeding.rulesForChild(sel.itemKey());
        y += LINEAGE_HDR_H;
        y += parents.isEmpty() ? LINEAGE_ROW_H + 6 : parents.size() * LINEAGE_ROW_H + 4;

        BreedingChain chain = breeding.breedingChainFor(sel.itemKey());
        if (chain != null && !chain.steps().isEmpty()) {
            y += LINEAGE_HDR_H + chain.steps().size() * LINEAGE_ROW_H + 4;
        }

        List<BreedingRule> children = breeding.rulesUsingParent(sel.itemKey());
        if (!children.isEmpty()) {
            y += LINEAGE_HDR_H + children.size() * LINEAGE_ROW_H + 4;
        }
        return y;
    }

    private void clampScrolls() {
        Rect body = bodyRect();
        int maxGuide = Math.max(0, computeGuideContentHeight() - body.h());
        guideScroll = Math.max(0, Math.min(guideScroll, maxGuide));

        Rect treeList = treeListRect();
        int treeTotal = breeding.plantsByTier(tierFilter).size() * TREE_ROW_H + 4;
        treeScroll = Math.max(0, Math.min(treeScroll, Math.max(0, treeTotal - treeList.h())));

        Rect linArea = treeLineageRect();
        int linTotal = computeLineageContentHeight(breeding.byKey(selectedPlantKey));
        lineageScroll = Math.max(0, Math.min(lineageScroll, Math.max(0, linTotal - linArea.h())));

        Rect resList = breederResultListRect();
        int resCount = crossResult != null ? crossResult.outcomes().size() : 0;
        int resTotal = resCount * OUTCOME_ROW_H + 20;
        breederScroll = Math.max(0, Math.min(breederScroll, Math.max(0, resTotal - resList.h())));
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

        ItemStack cltIcon = stackFactory.getStackForSlimefun("CLT_PLANT_DARKNESS", 1);
        g.renderFakeItem(cltIcon, boxX + 25, boxY + 5);
        g.drawString(this.font, "Cultivation Breeding Wiki", boxX + 44, boxY + 9, p.accentText(), p.textShadow());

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
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, wt.label, tr.x() + tr.w() / 2, tr.y() + 4,
                    active ? p.accentText() : p.textPrimary(), p.textShadow());
        }

        switch (activeTab) {
            case GUIDE -> renderGuideTab(g, p, mouseX, mouseY);
            case TREE -> renderTreeTab(g, p, mouseX, mouseY);
            case BREEDER -> renderBreederTab(g, p, mouseX, mouseY);
        }

        String hint = switch (activeTab) {
            case GUIDE -> "Scroll: Read Wiki  |  Click any Tier 0 Primal Plant to view its Tree";
            case TREE -> "Click Plant: Inspect  |  Click Direct Parents -> Load into Breeder";
            case BREEDER -> "Stats L/R Click: +1/-1  |  Right JEI Plant: L=P1, R=P2";
        };
        g.drawString(this.font, this.font.plainSubstrByWidth(hint, boxW - 14),
                boxX + 7, boxY + boxH - 12, p.hintColor(), p.textShadow());

        String panelHov = panels.getHoveredKey(mouseX, mouseY);
        if (panelHov != null) {
            ItemStack st = panelHov.startsWith("minecraft:")
                    ? stackFactory.getStackForVanilla(panelHov, 1)
                    : stackFactory.getStackForSlimefun(panelHov, 1);
            panels.renderItemTooltip(g, this.font, st, panelHov, mouseX, mouseY);
        } else if (backBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.viewer.back")), mouseX, mouseY);
        } else if (closeBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.viewer.close")), mouseX, mouseY);
        }
    }

    private void renderGuideTab(GuiGraphics g, Palette p, int mouseX, int mouseY) {
        Rect body = bodyRect();
        g.fill(body.x(), body.y(), body.x() + body.w(), body.y() + body.h(), p.headerBg());
        g.renderOutline(body.x(), body.y(), body.w(), body.h(), p.panelBorder());

        g.enableScissor(body.x() + 1, body.y() + 1, body.x() + body.w() - 1, body.y() + body.h() - 1);
        int curY = body.y() + 5 - guideScroll;
        int innerX = body.x() + 6;
        int innerW = body.w() - 12;

        g.drawString(this.font, "1. Primal Starter Plants (Tier 0 World Drops)", innerX, curY, p.accentText(), p.textShadow());
        curY += 14;

        List<PlantEntry> starters = breeding.plantsByTier(0);
        PlantEntry hoveredStarter = null;
        int cardW = (innerW - 6) / 2;
        for (int i = 0; i < starters.size(); i++) {
            int col = i % 2;
            int row = i / 2;
            Rect cr = new Rect(innerX + col * (cardW + 6), curY + row * STARTER_CARD_H, cardW, STARTER_CARD_H - 2);
            PlantEntry pe = starters.get(i);
            boolean hov = body.contains(mouseX, mouseY) && cr.contains(mouseX, mouseY);
            if (hov) {
                hoveredStarter = pe;
            }
            g.fill(cr.x(), cr.y(), cr.x() + cr.w(), cr.y() + cr.h(), hov ? p.slotHoverBg() : p.slotBg());
            g.renderOutline(cr.x(), cr.y(), cr.w(), cr.h(), hov ? p.selectedBorder() : p.slotBorder());
            g.renderFakeItem(stackFactory.getStackForSlimefun(pe.itemKey(), 1), cr.x() + 2, cr.y() + 2);
            String lbl = pe.shortName() + " - " + (pe.obtainSummary().isEmpty() ? "World" : pe.obtainSummary());
            g.drawString(this.font, this.font.plainSubstrByWidth(lbl, cr.w() - 24),
                    cr.x() + 21, cr.y() + 6, p.accentText(), p.textShadow());
        }
        curY += starterRows() * STARTER_CARD_H + 8;

        g.drawString(this.font, "2. In-World Cross-Breeding (Crop Sticks)", innerX, curY, p.accentText(), p.textShadow());
        curY += 14;
        curY = drawWrappedBullets(g, innerX, curY, innerW, List.of(
                "Place 2 mature plants with 1 air block between them, and double Crop Sticks.",
                "Roll per pair: 5% Child plant (Lv 1/1/1) | 5% Spread Mother | 90% Nothing.",
                "Shared-parent combos (e.g. Coal + Earth) shuffle evenly (~4.75% per child).",
                "Identical plants ALWAYS spread a copy (95% or 100%) and roll stat mutations!"
        ), p);
        curY += 6;

        g.drawString(this.font, "3. Machines: Propagation & Genetic Recombinator", innerX, curY, p.accentText(), p.textShadow());
        curY += 14;
        curY = drawWrappedBullets(g, innerX, curY, innerW, List.of(
                "Propagation (750 J/t, 1 Genetic Nectar): 25% Child / 75% Parent copy (averages stats).",
                "Propagation speed scales by avg Strength: 180s at Str 1 down to 30s at Str 10.",
                "Note: Propagation does not unlock Plant Codex entries (use Crop Sticks or Record).",
                "Genetic Recombinator (500 J/t, 15s): mutates 1-3 random stats by +1..+3 up to 10."
        ), p);
        curY += 6;

        g.drawString(this.font, "4. Plant Stats (1-10) & Garden Cloches", innerX, curY, p.accentText(), p.textShadow());
        curY += 14;
        drawWrappedBullets(g, innerX, curY, innerW, List.of(
                "Level (1-10): multiplies growth rate (base * Lv) & drop count (2x Lv5+, 3x Lv10).",
                "Strength (1-10): Crop Sticks mutation chance = 10% + avgStr * 10% (100% at Str 9+).",
                "Garden Cloche (100 J/harvest) & Compressed Cloches (x8-x64): auto-harvest at Lv rate."
        ), p);

        g.disableScissor();

        if (hoveredStarter != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredStarter.displayName()).withStyle(ChatFormatting.YELLOW),
                    Component.literal("Obtain: " + hoveredStarter.obtainSummary()).withStyle(ChatFormatting.GREEN),
                    Component.literal("Click to open in Tree (89)").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        }
    }

    private int drawWrappedBullets(GuiGraphics g, int x, int startY, int maxW, List<String> lines, Palette p) {
        int y = startY;
        for (String line : lines) {
            List<FormattedCharSequence> wrapped = this.font.split(Component.literal(line), Math.max(80, maxW));
            for (FormattedCharSequence seq : wrapped) {
                g.drawString(this.font, seq, x, y, p.textPrimary(), p.textShadow());
                y += 11;
            }
            y += 2;
        }
        return y;
    }

    private void renderTreeTab(GuiGraphics g, Palette p, int mouseX, int mouseY) {
        int pillCount = 2 + breeding.maxTier(); // All + T0..Tmax
        for (int idx = 0; idx < pillCount; idx++) {
            int filterVal = idx == 0 ? -1 : idx - 1;
            Rect pr = tierFilterRect(idx, pillCount);
            boolean active = tierFilter == filterVal;
            boolean hov = pr.contains(mouseX, mouseY);
            g.fill(pr.x(), pr.y(), pr.x() + pr.w(), pr.y() + pr.h(),
                    active ? p.tabActiveBg() : (hov ? p.buttonHoverBg() : p.buttonBg()));
            g.renderOutline(pr.x(), pr.y(), pr.w(), pr.h(), active ? p.selectedBorder() : p.panelBorder());
            String lbl = filterVal < 0 ? "All" : "T" + filterVal;
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, lbl, pr.x() + pr.w() / 2, pr.y() + 4,
                    active ? p.accentText() : p.textPrimary(), p.textShadow());
        }

        // Left: Plant list
        Rect listArea = treeListRect();
        g.fill(listArea.x(), listArea.y(), listArea.x() + listArea.w(), listArea.y() + listArea.h(), p.headerBg());
        g.renderOutline(listArea.x(), listArea.y(), listArea.w(), listArea.h(), p.panelBorder());

        List<PlantEntry> list = breeding.plantsByTier(tierFilter);
        PlantEntry hoveredEntry = null;
        g.enableScissor(listArea.x() + 1, listArea.y() + 1, listArea.x() + listArea.w() - 1, listArea.y() + listArea.h() - 1);
        for (int i = 0; i < list.size(); i++) {
            int ry = listArea.y() + 2 + i * TREE_ROW_H - treeScroll;
            if (ry + TREE_ROW_H < listArea.y() || ry > listArea.y() + listArea.h()) {
                continue;
            }
            PlantEntry pe = list.get(i);
            Rect rowRect = new Rect(listArea.x() + 2, ry, listArea.w() - 4, TREE_ROW_H - 1);
            boolean sel = pe.itemKey().equals(selectedPlantKey);
            boolean hov = listArea.contains(mouseX, mouseY) && rowRect.contains(mouseX, mouseY);
            if (hov) {
                hoveredEntry = pe;
            }
            g.fill(rowRect.x(), rowRect.y(), rowRect.x() + rowRect.w(), rowRect.y() + rowRect.h(),
                    sel ? p.selectedBg() : (hov ? p.slotHoverBg() : p.slotBg()));
            if (sel || hov) {
                g.renderOutline(rowRect.x(), rowRect.y(), rowRect.w(), rowRect.h(), sel ? p.selectedBorder() : p.slotHoverBorder());
            }

            g.renderFakeItem(stackFactory.getStackForSlimefun(pe.itemKey(), 1), rowRect.x() + 2, rowRect.y() + 1);
            String badge = "T" + pe.tier();
            int badgeW = this.font.width(badge);
            g.drawString(this.font, badge, rowRect.x() + rowRect.w() - badgeW - 3, rowRect.y() + 5,
                    pe.tier() >= 7 ? p.accentText() : p.textMuted(), p.textShadow());

            int maxNameW = Math.max(24, rowRect.w() - badgeW - 26);
            g.drawString(this.font, this.font.plainSubstrByWidth(pe.shortName(), maxNameW),
                    rowRect.x() + 20, rowRect.y() + 5, sel ? p.accentText() : p.textPrimary(), p.textShadow());
        }
        g.disableScissor();

        // Right top: Selected Plant Inspector
        Rect insp = treeInspectorRect();
        g.fill(insp.x(), insp.y(), insp.x() + insp.w(), insp.y() + insp.h(), p.headerBg());
        g.renderOutline(insp.x(), insp.y(), insp.w(), insp.h(), p.panelBorder());

        PlantEntry sel = breeding.byKey(selectedPlantKey);
        if (sel != null) {
            g.renderFakeItem(stackFactory.getStackForSlimefun(sel.itemKey(), 1), insp.x() + 4, insp.y() + 4);
            String title = sel.shortName() + " (Tier " + sel.tier() + ")";
            g.drawString(this.font, this.font.plainSubstrByWidth(title, insp.w() - 26),
                    insp.x() + 23, insp.y() + 5, p.accentText(), p.textShadow());
            String rateLine = "Growth: " + CultivationBreeding.formatPercent(sel.growthRate())
                    + (sel.tier() == 0 ? " | Primal Starter" : (sel.primal() ? " | Breeding Only" : ""));
            g.drawString(this.font, this.font.plainSubstrByWidth(rateLine, insp.w() - 26),
                    insp.x() + 23, insp.y() + 15, p.infoText(), p.textShadow());
            String harvLine = "Harvests: " + sel.harvestSummary();
            g.drawString(this.font, this.font.plainSubstrByWidth(harvLine, insp.w() - 10),
                    insp.x() + 5, insp.y() + 27, p.textPrimary(), p.textShadow());
            if (!sel.drops().isEmpty()) {
                int lv10 = CultivationBreeding.dropAmount(10, sel.drops().get(0).defaultCount());
                String clocheInfo = "Lv10: x" + lv10 + " (" + CultivationBreeding.formatPercent(CultivationBreeding.clocheChancePerTick(sel.growthRate(), 10)) + "/t Cloche)";
                g.drawString(this.font, this.font.plainSubstrByWidth(clocheInfo, insp.w() - 10),
                        insp.x() + 5, insp.y() + 37, p.textMuted(), p.textShadow());
            } else if (!sel.obtainSummary().isEmpty()) {
                g.drawString(this.font, this.font.plainSubstrByWidth("Drop: " + sel.obtainSummary(), insp.w() - 10),
                        insp.x() + 5, insp.y() + 37, p.okColor(), p.textShadow());
            }

            drawBtn(g, p, treeRecipesBtnRect(), "Recipes", mouseX, mouseY, p.textPrimary());
            drawBtn(g, p, treeSetP1BtnRect(), "Set P1", mouseX, mouseY, p.infoText());
            drawBtn(g, p, treeSetP2BtnRect(), "Set P2", mouseX, mouseY, p.accentText());
        }

        // Right bottom: Lineage & Breeding Chain
        Rect linArea = treeLineageRect();
        g.fill(linArea.x(), linArea.y(), linArea.x() + linArea.w(), linArea.y() + linArea.h(), p.panelBg());
        g.renderOutline(linArea.x(), linArea.y(), linArea.w(), linArea.h(), p.panelBorder());

        BreedingRule hoveredRule = null;
        PlantEntry hoveredStepPlant = null;
        String hoveredHint = null;
        if (sel != null) {
            g.enableScissor(linArea.x() + 1, linArea.y() + 1, linArea.x() + linArea.w() - 1, linArea.y() + linArea.h() - 1);
            int curY = linArea.y() + 4 - lineageScroll;
            int innerX = linArea.x() + 4;
            int innerW = linArea.w() - 8;

            List<BreedingRule> parents = breeding.rulesForChild(sel.itemKey());
            g.drawString(this.font, parents.isEmpty() ? "Primal Source:" : "Direct Parents (Click -> Breeder):",
                    innerX, curY, p.infoText(), p.textShadow());
            curY += LINEAGE_HDR_H;

            if (parents.isEmpty()) {
                Rect r = new Rect(innerX, curY, innerW, LINEAGE_ROW_H - 2);
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), p.slotBg());
                g.renderOutline(r.x(), r.y(), r.w(), r.h(), p.slotBorder());
                g.drawString(this.font, this.font.plainSubstrByWidth(sel.obtainSummary(), r.w() - 8),
                        r.x() + 4, r.y() + 7, p.okColor(), p.textShadow());
                curY += LINEAGE_ROW_H + 4;
            } else {
                for (BreedingRule bp : parents) {
                    Rect pr = new Rect(innerX, curY, innerW, LINEAGE_ROW_H - 2);
                    if (pr.y() + pr.h() >= linArea.y() && pr.y() <= linArea.y() + linArea.h()) {
                        boolean hov = linArea.contains(mouseX, mouseY) && pr.contains(mouseX, mouseY);
                        if (hov) {
                            hoveredRule = bp;
                            hoveredHint = "Click to load parents into Breeder";
                        }
                        g.fill(pr.x(), pr.y(), pr.x() + pr.w(), pr.y() + pr.h(), hov ? p.slotHoverBg() : p.slotBg());
                        g.renderOutline(pr.x(), pr.y(), pr.w(), pr.h(), hov ? p.selectedBorder() : p.slotBorder());
                        g.renderFakeItem(stackFactory.getStackForSlimefun(bp.parent1Key(), 1), pr.x() + 2, pr.y() + 3);
                        g.drawString(this.font, "+", pr.x() + 19, pr.y() + 7, p.textMuted(), p.textShadow());
                        g.renderFakeItem(stackFactory.getStackForSlimefun(bp.parent2Key(), 1), pr.x() + 26, pr.y() + 3);
                        PlantEntry ep1 = breeding.byKey(bp.parent1Key());
                        PlantEntry ep2 = breeding.byKey(bp.parent2Key());
                        String label = (ep1 != null ? ep1.shortName() : bp.parent1Key()) + " + "
                                + (ep2 != null ? ep2.shortName() : bp.parent2Key());
                        g.drawString(this.font, this.font.plainSubstrByWidth(label, Math.max(24, pr.w() - 48)),
                                pr.x() + 45, pr.y() + 7, p.accentText(), p.textShadow());
                    }
                    curY += LINEAGE_ROW_H;
                }
                curY += 4;
            }

            BreedingChain chain = breeding.breedingChainFor(sel.itemKey());
            if (chain != null && !chain.steps().isEmpty()) {
                g.drawString(this.font, "Chain T0->Target (" + chain.requiredStarters().size() + " starters, "
                        + chain.steps().size() + " steps):", innerX, curY, p.infoText(), p.textShadow());
                curY += LINEAGE_HDR_H;
                for (int i = 0; i < chain.steps().size(); i++) {
                    ChainStep cs = chain.steps().get(i);
                    Rect sr = new Rect(innerX, curY, innerW, LINEAGE_ROW_H - 2);
                    if (sr.y() + sr.h() >= linArea.y() && sr.y() <= linArea.y() + linArea.h()) {
                        boolean hov = linArea.contains(mouseX, mouseY) && sr.contains(mouseX, mouseY);
                        if (hov) {
                            hoveredRule = cs.rule();
                            hoveredStepPlant = cs.child();
                            hoveredHint = "Left-Click: Select plant | Right-Click: Cross in Breeder";
                        }
                        g.fill(sr.x(), sr.y(), sr.x() + sr.w(), sr.y() + sr.h(), hov ? p.slotHoverBg() : p.slotBg());
                        g.renderOutline(sr.x(), sr.y(), sr.w(), sr.h(), hov ? p.selectedBorder() : p.slotBorder());
                        g.renderFakeItem(stackFactory.getStackForSlimefun(cs.child().itemKey(), 1), sr.x() + 2, sr.y() + 3);
                        String txt = (i + 1) + ". " + cs.parent1().shortName() + " + " + cs.parent2().shortName() + " -> " + cs.child().shortName();
                        g.drawString(this.font, this.font.plainSubstrByWidth(txt, Math.max(24, sr.w() - 24)),
                                sr.x() + 21, sr.y() + 7, p.textPrimary(), p.textShadow());
                    }
                    curY += LINEAGE_ROW_H;
                }
                curY += 4;
            }

            List<BreedingRule> children = breeding.rulesUsingParent(sel.itemKey());
            if (!children.isEmpty()) {
                g.drawString(this.font, "Used To Breed (" + children.size() + " children):", innerX, curY, p.infoText(), p.textShadow());
                curY += LINEAGE_HDR_H;
                for (BreedingRule cr : children) {
                    Rect rr = new Rect(innerX, curY, innerW, LINEAGE_ROW_H - 2);
                    PlantEntry child = breeding.byKey(cr.childKey());
                    PlantEntry mate = breeding.byKey(cr.otherParent(sel.itemKey()));
                    if (rr.y() + rr.h() >= linArea.y() && rr.y() <= linArea.y() + linArea.h() && child != null) {
                        boolean hov = linArea.contains(mouseX, mouseY) && rr.contains(mouseX, mouseY);
                        if (hov) {
                            hoveredRule = cr;
                            hoveredStepPlant = child;
                            hoveredHint = "Left-Click: Inspect " + child.shortName() + " | Right-Click: Cross in Breeder";
                        }
                        g.fill(rr.x(), rr.y(), rr.x() + rr.w(), rr.y() + rr.h(), hov ? p.slotHoverBg() : p.slotBg());
                        g.renderOutline(rr.x(), rr.y(), rr.w(), rr.h(), hov ? p.selectedBorder() : p.slotBorder());
                        g.renderFakeItem(stackFactory.getStackForSlimefun(child.itemKey(), 1), rr.x() + 2, rr.y() + 3);
                        String txt = "+ " + (mate != null ? mate.shortName() : cr.otherParent(sel.itemKey()))
                                + " -> " + child.shortName() + " (T" + child.tier() + ")";
                        g.drawString(this.font, this.font.plainSubstrByWidth(txt, Math.max(24, rr.w() - 24)),
                                rr.x() + 21, rr.y() + 7, p.okColor(), p.textShadow());
                    }
                    curY += LINEAGE_ROW_H;
                }
            }
            g.disableScissor();
        }

        if (hoveredEntry != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredEntry.displayName()).withStyle(ChatFormatting.YELLOW),
                    Component.literal("Tier " + hoveredEntry.tier() + " | Growth " + CultivationBreeding.formatPercent(hoveredEntry.growthRate())).withStyle(ChatFormatting.AQUA),
                    Component.literal((hoveredEntry.tier() == 0 && !hoveredEntry.obtainSummary().isEmpty())
                            ? ("Obtain: " + hoveredEntry.obtainSummary())
                            : ("Harvests: " + hoveredEntry.harvestSummary())).withStyle(ChatFormatting.WHITE)
            ), mouseX, mouseY);
        } else if (hoveredRule != null) {
            PlantEntry ep1 = breeding.byKey(hoveredRule.parent1Key());
            PlantEntry ep2 = breeding.byKey(hoveredRule.parent2Key());
            PlantEntry ec = hoveredStepPlant != null ? hoveredStepPlant : breeding.byKey(hoveredRule.childKey());
            String title = (ep1 != null ? ep1.shortName() : hoveredRule.parent1Key()) + " + "
                    + (ep2 != null ? ep2.shortName() : hoveredRule.parent2Key()) + " -> "
                    + (ec != null ? ec.shortName() : hoveredRule.childKey());
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(title).withStyle(ChatFormatting.YELLOW),
                    Component.literal("Crop Sticks: " + CultivationBreeding.formatPercent(hoveredRule.breedChance())
                            + " | Propagation: 25%").withStyle(ChatFormatting.GREEN),
                    Component.literal(hoveredHint != null ? hoveredHint : "").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        }
    }

    private void renderBreederTab(GuiGraphics g, Palette p, int mouseX, int mouseY) {
        int hoveredStatRow = -1;
        int hoveredStatCol = -1;
        for (int row = 0; row < 2; row++) {
            Rect pr = parentBoxRect(row);
            String pk = row == 0 ? p1Key : p2Key;
            FloraStats st = row == 0 ? p1Stats : p2Stats;
            PlantEntry pe = breeding.byKey(pk);

            g.fill(pr.x(), pr.y(), pr.x() + pr.w(), pr.y() + pr.h(), p.headerBg());
            g.renderOutline(pr.x(), pr.y(), pr.w(), pr.h(), p.panelBorder());

            g.drawString(this.font, row == 0 ? "P1:" : "P2:", pr.x() + 5, pr.y() + 5, row == 0 ? p.infoText() : p.accentText(), p.textShadow());
            if (pe != null) {
                g.renderFakeItem(stackFactory.getStackForSlimefun(pe.itemKey(), 1), pr.x() + 22, pr.y() + 1);
                String lbl = pe.shortName() + " (T" + pe.tier() + ")";
                g.drawString(this.font, this.font.plainSubstrByWidth(lbl, pr.w() - 95),
                        pr.x() + 41, pr.y() + 5, p.textPrimary(), p.textShadow());
            }
            drawBtn(g, p, parentResetStatsBtnRect(row), "1/1", mouseX, mouseY, p.textMuted());
            drawBtn(g, p, parentMaxStatsBtnRect(row), "10", mouseX, mouseY, p.accentText());

            String[] statNames = {"Lv ", "Spd ", "Str "};
            int[] vals = {st.level(), st.speed(), st.strength()};
            for (int si = 0; si < 3; si++) {
                Rect pill = statPillRect(row, si);
                boolean hov = pill.contains(mouseX, mouseY);
                if (hov) {
                    hoveredStatRow = row;
                    hoveredStatCol = si;
                }
                boolean maxed = vals[si] >= 10;
                int fg = maxed ? p.accentText() : (vals[si] >= 5 ? p.okColor() : p.infoText());
                g.fill(pill.x(), pill.y(), pill.x() + pill.w(), pill.y() + pill.h(),
                        hov ? p.slotHoverBg() : (maxed ? p.selectedBg() : p.slotBg()));
                g.renderOutline(pill.x(), pill.y(), pill.w(), pill.h(), hov ? p.selectedBorder() : fg);
                ItemPanelsRenderer.drawCenteredLabel(g, this.font, statNames[si] + vals[si] + "/10",
                        pill.x() + pill.w() / 2, pill.y() + 3, fg, p.textShadow());
            }
        }

        drawBtn(g, p, swapBtnRect(), "Swap", mouseX, mouseY, p.textPrimary());
        drawBtn(g, p, cloneBtnRect(), "Clone P1", mouseX, mouseY, p.okColor());
        drawBtn(g, p, maxBothBtnRect(), "Max 10", mouseX, mouseY, p.accentText());

        if (crossResult != null) {
            String summary = "Avg " + crossResult.averagedStats().compact()
                    + " | Mut " + CultivationBreeding.formatPercent(crossResult.cropSticksMutateChance())
                    + " | Prop " + CultivationBreeding.formatSeconds(crossResult.propagationSeconds());
            int sumX = maxBothBtnRect().x() + maxBothBtnRect().w() + 6;
            g.drawString(this.font, this.font.plainSubstrByWidth(summary, Math.max(40, boxX + boxW - 8 - sumX)),
                    sumX, swapBtnRect().y() + 4, p.infoText(), p.textShadow());
        }

        Rect resArea = breederResultListRect();
        g.fill(resArea.x(), resArea.y(), resArea.x() + resArea.w(), resArea.y() + resArea.h(), p.headerBg());
        g.renderOutline(resArea.x(), resArea.y(), resArea.w(), resArea.h(), p.panelBorder());

        int hdrY = breederTableHdrY();
        int outCount = crossResult != null ? crossResult.outcomes().size() : 0;
        g.drawString(this.font, "Outcomes (" + outCount + ")", resArea.x() + 4, hdrY, p.accentText(), p.textShadow());
        int propColX = resArea.x() + resArea.w() - 42;
        int cropColX = propColX - 46;
        g.drawString(this.font, "Crop %", cropColX, hdrY, p.textMuted(), p.textShadow());
        g.drawString(this.font, "Prop %", propColX, hdrY, p.textMuted(), p.textShadow());

        OffspringOutcome hoveredOutcome = null;
        g.enableScissor(resArea.x() + 1, resArea.y() + 1, resArea.x() + resArea.w() - 1, resArea.y() + resArea.h() - 1);
        if (crossResult == null || !crossResult.compatible()) {
            drawWrappedBullets(g, resArea.x() + 6, resArea.y() + 8, resArea.w() - 12, List.of(
                    "Incompatible parents! No breeding pair exists for these two plants.",
                    "Click [Clone P1] to cross identical plants (100% spread + stat mutation),",
                    "or pick a valid pair from the Tree (89) tab."
            ), p);
        } else {
            List<OffspringOutcome> list = crossResult.outcomes();
            for (int i = 0; i < list.size(); i++) {
                int ry = resArea.y() + 2 + i * OUTCOME_ROW_H - breederScroll;
                if (ry + OUTCOME_ROW_H < resArea.y() || ry > resArea.y() + resArea.h()) {
                    continue;
                }
                OffspringOutcome oc = list.get(i);
                Rect row = new Rect(resArea.x() + 2, ry, resArea.w() - 4, OUTCOME_ROW_H - 1);
                boolean hov = resArea.contains(mouseX, mouseY) && row.contains(mouseX, mouseY);
                if (hov) {
                    hoveredOutcome = oc;
                }
                g.fill(row.x(), row.y(), row.x() + row.w(), row.y() + row.h(), hov ? p.slotHoverBg() : p.slotBg());
                if (hov) {
                    g.renderOutline(row.x(), row.y(), row.w(), row.h(), p.slotHoverBorder());
                }
                PlantEntry pe = oc.plant();
                g.renderFakeItem(stackFactory.getStackForSlimefun(pe.itemKey(), 1), row.x() + 2, row.y() + 1);
                String role = oc.isChild() ? "CHILD " : (oc.mutatesStats() ? "SPREAD " : "COPY ");
                String nameStr = role + pe.shortName() + " (T" + pe.tier() + ")";
                int maxNameW = Math.max(30, cropColX - (row.x() + 22));
                g.drawString(this.font, this.font.plainSubstrByWidth(nameStr, maxNameW),
                        row.x() + 21, row.y() + 5, oc.isChild() ? p.accentText() : p.textPrimary(), p.textShadow());

                String cropStr = oc.cropSticksChance() > 1e-12 ? CultivationBreeding.formatPercent(oc.cropSticksChance()) : "-";
                String propStr = oc.propagationChance() > 1e-12 ? CultivationBreeding.formatPercent(oc.propagationChance()) : "-";
                g.drawString(this.font, cropStr, cropColX, row.y() + 5,
                        oc.cropSticksChance() > 1e-12 ? p.okColor() : p.textMuted(), p.textShadow());
                g.drawString(this.font, propStr, propColX, row.y() + 5,
                        oc.propagationChance() > 1e-12 ? p.infoText() : p.textMuted(), p.textShadow());
            }
            if (crossResult.cropSticksNoSpawnChance() > 1e-12) {
                int fy = resArea.y() + 4 + list.size() * OUTCOME_ROW_H - breederScroll;
                if (fy + 12 >= resArea.y() && fy <= resArea.y() + resArea.h()) {
                    g.drawString(this.font, "Crop Sticks Fail / No Spawn: "
                                    + CultivationBreeding.formatPercent(crossResult.cropSticksNoSpawnChance()),
                            resArea.x() + 6, fy, p.dangerText(), p.textShadow());
                }
            }
        }
        g.disableScissor();

        if (hoveredStatRow >= 0) {
            String[] statDesc = {
                    "Level: scales growth rate (base * Lv) & drop multiplier (2x Lv5+, 3x Lv10)",
                    "Speed: affects in-world growth tick frequency",
                    "Strength: scales Crop Sticks mutation rate (10% + avgStr*10%) & Propagation speed"
            };
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(statDesc[hoveredStatCol]).withStyle(ChatFormatting.YELLOW),
                    Component.literal("Left-Click: +1  |  Right-Click: -1").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        } else if (hoveredOutcome != null && crossResult != null) {
            PlantEntry pe = hoveredOutcome.plant();
            String cropStatNote = hoveredOutcome.isChild()
                    ? "Crop Sticks child stats: reset to 1/1/1 (Lv/Spd/Str)"
                    : (hoveredOutcome.mutatesStats()
                            ? "Crop Sticks spread stats: " + crossResult.averagedStats().compact()
                                    + " (+" + CultivationBreeding.formatPercent(crossResult.cropSticksMutateChance()) + " +1 each)"
                            : "Crop Sticks does not copy P2 when distinct");
            String propStatNote = "Propagation stats (auto-analyzed): " + crossResult.averagedStats().compact()
                    + " in " + CultivationBreeding.formatSeconds(crossResult.propagationSeconds()) + " (750 J/t)";
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(pe.displayName() + " (Tier " + pe.tier() + ")").withStyle(ChatFormatting.YELLOW),
                    Component.literal("Crop Sticks: " + CultivationBreeding.formatPercent(hoveredOutcome.cropSticksChance())
                            + " | Propagation: " + CultivationBreeding.formatPercent(hoveredOutcome.propagationChance())).withStyle(ChatFormatting.GREEN),
                    Component.literal(cropStatNote).withStyle(ChatFormatting.GRAY),
                    Component.literal(propStatNote).withStyle(ChatFormatting.AQUA),
                    Component.literal("Left-Click: Recipes  |  Right-Click: Set as Parent 1").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        }
    }

    private void drawBtn(GuiGraphics g, Palette p, Rect r, String label, int mx, int my, int textColor) {
        boolean hov = r.contains(mx, my);
        g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), hov ? p.buttonHoverBg() : p.buttonBg());
        g.renderOutline(r.x(), r.y(), r.w(), r.h(), hov ? p.selectedBorder() : p.panelBorder());
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, label, r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, textColor, p.textShadow());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (panels.handleMouseClick(
                event,
                this,
                (key, rightClick) -> {
                    PlantEntry pe = breeding.byKey(key);
                    if (pe != null) {
                        if (activeTab == WikiTab.BREEDER) {
                            if (rightClick) {
                                p2Key = pe.itemKey();
                            } else {
                                p1Key = pe.itemKey();
                            }
                            recomputeCross();
                        } else {
                            selectedPlantKey = pe.itemKey();
                            activeTab = WikiTab.TREE;
                            lineageScroll = 0;
                            clampScrolls();
                        }
                    } else {
                        this.minecraft.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(key, rightClick)));
                    }
                },
                () -> this.minecraft.setScreen(new ViewerConfigScreen(this)),
                () -> this.minecraft.setScreen(new CraftPlannerScreen(this, index, stackFactory, null, 1))
        )) {
            return true;
        }

        double mx = event.x();
        double my = event.y();
        int btn = event.button();

        if (backBtnRect().contains(mx, my) || closeBtnRect().contains(mx, my)) {
            onClose();
            return true;
        }

        WikiTab[] tabVals = WikiTab.values();
        for (int i = 0; i < tabVals.length; i++) {
            if (modeTabRect(i).contains(mx, my)) {
                activeTab = tabVals[i];
                clampScrolls();
                return true;
            }
        }

        if (activeTab == WikiTab.GUIDE) {
            Rect body = bodyRect();
            if (body.contains(mx, my)) {
                int curY = body.y() + 5 - guideScroll + 14;
                int innerX = body.x() + 6;
                int innerW = body.w() - 12;
                int cardW = (innerW - 6) / 2;
                List<PlantEntry> starters = breeding.plantsByTier(0);
                for (int i = 0; i < starters.size(); i++) {
                    int col = i % 2;
                    int row = i / 2;
                    Rect cr = new Rect(innerX + col * (cardW + 6), curY + row * STARTER_CARD_H, cardW, STARTER_CARD_H - 2);
                    if (cr.contains(mx, my)) {
                        selectedPlantKey = starters.get(i).itemKey();
                        tierFilter = -1;
                        activeTab = WikiTab.TREE;
                        lineageScroll = 0;
                        clampScrolls();
                        return true;
                    }
                }
            }
        } else if (activeTab == WikiTab.TREE) {
            int pillCount = 2 + breeding.maxTier();
            for (int idx = 0; idx < pillCount; idx++) {
                if (tierFilterRect(idx, pillCount).contains(mx, my)) {
                    tierFilter = idx == 0 ? -1 : idx - 1;
                    treeScroll = 0;
                    clampScrolls();
                    return true;
                }
            }
            Rect listArea = treeListRect();
            if (listArea.contains(mx, my)) {
                List<PlantEntry> list = breeding.plantsByTier(tierFilter);
                for (int i = 0; i < list.size(); i++) {
                    int ry = listArea.y() + 2 + i * TREE_ROW_H - treeScroll;
                    if (my >= ry && my < ry + TREE_ROW_H) {
                        selectedPlantKey = list.get(i).itemKey();
                        lineageScroll = 0;
                        clampScrolls();
                        return true;
                    }
                }
            }
            PlantEntry sel = breeding.byKey(selectedPlantKey);
            if (sel != null) {
                if (treeRecipesBtnRect().contains(mx, my)) {
                    this.minecraft.setScreen(new RecipeViewerScreen(
                            this, index, stackFactory, new ViewRequest(sel.itemKey(), btn == 1)));
                    return true;
                }
                if (treeSetP1BtnRect().contains(mx, my)) {
                    p1Key = sel.itemKey();
                    recomputeCross();
                    activeTab = WikiTab.BREEDER;
                    clampScrolls();
                    return true;
                }
                if (treeSetP2BtnRect().contains(mx, my)) {
                    p2Key = sel.itemKey();
                    recomputeCross();
                    activeTab = WikiTab.BREEDER;
                    clampScrolls();
                    return true;
                }
                Rect linArea = treeLineageRect();
                if (linArea.contains(mx, my)) {
                    int curY = linArea.y() + 4 - lineageScroll + LINEAGE_HDR_H;
                    List<BreedingRule> parents = breeding.rulesForChild(sel.itemKey());
                    if (parents.isEmpty()) {
                        curY += LINEAGE_ROW_H + 4;
                    } else {
                        for (BreedingRule bp : parents) {
                            if (my >= curY && my < curY + LINEAGE_ROW_H) {
                                p1Key = bp.parent1Key();
                                p2Key = bp.parent2Key();
                                recomputeCross();
                                activeTab = WikiTab.BREEDER;
                                clampScrolls();
                                return true;
                            }
                            curY += LINEAGE_ROW_H;
                        }
                        curY += 4;
                    }

                    BreedingChain chain = breeding.breedingChainFor(sel.itemKey());
                    if (chain != null && !chain.steps().isEmpty()) {
                        curY += LINEAGE_HDR_H;
                        for (ChainStep cs : chain.steps()) {
                            if (my >= curY && my < curY + LINEAGE_ROW_H) {
                                if (btn == 1) {
                                    p1Key = cs.parent1().itemKey();
                                    p2Key = cs.parent2().itemKey();
                                    recomputeCross();
                                    activeTab = WikiTab.BREEDER;
                                } else {
                                    selectedPlantKey = cs.child().itemKey();
                                    lineageScroll = 0;
                                }
                                clampScrolls();
                                return true;
                            }
                            curY += LINEAGE_ROW_H;
                        }
                        curY += 4;
                    }

                    List<BreedingRule> children = breeding.rulesUsingParent(sel.itemKey());
                    if (!children.isEmpty()) {
                        curY += LINEAGE_HDR_H;
                        for (BreedingRule cr : children) {
                            if (my >= curY && my < curY + LINEAGE_ROW_H) {
                                if (btn == 1) {
                                    p1Key = cr.parent1Key();
                                    p2Key = cr.parent2Key();
                                    recomputeCross();
                                    activeTab = WikiTab.BREEDER;
                                } else {
                                    selectedPlantKey = cr.childKey();
                                    lineageScroll = 0;
                                }
                                clampScrolls();
                                return true;
                            }
                            curY += LINEAGE_ROW_H;
                        }
                    }
                }
            }
        } else if (activeTab == WikiTab.BREEDER) {
            for (int row = 0; row < 2; row++) {
                FloraStats cur = row == 0 ? p1Stats : p2Stats;
                if (parentResetStatsBtnRect(row).contains(mx, my)) {
                    FloraStats next = new FloraStats(1, 1, 1);
                    if (row == 0) {
                        p1Stats = next;
                    } else {
                        p2Stats = next;
                    }
                    recomputeCross();
                    return true;
                }
                if (parentMaxStatsBtnRect(row).contains(mx, my)) {
                    FloraStats next = new FloraStats(10, 10, 10);
                    if (row == 0) {
                        p1Stats = next;
                    } else {
                        p2Stats = next;
                    }
                    recomputeCross();
                    return true;
                }
                for (int si = 0; si < 3; si++) {
                    if (statPillRect(row, si).contains(mx, my)) {
                        int delta = btn == 1 ? -1 : 1;
                        int lv = cur.level();
                        int sp = cur.speed();
                        int st = cur.strength();
                        if (si == 0) {
                            lv = CultivationBreeding.cycleStat(lv, delta);
                        } else if (si == 1) {
                            sp = CultivationBreeding.cycleStat(sp, delta);
                        } else {
                            st = CultivationBreeding.cycleStat(st, delta);
                        }
                        FloraStats updated = new FloraStats(lv, sp, st);
                        if (row == 0) {
                            p1Stats = updated;
                        } else {
                            p2Stats = updated;
                        }
                        recomputeCross();
                        return true;
                    }
                }
            }
            if (swapBtnRect().contains(mx, my)) {
                String tk = p1Key;
                p1Key = p2Key;
                p2Key = tk;
                FloraStats ts = p1Stats;
                p1Stats = p2Stats;
                p2Stats = ts;
                recomputeCross();
                return true;
            }
            if (cloneBtnRect().contains(mx, my)) {
                p2Key = p1Key;
                p2Stats = p1Stats;
                recomputeCross();
                return true;
            }
            if (maxBothBtnRect().contains(mx, my)) {
                p1Stats = new FloraStats(10, 10, 10);
                p2Stats = new FloraStats(10, 10, 10);
                recomputeCross();
                return true;
            }
            Rect resArea = breederResultListRect();
            if (crossResult != null && crossResult.compatible() && resArea.contains(mx, my)) {
                List<OffspringOutcome> list = crossResult.outcomes();
                for (int i = 0; i < list.size(); i++) {
                    int ry = resArea.y() + 2 + i * OUTCOME_ROW_H - breederScroll;
                    if (my >= ry && my < ry + OUTCOME_ROW_H) {
                        PlantEntry pe = list.get(i).plant();
                        if (btn == 1) {
                            p1Key = pe.itemKey();
                            recomputeCross();
                        } else {
                            this.minecraft.setScreen(new RecipeViewerScreen(
                                    this, index, stackFactory, new ViewRequest(pe.itemKey(), false)));
                        }
                        return true;
                    }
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
        if (scrollY != 0) {
            int delta = scrollY > 0 ? -18 : 18;
            if (activeTab == WikiTab.GUIDE && bodyRect().contains(mx, my)) {
                guideScroll += delta;
                clampScrolls();
                return true;
            }
            if (activeTab == WikiTab.TREE) {
                if (treeListRect().contains(mx, my)) {
                    treeScroll += delta;
                    clampScrolls();
                    return true;
                }
                if (treeLineageRect().contains(mx, my)) {
                    lineageScroll += delta;
                    clampScrolls();
                    return true;
                }
            }
            if (activeTab == WikiTab.BREEDER && breederResultListRect().contains(mx, my)) {
                breederScroll += delta;
                clampScrolls();
                return true;
            }
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (panels.handleKeyPressed(event, this)) {
            return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE) {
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
        if (panels.handleCharTyped(event, this)) {
            return true;
        }
        return super.charTyped(event);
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

    private Rect backBtnRect() { return new Rect(boxX + 6, boxY + 6, 16, 14); }
    private Rect closeBtnRect() { return new Rect(boxX + boxW - 21, boxY + 6, 14, 14); }

    private Rect modeTabRect(int idx) {
        int innerW = boxW - 12;
        int gap = 4;
        int w = (innerW - gap * 2) / 3;
        return new Rect(boxX + 6 + idx * (w + gap), boxY + 26, w, 16);
    }

    private Rect bodyRect() {
        return new Rect(boxX + 6, boxY + 46, boxW - 12, Math.max(80, boxH - 60));
    }

    private Rect tierFilterRect(int idx, int count) {
        Rect body = bodyRect();
        int gap = 2;
        int w = (body.w() - gap * (count - 1)) / count;
        int x = body.x() + idx * (w + gap);
        int lastW = idx == count - 1 ? (body.x() + body.w() - x) : w;
        return new Rect(x, body.y(), lastW, 16);
    }

    private Rect treeListRect() {
        Rect body = bodyRect();
        int leftW = (body.w() * 44) / 100;
        return new Rect(body.x(), body.y() + 19, leftW, body.h() - 19);
    }

    private Rect treeInspectorRect() {
        Rect body = bodyRect();
        Rect list = treeListRect();
        int rx = list.x() + list.w() + 5;
        return new Rect(rx, body.y() + 19, body.x() + body.w() - rx, 66);
    }

    private Rect treeRecipesBtnRect() {
        Rect insp = treeInspectorRect();
        int w = (insp.w() - 16) / 3;
        return new Rect(insp.x() + 4, insp.y() + 49, w, 14);
    }

    private Rect treeSetP1BtnRect() {
        Rect r0 = treeRecipesBtnRect();
        return new Rect(r0.x() + r0.w() + 4, r0.y(), r0.w(), 14);
    }

    private Rect treeSetP2BtnRect() {
        Rect r1 = treeSetP1BtnRect();
        Rect insp = treeInspectorRect();
        int x = r1.x() + r1.w() + 4;
        return new Rect(x, r1.y(), Math.max(30, insp.x() + insp.w() - 4 - x), 14);
    }

    private Rect treeLineageRect() {
        Rect body = bodyRect();
        Rect insp = treeInspectorRect();
        int py = insp.y() + insp.h() + 3;
        return new Rect(insp.x(), py, insp.w(), Math.max(40, body.y() + body.h() - py));
    }

    private Rect parentBoxRect(int row) {
        Rect body = bodyRect();
        return new Rect(body.x(), body.y() + row * 36, body.w(), 34);
    }

    private Rect parentMaxStatsBtnRect(int row) {
        Rect pr = parentBoxRect(row);
        return new Rect(pr.x() + pr.w() - 26, pr.y() + 2, 22, 13);
    }

    private Rect parentResetStatsBtnRect(int row) {
        Rect maxB = parentMaxStatsBtnRect(row);
        return new Rect(maxB.x() - 28, maxB.y(), 25, 13);
    }

    private Rect statPillRect(int row, int statIdx) {
        Rect pr = parentBoxRect(row);
        int innerW = pr.w() - 8;
        int gap = 4;
        int w = (innerW - gap * 2) / 3;
        int x = pr.x() + 4 + statIdx * (w + gap);
        int finalW = statIdx == 2 ? (pr.x() + pr.w() - 4 - x) : w;
        return new Rect(x, pr.y() + 18, finalW, 13);
    }

    private Rect swapBtnRect() {
        Rect body = bodyRect();
        return new Rect(body.x(), body.y() + 72, 38, 15);
    }

    private Rect cloneBtnRect() {
        Rect s = swapBtnRect();
        return new Rect(s.x() + s.w() + 4, s.y(), 54, 15);
    }

    private Rect maxBothBtnRect() {
        Rect c = cloneBtnRect();
        return new Rect(c.x() + c.w() + 4, c.y(), 44, 15);
    }

    private int breederTableHdrY() {
        return bodyRect().y() + 90;
    }

    private Rect breederResultListRect() {
        Rect body = bodyRect();
        int ry = body.y() + 101;
        return new Rect(body.x(), ry, body.w(), Math.max(40, body.y() + body.h() - ry));
    }
}
