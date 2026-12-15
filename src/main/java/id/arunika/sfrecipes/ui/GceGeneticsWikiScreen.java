package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.GceGenetics;
import id.arunika.sfrecipes.data.GceGenetics.BreedingPair;
import id.arunika.sfrecipes.data.GceGenetics.ChickenEntry;
import id.arunika.sfrecipes.data.GceGenetics.OffspringChance;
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
import java.util.Arrays;
import java.util.List;

/**
 * Interactive GeneticChickengineering (GCE) Wiki, 64-chicken DNA Tree, and Mendelian Punnett Calculator.
 */
public final class GceGeneticsWikiScreen extends Screen {
    public enum WikiTab {
        GUIDE("Guide"),
        TREE("Tree (64)"),
        PUNNETT("Punnett");

        final String label;

        WikiTab(String label) {
            this.label = label;
        }
    }

    private static final int ALLELE_CARD_H = 22;
    private static final int TREE_ROW_H = 19;
    private static final int PAIR_ROW_H = 27;
    private static final int OFFSPRING_ROW_H = 19;

    private final Screen returnScreen;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;
    private final GceGenetics genetics;

    private ItemPanelsRenderer panels;
    private WikiTab activeTab = WikiTab.GUIDE;
    private int tierFilter = -1; // -1 = All, 0..6 = Tier
    private int selectedTyping = 0; // default Netherite
    private int[] p1States = GceGenetics.pureStatesForTyping(31); // Bone
    private int[] p2States = GceGenetics.pureStatesForTyping(47); // Cobblestone
    private List<OffspringChance> crossResults = List.of();

    private int boxX;
    private int boxY;
    private int boxW;
    private int boxH;
    private int guideScroll = 0;
    private int treeScroll = 0;
    private int pairsScroll = 0;
    private int punnettScroll = 0;

    public GceGeneticsWikiScreen(
            Screen returnScreen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            String initialItemKey
    ) {
        super(Component.literal("GCE Genetics Wiki"));
        this.returnScreen = returnScreen;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;
        this.genetics = GceGenetics.fromIndex(index);

        ChickenEntry initial = genetics.byKey(initialItemKey);
        if (initial != null) {
            this.activeTab = WikiTab.TREE;
            this.selectedTyping = initial.typing();
            List<BreedingPair> pairs = genetics.optimalPairsFor(initial.typing());
            if (!pairs.isEmpty()) {
                this.p1States = GceGenetics.pureStatesForTyping(pairs.get(0).parent1().typing());
                this.p2States = GceGenetics.pureStatesForTyping(pairs.get(0).parent2().typing());
            } else {
                this.p1States = GceGenetics.pureStatesForTyping(initial.typing());
                this.p2States = GceGenetics.pureStatesForTyping(initial.typing());
            }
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
        this.crossResults = genetics.calculateCross(p1States, p2States);
        this.punnettScroll = 0;
    }

    private int computeGuideContentHeight() {
        Rect body = bodyRect();
        int y = 4;
        y += 14; // Section 1 hdr
        y += 3 * ALLELE_CARD_H + 8; // 6 allele cards (2x3)
        y += 14; // Section 2 hdr
        y += countWrappedLines(List.of(
                "6 genes (b c d f s w): BB = pure dom, Bb = carrier, bb = active recessive.",
                "Product depends only on homozygous recessive pairs (bb). Tier = # of bb pairs.",
                "Wild chickens caught with Chicken Net have 30% mutation on up to 2 genes."
        ), body.w() - 12) + 6;
        y += 14; // Section 3 hdr
        y += countWrappedLines(List.of(
                "1. Capture wild chickens (Chicken Net) -> 2. Genetic Sequencer (60 J/s, 30s).",
                "3. Tier 1: Breed 2 carriers (Bb x Bb) in Private Coop -> 25% pure bb.",
                "4. Tier 2-6: Breed 2 Tier (k-1) parents sharing (k-2) recessive genes:",
                "   Gen1 (P1 x P2) = 100% F1 (XxYy) | Gen2 (F1 x F1) = 6.25% | Backcross = 25%."
        ), body.w() - 12) + 6;
        y += 14; // Section 4 hdr
        y += countWrappedLines(List.of(
                "Time = max(1, (14 + Tier - 2 * PureDomPairs) / Speed). Purify BB to save 2s/pair!",
                "Chambers: T1 1x (100 J/s) | Boosted 2x (150 J/s) | Ultimate 10x (1000 J/s).",
                "MyBezo Compressed (x8-x64): stack adult chickens to multiply output & power."
        ), body.w() - 12) + 6;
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

    private void clampScrolls() {
        Rect body = bodyRect();
        int maxGuide = Math.max(0, computeGuideContentHeight() - body.h());
        guideScroll = Math.max(0, Math.min(guideScroll, maxGuide));

        Rect treeList = treeListRect();
        int treeTotal = genetics.chickensByTier(tierFilter).size() * TREE_ROW_H + 4;
        treeScroll = Math.max(0, Math.min(treeScroll, Math.max(0, treeTotal - treeList.h())));

        Rect pairsList = treePairsRect();
        int pairCount = Math.max(1, genetics.optimalPairsFor(selectedTyping).size());
        int pairsTotal = pairCount * PAIR_ROW_H + 16;
        pairsScroll = Math.max(0, Math.min(pairsScroll, Math.max(0, pairsTotal - pairsList.h())));

        Rect resList = punnettResultListRect();
        int resTotal = crossResults.size() * OFFSPRING_ROW_H + 4;
        punnettScroll = Math.max(0, Math.min(punnettScroll, Math.max(0, resTotal - resList.h())));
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

        ItemStack chickIcon = stackFactory.getStackForSlimefun("GCE_POCKET_CHICKEN", 1);
        g.renderFakeItem(chickIcon, boxX + 25, boxY + 5);
        g.drawString(this.font, "GCE Genetics Wiki", boxX + 44, boxY + 9, p.accentText(), p.textShadow());

        // Mode tabs: Guide | Tree (64) | Punnett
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
            case PUNNETT -> renderPunnettTab(g, p, mouseX, mouseY);
        }

        // Bottom hint
        String hint = switch (activeTab) {
            case GUIDE -> "Scroll: Read Wiki  |  Click any Tier 1 Allele to inspect its Tree";
            case TREE -> "Click Chicken: Inspect  |  Click Pair -> Load into Punnett Calculator";
            case PUNNETT -> "Click Gene Pill (BB/Bb/bb) to cycle  |  Right Panel: L=P1, R=P2";
        };
        g.drawString(this.font, this.font.plainSubstrByWidth(hint, boxW - 14),
                boxX + 7, boxY + boxH - 12, p.hintColor(), p.textShadow());

        // Right/Left JEI hover tooltip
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

        // Section 1: 6 Base Alleles
        g.drawString(this.font, "1. Base Recessive Alleles (Tier 1 Foundation)", innerX, curY, p.accentText(), p.textShadow());
        curY += 14;

        ChickenEntry hoveredAllele = null;
        int cardW = (innerW - 6) / 2;
        for (int i = 0; i < GceGenetics.ALLELES.length; i++) {
            int col = i % 2;
            int row = i / 2;
            Rect cr = new Rect(innerX + col * (cardW + 6), curY + row * ALLELE_CARD_H, cardW, ALLELE_CARD_H - 2);
            ChickenEntry ce = genetics.byTyping(GceGenetics.ALLELE_TYPING[i]);
            boolean hov = body.contains(mouseX, mouseY) && cr.contains(mouseX, mouseY);
            if (hov && ce != null) {
                hoveredAllele = ce;
            }
            g.fill(cr.x(), cr.y(), cr.x() + cr.w(), cr.y() + cr.h(), hov ? p.slotHoverBg() : p.slotBg());
            g.renderOutline(cr.x(), cr.y(), cr.w(), cr.h(), hov ? p.selectedBorder() : p.slotBorder());
            if (ce != null) {
                g.renderFakeItem(stackFactory.getStackForSlimefun(ce.itemKey(), 1), cr.x() + 2, cr.y() + 2);
                String lbl = GceGenetics.ALLELES[i] + " (" + GceGenetics.formatGene(i, GceGenetics.STATE_REC) + ") - " + GceGenetics.ALLELE_NAMES[i];
                g.drawString(this.font, this.font.plainSubstrByWidth(lbl, cr.w() - 24),
                        cr.x() + 21, cr.y() + 6, p.accentText(), p.textShadow());
            }
        }
        curY += 3 * ALLELE_CARD_H + 8;

        // Section 2: Rules
        g.drawString(this.font, "2. Mendelian Rules", innerX, curY, p.accentText(), p.textShadow());
        curY += 14;
        curY = drawWrappedBullets(g, innerX, curY, innerW, List.of(
                "6 genes (b c d f s w): BB = pure dom, Bb = carrier, bb = active recessive.",
                "Product depends only on homozygous recessive pairs (bb). Tier = # of bb pairs.",
                "Wild chickens caught with Chicken Net have 30% mutation on up to 2 genes."
        ), p);
        curY += 6;

        // Section 3: Progression
        g.drawString(this.font, "3. Breeding Workflow (Tier 0 -> Tier 6)", innerX, curY, p.accentText(), p.textShadow());
        curY += 14;
        curY = drawWrappedBullets(g, innerX, curY, innerW, List.of(
                "1. Capture wild chickens (Chicken Net) -> 2. Genetic Sequencer (60 J/s, 30s).",
                "3. Tier 1: Breed 2 carriers (Bb x Bb) in Private Coop -> 25% pure bb.",
                "4. Tier 2-6: Breed 2 Tier (k-1) parents sharing (k-2) recessive genes:",
                "   Gen1 (P1 x P2) = 100% F1 (XxYy) | Gen2 (F1 x F1) = 6.25% | Backcross = 25%."
        ), p);
        curY += 6;

        // Section 4: Excitation Speed
        g.drawString(this.font, "4. Excitation Speed & MyBezo Compressed Chambers", innerX, curY, p.accentText(), p.textShadow());
        curY += 14;
        drawWrappedBullets(g, innerX, curY, innerW, List.of(
                "Time = max(1, (14 + Tier - 2 * PureDomPairs) / Speed). Purify BB to save 2s/pair!",
                "Chambers: T1 1x (100 J/s) | Boosted 2x (150 J/s) | Ultimate 10x (1000 J/s).",
                "MyBezo Compressed (x8-x64): stack adult chickens to multiply output & power."
        ), p);

        g.disableScissor();

        if (hoveredAllele != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredAllele.displayName()).withStyle(ChatFormatting.YELLOW),
                    Component.literal("DNA: " + hoveredAllele.pureDna() + " (Tier " + hoveredAllele.tier() + ")").withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to open in Tree (64)").withStyle(ChatFormatting.BLUE)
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
        // Tier filter bar (All, T0..T6)
        for (int idx = 0; idx < 8; idx++) {
            int filterVal = idx == 0 ? -1 : idx - 1;
            Rect pr = tierFilterRect(idx);
            boolean active = tierFilter == filterVal;
            boolean hov = pr.contains(mouseX, mouseY);
            g.fill(pr.x(), pr.y(), pr.x() + pr.w(), pr.y() + pr.h(),
                    active ? p.tabActiveBg() : (hov ? p.buttonHoverBg() : p.buttonBg()));
            g.renderOutline(pr.x(), pr.y(), pr.w(), pr.h(), active ? p.selectedBorder() : p.panelBorder());
            String lbl = filterVal < 0 ? "All" : "T" + filterVal;
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, lbl, pr.x() + pr.w() / 2, pr.y() + 4,
                    active ? p.accentText() : p.textPrimary(), p.textShadow());
        }

        // Left: Chicken list
        Rect listArea = treeListRect();
        g.fill(listArea.x(), listArea.y(), listArea.x() + listArea.w(), listArea.y() + listArea.h(), p.headerBg());
        g.renderOutline(listArea.x(), listArea.y(), listArea.w(), listArea.h(), p.panelBorder());

        List<ChickenEntry> list = genetics.chickensByTier(tierFilter);
        ChickenEntry hoveredEntry = null;
        g.enableScissor(listArea.x() + 1, listArea.y() + 1, listArea.x() + listArea.w() - 1, listArea.y() + listArea.h() - 1);
        for (int i = 0; i < list.size(); i++) {
            int ry = listArea.y() + 2 + i * TREE_ROW_H - treeScroll;
            if (ry + TREE_ROW_H < listArea.y() || ry > listArea.y() + listArea.h()) {
                continue;
            }
            ChickenEntry ce = list.get(i);
            Rect rowRect = new Rect(listArea.x() + 2, ry, listArea.w() - 4, TREE_ROW_H - 1);
            boolean sel = ce.typing() == selectedTyping;
            boolean hov = listArea.contains(mouseX, mouseY) && rowRect.contains(mouseX, mouseY);
            if (hov) {
                hoveredEntry = ce;
            }
            g.fill(rowRect.x(), rowRect.y(), rowRect.x() + rowRect.w(), rowRect.y() + rowRect.h(),
                    sel ? p.selectedBg() : (hov ? p.slotHoverBg() : p.slotBg()));
            if (sel || hov) {
                g.renderOutline(rowRect.x(), rowRect.y(), rowRect.w(), rowRect.h(), sel ? p.selectedBorder() : p.slotHoverBorder());
            }

            g.renderFakeItem(stackFactory.getStackForSlimefun(ce.itemKey(), 1), rowRect.x() + 2, rowRect.y() + 1);
            String badge = "T" + ce.tier();
            int badgeW = this.font.width(badge);
            g.drawString(this.font, badge, rowRect.x() + rowRect.w() - badgeW - 3, rowRect.y() + 5,
                    ce.tier() == 6 ? p.accentText() : p.textMuted(), p.textShadow());

            int maxNameW = Math.max(24, rowRect.w() - badgeW - 26);
            String shortName = ce.displayName().replace(" Chicken", "");
            g.drawString(this.font, this.font.plainSubstrByWidth(shortName, maxNameW),
                    rowRect.x() + 20, rowRect.y() + 5, sel ? p.accentText() : p.textPrimary(), p.textShadow());
        }
        g.disableScissor();

        // Right: Selected Chicken Inspector + Optimal Breeding Pairs
        Rect insp = treeInspectorRect();
        g.fill(insp.x(), insp.y(), insp.x() + insp.w(), insp.y() + insp.h(), p.headerBg());
        g.renderOutline(insp.x(), insp.y(), insp.w(), insp.h(), p.panelBorder());

        ChickenEntry sel = genetics.byTyping(selectedTyping);
        if (sel != null) {
            g.renderFakeItem(stackFactory.getStackForSlimefun(sel.itemKey(), 1), insp.x() + 4, insp.y() + 4);
            g.drawString(this.font, this.font.plainSubstrByWidth(sel.displayName(), insp.w() - 26),
                    insp.x() + 23, insp.y() + 5, p.accentText(), p.textShadow());
            g.drawString(this.font, this.font.plainSubstrByWidth("Produces: " + sel.productName(), insp.w() - 26),
                    insp.x() + 23, insp.y() + 15, p.textPrimary(), p.textShadow());

            // Color-coded DNA line
            int dnaX = insp.x() + 5;
            int dnaY = insp.y() + 26;
            g.drawString(this.font, "DNA: ", dnaX, dnaY, p.textMuted(), p.textShadow());
            int cx = dnaX + this.font.width("DNA: ");
            int[] states = GceGenetics.pureStatesForTyping(sel.typing());
            for (int gi = 0; gi < 6; gi++) {
                String tok = GceGenetics.formatGene(gi, states[gi]);
                int col = states[gi] == GceGenetics.STATE_REC ? p.accentText() : p.textMuted();
                g.drawString(this.font, tok, cx, dnaY, col, p.textShadow());
                cx += this.font.width(tok);
            }
            String tierInfo = " (T" + sel.tier() + ")";
            g.drawString(this.font, tierInfo, cx, dnaY, p.infoText(), p.textShadow());

            String spdStr = "Pure Speed: " + sel.pureSecT1() + "s (T1) / " + sel.pureSecT2() + "s / " + sel.pureSecT3() + "s";
            g.drawString(this.font, this.font.plainSubstrByWidth(spdStr, insp.w() - 10),
                    insp.x() + 5, insp.y() + 37, p.textMuted(), p.textShadow());

            // Action buttons: Recipes | Set P1 | Set P2
            drawBtn(g, p, treeRecipesBtnRect(), "Recipes", mouseX, mouseY, p.textPrimary());
            drawBtn(g, p, treeSetP1BtnRect(), "Set P1", mouseX, mouseY, p.infoText());
            drawBtn(g, p, treeSetP2BtnRect(), "Set P2", mouseX, mouseY, p.accentText());
        }

        // Optimal Breeding Pairs viewport
        Rect pairsArea = treePairsRect();
        g.fill(pairsArea.x(), pairsArea.y(), pairsArea.x() + pairsArea.w(), pairsArea.y() + pairsArea.h(), p.panelBg());
        g.renderOutline(pairsArea.x(), pairsArea.y(), pairsArea.w(), pairsArea.h(), p.panelBorder());

        BreedingPair hoveredPair = null;
        if (sel != null) {
            g.enableScissor(pairsArea.x() + 1, pairsArea.y() + 1, pairsArea.x() + pairsArea.w() - 1, pairsArea.y() + pairsArea.h() - 1);
            if (sel.tier() == 0) {
                drawWrappedBullets(g, pairsArea.x() + 5, pairsArea.y() + 6, pairsArea.w() - 10, List.of(
                        "Tier 0 (Wild): Capture any chicken in the world using a Chicken Net.",
                        "Pure BBCCDDFFSSWW gives Feather every 2s (1s in Boosted/Ultimate)."
                ), p);
            } else if (sel.tier() == 1) {
                int locus = 0;
                for (int gi = 0; gi < 6; gi++) {
                    if (((sel.typing() >> (5 - gi)) & 1) == 0) {
                        locus = gi;
                        break;
                    }
                }
                String het = GceGenetics.formatGene(locus, GceGenetics.STATE_HET);
                String rec = GceGenetics.formatGene(locus, GceGenetics.STATE_REC);
                drawWrappedBullets(g, pairsArea.x() + 5, pairsArea.y() + 6, pairsArea.w() - 10, List.of(
                        "Tier 1 Obtain: Catch wild chickens (30% chance to mutate " + het + ").",
                        "Sequence DNA, then breed two " + het + " carriers in Private Coop -> 25% pure " + rec + "."
                ), p);
            } else {
                List<BreedingPair> pairs = genetics.optimalPairsFor(sel.typing());
                g.drawString(this.font, "Optimal Parents (" + pairs.size() + " pairs) - Click to Cross:",
                        pairsArea.x() + 4, pairsArea.y() + 3 - pairsScroll, p.infoText(), p.textShadow());

                for (int i = 0; i < pairs.size(); i++) {
                    int py = pairsArea.y() + 14 + i * PAIR_ROW_H - pairsScroll;
                    if (py + PAIR_ROW_H < pairsArea.y() || py > pairsArea.y() + pairsArea.h()) {
                        continue;
                    }
                    BreedingPair bp = pairs.get(i);
                    Rect pr = new Rect(pairsArea.x() + 3, py, pairsArea.w() - 6, PAIR_ROW_H - 2);
                    boolean hov = pairsArea.contains(mouseX, mouseY) && pr.contains(mouseX, mouseY);
                    if (hov) {
                        hoveredPair = bp;
                    }
                    g.fill(pr.x(), pr.y(), pr.x() + pr.w(), pr.y() + pr.h(), hov ? p.slotHoverBg() : p.slotBg());
                    g.renderOutline(pr.x(), pr.y(), pr.w(), pr.h(), hov ? p.selectedBorder() : p.slotBorder());

                    g.renderFakeItem(stackFactory.getStackForSlimefun(bp.parent1().itemKey(), 1), pr.x() + 2, pr.y() + 4);
                    g.drawString(this.font, "+", pr.x() + 19, pr.y() + 8, p.textMuted(), p.textShadow());
                    g.renderFakeItem(stackFactory.getStackForSlimefun(bp.parent2().itemKey(), 1), pr.x() + 26, pr.y() + 4);

                    String p1Short = bp.parent1().displayName().replace(" Chicken", "");
                    String p2Short = bp.parent2().displayName().replace(" Chicken", "");
                    int textX = pr.x() + 45;
                    int maxW = Math.max(30, pr.x() + pr.w() - textX - 3);
                    g.drawString(this.font, this.font.plainSubstrByWidth(p1Short + " + " + p2Short, maxW),
                            textX, pr.y() + 3, p.accentText(), p.textShadow());
                    g.drawString(this.font, this.font.plainSubstrByWidth("F1: " + bp.f1Dna() + " | F2: 6.25%", maxW),
                            textX, pr.y() + 13, p.textMuted(), p.textShadow());
                }
            }
            g.disableScissor();
        }

        if (hoveredEntry != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredEntry.displayName()).withStyle(ChatFormatting.YELLOW),
                    Component.literal("DNA: " + hoveredEntry.pureDna() + " | Alleles: " + hoveredEntry.alleleFormula()).withStyle(ChatFormatting.GRAY),
                    Component.literal("Produces: " + hoveredEntry.productName()).withStyle(ChatFormatting.WHITE)
            ), mouseX, mouseY);
        } else if (hoveredPair != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredPair.parent1().displayName() + " + " + hoveredPair.parent2().displayName())
                            .withStyle(ChatFormatting.YELLOW),
                    Component.literal("Gen 1 F1 (100%): " + hoveredPair.f1Dna()).withStyle(ChatFormatting.AQUA),
                    Component.literal("Gen 2 (F1 x F1): 6.25% target | Backcross: 25%").withStyle(ChatFormatting.GREEN),
                    Component.literal("Click to load parents into Punnett Calculator").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        }
    }

    private void renderPunnettTab(GuiGraphics g, Palette p, int mouseX, int mouseY) {
        // Parent 1 & Parent 2 editors
        int hoveredGeneRow = -1;
        int hoveredGeneCol = -1;
        for (int row = 0; row < 2; row++) {
            Rect pr = parentBoxRect(row);
            int[] states = row == 0 ? p1States : p2States;
            g.fill(pr.x(), pr.y(), pr.x() + pr.w(), pr.y() + pr.h(), p.headerBg());
            g.renderOutline(pr.x(), pr.y(), pr.w(), pr.h(), p.panelBorder());

            int typing = GceGenetics.typingFromStates(states);
            ChickenEntry ce = genetics.byTyping(typing);
            String tag = row == 0 ? "P1:" : "P2:";
            g.drawString(this.font, tag, pr.x() + 5, pr.y() + 5, row == 0 ? p.infoText() : p.accentText(), p.textShadow());
            if (ce != null) {
                g.renderFakeItem(stackFactory.getStackForSlimefun(ce.itemKey(), 1), pr.x() + 22, pr.y() + 1);
                String lbl = ce.displayName() + " (" + GceGenetics.excitationSeconds(states, 1) + "s T1)";
                g.drawString(this.font, this.font.plainSubstrByWidth(lbl, pr.w() - 80),
                        pr.x() + 41, pr.y() + 5, p.textPrimary(), p.textShadow());
            }
            drawBtn(g, p, parentPureBtnRect(row), "Pure", mouseX, mouseY, p.textPrimary());

            for (int gi = 0; gi < 6; gi++) {
                Rect pill = genePillRect(row, gi);
                int st = states[gi];
                boolean hov = pill.contains(mouseX, mouseY);
                if (hov) {
                    hoveredGeneRow = row;
                    hoveredGeneCol = gi;
                }
                int fg = switch (st) {
                    case GceGenetics.STATE_REC -> p.accentText();
                    case GceGenetics.STATE_HET -> p.infoText();
                    default -> p.textMuted();
                };
                int bg = st == GceGenetics.STATE_REC ? p.selectedBg() : (st == GceGenetics.STATE_HET ? p.infoBg() : p.slotBg());
                g.fill(pill.x(), pill.y(), pill.x() + pill.w(), pill.y() + pill.h(), hov ? p.slotHoverBg() : bg);
                g.renderOutline(pill.x(), pill.y(), pill.w(), pill.h(), hov ? p.selectedBorder() : fg);
                ItemPanelsRenderer.drawCenteredLabel(g, this.font, GceGenetics.formatGene(gi, st),
                        pill.x() + pill.w() / 2, pill.y() + 3, fg, p.textShadow());
            }
        }

        // Controls strip
        drawBtn(g, p, swapBtnRect(), "Swap", mouseX, mouseY, p.textPrimary());
        drawBtn(g, p, f1BtnRect(), "Breed F1 x F1", mouseX, mouseY, p.okColor());
        drawBtn(g, p, resetCrossBtnRect(), "Reset", mouseX, mouseY, p.textPrimary());

        int[] nextF1 = GceGenetics.breedRepresentativeF1States(p1States, p2States);
        String f1Summary = "F1: " + GceGenetics.formatDna(nextF1);
        int sumX = resetCrossBtnRect().x() + resetCrossBtnRect().w() + 6;
        g.drawString(this.font, this.font.plainSubstrByWidth(f1Summary, Math.max(40, boxX + boxW - 8 - sumX)),
                sumX, swapBtnRect().y() + 4, p.infoText(), p.textShadow());

        // Offspring Results Table
        Rect resArea = punnettResultListRect();
        g.fill(resArea.x(), resArea.y(), resArea.x() + resArea.w(), resArea.y() + resArea.h(), p.headerBg());
        g.renderOutline(resArea.x(), resArea.y(), resArea.w(), resArea.h(), p.panelBorder());

        // Table header
        int hdrY = punnettTableHdrY();
        g.drawString(this.font, "Offspring (" + crossResults.size() + " types)", resArea.x() + 4, hdrY, p.accentText(), p.textShadow());
        int pureColX = resArea.x() + resArea.w() - 42;
        int totColX = pureColX - 46;
        g.drawString(this.font, "Total %", totColX, hdrY, p.textMuted(), p.textShadow());
        g.drawString(this.font, "Pure %", pureColX, hdrY, p.textMuted(), p.textShadow());

        OffspringChance hoveredOffspring = null;
        g.enableScissor(resArea.x() + 1, resArea.y() + 1, resArea.x() + resArea.w() - 1, resArea.y() + resArea.h() - 1);
        for (int i = 0; i < crossResults.size(); i++) {
            int ry = resArea.y() + 2 + i * OFFSPRING_ROW_H - punnettScroll;
            if (ry + OFFSPRING_ROW_H < resArea.y() || ry > resArea.y() + resArea.h()) {
                continue;
            }
            OffspringChance oc = crossResults.get(i);
            Rect row = new Rect(resArea.x() + 2, ry, resArea.w() - 4, OFFSPRING_ROW_H - 1);
            boolean hov = resArea.contains(mouseX, mouseY) && row.contains(mouseX, mouseY);
            if (hov) {
                hoveredOffspring = oc;
            }
            g.fill(row.x(), row.y(), row.x() + row.w(), row.y() + row.h(), hov ? p.slotHoverBg() : p.slotBg());
            if (hov) {
                g.renderOutline(row.x(), row.y(), row.w(), row.h(), p.slotHoverBorder());
            }

            ChickenEntry ce = oc.chicken();
            g.renderFakeItem(stackFactory.getStackForSlimefun(ce.itemKey(), 1), row.x() + 2, row.y() + 1);
            String nameStr = "T" + ce.tier() + " " + ce.displayName().replace(" Chicken", "");
            int maxNameW = Math.max(30, totColX - (row.x() + 22));
            g.drawString(this.font, this.font.plainSubstrByWidth(nameStr, maxNameW),
                    row.x() + 21, row.y() + 5, p.textPrimary(), p.textShadow());

            String totStr = GceGenetics.formatPercent(oc.totalChance());
            String pureStr = GceGenetics.formatPercent(oc.pureChance());
            g.drawString(this.font, totStr, totColX, row.y() + 5, p.okColor(), p.textShadow());
            g.drawString(this.font, pureStr, pureColX, row.y() + 5,
                    oc.pureChance() > 1e-12 ? p.accentText() : p.textMuted(), p.textShadow());
        }
        g.disableScissor();

        if (hoveredGeneRow >= 0) {
            int[] states = hoveredGeneRow == 0 ? p1States : p2States;
            int st = states[hoveredGeneCol];
            String stDesc = switch (st) {
                case GceGenetics.STATE_REC -> "Homozygous Recessive (active + 2s base)";
                case GceGenetics.STATE_HET -> "Heterozygous Carrier (dominant phenotype, passes 50% recessive)";
                default -> "Homozygous Dominant (-2s excitation penalty reduction)";
            };
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Locus '" + GceGenetics.ALLELES[hoveredGeneCol] + "' ("
                            + GceGenetics.ALLELE_NAMES[hoveredGeneCol] + "): "
                            + GceGenetics.formatGene(hoveredGeneCol, st)).withStyle(ChatFormatting.YELLOW),
                    Component.literal(stDesc).withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to cycle BB -> Bb -> bb").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        } else if (hoveredOffspring != null) {
            ChickenEntry ce = hoveredOffspring.chicken();
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(ce.displayName() + " (Tier " + ce.tier() + ")").withStyle(ChatFormatting.YELLOW),
                    Component.literal("Total Chance: " + GceGenetics.formatPercent(hoveredOffspring.totalChance())
                            + " | Pure (" + ce.pureDna() + "): " + GceGenetics.formatPercent(hoveredOffspring.pureChance()))
                            .withStyle(ChatFormatting.GREEN),
                    Component.literal("Produces: " + ce.productName()).withStyle(ChatFormatting.WHITE),
                    Component.literal("Left-Click: Recipes  |  Right-Click: Set as Parent 1").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        } else if (f1BtnRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Set both Parent 1 and Parent 2 to F1 (" + GceGenetics.formatDna(nextF1) + ") to simulate Gen 2!")
                            .withStyle(ChatFormatting.GREEN)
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
                    ChickenEntry ce = genetics.byKey(key);
                    if (ce != null) {
                        if (activeTab == WikiTab.PUNNETT) {
                            if (rightClick) {
                                p2States = GceGenetics.pureStatesForTyping(ce.typing());
                            } else {
                                p1States = GceGenetics.pureStatesForTyping(ce.typing());
                            }
                            recomputeCross();
                        } else {
                            selectedTyping = ce.typing();
                            activeTab = WikiTab.TREE;
                            pairsScroll = 0;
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
                for (int i = 0; i < GceGenetics.ALLELES.length; i++) {
                    int col = i % 2;
                    int row = i / 2;
                    Rect cr = new Rect(innerX + col * (cardW + 6), curY + row * ALLELE_CARD_H, cardW, ALLELE_CARD_H - 2);
                    if (cr.contains(mx, my)) {
                        selectedTyping = GceGenetics.ALLELE_TYPING[i];
                        tierFilter = -1;
                        activeTab = WikiTab.TREE;
                        pairsScroll = 0;
                        clampScrolls();
                        return true;
                    }
                }
            }
        } else if (activeTab == WikiTab.TREE) {
            for (int idx = 0; idx < 8; idx++) {
                if (tierFilterRect(idx).contains(mx, my)) {
                    tierFilter = idx == 0 ? -1 : idx - 1;
                    treeScroll = 0;
                    clampScrolls();
                    return true;
                }
            }
            Rect listArea = treeListRect();
            if (listArea.contains(mx, my)) {
                List<ChickenEntry> list = genetics.chickensByTier(tierFilter);
                for (int i = 0; i < list.size(); i++) {
                    int ry = listArea.y() + 2 + i * TREE_ROW_H - treeScroll;
                    if (my >= ry && my < ry + TREE_ROW_H) {
                        selectedTyping = list.get(i).typing();
                        pairsScroll = 0;
                        clampScrolls();
                        return true;
                    }
                }
            }
            ChickenEntry sel = genetics.byTyping(selectedTyping);
            if (sel != null) {
                if (treeRecipesBtnRect().contains(mx, my)) {
                    this.minecraft.setScreen(new RecipeViewerScreen(
                            this, index, stackFactory, new ViewRequest(sel.itemKey(), btn == 1)));
                    return true;
                }
                if (treeSetP1BtnRect().contains(mx, my)) {
                    p1States = GceGenetics.pureStatesForTyping(sel.typing());
                    recomputeCross();
                    activeTab = WikiTab.PUNNETT;
                    clampScrolls();
                    return true;
                }
                if (treeSetP2BtnRect().contains(mx, my)) {
                    p2States = GceGenetics.pureStatesForTyping(sel.typing());
                    recomputeCross();
                    activeTab = WikiTab.PUNNETT;
                    clampScrolls();
                    return true;
                }
                Rect pairsArea = treePairsRect();
                if (sel.tier() >= 2 && pairsArea.contains(mx, my)) {
                    List<BreedingPair> pairs = genetics.optimalPairsFor(sel.typing());
                    for (int i = 0; i < pairs.size(); i++) {
                        int py = pairsArea.y() + 14 + i * PAIR_ROW_H - pairsScroll;
                        if (my >= py && my < py + PAIR_ROW_H) {
                            BreedingPair bp = pairs.get(i);
                            p1States = GceGenetics.pureStatesForTyping(bp.parent1().typing());
                            p2States = GceGenetics.pureStatesForTyping(bp.parent2().typing());
                            recomputeCross();
                            activeTab = WikiTab.PUNNETT;
                            clampScrolls();
                            return true;
                        }
                    }
                }
            }
        } else if (activeTab == WikiTab.PUNNETT) {
            for (int row = 0; row < 2; row++) {
                int[] states = row == 0 ? p1States : p2States;
                if (parentPureBtnRect(row).contains(mx, my)) {
                    int typing = GceGenetics.typingFromStates(states);
                    int[] purified = GceGenetics.pureStatesForTyping(typing);
                    if (row == 0) {
                        p1States = purified;
                    } else {
                        p2States = purified;
                    }
                    recomputeCross();
                    return true;
                }
                for (int gi = 0; gi < 6; gi++) {
                    if (genePillRect(row, gi).contains(mx, my)) {
                        states[gi] = GceGenetics.cycleState(states[gi]);
                        recomputeCross();
                        return true;
                    }
                }
            }
            if (swapBtnRect().contains(mx, my)) {
                int[] tmp = Arrays.copyOf(p1States, p1States.length);
                p1States = Arrays.copyOf(p2States, p2States.length);
                p2States = tmp;
                recomputeCross();
                return true;
            }
            if (f1BtnRect().contains(mx, my)) {
                int[] f1 = GceGenetics.breedRepresentativeF1States(p1States, p2States);
                p1States = Arrays.copyOf(f1, f1.length);
                p2States = Arrays.copyOf(f1, f1.length);
                recomputeCross();
                return true;
            }
            if (resetCrossBtnRect().contains(mx, my)) {
                p1States = GceGenetics.pureStatesForTyping(31);
                p2States = GceGenetics.pureStatesForTyping(47);
                recomputeCross();
                return true;
            }
            Rect resArea = punnettResultListRect();
            if (resArea.contains(mx, my)) {
                for (int i = 0; i < crossResults.size(); i++) {
                    int ry = resArea.y() + 2 + i * OFFSPRING_ROW_H - punnettScroll;
                    if (my >= ry && my < ry + OFFSPRING_ROW_H) {
                        ChickenEntry ce = crossResults.get(i).chicken();
                        if (btn == 1) {
                            p1States = GceGenetics.pureStatesForTyping(ce.typing());
                            recomputeCross();
                        } else {
                            this.minecraft.setScreen(new RecipeViewerScreen(
                                    this, index, stackFactory, new ViewRequest(ce.itemKey(), false)));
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
                if (treePairsRect().contains(mx, my)) {
                    pairsScroll += delta;
                    clampScrolls();
                    return true;
                }
            }
            if (activeTab == WikiTab.PUNNETT && punnettResultListRect().contains(mx, my)) {
                punnettScroll += delta;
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

    private Rect backBtnRect() {
        return new Rect(boxX + 6, boxY + 6, 16, 14);
    }

    private Rect closeBtnRect() {
        return new Rect(boxX + boxW - 21, boxY + 6, 14, 14);
    }

    private Rect modeTabRect(int idx) {
        int innerW = boxW - 12;
        int gap = 4;
        int w = (innerW - gap * 2) / 3;
        return new Rect(boxX + 6 + idx * (w + gap), boxY + 26, w, 16);
    }

    private Rect bodyRect() {
        return new Rect(boxX + 6, boxY + 46, boxW - 12, Math.max(80, boxH - 60));
    }

    private Rect tierFilterRect(int idx) {
        Rect body = bodyRect();
        int gap = 2;
        int w = (body.w() - gap * 7) / 8;
        int x = body.x() + idx * (w + gap);
        int lastW = idx == 7 ? (body.x() + body.w() - x) : w;
        return new Rect(x, body.y(), lastW, 16);
    }

    private Rect treeListRect() {
        Rect body = bodyRect();
        int leftW = (body.w() * 47) / 100;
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

    private Rect treePairsRect() {
        Rect body = bodyRect();
        Rect insp = treeInspectorRect();
        int py = insp.y() + insp.h() + 3;
        return new Rect(insp.x(), py, insp.w(), Math.max(40, body.y() + body.h() - py));
    }

    private Rect parentBoxRect(int row) {
        Rect body = bodyRect();
        return new Rect(body.x(), body.y() + row * 36, body.w(), 34);
    }

    private Rect parentPureBtnRect(int row) {
        Rect pr = parentBoxRect(row);
        return new Rect(pr.x() + pr.w() - 36, pr.y() + 2, 32, 13);
    }

    private Rect genePillRect(int row, int geneIdx) {
        Rect pr = parentBoxRect(row);
        int innerW = pr.w() - 8;
        int gap = 3;
        int w = (innerW - gap * 5) / 6;
        int x = pr.x() + 4 + geneIdx * (w + gap);
        int finalW = geneIdx == 5 ? (pr.x() + pr.w() - 4 - x) : w;
        return new Rect(x, pr.y() + 18, finalW, 13);
    }

    private Rect swapBtnRect() {
        Rect body = bodyRect();
        return new Rect(body.x(), body.y() + 72, 38, 15);
    }

    private Rect f1BtnRect() {
        Rect s = swapBtnRect();
        return new Rect(s.x() + s.w() + 4, s.y(), 76, 15);
    }

    private Rect resetCrossBtnRect() {
        Rect f = f1BtnRect();
        return new Rect(f.x() + f.w() + 4, f.y(), 38, 15);
    }

    private int punnettTableHdrY() {
        return bodyRect().y() + 90;
    }

    private Rect punnettResultListRect() {
        Rect body = bodyRect();
        int ry = body.y() + 101;
        return new Rect(body.x(), ry, body.w(), Math.max(40, body.y() + body.h() - ry));
    }
}
