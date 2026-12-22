package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.AutoMakeStations;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.TrackedChestEntry;
import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.CraftPlanner.PlanResult;
import id.arunika.sfrecipes.data.CraftPlanner.RawMaterial;
import id.arunika.sfrecipes.data.MinerAreaState;
import id.arunika.sfrecipes.data.MinerAreaState.NextSuggestion;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.PlannerState.OrderedStep;
import id.arunika.sfrecipes.data.ProgressionTree;
import id.arunika.sfrecipes.data.ProgressionTree.ResolvedTier;
import id.arunika.sfrecipes.data.RecipeCard;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestItemContribution;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.RecipeTypeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import id.arunika.sfrecipes.render.ColoredChestRenderer;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.RecipeViewerScreen.ViewRequest;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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
    private static final int PICKER_ROW_H = 24;
    private static final int CHEST_ROW_H = 34;

    private record StepRowLayout(
            Rect cb,
            Rect autoBtn,
            Rect altBtn,
            String altLabel,
            int altIndex,
            boolean altOverridden,
            String badgeLabel,
            int badgeW,
            int maxNameW
    ) {
    }

    /** [planner-tab] The three views behind the tabs in the header. */
    private enum View {
        PLAN("sfrecipes.planner.tab_plan", "sfrecipes.planner.tab_plan_tip"),
        PROGRESS("sfrecipes.planner.tab_progress", "sfrecipes.planner.prog_btn_tip"),
        AUTOMAKE("sfrecipes.automake.title", "sfrecipes.planner.tab_automake_tip");

        private final String label;
        private final String tip;

        View(String label, String tip) {
            this.label = label;
            this.tip = tip;
        }
    }

    private final Screen returnScreen;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;

    private ItemPanelsRenderer panels;
    private String qtyInputBuf = "";
    /** [planner-qty] true after the amount field is clicked, until Enter, Esc or a click elsewhere. */
    private boolean qtyEditing = false;
    private PlanResult plan;
    private List<OrderedStep> orderedSteps = List.of();
    private int doneStepCount = 0;

    private boolean addMode = true;
    private String selectedTargetKey = null;
    private int targetScroll = 0;

    private View view = View.PLAN;
    private AutoMakePanel autoMake;
    private List<ResolvedTier> progTiers = List.of();
    private Map<String, List<RecipeDef>> stepAlternatives = Map.of();
    private String recipePickerKey = null;
    private List<RecipeDef> recipePickerOptions = List.of();
    private int recipePickerScroll = 0;
    private boolean chestManagerOpen = false;
    private int chestManagerScroll = 0;
    private TrackedChestEntry colorPickerEntry = null;
    private Rect colorPickerRect = null;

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
        }
        ensureSelectedTargetValid();
    }

    public static CraftPlannerScreen openTrackedChests(
            Screen returnScreen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory
    ) {
        CraftPlannerScreen screen = new CraftPlannerScreen(returnScreen, index, stackFactory, null, 1, false);
        screen.chestManagerOpen = true;
        screen.chestManagerScroll = 0;
        return screen;
    }

    /** [automake-panel] The planner on its AutoMake tab. */
    public static CraftPlannerScreen openAutoMake(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory) {
        CraftPlannerScreen screen = new CraftPlannerScreen(returnScreen, index, stackFactory, null, 1, false);
        screen.view = View.AUTOMAKE;
        return screen;
    }

    @Override
    protected void init() {
        this.autoMake = new AutoMakePanel(this.minecraft, this.font);
        this.panels = new ItemPanelsRenderer(this.minecraft, index, stackFactory, this.font);
        this.addWidget(this.panels.getSearchBox());
        layoutBox();
        recomputePlan();
    }

    /** [planner-kiri] Also run every frame: the browser and the first bookmark can appear while the planner is open. */
    private void layoutBox() {
        Rect box = OverlayLayout.computePlannerBox(this.width, this.height, config.maxColumns, config.bookmarks.size(), config.overlayVisible);
        this.boxX = box.x();
        this.boxY = box.y();
        this.boxW = box.w();
        this.boxH = box.h();
        autoMake.layout(box);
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
        if (view == View.AUTOMAKE) {
            autoMake.refresh();
        }
        this.progTiers = ProgressionTree.resolveTiers(index, PlannerState.automatedSet(config));
        if (!PlannerState.hasActivePlan(config)) {
            this.plan = null;
            this.orderedSteps = List.of();
            this.doneStepCount = 0;
            this.stepAlternatives = Map.of();
            closeRecipePicker();
            clampScrolls();
            return;
        }
        this.plan = PlannerState.computeNow(this.minecraft, index, stackFactory, config);
        if (this.plan != null) {
            this.orderedSteps = PlannerState.orderStepsForDisplay(this.plan.steps());
            int done = 0;
            Set<String> targetKeys = PlannerState.getTargets(config).keySet();
            Set<String> auto = PlannerState.automatedSet(config);
            Map<String, String> pref = PlannerState.plannerRecipesMap(index, config);
            Map<String, List<RecipeDef>> altMap = new LinkedHashMap<>();
            for (OrderedStep ord : this.orderedSteps) {
                if (ord.done()) {
                    done++;
                }
                String k = ord.step().itemKey();
                if (!altMap.containsKey(k)) {
                    List<RecipeDef> alts = CraftPlanner.alternativeRecipesFor(index, k, targetKeys.contains(k), auto, pref);
                    // [planner-vanilla] a vanilla step keeps its button with one option, so it can be set back to raw
                    if (CraftPlanner.isVanilla(k) ? config.plannerVanillaRecipes && !alts.isEmpty() : alts.size() > 1) {
                        altMap.put(k, alts);
                    }
                }
            }
            if (config.plannerVanillaRecipes) {
                for (RawMaterial rm : this.plan.rawMaterials()) {
                    if (CraftPlanner.isVanilla(rm.key()) && !rm.automated()) {
                        List<RecipeDef> alts = CraftPlanner.alternativeRecipesFor(index, rm.key(), targetKeys.contains(rm.key()), auto, pref);
                        if (!alts.isEmpty()) {
                            altMap.put(rm.key(), alts);
                        }
                    }
                }
            }
            this.stepAlternatives = altMap;
            this.doneStepCount = done;
            if (recipePickerKey != null) {
                List<RecipeDef> refreshed = altMap.get(recipePickerKey);
                if (refreshed == null) {
                    closeRecipePicker();
                } else {
                    this.recipePickerOptions = refreshed;
                }
            }
        } else {
            this.orderedSteps = List.of();
            this.doneStepCount = 0;
            this.stepAlternatives = Map.of();
            closeRecipePicker();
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
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tickDelta) {
        super.extractRenderState(g, mouseX, mouseY, tickDelta);
        Palette p = panels.resolvePalette();
        layoutBox();

        g.fill(0, 0, this.width, this.height, config.transparentOverlay ? 0x55000000 : 0x88000000);
        panels.render(g, this.font, this.width, this.height, boxX, boxX + boxW, mouseX, mouseY, tickDelta);

        Rect mainBox = new Rect(boxX, boxY, boxW, boxH);
        Rect hdr = new Rect(boxX + 4, boxY + 4, boxW - 8, 22);
        ItemPanelsRenderer.drawPanelBox(g, p, mainBox, hdr);

        // [planner-tab] Header: back, target icon + name, one tab per view, close
        Rect backBtn = backBtnRect();
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, backBtn, "<-", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, closeBtnRect(), "x", mouseX, mouseY);
        for (View v : View.values()) {
            Rect tab = tabRect(v);
            boolean active = v == view;
            boolean hov = tab.contains(mouseX, mouseY);
            MinecraftGuiDraw.drawPill(g, this.font, p, tab, Component.translatable(v.label).getString(), active, hov,
                    active ? p.selectedBg() : hov ? p.buttonHoverBg() : p.buttonBg(),
                    active ? p.selectedBorder() : p.panelBorder(), active ? p.accentText() : p.textPrimary());
        }

        boolean hasPlan = plan != null && PlannerState.hasActivePlan(config);
        Map<String, Integer> targets = PlannerState.getTargets(config);
        ensureSelectedTargetValid();
        String activeKey = selectedTargetKey;
        int activeQty = activeKey != null ? targets.getOrDefault(activeKey, 1) : 0;

        int titleStart = backBtn.x() + backBtn.w() + 4;
        if (view == View.PLAN && activeKey != null) {
            ItemStack targetIcon = iconForKey(activeKey);
            g.fakeItem(targetIcon, titleStart, boxY + 6);
            titleStart += 20;
        }

        int titleMaxW = Math.max(36, tabRect(View.PLAN).x() - titleStart - 4);
        String rawTitle;
        if (view == View.PROGRESS) {
            rawTitle = Component.translatable("sfrecipes.planner.prog_title").getString();
        } else if (view == View.AUTOMAKE) {
            rawTitle = Component.translatable("sfrecipes.automake.panel_title").getString();
        } else if (targets.size() > 1) {
            rawTitle = Component.translatable("sfrecipes.planner.multi_title", targets.size()).getString();
        } else if (activeKey != null) {
            rawTitle = Component.translatable("sfrecipes.planner.title", index.getDisplayName(activeKey)).getString();
        } else {
            rawTitle = "Slimefun Crafting Planner";
        }
        g.text(this.font, this.font.plainSubstrByWidth(rawTitle, titleMaxW), titleStart, boxY + 10, p.textPrimary(), p.textShadow());

        if (view == View.PROGRESS) {
            renderProgressionView(g, p, mouseX, mouseY);
            return;
        }

        if (view == View.AUTOMAKE) {
            autoMake.render(g, p, mouseX, mouseY);
            renderHeaderTooltips(g, mouseX, mouseY);
            return;
        }

        // Row 2: Add-Mode toggle (+Add / 1-Item) + Scrollable Multi-Target Queue Strip
        Rect addBtn = addModeBtnRect();
        String addLbl = Component.translatable(addMode ? "sfrecipes.planner.add_mode_on" : "sfrecipes.planner.add_mode_off").getString();
        drawColoredButton(g, p, addBtn, addLbl, addMode ? p.okColor() : p.textMuted(), mouseX, mouseY);

        Rect strip = targetStripRect();
        MinecraftGuiDraw.drawInsetPanel(g, p, strip, p.headerBg(), p.slotBorder());

        String hoveredChipKey = null;
        int hoveredChipQty = 0;
        boolean hoveredChipRemove = false;
        if (targets.isEmpty()) {
            String emptyHint = Component.translatable("sfrecipes.planner.queue_empty_hint").getString();
            g.text(this.font, this.font.plainSubstrByWidth(emptyHint, strip.w() - 8),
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
                    MinecraftGuiDraw.drawCard(g, p, chip, chipBg,
                            sel ? p.selectedBorder() : (hov ? p.slotHoverBorder() : p.panelBorder()), sel || hov);

                    g.fakeItem(iconForKey(tKey), chip.x() + 1, chip.y());
                    g.text(this.font, "x" + tQty, chip.x() + 19, chip.y() + 4, sel ? p.accentText() : p.textPrimary(), p.textShadow());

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
        int qtyBarY = qtyDisplayRect().y();
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(0), "-16", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(1), "-1", mouseX, mouseY);
        Rect qtyDisp = qtyDisplayRect();
        boolean editingQty = qtyEditing && hasPlan;
        MinecraftGuiDraw.drawSearchField(g, p, qtyDisp, editingQty || (hasPlan && qtyDisp.contains(mouseX, mouseY)), false);
        int qtyDispCol = p.minecraftNative() ? (hasPlan ? 0xFFFFFF55 : 0xFFE0E0E0) : (hasPlan ? p.accentText() : p.textPrimary());
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, editingQty ? qtyInputBuf + "_" : hasPlan ? ("x" + activeQty) : "-",
                qtyDisp.x() + qtyDisp.w() / 2, qtyDisp.y() + 3,
                qtyDispCol, p.minecraftNative() || p.textShadow());
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(2), "+1", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(3), "+16", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, qtyBtnRect(4), "+64", mouseX, mouseY);

        // [planner-rapi] row 2 ends with Clear; row 3 holds what the plan counts and what the HUD shows
        Rect hudModeBtn = hudModeBtnRect();
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, clearBtnRect(), Component.translatable("sfrecipes.planner.clear").getString(), mouseX, mouseY);
        drawColoredButton(g, p, hudModeBtn, hudLabel(), config.plannerHudVisible ? p.okColor() : p.textMuted(), mouseX, mouseY);
        drawColoredButton(g, p, invBtnRect(),
                Component.translatable(config.plannerSubtractInventory ? "sfrecipes.planner.inv_on" : "sfrecipes.planner.inv_off").getString(),
                config.plannerSubtractInventory ? p.okColor() : p.textMuted(), mouseX, mouseY);

        Rect summaryRect = null;
        if (hasPlan && activeKey != null) {
            int summaryX = qtyBtnRect(4).x() + qtyBtnRect(4).w() + 6;
            int summaryMaxW = minerBtnRect().x() - summaryX - 4;
            if (summaryMaxW >= 42) {
                summaryRect = new Rect(summaryX, qtyBarY, summaryMaxW, 14);
                // jumlahnya sudah tertulis di kotak di sebelah kiri, jadi di sini cukup bentuk stack-nya
                String stacks = CraftPlanner.formatStackSuffix(activeQty);
                if (!stacks.isEmpty() && this.font.width("= " + stacks) <= summaryMaxW) {
                    g.text(this.font, "= " + stacks, summaryX, qtyBarY + 3, p.textMuted(), p.textShadow());
                }
            }
        }

        // Column headers + Tracked Chest & Auto/Manual Checklist toggles
        Rect rawArea = rawListRect();
        Rect stepArea = stepListRect();
        Rect chestBtn = chestBtnRect();
        Rect minerBtn = minerBtnRect();
        Rect autoCheckBtn = autoCheckBtnRect();

        String serverId = TrackedChestState.resolveServerId(this.minecraft);
        int serverChestCount = TrackedChestState.entriesForServer(config, serverId).size();
        int activeChestCount = TrackedChestState.activeChestCount(config, serverId);
        String chestLabel = serverChestCount == 0
                ? "Chests:0"
                : (config.plannerUseTrackedChest
                        ? "Chests:" + activeChestCount
                        : "Chest:OFF");
        int chestCol = activeChestCount > 0 ? p.infoText() : p.textMuted();
        drawColoredButton(g, p, chestBtn, chestLabel, chestCol, mouseX, mouseY);

        int minerAreas = MinerAreaState.entriesForServer(config, serverId).size();
        String minerLabel = config.minerAreaOverlayEnabled
                ? (minerAreas > 0 ? "Mine:" + minerAreas : "Miner")
                : "Mine:OFF";
        int minerCol = config.minerAreaOverlayEnabled ? (minerAreas > 0 ? p.okColor() : p.infoText()) : p.textMuted();
        drawColoredButton(g, p, minerBtn, minerLabel, minerCol, mouseX, mouseY);

        String autoCheckLabel = config.plannerAutoChecklist ? "Auto" : "Manual";
        int autoCheckCol = config.plannerAutoChecklist ? p.okColor() : p.accentText();
        drawColoredButton(g, p, autoCheckBtn, autoCheckLabel, autoCheckCol, mouseX, mouseY);
        Rect resetBtn = resetBtnRect();
        drawColoredButton(g, p, resetBtn, Component.translatable("sfrecipes.planner.reset").getString(),
                doneStepCount > 0 ? p.textPrimary() : p.textMuted(), mouseX, mouseY);

        int rawCount = hasPlan ? plan.rawMaterials().size() : 0;
        int stepCount = hasPlan ? plan.steps().size() : 0;
        String rawHdrText = Component.translatable("sfrecipes.planner.raw", rawCount).getString();
        g.text(this.font, this.font.plainSubstrByWidth(rawHdrText, Math.max(24, chestBtn.x() - rawArea.x() - 4)),
                rawArea.x(), rawArea.y() - 11, p.textPrimary(), p.textShadow());
        Component stepHeader = doneStepCount > 0
                ? Component.translatable("sfrecipes.planner.steps_progress", doneStepCount, stepCount)
                : Component.translatable("sfrecipes.planner.steps", stepCount);
        g.text(this.font, this.font.plainSubstrByWidth(stepHeader.getString(), Math.max(24, resetBtn.x() - stepArea.x() - 4)),
                stepArea.x(), stepArea.y() - 11, p.textPrimary(), p.textShadow());

        // Draw column containers
        MinecraftGuiDraw.drawInsetPanel(g, p, rawArea, p.headerBg(), p.slotBorder());
        MinecraftGuiDraw.drawInsetPanel(g, p, stepArea, p.headerBg(), p.slotBorder());

        if (!hasPlan) {
            g.textWithWordWrap(this.font, Component.translatable("sfrecipes.planner.empty_plan"),
                    stepArea.x() + 8, stepArea.y() + 12, stepArea.w() - 16, p.textMuted(), p.textShadow());
            g.text(this.font, Component.translatable("sfrecipes.planner.step_hint"),
                    boxX + 7, boxY + boxH - 14, p.hintColor(), p.textShadow());
            if (chestManagerOpen) {
                renderChestManagerPopup(g, p, mouseX, mouseY);
                return;
            }
            renderHeaderTooltips(g, mouseX, mouseY);
            return;
        }

        // Left Column: Raw Materials (with [A] pill when automated leaf)
        RawMaterial hoveredRaw = null;
        boolean hoveredRawAutoBtn = false;
        boolean hoveredRawMachineBtn = false;
        String rawServerId = TrackedChestState.resolveServerId(this.minecraft);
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
                MinecraftGuiDraw.drawCard(g, p, rowRect, p.slotHoverBg(), p.slotHoverBorder(), true);
            }
            if (rm.automated()) {
                g.fill(rowRect.x(), rowRect.y() + 1, rowRect.x() + 2, rowRect.y() + rowRect.h() - 1, p.infoText());
            }

            ItemStack st = rm.key().startsWith("minecraft:") || rm.key().startsWith("tag:")
                    ? stackFactory.getStackForVanilla(rm.key().startsWith("tag:") ? PlannerState.defaultTagIcon(rm.key()) : rm.key(), 1)
                    : stackFactory.getStackForSlimefun(rm.key(), 1);
            g.fakeItem(st, rowRect.x() + 2, rowRect.y() + 1);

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
                MinecraftGuiDraw.drawPill(g, this.font, p, autoPill, "A", true, pillHov,
                        pillHov ? p.infoBgHover() : p.infoBg(), p.infoText(), p.infoText());
                textRight = autoPill.x() - 3;
            }
            Rect machineBtn = rawMachineBtn(rm, rowRect.x(), rowRect.y(), rowRect.w());
            if (machineBtn != null) {
                boolean btnHov = recipePickerKey == null && rawArea.contains(mouseX, mouseY) && machineBtn.contains(mouseX, mouseY);
                if (btnHov) {
                    hoveredRawMachineBtn = true;
                }
                MinecraftGuiDraw.drawPill(g, this.font, p, machineBtn, "+" + stepAlternatives.get(rm.key()).size(), false, btnHov,
                        btnHov ? p.infoBgHover() : p.infoBg(), btnHov ? p.infoText() : p.panelBorder(), p.infoText());
                textRight = machineBtn.x() - 3;
            }
            List<ChestColor> rowColors = TrackedChestState.getItemColors(config, rawServerId, rm.key());
            if (!rowColors.isEmpty()) {
                int pipCount = Math.min(rowColors.size(), 3);
                int swatchW = pipCount * 7 + 1;
                int sx = textRight - swatchW;
                int sy = rowRect.y() + 6;
                for (int pi = 0; pi < pipCount; pi++) {
                    ChestColor cc = rowColors.get(pi);
                    g.fill(sx + pi * 7, sy, sx + pi * 7 + 6, sy + 6, cc.uiArgb());
                    g.outline(sx + pi * 7, sy, 6, 6, cc.swatchBorderArgb());
                }
                textRight = sx - 2;
            }

            int nameMaxW = Math.max(18, textRight - (rowRect.x() + 20));
            String nm = this.font.plainSubstrByWidth(rm.displayName(), nameMaxW);
            int nameCol = rm.remaining() == 0 ? p.okColor() : (rm.automated() ? p.infoText() : p.textPrimary());
            g.text(this.font, nm, rowRect.x() + 20, rowRect.y() + 5, nameCol, p.textShadow());
            g.text(this.font, countStr, rowRect.x() + rowRect.w() - countW - 3, rowRect.y() + 5, countCol, p.textShadow());
        }
        g.disableScissor();

        // Right Column: Bottom-Up Batched Crafting Steps (incomplete first, DONE steps grouped at bottom)
        CraftStep hoveredStep = null;
        boolean hoveredAutoBtn = false;
        boolean hoveredAltBtn = false;
        int effMouseX = recipePickerKey == null ? mouseX : -1;
        int effMouseY = recipePickerKey == null ? mouseY : -1;
        if (orderedSteps.isEmpty()) {
            g.textWithWordWrap(this.font, Component.translatable("sfrecipes.planner.empty"),
                    stepArea.x() + 6, stepArea.y() + 8, stepArea.w() - 12, p.textMuted(), p.textShadow());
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
                StepRowLayout rowLay = layoutStepRow(rowRect, ord);
                boolean hov = stepArea.contains(effMouseX, effMouseY) && rowRect.contains(effMouseX, effMouseY);
                if (hov) {
                    hoveredStep = step;
                    MinecraftGuiDraw.drawCard(g, p, rowRect, p.slotHoverBg(), p.slotHoverBorder(), true);
                }

                // Checkbox [v] / [ ] (green = manual checkmark, aqua/info = auto-satisfied from stock)
                MinecraftGuiDraw.drawCheckbox(g, this.font, p, rowLay.cb(), step.completed(), isDone);

                // Quick Auto-Produced toggle [A]
                boolean autoHov = stepArea.contains(effMouseX, effMouseY) && rowLay.autoBtn().contains(effMouseX, effMouseY);
                if (autoHov) {
                    hoveredAutoBtn = true;
                }
                MinecraftGuiDraw.drawPill(g, this.font, p, rowLay.autoBtn(), "A", autoHov, autoHov,
                        autoHov ? p.infoBgHover() : p.slotBg(), autoHov ? p.infoText() : p.panelBorder(),
                        autoHov ? p.infoText() : p.textMuted());

                // Item icon
                ItemStack itemSt = iconForKey(step.itemKey());
                g.fakeItem(itemSt, rowRect.x() + 30, rowRect.y() + 2);

                int rightCol = isDone ? p.okColor() : p.warnColor();
                if (rowLay.altBtn() != null) {
                    boolean altHov = stepArea.contains(effMouseX, effMouseY) && rowLay.altBtn().contains(effMouseX, effMouseY);
                    if (altHov) {
                        hoveredAltBtn = true;
                    }
                    boolean activeAlt = rowLay.altOverridden();
                    int altBg = activeAlt ? (altHov ? p.slotHoverBg() : p.selectedBg()) : (altHov ? p.infoBgHover() : p.infoBg());
                    int altBorder = activeAlt ? p.selectedBorder() : (altHov ? p.infoText() : p.panelBorder());
                    int altFg = activeAlt ? p.accentText() : p.infoText();
                    MinecraftGuiDraw.drawPill(g, this.font, p, rowLay.altBtn(), rowLay.altLabel(), activeAlt, altHov, altBg, altBorder, altFg);
                }

                int nameX = rowRect.x() + 49;
                String stepTitle = ord.originalNumber() + ". " + step.displayName();
                g.text(this.font, this.font.plainSubstrByWidth(stepTitle, rowLay.maxNameW()), nameX, rowRect.y() + 6,
                        isDone ? p.textMuted() : p.textPrimary(), p.textShadow());
                g.text(this.font, rowLay.badgeLabel(), rowRect.x() + rowRect.w() - rowLay.badgeW() - 3, rowRect.y() + 6, rightCol, p.textShadow());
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
            g.text(this.font, this.font.plainSubstrByWidth(sb.toString(), boxW - 14), boxX + 7, footerY, p.textPrimary(), p.textShadow());
        } else {
            g.text(this.font, this.font.plainSubstrByWidth(Component.translatable("sfrecipes.planner.step_hint").getString(), boxW - 14),
                    boxX + 7, footerY, p.hintColor(), p.textShadow());
        }

        if (chestManagerOpen) {
            renderChestManagerPopup(g, p, mouseX, mouseY);
            return;
        }
        if (recipePickerKey != null) {
            renderRecipePickerPopup(g, p, mouseX, mouseY);
            return;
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
        } else if (hoveredRawMachineBtn && hoveredRaw != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredRaw.displayName()).withStyle(ChatFormatting.YELLOW),
                    Component.translatable(stepAlternatives.getOrDefault(hoveredRaw.key(), List.of()).stream()
                            .anyMatch(r -> CraftPlanner.VANILLA_CRAFTING.equals(r.recipeType()))
                            ? "sfrecipes.planner.vanilla_tool_tip" : "sfrecipes.planner.vanilla_btn_tip").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        } else if (hoveredRaw != null) {
            renderRawTooltip(g, hoveredRaw, mouseX, mouseY);
        } else if (hoveredAltBtn && hoveredStep != null) {
            List<RecipeDef> alts = stepAlternatives.getOrDefault(hoveredStep.itemKey(), List.of());
            RecipeTypeDef rt = index.getRecipeType(hoveredStep.recipeType());
            String machineName = rt != null ? rt.name() : hoveredStep.recipeType();
            int curIdx = findRecipeOptionIndex(hoveredStep.itemKey(), hoveredStep.recipe(), alts);
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredStep.displayName() + " [" + (curIdx + 1) + "/" + alts.size() + "]")
                            .withStyle(ChatFormatting.YELLOW),
                    Component.literal("Active: " + machineName + " (" + formatRecipeSummary(hoveredStep.recipe()) + ")")
                            .withStyle(ChatFormatting.WHITE),
                    Component.translatable("sfrecipes.planner.alt_btn_tip").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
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
            renderHeaderTooltips(g, mouseX, mouseY);
        }
    }

    private void renderProgressionView(
            GuiGraphicsExtractor g,
            Palette p,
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
        g.text(this.font, this.font.plainSubstrByWidth(summary, clearAllBtn.x() - (boxX + 8) - 6),
                boxX + 8, subY + 3, p.infoText(), p.textShadow());
        drawColoredButton(g, p, clearAllBtn, "Clear",
                (autoMilestones + customAuto) > 0 ? p.warnColor() : p.textMuted(), mouseX, mouseY);

        Rect area = progListRect();
        MinecraftGuiDraw.drawInsetPanel(g, p, area, p.headerBg(), p.slotBorder());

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
                MinecraftGuiDraw.drawCard(g, p, hdrRect, p.panelBg(), p.panelBorder(), false);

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
                g.text(this.font, this.font.plainSubstrByWidth(tierLabel, maxTitleW),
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
                    MinecraftGuiDraw.drawCard(g, p, cell, cellBg,
                            isAuto ? p.infoText() : (cellHov ? p.slotHoverBorder() : p.slotBorder()), isAuto || cellHov);

                    // Check indicator
                    Rect cb = new Rect(cell.x() + 3, cell.y() + 4, 10, 10);
                    MinecraftGuiDraw.drawCheckbox(g, this.font, p, cb, isAuto, false);

                    ItemStack st = iconForKey(key);
                    g.fakeItem(st, cell.x() + 15, cell.y() + 1);

                    String name = index.getDisplayName(key);
                    int nameX = cell.x() + 33;
                    int maxNameW = Math.max(16, cell.x() + cell.w() - nameX - 3);
                    g.text(this.font, this.font.plainSubstrByWidth(name, maxNameW),
                            nameX, cell.y() + 5, isAuto ? p.infoText() : p.textMuted(), p.textShadow());
                }
            }
            curY += blockH;
        }
        g.disableScissor();

        g.text(this.font, this.font.plainSubstrByWidth(Component.translatable("sfrecipes.planner.prog_hint").getString(), boxW - 14),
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
            renderHeaderTooltips(g, mouseX, mouseY);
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
            GuiGraphicsExtractor g,
            int mouseX,
            int mouseY
    ) {
        for (View v : View.values()) {
            if (tabRect(v).contains(mouseX, mouseY)) {
                g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable(v.tip)), mouseX, mouseY);
                return;
            }
        }
        if (view == View.PROGRESS) {
            if (progClearBtnRect().contains(mouseX, mouseY)) {
                g.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Clear all Auto-Produced Progression items")), mouseX, mouseY);
            }
            return;
        }
        if (view == View.AUTOMAKE) {
            return;
        }
        Rect chestBtn = chestBtnRect();
        Rect minerBtn = minerBtnRect();
        Rect autoCheckBtn = autoCheckBtnRect();
        if (hudModeBtnRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("sfrecipes.config.hud_mode.tooltip"),
                    Component.translatable(config.pinnedRecipeId != null && config.plannerHudVisible
                            ? "sfrecipes.planner.hud_unpin_tip" : "sfrecipes.planner.hud_btn_tip").withStyle(ChatFormatting.BLUE)
            ), mouseX, mouseY);
        } else if (clearBtnRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Clear active plan & hide HUD checklist")), mouseX, mouseY);
        } else if (resetBtnRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Reset completed step checkmarks")), mouseX, mouseY);
        } else if (invBtnRect().contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("sfrecipes.config.planner_inv.tooltip")), mouseX, mouseY);
        } else if (chestBtn.contains(mouseX, mouseY)) {
            String serverId = TrackedChestState.resolveServerId(this.minecraft);
            List<TrackedChestEntry> entries = TrackedChestState.entriesForServer(config, serverId);
            int activeCount = TrackedChestState.activeChestCount(config, serverId);
            if (entries.isEmpty()) {
                String kName = SlimefunRecipeViewerClient.TRACK_CHEST_KEY != null
                        ? SlimefunRecipeViewerClient.TRACK_CHEST_KEY.getTranslatedKeyMessage().getString()
                        : "K";
                g.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Tracked Chests: None").withStyle(ChatFormatting.YELLOW),
                        Component.literal("Open any chest and click '+ Track This Chest',").withStyle(ChatFormatting.GRAY),
                        Component.literal("or aim at a chest in-world and press [" + kName + "].").withStyle(ChatFormatting.GRAY),
                        Component.literal("Click to open Tracked Chests Info").withStyle(ChatFormatting.BLUE)
                ), mouseX, mouseY);
            } else {
                List<ClientTooltipComponent> lines = new ArrayList<>();
                lines.add(ChestColorUi.textLine(Component.literal("Tracked Chests (" + activeCount + "/" + entries.size() + " active)")
                        .withStyle(activeCount > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY)));
                long now = System.currentTimeMillis();
                int limit = Math.min(entries.size(), 5);
                for (int i = 0; i < limit; i++) {
                    TrackedChestEntry e = entries.get(i);
                    ChestTarget ct = TrackedChestState.targetFromEntry(e);
                    boolean active = config.plannerUseTrackedChest && e.enabled;
                    ChestColor col = TrackedChestState.getEntryColor(e);
                    String loc = col != null
                            ? col.displayName() + " Chest"
                            : (ct != null ? ct.shortCoords() : (e.x + ", " + e.y + ", " + e.z));
                    String syncAge = TrackedChestState.formatRelativeSyncAge(e.lastSyncMs, now);
                    lines.add(ChestColorUi.swatchLine(
                            Component.literal((active ? "[ON] " : "[OFF] ")
                                            + loc + " - " + TrackedChestState.totalItemCount(e)
                                            + " (" + syncAge + ")")
                                    .withStyle(active ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY),
                            col != null ? List.of(col) : List.of()));
                }
                if (entries.size() > limit) {
                    lines.add(ChestColorUi.textLine(Component.literal("+" + (entries.size() - limit) + " more chest(s)...")
                            .withStyle(ChatFormatting.GRAY)));
                }
                lines.addAll(networkSummary(config, serverId));
                lines.add(ChestColorUi.textLine(Component.literal("Combined: " + TrackedChestState.distinctTypeCount(config, serverId)
                                + " types (" + TrackedChestState.totalItemCount(config, serverId) + " items)")
                        .withStyle(ChatFormatting.GREEN)));
                lines.add(ChestColorUi.textLine(Component.literal("Left-Click: Open Chest Info & List  |  Right-Click: Toggle All ON/OFF")
                        .withStyle(ChatFormatting.BLUE)));
                ChestColorUi.showTooltip(g, this.font, lines, mouseX, mouseY);
            }
        } else if (minerBtn.contains(mouseX, mouseY)) {
            String srv = TrackedChestState.resolveServerId(this.minecraft);
            int total = MinerAreaState.entriesForServer(config, srv).size();
            NextSuggestion best = MinerAreaState.bestNextCenter(config, this.minecraft);
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal("Industrial Miner Areas (" + total + " recorded)")
                    .withStyle(ChatFormatting.YELLOW));
            lines.add(Component.literal("3D Overlay: " + (config.minerAreaOverlayEnabled ? "ON" : "OFF"))
                    .withStyle(config.minerAreaOverlayEnabled ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            if (best != null) {
                lines.add(Component.literal("Next " + best.diameter() + "x" + best.diameter()
                                + " Center: " + best.coordsText() + " (" + best.directionLabel() + ")")
                        .withStyle(ChatFormatting.GREEN));
            }
            lines.add(Component.literal("Left-Click: Open Miner Areas  |  Right-Click: Toggle Overlay")
                    .withStyle(ChatFormatting.BLUE));
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else if (autoCheckBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Step Checklist: " + (config.plannerAutoChecklist ? "Auto" : "Manual"))
                            .withStyle(config.plannerAutoChecklist ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                    Component.translatable(config.plannerAutoChecklist
                            ? "sfrecipes.planner.auto_check_on_tip"
                            : "sfrecipes.planner.auto_check_off_tip").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    private void appendChestStockLines(
            List<ClientTooltipComponent> lines,
            String serverId,
            String itemKey,
            boolean manualHint
    ) {
        List<ChestItemContribution> contribs = TrackedChestState.getItemContributions(config, serverId, itemKey);
        if (contribs.isEmpty()) {
            return;
        }
        int chestHave = 0;
        for (ChestItemContribution c : contribs) {
            chestHave += c.count();
        }
        List<ChestColor> allColors = TrackedChestState.getItemColors(config, serverId, itemKey);
        if (allColors.size() > 6) {
            allColors = allColors.subList(0, 6);
        }
        String suffix = manualHint ? " (Manual mode)" : "";
        ChestColor singleColor = contribs.size() == 1 ? TrackedChestState.getEntryColor(contribs.get(0).entry()) : null;
        if (singleColor != null) {
            lines.add(ChestColorUi.swatchLine(
                    Component.literal("In Tracked Chest (" + singleColor.displayName() + "): "
                                    + CraftPlanner.formatStacks(chestHave) + suffix)
                            .withStyle(ChatFormatting.AQUA),
                    List.of(singleColor)));
            return;
        }
        String hdr = contribs.size() > 1
                ? "In Tracked Chests (" + contribs.size() + "): "
                : "In Tracked Chest: ";
        lines.add(ChestColorUi.swatchLine(
                Component.literal(hdr + CraftPlanner.formatStacks(chestHave) + suffix).withStyle(ChatFormatting.AQUA),
                allColors));
        int shown = Math.min(contribs.size(), 3);
        for (int i = 0; i < shown; i++) {
            ChestItemContribution c = contribs.get(i);
            ChestColor cCol = TrackedChestState.getEntryColor(c.entry());
            if (cCol != null) {
                lines.add(ChestColorUi.swatchLine(
                        Component.literal("  - " + cCol.displayName() + " Chest: " + CraftPlanner.formatStacks(c.count()))
                                .withStyle(ChatFormatting.DARK_AQUA),
                        List.of(cCol)));
            } else {
                lines.add(ChestColorUi.textLine(
                        Component.literal("  - " + c.target().shortCoords() + ": " + CraftPlanner.formatStacks(c.count()))
                                .withStyle(ChatFormatting.DARK_AQUA)));
            }
        }
        if (contribs.size() > shown) {
            lines.add(ChestColorUi.textLine(
                    Component.literal("  - +" + (contribs.size() - shown) + " more chest(s)")
                            .withStyle(ChatFormatting.GRAY)));
        }
    }

    /** [planner-network] Baris "In Network" di tooltip, termasuk Fluffy Barrel yang ditandai. */
    private void appendNetworkLine(List<ClientTooltipComponent> lines, int have) {
        if (have > 0) {
            lines.add(ChestColorUi.textLine(Component.literal("In Network/Fluffy Barrels: " + CraftPlanner.formatStacks(have))
                    .withStyle(ChatFormatting.LIGHT_PURPLE)));
        }
    }

    private int networkHave(String serverId, String key) {
        return AutoMakeStations.plannerStock(config, serverId).getOrDefault(key, 0);
    }

    private static List<ClientTooltipComponent> networkSummary(ViewerConfig config, String serverId) {
        var grid = AutoMakeStations.newestGrid(config, serverId);
        if (grid == null) {
            return List.of();
        }
        return List.of(ChestColorUi.textLine(Component.literal((config.plannerUseTrackedChest ? "[ON] " : "[OFF] ")
                        + "Network Grid - " + grid.items.size() + " types ("
                        + TrackedChestState.formatRelativeSyncAge(grid.lastSyncMs, System.currentTimeMillis()) + ")")
                .withStyle(config.plannerUseTrackedChest ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_GRAY)));
    }

    private void renderRawTooltip(GuiGraphicsExtractor g, RawMaterial rm, int mx, int my) {
        List<ClientTooltipComponent> lines = new ArrayList<>();
        lines.add(ChestColorUi.textLine(Component.literal(rm.displayName()).withStyle(ChatFormatting.YELLOW)));
        if (rm.automated()) {
            lines.add(ChestColorUi.textLine(Component.literal("Auto-Produced (Progression)").withStyle(ChatFormatting.AQUA)));
        }
        lines.add(ChestColorUi.textLine(Component.literal("Total Needed: " + CraftPlanner.formatStacks(rm.totalNeeded()))
                .withStyle(ChatFormatting.WHITE)));
        String serverId = TrackedChestState.resolveServerId(this.minecraft);
        int chestHave = TrackedChestState.getActiveCount(config, serverId, rm.key());
        int netHave = networkHave(serverId, rm.key());
        if (plan.inventorySubtracted()) {
            if (chestHave > 0 || netHave > 0) {
                int invHave = config.plannerSubtractInventory ? PlannerState.getCachedInventoryCount(rm.key()) : 0;
                lines.add(ChestColorUi.textLine(Component.literal("In Inventory: " + CraftPlanner.formatStacks(invHave))
                        .withStyle(ChatFormatting.GREEN)));
                if (chestHave > 0) {
                    appendChestStockLines(lines, serverId, rm.key(), false);
                }
                appendNetworkLine(lines, netHave);
            } else {
                lines.add(ChestColorUi.textLine(Component.literal("In Inventory: " + CraftPlanner.formatStacks(rm.inInventory()))
                        .withStyle(ChatFormatting.GREEN)));
            }
            lines.add(ChestColorUi.textLine(Component.literal("Still Missing: " + CraftPlanner.formatStacks(rm.remaining()))
                    .withStyle(rm.remaining() == 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD)));
        }
        lines.add(ChestColorUi.textLine(Component.translatable("sfrecipes.tooltip.left_right").withStyle(ChatFormatting.BLUE)));
        if (rm.automated()) {
            lines.add(ChestColorUi.textLine(Component.literal("Click [A] or Shift+Click: Re-expand recipe")
                    .withStyle(ChatFormatting.AQUA)));
        }
        ChestColorUi.showTooltip(g, this.font, lines, mx, my);
    }

    private void renderStepTooltip(GuiGraphicsExtractor g, CraftStep step, int mx, int my) {
        List<ClientTooltipComponent> lines = new ArrayList<>();
        String batchSuffix = CraftPlanner.formatStackSuffix(step.toCraft());
        String batchLabel = batchSuffix.isEmpty()
                ? "Batch x" + step.toCraft()
                : "Batch x" + step.toCraft() + " | " + batchSuffix;
        lines.add(ChestColorUi.textLine(Component.literal(step.displayName() + "  (" + batchLabel + ")")
                .withStyle(ChatFormatting.AQUA)));
        RecipeTypeDef rt = index.getRecipeType(step.recipeType());
        lines.add(ChestColorUi.textLine(Component.literal("Machine: " + (rt != null ? rt.name() : step.recipeType()))
                .withStyle(ChatFormatting.GRAY)));
        lines.add(ChestColorUi.textLine(Component.literal("Total Needed: " + CraftPlanner.formatStacks(step.totalDemand()))
                .withStyle(ChatFormatting.WHITE)));
        String serverId = TrackedChestState.resolveServerId(this.minecraft);
        int chestHave = TrackedChestState.getActiveCount(config, serverId, step.itemKey());
        int netHave = networkHave(serverId, step.itemKey());
        if (step.usedFromInventory() > 0) {
            if (chestHave > 0 || netHave > 0) {
                int invHave = config.plannerSubtractInventory ? PlannerState.getCachedInventoryCount(step.itemKey()) : 0;
                lines.add(ChestColorUi.textLine(Component.literal("In Inventory: " + CraftPlanner.formatStacks(invHave))
                        .withStyle(ChatFormatting.GREEN)));
                if (chestHave > 0) {
                    appendChestStockLines(lines, serverId, step.itemKey(), false);
                }
                appendNetworkLine(lines, netHave);
            } else {
                lines.add(ChestColorUi.textLine(Component.literal("In Inventory: " + CraftPlanner.formatStacks(step.usedFromInventory()))
                        .withStyle(ChatFormatting.GREEN)));
            }
            lines.add(ChestColorUi.textLine(Component.literal("Still To Craft: " + CraftPlanner.formatStacks(step.toCraft()))
                    .withStyle(step.toCraft() == 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD)));
        } else if (chestHave > 0 && !config.plannerAutoChecklist) {
            appendChestStockLines(lines, serverId, step.itemKey(), true);
        }
        if (step.surplus() > 0) {
            lines.add(ChestColorUi.textLine(Component.literal("Crafts " + step.batches() + "x -> "
                            + CraftPlanner.formatStacks(step.produced())
                            + " (+" + CraftPlanner.formatStacks(step.surplus()) + " extra)")
                    .withStyle(ChatFormatting.GOLD)));
        }
        for (var e : step.stepIngredients().entrySet()) {
            List<ChestColor> ingColors = TrackedChestState.getItemColors(config, serverId, e.getKey());
            if (ingColors.size() > 6) {
                ingColors = ingColors.subList(0, 6);
            }
            lines.add(ChestColorUi.swatchLine(
                    Component.literal("  - " + CraftPlanner.formatStacks(e.getValue()) + " " + index.getDisplayName(e.getKey()))
                            .withStyle(ChatFormatting.GRAY),
                    ingColors));
        }
        List<RecipeDef> stepAlts = stepAlternatives.get(step.itemKey());
        if (stepAlts != null && stepAlts.size() > 1) {
            int altIdx = findRecipeOptionIndex(step.itemKey(), step.recipe(), stepAlts);
            lines.add(ChestColorUi.textLine(Component.literal("Alternatives [" + (altIdx + 1) + "/" + stepAlts.size()
                            + "]: Click pill to change recipe")
                    .withStyle(ChatFormatting.GOLD)));
        }
        lines.add(ChestColorUi.textLine(Component.literal("Click row: View 3x3 Recipe | [v]: Done | [A]: Auto")
                .withStyle(ChatFormatting.BLUE)));
        ChestColorUi.showTooltip(g, this.font, lines, mx, my);
    }

    private StepRowLayout layoutStepRow(Rect rowRect, OrderedStep ord) {
        CraftStep step = ord.step();
        boolean isDone = ord.done();
        Rect cb = new Rect(rowRect.x() + 2, rowRect.y() + 4, 12, 12);
        Rect autoBtn = new Rect(rowRect.x() + 16, rowRect.y() + 4, 12, 12);

        List<RecipeDef> alts = stepAlternatives.get(step.itemKey());
        boolean hasAlts = alts != null;
        int altIdx = hasAlts ? findRecipeOptionIndex(step.itemKey(), step.recipe(), alts) : 0;
        boolean overridden = hasAlts && PlannerState.getPreferredRecipeId(config, step.itemKey()) != null;
        String altLabel = hasAlts ? ((altIdx + 1) + "/" + alts.size()) : "";
        int altW = hasAlts ? Math.max(20, this.font.width(altLabel) + 6) : 0;
        int reservedRight = hasAlts ? (altW + 6) : 0;

        String compactBadge = CraftPlanner.formatStepBadge(step, isDone, false);
        String fullBadge = CraftPlanner.formatStepBadge(step, isDone, true);
        // [planner-rapi] rincian stack hanya kalau nama langkahnya tetap utuh; rinciannya selalu ada di tooltip
        int titleW = this.font.width(ord.originalNumber() + ". " + step.displayName());
        String rightBadge = (!isDone && rowRect.w() - 57 - reservedRight - this.font.width(fullBadge) >= titleW)
                ? fullBadge
                : compactBadge;
        int badgeW = this.font.width(rightBadge);
        Rect altBtn = hasAlts
                ? new Rect(rowRect.x() + rowRect.w() - badgeW - 6 - altW, rowRect.y() + 4, altW, 12)
                : null;
        int nameX = rowRect.x() + 49;
        int rightBoundary = altBtn != null ? (altBtn.x() - 4) : (rowRect.x() + rowRect.w() - badgeW - 5);
        int maxNameW = Math.max(20, rightBoundary - nameX);
        return new StepRowLayout(cb, autoBtn, altBtn, altLabel, altIdx, overridden, rightBadge, badgeW, maxNameW);
    }

    private int findRecipeOptionIndex(String itemKey, RecipeDef active, List<RecipeDef> alts) {
        if (alts == null || alts.isEmpty()) {
            return 0;
        }
        String targetId = active != null ? active.id() : PlannerState.getPreferredRecipeId(config, itemKey);
        if (targetId != null) {
            for (int i = 0; i < alts.size(); i++) {
                if (targetId.equals(alts.get(i).id())) {
                    return i;
                }
            }
        }
        return 0;
    }

    private static Map<String, Integer> aggregatedIngredients(RecipeDef r) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (r == null || r.grid() == null) {
            return counts;
        }
        for (SlotIngredient s : r.grid()) {
            if (s != null && s.id() != null && !s.id().isEmpty()) {
                counts.merge(s.id(), Math.max(1, s.count()), (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
            }
        }
        return counts;
    }

    private String formatRecipeSummary(RecipeDef r) {
        if (r == null) {
            return "";
        }
        Map<String, Integer> ings = aggregatedIngredients(r);
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (var e : ings.entrySet()) {
            if (!first) {
                sb.append(" + ");
            }
            first = false;
            sb.append(e.getValue()).append("x ").append(index.getDisplayName(e.getKey()));
        }
        int outCount = r.output() != null ? Math.max(1, r.output().count()) : 1;
        sb.append(" -> ").append(outCount).append("x");
        return sb.toString();
    }

    private Rect pickerRect() {
        int pw = Math.min(boxW - 18, 326);
        int maxListH = Math.max(PICKER_ROW_H * 2, boxH - 64);
        int contentH = Math.max(1, recipePickerOptions.size()) * PICKER_ROW_H + 4;
        int listH = Math.min(maxListH, contentH);
        int ph = listH + 48;
        int px = boxX + (boxW - pw) / 2;
        int py = boxY + (boxH - ph) / 2;
        return new Rect(px, py, pw, ph);
    }

    private Rect pickerListRect(Rect pop) {
        return new Rect(pop.x() + 6, pop.y() + 26, pop.w() - 12, pop.h() - 44);
    }

    private Rect pickerCloseBtnRect(Rect pop) {
        return new Rect(pop.x() + pop.w() - 20, pop.y() + 7, 14, 14);
    }

    private Rect pickerResetBtnRect(Rect pop) {
        return new Rect(pop.x() + pop.w() - 66, pop.y() + 7, 44, 14);
    }

    private boolean isRawInPlan(String itemKey) {
        return plan != null && plan.rawMaterials().stream().anyMatch(rm -> rm.key().equals(itemKey));
    }

    /** [planner-vanilla] "+N" button of a vanilla raw material: N machine recipes to choose from; null without any. */
    private Rect rawMachineBtn(RawMaterial rm, int rowX, int rowY, int rowW) {
        List<RecipeDef> alts = stepAlternatives.get(rm.key());
        if (alts == null) {
            return null;
        }
        int countW = this.font.width(rm.remaining() == 0 ? "OK" : PlannerState.compactQty(rm.remaining()));
        int w = this.font.width("+" + alts.size()) + 6;
        return new Rect(rowX + rowW - countW - 6 - w, rowY + 3, w, 12);
    }

    private void openRecipePicker(String itemKey) {
        List<RecipeDef> opts = stepAlternatives.get(itemKey);
        if (opts == null) {
            closeRecipePicker();
            return;
        }
        this.recipePickerKey = itemKey;
        this.recipePickerOptions = opts;
        this.recipePickerScroll = 0;
    }

    private void closeRecipePicker() {
        this.recipePickerKey = null;
        this.recipePickerOptions = List.of();
        this.recipePickerScroll = 0;
    }

    private void applyRecipeSelection(String itemKey, RecipeDef chosen, boolean closePopup) {
        if (itemKey == null || chosen == null) {
            return;
        }
        List<RecipeDef> opts = stepAlternatives.get(itemKey);
        String nextId = (opts != null && !opts.isEmpty() && chosen.id().equals(opts.get(0).id()) && !CraftPlanner.isVanilla(itemKey))
                ? null
                : chosen.id();
        PlannerState.setPreferredRecipe(config, itemKey, nextId, true);
        if (closePopup) {
            closeRecipePicker();
        }
        recomputePlan();
    }

    private void cycleAlternativeRecipe(String itemKey) {
        List<RecipeDef> opts = stepAlternatives.get(itemKey);
        if (opts == null || opts.size() <= 1) {
            return;
        }
        RecipeDef active = null;
        if (plan != null) {
            for (CraftStep s : plan.steps()) {
                if (itemKey.equals(s.itemKey())) {
                    active = s.recipe();
                    break;
                }
            }
        }
        int cur = findRecipeOptionIndex(itemKey, active, opts);
        RecipeDef next = opts.get((cur + 1) % opts.size());
        applyRecipeSelection(itemKey, next, false);
    }

    private void renderRecipePickerPopup(GuiGraphicsExtractor g, Palette p, int mouseX, int mouseY) {
        g.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0x80000000);
        Rect pop = pickerRect();
        Rect hdr = new Rect(pop.x() + 4, pop.y() + 4, pop.w() - 8, 22);
        ItemPanelsRenderer.drawPanelBox(g, p, pop, hdr);

        Rect closeBtn = pickerCloseBtnRect(pop);
        Rect resetBtn = pickerResetBtnRect(pop);
        boolean isOverridden = PlannerState.getPreferredRecipeId(config, recipePickerKey) != null;
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, closeBtn, "x", mouseX, mouseY);
        drawColoredButton(g, p, resetBtn, Component.translatable("sfrecipes.planner.picker_default").getString(),
                isOverridden ? p.warnColor() : p.textMuted(), mouseX, mouseY);

        String popTitle = Component.translatable("sfrecipes.planner.picker_title", index.getDisplayName(recipePickerKey)).getString();
        int maxTitleW = Math.max(30, resetBtn.x() - (pop.x() + 8) - 4);
        g.text(this.font, this.font.plainSubstrByWidth(popTitle, maxTitleW), pop.x() + 8, pop.y() + 10, p.textPrimary(), p.textShadow());

        Rect listArea = pickerListRect(pop);
        MinecraftGuiDraw.drawInsetPanel(g, p, listArea, p.headerBg(), p.slotBorder());

        String activeId = PlannerState.getPreferredRecipeId(config, recipePickerKey);
        if (activeId == null && !recipePickerOptions.isEmpty() && !isRawInPlan(recipePickerKey)) {
            activeId = recipePickerOptions.get(0).id();
        }
        RecipeDef hoveredOpt = null;
        int hoveredOptIdx = -1;

        g.enableScissor(listArea.x() + 1, listArea.y() + 1, listArea.x() + listArea.w() - 1, listArea.y() + listArea.h() - 1);
        for (int i = 0; i < recipePickerOptions.size(); i++) {
            RecipeDef rec = recipePickerOptions.get(i);
            int ry = listArea.y() + 2 + i * PICKER_ROW_H - recipePickerScroll;
            if (ry + PICKER_ROW_H < listArea.y() || ry > listArea.y() + listArea.h()) {
                continue;
            }
            Rect rowRect = new Rect(listArea.x() + 2, ry, listArea.w() - 4, PICKER_ROW_H - 2);
            boolean selected = rec.id() != null && rec.id().equals(activeId);
            boolean hov = listArea.contains(mouseX, mouseY) && rowRect.contains(mouseX, mouseY);
            if (hov) {
                hoveredOpt = rec;
                hoveredOptIdx = i;
            }
            int cardBg = selected ? p.selectedBg() : (hov ? p.slotHoverBg() : p.slotBg());
            int cardBorder = selected ? p.selectedBorder() : (hov ? p.slotHoverBorder() : p.panelBorder());
            MinecraftGuiDraw.drawCard(g, p, rowRect, cardBg, cardBorder, selected || hov);

            Rect cb = new Rect(rowRect.x() + 4, rowRect.y() + 5, 11, 11);
            MinecraftGuiDraw.drawCheckbox(g, this.font, p, cb, selected, false);

            RecipeTypeDef rt = index.getRecipeType(rec.recipeType());
            ItemStack machineSt = stackFactory.getStackForIcon(rt != null ? rt.icon() : null);
            g.fakeItem(machineSt, rowRect.x() + 18, rowRect.y() + 3);

            String machineName = rt != null ? rt.name() : rec.recipeType();
            int machineMaxW = Math.min(82, Math.max(48, rowRect.w() / 3));
            g.text(this.font, this.font.plainSubstrByWidth(machineName, machineMaxW), rowRect.x() + 36, rowRect.y() + 7,
                    selected ? p.accentText() : p.textPrimary(), p.textShadow());

            // Right-aligned output icon + count ("-> [out] xN")
            int outCount = rec.output() != null ? Math.max(1, rec.output().count()) : 1;
            String outStr = "x" + outCount;
            int outStrW = this.font.width(outStr);
            int outRightX = rowRect.x() + rowRect.w() - 4 - outStrW;
            int outIconX = outRightX - 18;
            g.fakeItem(iconForKey(recipePickerKey), outIconX, rowRect.y() + 3);
            g.text(this.font, outStr, outRightX, rowRect.y() + 7, p.okColor(), p.textShadow());
            g.text(this.font, "->", outIconX - 13, rowRect.y() + 7, p.textMuted(), p.textShadow());

            // Compact visual ingredients between machine name and arrow
            int ingX = rowRect.x() + 36 + machineMaxW + 6;
            int ingLimitX = outIconX - 18;
            for (var e : aggregatedIngredients(rec).entrySet()) {
                String qStr = "x" + e.getValue();
                int entryW = 16 + this.font.width(qStr) + 5;
                if (ingX + entryW > ingLimitX) {
                    if (ingX + 10 <= ingLimitX) {
                        g.text(this.font, "..", ingX, rowRect.y() + 7, p.textMuted(), p.textShadow());
                    }
                    break;
                }
                g.fakeItem(iconForKey(e.getKey()), ingX, rowRect.y() + 3);
                g.text(this.font, qStr, ingX + 17, rowRect.y() + 7, p.warnColor(), p.textShadow());
                ingX += entryW;
            }
        }
        g.disableScissor();

        String hint = Component.translatable("sfrecipes.planner.picker_hint").getString();
        g.text(this.font, this.font.plainSubstrByWidth(hint, pop.w() - 14), pop.x() + 7, pop.y() + pop.h() - 13, p.hintColor(), p.textShadow());

        if (hoveredOpt != null) {
            RecipeTypeDef rt = index.getRecipeType(hoveredOpt.recipeType());
            String mName = rt != null ? rt.name() : hoveredOpt.recipeType();
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal(mName + (hoveredOptIdx == 0 ? " [Default]" : ""))
                    .withStyle(hoveredOptIdx == 0 ? ChatFormatting.YELLOW : ChatFormatting.AQUA));
            for (var e : aggregatedIngredients(hoveredOpt).entrySet()) {
                lines.add(Component.literal("  " + CraftPlanner.formatStacks(e.getValue()) + " " + index.getDisplayName(e.getKey()))
                        .withStyle(ChatFormatting.GRAY));
            }
            int outCount = hoveredOpt.output() != null ? Math.max(1, hoveredOpt.output().count()) : 1;
            lines.add(Component.literal("Produces: " + outCount + "x " + index.getDisplayName(recipePickerKey))
                    .withStyle(ChatFormatting.GREEN));
            lines.add(Component.literal("Click to select this recipe").withStyle(ChatFormatting.BLUE));
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else if (resetBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.literal("Reset to default recipe")), mouseX, mouseY);
        } else if (closeBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.translatable("sfrecipes.viewer.close")), mouseX, mouseY);
        }
    }

    private Rect chestManagerRect() {
        String serverId = TrackedChestState.resolveServerId(this.minecraft);
        List<TrackedChestEntry> entries = TrackedChestState.entriesForServer(config, serverId);
        int pw = Math.min(boxW - 14, 344);
        int visibleRows = Math.max(2, Math.min(6, entries.size()));
        int ph = Math.min(boxH - 18, visibleRows * CHEST_ROW_H + 54);
        int px = boxX + (boxW - pw) / 2;
        int py = boxY + (boxH - ph) / 2;
        return new Rect(px, py, pw, ph);
    }

    private Rect chestManagerCloseRect(Rect pop) {
        return new Rect(pop.x() + pop.w() - 20, pop.y() + 7, 14, 14);
    }

    private Rect chestManagerClearRect(Rect pop) {
        return new Rect(pop.x() + pop.w() - 68, pop.y() + 7, 46, 14);
    }

    private Rect chestManagerGlobalRect(Rect pop) {
        return new Rect(pop.x() + pop.w() - 122, pop.y() + 7, 52, 14);
    }

    private ItemStack chestBlockIcon(String label) {
        if (label != null) {
            String low = label.toLowerCase();
            if (low.contains("barrel")) {
                return stackFactory.getStackForVanilla("minecraft:barrel", 1);
            }
            if (low.contains("ender")) {
                return stackFactory.getStackForVanilla("minecraft:ender_chest", 1);
            }
            if (low.contains("shulker")) {
                return stackFactory.getStackForVanilla("minecraft:shulker_box", 1);
            }
        }
        return stackFactory.getStackForVanilla("minecraft:chest", 1);
    }

    private void renderChestManagerPopup(GuiGraphicsExtractor g, Palette p, int mouseX, int mouseY) {
        g.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0x80000000);
        Rect pop = chestManagerRect();
        Rect hdr = new Rect(pop.x() + 4, pop.y() + 4, pop.w() - 8, 22);
        ItemPanelsRenderer.drawPanelBox(g, p, pop, hdr);

        String serverId = TrackedChestState.resolveServerId(this.minecraft);
        List<TrackedChestEntry> entries = TrackedChestState.entriesForServer(config, serverId);
        int activeCount = TrackedChestState.activeChestCount(config, serverId);
        if (colorPickerEntry != null && !entries.contains(colorPickerEntry)) {
            colorPickerEntry = null;
            colorPickerRect = null;
        }
        boolean allowTip = colorPickerEntry == null;
        int effX = allowTip ? mouseX : -1;
        int effY = allowTip ? mouseY : -1;

        Rect closeBtn = chestManagerCloseRect(pop);
        Rect clearBtn = chestManagerClearRect(pop);
        Rect globalBtn = chestManagerGlobalRect(pop);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, closeBtn, "x", effX, effY);
        drawColoredButton(g, p, clearBtn, Component.translatable("sfrecipes.chest.clear_all").getString(),
                entries.isEmpty() ? p.textMuted() : p.dangerText(), effX, effY);
        drawColoredButton(g, p, globalBtn,
                config.plannerUseTrackedChest ? "Use: ON" : "Use: OFF",
                config.plannerUseTrackedChest ? p.okColor() : p.textMuted(), effX, effY);

        String popTitle = Component.translatable("sfrecipes.chest.manager_title", activeCount, entries.size()).getString();
        int maxTitleW = Math.max(36, globalBtn.x() - (pop.x() + 8) - 4);
        g.text(this.font, this.font.plainSubstrByWidth(popTitle, maxTitleW), pop.x() + 8, pop.y() + 10, p.textPrimary(), p.textShadow());

        Rect listArea = pickerListRect(pop);
        MinecraftGuiDraw.drawInsetPanel(g, p, listArea, p.headerBg(), p.slotBorder());

        TrackedChestEntry hoveredEntry = null;
        int hoveredIdx = -1;
        boolean hoveredCb = false;
        boolean hoveredColor = false;
        boolean hoveredRm = false;
        Rect colorPickerAnchor = null;
        long now = System.currentTimeMillis();

        if (entries.isEmpty()) {
            String kName = SlimefunRecipeViewerClient.TRACK_CHEST_KEY != null
                    ? SlimefunRecipeViewerClient.TRACK_CHEST_KEY.getTranslatedKeyMessage().getString()
                    : "K";
            g.textWithWordWrap(this.font,
                    Component.translatable("sfrecipes.chest.manager_empty", kName),
                    listArea.x() + 8, listArea.y() + 10, listArea.w() - 16, p.textMuted(), p.textShadow());
        } else {
            g.enableScissor(listArea.x() + 1, listArea.y() + 1, listArea.x() + listArea.w() - 1, listArea.y() + listArea.h() - 1);
            for (int i = 0; i < entries.size(); i++) {
                TrackedChestEntry e = entries.get(i);
                int ry = listArea.y() + 2 + i * CHEST_ROW_H - chestManagerScroll;
                if (ry + CHEST_ROW_H < listArea.y() || ry > listArea.y() + listArea.h()) {
                    continue;
                }
                Rect rowRect = new Rect(listArea.x() + 2, ry, listArea.w() - 4, CHEST_ROW_H - 3);
                boolean active = config.plannerUseTrackedChest && e.enabled;
                boolean hov = allowTip && listArea.contains(mouseX, mouseY) && rowRect.contains(mouseX, mouseY);
                Rect cbRect = new Rect(rowRect.x() + 4, rowRect.y() + 10, 11, 11);
                Rect rmRect = new Rect(rowRect.x() + rowRect.w() - 15, rowRect.y() + 9, 12, 13);
                Rect colorRect = new Rect(rmRect.x() - 16, rowRect.y() + 9, 14, 13);
                if (e == colorPickerEntry) {
                    colorPickerAnchor = colorRect;
                }
                if (hov) {
                    hoveredEntry = e;
                    hoveredIdx = i;
                    hoveredCb = cbRect.contains(mouseX, mouseY);
                    hoveredColor = colorRect.contains(mouseX, mouseY);
                    hoveredRm = rmRect.contains(mouseX, mouseY);
                }

                int cardBg = active ? (hov ? p.slotHoverBg() : p.slotBg()) : p.headerBg();
                int cardBorder = active ? (hov ? p.selectedBorder() : p.panelBorder()) : p.slotBorder();
                MinecraftGuiDraw.drawCard(g, p, rowRect, cardBg, cardBorder, active && hov);

                MinecraftGuiDraw.drawCheckbox(g, this.font, p, cbRect, e.enabled, hoveredCb);
                g.fakeItem(chestBlockIcon(e.label), rowRect.x() + 18, rowRect.y() + 7);

                ChestTarget ct = TrackedChestState.targetFromEntry(e);
                ChestColor rowCol = TrackedChestState.getEntryColor(e);
                String namePart = "#" + (i + 1)
                        + (rowCol != null ? " [" + rowCol.displayName() + "] " : " ")
                        + (ct != null ? ct.displayNameWithDim() : "Chest");
                int itemsTotal = TrackedChestState.totalItemCount(e);
                int typesTotal = TrackedChestState.distinctTypeCount(e);
                String rightBadge = itemsTotal + " items (" + typesTotal + "t)";
                int badgeW = this.font.width(rightBadge);
                int textX = rowRect.x() + 38;
                int maxTopW = Math.max(24, colorRect.x() - 6 - badgeW - textX);
                g.text(this.font, this.font.plainSubstrByWidth(namePart, maxTopW), textX, rowRect.y() + 4,
                        active ? p.textPrimary() : p.textMuted(), p.textShadow());
                g.text(this.font, rightBadge, colorRect.x() - 4 - badgeW, rowRect.y() + 4,
                        active ? p.infoText() : p.textMuted(), p.textShadow());

                // Bottom row: coordinates + sync age on left, top 3 item preview icons on right
                List<Map.Entry<String, Integer>> top = TrackedChestState.topItems(e, 3);
                int previewW = top.size() * 17;
                String coordsStr = ct != null ? ct.coordsText() : (e.x + ", " + e.y + ", " + e.z);
                if (e.hasPair) {
                    coordsStr += " & " + e.x2 + "," + e.z2;
                }
                String syncAge = TrackedChestState.formatRelativeSyncAge(e.lastSyncMs, now);
                String subLine = "(" + coordsStr + ") | " + syncAge;
                int maxSubW = Math.max(24, colorRect.x() - 6 - previewW - textX);
                g.text(this.font, this.font.plainSubstrByWidth(subLine, maxSubW), textX, rowRect.y() + 17,
                        active ? p.textMuted() : p.hintColor(), p.textShadow());

                int iconStartX = colorRect.x() - 4 - previewW;
                for (int pi = 0; pi < top.size(); pi++) {
                    g.fakeItem(iconForKey(top.get(pi).getKey()), iconStartX + pi * 17, rowRect.y() + 13);
                }

                ChestColorUi.drawSwatchButton(g, this.font, p, colorRect, rowCol, effX, effY);
                ItemPanelsRenderer.drawCenteredLabel(g, this.font, "x", rmRect.x() + 6, rmRect.y() + 3,
                        hoveredRm ? p.dangerText() : p.textMuted(), p.textShadow());
            }
            g.disableScissor();
        }

        String hint = Component.translatable("sfrecipes.chest.manager_hint").getString();
        g.text(this.font, this.font.plainSubstrByWidth(hint, pop.w() - 14), pop.x() + 7, pop.y() + pop.h() - 13, p.hintColor(), p.textShadow());

        if (colorPickerEntry != null && colorPickerAnchor != null) {
            colorPickerRect = ChestColorUi.computePalettePopupRect(
                    colorPickerAnchor.x(), colorPickerAnchor.y(), colorPickerAnchor.h(), this.width, this.height);
            ChestColorUi.renderPalettePopup(g, this.font, p, colorPickerRect,
                    TrackedChestState.getEntryColor(colorPickerEntry), mouseX, mouseY);
            return;
        }
        colorPickerEntry = null;
        colorPickerRect = null;

        if (hoveredRm) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.literal("Remove this chest from Tracked Chests").withStyle(ChatFormatting.RED)),
                    mouseX, mouseY);
        } else if (hoveredColor && hoveredEntry != null) {
            ChestColor curCol = TrackedChestState.getEntryColor(hoveredEntry);
            List<ClientTooltipComponent> tips = new ArrayList<>();
            tips.add(ChestColorUi.swatchLine(
                    Component.literal("Chest Color: " + (curCol != null ? curCol.displayName() : "Default"))
                            .withStyle(ChatFormatting.YELLOW),
                    curCol != null ? List.of(curCol) : List.of()));
            tips.add(ChestColorUi.textLine(Component.literal("Left-Click: Pick from 16 colors | Right-Click: Cycle")
                    .withStyle(ChatFormatting.GRAY)));
            ChestColorUi.showTooltip(g, this.font, tips, mouseX, mouseY);
        } else if (hoveredCb && hoveredEntry != null) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.literal(hoveredEntry.enabled ? "Click to pause this chest" : "Click to activate this chest")
                            .withStyle(ChatFormatting.AQUA)),
                    mouseX, mouseY);
        } else if (hoveredEntry != null) {
            ChestTarget ct = TrackedChestState.targetFromEntry(hoveredEntry);
            boolean active = config.plannerUseTrackedChest && hoveredEntry.enabled;
            ChestColor hovCol = TrackedChestState.getEntryColor(hoveredEntry);
            List<ClientTooltipComponent> lines = new ArrayList<>();
            lines.add(ChestColorUi.swatchLine(
                    Component.literal("#" + (hoveredIdx + 1)
                                    + (hovCol != null ? " [" + hovCol.displayName() + "] " : " ")
                                    + (ct != null ? ct.displayNameWithDim() : "Chest")
                                    + (active ? " [ACTIVE]" : " [PAUSED]"))
                            .withStyle(active ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                    hovCol != null ? List.of(hovCol) : List.of()));
            if (ct != null) {
                String posLine = "Coords: " + ct.coordsText()
                        + (ct.hasPair() ? " + (" + ct.x2() + ", " + ct.y2() + ", " + ct.z2() + ")" : "");
                lines.add(ChestColorUi.textLine(Component.literal(posLine).withStyle(ChatFormatting.WHITE)));
            }
            String age = TrackedChestState.formatRelativeSyncAge(hoveredEntry.lastSyncMs, now);
            lines.add(ChestColorUi.textLine(Component.literal("Synced: " + age + " | "
                            + TrackedChestState.distinctTypeCount(hoveredEntry) + " types ("
                            + TrackedChestState.totalItemCount(hoveredEntry) + " items)")
                    .withStyle(ChatFormatting.GRAY)));
            List<Map.Entry<String, Integer>> top = TrackedChestState.topItems(hoveredEntry, 8);
            if (top.isEmpty()) {
                lines.add(ChestColorUi.textLine(Component.literal("  (Empty or not yet synced — open chest in-world)")
                        .withStyle(ChatFormatting.DARK_GRAY)));
            } else {
                lines.add(ChestColorUi.textLine(Component.literal("Top Items:").withStyle(ChatFormatting.YELLOW)));
                for (Map.Entry<String, Integer> item : top) {
                    lines.add(ChestColorUi.textLine(Component.literal("  - " + CraftPlanner.formatStacks(item.getValue()) + " "
                                    + index.getDisplayName(item.getKey()))
                            .withStyle(ChatFormatting.WHITE)));
                }
                int extraTypes = TrackedChestState.distinctTypeCount(hoveredEntry) - top.size();
                if (extraTypes > 0) {
                    lines.add(ChestColorUi.textLine(Component.literal("  +" + extraTypes + " more item type(s)...")
                            .withStyle(ChatFormatting.GRAY)));
                }
            }
            ChestColorUi.showTooltip(g, this.font, lines, mouseX, mouseY);
        } else if (clearBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.literal("Clear all tracked chests for this server").withStyle(ChatFormatting.RED)),
                    mouseX, mouseY);
        } else if (globalBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.literal("Toggle using ALL tracked chests in Planner totals").withStyle(ChatFormatting.AQUA)),
                    mouseX, mouseY);
        } else if (closeBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.translatable("sfrecipes.viewer.close")), mouseX, mouseY);
        }
    }

    private void markDirtyForEntry(TrackedChestEntry entry) {
        if (this.minecraft == null || entry == null) {
            return;
        }
        ChestTarget ct = TrackedChestState.targetFromEntry(entry);
        if (ct != null) {
            ColoredChestRenderer.markChestSectionDirty(this.minecraft, ct);
        }
    }

    private boolean handleChestManagerClick(double mx, double my, int btn) {
        if (colorPickerEntry != null && colorPickerRect != null) {
            ChestColorUi.PaletteHit hit = ChestColorUi.handlePaletteClick(colorPickerRect, mx, my);
            if (hit.action() == ChestColorUi.HitAction.COLOR) {
                if (hit.color() != null) {
                    TrackedChestState.setEntryColor(config, colorPickerEntry, hit.color(), true);
                    markDirtyForEntry(colorPickerEntry);
                    colorPickerEntry = null;
                    colorPickerRect = null;
                }
                return true;
            }
            if (hit.action() == ChestColorUi.HitAction.CLEAR) {
                TrackedChestState.setEntryColor(config, colorPickerEntry, null, true);
                markDirtyForEntry(colorPickerEntry);
                colorPickerEntry = null;
                colorPickerRect = null;
                return true;
            }
            colorPickerEntry = null;
            colorPickerRect = null;
            return true;
        }
        Rect pop = chestManagerRect();
        if (!pop.contains(mx, my) || chestManagerCloseRect(pop).contains(mx, my)) {
            chestManagerOpen = false;
            colorPickerEntry = null;
            colorPickerRect = null;
            return true;
        }
        String serverId = TrackedChestState.resolveServerId(this.minecraft);
        if (chestManagerGlobalRect(pop).contains(mx, my)) {
            config.plannerUseTrackedChest = !config.plannerUseTrackedChest;
            config.saveDefault();
            PlannerState.markDirty();
            recomputePlan();
            return true;
        }
        if (chestManagerClearRect(pop).contains(mx, my)) {
            List<TrackedChestEntry> prevEntries = new ArrayList<>(TrackedChestState.entriesForServer(config, serverId));
            TrackedChestState.clearAllTrackedChests(config, serverId, true);
            for (TrackedChestEntry oldEntry : prevEntries) {
                if (TrackedChestState.getEntryColor(oldEntry) != null) {
                    markDirtyForEntry(oldEntry);
                }
            }
            colorPickerEntry = null;
            colorPickerRect = null;
            chestManagerScroll = 0;
            recomputePlan();
            return true;
        }
        Rect listArea = pickerListRect(pop);
        if (listArea.contains(mx, my)) {
            List<TrackedChestEntry> entries = TrackedChestState.entriesForServer(config, serverId);
            for (int i = 0; i < entries.size(); i++) {
                int ry = listArea.y() + 2 + i * CHEST_ROW_H - chestManagerScroll;
                Rect rowRect = new Rect(listArea.x() + 2, ry, listArea.w() - 4, CHEST_ROW_H - 3);
                if (!rowRect.contains(mx, my)) {
                    continue;
                }
                TrackedChestEntry entry = entries.get(i);
                Rect rmRect = new Rect(rowRect.x() + rowRect.w() - 15, rowRect.y() + 9, 12, 13);
                Rect colorRect = new Rect(rmRect.x() - 16, rowRect.y() + 9, 14, 13);
                if (colorRect.contains(mx, my)) {
                    if (btn == 1) {
                        ChestColor next = ChestColor.cycleNext(TrackedChestState.getEntryColor(entry));
                        TrackedChestState.setEntryColor(config, entry, next, true);
                        markDirtyForEntry(entry);
                        colorPickerEntry = null;
                        colorPickerRect = null;
                    } else {
                        colorPickerEntry = (colorPickerEntry == entry) ? null : entry;
                        colorPickerRect = null;
                    }
                    return true;
                }
                if (rmRect.contains(mx, my) || btn == 1 || btn == 2) {
                    TrackedChestState.removeEntry(config, entry, true);
                    markDirtyForEntry(entry);
                    int maxScroll = Math.max(0, (entries.size() - 1) * CHEST_ROW_H + 4 - listArea.h());
                    chestManagerScroll = Math.min(chestManagerScroll, maxScroll);
                } else {
                    TrackedChestState.toggleEntryEnabled(config, entry, true);
                }
                recomputePlan();
                return true;
            }
        }
        return true;
    }

    private boolean handleRecipePickerClick(double mx, double my, int btn) {
        Rect pop = pickerRect();
        if (!pop.contains(mx, my) || pickerCloseBtnRect(pop).contains(mx, my)) {
            closeRecipePicker();
            return true;
        }
        if (pickerResetBtnRect(pop).contains(mx, my)) {
            PlannerState.setPreferredRecipe(config, recipePickerKey, null, true);
            closeRecipePicker();
            recomputePlan();
            return true;
        }
        Rect listArea = pickerListRect(pop);
        if (listArea.contains(mx, my)) {
            for (int i = 0; i < recipePickerOptions.size(); i++) {
                int ry = listArea.y() + 2 + i * PICKER_ROW_H - recipePickerScroll;
                if (my >= ry && my < ry + PICKER_ROW_H) {
                    applyRecipeSelection(recipePickerKey, recipePickerOptions.get(i), true);
                    return true;
                }
            }
        }
        return true;
    }

    private void drawColoredButton(GuiGraphicsExtractor g, Palette p, Rect r, String label, int textColor, int mx, int my) {
        MinecraftGuiDraw.drawButton(g, this.font, p, r, label, textColor, mx, my, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (chestManagerOpen) {
            return handleChestManagerClick(event.x(), event.y(), event.button());
        }
        if (recipePickerKey != null) {
            return handleRecipePickerClick(event.x(), event.y(), event.button());
        }
        qtyEditing = false;
        if (panels.handleMouseClick(
                event,
                this,
                (key, uses) -> {
                    if (uses) {
                        this.minecraft.gui.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(key, true)));
                    } else if (view == View.PROGRESS) {
                        // Progression is for Slimefun items only
                        if (!CraftPlanner.isVanilla(key)) {
                            PlannerState.toggleAutomated(config, key, true);
                            recomputePlan();
                        }
                    } else if (addMode || event.hasShiftDown()) {
                        addTarget(key, 1);
                    } else {
                        setTarget(key, 1);
                    }
                },
                () -> this.minecraft.gui.setScreen(new ViewerConfigScreen(this)),
                () -> {
                }
        )) {
            return true;
        }

        double mx = event.x();
        double my = event.y();
        int btn = event.button();

        if (backBtnRect().contains(mx, my)) {
            if (view != View.PLAN) {
                show(View.PLAN);
                return true;
            }
            onClose();
            return true;
        }
        if (closeBtnRect().contains(mx, my)) {
            onClose();
            return true;
        }
        for (View v : View.values()) {
            if (tabRect(v).contains(mx, my)) {
                show(v);
                return true;
            }
        }

        if (view == View.PROGRESS) {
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

        if (view == View.AUTOMAKE) {
            return autoMake.click(mx, my, btn) || super.mouseClicked(event, isDoubleClick);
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
            cycleHud(btn == 1 || btn == 2);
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
                config.plannerUseTrackedChest = !config.plannerUseTrackedChest;
                config.saveDefault();
                PlannerState.markDirty();
                recomputePlan();
            } else {
                chestManagerOpen = true;
                chestManagerScroll = 0;
            }
            return true;
        }
        if (minerBtnRect().contains(mx, my)) {
            if (btn == 1 || btn == 2) {
                config.minerAreaOverlayEnabled = !config.minerAreaOverlayEnabled;
                config.saveDefault();
            } else {
                this.minecraft.gui.setScreen(new MinerAreasScreen(this, index, stackFactory));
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

        if (qtyDisplayRect().contains(mx, my)) {
            qtyEditing = true;
            qtyInputBuf = "";
            return true;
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
                    Rect machineBtn = rawMachineBtn(rm, rawArea.x() + 2, ry, rawArea.w() - 4);
                    if (machineBtn != null && machineBtn.contains(mx, my)) {
                        openRecipePicker(rm.key());
                        return true;
                    }
                    if (!rm.key().startsWith("tag:")) {
                        this.minecraft.gui.setScreen(new RecipeViewerScreen(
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
                    OrderedStep ord = orderedSteps.get(i);
                    CraftStep step = ord.step();
                    Rect rowRect = new Rect(stepArea.x() + 2, sy, stepArea.w() - 4, STEP_ROW_H - 1);
                    StepRowLayout rowLay = layoutStepRow(rowRect, ord);
                    if (rowLay.altBtn() != null && rowLay.altBtn().contains(mx, my)) {
                        if (btn == 1) {
                            cycleAlternativeRecipe(step.itemKey());
                        } else {
                            openRecipePicker(step.itemKey());
                        }
                    } else if (rowLay.autoBtn().contains(mx, my) || (event.hasShiftDown() && btn == 0)) {
                        PlannerState.toggleAutomated(config, step.itemKey(), true);
                        recomputePlan();
                    } else if (rowLay.cb().contains(mx, my) || btn == 2) {
                        PlannerState.toggleCompleted(config, step.itemKey(), true);
                        recomputePlan();
                    } else {
                        this.minecraft.gui.setScreen(new RecipeViewerScreen(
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
                        view = View.PLAN;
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
        if (chestManagerOpen) {
            if (scrollY != 0) {
                colorPickerEntry = null;
                colorPickerRect = null;
                Rect pop = chestManagerRect();
                Rect listArea = pickerListRect(pop);
                int count = TrackedChestState.entriesForServer(
                        config, TrackedChestState.resolveServerId(this.minecraft)).size();
                int maxScroll = Math.max(0, count * CHEST_ROW_H + 4 - listArea.h());
                chestManagerScroll = Math.max(0, Math.min(maxScroll, chestManagerScroll + (scrollY > 0 ? -18 : 18)));
            }
            return true;
        }
        if (recipePickerKey != null) {
            if (scrollY != 0) {
                Rect pop = pickerRect();
                Rect listArea = pickerListRect(pop);
                int maxScroll = Math.max(0, recipePickerOptions.size() * PICKER_ROW_H + 4 - listArea.h());
                recipePickerScroll = Math.max(0, Math.min(maxScroll, recipePickerScroll + (scrollY > 0 ? -18 : 18)));
            }
            return true;
        }
        if (panels.handleMouseScroll(mx, my, scrollY)) {
            return true;
        }
        if (scrollY != 0) {
            int delta = scrollY > 0 ? -18 : 18;
            if (view == View.AUTOMAKE) {
                return autoMake.scroll(mx, my, scrollY);
            }
            if (view == View.PROGRESS) {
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
        if (chestManagerOpen) {
            if (event.isEscape() || event.key() == InputConstants.KEY_BACKSPACE || isInventoryKey(event)) {
                if (colorPickerEntry != null) {
                    colorPickerEntry = null;
                    colorPickerRect = null;
                    return true;
                }
                chestManagerOpen = false;
                return true;
            }
            return true;
        }
        if (recipePickerKey != null) {
            if (event.isEscape() || event.key() == InputConstants.KEY_BACKSPACE || isInventoryKey(event)) {
                closeRecipePicker();
                return true;
            }
            return true;
        }
        if (panels.handleKeyPressed(event, this)) {
            return true;
        }
        if (!panels.isSearchFocused()) {
            int k = event.key();
            if (qtyEditing && (event.isEscape() || k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER)) {
                qtyEditing = false;
                qtyInputBuf = "";
                return true;
            }
            // [planner-close-key] the inventory key closes the planner like any other container screen
            if (isInventoryKey(event)) {
                onClose();
                return true;
            }
            if (k == InputConstants.KEY_BACKSPACE) {
                if (!qtyInputBuf.isEmpty()) {
                    qtyInputBuf = qtyInputBuf.substring(0, qtyInputBuf.length() - 1);
                    setQty(qtyInputBuf.isEmpty() ? 1 : Integer.parseInt(qtyInputBuf));
                    return true;
                }
                if (qtyEditing) {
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
                        this.minecraft.gui.setScreen(new RecipeViewerScreen(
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

    private void show(View v) {
        view = v;
        qtyEditing = false;
        qtyInputBuf = "";
        recomputePlan();
    }

    /**
     * [planner-hud] One button for the whole HUD: a pinned recipe is unpinned first, then each click shows the next
     * view and turns the HUD off after the last one. Right-click only turns it on or off.
     */
    private void cycleHud(boolean toggleOnly) {
        PlannerHudMode cur = config.plannerHudMode != null ? config.plannerHudMode : PlannerHudMode.BOTH;
        if (toggleOnly || !config.plannerHudVisible) {
            config.plannerHudVisible = !config.plannerHudVisible;
        } else if (config.pinnedRecipeId != null) {
            RecipeCard.unpin(config);
        } else {
            config.plannerHudMode = cur.next();
            config.plannerHudVisible = config.plannerHudMode != PlannerHudMode.BOTH;
        }
        config.saveDefault();
        PlannerState.markDirty();
    }

    private String hudLabel() {
        if (!config.plannerHudVisible) {
            return "HUD:OFF";
        }
        return config.pinnedRecipeId != null ? Component.translatable("sfrecipes.planner.hud_unpin").getString()
                : (config.plannerHudMode != null ? config.plannerHudMode : PlannerHudMode.BOTH).shortLabel();
    }

    private boolean isInventoryKey(KeyEvent event) {
        return this.minecraft.options.keyInventory.matches(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (panels.handleCharTyped(event, this)) {
            return true;
        }
        int cp = event.codepoint();
        if (view == View.PLAN && !panels.isSearchFocused() && cp >= '0' && cp <= '9') {
            if (qtyInputBuf.length() >= 4) {
                if (qtyEditing) {
                    return true;
                }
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
    private Rect tabRect(View v) {
        int right = boxX + boxW - 24;
        return switch (v) {
            case AUTOMAKE -> new Rect(right - 56, boxY + 7, 56, 14);
            case PROGRESS -> new Rect(right - 56 - 56, boxY + 7, 54, 14);
            case PLAN -> new Rect(right - 56 - 56 - 34, boxY + 7, 32, 14);
        };
    }

    // row 2: which targets
    private Rect addModeBtnRect() { return new Rect(boxX + 6, boxY + 29, 36, 16); }
    private Rect targetStripRect() { return new Rect(boxX + 44, boxY + 28, boxW - 90, 18); }
    private Rect clearBtnRect() { return new Rect(boxX + boxW - 44, boxY + 29, 38, 16); }

    // row 3: how many, and what is counted and shown
    private Rect hudModeBtnRect() { return new Rect(boxX + boxW - 66, boxY + 50, 60, 14); }
    private Rect invBtnRect() { return new Rect(boxX + boxW - 110, boxY + 50, 42, 14); }

    /** Left out on a very narrow screen, where it would cover the amount buttons; the settings open it too. */
    private Rect minerBtnRect() {
        return boxW < OverlayLayout.PLANNER_MIN_W ? new Rect(0, 0, 0, 0) : new Rect(boxX + boxW - 156, boxY + 50, 44, 14);
    }

    private Rect progClearBtnRect() { return new Rect(boxX + boxW - 42, boxY + 28, 36, 14); }

    private Rect progListRect() {
        return new Rect(boxX + 6, boxY + 46, boxW - 12, boxH - 64);
    }

    private Rect qtyBtnRect(int idx) {
        int y = boxY + 50;
        return switch (idx) {
            case 0 -> new Rect(boxX + 6, y, 24, 14);       // -16
            case 1 -> new Rect(boxX + 32, y, 18, 14);      // -1
            case 2 -> new Rect(boxX + 92, y, 18, 14);      // +1
            case 3 -> new Rect(boxX + 112, y, 24, 14);     // +16
            default -> new Rect(boxX + 138, y, 24, 14);    // +64
        };
    }

    private Rect qtyDisplayRect() { return new Rect(boxX + 52, boxY + 50, 38, 14); }

    private Rect chestBtnRect() {
        Rect raw = rawListRect();
        return new Rect(raw.x() + raw.w() - 54, raw.y() - 13, 54, 12);
    }

    private Rect autoCheckBtnRect() {
        Rect step = stepListRect();
        return new Rect(step.x() + step.w() - 44, step.y() - 13, 44, 12);
    }

    private Rect resetBtnRect() {
        Rect auto = autoCheckBtnRect();
        return new Rect(auto.x() - 38, auto.y(), 36, 12);
    }

    private Rect rawListRect() {
        int top = boxY + 82;
        int h = boxH - 82 - 18;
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
            this.minecraft.gui.setScreen(this.returnScreen);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
