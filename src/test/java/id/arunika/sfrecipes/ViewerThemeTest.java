package id.arunika.sfrecipes;

import id.arunika.sfrecipes.ui.ViewerTheme;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ViewerThemeTest {
    @Test
    void defaultsAndAutoThemeUseNativeMinecraftUi() {
        assertEquals(
                ViewerTheme.VANILLA,
                ViewerTheme.detectAutoPackTheme(List.of("vanilla", "file/§bTo Infinity 26.2 [Neo Brutalism Dark].zip"))
        );
        assertEquals(
                ViewerTheme.VANILLA,
                ViewerTheme.detectAutoPackTheme(List.of("vanilla", "file/§bTo Infinity 26.2 [Neo Brutalism Light].zip"))
        );
        assertEquals(
                ViewerTheme.VANILLA,
                ViewerTheme.detectAutoPackTheme(List.of("vanilla"))
        );
        assertEquals(ViewerTheme.VANILLA, new id.arunika.sfrecipes.config.ViewerConfig().theme);
        assertEquals(ViewerTheme.VANILLA, ViewerTheme.resolve(ViewerTheme.AUTO, List.of("vanilla")));
        assertEquals(ViewerTheme.NEO_BRUTAL_DARK, ViewerTheme.resolve(ViewerTheme.NEO_BRUTAL_DARK, List.of("vanilla")));
        assertEquals(ViewerTheme.NEO_BRUTAL_LIGHT, ViewerTheme.resolve(ViewerTheme.NEO_BRUTAL_LIGHT, List.of("vanilla")));
    }

    /**
     * Light and Minecraft UI palettes draw dark text on light/gray panels, so drop shadows
     * smear characters, and every semantic foreground color must satisfy WCAG contrast.
     */
    @Test
    void allPalettesMeetWcagContrastAndShadowInvariants() {
        assertTrue(ViewerTheme.NEO_BRUTAL_DARK.palette().textShadow());
        assertFalse(ViewerTheme.NEO_BRUTAL_LIGHT.palette().textShadow());
        assertFalse(ViewerTheme.VANILLA.palette().textShadow());

        assertTrue(ViewerTheme.VANILLA.palette().minecraftNative());
        assertFalse(ViewerTheme.NEO_BRUTAL_DARK.palette().minecraftNative());
        assertFalse(ViewerTheme.NEO_BRUTAL_LIGHT.palette().minecraftNative());

        for (ViewerTheme theme : new ViewerTheme[]{
                ViewerTheme.NEO_BRUTAL_DARK,
                ViewerTheme.NEO_BRUTAL_LIGHT,
                ViewerTheme.VANILLA
        }) {
            Palette p = theme.palette();
            int basePanel = composite(p.panelBg(), 0xFF202020);
            int headerBg = composite(p.headerBg(), basePanel);
            int buttonBg = composite(p.buttonBg(), basePanel);
            int slotBg = composite(p.slotBg(), headerBg);
            int searchBg = composite(p.searchBg(), basePanel);
            int tabActiveBg = composite(p.tabActiveBg(), basePanel);
            int selBg = composite(p.selectedBg(), headerBg);
            int infoBg = composite(p.infoBg(), headerBg);

            for (int bg : new int[]{basePanel, headerBg, buttonBg, slotBg, searchBg, tabActiveBg}) {
                assertContrast(theme + " textPrimary on " + hex(bg), p.textPrimary(), bg, 4.5);
            }
            for (int bg : new int[]{basePanel, headerBg, slotBg}) {
                assertContrast(theme + " textMuted on " + hex(bg), p.textMuted(), bg, 3.8);
                assertContrast(theme + " hintColor on " + hex(bg), p.hintColor(), bg, 3.8);
            }
            for (int bg : new int[]{basePanel, headerBg, buttonBg, slotBg, searchBg}) {
                assertContrast(theme + " accentText on " + hex(bg), p.accentText(), bg, 4.5);
                assertContrast(theme + " infoText on " + hex(bg), p.infoText(), bg, 4.5);
                assertContrast(theme + " okColor on " + hex(bg), p.okColor(), bg, 4.5);
                assertContrast(theme + " warnColor on " + hex(bg), p.warnColor(), bg, 4.5);
                assertContrast(theme + " dangerText on " + hex(bg), p.dangerText(), bg, 4.5);
            }
            assertContrast(theme + " accentText on selectedBg", p.accentText(), selBg, 4.5);
            assertContrast(theme + " infoText on infoBg", p.infoText(), infoBg, 4.5);
            assertContrast(theme + " onAccentText on okColor", p.onAccentText(), p.okColor(), 4.5);
            assertContrast(theme + " onAccentText on infoText", p.onAccentText(), p.infoText(), 4.5);
        }
    }

    /**
     * {@code GuiGraphicsExtractor.centeredText} hardcodes {@code shadow = true}, which smudges
     * dark text in Light and Classic themes. Themed screens must route through {@code drawCenteredLabel}.
     */
    @Test
    void themedUiScreensNeverCallForcedShadowCenteredText() throws IOException {
        Path uiRoot = Path.of("src/main/java/id/arunika/sfrecipes/ui");
        for (String file : List.of(
                "ItemPanelsRenderer.java",
                "RecipeViewerScreen.java",
                "CraftPlannerScreen.java",
                "WikiScreen.java",
                "GceGeneticsWikiScreen.java",
                "CultivationBreedingWikiScreen.java",
                "SlimeTinkerWikiScreen.java",
                "NetworksWikiScreen.java", "SlimefunWikiScreen.java", "GuideRecipesScreen.java",
                "ContainerOverlayController.java",
                "MinecraftGuiDraw.java"
        )) {
            String content = Files.readString(uiRoot.resolve(file));
            assertFalse(content.contains(".centeredText("),
                    file + " must not call forced-shadow GuiGraphicsExtractor.centeredText(");
        }
    }

    /**
     * Minecraft UI draws black {@code widget/text_field} sprites behind search boxes, so dark text
     * colors like {@code #383838} would vanish unless search fields switch to light text + shadow.
     */
    @Test
    void minecraftNativeSearchBoxesEnforceLightTextOnDarkTextFieldSprite() throws IOException {
        Path uiRoot = Path.of("src/main/java/id/arunika/sfrecipes/ui");
        String mcDraw = Files.readString(uiRoot.resolve("MinecraftGuiDraw.java"));
        assertTrue(mcDraw.contains("\"widget/button\""), "MinecraftGuiDraw must use vanilla widget/button sprite");
        assertTrue(mcDraw.contains("\"widget/text_field\""), "MinecraftGuiDraw must use vanilla widget/text_field sprite");

        String panels = Files.readString(uiRoot.resolve("ItemPanelsRenderer.java"));
        assertTrue(panels.contains("boolean darkField = trans || p.minecraftNative();"),
                "ItemPanelsRenderer searchBox must force light shadowed text in Minecraft UI mode");

        String wiki = Files.readString(uiRoot.resolve("WikiScreen.java"));
        assertTrue(wiki.contains("boolean darkField = p.minecraftNative();"),
                "WikiScreen filterBox must force light shadowed text in Minecraft UI mode");

        assertTrue(mcDraw.contains("drawGearButton"),
                "MinecraftGuiDraw must define pixel-art drawGearButton for settings");
        assertTrue(panels.contains("MinecraftGuiDraw.drawGearButton(") && !panels.contains("lay.actionBtn(), \"*\""),
                "ItemPanelsRenderer settings action button must render gear icon instead of '*'");
    }

    private static void assertContrast(String label, int fgArgb, int bgArgb, double minRatio) {
        double ratio = contrastRatio(fgArgb, bgArgb);
        assertTrue(ratio >= minRatio,
                label + " contrast too low: " + String.format("%.2f", ratio) + " < " + minRatio
                        + " (fg=" + hex(fgArgb) + ", bg=" + hex(bgArgb) + ")");
    }

    private static String hex(int argb) {
        return String.format("#%08X", argb);
    }

    private static int composite(int fgArgb, int bgRgb) {
        double a = ((fgArgb >>> 24) & 0xFF) / 255.0;
        int r = (int) Math.round(((fgArgb >>> 16) & 0xFF) * a + ((bgRgb >>> 16) & 0xFF) * (1.0 - a));
        int g = (int) Math.round(((fgArgb >>> 8) & 0xFF) * a + ((bgRgb >>> 8) & 0xFF) * (1.0 - a));
        int b = (int) Math.round((fgArgb & 0xFF) * a + (bgRgb & 0xFF) * (1.0 - a));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static double relativeLuminance(int rgb) {
        double r = linearize(((rgb >>> 16) & 0xFF) / 255.0);
        double g = linearize(((rgb >>> 8) & 0xFF) / 255.0);
        double b = linearize((rgb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearize(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double contrastRatio(int c1, int c2) {
        double l1 = relativeLuminance(c1);
        double l2 = relativeLuminance(c2);
        double hi = Math.max(l1, l2);
        double lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }
}
