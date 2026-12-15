package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.CraftPlanner.PlanResult;
import id.arunika.sfrecipes.data.CraftPlanner.RawMaterial;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.PlannerState.OrderedStep;
import id.arunika.sfrecipes.data.ProgressionTree;
import id.arunika.sfrecipes.data.ProgressionTree.ResolvedTier;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.data.SlimefunData.RecipeTypeDef;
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
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Interactive Crafting Planner & Multi-Target Batch Breakdown screen.
 * Supports planning 1 or multiple targets simultaneously (aggregating shared sub-components & raw materials),
 * live inventory subtraction, step completion checkboxes, progression milestones, and 3x3 recipe drill-down.
 */
public final class CraftPlannerScreen extends Screen {
    private static final int RAW_ROW_H = 20;
    private static final int STEP_ROW_H = 22;
    private static final int PROG_TIER_HDR_H = 20;
    private static final int PROG_ITEM_ROW_H = 20;
    private static final int PROG_COLS = 2;

    private final Screen returnScreen;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;

    private ItemPanelsRenderer panels;
    private String qtyInputBuf = "";
    private PlanResult plan;
    private List<OrderedStep> orderedSteps = List.of();
    private int doneStepCount = 0;

    private boolean addMode = true;
    private String selectedTargetKey = null;
    private int targetScroll = 0;

    private boolean progressionMode = false;
    private List<ResolvedTier> progTiers = List.of();

    private int boxX;
    private int boxY;
    private int boxW;
    private int boxH;
    private int rawScroll = 0;
    private int stepScroll = 0;
    private int progScroll = 0;

    public CraftPlannerScreen(
            Screen returnScreen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            String requestedKey,
            int requestedQty
    ) {
        this(returnScreen, index, stackFactory, requestedKey, requestedQty, false);
    }

    public CraftPlannerScreen(
            Screen returnScreen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            String requestedKey,
            int requestedQty,
            boolean addToExisting
    ) {
        super(Component.literal("Slimefun Crafting Planner"));
        this.returnScreen = returnScreen;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;

        if (requestedKey != null && !requestedKey.isBlank()) {
            if (addToExisting && PlannerState.hasActivePlan(config)) {
                PlannerState.addTarget(config, requestedKey, requestedQty, true);
            } else {
                PlannerState.setTarget(config, requestedKey, requestedQty, true);
            }
            this.selectedTargetKey = requestedKey;
        } else if (!PlannerState.hasActivePlan(config)) {
            if (!config.bookmarks.isEmpty()) {
                PlannerState.setTarget(config, config.bookmarks.get(0), 1, true);
            } else {
                PlannerState.setTarget(config, "REINFORCED_ALLOY_INGOT", 16, true);
            }
        }
        ensureSelectedTargetValid();
    }

    @Override
    protected void init() {
        this.panels = new ItemPanelsRenderer(this.minecraft, index, stackFactory, this.font);
        this.addWidget(this.panels.getSearchBox());
        this.boxW = Math.min(390, Math.max(290, this.width - 24));
        this.boxH = Math.min(272, Math.max(204, this.height - 24));
        this.boxX = (this.width - this.boxW) / 2;
        this.boxY = (this.height - this.boxH) / 2;
        recomputePlan();
    }

    private void ensureSelectedTargetValid() {
        Map<String, Integer> targets = PlannerState.getTargets(config);
        if (targets.isEmpty()) {
            selectedTargetKey = null;
        } else if (selectedTargetKey == null || !targets.containsKey(selectedTargetKey)) {
            selectedTargetKey = targets.keySet().iterator().next();
        }
    }

    public void addTarget(String key, int qty) {
        if (key == null || key.isBlank()) {
            return;
        }
        PlannerState.addTarget(config, key, qty, true);
        this.selectedTargetKey = key;
        this.qtyInputBuf = "";
        this.rawScroll = 0;
        this.stepScroll = 0;
        recomputePlan();
    }

    public void setTarget(String key, int qty) {
        if (key == null || key.isBlank()) {
            return;
        }
        this.selectedTargetKey = key;
        PlannerState.setTarget(config, key, qty, true);
        this.qtyInputBuf = "";
        this.rawScroll = 0;
        this.stepScroll = 0;
        this.targetScroll = 0;
        recomputePlan();
    }

    private void setQty(int newQty) {
        ensureSelectedTargetValid();
        if (selectedTargetKey == null) {
            return;
        }
        PlannerState.setTargetQty(config, selectedTargetKey, newQty, true);
        recomputePlan();
    }

    private void recomputePlan() {
        ensureSelectedTargetValid();
        this.progTiers = ProgressionTree.resolveTiers(index, PlannerState.automatedSet(config));
        if (!PlannerState.hasActivePlan(config)) {
            this.plan = null;
            this.orderedSteps = List.of();
            this.doneStepCount = 0;
            clampScrolls();
            return;
        }
        this.plan = PlannerState.computeNow(this.minecraft, index, stackFactory, config);
        if (this.plan != null) {
            this.orderedSteps = PlannerState.orderStepsForDisplay(this.plan.steps());
            int done = 0;
            for (OrderedStep ord : this.orderedSteps) {
                if (ord.done()) {
                    done++;
                }
            }
            this.doneStepCount = done;
        } else {
            this.orderedSteps = List.of();
            this.doneStepCount = 0;
        }
        clampScrolls();
    }

    private int progContentHeight() {
        int h = 0;
        for (ResolvedTier tier : progTiers) {
            int rows = (tier.itemKeys().size() + PROG_COLS - 1) / PROG_COLS;
            h += PROG_TIER_HDR_H + rows * PROG_ITEM_ROW_H + 4;
        }
        return h;
    }

    private void clampScrolls() {
        if (plan != null) {
            int listH = rawListRect().h();
            int maxRaw = Math.max(0, plan.rawMaterials().size() * RAW_ROW_H - listH);
            int maxStep = Math.max(0, orderedSteps.size() * STEP_ROW_H - listH);
            rawScroll = Math.max(0, Math.min(rawScroll, maxRaw));
            stepScroll = Math.max(0, Math.min(stepScroll, maxStep));
        }
        Rect strip = targetStripRect();
        int maxTargetScroll = Math.max(0, computeTargetStripTotalWidth() - (strip.w() - 4));
        targetScroll = Math.max(0, Math.min(targetScroll, maxTargetScroll));
        int pListH = progListRect().h();
        int maxProg = Math.max(0, progContentHeight() - pListH);
        progScroll = Math.max(0, Math.min(progScroll, maxProg));
    }

    private int chipWidthFor(String key, int qty) {
        int qtyW = this.font.width("x" + qty);
        return Math.max(46, 20 + qtyW + 14);
    }

    private int computeTargetStripTotalWidth() {
        Map<String, Integer> targets = PlannerState.getTargets(config);
        int total = 0;
        boolean first = true;
        for (Map.Entry<String, Integer> e : targets.entrySet()) {
            if (!first) {
                total += 3;
            }
            first = false;
            total += chipWidthFor(e.getKey(), e.getValue());
        }
        return total;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float tickDelta) {
        super.render(g, mouseX, mouseY, tickDelta);
        Palette p = panels.resolvePalette();

        g.fill(0, 0, this.width, this.height, config.transparentOverlay ? 0x55000000 : 0x88000000);
        panels.render(g, this.font, this.width, this.height, boxX, boxX + boxW, mouseX, mouseY, tickDelta);

        Rect mainBox = new Rect(boxX, boxY, boxW, boxH);
        Rect hdr = new Rect(boxX + 4, boxY + 4, boxW - 8, 22);
        ItemPanelsRenderer.drawPanelBox(g, p, mainBox, hdr);

        // Header: Back, Target Icon + Name, Prog Toggle, HUD Toggle, Inv Toggle, Reset Checkmarks, Close
        Rect backBtn = backBtnRect();
        Rect closeBtn = closeBtnRect();
        Rect resetBtn = resetBtnRect();
        Rect invBtn = invBtnRect();
        Rect hudBtn = hudBtnRect();
        Rect progBtn = progBtnRect();
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, backBtn, "<-", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, closeBtn, "x", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, resetBtn, "0", mouseX, mouseY);
        drawColoredButton(g, p, invBtn,
                Component.translatable(config.plannerSubtractInventory ? "sfrecipes.planner.inv_on" : "sfrecipes.planner.inv_off").getString(),
                config.plannerSubtractInventory ? p.okColor() : p.textMuted(), mouseX, mouseY);
        drawColoredButton(g, p, hudBtn,
                Component.translatable(config.plannerHudVisible ? "sfrecipes.planner.hud_on" : "sfrecipes.planner.hud_off").getString(),
                config.plannerHudVisible ? p.okColor() : p.textMuted(), mouseX, mouseY);

        int autoTotal = config.automatedItems != null ? config.automatedItems.size() : 0;
        String progLabel = progressionMode
                ? Component.translatable("sfrecipes.planner.prog_back").getString()
                : (autoTotal > 0 ? Component.translatable("sfrecipes.planner.prog_btn").getString() + ":" + autoTotal
                        : Component.translatable("sfrecipes.planner.prog_btn").getString());
        drawColoredButton(g, p, progBtn, progLabel,
                (progressionMode || autoTotal > 0) ? p.infoText() : p.textPrimary(), mouseX, mouseY);

        boolean hasPlan = plan != null && PlannerState.hasActivePlan(config);
        Map<String, Integer> targets = PlannerState.getTargets(config);
        ensureSelectedTargetValid();
        String activeKey = selectedTargetKey;
        int activeQty = activeKey != null ? targets.getOrDefault(activeKey, 1) : 0;

        int titleStart = backBtn.x() + backBtn.w() + 4;
        if (!progressionMode && activeKey != null) {
            ItemStack targetIcon = iconForKey(activeKey);
            g.renderFakeItem(targetIcon, titleStart, boxY + 6);
            titleStart += 20;
        }

        int titleMaxW = Math.max(36, progBtn.x() - titleStart - 4);
        String rawTitle;
        if (progressionMode) {
            rawTitle = Component.translatable("sfrecipes.planner.prog_title").getString();
        } else if (targets.size() > 1) {
            rawTitle = Component.translatable("sfrecipes.planner.multi_title", targets.size()).getString();
        } else if (activeKey != null) {
            rawTitle = Component.translatable("sfrecipes.planner.title", index.getDisplayName(activeKey)).getString();
        } else {
            rawTitle = "Slimefun Crafting Planner";
        }
        g.drawString(this.font, this.font.plainSubstrByWidth(rawTitle, titleMaxW), titleStart, boxY + 10, p.textPrimary(), p.textShadow());

        if (progressionMode) {
            renderProgressionView(g, p, hudBtn, invBtn, resetBtn, progBtn, mouseX, mouseY);
            return;
        }

        // Row 2: Add-Mode toggle (+Add / 1-Item) + Scrollable Multi-Target Queue Strip
        Rect addBtn = addModeBtnRect();
        String addLbl = Component.translatable(addMode ? "sfrecipes.planner.add_mode_on" : "sfrecipes.planner.add_mode_off").getString();
        drawColoredButton(g, p, addBtn, addLbl, addMode ? p.okColor() : p.textMuted(), mouseX, mouseY);

        Rect strip = targetStripRect();
        g.fill(strip.x(), strip.y(), strip.x() + strip.w(), strip.y() + strip.h(), p.headerBg());
        g.renderOutline(strip.x(), strip.y(), strip.w(), strip.h(), p.slotBorder());

        String hoveredChipKey = null;
        int hoveredChipQty = 0;
        boolean hoveredChipRemove = false;
        if (targets.isEmpty()) {
            String emptyHint = Component.translatable("sfrecipes.planner.queue_empty_hint").getString();
            g.drawString(this.font, this.font.plainSubstrByWidth(emptyHint, strip.w() - 8),
                    strip.x() + 4, strip.y() + 5, p.textMuted(), p.textShadow());
        } else {
            g.enableScissor(strip.x() + 1, strip.y() + 1, strip.x() + strip.w() - 1, strip.y() + strip.h() - 1);
            int cx = strip.x() + 2 - targetScroll;
            for (Map.Entry<String, Integer> e : targets.entrySet()) {
                String tKey = e.getKey();
                int tQty = e.getValue();
                int cw = chipWidthFor(tKey, tQty);
                if (cx + cw >= strip.x() && cx <= strip.x() + strip.w()) {
                    Rect chip = new Rect(cx, strip.y() + 1, cw, strip.h() - 2);
                    boolean sel = tKey.equals(activeKey);
                    boolean hov = strip.contains(mouseX, mouseY) && chip.contains(mouseX, mouseY);
                    if (hov) {
                        hoveredChipKey = tKey;
                        hoveredChipQty = tQty;
                    }
                    int chipBg = sel ? p.selectedBg() : (hov ? p.slotHoverBg() : p.slotBg());
                    g.fill(chip.x(), chip.y(), chip.x() + chip.w(), chip.y() + chip.h(), chipBg);
                    g.renderOutline(chip.x(), chip.y(), chip.w(), chip.h(), sel ? p.selectedBorder() : (hov ? p.slotHoverBorder() : p.panelBorder()));

                    g.renderFakeItem(iconForKey(tKey), chip.x() + 1, chip.y());
                    g.drawString(this.font, "x" + tQty, chip.x() + 19, chip.y() + 4, sel ? p.accentText() : p.textPrimary(), p.textShadow());

                    Rect rmRect = new Rect(chip.x() + chip.w() - 12, chip.y() + 2, 10, 12);
                    boolean rmHov = strip.contains(mouseX, mouseY) && rmRect.contains(mouseX, mouseY);
                    if (rmHov) {
                        hoveredChipRemove = true;
                    }
                    ItemPanelsRenderer.drawCenteredLabel(g, this.font, "x", rmRect.x() + 5, rmRect.y() + 2,
                            rmHov ? p.dangerText() : p.textMuted(), p.textShadow());
                }
                cx += cw + 3;
            }
            g.disableScissor();
        }

        // Row 3: Quantity bar for selectedTargetKey
        int qtyBarY = boxY + 48;
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(0), "-16", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(1), "-1", mouseX, mouseY);
        Rect qtyDisp = qtyDisplayRect();
        g.fill(qtyDisp.x(), qtyDisp.y(), qtyDisp.x() + qtyDisp.w(), qtyDisp.y() + qtyDisp.h(), p.searchBg());
        g.renderOutline(qtyDisp.x(), qtyDisp.y(), qtyDisp.w(), qtyDisp.h(), p.panelBorder());
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, hasPlan ? ("x" + activeQty) : "-",
                qtyDisp.x() + qtyDisp.w() / 2, qtyDisp.y() + 3,
                hasPlan ? p.accentText() : p.textPrimary(), p.textShadow());
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(2), "+1", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(3), "+16", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(4), "+64", mouseX, mouseY);

        Rect hudModeBtn = hudModeBtnRect();
        Rect clearBtn = clearBtnRect();
        PlannerHudMode curMode = config.plannerHudMode != null ? config.plannerHudMode : PlannerHudMode.BOTH;
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, hudModeBtn, curMode.shortLabel(), mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, clearBtn, Component.translatable("sfrecipes.planner.clear").getString(), mouseX, mouseY);

        Rect summaryRect = null;
        if (hasPlan && activeKey != null) {
            int summaryX = qtyBtnRect(4).x() + qtyBtnRect(4).w() + 6;
            int summaryMaxW = hudModeBtn.x() - summaryX - 4;
            if (summaryMaxW >= 42) {
                summaryRect = new Rect(summaryX, qtyBarY, summaryMaxW, 14);
                String selName = index.getDisplayName(activeKey);
                String stackSummary = targets.size() > 1
                        ? selName + ": " + CraftPlanner.formatStacks(activeQty)
                        : "Target: " + CraftPlanner.formatStacks(activeQty);
                g.drawString(this.font, this.font.plainSubstrByWidth(stackSummary, summaryMaxW),
                        summaryX, qtyBarY + 3, p.textMuted(), p.textShadow());
            }
        }

        // Column headers + Tracked Chest & Auto/Manual Checklist toggles
        Rect rawArea = rawListRect();
        Rect stepArea = stepListRect();
        Rect chestBtn = chestBtnRect();
        Rect autoCheckBtn = autoCheckBtnRect();

        boolean hasChest = TrackedChestState.hasTrackedChest(config);
        String chestLabel = !hasChest
                ? "Chest"
                : (config.plannerUseTrackedChest
                        ? "Chest:" + TrackedChestState.distinctTypeCount(config)
                        : "Chest:-");
        int chestCol = (hasChest && config.plannerUseTrackedChest) ? p.infoText() : p.textMuted();
        drawColoredButton(g, p, chestBtn, chestLabel, chestCol, mouseX, mouseY);

        String autoCheckLabel = config.plannerAutoChecklist ? "Auto" : "Manual";
        int autoCheckCol = config.plannerAutoChecklist ? p.okColor() : p.accentText();
        drawColoredButton(g, p, autoCheckBtn, autoCheckLabel, autoCheckCol, mouseX, mouseY);

        int rawCount = hasPlan ? plan.rawMaterials().size() : 0;
        int stepCount = hasPlan ? plan.steps().size() : 0;
        String rawHdrText = Component.translatable("sfrecipes.planner.raw", rawCount).getString();
        g.drawString(this.font, this.font.plainSubstrByWidth(rawHdrText, Math.max(24, chestBtn.x() - rawArea.x() - 4)),
                rawArea.x(), rawArea.y() - 11, p.textPrimary(), p.textShadow());
        Component stepHeader = doneStepCount > 0
                ? Component.translatable("sfrecipes.planner.steps_progress", doneStepCount, stepCount)
                : Component.translatable("sfrecipes.planner.steps", stepCount);
        g.drawString(this.font, this.font.plainSubstrByWidth(stepHeader.getString(), Math.max(24, autoCheckBtn.x() - stepArea.x() - 4)),
                stepArea.x(), stepArea.y() - 11, p.textPrimary(), p.textShadow());

        // Draw column containers
        g.fill(rawArea.x(), rawArea.y(), rawArea.x() + rawArea.w(), rawArea.y() + rawArea.h(), p.headerBg());
        g.renderOutline(rawArea.x(), rawArea.y(), rawArea.w(), rawArea.h(), p.slotBorder());
        g.fill(stepArea.x(), stepArea.y(), stepArea.x() + stepArea.w(), stepArea.y() + stepArea.h(), p.headerBg());
        g.renderOutline(stepArea.x(), stepArea.y(), stepArea.w(), stepArea.h(), p.slotBorder());

        if (!hasPlan) {
            g.drawWordWrap(this.font, Component.translatable("sfrecipes.planner.empty_plan"),
                    stepArea.x() + 8, stepArea.y() + 12, stepArea.w() - 16, p.textMuted());
            g.drawString(this.font, Component.translatable("sfrecipes.planner.step_hint"),
                    boxX + 7, boxY + boxH - 14, p.hintColor(), p.textShadow());
            renderHeaderTooltips(g, progBtn, hudBtn, hudModeBtn, clearBtn, invBtn, resetBtn, chestBtn, autoCheckBtn, mouseX, mouseY);
            return;
        }

        // Left Column: Raw Materials (with [A] pill when automated leaf)
        RawMaterial hoveredRaw = null;
        boolean hoveredRawAutoBtn = false;
        g.enableScissor(rawArea.x() + 1, rawArea.y() + 1, rawArea.x() + rawArea.w() - 1, rawArea.y() + rawArea.h() - 1);
        for (int i = 0; i < plan.rawMaterials().size(); i++) {
            RawMaterial rm = plan.rawMaterials().get(i);
            int ry = rawArea.y() + 2 + i * RAW_ROW_H - rawScroll;
            if (ry + RAW_ROW_H < rawArea.y() || ry > rawArea.y() + rawArea.h()) {
                continue;
            }
            Rect rowRect = new Rect(rawArea.x() + 2, ry, rawArea.w() - 4, RAW_ROW_H - 1);
            boolean hov = rawArea.contains(mouseX, mouseY) && rowRect.contains(mouseX, mouseY);
            if (hov) {
                hoveredRaw = rm;
                g.fill(rowRect.x(), rowRect.y(), rowRect.x() + rowRect.w(), rowRect.y() + rowRect.h(), p.slotHoverBg());
            }
            if (rm.automated()) {
                g.fill(rowRect.x(), rowRect.y() + 1, rowRect.x() + 2, rowRect.y() + rowRect.h() - 1, p.infoText());
            }

            ItemStack st = rm.key().startsWith("minecraft:") || rm.key().startsWith("tag:")
                    ? stackFactory.getStackForVanilla(rm.key().startsWith("tag:") ? PlannerState.defaultTagIcon(rm.key()) : rm.key(), 1)
                    : stackFactory.getStackForSlimefun(rm.key(), 1);
            g.renderFakeItem(st, rowRect.x() + 2, rowRect.y() + 1);

            String countStr = rm.remaining() == 0
                    ? "OK"
                    : PlannerState.compactQty(rm.remaining());
            int countCol = rm.remaining() == 0 ? p.okColor() : p.textPrimary();
            int countW = this.font.width(countStr);

            int textRight = rowRect.x() + rowRect.w() - countW - 3;
            if (rm.automated()) {
                Rect autoPill = new Rect(rowRect.x() + rowRect.w() - countW - 16, rowRect.y() + 4, 11, 11);
                boolean pillHov = rawArea.contains(mouseX, mouseY) && autoPill.contains(mouseX, mouseY);
                if (pillHov) {
                    hoveredRawAutoBtn = true;
                }
                g.fill(autoPill.x(), autoPill.y(), autoPill.x() + autoPill.w(), autoPill.y() + autoPill.h(),
                        pillHov ? p.infoBgHover() : p.infoBg());
                g.renderOutline(autoPill.x(), autoPill.y(), autoPill.w(), autoPill.h(), p.infoText());
                ItemPanelsRenderer.drawCenteredLabel(g, this.font, "A", autoPill.x() + 6, autoPill.y() + 2, p.infoText(), p.textShadow());
                textRight = autoPill.x() - 3;
            }

            int nameMaxW = Math.max(18, textRight - (rowRect.x() + 20));
            String nm = this.font.plainSubstrByWidth(rm.displayName(), nameMaxW);
            int nameCol = rm.remaining() == 0 ? p.okColor() : (rm.automated() ? p.infoText() : p.textPrimary());
            g.drawString(this.font, nm, rowRect.x() + 20, rowRect.y() + 5, nameCol, p.textShadow());
            g.drawString(this.font, countStr, rowRect.x() + rowRect.w() - countW - 3, rowRect.y() + 5, countCol, p.textShadow());
        }
        g.disableScissor();

        // Right Column: Bottom-Up Batched Crafting Steps (incomplete first, DONE steps grouped at bottom)
        CraftStep hoveredStep = null;
        boolean hoveredAutoBtn = false;
        if (orderedSteps.isEmpty()) {
            g.drawWordWrap(this.font, Component.translatable("sfrecipes.planner.empty"),
                    stepArea.x() + 6, stepArea.y() + 8, stepArea.w() - 12, p.textMuted());
        } else {
            g.enableScissor(stepArea.x() + 1, stepArea.y() + 1, stepArea.x() + stepArea.w() - 1, stepArea.y() + stepArea.h() - 1);
            for (int i = 0; i < orderedSteps.size(); i++) {
                OrderedStep ord = orderedSteps.get(i);
                CraftStep step = ord.step();
                boolean isDone = ord.done();
                int sy = stepArea.y() + 2 + i * STEP_ROW_H - stepScroll;
                if (sy + STEP_ROW_H < stepArea.y() || sy > stepArea.y() + stepArea.h()) {
                    continue;
                }
                if (i > 0 && isDone && !orderedSteps.get(i - 1).done()) {
                    g.fill(stepArea.x() + 4, sy - 1, stepArea.x() + stepArea.w() - 4, sy, p.slotBorder());
                }
                Rect rowRect = new Rect(stepArea.x() + 2, sy, stepArea.w() - 4, STEP_ROW_H - 1);
                boolean hov = stepArea.contains(mouseX, mouseY) && rowRect.contains(mouseX, mouseY);
                if (hov) {
                    hoveredStep = step;
                    g.fill(rowRect.x(), rowRect.y(), rowRect.x() + rowRect.w(), rowRect.y() + rowRect.h(), p.slotHoverBg());
                }

                // Checkbox [v] / [ ] (green = manual checkmark, aqua/info = auto-satisfied from stock)
                Rect cb = new Rect(rowRect.x() + 2, rowRect.y() + 4, 12, 12);
                int cbBg = step.completed() ? p.okColor() : (isDone ? p.infoText() : p.slotBg());
                g.fill(cb.x(), cb.y(), cb.x() + cb.w(), cb.y() + cb.h(), cbBg);
                g.renderOutline(cb.x(), cb.y(), cb.w(), cb.h(), p.panelBorder());
                if (step.completed() || isDone) {
                    ItemPanelsRenderer.drawCenteredLabel(g, this.font, "v", cb.x() + 6, cb.y() + 2, p.onAccentText(), false);
                }

                // Quick Auto-Produced toggle [A]
                Rect autoBtn = new Rect(rowRect.x() + 16, rowRect.y() + 4, 12, 12);
                boolean autoHov = stepArea.contains(mouseX, mouseY) && autoBtn.contains(mouseX, mouseY);
                if (autoHov) {
                    hoveredAutoBtn = true;
                }
                g.fill(autoBtn.x(), autoBtn.y(), autoBtn.x() + autoBtn.w(), autoBtn.y() + autoBtn.h(),
                        autoHov ? p.infoBgHover() : p.slotBg());
                g.renderOutline(autoBtn.x(), autoBtn.y(), autoBtn.w(), autoBtn.h(), autoHov ? p.infoText() : p.panelBorder());
                ItemPanelsRenderer.drawCenteredLabel(g, this.font, "A", autoBtn.x() + 6, autoBtn.y() + 2,
                        autoHov ? p.infoText() : p.textMuted(), p.textShadow());

                // Item icon
                ItemStack itemSt = iconForKey(step.itemKey());
                g.renderFakeItem(itemSt, rowRect.x() + 30, rowRect.y() + 2);

                String compactBadge = CraftPlanner.formatStepBadge(step, isDone, false);
                String fullBadge = CraftPlanner.formatStepBadge(step, isDone, true);
                String rightBadge = (!isDone && rowRect.w() - 57 - this.font.width(fullBadge) >= 64)
                        ? fullBadge
                        : compactBadge;
                int rightCol = isDone ? p.okColor() : p.warnColor();

                int badgeW = this.font.width(rightBadge);
                int nameX = rowRect.x() + 49;
                int maxNameW = Math.max(20, rowRect.x() + rowRect.w() - badgeW - nameX - 5);
                String stepTitle = ord.originalNumber() + ". " + step.displayName();
                g.drawString(this.font, this.font.plainSubstrByWidth(stepTitle, maxNameW), nameX, rowRect.y() + 6,
                        isDone ? p.textMuted() : p.textPrimary(), p.textShadow());
                g.drawString(this.font, rightBadge, rowRect.x() + rowRect.w() - badgeW - 3, rowRect.y() + 6, rightCol, p.textShadow());
            }
            g.disableScissor();
        }

        // Footer hint or live step breakdown preview
        int footerY = boxY + boxH - 14;
        if (hoveredStep != null) {
            StringBuilder sb = new StringBuilder();
            RecipeTypeDef rt = index.getRecipeType(hoveredStep.recipeType());
            sb.append(rt != null ? rt.name() : hoveredStep.recipeType()).append(": ");
            boolean first = true;
            for (var e : hoveredStep.stepIngredients().entrySet()) {
                if (!first) {
                    sb.append(" + ");
                }
                first = false;
                sb.append(e.getValue()).append("x ").append(index.getDisplayName(e.getKey()));
            }
            g.drawString(this.font, this.font.plainSubstrByWidth(sb.toString(), boxW - 14), boxX + 7, footerY, p.textPrimary(), p.textShadow());
        } else {
            g.drawString(this.font, this.font.plainSubstrByWidth(Component.translatable("sfrecipes.planner.step_hint").getString(), boxW - 14),
                    boxX + 7, footerY, p.hintColor(), p.textShadow());
        }

        // Tooltips
        if (hoveredChipKey != null) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal(index.getDisplayName(hoveredChipKey) + " x" + CraftPlanner.formatStacks(hoveredChipQty))
                    .withStyle(ChatFormatting.YELLOW));
            if (hoveredChipRemove) {
                lines.add(Component.literal("Click [x] to remove from Multi Plan").withStyle(ChatFormatting.RED));
            } else {
                lines.add(Component.literal("Left-Click: Edit qty  |  Right-Click: Remove").withStyle(ChatFormatting.BLUE));
            }
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else if (addBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.translatable("sfrecipes.planner.add_mode_tip")), mouseX, mouseY);
        } else if (hoveredRawAutoBtn && hoveredRaw != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredRaw.displayName()).withStyle(ChatFormatting.AQUA),
                    Component.literal("Auto-Produced: Click [A] to re-expand crafting recipe").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (hoveredRaw != null) {
            renderRawTooltip(g, hoveredRaw, mouseX, mouseY);
        } else if (hoveredAutoBtn && hoveredStep != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredStep.displayName()).withStyle(ChatFormatting.AQUA),
                    Component.translatable("sfrecipes.planner.auto_btn_tip").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (hoveredStep != null) {
            renderStepTooltip(g, hoveredStep, mouseX, mouseY);
        } else if (hasPlan && activeKey != null && (qtyDisp.contains(mouseX, mouseY)
                || (summaryRect != null && summaryRect.contains(mouseX, mouseY)))) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(index.getDisplayName(activeKey)).withStyle(ChatFormatting.YELLOW),
                    Component.literal("Target Qty: " + CraftPlanner.formatStacks(activeQty)).withStyle(ChatFormatting.WHITE),
                    Component.literal("Type digits or use -16/-1/+1/+16/+64").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else {
            renderHeaderTooltips(g, progBtn, hudBtn, hudModeBtn, clearBtn, invBtn, resetBtn, chestBtn, autoCheckBtn, mouseX, mouseY);
        }
    }

    private void renderProgressionView(
            GuiGraphics g,
            Palette p,
            Rect hudBtn,
            Rect invBtn,
            Rect resetBtn,
            Rect progBtn,
            int mouseX,
            int mouseY
    ) {
        int milestones = ProgressionTree.curatedMilestoneCount(progTiers);
        int autoMilestones = ProgressionTree.curatedAutomatedCount(progTiers);
        int customAuto = ProgressionTree.customAutomatedCount(progTiers);
        String summary = customAuto > 0
                ? String.format("Automated: %d/%d milestones (+%d custom)", autoMilestones, milestones, customAuto)
                : String.format("Automated: %d/%d milestones", autoMilestones, milestones);
        int subY = boxY + 28;
        Rect clearAllBtn = progClearBtnRect();
        g.drawString(this.font, this.font.plainSubstrByWidth(summary, clearAllBtn.x() - (boxX + 8) - 6),
                boxX + 8, subY + 3, p.infoText(), p.textShadow());
        drawColoredButton(g, p, clearAllBtn, "Clear",
                (autoMilestones + customAuto) > 0 ? p.warnColor() : p.textMuted(), mouseX, mouseY);

        Rect area = progListRect();
        g.fill(area.x(), area.y(), area.x() + area.w(), area.y() + area.h(), p.headerBg());
        g.renderOutline(area.x(), area.y(), area.w(), area.h(), p.slotBorder());

        Set<String> autoSet = PlannerState.automatedSet(config);
        String hoveredKey = null;
        int hoveredTierAction = -1; // 1 = All, 0 = Off
        ResolvedTier hoveredTier = null;

        int innerX = area.x() + 3;
        int innerW = area.w() - 6;
        int cellW = Math.max(60, (innerW - 4) / PROG_COLS);

        g.enableScissor(area.x() + 1, area.y() + 1, area.x() + area.w() - 1, area.y() + area.h() - 1);
        int curY = area.y() + 3 - progScroll;
        for (ResolvedTier tier : progTiers) {
            int rows = (tier.itemKeys().size() + PROG_COLS - 1) / PROG_COLS;
            int blockH = PROG_TIER_HDR_H + rows * PROG_ITEM_ROW_H + 4;
            if (curY + blockH >= area.y() && curY <= area.y() + area.h()) {
                // Tier Header Bar
                Rect hdrRect = new Rect(innerX, curY, innerW, PROG_TIER_HDR_H - 2);
                g.fill(hdrRect.x(), hdrRect.y(), hdrRect.x() + hdrRect.w(), hdrRect.y() + hdrRect.h(), p.panelBg());
                g.renderOutline(hdrRect.x(), hdrRect.y(), hdrRect.w(), hdrRect.h(), p.panelBorder());

                Rect offBtn = new Rect(hdrRect.x() + hdrRect.w() - 25, hdrRect.y() + 3, 22, 12);
                Rect allBtn = new Rect(offBtn.x() - 24, hdrRect.y() + 3, 22, 12);
                if (!"custom".equals(tier.id())) {
                    ItemPanelsRenderer.drawSmallButton(g, this.font, p, allBtn, "All", mouseX, mouseY);
                }
                ItemPanelsRenderer.drawSmallButton(g, this.font, p, offBtn, "Off", mouseX, mouseY);
                if (area.contains(mouseX, mouseY)) {
                    if (!"custom".equals(tier.id()) && allBtn.contains(mouseX, mouseY)) {
                        hoveredTier = tier;
                        hoveredTierAction = 1;
                    } else if (offBtn.contains(mouseX, mouseY)) {
                        hoveredTier = tier;
                        hoveredTierAction = 0;
                    }
                }

                int totalInTier = tier.itemKeys().size();
                int doneInTier = tier.automatedCount();
                String tierLabel = tier.title() + " (" + doneInTier + "/" + totalInTier + ")";
                int maxTitleW = (allBtn.x() - 6) - (hdrRect.x() + 5);
                g.drawString(this.font, this.font.plainSubstrByWidth(tierLabel, maxTitleW),
                        hdrRect.x() + 5, hdrRect.y() + 5,
                        doneInTier == totalInTier && totalInTier > 0 ? p.okColor() : p.textPrimary(),
                        p.textShadow());

                // 2-column grid of items inside tier
                int gridStartY = curY + PROG_TIER_HDR_H;
                for (int idx = 0; idx < tier.itemKeys().size(); idx++) {
                    String key = tier.itemKeys().get(idx);
                    int col = idx % PROG_COLS;
                    int row = idx / PROG_COLS;
                    int cx = innerX + col * (cellW + 4);
                    int cy = gridStartY + row * PROG_ITEM_ROW_H;
                    if (cy + PROG_ITEM_ROW_H < area.y() || cy > area.y() + area.h()) {
                        continue;
                    }
                    Rect cell = new Rect(cx, cy, cellW, PROG_ITEM_ROW_H - 2);
                    boolean isAuto = autoSet.contains(key);
                    boolean cellHov = area.contains(mouseX, mouseY) && cell.contains(mouseX, mouseY);
                    if (cellHov) {
                        hoveredKey = key;
                    }
                    int cellBg = isAuto ? (cellHov ? p.infoBgHover() : p.infoBg()) : (cellHov ? p.slotHoverBg() : p.slotBg());
                    g.fill(cell.x(), cell.y(), cell.x() + cell.w(), cell.y() + cell.h(), cellBg);
                    g.renderOutline(cell.x(), cell.y(), cell.w(), cell.h(),
                            isAuto ? p.infoText() : (cellHov ? p.slotHoverBorder() : p.slotBorder()));

                    // Check indicator
                    Rect cb = new Rect(cell.x() + 3, cell.y() + 4, 10, 10);
                    g.fill(cb.x(), cb.y(), cb.x() + cb.w(), cb.y() + cb.h(), isAuto ? p.infoText() : p.panelBg());
                    g.renderOutline(cb.x(), cb.y(), cb.w(), cb.h(), isAuto ? p.infoText() : p.panelBorder());
                    if (isAuto) {
                        ItemPanelsRenderer.drawCenteredLabel(g, this.font, "v", cb.x() + 5, cb.y() + 1, p.onAccentText(), false);
                    }

                    ItemStack st = iconForKey(key);
                    g.renderFakeItem(st, cell.x() + 15, cell.y() + 1);

                    String name = index.getDisplayName(key);
                    int nameX = cell.x() + 33;
                    int maxNameW = Math.max(16, cell.x() + cell.w() - nameX - 3);
                    g.drawString(this.font, this.font.plainSubstrByWidth(name, maxNameW),
                            nameX, cell.y() + 5, isAuto ? p.infoText() : p.textMuted(), p.textShadow());
                }
            }
            curY += blockH;
        }
        g.disableScissor();

        g.drawString(this.font, this.font.plainSubstrByWidth(Component.translatable("sfrecipes.planner.prog_hint").getString(), boxW - 14),
                boxX + 7, boxY + boxH - 14, p.hintColor(), p.textShadow());

        if (hoveredKey != null) {
            boolean isAuto = autoSet.contains(hoveredKey);
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(index.getDisplayName(hoveredKey)).withStyle(ChatFormatting.YELLOW),
                    Component.literal(isAuto ? "Status: Auto-Produced (Skipped in Planner)" : "Status: Manual Craft")
                            .withStyle(isAuto ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                    Component.literal("Left-Click: Toggle Auto  |  Right-Click: Plan item").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        } else if (hoveredTier != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredTierAction == 1
                            ? "Mark all items in " + hoveredTier.title() + " as Auto-Produced"
                            : "Reset all items in " + hoveredTier.title() + " to Manual Craft")
            ), mouseX, mouseY);
        } else {
            renderHeaderTooltips(g, progBtn, hudBtn, null, clearAllBtn, invBtn, resetBtn, null, null, mouseX, mouseY);
        }
    }

    private ItemStack iconForKey(String key) {
        if (key == null || key.isBlank()) {
            return ItemStack.EMPTY;
        }
        return key.startsWith("minecraft:")
                ? stackFactory.getStackForVanilla(key, 1)
                : stackFactory.getStackForSlimefun(key, 1);
    }

    private void renderHeaderTooltips(
            GuiGraphics g,
            Rect progBtn,
            Rect hudBtn,
            Rect hudModeBtn,
            Rect clearBtn,
            Rect invBtn,
            Rect resetBtn,
            Rect chestBtn,
            Rect autoCheckBtn,
            int mouseX,
            int mouseY
    ) {
        if (progBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.planner.prog_btn_tip")), mouseX, mouseY);
        } else if (hudBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.config.planner_hud.tooltip")), mouseX, mouseY);
        } else if (hudModeBtn != null && hudModeBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.config.hud_mode.tooltip")), mouseX, mouseY);
        } else if (clearBtn != null && clearBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.literal(
                    progressionMode ? "Clear all Auto-Produced Progression items" : "Clear active plan & hide HUD checklist"
            )), mouseX, mouseY);
        } else if (resetBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Reset completed step checkmarks")), mouseX, mouseY);
        } else if (invBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.config.planner_inv.tooltip")), mouseX, mouseY);
        } else if (chestBtn != null && chestBtn.contains(mouseX, mouseY)) {
            if (!TrackedChestState.hasTrackedChest(config)) {
                String kName = SlimefunRecipeViewerClient.TRACK_CHEST_KEY != null
                        ? SlimefunRecipeViewerClient.TRACK_CHEST_KEY.getTranslatedKeyMessage().getString()
                        : "K";
                g.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Tracked Chest: Not Set").withStyle(ChatFormatting.YELLOW),
                        Component.literal("Open any chest and click 'Track This Chest',").withStyle(ChatFormatting.GRAY),
                        Component.literal("or aim at a chest in-world and press [" + kName + "].").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            } else {
                ChestTarget ct = TrackedChestState.configuredTarget(config);
                String coords = ct != null ? ct.shortCoords() : "-";
                String syncAge = TrackedChestState.formatRelativeSyncAge(config.trackedChestLastSyncMs, System.currentTimeMillis());
                g.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Tracked Chest (" + (config.plannerUseTrackedChest ? "ACTIVE" : "PAUSED") + ")")
                                .withStyle(config.plannerUseTrackedChest ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                        Component.literal("Target: " + coords).withStyle(ChatFormatting.WHITE),
                        Component.literal("Synced: " + syncAge + " | " + TrackedChestState.distinctTypeCount(config)
                                + " types (" + TrackedChestState.totalItemCount(config) + " items)").withStyle(ChatFormatting.GRAY),
                        Component.literal("Left-Click: Pause/Resume  |  Right-Click: Clear").withStyle(ChatFormatting.BLUE)
                ), mouseX, mouseY);
            }
        } else if (autoCheckBtn != null && autoCheckBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Step Checklist: " + (config.plannerAutoChecklist ? "Auto" : "Manual"))
                            .withStyle(config.plannerAutoChecklist ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                    Component.translatable(config.plannerAutoChecklist
                            ? "sfrecipes.planner.auto_check_on_tip"
                            : "sfrecipes.planner.auto_check_off_tip").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    private void renderRawTooltip(GuiGraphics g, RawMaterial rm, int mx, int my) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(rm.displayName()).withStyle(ChatFormatting.YELLOW));
        if (rm.automated()) {
            lines.add(Component.literal("Auto-Produced (Progression)").withStyle(ChatFormatting.AQUA));
        }
        lines.add(Component.literal("Total Needed: " + CraftPlanner.formatStacks(rm.totalNeeded())).withStyle(ChatFormatting.WHITE));
        int chestHave = TrackedChestState.getActiveCount(
                config, TrackedChestState.resolveServerId(this.minecraft), rm.key());
        if (plan.inventorySubtracted()) {
            if (chestHave > 0) {
                int invHave = config.plannerSubtractInventory ? PlannerState.getCachedInventoryCount(rm.key()) : 0;
                lines.add(Component.literal("In Inventory: " + CraftPlanner.formatStacks(invHave)).withStyle(ChatFormatting.GREEN));
                lines.add(Component.literal("In Tracked Chest: " + CraftPlanner.formatStacks(chestHave)).withStyle(ChatFormatting.AQUA));
            } else {
                lines.add(Component.literal("In Inventory: " + CraftPlanner.formatStacks(rm.inInventory())).withStyle(ChatFormatting.GREEN));
            }
            lines.add(Component.literal("Still Missing: " + CraftPlanner.formatStacks(rm.remaining()))
                    .withStyle(rm.remaining() == 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
        lines.add(Component.translatable("sfrecipes.tooltip.left_right").withStyle(ChatFormatting.BLUE));
        if (rm.automated()) {
            lines.add(Component.literal("Click [A] or Shift+Click: Re-expand recipe").withStyle(ChatFormatting.AQUA));
        }
        g.setComponentTooltipForNextFrame(this.font, lines, mx, my);
    }

    private void renderStepTooltip(GuiGraphics g, CraftStep step, int mx, int my) {
        List<Component> lines = new ArrayList<>();
        String batchSuffix = CraftPlanner.formatStackSuffix(step.toCraft());
        String batchLabel = batchSuffix.isEmpty()
                ? "Batch x" + step.toCraft()
                : "Batch x" + step.toCraft() + " | " + batchSuffix;
        lines.add(Component.literal(step.displayName() + "  (" + batchLabel + ")").withStyle(ChatFormatting.AQUA));
        RecipeTypeDef rt = index.getRecipeType(step.recipeType());
        lines.add(Component.literal("Machine: " + (rt != null ? rt.name() : step.recipeType())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Total Needed: " + CraftPlanner.formatStacks(step.totalDemand()))
                .withStyle(ChatFormatting.WHITE));
        int chestHave = TrackedChestState.getActiveCount(
                config, TrackedChestState.resolveServerId(this.minecraft), step.itemKey());
        if (step.usedFromInventory() > 0) {
            if (chestHave > 0) {
                int invHave = config.plannerSubtractInventory ? PlannerState.getCachedInventoryCount(step.itemKey()) : 0;
                lines.add(Component.literal("In Inventory: " + CraftPlanner.formatStacks(invHave)).withStyle(ChatFormatting.GREEN));
                lines.add(Component.literal("In Tracked Chest: " + CraftPlanner.formatStacks(chestHave)).withStyle(ChatFormatting.AQUA));
            } else {
                lines.add(Component.literal("In Inventory: " + CraftPlanner.formatStacks(step.usedFromInventory()))
                        .withStyle(ChatFormatting.GREEN));
            }
            lines.add(Component.literal("Still To Craft: " + CraftPlanner.formatStacks(step.toCraft()))
                    .withStyle(step.toCraft() == 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        } else if (chestHave > 0 && !config.plannerAutoChecklist) {
            lines.add(Component.literal("In Tracked Chest: " + CraftPlanner.formatStacks(chestHave) + " (Manual mode)")
                    .withStyle(ChatFormatting.AQUA));
        }
        if (step.surplus() > 0) {
            lines.add(Component.literal("Crafts " + step.batches() + "x -> " + CraftPlanner.formatStacks(step.produced())
                    + " (+" + CraftPlanner.formatStacks(step.surplus()) + " extra)").withStyle(ChatFormatting.GOLD));
        }
        for (var e : step.stepIngredients().entrySet()) {
            lines.add(Component.literal("  - " + CraftPlanner.formatStacks(e.getValue()) + " " + index.getDisplayName(e.getKey()))
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.literal("Click row: View 3x3 Recipe | [v]: Done | [A]: Auto").withStyle(ChatFormatting.BLUE));
        g.setComponentTooltipForNextFrame(this.font, lines, mx, my);
    }

    private void drawColoredButton(GuiGraphics g, Palette p, Rect r, String label, int textColor, int mx, int my) {
        boolean hov = r.contains(mx, my);
        g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), hov ? p.buttonHoverBg() : p.buttonBg());
        g.renderOutline(r.x(), r.y(), r.w(), r.h(), p.panelBorder());
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, label, r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, textColor, p.textShadow());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (panels.handleMouseClick(
                event,
                this,
                (key, uses) -> {
                    if (uses) {
                        this.minecraft.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(key, true)));
                    } else if (progressionMode) {
                        PlannerState.toggleAutomated(config, key, true);
                        recomputePlan();
                    } else if (addMode || event.hasShiftDown()) {
                        addTarget(key, 1);
                    } else {
                        setTarget(key, 1);
                    }
                },
                () -> this.minecraft.setScreen(new ViewerConfigScreen(this)),
                () -> {
                }
        )) {
            return true;
        }

        double mx = event.x();
        double my = event.y();
        int btn = event.button();

        if (backBtnRect().contains(mx, my)) {
            if (progressionMode) {
                progressionMode = false;
                return true;
            }
            onClose();
            return true;
        }
        if (closeBtnRect().contains(mx, my)) {
            onClose();
            return true;
        }
        if (progBtnRect().contains(mx, my)) {
            progressionMode = !progressionMode;
            recomputePlan();
            return true;
        }
        if (hudBtnRect().contains(mx, my)) {
            config.plannerHudVisible = !config.plannerHudVisible;
            config.saveDefault();
            PlannerState.markDirty();
            return true;
        }
        if (invBtnRect().contains(mx, my)) {
            config.plannerSubtractInventory = !config.plannerSubtractInventory;
            config.saveDefault();
            PlannerState.markDirty();
            recomputePlan();
            return true;
        }
        if (resetBtnRect().contains(mx, my)) {
            PlannerState.clearCompleted(config, true);
            recomputePlan();
            return true;
        }

        if (progressionMode) {
            if (progClearBtnRect().contains(mx, my)) {
                PlannerState.clearAutomated(config, true);
                recomputePlan();
                return true;
            }
            if (handleProgressionClick(mx, my, btn)) {
                return true;
            }
            return super.mouseClicked(event, isDoubleClick);
        }

        if (addModeBtnRect().contains(mx, my)) {
            addMode = !addMode;
            return true;
        }

        Rect strip = targetStripRect();
        if (strip.contains(mx, my)) {
            Map<String, Integer> targets = PlannerState.getTargets(config);
            int cx = strip.x() + 2 - targetScroll;
            for (Map.Entry<String, Integer> e : targets.entrySet()) {
                String tKey = e.getKey();
                int cw = chipWidthFor(tKey, e.getValue());
                Rect chip = new Rect(cx, strip.y() + 1, cw, strip.h() - 2);
                if (chip.contains(mx, my)) {
                    Rect rmRect = new Rect(chip.x() + chip.w() - 12, chip.y() + 2, 10, 12);
                    if (rmRect.contains(mx, my) || btn == 1 || btn == 2) {
                        PlannerState.removeTarget(config, tKey, true);
                        ensureSelectedTargetValid();
                        qtyInputBuf = "";
                        recomputePlan();
                    } else {
                        selectedTargetKey = tKey;
                        qtyInputBuf = "";
                    }
                    return true;
                }
                cx += cw + 3;
            }
        }

        if (hudModeBtnRect().contains(mx, my)) {
            PlannerHudMode cur = config.plannerHudMode != null ? config.plannerHudMode : PlannerHudMode.BOTH;
            config.plannerHudMode = cur.next();
            config.saveDefault();
            return true;
        }
        if (clearBtnRect().contains(mx, my)) {
            PlannerState.clearPlan(config, true);
            selectedTargetKey = null;
            qtyInputBuf = "";
            targetScroll = 0;
            recomputePlan();
            return true;
        }
        if (chestBtnRect().contains(mx, my)) {
            if (btn == 1 || btn == 2) {
                TrackedChestState.clearTrackedChest(config, true);
                recomputePlan();
            } else if (TrackedChestState.hasTrackedChest(config)) {
                config.plannerUseTrackedChest = !config.plannerUseTrackedChest;
                config.saveDefault();
                PlannerState.markDirty();
                recomputePlan();
            }
            return true;
        }
        if (autoCheckBtnRect().contains(mx, my)) {
            config.plannerAutoChecklist = !config.plannerAutoChecklist;
            config.saveDefault();
            PlannerState.markDirty();
            recomputePlan();
            return true;
        }

        if (plan == null || !PlannerState.hasActivePlan(config) || selectedTargetKey == null) {
            return super.mouseClicked(event, isDoubleClick);
        }

        // Quantity buttons: -16, -1, +1, +16, +64 (edits selectedTargetKey)
        int curSelQty = PlannerState.getTargets(config).getOrDefault(selectedTargetKey, 1);
        int[] deltas = {-16, -1, 1, 16, 64};
        for (int i = 0; i < deltas.length; i++) {
            if (qtyBtnRect(i).contains(mx, my)) {
                qtyInputBuf = "";
                setQty(curSelQty + deltas[i]);
                return true;
            }
        }

        Rect rawArea = rawListRect();
        if (rawArea.contains(mx, my)) {
            for (int i = 0; i < plan.rawMaterials().size(); i++) {
                int ry = rawArea.y() + 2 + i * RAW_ROW_H - rawScroll;
                if (my >= ry && my < ry + RAW_ROW_H) {
                    RawMaterial rm = plan.rawMaterials().get(i);
                    if (rm.automated()) {
                        int countW = this.font.width(rm.remaining() == 0 ? "OK" : PlannerState.compactQty(rm.remaining()));
                        Rect autoPill = new Rect(rawArea.x() + 2 + (rawArea.w() - 4) - countW - 16, ry + 4, 11, 11);
                        if (autoPill.contains(mx, my) || (event.hasShiftDown() && btn == 0)) {
                            PlannerState.toggleAutomated(config, rm.key(), true);
                            recomputePlan();
                            return true;
                        }
                    }
                    if (!rm.key().startsWith("tag:")) {
                        this.minecraft.setScreen(new RecipeViewerScreen(
                                this, index, stackFactory, new ViewRequest(rm.key(), btn == 1)));
                    }
                    return true;
                }
            }
        }

        Rect stepArea = stepListRect();
        if (stepArea.contains(mx, my)) {
            for (int i = 0; i < orderedSteps.size(); i++) {
                int sy = stepArea.y() + 2 + i * STEP_ROW_H - stepScroll;
                if (my >= sy && my < sy + STEP_ROW_H) {
                    CraftStep step = orderedSteps.get(i).step();
                    Rect cb = new Rect(stepArea.x() + 4, sy + 4, 12, 12);
                    Rect autoBtn = new Rect(stepArea.x() + 18, sy + 4, 12, 12);
                    if (autoBtn.contains(mx, my) || (event.hasShiftDown() && btn == 0)) {
                        PlannerState.toggleAutomated(config, step.itemKey(), true);
                        recomputePlan();
                    } else if (cb.contains(mx, my) || btn == 2) {
                        PlannerState.toggleCompleted(config, step.itemKey(), true);
                        recomputePlan();
                    } else {
                        this.minecraft.setScreen(new RecipeViewerScreen(
                                this, index, stackFactory, new ViewRequest(step.itemKey(), btn == 1)));
                    }
                    return true;
                }
            }
        }

        return super.mouseClicked(event, isDoubleClick);
    }

    private boolean handleProgressionClick(double mx, double my, int btn) {
        Rect area = progListRect();
        if (!area.contains(mx, my)) {
            return false;
        }
        int innerX = area.x() + 3;
        int innerW = area.w() - 6;
        int cellW = Math.max(60, (innerW - 4) / PROG_COLS);
        int curY = area.y() + 3 - progScroll;

        for (ResolvedTier tier : progTiers) {
            int rows = (tier.itemKeys().size() + PROG_COLS - 1) / PROG_COLS;
            int blockH = PROG_TIER_HDR_H + rows * PROG_ITEM_ROW_H + 4;
            Rect hdrRect = new Rect(innerX, curY, innerW, PROG_TIER_HDR_H - 2);
            Rect offBtn = new Rect(hdrRect.x() + hdrRect.w() - 25, hdrRect.y() + 3, 22, 12);
            Rect allBtn = new Rect(offBtn.x() - 24, hdrRect.y() + 3, 22, 12);
            if (!"custom".equals(tier.id()) && allBtn.contains(mx, my)) {
                PlannerState.setAutomatedBulk(config, tier.itemKeys(), true, true);
                recomputePlan();
                return true;
            }
            if (offBtn.contains(mx, my)) {
                PlannerState.setAutomatedBulk(config, tier.itemKeys(), false, true);
                recomputePlan();
                return true;
            }

            int gridStartY = curY + PROG_TIER_HDR_H;
            for (int idx = 0; idx < tier.itemKeys().size(); idx++) {
                String key = tier.itemKeys().get(idx);
                int col = idx % PROG_COLS;
                int row = idx / PROG_COLS;
                Rect cell = new Rect(innerX + col * (cellW + 4), gridStartY + row * PROG_ITEM_ROW_H, cellW, PROG_ITEM_ROW_H - 2);
                if (cell.contains(mx, my)) {
                    if (btn == 1) {
                        setTarget(key, 1);
                        progressionMode = false;
                    } else {
                        PlannerState.toggleAutomated(config, key, true);
                        recomputePlan();
                    }
                    return true;
                }
            }
            curY += blockH;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (panels.handleMouseScroll(mx, my, scrollY)) {
            return true;
        }
        if (scrollY != 0) {
            int delta = scrollY > 0 ? -18 : 18;
            if (progressionMode) {
                if (progListRect().contains(mx, my)) {
                    progScroll += delta;
                    clampScrolls();
                    return true;
                }
            } else {
                if (targetStripRect().contains(mx, my)) {
                    targetScroll += delta;
                    clampScrolls();
                    return true;
                }
                if (rawListRect().contains(mx, my)) {
                    rawScroll += delta;
                    clampScrolls();
                    return true;
                }
                if (stepListRect().contains(mx, my)) {
                    stepScroll += delta;
                    clampScrolls();
                    return true;
                }
            }
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (panels.handleKeyPressed(event, this)) {
            return true;
        }
        if (!panels.isSearchFocused()) {
            int k = event.key();
            if (k == InputConstants.KEY_BACKSPACE) {
                if (!qtyInputBuf.isEmpty()) {
                    qtyInputBuf = qtyInputBuf.substring(0, qtyInputBuf.length() - 1);
                    setQty(qtyInputBuf.isEmpty() ? 1 : Integer.parseInt(qtyInputBuf));
                    return true;
                }
                onClose();
                return true;
            }
            if (SlimefunRecipeViewerClient.isOpenPlannerKey(event)) {
                double mx = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
                double my = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
                String hov = panels.getHoveredKey(mx, my);
                if (hov != null) {
                    if (addMode || event.hasShiftDown()) {
                        addTarget(hov, 1);
                    } else {
                        setTarget(hov, 1);
                    }
                } else {
                    onClose();
                }
                return true;
            }
            if (SlimefunRecipeViewerClient.isTogglePlannerHudKey(event)) {
                config.plannerHudVisible = !config.plannerHudVisible;
                config.saveDefault();
                PlannerState.markDirty();
                return true;
            }
            if (SlimefunRecipeViewerClient.isPlanKey(event)) {
                double mx = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
                double my = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
                String hov = panels.getHoveredKey(mx, my);
                if (hov != null) {
                    if (addMode || event.hasShiftDown()) {
                        addTarget(hov, 1);
                    } else {
                        setTarget(hov, 1);
                    }
                    return true;
                }
            }
            if (SlimefunRecipeViewerClient.isShowRecipesKey(event) || SlimefunRecipeViewerClient.isShowUsesKey(event)
                    || SlimefunRecipeViewerClient.isBookmarkKey(event)) {
                double mx = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
                double my = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
                String hov = panels.getHoveredKey(mx, my);
                if (hov != null) {
                    if (SlimefunRecipeViewerClient.isBookmarkKey(event)) {
                        config.toggleBookmark(hov);
                    } else {
                        this.minecraft.setScreen(new RecipeViewerScreen(
                                this, index, stackFactory, new ViewRequest(hov, SlimefunRecipeViewerClient.isShowUsesKey(event))));
                    }
                    return true;
                }
            }
            if (SlimefunRecipeViewerClient.isToggleOverlayKey(event)) {
                config.overlayVisible = !config.overlayVisible;
                config.saveDefault();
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
        int cp = event.codepoint();
        if (!panels.isSearchFocused() && cp >= '0' && cp <= '9') {
            if (qtyInputBuf.length() >= 4) {
                qtyInputBuf = "";
            }
            qtyInputBuf += (char) cp;
            int val = Math.max(1, Math.min(9999, Integer.parseInt(qtyInputBuf)));
            setQty(val);
            return true;
        }
        return super.charTyped(event);
    }

    private Rect backBtnRect() { return new Rect(boxX + 6, boxY + 7, 16, 14); }
    private Rect closeBtnRect() { return new Rect(boxX + boxW - 20, boxY + 7, 14, 14); }
    private Rect resetBtnRect() { return new Rect(boxX + boxW - 36, boxY + 7, 14, 14); }
    private Rect invBtnRect() { return new Rect(boxX + boxW - 80, boxY + 7, 42, 14); }
    private Rect hudBtnRect() { return new Rect(boxX + boxW - 126, boxY + 7, 44, 14); }
    private Rect progBtnRect() { return new Rect(boxX + boxW - 178, boxY + 7, 50, 14); }

    private Rect addModeBtnRect() { return new Rect(boxX + 6, boxY + 28, 36, 16); }
    private Rect targetStripRect() { return new Rect(boxX + 44, boxY + 27, boxW - 50, 18); }

    private Rect progClearBtnRect() { return new Rect(boxX + boxW - 42, boxY + 28, 36, 14); }
    private Rect clearBtnRect() { return new Rect(boxX + boxW - 42, boxY + 48, 36, 14); }
    private Rect hudModeBtnRect() { return new Rect(boxX + boxW - 102, boxY + 48, 58, 14); }

    private Rect progListRect() {
        return new Rect(boxX + 6, boxY + 46, boxW - 12, boxH - 64);
    }

    private Rect qtyBtnRect(int idx) {
        int y = boxY + 48;
        return switch (idx) {
            case 0 -> new Rect(boxX + 8, y, 24, 14);       // -16
            case 1 -> new Rect(boxX + 34, y, 18, 14);      // -1
            case 2 -> new Rect(boxX + 94, y, 18, 14);      // +1
            case 3 -> new Rect(boxX + 114, y, 24, 14);     // +16
            default -> new Rect(boxX + 140, y, 24, 14);    // +64
        };
    }

    private Rect qtyDisplayRect() { return new Rect(boxX + 54, boxY + 48, 38, 14); }

    private Rect chestBtnRect() {
        Rect raw = rawListRect();
        return new Rect(raw.x() + raw.w() - 48, raw.y() - 13, 48, 12);
    }

    private Rect autoCheckBtnRect() {
        Rect step = stepListRect();
        return new Rect(step.x() + step.w() - 44, step.y() - 13, 44, 12);
    }

    private Rect rawListRect() {
        int top = boxY + 76;
        int h = boxH - 76 - 20;
        int w = (int) ((boxW - 18) * 0.42);
        return new Rect(boxX + 6, top, w, h);
    }

    private Rect stepListRect() {
        Rect raw = rawListRect();
        int x = raw.x() + raw.w() + 6;
        int w = boxX + boxW - 6 - x;
        return new Rect(x, raw.y(), w, raw.h());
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
