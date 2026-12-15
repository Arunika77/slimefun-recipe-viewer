package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.mixin.AbstractContainerScreenAccessor;
import id.arunika.sfrecipes.mixin.ScreenWidgetInvoker;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.RecipeViewerScreen.ViewRequest;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * Attaches the JEI-style Slimefun item list, search bar, and bookmarks panel
 * to every container screen (Inventory, Chest, Crafting Table, Slimefun Guide, etc.).
 */
public final class ContainerOverlayController {
    public static final Identifier LATE_PHASE = Identifier.fromNamespaceAndPath(
            SlimefunRecipeViewerClient.MOD_ID, "late");

    private static ContainerOverlayController activeTrackedController = null;

    private final Minecraft client;
    private final AbstractContainerScreen<?> screen;
    private final AbstractContainerScreenAccessor accessor;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;
    private final ItemPanelsRenderer panels;
    private final ChestTarget containerTarget;
    private final int initialMenuStateId;
    private final long openedAtMs;
    private boolean sawServerContent = false;
    private Rect trackBtnRect = null;
    private Rect untrackBtnRect = null;

    private ContainerOverlayController(
            Minecraft client,
            AbstractContainerScreen<?> screen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory
    ) {
        this.client = client;
        this.screen = screen;
        this.accessor = (AbstractContainerScreenAccessor) screen;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;
        this.panels = new ItemPanelsRenderer(client, index, stackFactory, screen.getFont());
        if (!(screen instanceof InventoryScreen)
                && !(screen instanceof CreativeModeInventoryScreen)
                && TrackedChestState.isStorageMenu(screen.getMenu())) {
            this.containerTarget = TrackedChestState.consumeRecentInteract(client, 3000L);
            this.initialMenuStateId = screen.getMenu().getStateId();
            this.openedAtMs = System.currentTimeMillis();
            if (TrackedChestState.matchesConfigured(this.config, this.containerTarget)) {
                if (!this.config.trackedChestHasPair && this.containerTarget.hasPair()) {
                    TrackedChestState.setTrackedTarget(this.config, this.containerTarget, false, false);
                }
                activeTrackedController = this;
            }
        } else {
            this.containerTarget = null;
            this.initialMenuStateId = 0;
            this.openedAtMs = 0L;
        }
    }

    public static void tickActiveTracked(Minecraft client) {
        if (activeTrackedController != null && client != null
                && client.gui.screen() == activeTrackedController.screen) {
            activeTrackedController.syncIfTracked(false);
        }
    }

    private void syncIfTracked(boolean onClose) {
        if (containerTarget == null || client.player == null
                || !TrackedChestState.matchesConfigured(config, containerTarget)) {
            return;
        }
        if (!sawServerContent) {
            if (screen.getMenu().getStateId() != initialMenuStateId
                    || (System.currentTimeMillis() - openedAtMs) >= 400L
                    || hasAnyContainerItem()) {
                sawServerContent = true;
            } else {
                return;
            }
        }
        Map<String, Integer> scanned = TrackedChestState.scanContainerMenu(
                screen.getMenu(), client.player.getInventory(), stackFactory);
        TrackedChestState.updateCachedItems(config, scanned, System.currentTimeMillis(), onClose);
    }

    private boolean hasAnyContainerItem() {
        if (client.player == null) {
            return false;
        }
        var playerInv = client.player.getInventory();
        for (Slot slot : screen.getMenu().slots) {
            if (slot != null && slot.container != playerInv && slot.hasItem()) {
                return true;
            }
        }
        return false;
    }

    public static void attach(
            Minecraft client,
            AbstractContainerScreen<?> screen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory
    ) {
        ContainerOverlayController controller = new ContainerOverlayController(client, screen, index, stackFactory);
        controller.registerEvents();
    }

    private void registerEvents() {
        ((ScreenWidgetInvoker) screen).sfrecipes$addWidget(panels.getSearchBox());

        // Render after foreground (in LATE phase so ChestSearch bar stays unobstructed)
        var afterFg = ScreenEvents.afterForeground(screen);
        afterFg.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE);
        afterFg.register(LATE_PHASE, this::onAfterForeground);

        ScreenEvents.remove(screen).register(s -> {
            syncIfTracked(true);
            if (activeTrackedController == this) {
                activeTrackedController = null;
            }
            panels.setSearchFocused(false, s);
            ItemPanelsRenderer.clearPersistedIfDisabled(config);
        });

        var allowKey = ScreenKeyboardEvents.allowKeyPress(screen);
        allowKey.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE);
        allowKey.register(LATE_PHASE, this::onAllowKeyPress);

        var allowChar = ScreenKeyboardEvents.allowCharType(screen);
        allowChar.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE);
        allowChar.register(LATE_PHASE, this::onAllowCharType);

        var allowClick = ScreenMouseEvents.allowMouseClick(screen);
        allowClick.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE);
        allowClick.register(LATE_PHASE, this::onAllowMouseClick);

        var allowScroll = ScreenMouseEvents.allowMouseScroll(screen);
        allowScroll.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE);
        allowScroll.register(LATE_PHASE, this::onAllowMouseScroll);
    }

    private void onAfterForeground(Screen s, GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        int cLeft = accessor.sfrecipes$getLeftPos();
        int cRight = cLeft + accessor.sfrecipes$getImageWidth();
        panels.render(graphics, screen.getFont(), screen.width, screen.height, cLeft, cRight, mouseX, mouseY, 0f);

        if (containerTarget != null) {
            int cTop = accessor.sfrecipes$getTopPos();
            int cW = accessor.sfrecipes$getImageWidth();
            int cH = accessor.sfrecipes$getImageHeight();
            int btnY = Math.min(screen.height - 16, cTop + cH + 3);
            boolean isTracked = TrackedChestState.matchesConfigured(config, containerTarget);
            Palette p = panels.resolvePalette();
            var font = screen.getFont();
            if (isTracked) {
                int mainW = Math.max(84, cW - 16);
                trackBtnRect = new Rect(cLeft, btnY, mainW, 14);
                untrackBtnRect = new Rect(cLeft + mainW + 2, btnY, 14, 14);
                boolean hovMain = trackBtnRect.contains(mouseX, mouseY);
                boolean hovUntrack = untrackBtnRect.contains(mouseX, mouseY);
                graphics.fill(trackBtnRect.x(), trackBtnRect.y(), trackBtnRect.x() + trackBtnRect.w(), trackBtnRect.y() + trackBtnRect.h(),
                        config.plannerUseTrackedChest
                                ? (hovMain ? p.infoBgHover() : p.infoBg())
                                : (hovMain ? p.buttonHoverBg() : p.buttonBg()));
                graphics.outline(trackBtnRect.x(), trackBtnRect.y(), trackBtnRect.w(), trackBtnRect.h(),
                        config.plannerUseTrackedChest ? p.infoText() : p.panelBorder());
                String lbl = config.plannerUseTrackedChest
                        ? "Tracked Chest: " + TrackedChestState.totalItemCount(config) + " items"
                        : "Tracked Chest: PAUSED";
                ItemPanelsRenderer.drawCenteredLabel(graphics, font, font.plainSubstrByWidth(lbl, trackBtnRect.w() - 6),
                        trackBtnRect.x() + trackBtnRect.w() / 2, trackBtnRect.y() + 3,
                        config.plannerUseTrackedChest ? p.infoText() : p.textMuted(), p.textShadow());

                graphics.fill(untrackBtnRect.x(), untrackBtnRect.y(), untrackBtnRect.x() + untrackBtnRect.w(), untrackBtnRect.y() + untrackBtnRect.h(),
                        hovUntrack ? p.buttonHoverBg() : p.buttonBg());
                graphics.outline(untrackBtnRect.x(), untrackBtnRect.y(), untrackBtnRect.w(), untrackBtnRect.h(),
                        hovUntrack ? p.dangerText() : p.panelBorder());
                ItemPanelsRenderer.drawCenteredLabel(graphics, font, "x",
                        untrackBtnRect.x() + untrackBtnRect.w() / 2, untrackBtnRect.y() + 3,
                        hovUntrack ? p.dangerText() : p.textMuted(), p.textShadow());

                if (hovMain) {
                    String syncAge = TrackedChestState.formatRelativeSyncAge(
                            config.trackedChestLastSyncMs, System.currentTimeMillis());
                    graphics.setComponentTooltipForNextFrame(font, List.of(
                            Component.literal("Tracked Chest (" + containerTarget.shortCoords() + ")").withStyle(ChatFormatting.AQUA),
                            Component.literal("Synced: " + syncAge + " | " + TrackedChestState.distinctTypeCount(config)
                                    + " types (" + TrackedChestState.totalItemCount(config) + " items)").withStyle(ChatFormatting.WHITE),
                            Component.literal("Click to Pause/Resume  |  Contents auto-sync while open").withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                } else if (hovUntrack) {
                    graphics.setComponentTooltipForNextFrame(font, List.of(
                            Component.literal("Stop tracking this chest").withStyle(ChatFormatting.RED)
                    ), mouseX, mouseY);
                }
            } else {
                int mainW = Math.min(cW, 114);
                trackBtnRect = new Rect(cLeft, btnY, mainW, 14);
                untrackBtnRect = null;
                boolean hov = trackBtnRect.contains(mouseX, mouseY);
                graphics.fill(trackBtnRect.x(), trackBtnRect.y(), trackBtnRect.x() + trackBtnRect.w(), trackBtnRect.y() + trackBtnRect.h(),
                        hov ? p.buttonHoverBg() : p.buttonBg());
                graphics.outline(trackBtnRect.x(), trackBtnRect.y(), trackBtnRect.w(), trackBtnRect.h(),
                        hov ? p.slotHoverBorder() : p.panelBorder());
                ItemPanelsRenderer.drawCenteredLabel(graphics, font, "Track This Chest",
                        trackBtnRect.x() + trackBtnRect.w() / 2, trackBtnRect.y() + 3,
                        p.textPrimary(), p.textShadow());
                if (hov) {
                    graphics.setComponentTooltipForNextFrame(font, List.of(
                            Component.literal("Monitor this chest for Crafting Planner").withStyle(ChatFormatting.YELLOW),
                            Component.literal(containerTarget.shortCoords()).withStyle(ChatFormatting.GRAY),
                            Component.literal("Updates snapshot whenever you open it").withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                }
            }
        } else {
            trackBtnRect = null;
            untrackBtnRect = null;
        }
    }

    private boolean onAllowMouseClick(Screen s, MouseButtonEvent event) {
        if (event.button() == 0 && containerTarget != null) {
            double mx = event.x();
            double my = event.y();
            if (untrackBtnRect != null && untrackBtnRect.contains(mx, my)) {
                TrackedChestState.clearTrackedChest(config, true);
                if (activeTrackedController == this) {
                    activeTrackedController = null;
                }
                return false;
            }
            if (trackBtnRect != null && trackBtnRect.contains(mx, my)) {
                if (TrackedChestState.matchesConfigured(config, containerTarget)) {
                    config.plannerUseTrackedChest = !config.plannerUseTrackedChest;
                    config.saveDefault();
                    PlannerState.markDirty();
                } else {
                    TrackedChestState.setTrackedTarget(config, containerTarget, true, false);
                    sawServerContent = true;
                    activeTrackedController = this;
                    syncIfTracked(true);
                }
                return false;
            }
        }
        return !panels.handleMouseClick(
                event,
                screen,
                this::openRecipeViewer,
                () -> client.gui.setScreen(new ViewerConfigScreen(screen)),
                () -> client.gui.setScreen(new CraftPlannerScreen(screen, index, stackFactory, null, 1))
        );
    }

    private boolean onAllowMouseScroll(Screen s, double mx, double my, double scrollX, double scrollY) {
        return !panels.handleMouseScroll(mx, my, scrollY);
    }

    private boolean onAllowKeyPress(Screen s, KeyEvent event) {
        if (panels.handleKeyPressed(event, screen)) {
            return false;
        }
        if (panels.isOtherEditBoxFocused(screen)) {
            return true;
        }
        if (SlimefunRecipeViewerClient.isToggleOverlayKey(event)) {
            config.overlayVisible = !config.overlayVisible;
            config.saveDefault();
            return false;
        }
        if (SlimefunRecipeViewerClient.isFocusSearchKey(event) && config.overlayVisible) {
            panels.setSearchFocused(true, screen);
            return false;
        }

        boolean wantRecipe = SlimefunRecipeViewerClient.isShowRecipesKey(event);
        boolean wantUses = SlimefunRecipeViewerClient.isShowUsesKey(event);
        boolean wantBookmark = SlimefunRecipeViewerClient.isBookmarkKey(event);
        boolean wantPlan = SlimefunRecipeViewerClient.isPlanKey(event) || SlimefunRecipeViewerClient.isOpenPlannerKey(event);
        if (!wantRecipe && !wantUses && !wantBookmark && !wantPlan) {
            return true;
        }

        String hoveredKey = resolveHoveredItemKey();
        if (hoveredKey == null) {
            if (wantPlan) {
                client.gui.setScreen(new CraftPlannerScreen(screen, index, stackFactory, null, 1));
                return false;
            }
            return true;
        }
        if (wantPlan) {
            client.gui.setScreen(new CraftPlannerScreen(screen, index, stackFactory, hoveredKey, 1, event.hasShiftDown()));
            return false;
        }
        if (wantBookmark) {
            config.toggleBookmark(hoveredKey);
            return false;
        }
        openRecipeViewer(hoveredKey, wantUses);
        return false;
    }

    private boolean onAllowCharType(Screen s, CharacterEvent event) {
        return !panels.handleCharTyped(event, screen);
    }

    private String resolveHoveredItemKey() {
        double mx = client.mouseHandler.getScaledXPos(client.getWindow());
        double my = client.mouseHandler.getScaledYPos(client.getWindow());

        String panelKey = panels.getHoveredKey(mx, my);
        if (panelKey != null) {
            return panelKey;
        }
        SlotWidget hoveredWidget = accessor.sfrecipes$getHoveredSlotWidget();
        Slot hovered = hoveredWidget != null ? hoveredWidget.slot() : null;
        if (hovered != null && hovered.hasItem()) {
            ItemStack st = hovered.getItem();
            return stackFactory.identifyStack(st);
        }
        return null;
    }

    private void openRecipeViewer(String itemKey, boolean usesMode) {
        if (itemKey == null) {
            return;
        }
        boolean hasAny = usesMode ? !index.getUsesFor(itemKey).isEmpty() : !index.getRecipesFor(itemKey).isEmpty();
        boolean hasAlt = usesMode ? !index.getRecipesFor(itemKey).isEmpty() : !index.getUsesFor(itemKey).isEmpty();
        if (!hasAny && !hasAlt) {
            return;
        }
        client.gui.setScreen(new RecipeViewerScreen(screen, index, stackFactory, new ViewRequest(itemKey, usesMode)));
    }
}
