package id.arunika.sfrecipes;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.automake.AutoMakeController;
import id.arunika.sfrecipes.automake.AutoMakeStations;
import id.arunika.sfrecipes.automake.MachineReader;
import id.arunika.sfrecipes.automake.MachineScanner;
import id.arunika.sfrecipes.automake.MachineWatcher;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.MinerAreaEntry;
import id.arunika.sfrecipes.data.LearnedRecipes;
import id.arunika.sfrecipes.data.MachineMemory;
import id.arunika.sfrecipes.data.MinerAreaState;
import id.arunika.sfrecipes.data.MinerAreaState.MinerDetection;
import id.arunika.sfrecipes.data.MinerAreaState.NextSuggestion;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeCard;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.render.ColoredChestRenderer;
import id.arunika.sfrecipes.render.MachineLabelRenderer;
import id.arunika.sfrecipes.render.MinerAreaRenderer;
import id.arunika.sfrecipes.render.PonderRenderer;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.ContainerOverlayController;
import id.arunika.sfrecipes.ui.CraftPlannerScreen;
import id.arunika.sfrecipes.ui.MachineHud;
import id.arunika.sfrecipes.ui.MachinesScreen;
import id.arunika.sfrecipes.ui.MinerAreasScreen;
import id.arunika.sfrecipes.ui.PlannerHudMode;
import id.arunika.sfrecipes.ui.PlannerHudOverlay;
import id.arunika.sfrecipes.ui.PonderHint;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Client entrypoint for Slimefun Recipe Viewer (Minecraft 26.2 Fabric).
 */
public final class SlimefunRecipeViewerClient implements ClientModInitializer {
    public static final String MOD_ID = "slimefunrecipeviewer";

    public static ViewerConfig CONFIG;
    public static LearnedRecipes LEARNED;
    public static RecipeIndex INDEX;
    public static SlimefunStackFactory STACK_FACTORY;
    /** [isi-mesin] */
    public static MachineMemory MACHINES;

    public static KeyMapping.Category KEY_CATEGORY;
    public static KeyMapping SHOW_RECIPES_KEY;
    public static KeyMapping SHOW_USES_KEY;
    public static KeyMapping BOOKMARK_KEY;
    public static KeyMapping PLAN_CRAFT_KEY;
    public static KeyMapping OPEN_PLANNER_MENU_KEY;
    public static KeyMapping TOGGLE_PLANNER_HUD_KEY;
    public static KeyMapping NEXT_STEP_KEY;
    public static KeyMapping TRACK_CHEST_KEY;
    public static KeyMapping MARK_MINER_AREA_KEY;
    public static KeyMapping MACHINES_KEY;

    /** [automake-henti] Planner yang dibuka saat AutoMake dihentikan, dijaga sebentar dari menu yang telat terbuka. */
    private static final int LATE_MENU_TICKS = 40;
    private static Screen stoppedPlanner;
    private static int lateMenuTicks;

    /** [resep-guide] Memakai resep yang baru dibaca dari Slimefun Guide di semua layar. */
    public static void reloadLearned() {
        INDEX.replace(LEARNED.merged());
        STACK_FACTORY.forget();
        PlannerState.markDirty();
    }

    @Override
    public void onInitializeClient() {
        CONFIG = ViewerConfig.loadDefault();
        LEARNED = new LearnedRecipes(SlimefunData.loadFromClasspath(), ViewerConfig.learnedPath());
        INDEX = new RecipeIndex(LEARNED.merged());
        STACK_FACTORY = new SlimefunStackFactory(INDEX);
        MACHINES = new MachineMemory(ViewerConfig.machinesPath());

        KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "category"));

        SHOW_RECIPES_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.recipes",
                InputConstants.KEY_R,
                KEY_CATEGORY
        ));
        SHOW_USES_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.uses",
                InputConstants.KEY_U,
                KEY_CATEGORY
        ));
        BOOKMARK_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.bookmark",
                InputConstants.KEY_A,
                KEY_CATEGORY
        ));
        PLAN_CRAFT_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.plan",
                InputConstants.KEY_P,
                KEY_CATEGORY
        ));
        OPEN_PLANNER_MENU_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.open_planner",
                InputConstants.KEY_V,
                KEY_CATEGORY
        ));
        TOGGLE_PLANNER_HUD_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.toggle_planner_hud",
                InputConstants.KEY_H,
                KEY_CATEGORY
        ));
        // [hud-resep] langkah berikutnya di kartu resep HUD, Shift untuk langkah sebelumnya
        NEXT_STEP_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.hud_next_step",
                InputConstants.KEY_RIGHT,
                KEY_CATEGORY
        ));
        TRACK_CHEST_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.track_chest",
                InputConstants.KEY_K,
                KEY_CATEGORY
        ));
        MARK_MINER_AREA_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.mark_miner_area",
                InputConstants.KEY_N,
                KEY_CATEGORY
        ));
        // [isi-mesin] label nyala atau mati, Shift untuk daftar dan pencarian
        MACHINES_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.machines",
                InputConstants.KEY_J,
                KEY_CATEGORY
        ));
        PictureInPictureRendererRegistry.register(context -> new PonderRenderer());
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> PonderHint.onTooltip(stack, lines));

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?> containerScreen) {
                ContainerOverlayController.attach(client, containerScreen, INDEX, STACK_FACTORY);
            }
        });

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "planner_hud"),
                PlannerHudOverlay::extractRenderState
        );

        LevelRenderEvents.COLLECT_SUBMITS.register(ColoredChestRenderer::onCollectSubmits);
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "machine_hud"),
                MachineHud::extractRenderState
        );
        LevelRenderEvents.COLLECT_SUBMITS.register(MinerAreaRenderer::onCollectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(MachineLabelRenderer::onCollectSubmits);

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                MinerAreaState.onGameMessage(Minecraft.getInstance(), message);
                MachineWatcher.onMessage(message);
            }
        });

        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            TrackedChestState.recordBlockInteract(Minecraft.getInstance(), player, level, hand, hitResult);
            MinerAreaState.recordBlockInteract(Minecraft.getInstance(), player, level, hand, hitResult);
            AutoMakeStations.recordBlockInteract(player, level, hitResult);
            MachineWatcher.onUse(player, level, hand, hitResult);
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PonderHint.tick(client);
            if (client.player == null || client.level == null) {
                MachineScanner.leave(client);
                return;
            }
            ContainerOverlayController.tickActiveTracked(client);
            AutoMakeController.tick(client, CONFIG, INDEX, STACK_FACTORY);
            MachineReader.tick(client);
            MachineWatcher.tick(client);
            MachineScanner.tick(client, CONFIG);
            MachineLabelRenderer.tick(client);
            ColoredChestRenderer.tickWorldSync(client);
            closeLateMenu(client);
            if (client.gui.screen() != null) {
                while (OPEN_PLANNER_MENU_KEY.consumeClick()) {
                }
                while (TOGGLE_PLANNER_HUD_KEY.consumeClick()) {
                }
                while (NEXT_STEP_KEY.consumeClick()) {
                }
                while (TRACK_CHEST_KEY.consumeClick()) {
                }
                while (MARK_MINER_AREA_KEY.consumeClick()) {
                }
                while (MACHINES_KEY.consumeClick()) {
                }
                return;
            }
            while (OPEN_PLANNER_MENU_KEY.consumeClick()) {
                if (AutoMakeController.isRunning()) {
                    stopAutoMake(client);
                } else {
                    client.gui.setScreen(new CraftPlannerScreen(null, INDEX, STACK_FACTORY, null, 1));
                }
            }
            while (MACHINES_KEY.consumeClick()) {
                machinesKey(client);
            }
            while (TOGGLE_PLANNER_HUD_KEY.consumeClick()) {
                CONFIG.plannerHudVisible = !CONFIG.plannerHudVisible;
                CONFIG.saveDefault();
                PlannerState.markDirty();
                Component msg;
                if (!CONFIG.plannerHudVisible) {
                    msg = Component.translatable("sfrecipes.hud.toggled_off");
                } else if (PlannerState.hasActivePlan(CONFIG) || CONFIG.pinnedRecipeId != null) {
                    msg = Component.translatable("sfrecipes.hud.toggled_on");
                } else {
                    msg = Component.translatable("sfrecipes.hud.toggled_on_empty",
                            OPEN_PLANNER_MENU_KEY.getTranslatedKeyMessage());
                }
                client.gui.hud.setOverlayMessage(msg, false);
            }
            boolean stepCard = CONFIG.plannerHudVisible && CONFIG.plannerHudMode == PlannerHudMode.RECIPE
                    && CONFIG.pinnedRecipeId == null;
            while (NEXT_STEP_KEY.consumeClick()) {
                if (stepCard) {
                    RecipeCard.moveStep(PlannerState.liveSteps(), client.player.isShiftKeyDown() ? -1 : 1);
                }
            }
            while (TRACK_CHEST_KEY.consumeClick()) {
                String serverId = TrackedChestState.resolveServerId(client);
                if (client.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                    ChestTarget t = TrackedChestState.fromWorldBlock(client, client.level, bhr.getBlockPos());
                    if (t != null) {
                        if (TrackedChestState.matchesConfigured(CONFIG, t)) {
                            TrackedChestState.removeTarget(CONFIG, t, true);
                            ColoredChestRenderer.markChestSectionDirty(client, t);
                            int remaining = TrackedChestState.entriesForServer(CONFIG, serverId).size();
                            client.gui.hud.setOverlayMessage(
                                    Component.translatable("sfrecipes.chest.untracked_one", t.shortCoords(), remaining),
                                    false
                            );
                        } else {
                            TrackedChestState.addOrUpdateTarget(CONFIG, t, true, true);
                            int total = TrackedChestState.entriesForServer(CONFIG, serverId).size();
                            client.gui.hud.setOverlayMessage(
                                    Component.translatable("sfrecipes.chest.tracked_added", t.shortCoords(), total),
                                    false
                            );
                        }
                    } else if (client.player.isShiftKeyDown()) {
                        client.gui.setScreen(CraftPlannerScreen.openTrackedChests(null, INDEX, STACK_FACTORY));
                    } else {
                        client.gui.hud.setOverlayMessage(Component.translatable("sfrecipes.chest.aim_hint"), false);
                    }
                } else if (client.player.isShiftKeyDown()) {
                    client.gui.setScreen(CraftPlannerScreen.openTrackedChests(null, INDEX, STACK_FACTORY));
                } else if (TrackedChestState.hasTrackedChest(CONFIG, serverId)) {
                    int total = TrackedChestState.entriesForServer(CONFIG, serverId).size();
                    int active = TrackedChestState.activeChestCount(CONFIG, serverId);
                    String summary = TrackedChestState.formatShortListSummary(CONFIG, serverId, 2);
                    client.gui.hud.setOverlayMessage(
                            Component.translatable("sfrecipes.chest.multi_status", active, total, summary),
                            false
                    );
                } else {
                    client.gui.hud.setOverlayMessage(Component.translatable("sfrecipes.chest.aim_hint"), false);
                }
            }
            while (MARK_MINER_AREA_KEY.consumeClick()) {
                if (client.player.isShiftKeyDown()) {
                    client.gui.setScreen(new MinerAreasScreen(null, INDEX, STACK_FACTORY));
                    continue;
                }
                String serverId = TrackedChestState.resolveServerId(client);
                String dim = client.level.dimension().identifier().toString();
                int targetX;
                int targetY;
                int targetZ;
                int targetRadius = CONFIG.minerDefaultRadius == MinerAreaState.BASIC_RADIUS
                        ? MinerAreaState.BASIC_RADIUS
                        : MinerAreaState.ADVANCED_RADIUS;

                if (client.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                    BlockPos hitPos = bhr.getBlockPos();
                    MinerDetection det = MinerAreaState.detectMinerNearAim(client.level, hitPos);
                    if (det != null) {
                        targetX = det.x();
                        targetY = det.y();
                        targetZ = det.z();
                        targetRadius = det.radius();
                    } else {
                        MinerAreaEntry existingAtHit = MinerAreaState.findContaining(
                                CONFIG, serverId, dim, hitPos.getX(), hitPos.getZ());
                        if (existingAtHit != null) {
                            targetX = existingAtHit.x;
                            targetY = existingAtHit.y;
                            targetZ = existingAtHit.z;
                        } else {
                            BlockPos placed = bhr.getDirection() == Direction.UP ? hitPos.above() : hitPos;
                            targetX = placed.getX();
                            targetY = placed.getY();
                            targetZ = placed.getZ();
                        }
                    }
                } else {
                    BlockPos feet = client.player.blockPosition();
                    targetX = feet.getX();
                    targetY = feet.getY();
                    targetZ = feet.getZ();
                }

                long nowMs = System.currentTimeMillis();
                MinerAreaEntry added = MinerAreaState.toggleManualMark(
                        CONFIG, serverId, dim, targetX, targetY, targetZ, targetRadius, nowMs, true);
                if (added != null) {
                    int d = added.radius * 2 + 1;
                    NextSuggestion best = MinerAreaState.bestNextCenter(CONFIG, client);
                    String base = d + "x" + d + " at " + added.x + ", " + added.y + ", " + added.z;
                    Component msg = best != null
                            ? Component.literal("Marked " + base + " | Next: " + best.coordsText() + " (" + best.directionLabel() + ")")
                                    .withStyle(ChatFormatting.GREEN)
                            : Component.literal("Marked Miner Area " + base).withStyle(ChatFormatting.GREEN);
                    client.gui.hud.setOverlayMessage(msg, false);
                } else {
                    client.gui.hud.setOverlayMessage(
                            Component.translatable("sfrecipes.miner.removed_at", targetX, targetY, targetZ), false);
                }
            }
        });
    }

    /**
     * [automake-henti] Tombol planner saat AutoMake jalan: hentikan, tutup menu yang sedang dipakai, dan buka tab
     * AutoMake supaya alasan berhenti dan tombol Continue langsung terlihat.
     */
    public static void stopAutoMake(Minecraft client) {
        AutoMakeController.stop(client, "Stopped by you");
        if (client.player != null && client.gui.screen() instanceof AbstractContainerScreen<?>) {
            client.player.closeContainer();
        }
        stoppedPlanner = CraftPlannerScreen.openAutoMake(null, INDEX, STACK_FACTORY);
        lateMenuTicks = LATE_MENU_TICKS;
        client.gui.setScreen(stoppedPlanner);
    }

    /** Klik AutoMake yang terakhir bisa baru dijawab server sesudah dihentikan; menunya ditutup, planner tetap tampil. */
    private static void closeLateMenu(Minecraft client) {
        if (lateMenuTicks <= 0) {
            return;
        }
        lateMenuTicks--;
        if (client.gui.screen() instanceof AbstractContainerScreen<?>) {
            client.player.closeContainer();
            client.gui.setScreen(stoppedPlanner);
        } else if (client.gui.screen() != stoppedPlanner) {
            lateMenuTicks = 0;
        }
        if (lateMenuTicks == 0) {
            stoppedPlanner = null;
        }
    }

    /** [isi-mesin] Menghentikan pemindai, lalu menghapus sorotan, lalu baru menyalakan atau mematikan label. */
    private static void machinesKey(Minecraft client) {
        if (MachineScanner.isRunning()) {
            MachineScanner.stop(client, "Stopped by you");
        } else if (client.player.isShiftKeyDown()) {
            client.gui.setScreen(new MachinesScreen(null, INDEX, STACK_FACTORY));
        } else if (MachineLabelRenderer.highlighted() != null) {
            MachineLabelRenderer.clearHighlight();
            client.gui.hud.setOverlayMessage(Component.translatable("sfrecipes.machines.cleared"), false);
        } else {
            CONFIG.machineLabels = !CONFIG.machineLabels;
            CONFIG.saveDefault();
            client.gui.hud.setOverlayMessage(Component.translatable(CONFIG.machineLabels
                    ? "sfrecipes.machines.on" : "sfrecipes.machines.off", MACHINES_KEY.getTranslatedKeyMessage()), false);
        }
    }

    public static boolean isMachinesKey(KeyEvent event) {
        return MACHINES_KEY != null && !MACHINES_KEY.isUnbound() && MACHINES_KEY.matches(event);
    }

    public static boolean isShowRecipesKey(KeyEvent event) {
        return SHOW_RECIPES_KEY != null && !SHOW_RECIPES_KEY.isUnbound() && SHOW_RECIPES_KEY.matches(event);
    }

    public static boolean isShowUsesKey(KeyEvent event) {
        return SHOW_USES_KEY != null && !SHOW_USES_KEY.isUnbound() && SHOW_USES_KEY.matches(event);
    }

    public static boolean isBookmarkKey(KeyEvent event) {
        return BOOKMARK_KEY != null && !BOOKMARK_KEY.isUnbound() && BOOKMARK_KEY.matches(event);
    }

    public static boolean isPlanKey(KeyEvent event) {
        return PLAN_CRAFT_KEY != null && !PLAN_CRAFT_KEY.isUnbound() && PLAN_CRAFT_KEY.matches(event);
    }

    /** Barang di bawah kursor: P dan V sama-sama memasukkannya ke planner. */
    public static boolean isPlanItemKey(KeyEvent event) {
        return isPlanKey(event) || isOpenPlannerKey(event);
    }

    public static boolean isOpenPlannerKey(KeyEvent event) {
        return OPEN_PLANNER_MENU_KEY != null && !OPEN_PLANNER_MENU_KEY.isUnbound() && OPEN_PLANNER_MENU_KEY.matches(event);
    }

    public static boolean isTogglePlannerHudKey(KeyEvent event) {
        return TOGGLE_PLANNER_HUD_KEY != null && !TOGGLE_PLANNER_HUD_KEY.isUnbound() && TOGGLE_PLANNER_HUD_KEY.matches(event);
    }

    public static boolean isToggleOverlayKey(KeyEvent event) {
        return event.hasControlDownWithQuirk() && event.key() == InputConstants.KEY_O;
    }
}
