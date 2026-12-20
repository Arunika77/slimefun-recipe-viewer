package id.arunika.sfrecipes.ui;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.MinerAreaEntry;
import id.arunika.sfrecipes.data.MinerAreaState;
import id.arunika.sfrecipes.data.MinerAreaState.NextSuggestion;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.RecipeViewerScreen.ViewRequest;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated screen for viewing, toggling, and managing recorded Slimefun Industrial Miner areas
 * and inspecting the recommended next non-overlapping center coordinates.
 */
public final class MinerAreasScreen extends Screen {
    private static final int ROW_H = 32;

    private final Screen returnScreen;
    private final RecipeIndex index;
    private final SlimefunStackFactory stackFactory;
    private final ViewerConfig config;

    private ItemPanelsRenderer panels;
    private int boxX;
    private int boxY;
    private int boxW;
    private int boxH;
    private int scroll = 0;

    public MinerAreasScreen(
            Screen returnScreen,
            RecipeIndex index,
            SlimefunStackFactory stackFactory
    ) {
        super(Component.translatable("sfrecipes.miner.screen_title"));
        this.returnScreen = returnScreen;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;
    }

    @Override
    protected void init() {
        this.panels = new ItemPanelsRenderer(this.minecraft, index, stackFactory, this.font);
        this.addWidget(this.panels.getSearchBox());
        this.boxW = Math.min(390, Math.max(290, this.width - 24));
        this.boxH = Math.min(268, Math.max(200, this.height - 24));
        this.boxX = (this.width - this.boxW) / 2;
        this.boxY = (this.height - this.boxH) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tickDelta) {
        super.extractRenderState(g, mouseX, mouseY, tickDelta);
        Palette p = panels.resolvePalette();

        g.fill(0, 0, this.width, this.height, config.transparentOverlay ? 0x55000000 : 0x88000000);
        panels.render(g, this.font, this.width, this.height, boxX, boxX + boxW, mouseX, mouseY, tickDelta);

        Rect mainBox = new Rect(boxX, boxY, boxW, boxH);
        Rect hdr = new Rect(boxX + 4, boxY + 4, boxW - 8, 22);
        ItemPanelsRenderer.drawPanelBox(g, p, mainBox, hdr);

        Rect backBtn = backBtnRect();
        Rect closeBtn = closeBtnRect();
        Rect overlayBtn = overlayBtnRect();
        Rect nextBtn = nextBtnRect();
        Rect hudBtn = hudBtnRect();

        ItemPanelsRenderer.drawSmallButton(g, this.font, p, backBtn, "<-", mouseX, mouseY);
        ItemPanelsRenderer.drawSmallButton(g, this.font, p, closeBtn, "x", mouseX, mouseY);
        MinecraftGuiDraw.drawButton(g, this.font, p, overlayBtn,
                config.minerAreaOverlayEnabled ? "Area: ON" : "Area: OFF",
                config.minerAreaOverlayEnabled ? p.okColor() : p.textMuted(), mouseX, mouseY, false);
        MinecraftGuiDraw.drawButton(g, this.font, p, nextBtn,
                config.minerNextSuggestionEnabled ? "Next: ON" : "Next: OFF",
                config.minerNextSuggestionEnabled ? p.infoText() : p.textMuted(), mouseX, mouseY, false);
        MinecraftGuiDraw.drawButton(g, this.font, p, hudBtn,
                config.minerHudVisible ? "HUD: ON" : "HUD: OFF",
                config.minerHudVisible ? p.okColor() : p.textMuted(), mouseX, mouseY, false);

        int titleStart = backBtn.x() + backBtn.w() + 6;
        int maxTitleW = Math.max(30, hudBtn.x() - titleStart - 6);
        String titleStr = this.title.getString();
        g.text(this.font, this.font.plainSubstrByWidth(titleStr, maxTitleW),
                titleStart, boxY + 10, p.textPrimary(), p.textShadow());

        // Row 2: Preset selector + Quick actions
        Rect sizeBtn = sizeBtnRect();
        Rect markHereBtn = markHereBtnRect();
        Rect markNextBtn = markNextBtnRect();
        Rect clearBtn = clearBtnRect();

        boolean isAdv = config.minerDefaultRadius != MinerAreaState.BASIC_RADIUS;
        MinecraftGuiDraw.drawButton(g, this.font, p, sizeBtn,
                isAdv ? "Size: 11x11 (Adv)" : "Size: 7x7 (Basic)",
                isAdv ? p.infoText() : p.accentText(), mouseX, mouseY, false);
        MinecraftGuiDraw.drawButton(g, this.font, p, markHereBtn,
                "+ Mark Here", p.okColor(), mouseX, mouseY, false);

        NextSuggestion bestNext = MinerAreaState.bestNextCenter(config, this.minecraft);
        MinecraftGuiDraw.drawButton(g, this.font, p, markNextBtn,
                "+ Mark Next",
                bestNext != null ? p.infoText() : p.textMuted(), mouseX, mouseY, false);

        String serverId = TrackedChestState.resolveServerId(this.minecraft);
        List<MinerAreaEntry> serverEntries = MinerAreaState.entriesForServer(config, serverId);
        MinecraftGuiDraw.drawButton(g, this.font, p, clearBtn,
                "Clear", serverEntries.isEmpty() ? p.textMuted() : p.dangerText(), mouseX, mouseY, false);

        // Next Center Spotlight card
        Rect spotCard = spotlightRect();
        MinecraftGuiDraw.drawCard(g, p, spotCard, p.slotBg(),
                bestNext != null ? p.okColor() : p.slotBorder(), bestNext != null);
        ItemStack furnaceIcon = stackFactory.getStackForSlimefun(
                isAdv ? "ADVANCED_INDUSTRIAL_MINER" : "INDUSTRIAL_MINER", 1);
        g.fakeItem(furnaceIcon, spotCard.x() + 3, spotCard.y() + 2);
        String spotText;
        int spotColor;
        if (bestNext != null && this.minecraft != null && this.minecraft.player != null) {
            Vec3 pPos = this.minecraft.player.position();
            int dist = (int) Math.round(Math.hypot((bestNext.x() + 0.5) - pPos.x, (bestNext.z() + 0.5) - pPos.z));
            spotText = "Next " + bestNext.diameter() + "x" + bestNext.diameter()
                    + " Center: " + bestNext.coordsText()
                    + "  (" + dist + "m " + bestNext.directionLabel() + ")";
            spotColor = p.okColor();
        } else {
            spotText = "Right-click a Miner Blast Furnace or press '+ Mark Here' to start grid";
            spotColor = p.textMuted();
        }
        g.text(this.font, this.font.plainSubstrByWidth(spotText, spotCard.w() - 26),
                spotCard.x() + 22, spotCard.y() + 6, spotColor, p.textShadow());

        // Scrollable list of recorded Miner Areas
        Rect listArea = listRect();
        MinecraftGuiDraw.drawInsetPanel(g, p, listArea, p.headerBg(), p.slotBorder());

        String currentDim = (this.minecraft != null && this.minecraft.level != null)
                ? this.minecraft.level.dimension().identifier().toString()
                : "";
        MinerAreaEntry hoveredEntry = null;
        int hoveredIdx = -1;
        boolean hoveredCb = false;
        boolean hoveredRm = false;

        if (serverEntries.isEmpty()) {
            g.textWithWordWrap(this.font,
                    Component.translatable("sfrecipes.miner.empty_list"),
                    listArea.x() + 8, listArea.y() + 10, listArea.w() - 16, p.textMuted(), p.textShadow());
        } else {
            List<MinerAreaEntry> displayList = orderedForDisplay(serverEntries, currentDim);
            int maxScroll = Math.max(0, displayList.size() * ROW_H + 4 - listArea.h());
            scroll = Math.max(0, Math.min(scroll, maxScroll));

            g.enableScissor(listArea.x() + 1, listArea.y() + 1, listArea.x() + listArea.w() - 1, listArea.y() + listArea.h() - 1);
            for (int i = 0; i < displayList.size(); i++) {
                MinerAreaEntry e = displayList.get(i);
                int ry = listArea.y() + 2 + i * ROW_H - scroll;
                if (ry + ROW_H < listArea.y() || ry > listArea.y() + listArea.h()) {
                    continue;
                }
                Rect rowRect = new Rect(listArea.x() + 2, ry, listArea.w() - 4, ROW_H - 3);
                boolean hov = listArea.contains(mouseX, mouseY) && rowRect.contains(mouseX, mouseY);
                Rect cbRect = new Rect(rowRect.x() + 4, rowRect.y() + 9, 11, 11);
                Rect rmRect = new Rect(rowRect.x() + rowRect.w() - 15, rowRect.y() + 8, 12, 13);
                if (hov) {
                    hoveredEntry = e;
                    hoveredIdx = i;
                    hoveredCb = cbRect.contains(mouseX, mouseY);
                    hoveredRm = rmRect.contains(mouseX, mouseY);
                }

                boolean sameDim = currentDim.equals(e.dimension);
                int bg = sameDim ? (hov ? p.slotHoverBg() : p.slotBg()) : p.headerBg();
                int border = hov ? p.selectedBorder() : (e.completed ? p.warnColor() : p.infoText());
                MinecraftGuiDraw.drawCard(g, p, rowRect, bg, border, hov);

                MinecraftGuiDraw.drawCheckbox(g, this.font, p, cbRect, e.completed, hoveredCb);
                ItemStack icon = stackFactory.getStackForSlimefun(
                        e.radius >= MinerAreaState.ADVANCED_RADIUS ? "ADVANCED_INDUSTRIAL_MINER" : "INDUSTRIAL_MINER", 1);
                g.fakeItem(icon, rowRect.x() + 18, rowRect.y() + 6);

                int d = e.radius * 2 + 1;
                String statusText = e.completed
                        ? (e.oresMined >= 0 ? "Done (" + e.oresMined + " ores)" : "Done")
                        : "Mining";
                int statusCol = e.completed ? p.warnColor() : p.infoText();
                int badgeW = this.font.width(statusText);

                int textX = rowRect.x() + 38;
                String titleLine = "#" + (i + 1) + " [" + d + "x" + d + "] Center (" + e.x + ", " + e.y + ", " + e.z + ")";
                int maxTopW = Math.max(24, rmRect.x() - 6 - badgeW - textX);
                g.text(this.font, this.font.plainSubstrByWidth(titleLine, maxTopW), textX, rowRect.y() + 4,
                        sameDim ? p.textPrimary() : p.textMuted(), p.textShadow());
                g.text(this.font, statusText, rmRect.x() - 4 - badgeW, rowRect.y() + 4, statusCol, p.textShadow());

                String shortDim = shortDimension(e.dimension);
                String bounds = "Area X[" + (e.x - e.radius) + ".." + (e.x + e.radius)
                        + "] Z[" + (e.z - e.radius) + ".." + (e.z + e.radius) + "] | " + shortDim;
                int maxSubW = Math.max(24, rmRect.x() - 6 - textX);
                g.text(this.font, this.font.plainSubstrByWidth(bounds, maxSubW), textX, rowRect.y() + 16,
                        sameDim ? p.textMuted() : p.hintColor(), p.textShadow());

                ItemPanelsRenderer.drawCenteredLabel(g, this.font, "x", rmRect.x() + 6, rmRect.y() + 3,
                        hoveredRm ? p.dangerText() : p.textMuted(), p.textShadow());
            }
            g.disableScissor();
        }

        String gKey = keyName(SlimefunRecipeViewerClient.TOGGLE_MINER_OVERLAY_KEY, "G");
        String nKey = keyName(SlimefunRecipeViewerClient.MARK_MINER_AREA_KEY, "N");
        String hint = Component.translatable("sfrecipes.miner.screen_hint", gKey, nKey).getString();
        g.text(this.font, this.font.plainSubstrByWidth(hint, boxW - 14),
                boxX + 7, boxY + boxH - 13, p.hintColor(), p.textShadow());

        // Tooltips
        if (hoveredRm) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.literal("Remove this Miner area marker").withStyle(ChatFormatting.RED)),
                    mouseX, mouseY);
        } else if (hoveredCb && hoveredEntry != null) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.literal(hoveredEntry.completed
                                    ? "Marked Done — Click to switch to Mining/Active"
                                    : "Marked Mining — Click to mark Done")
                            .withStyle(ChatFormatting.AQUA)),
                    mouseX, mouseY);
        } else if (hoveredEntry != null) {
            int d = hoveredEntry.radius * 2 + 1;
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal("#" + (hoveredIdx + 1) + " Industrial Miner (" + d + "x" + d + ")")
                    .withStyle(hoveredEntry.completed ? ChatFormatting.GOLD : ChatFormatting.AQUA));
            lines.add(Component.literal("Blast Furnace Center: " + hoveredEntry.x + ", " + hoveredEntry.y + ", " + hoveredEntry.z)
                    .withStyle(ChatFormatting.WHITE));
            lines.add(Component.literal("Mined Footprint: X[" + (hoveredEntry.x - hoveredEntry.radius)
                            + " .. " + (hoveredEntry.x + hoveredEntry.radius) + "], Z["
                            + (hoveredEntry.z - hoveredEntry.radius) + " .. " + (hoveredEntry.z + hoveredEntry.radius) + "]")
                    .withStyle(ChatFormatting.GRAY));
            if (hoveredEntry.oresMined >= 0) {
                lines.add(Component.literal("Ores Mined: " + hoveredEntry.oresMined).withStyle(ChatFormatting.GREEN));
            }
            lines.add(Component.literal("Click row/checkbox: Toggle Done | Right-Click: Remove")
                    .withStyle(ChatFormatting.BLUE));
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else if (overlayBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("sfrecipes.config.miner_overlay.tooltip")), mouseX, mouseY);
        } else if (nextBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("sfrecipes.config.miner_next.tooltip")), mouseX, mouseY);
        } else if (hudBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Show compact Miner Next-Center status bar on the HUD")), mouseX, mouseY);
        } else if (sizeBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Switch grid preset between Advanced (11x11, r=5) and Basic (7x7, r=3)")), mouseX, mouseY);
        } else if (markHereBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Mark an area centered at your current feet position")), mouseX, mouseY);
        } else if (markNextBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Mark the currently suggested Next Center point as Active Miner")), mouseX, mouseY);
        } else if (clearBtn.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Clear all recorded Miner areas on this server").withStyle(ChatFormatting.RED)), mouseX, mouseY);
        }
    }

    private List<MinerAreaEntry> orderedForDisplay(List<MinerAreaEntry> entries, String currentDim) {
        List<MinerAreaEntry> out = new ArrayList<>(entries.size());
        for (int i = entries.size() - 1; i >= 0; i--) {
            MinerAreaEntry e = entries.get(i);
            if (currentDim.equals(e.dimension)) {
                out.add(e);
            }
        }
        for (int i = entries.size() - 1; i >= 0; i--) {
            MinerAreaEntry e = entries.get(i);
            if (!currentDim.equals(e.dimension)) {
                out.add(e);
            }
        }
        return out;
    }

    private static String shortDimension(String dim) {
        if (dim == null || dim.isBlank()) {
            return "world";
        }
        int colon = dim.indexOf(':');
        return colon >= 0 && colon + 1 < dim.length() ? dim.substring(colon + 1) : dim;
    }

    private static String keyName(net.minecraft.client.KeyMapping key, String fallback) {
        return key != null ? key.getTranslatedKeyMessage().getString() : fallback;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (panels.handleMouseClick(
                event,
                this,
                (key, uses) -> this.minecraft.gui.setScreen(
                        new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(key, uses))),
                () -> this.minecraft.gui.setScreen(new ViewerConfigScreen(this)),
                () -> this.minecraft.gui.setScreen(new CraftPlannerScreen(this, index, stackFactory, null, 1))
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
        if (overlayBtnRect().contains(mx, my)) {
            config.minerAreaOverlayEnabled = !config.minerAreaOverlayEnabled;
            config.saveDefault();
            return true;
        }
        if (nextBtnRect().contains(mx, my)) {
            config.minerNextSuggestionEnabled = !config.minerNextSuggestionEnabled;
            config.saveDefault();
            return true;
        }
        if (hudBtnRect().contains(mx, my)) {
            config.minerHudVisible = !config.minerHudVisible;
            config.saveDefault();
            return true;
        }
        if (sizeBtnRect().contains(mx, my)) {
            config.minerDefaultRadius = (config.minerDefaultRadius == MinerAreaState.BASIC_RADIUS)
                    ? MinerAreaState.ADVANCED_RADIUS
                    : MinerAreaState.BASIC_RADIUS;
            config.saveDefault();
            return true;
        }
        if (markHereBtnRect().contains(mx, my) && this.minecraft != null
                && this.minecraft.player != null && this.minecraft.level != null) {
            BlockPos pos = this.minecraft.player.blockPosition();
            String srv = TrackedChestState.resolveServerId(this.minecraft);
            String dim = this.minecraft.level.dimension().identifier().toString();
            int r = config.minerDefaultRadius == MinerAreaState.BASIC_RADIUS
                    ? MinerAreaState.BASIC_RADIUS : MinerAreaState.ADVANCED_RADIUS;
            MinerAreaState.toggleManualMark(config, srv, dim, pos.getX(), pos.getY(), pos.getZ(), r, System.currentTimeMillis(), true);
            return true;
        }
        if (markNextBtnRect().contains(mx, my) && this.minecraft != null && this.minecraft.level != null) {
            NextSuggestion best = MinerAreaState.bestNextCenter(config, this.minecraft);
            if (best != null) {
                String srv = TrackedChestState.resolveServerId(this.minecraft);
                String dim = this.minecraft.level.dimension().identifier().toString();
                MinerAreaState.recordActivation(config, srv, dim, best.x(), best.y(), best.z(), best.radius(),
                        System.currentTimeMillis(), true);
            }
            return true;
        }
        if (clearBtnRect().contains(mx, my)) {
            String srv = TrackedChestState.resolveServerId(this.minecraft);
            MinerAreaState.clearServer(config, srv, true);
            scroll = 0;
            return true;
        }

        Rect listArea = listRect();
        if (listArea.contains(mx, my)) {
            String srv = TrackedChestState.resolveServerId(this.minecraft);
            String currentDim = (this.minecraft != null && this.minecraft.level != null)
                    ? this.minecraft.level.dimension().identifier().toString()
                    : "";
            List<MinerAreaEntry> displayList = orderedForDisplay(MinerAreaState.entriesForServer(config, srv), currentDim);
            for (int i = 0; i < displayList.size(); i++) {
                int ry = listArea.y() + 2 + i * ROW_H - scroll;
                Rect rowRect = new Rect(listArea.x() + 2, ry, listArea.w() - 4, ROW_H - 3);
                if (!rowRect.contains(mx, my)) {
                    continue;
                }
                MinerAreaEntry entry = displayList.get(i);
                Rect rmRect = new Rect(rowRect.x() + rowRect.w() - 15, rowRect.y() + 8, 12, 13);
                if (rmRect.contains(mx, my) || btn == 1 || btn == 2) {
                    MinerAreaState.removeEntry(config, entry, true);
                    int maxScroll = Math.max(0, (displayList.size() - 1) * ROW_H + 4 - listArea.h());
                    scroll = Math.min(scroll, maxScroll);
                } else {
                    MinerAreaState.toggleCompleted(config, entry, true);
                }
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (panels.handleMouseScroll(mx, my, scrollY)) {
            return true;
        }
        if (scrollY != 0 && listRect().contains(mx, my)) {
            String srv = TrackedChestState.resolveServerId(this.minecraft);
            int count = MinerAreaState.entriesForServer(config, srv).size();
            int maxScroll = Math.max(0, count * ROW_H + 4 - listRect().h());
            scroll = Math.max(0, Math.min(maxScroll, scroll + (scrollY > 0 ? -18 : 18)));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (panels.handleKeyPressed(event, this)) {
            return true;
        }
        if (!panels.isSearchFocused() && (event.isEscape() || event.key() == InputConstants.KEY_BACKSPACE)) {
            onClose();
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

    private Rect backBtnRect() { return new Rect(boxX + 6, boxY + 7, 16, 14); }
    private Rect closeBtnRect() { return new Rect(boxX + boxW - 20, boxY + 7, 14, 14); }
    private Rect hudBtnRect() { return new Rect(boxX + boxW - 70, boxY + 7, 48, 14); }
    private Rect nextBtnRect() { return new Rect(boxX + boxW - 122, boxY + 7, 50, 14); }
    private Rect overlayBtnRect() { return new Rect(boxX + boxW - 174, boxY + 7, 50, 14); }

    private Rect sizeBtnRect() { return new Rect(boxX + 6, boxY + 28, 92, 15); }
    private Rect markHereBtnRect() { return new Rect(boxX + 101, boxY + 28, 66, 15); }
    private Rect markNextBtnRect() { return new Rect(boxX + 170, boxY + 28, 66, 15); }
    private Rect clearBtnRect() { return new Rect(boxX + boxW - 44, boxY + 28, 38, 15); }

    private Rect spotlightRect() { return new Rect(boxX + 6, boxY + 47, boxW - 12, 20); }
    private Rect listRect() { return new Rect(boxX + 6, boxY + 71, boxW - 12, boxH - 88); }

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
