package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.TrackedChestState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Mod Menu & in-overlay settings screen for Slimefun Recipe Viewer.
 */
public final class ViewerConfigScreen extends Screen {
    private static final int COL_W = 164;
    private static final int GAP = 8;
    private static final int TOTAL_W = COL_W * 2 + GAP;
    private static final int BUTTON_H = 20;
    private static final int ROW_STEP = 22;

    private final Screen parent;
    private final ViewerConfig config;

    public ViewerConfigScreen(Screen parent) {
        super(Component.translatable("sfrecipes.config.title"));
        this.parent = parent;
        this.config = SlimefunRecipeViewerClient.CONFIG != null
                ? SlimefunRecipeViewerClient.CONFIG
                : ViewerConfig.loadDefault();
    }

    @Override
    protected void init() {
        int colW = Math.min(COL_W, Math.max(120, (this.width - 24 - GAP) / 2));
        int totalW = colW * 2 + GAP;
        int leftX = (this.width - totalW) / 2;
        int rightX = leftX + colW + GAP;
        int y = Math.max(24, (this.height - 196) / 2);

        // Left column: JEI Overlay & Appearance
        this.addRenderableWidget(
                CycleButton.onOffBuilder(config.overlayVisible)
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.overlay.tooltip")))
                        .create(leftX, y, colW, BUTTON_H, Component.translatable("sfrecipes.config.overlay"),
                                (btn, v) -> {
                                    config.overlayVisible = v;
                                    config.saveDefault();
                                })
        );

        this.addRenderableWidget(
                CycleButton.onOffBuilder(config.transparentOverlay)
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.transparent.tooltip")))
                        .create(leftX, y + ROW_STEP, colW, BUTTON_H, Component.translatable("sfrecipes.config.transparent"),
                                (btn, v) -> {
                                    config.transparentOverlay = v;
                                    config.saveDefault();
                                })
        );

        this.addRenderableWidget(
                CycleButton.<InventoryEffectsMode>builder(m -> Component.translatable(m.translationKey()),
                                config.inventoryEffects != null ? config.inventoryEffects : InventoryEffectsMode.COMPACT_NO_BG)
                        .withValues(InventoryEffectsMode.values())
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.effects.tooltip")))
                        .create(leftX, y + ROW_STEP * 2, colW, BUTTON_H, Component.translatable("sfrecipes.config.effects"),
                                (btn, v) -> {
                                    config.inventoryEffects = v;
                                    config.saveDefault();
                                })
        );

        this.addRenderableWidget(
                CycleButton.onOffBuilder(config.keepSearchQuery)
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.keep_query.tooltip")))
                        .create(leftX, y + ROW_STEP * 3, colW, BUTTON_H, Component.translatable("sfrecipes.config.keep_query"),
                                (btn, v) -> {
                                    config.keepSearchQuery = v;
                                    config.saveDefault();
                                })
        );

        this.addRenderableWidget(
                CycleButton.<ViewerTheme>builder(t -> Component.translatable(t.translationKey()),
                                config.theme != null ? config.theme : ViewerTheme.AUTO)
                        .withValues(ViewerTheme.values())
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.theme.tooltip")))
                        .create(leftX, y + ROW_STEP * 4, colW, BUTTON_H, Component.translatable("sfrecipes.config.theme"),
                                (btn, v) -> {
                                    config.theme = v;
                                    config.saveDefault();
                                })
        );

        this.addRenderableWidget(
                CycleButton.<Integer>builder(n -> Component.literal(n + " cols"), config.maxColumns)
                        .withValues(List.of(4, 6, 8, 9, 10, 12))
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.columns.tooltip")))
                        .create(leftX, y + ROW_STEP * 5, colW, BUTTON_H, Component.translatable("sfrecipes.config.columns"),
                                (btn, v) -> {
                                    config.maxColumns = v;
                                    config.saveDefault();
                                })
        );

        // Right column: Planner, HUD & Chest Tracking
        this.addRenderableWidget(
                CycleButton.onOffBuilder(config.plannerHudVisible)
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.planner_hud.tooltip")))
                        .create(rightX, y, colW, BUTTON_H, Component.translatable("sfrecipes.config.planner_hud"),
                                (btn, v) -> {
                                    config.plannerHudVisible = v;
                                    config.saveDefault();
                                    PlannerState.markDirty();
                                })
        );

        this.addRenderableWidget(
                CycleButton.<PlannerHudAnchor>builder(a -> Component.translatable(a.translationKey()),
                                config.plannerHudAnchor != null ? config.plannerHudAnchor : PlannerHudAnchor.TOP_LEFT)
                        .withValues(PlannerHudAnchor.values())
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.hud_anchor.tooltip")))
                        .create(rightX, y + ROW_STEP, colW, BUTTON_H, Component.translatable("sfrecipes.config.hud_anchor"),
                                (btn, v) -> {
                                    config.plannerHudAnchor = v;
                                    config.saveDefault();
                                })
        );

        this.addRenderableWidget(
                CycleButton.<PlannerHudMode>builder(m -> Component.translatable(m.translationKey()),
                                config.plannerHudMode != null ? config.plannerHudMode : PlannerHudMode.BOTH)
                        .withValues(PlannerHudMode.values())
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.hud_mode.tooltip")))
                        .create(rightX, y + ROW_STEP * 2, colW, BUTTON_H, Component.translatable("sfrecipes.config.hud_mode"),
                                (btn, v) -> {
                                    config.plannerHudMode = v;
                                    config.saveDefault();
                                })
        );

        this.addRenderableWidget(
                CycleButton.onOffBuilder(config.plannerSubtractInventory)
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.planner_inv.tooltip")))
                        .create(rightX, y + ROW_STEP * 3, colW, BUTTON_H, Component.translatable("sfrecipes.config.planner_inv"),
                                (btn, v) -> {
                                    config.plannerSubtractInventory = v;
                                    config.saveDefault();
                                    PlannerState.markDirty();
                                })
        );

        this.addRenderableWidget(
                CycleButton.<Boolean>builder(b -> Component.literal(Boolean.TRUE.equals(b) ? "Auto" : "Manual"),
                                config.plannerAutoChecklist)
                        .withValues(List.of(true, false))
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.auto_checklist.tooltip")))
                        .create(rightX, y + ROW_STEP * 4, colW, BUTTON_H, Component.translatable("sfrecipes.config.auto_checklist"),
                                (btn, v) -> {
                                    config.plannerAutoChecklist = v;
                                    config.saveDefault();
                                    PlannerState.markDirty();
                                })
        );

        String serverId = TrackedChestState.resolveServerId(this.minecraft);
        int totalChests = TrackedChestState.entriesForServer(config, serverId).size();
        int activeChests = TrackedChestState.activeChestCount(config, serverId);
        String trackedInfo = totalChests == 0
                ? "Not set"
                : activeChests + "/" + totalChests + ": " + TrackedChestState.formatShortListSummary(config, serverId, 2);
        this.addRenderableWidget(
                CycleButton.onOffBuilder(config.plannerUseTrackedChest)
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.tracked_chest.tooltip", trackedInfo)))
                        .create(rightX, y + ROW_STEP * 5, colW, BUTTON_H, Component.translatable("sfrecipes.config.tracked_chest"),
                                (btn, v) -> {
                                    config.plannerUseTrackedChest = v;
                                    config.saveDefault();
                                    PlannerState.markDirty();
                                })
        );

        int w3 = (totalW - 8) / 3; // planner, area miner, isi mesin
        Button openPlannerBtn = Button.builder(Component.translatable("sfrecipes.config.open_planner"), b -> {
                    if (this.minecraft != null
                            && SlimefunRecipeViewerClient.INDEX != null
                            && SlimefunRecipeViewerClient.STACK_FACTORY != null) {
                        this.minecraft.gui.setScreen(new CraftPlannerScreen(
                                this,
                                SlimefunRecipeViewerClient.INDEX,
                                SlimefunRecipeViewerClient.STACK_FACTORY,
                                null,
                                1
                        ));
                    }
                })
                .bounds(leftX, y + ROW_STEP * 6, w3, BUTTON_H)
                .build();
        openPlannerBtn.active = SlimefunRecipeViewerClient.INDEX != null && SlimefunRecipeViewerClient.STACK_FACTORY != null;
        this.addRenderableWidget(openPlannerBtn);

        Button openMinerBtn = Button.builder(Component.translatable("sfrecipes.config.open_miner_areas"), b -> {
                    if (this.minecraft != null
                            && SlimefunRecipeViewerClient.INDEX != null
                            && SlimefunRecipeViewerClient.STACK_FACTORY != null) {
                        this.minecraft.gui.setScreen(new MinerAreasScreen(
                                this,
                                SlimefunRecipeViewerClient.INDEX,
                                SlimefunRecipeViewerClient.STACK_FACTORY
                        ));
                    }
                })
                .tooltip(Tooltip.create(Component.translatable("sfrecipes.config.miner_areas.tooltip")))
                .bounds(leftX + w3 + 4, y + ROW_STEP * 6, w3, BUTTON_H)
                .build();
        openMinerBtn.active = SlimefunRecipeViewerClient.INDEX != null && SlimefunRecipeViewerClient.STACK_FACTORY != null;
        this.addRenderableWidget(openMinerBtn);

        // [isi-mesin]
        Button machinesBtn = Button.builder(Component.translatable("sfrecipes.config.machines"), b -> {
                    if (this.minecraft != null) {
                        this.minecraft.gui.setScreen(new MachinesScreen(
                                this, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY));
                    }
                })
                .tooltip(Tooltip.create(Component.translatable("sfrecipes.config.machines.tooltip")))
                .bounds(leftX + (w3 + 4) * 2, y + ROW_STEP * 6, totalW - (w3 + 4) * 2, BUTTON_H)
                .build();
        machinesBtn.active = this.minecraft != null && this.minecraft.player != null;
        this.addRenderableWidget(machinesBtn);

        // baris terakhir: AutoMake, resep vanilla (teksnya paling panjang), resep Guide, Done
        int wAuto = (totalW - 12) * 20 / 100;
        int wVanilla = (totalW - 12) * 38 / 100;
        int wDone = (totalW - 12) * 15 / 100;
        int wGuide = totalW - 12 - wAuto - wVanilla - wDone;
        int w4 = (totalW - 16) / 5; // baris lima wiki
        int w4Last = totalW - w4 * 4 - 16;

        // [wiki-slimefun] paling kiri, karena pemain baru mulai dari sini
        Button sfWikiBtn = Button.builder(Component.translatable("sfrecipes.config.open_sf_wiki"), b -> {
                    if (this.minecraft != null
                            && SlimefunRecipeViewerClient.INDEX != null
                            && SlimefunRecipeViewerClient.STACK_FACTORY != null) {
                        this.minecraft.gui.setScreen(new SlimefunWikiScreen(
                                this,
                                SlimefunRecipeViewerClient.INDEX,
                                SlimefunRecipeViewerClient.STACK_FACTORY,
                                null
                        ));
                    }
                })
                .tooltip(Tooltip.create(Component.translatable("sfrecipes.config.open_sf_wiki.tooltip")))
                .bounds(leftX, y + ROW_STEP * 7, w4, BUTTON_H)
                .build();
        sfWikiBtn.active = SlimefunRecipeViewerClient.INDEX != null && SlimefunRecipeViewerClient.STACK_FACTORY != null;
        this.addRenderableWidget(sfWikiBtn);

        Button gceWikiBtn = Button.builder(Component.translatable("sfrecipes.config.open_gce_wiki"), b -> {
                    if (this.minecraft != null
                            && SlimefunRecipeViewerClient.INDEX != null
                            && SlimefunRecipeViewerClient.STACK_FACTORY != null) {
                        this.minecraft.gui.setScreen(new GceGeneticsWikiScreen(
                                this,
                                SlimefunRecipeViewerClient.INDEX,
                                SlimefunRecipeViewerClient.STACK_FACTORY,
                                null
                        ));
                    }
                })
                .bounds(leftX + w4 + 4, y + ROW_STEP * 7, w4, BUTTON_H)
                .build();
        gceWikiBtn.active = SlimefunRecipeViewerClient.INDEX != null && SlimefunRecipeViewerClient.STACK_FACTORY != null;
        this.addRenderableWidget(gceWikiBtn);

        Button cltWikiBtn = Button.builder(Component.translatable("sfrecipes.config.open_clt_wiki"), b -> {
                    if (this.minecraft != null
                            && SlimefunRecipeViewerClient.INDEX != null
                            && SlimefunRecipeViewerClient.STACK_FACTORY != null) {
                        this.minecraft.gui.setScreen(new CultivationBreedingWikiScreen(
                                this,
                                SlimefunRecipeViewerClient.INDEX,
                                SlimefunRecipeViewerClient.STACK_FACTORY,
                                null
                        ));
                    }
                })
                .bounds(leftX + (w4 + 4) * 2, y + ROW_STEP * 7, w4, BUTTON_H)
                .build();
        cltWikiBtn.active = SlimefunRecipeViewerClient.INDEX != null && SlimefunRecipeViewerClient.STACK_FACTORY != null;
        this.addRenderableWidget(cltWikiBtn);

        Button stWikiBtn = Button.builder(Component.translatable("sfrecipes.config.open_st_wiki"), b -> {
                    if (this.minecraft != null
                            && SlimefunRecipeViewerClient.INDEX != null
                            && SlimefunRecipeViewerClient.STACK_FACTORY != null) {
                        this.minecraft.gui.setScreen(new SlimeTinkerWikiScreen(
                                this,
                                SlimefunRecipeViewerClient.INDEX,
                                SlimefunRecipeViewerClient.STACK_FACTORY,
                                null
                        ));
                    }
                })
                .bounds(leftX + (w4 + 4) * 3, y + ROW_STEP * 7, w4, BUTTON_H)
                .build();
        stWikiBtn.active = SlimefunRecipeViewerClient.INDEX != null && SlimefunRecipeViewerClient.STACK_FACTORY != null;
        this.addRenderableWidget(stWikiBtn);

        Button ntwWikiBtn = Button.builder(Component.translatable("sfrecipes.config.open_ntw_wiki"), b -> {
                    if (this.minecraft != null
                            && SlimefunRecipeViewerClient.INDEX != null
                            && SlimefunRecipeViewerClient.STACK_FACTORY != null) {
                        this.minecraft.gui.setScreen(new NetworksWikiScreen(
                                this,
                                SlimefunRecipeViewerClient.INDEX,
                                SlimefunRecipeViewerClient.STACK_FACTORY,
                                null
                        ));
                    }
                })
                .bounds(leftX + (w4 + 4) * 4, y + ROW_STEP * 7, w4Last, BUTTON_H)
                .build();
        ntwWikiBtn.active = SlimefunRecipeViewerClient.INDEX != null && SlimefunRecipeViewerClient.STACK_FACTORY != null;
        this.addRenderableWidget(ntwWikiBtn);

        // [automake] jalan masuk selain tab AutoMake di planner
        Button autoMakeBtn = Button.builder(Component.translatable("sfrecipes.automake.title"), b -> {
                    if (this.minecraft != null) {
                        this.minecraft.gui.setScreen(CraftPlannerScreen.openAutoMake(
                                this, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY));
                    }
                })
                .bounds(leftX, y + ROW_STEP * 8, wAuto, BUTTON_H)
                .build();
        autoMakeBtn.active = this.minecraft != null && this.minecraft.player != null;
        this.addRenderableWidget(autoMakeBtn);

        // [planner-vanilla]
        this.addRenderableWidget(
                CycleButton.onOffBuilder(config.plannerVanillaRecipes)
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.config.planner_vanilla.tooltip")))
                        .create(leftX + wAuto + 4, y + ROW_STEP * 8, wVanilla, BUTTON_H, Component.translatable("sfrecipes.config.planner_vanilla"),
                                (btn, v) -> {
                                    config.plannerVanillaRecipes = v;
                                    config.saveDefault();
                                    PlannerState.markDirty();
                                })
        );

        // [resep-guide]
        Button guideBtn = Button.builder(Component.translatable("sfrecipes.config.guide_recipes"), b -> {
                    if (this.minecraft != null) {
                        this.minecraft.gui.setScreen(new GuideRecipesScreen(
                                this, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY));
                    }
                })
                .tooltip(Tooltip.create(Component.translatable("sfrecipes.config.guide_recipes.tooltip")))
                .bounds(leftX + wAuto + wVanilla + 8, y + ROW_STEP * 8, wGuide, BUTTON_H)
                .build();
        guideBtn.active = SlimefunRecipeViewerClient.INDEX != null && SlimefunRecipeViewerClient.STACK_FACTORY != null;
        this.addRenderableWidget(guideBtn);

        this.addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                        .bounds(leftX + totalW - wDone, y + ROW_STEP * 8, wDone, BUTTON_H)
                        .build()
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
        graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.translatable("sfrecipes.config.hint"),
                this.width / 2, this.height - 14, 0xFFAAB4C4);
    }

    @Override
    public void onClose() {
        config.saveDefault();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
