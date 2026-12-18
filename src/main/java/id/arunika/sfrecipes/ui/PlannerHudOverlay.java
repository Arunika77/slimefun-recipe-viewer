package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.MinerAreaEntry;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.CraftPlanner.RawMaterial;
import id.arunika.sfrecipes.data.MinerAreaState;
import id.arunika.sfrecipes.data.MinerAreaState.NextSuggestion;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.PlannerState.HudStepEntry;
import id.arunika.sfrecipes.data.PlannerState.HudSummary;
import id.arunika.sfrecipes.data.PlannerState.Readiness;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * In-world HUD overlay displaying the active Crafting Planner's bottom-up batch steps,
 * readiness status against current inventory, and remaining raw base materials.
 */
public final class PlannerHudOverlay {
    private static final int HUD_W = 178;
    private static final int HEADER_H = 20;
    private static final int ROW_H = 17;
    private static final int SECTION_HDR_H = 12;
    private static final int EMPTY_LINE_H = 13;
    private static final int MORE_LINE_H = 11;
    private static final int FOOTER_H = 12;

    private PlannerHudOverlay() {
    }

    public static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        if (cfg == null || client.player == null || client.level == null) {
            return;
        }
        if (client.gui.hud.isHidden() || client.getDebugOverlay().showDebugScreen()) {
            return;
        }
        if (client.gui.screen() != null) {
            return;
        }

        var repo = client.getResourcePackRepository();
        Palette p = ViewerTheme.resolve(cfg.theme, repo != null ? repo.getSelectedIds() : null).palette();
        Rect plannerBox = null;

        if (cfg.plannerHudVisible && PlannerState.hasActivePlan(cfg)) {
            HudSummary summary = PlannerState.getLiveHudSummary(
                    client,
                    SlimefunRecipeViewerClient.INDEX,
                    SlimefunRecipeViewerClient.STACK_FACTORY,
                    cfg
            );
            if (summary != null) {
                plannerBox = renderPlannerPanel(g, client, cfg, p, summary);
            }
        }

        if (cfg.minerAreaOverlayEnabled && cfg.minerHudVisible) {
            renderMinerStatusStrip(g, client, cfg, p, plannerBox);
        }
    }

    private static Rect renderPlannerPanel(
            GuiGraphicsExtractor g,
            Minecraft client,
            ViewerConfig cfg,
            Palette p,
            HudSummary summary
    ) {
        PlannerHudMode mode = cfg.plannerHudMode != null ? cfg.plannerHudMode : PlannerHudMode.BOTH;
        boolean showSteps = mode != PlannerHudMode.RAW_ONLY;
        boolean showRaw = mode != PlannerHudMode.STEPS_ONLY;

        int totalH = 4 + HEADER_H + 3;
        if (showSteps) {
            totalH += SECTION_HDR_H;
            if (summary.allDone() || summary.visibleSteps().isEmpty()) {
                totalH += EMPTY_LINE_H;
            } else {
                totalH += summary.visibleSteps().size() * ROW_H;
                if (summary.hiddenSteps() > 0) {
                    totalH += MORE_LINE_H;
                }
            }
        }
        if (showRaw) {
            if (showSteps) {
                totalH += 4;
            }
            totalH += SECTION_HDR_H;
            if (summary.visibleRaw().isEmpty()) {
                totalH += EMPTY_LINE_H;
            } else {
                totalH += summary.visibleRaw().size() * ROW_H;
                if (summary.hiddenRaw() > 0) {
                    totalH += MORE_LINE_H;
                }
            }
        }
        totalH += 3 + FOOTER_H + 3;

        Rect box = OverlayLayout.computePlannerHudRect(
                g.guiWidth(),
                g.guiHeight(),
                HUD_W,
                totalH,
                cfg.plannerHudAnchor
        );

        boolean trans = cfg.transparentOverlay;
        if (trans) {
            if (p.minecraftNative()) {
                g.fill(box.x(), box.y(), box.x() + box.w(), box.y() + box.h(), 0x58000000);
                g.fill(box.x(), box.y(), box.x() + box.w(), box.y() + HEADER_H + 4, 0x38000000);
                g.outline(box.x(), box.y(), box.w(), box.h(), 0x55000000);
            } else {
                g.fill(box.x(), box.y(), box.x() + box.w(), box.y() + box.h(), 0x580B0F17);
                g.fill(box.x() + 1, box.y() + 1, box.x() + box.w() - 1, box.y() + 2, 0xBBFACC15);
                g.outline(box.x(), box.y(), box.w(), box.h(), 0x444B5563);
            }
        } else {
            ItemPanelsRenderer.drawPanelBox(g, p, box, new Rect(box.x() + 1, box.y() + 1, box.w() - 2, HEADER_H));
        }

        Font font = client.font;
        boolean shadow = trans || p.textShadow();
        int textMain = trans ? 0xFFF3F4F6 : p.textPrimary();
        int textMuted = trans ? 0xFF9CA3AF : p.textMuted();
        int textOk = trans ? 0xFF4ADE80 : p.okColor();
        int textWarn = trans ? 0xFFFBBF24 : p.warnColor();
        int textPartial = trans ? 0xFF38BDF8 : p.infoText();
        int accentCol = trans ? 0xFFFACC15 : p.accentText();

        SlimefunStackFactory stackFactory = SlimefunRecipeViewerClient.STACK_FACTORY;

        // Header: Target icon + Name xQty + done/total badge
        int curY = box.y() + 4;
        ItemStack targetIcon = iconForKey(stackFactory, summary.targetKey());
        g.fakeItem(targetIcon, box.x() + 5, curY + 1);

        String progressBadge = summary.allDone()
                ? "DONE"
                : summary.doneSteps() + "/" + summary.totalSteps();
        int badgeColor = summary.allDone() ? textOk : accentCol;
        int badgeW = font.width(progressBadge);

        int titleX = box.x() + 24;
        int maxTitleW = Math.max(24, box.x() + box.w() - badgeW - titleX - 8);
        String qtySuffix;
        if (summary.targetCount() > 1) {
            qtySuffix = " +" + (summary.targetCount() - 1);
        } else {
            String fullQty = " x" + CraftPlanner.formatStacks(summary.targetQty());
            String compactQty = " x" + summary.targetQty();
            qtySuffix = (maxTitleW - font.width(fullQty) >= 48) ? fullQty : compactQty;
        }
        int qtyW = font.width(qtySuffix);
        int maxNameW = Math.max(12, maxTitleW - qtyW);
        String trimmedName = PlannerState.truncateNameWithEllipsis(
                summary.targetName(), maxNameW, font::width, font::plainSubstrByWidth);
        g.text(font, trimmedName, titleX, curY + 5, textMain, shadow);
        g.text(font, qtySuffix, titleX + font.width(trimmedName), curY + 5, accentCol, shadow);
        g.text(font, progressBadge, box.x() + box.w() - badgeW - 6, curY + 5, badgeColor, shadow);

        curY += HEADER_H + 3;

        if (showSteps) {
            g.text(font, Component.translatable("sfrecipes.hud.steps_hdr"), box.x() + 6, curY + 1, accentCol, shadow);
            curY += SECTION_HDR_H;
            if (summary.allDone() || summary.visibleSteps().isEmpty()) {
                String msg = summary.totalSteps() == 0
                        ? Component.translatable("sfrecipes.planner.empty").getString()
                        : Component.translatable("sfrecipes.hud.all_done").getString();
                g.text(font, font.plainSubstrByWidth(msg, box.w() - 12), box.x() + 6, curY + 2, textOk, shadow);
                curY += EMPTY_LINE_H;
            } else {
                for (HudStepEntry entry : summary.visibleSteps()) {
                    CraftStep step = entry.step();
                    ItemStack icon = iconForKey(stackFactory, step.itemKey());
                    g.fakeItem(icon, box.x() + 5, curY);

                    int nx = box.x() + 24;
                    int availRowW = box.x() + box.w() - nx - 8 - 6;
                    String fullQtyText = stepQtyBadge(step, entry.readiness(), true);
                    String qtyText = (availRowW - font.width(fullQtyText) >= 64)
                            ? fullQtyText
                            : stepQtyBadge(step, entry.readiness(), false);
                    int qtyColor = switch (entry.readiness()) {
                        case FULL_READY -> textOk;
                        case PARTIAL_READY -> textPartial;
                        case MISSING -> step.usedFromInventory() > 0 ? textWarn : textMain;
                    };
                    int qw = font.width(qtyText);
                    int maxNw = Math.max(24, box.x() + box.w() - qw - nx - 8);
                    g.text(font, font.plainSubstrByWidth(step.displayName(), maxNw), nx, curY + 4, textMain, shadow);
                    g.text(font, qtyText, box.x() + box.w() - qw - 6, curY + 4, qtyColor, shadow);
                    curY += ROW_H;
                }
                if (summary.hiddenSteps() > 0) {
                    g.text(font, Component.translatable("sfrecipes.hud.more", summary.hiddenSteps()),
                            box.x() + 8, curY + 1, textMuted, shadow);
                    curY += MORE_LINE_H;
                }
            }
        }

        if (showRaw) {
            if (showSteps) {
                curY += 4;
            }
            g.text(font, Component.translatable("sfrecipes.hud.raw_hdr"), box.x() + 6, curY + 1, accentCol, shadow);
            curY += SECTION_HDR_H;
            if (summary.visibleRaw().isEmpty()) {
                g.text(font, font.plainSubstrByWidth(
                                Component.translatable("sfrecipes.hud.raw_ready").getString(), box.w() - 12),
                        box.x() + 6, curY + 2, textOk, shadow);
                curY += EMPTY_LINE_H;
            } else {
                for (RawMaterial rm : summary.visibleRaw()) {
                    ItemStack icon = iconForKey(stackFactory, rm.key());
                    g.fakeItem(icon, box.x() + 5, curY);

                    String remStr = PlannerState.compactQty(rm.remaining());
                    int rw = font.width(remStr);
                    int nx = box.x() + 24;
                    int maxNw = Math.max(24, box.x() + box.w() - rw - nx - 8);
                    String disp = rm.automated() ? "A " + rm.displayName() : rm.displayName();
                    int nameCol = rm.automated() ? textPartial : textMain;
                    g.text(font, font.plainSubstrByWidth(disp, maxNw), nx, curY + 4, nameCol, shadow);
                    g.text(font, remStr, box.x() + box.w() - rw - 6, curY + 4, textWarn, shadow);
                    curY += ROW_H;
                }
                if (summary.hiddenRaw() > 0) {
                    g.text(font, Component.translatable("sfrecipes.hud.more", summary.hiddenRaw()),
                            box.x() + 8, curY + 1, textMuted, shadow);
                    curY += MORE_LINE_H;
                }
            }
        }

        curY += 3;
        String openKey = SlimefunRecipeViewerClient.OPEN_PLANNER_MENU_KEY != null
                ? SlimefunRecipeViewerClient.OPEN_PLANNER_MENU_KEY.getTranslatedKeyMessage().getString()
                : "V";
        String hudKey = SlimefunRecipeViewerClient.TOGGLE_PLANNER_HUD_KEY != null
                ? SlimefunRecipeViewerClient.TOGGLE_PLANNER_HUD_KEY.getTranslatedKeyMessage().getString()
                : "H";
        int activeChests = TrackedChestState.activeChestCount(cfg, TrackedChestState.resolveServerId(client));
        String hint = activeChests > 0
                ? "[" + openKey + "] Plan  [" + hudKey + "] Hide  | Chests:" + activeChests
                : "[" + openKey + "] Planner   [" + hudKey + "] Hide HUD";
        g.text(font, font.plainSubstrByWidth(hint, box.w() - 12), box.x() + 6, curY + 1, textMuted, shadow);
        return box;
    }

    private static void renderMinerStatusStrip(
            GuiGraphicsExtractor g,
            Minecraft client,
            ViewerConfig cfg,
            Palette p,
            Rect plannerBox
    ) {
        String serverId = TrackedChestState.resolveServerId(client);
        String dim = client.level.dimension().identifier().toString();
        List<MinerAreaEntry> entries = MinerAreaState.entriesForDimension(cfg, serverId, dim);
        if (entries.isEmpty()) {
            return;
        }
        Font font = client.font;
        NextSuggestion best = cfg.minerNextSuggestionEnabled ? MinerAreaState.bestNextCenter(cfg, client) : null;
        String text;
        int accentCol;
        if (best != null) {
            int distM = (int) Math.round(Math.hypot(
                    (best.x() + 0.5) - client.player.getX(),
                    (best.z() + 0.5) - client.player.getZ()));
            text = "Miner [" + entries.size() + "] Next " + best.diameter() + "x" + best.diameter()
                    + ": " + best.coordsText() + " (" + distM + "m " + best.directionLabel() + ")";
            accentCol = cfg.transparentOverlay ? 0xFF4ADE80 : p.okColor();
        } else {
            text = "Miner Overlay: " + entries.size() + " area(s)";
            accentCol = cfg.transparentOverlay ? 0xFF38BDF8 : p.infoText();
        }

        int sw = Math.min(230, Math.max(96, font.width(text) + 12));
        int sh = 14;
        boolean anchorOnLeft = cfg.plannerHudAnchor == null
                || cfg.plannerHudAnchor == PlannerHudAnchor.TOP_LEFT
                || cfg.plannerHudAnchor == PlannerHudAnchor.MIDDLE_LEFT;
        int sx = 6;
        int sy = 20;
        if (plannerBox != null && anchorOnLeft && plannerBox.y() + plannerBox.h() + 4 + sh <= g.guiHeight() - 6) {
            sx = plannerBox.x();
            sy = plannerBox.y() + plannerBox.h() + 4;
        }
        Rect strip = new Rect(sx, sy, sw, sh);
        boolean trans = cfg.transparentOverlay;
        if (trans) {
            g.fill(strip.x(), strip.y(), strip.x() + strip.w(), strip.y() + strip.h(),
                    p.minecraftNative() ? 0x58000000 : 0x580B0F17);
            g.outline(strip.x(), strip.y(), strip.w(), strip.h(), 0x5522E55E);
        } else {
            ItemPanelsRenderer.drawPanelBox(g, p, strip, new Rect(strip.x() + 1, strip.y() + 1, strip.w() - 2, sh - 2));
        }
        g.text(font, font.plainSubstrByWidth(text, sw - 10), strip.x() + 5, strip.y() + 3,
                accentCol, trans || p.textShadow());
    }

    private static String stepQtyBadge(CraftStep step, Readiness readiness, boolean includeStacks) {
        String base = CraftPlanner.formatStepBadge(step, false, includeStacks);
        return switch (readiness) {
            case FULL_READY -> "▶ " + base;
            case PARTIAL_READY -> "▸ " + base;
            case MISSING -> base;
        };
    }

    private static ItemStack iconForKey(SlimefunStackFactory stackFactory, String key) {
        if (stackFactory == null || key == null || key.isBlank()) {
            return ItemStack.EMPTY;
        }
        if (key.startsWith("tag:")) {
            return stackFactory.getStackForVanilla(PlannerState.defaultTagIcon(key), 1);
        }
        return key.startsWith("minecraft:")
                ? stackFactory.getStackForVanilla(key, 1)
                : stackFactory.getStackForSlimefun(key, 1);
    }
}
