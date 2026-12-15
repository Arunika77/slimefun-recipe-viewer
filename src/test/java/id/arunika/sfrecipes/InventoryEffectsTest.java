package id.arunika.sfrecipes;

import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.ui.InventoryEffectsHelper;
import id.arunika.sfrecipes.ui.InventoryEffectsMode;
import id.arunika.sfrecipes.ui.OverlayLayout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies Inventory potion-effect layout bounds and Mixin registration invariants
 * so active effect cards never collide with the right-hand Slimefun item panel.
 */
class InventoryEffectsTest {

    @Test
    void compactModesFitInGapWithoutOverlappingRightPanel() {
        // 1920x1080 @ guiScale=3 -> 640x360 scaled, inventory imageWidth=176 -> right edge 408, right panel x=462 (gap=50px)
        int screenW = 640;
        int screenH = 360;
        int cRight = (screenW - 176) / 2 + 176; // 408
        int effectLeft = cRight + InventoryEffectsHelper.VANILLA_EFFECT_GAP; // 410

        var rightPanel = OverlayLayout.computeRightPanel(screenW, screenH, cRight, 9, 20);
        assertTrue(rightPanel.visible());
        assertEquals(462, rightPanel.panel().x());

        int noBgEdge = InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.COMPACT_NO_BG, true, screenW, screenH, cRight, 9, 20);
        int noBgAvail = noBgEdge - effectLeft;
        assertEquals(460, noBgEdge);
        assertTrue(noBgAvail >= InventoryEffectsHelper.VANILLA_COMPACT_WIDTH,
                "50px gap must keep compact 32x32 icon visible");
        assertTrue(noBgAvail < InventoryEffectsHelper.VANILLA_FULL_THRESHOLD,
                "Must stay below 120px so vanilla uses compact 32x32 mode instead of wide bars");
        assertTrue(effectLeft + InventoryEffectsHelper.VANILLA_COMPACT_WIDTH <= rightPanel.panel().x(),
                "Compact 32x32 icon must stay strictly left of right panel");

        int compactEdge = InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.COMPACT, true, screenW, screenH, cRight, 9, 20);
        assertEquals(noBgEdge, compactEdge);
    }

    @Test
    void hidesCompactIconWhenGapIsTooNarrowAndStaysCompactOnUltrawide() {
        // 1280x720 @ guiScale=3 -> ~427x240, inventory right=301 -> gap before right panel is < 32px
        int narrowW = 427;
        int narrowH = 240;
        int narrowRight = (narrowW - 176) / 2 + 176; // 301
        int narrowLeft = narrowRight + InventoryEffectsHelper.VANILLA_EFFECT_GAP;

        int effNarrow = InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.COMPACT_NO_BG, true, narrowW, narrowH, narrowRight, 9, 20);
        assertTrue(effNarrow - narrowLeft < InventoryEffectsHelper.VANILLA_COMPACT_WIDTH,
                "Insufficient gap must suppress effect rendering so icons never touch the item grid");

        // Ultrawide 2560x1440 @ guiScale=2 -> 1280x720: gap > 300px, yet COMPACT_NO_BG stays < 120 (compact icon)
        int ultraW = 1280;
        int ultraH = 720;
        int ultraRight = (ultraW - 176) / 2 + 176; // 728
        int ultraLeft = ultraRight + InventoryEffectsHelper.VANILLA_EFFECT_GAP;
        int effUltra = InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.COMPACT_NO_BG, true, ultraW, ultraH, ultraRight, 9, 20);
        int ultraAvail = effUltra - ultraLeft;
        assertTrue(ultraAvail >= InventoryEffectsHelper.VANILLA_COMPACT_WIDTH
                && ultraAvail < InventoryEffectsHelper.VANILLA_FULL_THRESHOLD);
    }

    @Test
    void respectsHiddenVanillaAndOverlayToggleTransitions() {
        int screenW = 640;
        int screenH = 360;
        int cRight = 408;

        // HIDDEN suppresses while overlay visible, restores vanilla when overlay hidden (Ctrl+O)
        assertEquals(0, InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.HIDDEN, true, screenW, screenH, cRight, 9, 20));
        assertEquals(screenW, InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.HIDDEN, false, screenW, screenH, cRight, 9, 20));

        // COMPACT restores full width when overlay is toggled off; COMPACT_NO_BG stays compact
        assertEquals(screenW, InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.COMPACT, false, screenW, screenH, cRight, 9, 20));
        int noBgOffEdge = InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.COMPACT_NO_BG, false, screenW, screenH, cRight, 9, 20);
        assertTrue(noBgOffEdge - (cRight + InventoryEffectsHelper.VANILLA_EFFECT_GAP)
                < InventoryEffectsHelper.VANILLA_FULL_THRESHOLD);

        // VANILLA always returns raw screenW
        assertEquals(screenW, InventoryEffectsHelper.computeEffectiveRightEdge(
                InventoryEffectsMode.VANILLA, true, screenW, screenH, cRight, 9, 20));

        ViewerConfig cfg = new ViewerConfig();
        assertTrue(InventoryEffectsHelper.shouldHideEffectBackground(cfg));
        cfg.inventoryEffects = InventoryEffectsMode.COMPACT;
        assertFalse(InventoryEffectsHelper.shouldHideEffectBackground(cfg));
        cfg.inventoryEffects = InventoryEffectsMode.VANILLA;
        assertFalse(InventoryEffectsHelper.shouldHideEffectBackground(cfg));
    }

    @Test
    void configDefaultsToCompactNoBgAndMixinIsRegistered(@TempDir Path tempDir) throws Exception {
        Path legacyFile = tempDir.resolve("legacy-v1242.json");
        Files.writeString(legacyFile, "{\"overlayVisible\": true, \"maxColumns\": 9}", StandardCharsets.UTF_8);

        ViewerConfig loaded = ViewerConfig.load(legacyFile);
        assertEquals(InventoryEffectsMode.COMPACT_NO_BG, loaded.inventoryEffects);

        String mixinsJson = Files.readString(Path.of("src/main/resources/slimefunrecipeviewer.mixins.json"));
        assertTrue(mixinsJson.contains("\"EffectsInInventoryMixin\""),
                "EffectsInInventoryMixin must be registered in slimefunrecipeviewer.mixins.json");
    }
}
