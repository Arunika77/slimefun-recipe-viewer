package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.AutoMakeController;
import id.arunika.sfrecipes.automake.AutoMakeStations;
import id.arunika.sfrecipes.automake.MachineScanner;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.StationEntry;
import id.arunika.sfrecipes.config.ViewerConfig.TrackedChestEntry;
import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.LearnedRecipes;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.mixin.AbstractContainerScreenAccessor;
import id.arunika.sfrecipes.mixin.ScreenWidgetInvoker;
import id.arunika.sfrecipes.render.ColoredChestRenderer;
import id.arunika.sfrecipes.render.GuideReader;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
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
    // [automake] terisi kalau menu ini Fast Machine atau Fluffy Barrel
    private final AutoMakeStations.Candidate station;
    private Rect stationBtnRect = null;
    // [automake-buffer] hanya tampil di peti yang sudah di-track
    private Rect bufferBtnRect = null;
    private final int initialMenuStateId;
    private final long openedAtMs;
    private boolean sawServerContent = false;
    private Rect trackBtnRect = null;
    private Rect colorBtnRect = null;
    private Rect untrackBtnRect = null;
    private Rect chestInfoBtnRect = null;
    private boolean colorPaletteOpen = false;
    // [resep-guide] hasil baca halaman Guide, null selama menu ini belum dikenali sebagai halaman resep
    private LearnedRecipes.Result guideResult;
    private Rect guideBtnRect = null;
    /** Nama item yang sedang dibuka lewat pencarian Guide, dan batas waktunya. */
    private static String guideSearch;
    private static long guideSearchUntil;
    private Rect colorPaletteRect = null;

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
        this.station = screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen
                ? null
                : AutoMakeStations.identify(client, screen.getTitle().getString(), screen.getMenu());
        if (this.station == null && !(screen instanceof InventoryScreen)
                && !(screen instanceof CreativeModeInventoryScreen)
                && TrackedChestState.isStorageMenu(screen.getMenu())) {
            this.containerTarget = TrackedChestState.consumeRecentInteract(client, 3000L);
            this.initialMenuStateId = screen.getMenu().getStateId();
            this.openedAtMs = System.currentTimeMillis();
            TrackedChestEntry existing = TrackedChestState.findMatchingEntry(this.config, this.containerTarget);
            if (existing != null) {
                if (!existing.hasPair && this.containerTarget.hasPair()) {
                    TrackedChestState.addOrUpdateTarget(this.config, this.containerTarget, false, false);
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
        TrackedChestState.recordFreeSlots(config, containerTarget, screen.getMenu(), client.player.getInventory());
        TrackedChestState.updateCachedItems(config, containerTarget, scanned, System.currentTimeMillis(), onClose);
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
            syncStation();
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

    /** [resep-guide] Membaca halaman resep sekali begitu isinya datang, lalu memberi tahu hasilnya di atas menu. */
    private void renderGuide(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        guideBtnRect = null;
        if (!config.learnFromGuide || client.player == null) {
            return;
        }
        if (guideResult == null) {
            String title = screen.getTitle().getString();
            var slots = screen.getMenu().slots;
            openGuideSearchResult(title, slots);
            // pemeriksaan murah dulu: ini jalan tiap frame di semua menu
            if (slots.size() <= LearnedRecipes.OUTPUT || !LearnedRecipes.isGuideTitle(title) && !LearnedRecipes.isItemTitle(
                    title, slots.get(LearnedRecipes.OUTPUT).getItem().getHoverName().getString())) {
                return;
            }
            LearnedRecipes.Result r = SlimefunRecipeViewerClient.LEARNED.read(title,
                    GuideReader.slots(screen.getMenu(), client.player.getInventory()));
            if (r.status() == LearnedRecipes.Status.NOT_RECIPE) {
                return;
            }
            guideResult = r;
            if (r.changed()) {
                SlimefunRecipeViewerClient.reloadLearned();
                panels.refreshItems();
            }
        }
        String text = switch (guideResult.status()) {
            case SAVED -> "Recipe saved to Recipe Viewer";
            case LOCKED -> "Not saved: research the locked items first";
            case TOO_BIG -> "Not saved: this recipe is bigger than 3x3";
            case NO_RECIPE -> "Not saved: the Guide shows no recipe here";
            case NO_ID -> "Not saved yet. Click here to save";
            default -> null;
        };
        if (text == null) {
            return;
        }
        Palette p = panels.resolvePalette();
        var font = screen.getFont();
        int w = font.width(text) + 10;
        int x = accessor.sfrecipes$getLeftPos() + (accessor.sfrecipes$getImageWidth() - w) / 2;
        Rect box = new Rect(x, Math.max(1, accessor.sfrecipes$getTopPos() - 17), w, 14);
        if (guideResult.status() == LearnedRecipes.Status.NO_ID) {
            guideBtnRect = box;
            boolean hov = box.contains(mouseX, mouseY);
            drawChestActionBtn(graphics, font, p, box, text, p.textPrimary(), false, hov, mouseX, mouseY);
            if (hov) {
                graphics.setComponentTooltipForNextFrame(font, List.of(
                        Component.literal("This Networks page hides the item IDs").withStyle(ChatFormatting.YELLOW),
                        Component.literal("Opens the same item with /sf search,").withStyle(ChatFormatting.GRAY),
                        Component.literal("where the recipe can be read").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
            return;
        }
        drawChestActionBtn(graphics, font, p, box, text,
                guideResult.status() == LearnedRecipes.Status.SAVED ? p.infoText() : p.dangerText(), false, false, -1, -1);
    }

    /** [resep-guide] Sesudah tombolnya diklik: memilih item itu di hasil pencarian Guide, sekali saja. */
    private void openGuideSearchResult(String title, List<Slot> slots) {
        if (guideSearch == null) {
            return;
        }
        if (System.currentTimeMillis() > guideSearchUntil) {
            guideSearch = null;
            return;
        }
        if (!LearnedRecipes.isSearchTitle(title, guideSearch)) {
            return;
        }
        String name = RecipeIndex.normalizeName(guideSearch);
        for (int i = 9; i < Math.min(45, slots.size()); i++) {
            Slot slot = slots.get(i);
            if (slot.container != client.player.getInventory() && GuideReader.slimefunId(slot.getItem()) != null
                    && RecipeIndex.normalizeName(slot.getItem().getHoverName().getString()).equals(name)) {
                guideSearch = null;
                client.gameMode.handleContainerInput(screen.getMenu().containerId, i, 0,
                        net.minecraft.world.inventory.ContainerInput.PICKUP, client.player);
                return;
            }
        }
    }

    private void onAfterForeground(Screen s, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        int cLeft = accessor.sfrecipes$getLeftPos();
        int cRight = cLeft + accessor.sfrecipes$getImageWidth();
        panels.render(graphics, screen.getFont(), screen.width, screen.height, cLeft, cRight, mouseX, mouseY, tickDelta);

        renderGuide(graphics, mouseX, mouseY);
        renderStation(graphics, mouseX, mouseY);
        renderBufferButton(graphics, mouseX, mouseY);

        if (containerTarget != null) {
            int cTop = accessor.sfrecipes$getTopPos();
            int cW = accessor.sfrecipes$getImageWidth();
            int cH = accessor.sfrecipes$getImageHeight();
            int btnY = Math.min(screen.height - 16, cTop + cH + 3);
            String serverId = TrackedChestState.resolveServerId(client);
            TrackedChestEntry trackedEntry = TrackedChestState.findMatchingEntry(config, containerTarget);
            List<TrackedChestEntry> allEntries = TrackedChestState.entriesForServer(config, serverId);
            int serverTotal = allEntries.size();
            int activeTotal = TrackedChestState.activeChestCount(config, serverId);
            Palette p = panels.resolvePalette();
            var font = screen.getFont();
            int infoW = serverTotal > 0 ? 46 : 0;

            if (trackedEntry != null) {
                int mainW = Math.max(66, cW - 16 - 16 - (infoW > 0 ? infoW + 2 : 0));
                trackBtnRect = new Rect(cLeft, btnY, mainW, 14);
                colorBtnRect = new Rect(cLeft + mainW + 2, btnY, 14, 14);
                untrackBtnRect = new Rect(colorBtnRect.x() + 16, btnY, 14, 14);
                chestInfoBtnRect = infoW > 0 ? new Rect(untrackBtnRect.x() + 16, btnY, infoW, 14) : null;

                boolean tipAllowed = !colorPaletteOpen;
                boolean hovMain = tipAllowed && trackBtnRect.contains(mouseX, mouseY);
                boolean hovColor = tipAllowed && colorBtnRect.contains(mouseX, mouseY);
                boolean hovUntrack = tipAllowed && untrackBtnRect.contains(mouseX, mouseY);
                boolean activeHere = config.plannerUseTrackedChest && trackedEntry.enabled;
                ChestColor entryColor = TrackedChestState.getEntryColor(trackedEntry);
                String lbl = activeHere
                        ? "Tracked: " + TrackedChestState.totalItemCount(trackedEntry) + " items"
                        : (config.plannerUseTrackedChest ? "This Chest: PAUSED" : "All Chests: OFF");
                String trimmedLbl = font.plainSubstrByWidth(lbl, trackBtnRect.w() - 6);
                drawChestActionBtn(graphics, font, p, trackBtnRect, trimmedLbl,
                        activeHere ? p.infoText() : p.textMuted(), activeHere, hovMain, mouseX, mouseY);
                ChestColorUi.drawSwatchButton(graphics, font, p, colorBtnRect, entryColor,
                        tipAllowed ? mouseX : -1, tipAllowed ? mouseY : -1);
                drawChestActionBtn(graphics, font, p, untrackBtnRect, "x",
                        hovUntrack ? p.dangerText() : p.textMuted(), false, hovUntrack, mouseX, mouseY);

                if (hovMain) {
                    String syncAge = TrackedChestState.formatRelativeSyncAge(
                            trackedEntry.lastSyncMs, System.currentTimeMillis());
                    String colorSuffix = entryColor != null ? " [" + entryColor.displayName() + "]" : "";
                    List<ClientTooltipComponent> tips = new java.util.ArrayList<>();
                    tips.add(ChestColorUi.swatchLine(
                            Component.literal("This Chest (" + containerTarget.shortCoords() + ")" + colorSuffix)
                                    .withStyle(activeHere ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                            entryColor != null ? List.of(entryColor) : List.of()));
                    tips.add(ChestColorUi.textLine(Component.literal("Synced: " + syncAge + " | "
                                    + TrackedChestState.distinctTypeCount(trackedEntry) + " types ("
                                    + TrackedChestState.totalItemCount(trackedEntry) + " items)")
                            .withStyle(ChatFormatting.WHITE)));
                    tips.add(ChestColorUi.textLine(Component.literal("Total Active: " + activeTotal + "/" + serverTotal + " chests")
                            .withStyle(ChatFormatting.GRAY)));
                    tips.add(ChestColorUi.textLine(Component.literal("Click: Pause/Resume this chest | Syncs while open")
                            .withStyle(ChatFormatting.GRAY)));
                    ChestColorUi.showTooltip(graphics, font, tips, mouseX, mouseY);
                } else if (hovColor) {
                    List<ClientTooltipComponent> tips = new java.util.ArrayList<>();
                    tips.add(ChestColorUi.swatchLine(
                            Component.literal("Chest Color: " + (entryColor != null ? entryColor.displayName() : "Default"))
                                    .withStyle(ChatFormatting.YELLOW),
                            entryColor != null ? List.of(entryColor) : List.of()));
                    tips.add(ChestColorUi.textLine(Component.literal("Left-Click: Pick 16 colors | Right-Click: Quick cycle")
                            .withStyle(ChatFormatting.GRAY)));
                    ChestColorUi.showTooltip(graphics, font, tips, mouseX, mouseY);
                } else if (hovUntrack) {
                    graphics.setComponentTooltipForNextFrame(font, List.of(
                            Component.literal("Remove only this chest from Tracked Chests").withStyle(ChatFormatting.RED)
                    ), mouseX, mouseY);
                }
            } else {
                colorBtnRect = null;
                colorPaletteOpen = false;
                colorPaletteRect = null;
                int mainW = serverTotal > 0 ? Math.max(76, cW - infoW - 2) : Math.min(cW, 118);
                trackBtnRect = new Rect(cLeft, btnY, mainW, 14);
                untrackBtnRect = null;
                chestInfoBtnRect = serverTotal > 0 ? new Rect(cLeft + mainW + 2, btnY, infoW, 14) : null;

                boolean hov = trackBtnRect.contains(mouseX, mouseY);
                String lbl = serverTotal > 0 ? "+ Track This Chest" : "Track This Chest";
                drawChestActionBtn(graphics, font, p, trackBtnRect,
                        font.plainSubstrByWidth(lbl, trackBtnRect.w() - 6), p.textPrimary(), false, hov, mouseX, mouseY);
                if (hov) {
                    graphics.setComponentTooltipForNextFrame(font, List.of(
                            Component.literal("Add chest #" + (serverTotal + 1) + " to Crafting Planner")
                                    .withStyle(ChatFormatting.YELLOW),
                            Component.literal(containerTarget.shortCoords()).withStyle(ChatFormatting.GRAY),
                            Component.literal("Multiple chests sum together automatically").withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                }
            }

            if (chestInfoBtnRect != null) {
                boolean hovInfo = !colorPaletteOpen && chestInfoBtnRect.contains(mouseX, mouseY);
                String infoLbl = "Info:" + serverTotal;
                drawChestActionBtn(graphics, font, p, chestInfoBtnRect, infoLbl,
                        activeTotal > 0 ? p.infoText() : p.textMuted(), activeTotal > 0, hovInfo, mouseX, mouseY);
                if (hovInfo) {
                    List<ClientTooltipComponent> lines = new java.util.ArrayList<>();
                    lines.add(ChestColorUi.textLine(Component.literal("Tracked Chests (" + activeTotal + "/" + serverTotal + " active)")
                            .withStyle(ChatFormatting.AQUA)));
                    long now = System.currentTimeMillis();
                    int limit = Math.min(allEntries.size(), 6);
                    for (int i = 0; i < limit; i++) {
                        TrackedChestEntry e = allEntries.get(i);
                        ChestTarget ct = TrackedChestState.targetFromEntry(e);
                        boolean active = config.plannerUseTrackedChest && e.enabled;
                        String age = TrackedChestState.formatRelativeSyncAge(e.lastSyncMs, now);
                        ChestColor col = TrackedChestState.getEntryColor(e);
                        String loc = col != null
                                ? col.displayName() + " Chest"
                                : (ct != null ? ct.shortCoords() : (e.x + "," + e.y + "," + e.z));
                        lines.add(ChestColorUi.swatchLine(
                                Component.literal((active ? "[ON] " : "[OFF] ")
                                                + loc + " - " + TrackedChestState.totalItemCount(e) + " (" + age + ")")
                                        .withStyle(active ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY),
                                col != null ? List.of(col) : List.of()));
                    }
                    if (allEntries.size() > limit) {
                        lines.add(ChestColorUi.textLine(
                                Component.literal("+" + (allEntries.size() - limit) + " more...").withStyle(ChatFormatting.GRAY)));
                    }
                    lines.add(ChestColorUi.textLine(
                            Component.literal("Click to open Tracked Chests Manager").withStyle(ChatFormatting.BLUE)));
                    ChestColorUi.showTooltip(graphics, font, lines, mouseX, mouseY);
                }
            }

            if (trackedEntry != null && colorPaletteOpen && colorBtnRect != null) {
                colorPaletteRect = ChestColorUi.computePalettePopupRect(
                        colorBtnRect.x(), colorBtnRect.y(), colorBtnRect.h(), screen.width, screen.height);
                ChestColorUi.renderPalettePopup(graphics, font, p, colorPaletteRect,
                        TrackedChestState.getEntryColor(trackedEntry), mouseX, mouseY);
            } else {
                colorPaletteRect = null;
            }
        } else {
            trackBtnRect = null;
            colorBtnRect = null;
            untrackBtnRect = null;
            chestInfoBtnRect = null;
            colorPaletteOpen = false;
            colorPaletteRect = null;
        }
    }

    /** [automake] Tombol tandai di bawah menu mesin atau barrel, dan status selama AutoMake jalan. */
    private void renderStation(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        var font = screen.getFont();
        Palette p = panels.resolvePalette();
        int cLeft = accessor.sfrecipes$getLeftPos();
        int cTop = accessor.sfrecipes$getTopPos();
        int cW = accessor.sfrecipes$getImageWidth();
        if (AutoMakeController.isRunning()) {
            // [automake-henti] cara berhenti selalu utuh; kalau tidak muat, statusnya yang dipotong
            var stopKey = SlimefunRecipeViewerClient.OPEN_PLANNER_MENU_KEY;
            String stop = " (Esc" + (stopKey.isUnbound() ? "" : " or " + stopKey.getTranslatedKeyMessage().getString()) + ": stop)";
            String line = font.plainSubstrByWidth("AutoMake: " + AutoMakeController.statusText(), cW + 140 - font.width(stop)) + stop;
            int half = font.width(line) / 2 + 4;
            int mid = cLeft + cW / 2;
            int y = Math.max(2, cTop - 14);
            g.fill(mid - half, y - 2, mid + half, y + 10, 0xC0000000);
            ItemPanelsRenderer.drawCenteredLabel(g, font, line, mid, y, 0xFF55FFFF, true);
        }
        stationBtnRect = null;
        if (station == null) {
            return;
        }
        int btnY = Math.min(screen.height - 16, cTop + accessor.sfrecipes$getImageHeight() + 3);
        StationEntry marked = AutoMakeStations.find(config, station);
        stationBtnRect = new Rect(cLeft, btnY, cW, 14);
        boolean hov = stationBtnRect.contains(mouseX, mouseY);
        String lbl = marked == null ? "+ Mark for AutoMake"
                : "Unmark " + AutoMakeStations.label(marked, index);
        drawChestActionBtn(g, font, p, stationBtnRect, font.plainSubstrByWidth(lbl, cW - 6),
                marked != null ? p.infoText() : p.textPrimary(), marked != null, hov, mouseX, mouseY);
    }

    /**
     * [automake-buffer] Baris kedua di bawah menu peti. Kalau layarnya terlalu pendek, pindah ke atas menu. Disembunyikan
     * selama AutoMake jalan karena tempat di atas menu dipakai teks status.
     */
    private void renderBufferButton(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        bufferBtnRect = null;
        TrackedChestEntry entry = containerTarget == null || AutoMakeController.isRunning()
                ? null : TrackedChestState.findMatchingEntry(config, containerTarget);
        if (entry == null) {
            return;
        }
        int top = accessor.sfrecipes$getTopPos();
        int below = top + accessor.sfrecipes$getImageHeight() + 3 + 16;
        int y = below + 14 <= screen.height ? below : Math.max(0, top - 17);
        bufferBtnRect = new Rect(accessor.sfrecipes$getLeftPos(), y, accessor.sfrecipes$getImageWidth(), 14);
        boolean hov = !colorPaletteOpen && bufferBtnRect.contains(mouseX, mouseY);
        Palette p = panels.resolvePalette();
        drawChestActionBtn(g, screen.getFont(), p, bufferBtnRect, "AutoMake Buffer: " + (entry.buffer ? "ON" : "OFF"),
                entry.buffer ? p.infoText() : p.textMuted(), entry.buffer, hov, mouseX, mouseY);
        if (hov) {
            g.setComponentTooltipForNextFrame(screen.getFont(), List.of(
                    Component.literal("AutoMake may store crafted items in this chest").withStyle(ChatFormatting.YELLOW),
                    Component.literal("when your inventory fills up").withStyle(ChatFormatting.YELLOW)
            ), mouseX, mouseY);
        }
    }

    private void syncStation() {
        if (station == null || AutoMakeStations.KIND_MACHINE.equals(station.kind())) {
            return;
        }
        StationEntry marked = AutoMakeStations.find(config, station);
        if (AutoMakeStations.KIND_GRID.equals(station.kind())) {
            // [automake-grid] selama AutoMake jalan, catatannya diurus AutoMakeController
            if (marked != null && !AutoMakeController.isRunning()
                    && AutoMakeStations.syncGrid(marked, screen.getMenu(), stackFactory)) {
                config.saveDefault();
            }
            return;
        }
        if (marked != null && AutoMakeStations.syncBarrel(marked, screen.getMenu(), stackFactory)) {
            config.saveDefault();
        }
    }

    private void drawChestActionBtn(
            GuiGraphicsExtractor g,
            net.minecraft.client.gui.Font font,
            Palette p,
            Rect rect,
            String label,
            int textColor,
            boolean highlightBg,
            boolean hovered,
            int mouseX,
            int mouseY
    ) {
        if (p.minecraftNative()) {
            MinecraftGuiDraw.drawButton(g, font, p, rect, label, textColor, mouseX, mouseY, false);
            return;
        }
        int bg = highlightBg
                ? (hovered ? p.infoBgHover() : p.infoBg())
                : (hovered ? p.buttonHoverBg() : p.buttonBg());
        int border = highlightBg ? p.infoText() : (hovered ? p.slotHoverBorder() : p.panelBorder());
        g.fill(rect.x(), rect.y(), rect.x() + rect.w(), rect.y() + rect.h(), bg);
        g.outline(rect.x(), rect.y(), rect.w(), rect.h(), border);
        ItemPanelsRenderer.drawCenteredLabel(g, font, label,
                rect.x() + rect.w() / 2, rect.y() + 3, textColor, p.textShadow());
    }

    private boolean onAllowMouseClick(Screen s, MouseButtonEvent event) {
        if (event.button() == 0 && guideBtnRect != null && guideBtnRect.contains(event.x(), event.y())) {
            guideSearch = RecipeIndex.normalizeName(guideResult.name());
            guideSearchUntil = System.currentTimeMillis() + 5000L;
            client.player.connection.sendCommand("sf search " + guideSearch);
            return false;
        }
        if (station != null && event.button() == 0 && stationBtnRect != null
                && stationBtnRect.contains(event.x(), event.y())) {
            StationEntry marked = AutoMakeStations.find(config, station);
            if (marked != null) {
                AutoMakeStations.remove(config, marked);
            } else {
                AutoMakeStations.mark(config, station);
                syncStation();
            }
            return false;
        }
        if (containerTarget != null && colorPaletteOpen && colorPaletteRect != null) {
            TrackedChestEntry existing = TrackedChestState.findMatchingEntry(config, containerTarget);
            if (existing != null) {
                ChestColorUi.PaletteHit hit = ChestColorUi.handlePaletteClick(
                        colorPaletteRect, event.x(), event.y());
                if (hit.action() == ChestColorUi.HitAction.COLOR) {
                    if (hit.color() != null) {
                        TrackedChestState.setEntryColor(config, existing, hit.color(), true);
                        ColoredChestRenderer.markChestSectionDirty(client, containerTarget);
                        colorPaletteOpen = false;
                    }
                    return false;
                }
                if (hit.action() == ChestColorUi.HitAction.CLEAR) {
                    TrackedChestState.setEntryColor(config, existing, null, true);
                    ColoredChestRenderer.markChestSectionDirty(client, containerTarget);
                    colorPaletteOpen = false;
                    return false;
                }
            }
            colorPaletteOpen = false;
            if (colorBtnRect != null && colorBtnRect.contains(event.x(), event.y())) {
                return false;
            }
        }
        if (containerTarget != null && colorBtnRect != null && colorBtnRect.contains(event.x(), event.y())) {
            TrackedChestEntry existing = TrackedChestState.findMatchingEntry(config, containerTarget);
            if (existing != null) {
                if (event.button() == 1) {
                    ChestColor next = ChestColor.cycleNext(TrackedChestState.getEntryColor(existing));
                    TrackedChestState.setEntryColor(config, existing, next, true);
                    ColoredChestRenderer.markChestSectionDirty(client, containerTarget);
                    colorPaletteOpen = false;
                    return false;
                }
                if (event.button() == 0) {
                    colorPaletteOpen = !colorPaletteOpen;
                    return false;
                }
            }
        }
        if (event.button() == 0 && containerTarget != null) {
            double mx = event.x();
            double my = event.y();
            if (bufferBtnRect != null && bufferBtnRect.contains(mx, my)) {
                TrackedChestEntry entry = TrackedChestState.findMatchingEntry(config, containerTarget);
                if (entry != null) {
                    entry.buffer = !entry.buffer;
                    config.saveDefault();
                }
                return false;
            }
            if (chestInfoBtnRect != null && chestInfoBtnRect.contains(mx, my)) {
                client.gui.setScreen(CraftPlannerScreen.openTrackedChests(screen, index, stackFactory));
                return false;
            }
            if (untrackBtnRect != null && untrackBtnRect.contains(mx, my)) {
                TrackedChestState.removeTarget(config, containerTarget, true);
                ColoredChestRenderer.markChestSectionDirty(client, containerTarget);
                colorPaletteOpen = false;
                if (activeTrackedController == this) {
                    activeTrackedController = null;
                }
                return false;
            }
            if (trackBtnRect != null && trackBtnRect.contains(mx, my)) {
                TrackedChestEntry existing = TrackedChestState.findMatchingEntry(config, containerTarget);
                if (existing != null) {
                    if (!config.plannerUseTrackedChest) {
                        config.plannerUseTrackedChest = true;
                        existing.enabled = true;
                        config.saveDefault();
                        PlannerState.markDirty();
                    } else {
                        TrackedChestState.toggleEntryEnabled(config, existing, true);
                    }
                } else {
                    TrackedChestState.addOrUpdateTarget(config, containerTarget, true, false);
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
        if (colorPaletteOpen && event.isEscape()) {
            colorPaletteOpen = false;
            return false;
        }
        // [pindai-mesin] menu mesin sering terbuka saat memindai, jadi tombol berhentinya juga harus jalan di sini
        if (MachineScanner.isRunning() && SlimefunRecipeViewerClient.isMachinesKey(event)) {
            MachineScanner.stop(client, "Stopped by you");
            return false;
        }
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

        boolean wantRecipe = SlimefunRecipeViewerClient.isShowRecipesKey(event);
        boolean wantUses = SlimefunRecipeViewerClient.isShowUsesKey(event);
        boolean wantBookmark = SlimefunRecipeViewerClient.isBookmarkKey(event);
        boolean wantPlan = SlimefunRecipeViewerClient.isPlanKey(event) || SlimefunRecipeViewerClient.isOpenPlannerKey(event);
        if (!wantRecipe && !wantUses && !wantBookmark && !wantPlan) {
            return true;
        }
        if (wantPlan && AutoMakeController.isRunning()) {
            // [automake-henti] sebelum memeriksa barang di bawah kursor, supaya target rencananya tidak terganti
            SlimefunRecipeViewerClient.stopAutoMake(client);
            return false;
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
        Slot hovered = accessor.sfrecipes$getHoveredSlot();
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
