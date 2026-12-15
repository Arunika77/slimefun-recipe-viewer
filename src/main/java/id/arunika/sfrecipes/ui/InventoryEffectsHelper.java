package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.ui.OverlayLayout.PanelLayout;

/**
 * Pure-Java geometry and visibility helper for vanilla inventory potion effects.
 * Clamps available width before Slimefun Recipe Viewer's right panel so potion cards
 * switch to compact 32x32 icons instead of overlapping the item grid, and optionally
 * suppresses their background sprite.
 */
public final class InventoryEffectsHelper {
    public static final int VANILLA_EFFECT_GAP = 2;
    public static final int VANILLA_COMPACT_WIDTH = 32;
    public static final int VANILLA_FULL_THRESHOLD = 120;

    private InventoryEffectsHelper() {
    }

    public static InventoryEffectsMode resolveMode(ViewerConfig config) {
        return config != null && config.inventoryEffects != null
                ? config.inventoryEffects
                : InventoryEffectsMode.COMPACT_NO_BG;
    }

    public static boolean shouldHideEffectBackground(ViewerConfig config) {
        return resolveMode(config) == InventoryEffectsMode.COMPACT_NO_BG;
    }

    public static int computeEffectiveRightEdge(
            ViewerConfig config,
            RecipeIndex index,
            int screenW,
            int screenH,
            int containerRight
    ) {
        InventoryEffectsMode mode = resolveMode(config);
        boolean overlayVisible = config == null || config.overlayVisible;
        int maxColumns = config != null ? config.maxColumns : 9;
        int tabCount = index != null ? index.filterTabs().size() : 0;
        return computeEffectiveRightEdge(mode, overlayVisible, screenW, screenH, containerRight, maxColumns, tabCount);
    }

    public static int computeEffectiveRightEdge(
            InventoryEffectsMode mode,
            boolean overlayVisible,
            int screenW,
            int screenH,
            int containerRight,
            int maxColumns,
            int tabCount
    ) {
        InventoryEffectsMode m = mode != null ? mode : InventoryEffectsMode.COMPACT_NO_BG;
        if (m == InventoryEffectsMode.VANILLA) {
            return screenW;
        }
        if (m == InventoryEffectsMode.HIDDEN) {
            return overlayVisible ? 0 : screenW;
        }
        if (m == InventoryEffectsMode.COMPACT && !overlayVisible) {
            return screenW;
        }

        int effectLeft = containerRight + VANILLA_EFFECT_GAP;
        int rightLimit = screenW;
        if (overlayVisible) {
            PanelLayout rightPanel = OverlayLayout.computeRightPanel(
                    screenW, screenH, containerRight, maxColumns, tabCount);
            if (rightPanel.visible()) {
                rightLimit = Math.min(screenW, rightPanel.panel().x() - VANILLA_EFFECT_GAP);
            }
        }

        int availableGap = rightLimit - effectLeft;
        if (availableGap < VANILLA_COMPACT_WIDTH) {
            return rightLimit;
        }
        // Returning at most (effectLeft + 119) keeps availableWidth < 120 so vanilla
        // renders compact 32x32 icons with hover tooltips instead of wide bars.
        return Math.min(rightLimit, effectLeft + (VANILLA_FULL_THRESHOLD - 1));
    }
}
