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
import id.arunika.sfrecipes.data.RecipeCard;
import id.arunika.sfrecipes.data.SlimefunData.RecipeTypeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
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
    // [hud-resep] ukuran kartu resep: petak 3x3 di kiri, bahan di kanan lalu berlanjut dua kolom di bawahnya
    private static final int CELL = 18;
    private static final int ING_H = 20;
    private static final int CARD_TITLE_H = 19;
    private static final int CARD_NEXT_STEPS = 3;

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

        RecipeCard pin = cfg.plannerHudVisible ? PlannerState.livePinnedCard(
                client, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY, cfg) : null;
        if (pin != null && !PlannerState.hasActivePlan(cfg)) {
            plannerBox = renderRecipePanel(g, client, cfg, p, null, pin);
        } else if (cfg.plannerHudVisible && PlannerState.hasActivePlan(cfg)) {
            HudSummary summary = PlannerState.getLiveHudSummary(
                    client,
                    SlimefunRecipeViewerClient.INDEX,
                    SlimefunRecipeViewerClient.STACK_FACTORY,
                    cfg
            );
            if (summary != null && (pin != null || cfg.plannerHudMode == PlannerHudMode.RECIPE)) {
                plannerBox = renderRecipePanel(g, client, cfg, p, summary, pin != null ? pin : PlannerState.liveStepCard());
            } else if (summary != null) {
                plannerBox = renderPlannerPanel(g, client, cfg, p, summary);
            }
        }

        if (cfg.minerAreaOverlayEnabled && cfg.minerHudVisible) {
            renderMinerStatusStrip(g, client, cfg, p, plannerBox);
        }
    }

    /**
     * [hud-resep] Recipe view: planner header (when a plan is active), the card, and a few next steps.
     * {@code card} is null when every planner step is done.
     */
    private static Rect renderRecipePanel(
            GuiGraphicsExtractor g,
            Minecraft client,
            ViewerConfig cfg,
            Palette p,
            HudSummary summary,
            RecipeCard card
    ) {
        List<HudStepEntry> next = summary == null ? List.of() : nextSteps(card);
        int headerH = summary != null ? HEADER_H + 3 : 0;
        int cardH = card != null ? cardHeight(card) : EMPTY_LINE_H;
        int baseH = 4 + headerH + cardH + 3 + FOOTER_H + 3;
        // layar kecil: langkah berikutnya dikurangi dulu supaya kartu resep tidak terpotong
        while (!next.isEmpty() && baseH + 4 + SECTION_HDR_H + next.size() * ROW_H > g.guiHeight() - 34) {
            next = next.subList(0, next.size() - 1);
        }
        int totalH = baseH + (next.isEmpty() ? 0 : 4 + SECTION_HDR_H + next.size() * ROW_H);
        Rect box = OverlayLayout.computePlannerHudRect(g.guiWidth(), g.guiHeight(), HUD_W, totalH, cfg.plannerHudAnchor);
        drawBox(g, cfg, p, box);

        Font font = client.font;
        Colors c = Colors.of(cfg, p);
        int curY = box.y() + 4;
        if (summary != null) {
            renderHeader(g, font, c, box, curY, summary);
            curY += headerH;
        }
        if (card != null) {
            renderCard(g, font, cfg, p, c, box, curY, card);
        } else {
            g.text(font, Component.translatable("sfrecipes.hud.all_done"), box.x() + 6, curY + 2, c.ok(), c.shadow());
        }
        curY += cardH;
        if (!next.isEmpty()) {
            curY += 4;
            g.text(font, Component.translatable("sfrecipes.hud.steps_hdr"), box.x() + 6, curY + 1, c.accent(), c.shadow());
            curY += SECTION_HDR_H;
            for (HudStepEntry entry : next) {
                renderStepRow(g, font, c, box, curY, entry);
                curY += ROW_H;
            }
        }
        curY += 3;
        String hide = "[" + keyName(SlimefunRecipeViewerClient.TOGGLE_PLANNER_HUD_KEY, "H") + "] Hide";
        String hint;
        if (card != null && card.pinned()) {
            hint = "[" + keyName(SlimefunRecipeViewerClient.PIN_RECIPE_KEY, "Y") + "] Unpin  " + hide;
        } else {
            // tanda panah dipakai kalau tombolnya masih bawaan, karena "Left Arrow" terlalu panjang untuk HUD
            hint = "[" + keyName(SlimefunRecipeViewerClient.PREV_STEP_KEY, "<").replace("Left Arrow", "<")
                    + "/" + keyName(SlimefunRecipeViewerClient.NEXT_STEP_KEY, ">").replace("Right Arrow", ">") + "] Step  ["
                    + keyName(SlimefunRecipeViewerClient.OPEN_PLANNER_MENU_KEY, "V") + "] Plan  " + hide;
        }
        g.text(font, font.plainSubstrByWidth(hint, box.w() - 12), box.x() + 6, curY + 1, c.muted(), c.shadow());
        return box;
    }

    /** Steps after the shown one, or simply the first ones while a pinned recipe takes the card. */
    private static List<HudStepEntry> nextSteps(RecipeCard card) {
        List<HudStepEntry> steps = PlannerState.liveSteps();
        int from = card == null || card.pinned() ? 0 : Math.min(card.position(), steps.size());
        return steps.subList(from, Math.min(steps.size(), from + CARD_NEXT_STEPS));
    }

    private static int gridDim(RecipeCard card) {
        return card.recipe().grid().size() == 36 ? 6 : 3;
    }

    /** Ingredient rows that fit beside the grid; a 6x6 grid leaves no room there. */
    private static int besideRows(RecipeCard card) {
        return gridDim(card) == 3 ? 3 : 0;
    }

    /** Height of the grid, or of the ingredient rows beside it when those are taller. */
    private static int gridHeight(RecipeCard card) {
        return Math.max(gridDim(card) * CELL, Math.min(besideRows(card), card.ingredients().size()) * ING_H);
    }

    private static int cardHeight(RecipeCard card) {
        int below = Math.max(0, card.ingredients().size() - besideRows(card));
        return CARD_TITLE_H + 11 + gridHeight(card) + 2 + (below + 1) / 2 * ING_H;
    }

    private static void renderCard(
            GuiGraphicsExtractor g,
            Font font,
            ViewerConfig cfg,
            Palette p,
            Colors c,
            Rect box,
            int y,
            RecipeCard card
    ) {
        SlimefunStackFactory stackFactory = SlimefunRecipeViewerClient.STACK_FACTORY;
        g.fakeItem(iconForKey(stackFactory, card.itemKey()), box.x() + 5, y);
        String qty = "x" + card.qty();
        int qx = box.x() + box.w() - font.width(qty) - 6;
        String name = PlannerState.truncateNameWithEllipsis(card.displayName(), qx - box.x() - 28,
                font::width, font::plainSubstrByWidth);
        g.text(font, name, box.x() + 24, y + 4, c.main(), c.shadow());
        g.text(font, qty, qx, y + 4, c.accent(), c.shadow());
        y += CARD_TITLE_H;

        String badge = card.pinned() ? Component.translatable("sfrecipes.hud.pinned").getString()
                : card.position() + "/" + card.total();
        int bx = box.x() + box.w() - font.width(badge) - 6;
        RecipeTypeDef rt = SlimefunRecipeViewerClient.INDEX.getRecipeType(card.recipe().recipeType());
        String machine = rt != null ? rt.name() : card.recipe().recipeType();
        g.text(font, PlannerState.truncateNameWithEllipsis(machine, bx - box.x() - 10, font::width, font::plainSubstrByWidth),
                box.x() + 6, y, c.partial(), c.shadow());
        g.text(font, badge, bx, y, c.muted(), c.shadow());
        y += 11;

        long now = System.currentTimeMillis();
        int dim = gridDim(card);
        List<SlotIngredient> grid = card.recipe().grid();
        for (int i = 0; i < dim * dim; i++) {
            int sx = box.x() + 5 + i % dim * CELL;
            int sy = y + i / dim * CELL;
            if (cfg.transparentOverlay) {
                // petak kosong harus tetap terlihat, karena posisi bahan menentukan resep berpola
                g.fill(sx, sy, sx + CELL - 1, sy + CELL - 1, 0x60000000);
            } else {
                MinecraftGuiDraw.drawItemSlot(g, p, new Rect(sx, sy, CELL, CELL), false, false, false);
            }
            SlotIngredient slot = i < grid.size() ? grid.get(i) : null;
            if (slot != null) {
                ItemStack st = stackFactory.getStackForSlot(slot, now);
                g.fakeItem(st, sx + 1, sy + 1);
                if (slot.count() > 1) {
                    g.itemDecorations(font, st, sx + 1, sy + 1, PlannerState.compactQty(slot.count()));
                }
            }
        }

        int beside = besideRows(card);
        int belowY = y + gridHeight(card) + 2;
        for (int i = 0; i < card.ingredients().size(); i++) {
            RecipeCard.Ingredient ing = card.ingredients().get(i);
            int ix;
            int iy;
            int right;
            if (i < beside) {
                ix = box.x() + 5 + dim * CELL + 5;
                iy = y + i * ING_H;
                right = box.x() + box.w() - 5;
            } else {
                int col = (i - beside) % 2;
                ix = box.x() + 5 + col * 85;
                iy = belowY + (i - beside) / 2 * ING_H;
                right = ix + 83;
            }
            if (ing.slot() != null) {
                g.fakeItem(stackFactory.getStackForSlot(ing.slot(), now), ix, iy + 1);
            }
            String label = ing.key().startsWith("tag:") && ing.slot() != null
                    ? ing.slot().name() : SlimefunRecipeViewerClient.INDEX.getDisplayName(ing.key());
            g.text(font, PlannerState.truncateNameWithEllipsis(label, right - ix - 19, font::width, font::plainSubstrByWidth),
                    ix + 19, iy, c.main(), c.shadow());
            g.text(font, PlannerState.compactQty(ing.have()) + "/" + PlannerState.compactQty(ing.need()),
                    ix + 19, iy + 9, ing.enough() ? c.ok() : c.warn(), c.shadow());
        }
    }

    private static String keyName(KeyMapping key, String fallback) {
        return key != null ? key.getTranslatedKeyMessage().getString() : fallback;
    }

    /** Text colours of the HUD, brighter on the transparent background. */
    private record Colors(int main, int muted, int ok, int warn, int partial, int accent, boolean shadow) {
        static Colors of(ViewerConfig cfg, Palette p) {
            return cfg.transparentOverlay
                    ? new Colors(0xFFF3F4F6, 0xFF9CA3AF, 0xFF4ADE80, 0xFFFBBF24, 0xFF38BDF8, 0xFFFACC15, true)
                    : new Colors(p.textPrimary(), p.textMuted(), p.okColor(), p.warnColor(), p.infoText(), p.accentText(),
                            p.textShadow());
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

        drawBox(g, cfg, p, box);
        Font font = client.font;
        Colors c = Colors.of(cfg, p);
        boolean shadow = c.shadow();
        int textMain = c.main();
        int textMuted = c.muted();
        int textOk = c.ok();
        int textWarn = c.warn();
        int textPartial = c.partial();
        int accentCol = c.accent();
        SlimefunStackFactory stackFactory = SlimefunRecipeViewerClient.STACK_FACTORY;

        int curY = box.y() + 4;
        renderHeader(g, font, c, box, curY, summary);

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
                    renderStepRow(g, font, c, box, curY, entry);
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

    private static void drawBox(GuiGraphicsExtractor g, ViewerConfig cfg, Palette p, Rect box) {
        if (cfg.transparentOverlay) {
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
    }

    private static void renderHeader(GuiGraphicsExtractor g, Font font, Colors c, Rect box, int y, HudSummary summary) {
        // Header: Target icon + Name xQty + done/total badge
        ItemStack targetIcon = iconForKey(SlimefunRecipeViewerClient.STACK_FACTORY, summary.targetKey());
        g.fakeItem(targetIcon, box.x() + 5, y + 1);

        String progressBadge = summary.allDone()
                ? "DONE"
                : summary.doneSteps() + "/" + summary.totalSteps();
        int badgeColor = summary.allDone() ? c.ok() : c.accent();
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
        g.text(font, trimmedName, titleX, y + 5, c.main(), c.shadow());
        g.text(font, qtySuffix, titleX + font.width(trimmedName), y + 5, c.accent(), c.shadow());
        g.text(font, progressBadge, box.x() + box.w() - badgeW - 6, y + 5, badgeColor, c.shadow());
    }

    private static void renderStepRow(GuiGraphicsExtractor g, Font font, Colors c, Rect box, int y, HudStepEntry entry) {
        CraftStep step = entry.step();
        ItemStack icon = iconForKey(SlimefunRecipeViewerClient.STACK_FACTORY, step.itemKey());
        g.fakeItem(icon, box.x() + 5, y);

        int nx = box.x() + 24;
        int availRowW = box.x() + box.w() - nx - 8 - 6;
        String fullQtyText = stepQtyBadge(step, entry.readiness(), true);
        String qtyText = (availRowW - font.width(fullQtyText) >= 64)
                ? fullQtyText
                : stepQtyBadge(step, entry.readiness(), false);
        int qtyColor = switch (entry.readiness()) {
            case FULL_READY -> c.ok();
            case PARTIAL_READY -> c.partial();
            case MISSING -> step.usedFromInventory() > 0 ? c.warn() : c.main();
        };
        int qw = font.width(qtyText);
        int maxNw = Math.max(24, box.x() + box.w() - qw - nx - 8);
        g.text(font, font.plainSubstrByWidth(step.displayName(), maxNw), nx, y + 4, c.main(), c.shadow());
        g.text(font, qtyText, box.x() + box.w() - qw - 6, y + 4, qtyColor, c.shadow());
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
