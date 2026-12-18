package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Shared UI primitive renderer supporting authentic vanilla Minecraft container styling
 * (9-sliced native sprites, 3D beveled frames, recessed slots, and fused folder tabs)
 * alongside Neo Brutalism themes.
 */
public final class MinecraftGuiDraw {
    public static final Identifier BUTTON_SPRITE = Identifier.withDefaultNamespace("widget/button");
    public static final Identifier BUTTON_HOVER_SPRITE = Identifier.withDefaultNamespace("widget/button_highlighted");
    public static final Identifier BUTTON_DISABLED_SPRITE = Identifier.withDefaultNamespace("widget/button_disabled");
    public static final Identifier TEXT_FIELD_SPRITE = Identifier.withDefaultNamespace("widget/text_field");
    public static final Identifier TEXT_FIELD_HOVER_SPRITE = Identifier.withDefaultNamespace("widget/text_field_highlighted");

    public static final int MC_PANEL_BG = 0xFFC6C6C6;
    public static final int MC_INSET_BG = 0xFFD2D2D2;
    public static final int MC_HIGHLIGHT = 0xFFFFFFFF;
    public static final int MC_SHADOW = 0xFF555555;
    public static final int MC_OUTLINE = 0xFF000000;
    public static final int MC_SLOT_BG = 0xFF8B8B8B;
    public static final int MC_SLOT_SHADOW = 0xFF373737;
    public static final int MC_SLOT_HOVER = 0x80FFFFFF;
    public static final int MC_CATALYST_BG = 0xFF9673BD;
    public static final int MC_TAB_INACTIVE = 0xFF9A9A9A;
    public static final int MC_TAB_HOVER = 0xFFAEAEAE;

    private MinecraftGuiDraw() {
    }

    public static void drawPanel(GuiGraphicsExtractor g, Palette p, Rect panel, Rect header) {
        if (panel == null || panel.w() <= 0 || panel.h() <= 0) {
            return;
        }
        if (!p.minecraftNative()) {
            if (p.hardShadow() != 0) {
                g.fill(panel.x() + 2, panel.y() + 2, panel.x() + panel.w() + 2, panel.y() + panel.h() + 2, p.hardShadow());
            }
            g.fill(panel.x(), panel.y(), panel.x() + panel.w(), panel.y() + panel.h(), p.panelBg());
            if (header != null && header.w() > 0) {
                g.fill(panel.x() + 1, panel.y() + 1, panel.x() + panel.w() - 1, header.y() + header.h(), p.headerBg());
            }
            if (p.topAccent() != 0) {
                g.fill(panel.x() + 1, panel.y() + 1, panel.x() + panel.w() - 1, panel.y() + 3, p.topAccent());
            }
            g.outline(panel.x(), panel.y(), panel.w(), panel.h(), p.panelBorder());
            return;
        }

        int x = panel.x();
        int y = panel.y();
        int w = panel.w();
        int h = panel.h();
        if (w < 8 || h < 8) {
            g.fill(x, y, x + w, y + h, MC_PANEL_BG);
            g.outline(x, y, w, h, MC_OUTLINE);
            return;
        }

        int x2 = x + w;
        int y2 = y + h;

        // Interior container face matching Mojang generic_54 / inventory rounded window
        g.fill(x + 2, y + 1, x2 - 2, y2 - 1, MC_PANEL_BG);
        g.fill(x + 1, y + 2, x2 - 1, y2 - 2, MC_PANEL_BG);

        // 2px top-left white highlight bevel with stepped inner corner
        g.fill(x + 2, y + 1, x2 - 3, y + 3, MC_HIGHLIGHT);
        g.fill(x + 1, y + 2, x + 3, y2 - 3, MC_HIGHLIGHT);
        g.fill(x + 3, y + 3, x + 4, y + 4, MC_HIGHLIGHT);

        // 2px bottom-right dark gray shadow bevel with stepped inner corner
        g.fill(x + 3, y2 - 3, x2 - 2, y2 - 1, MC_SHADOW);
        g.fill(x2 - 3, y + 3, x2 - 1, y2 - 2, MC_SHADOW);
        g.fill(x2 - 4, y2 - 4, x2 - 3, y2 - 3, MC_SHADOW);

        // Diagonal corner transition pixels matching Mojang GUI bitmap
        g.fill(x2 - 3, y + 1, x2 - 2, y + 2, MC_PANEL_BG);
        g.fill(x2 - 3, y + 2, x2 - 2, y + 3, MC_PANEL_BG);
        g.fill(x2 - 2, y + 2, x2 - 1, y + 3, MC_SHADOW);
        g.fill(x + 1, y2 - 3, x + 2, y2 - 2, MC_HIGHLIGHT);
        g.fill(x + 2, y2 - 3, x + 3, y2 - 2, MC_PANEL_BG);
        g.fill(x + 2, y2 - 2, x + 3, y2 - 1, MC_SHADOW);

        // Outer 1px pixel-rounded black border
        g.fill(x + 2, y, x2 - 2, y + 1, MC_OUTLINE);
        g.fill(x + 2, y2 - 1, x2 - 2, y2, MC_OUTLINE);
        g.fill(x, y + 2, x + 1, y2 - 2, MC_OUTLINE);
        g.fill(x2 - 1, y + 2, x2, y2 - 2, MC_OUTLINE);
        g.fill(x + 1, y + 1, x + 2, y + 2, MC_OUTLINE);
        g.fill(x2 - 2, y + 1, x2 - 1, y + 2, MC_OUTLINE);
        g.fill(x + 1, y2 - 2, x + 2, y2 - 1, MC_OUTLINE);
        g.fill(x2 - 2, y2 - 2, x2 - 1, y2 - 1, MC_OUTLINE);
    }

    public static void drawInsetPanel(GuiGraphicsExtractor g, Palette p, Rect r, int neoBg, int neoBorder) {
        if (r == null || r.w() <= 0 || r.h() <= 0) {
            return;
        }
        if (!p.minecraftNative()) {
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), neoBg);
            g.outline(r.x(), r.y(), r.w(), r.h(), neoBorder);
            return;
        }
        int x = r.x();
        int y = r.y();
        int x2 = x + r.w();
        int y2 = y + r.h();
        g.fill(x + 1, y + 1, x2 - 1, y2 - 1, MC_INSET_BG);
        drawRecessedBevel(g, x, y, x2, y2, MC_SHADOW, MC_HIGHLIGHT, MC_PANEL_BG);
    }

    public static void drawCard(GuiGraphicsExtractor g, Palette p, Rect r, int bg, int border, boolean highlightBorder) {
        if (r == null || r.w() <= 0 || r.h() <= 0) {
            return;
        }
        if (!p.minecraftNative()) {
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
            if (highlightBorder || border != 0) {
                g.outline(r.x(), r.y(), r.w(), r.h(), border);
            }
            return;
        }
        int x = r.x();
        int y = r.y();
        int x2 = x + r.w();
        int y2 = y + r.h();
        g.fill(x, y, x2, y2, bg);
        if (highlightBorder) {
            g.outline(x, y, r.w(), r.h(), border);
        } else {
            drawRecessedBevel(g, x, y, x2, y2, 0xFFEFEFEF, 0xFF707070, bg);
        }
    }

    public static void drawItemSlot(
            GuiGraphicsExtractor g,
            Palette p,
            Rect slot,
            boolean hovered,
            boolean catalyst,
            boolean transparent
    ) {
        if (slot == null || slot.w() <= 0 || slot.h() <= 0) {
            return;
        }
        if (!p.minecraftNative()) {
            if (transparent) {
                if (hovered) {
                    g.fill(slot.x(), slot.y(), slot.x() + slot.w(), slot.y() + slot.h(), p.slotHoverBg());
                    g.outline(slot.x(), slot.y(), slot.w(), slot.h(), p.slotHoverBorder());
                }
                return;
            }
            g.fill(slot.x(), slot.y(), slot.x() + slot.w(), slot.y() + slot.h(),
                    hovered ? p.slotHoverBg() : (catalyst ? p.catalystBg() : p.slotBg()));
            if (hovered || catalyst || p.slotBorder() != 0) {
                g.outline(slot.x(), slot.y(), slot.w(), slot.h(),
                        hovered ? p.slotHoverBorder() : (catalyst ? p.catalystBorder() : p.slotBorder()));
            }
            return;
        }

        int x = slot.x();
        int y = slot.y();
        int x2 = x + slot.w();
        int y2 = y + slot.h();
        if (transparent) {
            if (hovered) {
                g.fill(x + 1, y + 1, x2 - 1, y2 - 1, MC_SLOT_HOVER);
                g.outline(x, y, slot.w(), slot.h(), 0xCCFFFFFF);
            }
            return;
        }

        int fill = catalyst ? MC_CATALYST_BG : MC_SLOT_BG;
        g.fill(x + 1, y + 1, x2 - 1, y2 - 1, fill);
        drawRecessedBevel(g, x, y, x2, y2, MC_SLOT_SHADOW, MC_HIGHLIGHT, fill);
        if (hovered) {
            g.fill(x + 1, y + 1, x2 - 1, y2 - 1, MC_SLOT_HOVER);
        }
    }

    private static final int[] GEAR_ROWS_9 = {
            0b000010000,
            0b010111010,
            0b001111100,
            0b011000110,
            0b111000111,
            0b011000110,
            0b001111100,
            0b010111010,
            0b000010000
    };

    private static void drawButtonBackground(GuiGraphicsExtractor g, Palette p, Rect r, boolean hov, boolean transparent) {
        if (!p.minecraftNative()) {
            if (transparent) {
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), hov ? p.transparentBtnHover() : p.transparentBtnBg());
                if (hov) {
                    g.outline(r.x(), r.y(), r.w(), r.h(), p.slotHoverBorder());
                }
                return;
            }
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), hov ? p.buttonHoverBg() : p.buttonBg());
            g.outline(r.x(), r.y(), r.w(), r.h(), p.panelBorder());
            return;
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, hov ? BUTTON_HOVER_SPRITE : BUTTON_SPRITE, r.x(), r.y(), r.w(), r.h());
    }

    private static int buttonTextColor(Palette p, int neoTextColor, boolean hov, boolean transparent) {
        if (p.minecraftNative()) {
            return mcButtonTextColor(p, neoTextColor, hov);
        }
        if (transparent) {
            return hov ? 0xFFFFFFFF : 0xFFE5E7EB;
        }
        return neoTextColor;
    }

    public static void drawButton(
            GuiGraphicsExtractor g,
            Font font,
            Palette p,
            Rect r,
            String label,
            int neoTextColor,
            int mx,
            int my,
            boolean transparent
    ) {
        if (r == null || r.w() <= 0 || r.h() <= 0) {
            return;
        }
        boolean hov = r.contains(mx, my);
        drawButtonBackground(g, p, r, hov, transparent);
        int fg = buttonTextColor(p, neoTextColor, hov, transparent);
        boolean shadow = p.minecraftNative() || transparent || p.textShadow();
        ItemPanelsRenderer.drawCenteredLabel(g, font, label, r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, fg, shadow);
    }

    public static void drawGearButton(
            GuiGraphicsExtractor g,
            Palette p,
            Rect r,
            int mx,
            int my,
            boolean transparent
    ) {
        if (r == null || r.w() <= 0 || r.h() <= 0) {
            return;
        }
        boolean hov = r.contains(mx, my);
        drawButtonBackground(g, p, r, hov, transparent);
        int fg = buttonTextColor(p, p.textPrimary(), hov, transparent);
        boolean shadow = p.minecraftNative() || transparent || p.textShadow();
        int ox = r.x() + (r.w() - 9) / 2;
        int oy = r.y() + (r.h() - 9) / 2;
        if (shadow) {
            drawBitmap9(g, ox + 1, oy + 1, GEAR_ROWS_9, 0xFF373737);
        }
        drawBitmap9(g, ox, oy, GEAR_ROWS_9, fg);
    }

    private static void drawBitmap9(GuiGraphicsExtractor g, int ox, int oy, int[] rows, int color) {
        for (int ry = 0; ry < rows.length; ry++) {
            int mask = rows[ry];
            for (int rx = 0; rx < 9; rx++) {
                if ((mask & (1 << (8 - rx))) != 0) {
                    g.fill(ox + rx, oy + ry, ox + rx + 1, oy + ry + 1, color);
                }
            }
        }
    }

    public static void drawPill(
            GuiGraphicsExtractor g,
            Font font,
            Palette p,
            Rect r,
            String label,
            boolean active,
            boolean hovered,
            int neoBg,
            int neoBorder,
            int neoFg
    ) {
        if (r == null || r.w() <= 0 || r.h() <= 0) {
            return;
        }
        if (!p.minecraftNative()) {
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), neoBg);
            g.outline(r.x(), r.y(), r.w(), r.h(), neoBorder);
            ItemPanelsRenderer.drawCenteredLabel(g, font, label, r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, neoFg, p.textShadow());
            return;
        }

        g.blitSprite(RenderPipelines.GUI_TEXTURED, (active || hovered) ? BUTTON_HOVER_SPRITE : BUTTON_SPRITE, r.x(), r.y(), r.w(), r.h());
        int fg = active ? 0xFFFFFF55 : mcButtonTextColor(p, neoFg, hovered);
        ItemPanelsRenderer.drawCenteredLabel(g, font, label, r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, fg, true);
    }

    public static void drawTopTab(GuiGraphicsExtractor g, Palette p, Rect r, boolean active, boolean hovered, boolean transparent) {
        if (r == null || r.w() <= 0 || r.h() <= 0) {
            return;
        }
        if (!p.minecraftNative()) {
            if (transparent) {
                int bg = active ? 0x88141A24 : (hovered ? p.transparentBtnHover() : 0x38000000);
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
                if (active) {
                    g.outline(r.x(), r.y(), r.w(), r.h(), 0xBBFACC15);
                    g.fill(r.x() + 1, r.y() + r.h() - 2, r.x() + r.w() - 1, r.y() + r.h() - 1, 0xFFFACC15);
                } else if (hovered) {
                    g.outline(r.x(), r.y(), r.w(), r.h(), p.slotHoverBorder());
                }
                return;
            }
            int bg = active ? p.tabActiveBg() : (hovered ? p.buttonHoverBg() : p.tabInactiveBg());
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
            g.outline(r.x(), r.y(), r.w(), r.h(), p.panelBorder());
            if (active && p.topAccent() != 0) {
                g.fill(r.x() + 1, r.y() + r.h() - 2, r.x() + r.w() - 1, r.y() + r.h() - 1, p.topAccent());
            }
            return;
        }

        if (transparent) {
            int bg = active ? 0x99202020 : (hovered ? 0x66404040 : 0x44000000);
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
            if (active) {
                g.outline(r.x(), r.y(), r.w(), r.h(), 0xEEFFFFFF);
            } else if (hovered) {
                g.outline(r.x(), r.y(), r.w(), r.h(), 0x99FFFFFF);
            }
            return;
        }

        int x = r.x();
        int y = active ? r.y() : r.y() + 2;
        int w = r.w();
        int h = active ? r.h() : Math.max(4, r.h() - 2);
        int x2 = x + w;
        int y2 = y + h;
        int face = active ? MC_PANEL_BG : (hovered ? MC_TAB_HOVER : MC_TAB_INACTIVE);

        g.fill(x + 1, y + 1, x2 - 1, y2, face);
        // Rounded top outer outline
        g.fill(x + 2, y, x2 - 2, y + 1, MC_OUTLINE);
        g.fill(x + 1, y + 1, x + 2, y + 2, MC_OUTLINE);
        g.fill(x2 - 2, y + 1, x2 - 1, y + 2, MC_OUTLINE);

        int hi = active ? MC_HIGHLIGHT : 0xFFD8D8D8;
        g.fill(x + 2, y + 1, x2 - 2, y + 2, hi);
        if (active) {
            // Stop outer black edge at container top outline so the active tab fuses seamlessly
            g.fill(x, y + 2, x + 1, y2 - 1, MC_OUTLINE);
            g.fill(x2 - 1, y + 2, x2, y2 - 1, MC_OUTLINE);
            g.fill(x + 1, y2 - 2, x2 - 1, y2 + 1, MC_PANEL_BG);
            g.fill(x + 1, y + 2, x + 2, y2, MC_HIGHLIGHT);
            g.fill(x2 - 2, y + 2, x2 - 1, y2 + 1, MC_SHADOW);
        } else {
            g.fill(x, y + 2, x + 1, y2, MC_OUTLINE);
            g.fill(x2 - 1, y + 2, x2, y2, MC_OUTLINE);
            g.fill(x + 1, y + 2, x + 2, y2, hi);
            g.fill(x2 - 2, y + 2, x2 - 1, y2, MC_SHADOW);
            g.fill(x + 1, y2 - 1, x2 - 1, y2, MC_SHADOW);
        }
    }

    public static void drawModeTab(GuiGraphicsExtractor g, Font font, Palette p, Rect r, String label, boolean active, boolean hovered) {
        if (!p.minecraftNative()) {
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(),
                    active ? p.tabActiveBg() : (hovered ? p.buttonHoverBg() : p.tabInactiveBg()));
            g.outline(r.x(), r.y(), r.w(), r.h(), active ? p.selectedBorder() : p.panelBorder());
            if (active) {
                g.fill(r.x() + 1, r.y() + r.h() - 2, r.x() + r.w() - 1, r.y() + r.h() - 1, p.selectedBorder());
            }
            ItemPanelsRenderer.drawCenteredLabel(g, font, label, r.x() + r.w() / 2, r.y() + 4,
                    active ? p.accentText() : p.textPrimary(), p.textShadow());
            return;
        }

        g.blitSprite(RenderPipelines.GUI_TEXTURED, (active || hovered) ? BUTTON_HOVER_SPRITE : BUTTON_SPRITE,
                r.x(), r.y(), r.w(), r.h());
        int fg = active ? 0xFFFFFF55 : (hovered ? 0xFFFFFFA0 : 0xFFE0E0E0);
        ItemPanelsRenderer.drawCenteredLabel(g, font, label, r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, fg, true);
    }

    public static void drawSearchField(GuiGraphicsExtractor g, Palette p, Rect r, boolean focused, boolean transparent) {
        if (r == null || r.w() <= 0 || r.h() <= 0) {
            return;
        }
        if (!p.minecraftNative()) {
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), transparent ? p.transparentSearchBg() : p.searchBg());
            g.outline(r.x(), r.y(), r.w(), r.h(), focused ? p.searchFocusBorder() : (transparent ? 0x88555D6E : p.panelBorder()));
            return;
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, focused ? TEXT_FIELD_HOVER_SPRITE : TEXT_FIELD_SPRITE,
                r.x(), r.y(), r.w(), r.h());
    }

    public static void drawCheckbox(GuiGraphicsExtractor g, Font font, Palette p, Rect cb, boolean manualChecked, boolean autoSatisfied) {
        if (!p.minecraftNative()) {
            int cbBg = manualChecked ? p.okColor() : (autoSatisfied ? p.infoText() : p.slotBg());
            g.fill(cb.x(), cb.y(), cb.x() + cb.w(), cb.y() + cb.h(), cbBg);
            g.outline(cb.x(), cb.y(), cb.w(), cb.h(), p.panelBorder());
            if (manualChecked || autoSatisfied) {
                ItemPanelsRenderer.drawCenteredLabel(g, font, "v", cb.x() + cb.w() / 2, cb.y() + (cb.h() - 8) / 2, p.onAccentText(), false);
            }
            return;
        }
        int fill = manualChecked ? 0xFF3E8E41 : (autoSatisfied ? 0xFF2B7A9B : MC_SLOT_BG);
        g.fill(cb.x() + 1, cb.y() + 1, cb.x() + cb.w() - 1, cb.y() + cb.h() - 1, fill);
        drawRecessedBevel(g, cb.x(), cb.y(), cb.x() + cb.w(), cb.y() + cb.h(), MC_SLOT_SHADOW, MC_HIGHLIGHT, fill);
        if (manualChecked || autoSatisfied) {
            ItemPanelsRenderer.drawCenteredLabel(g, font, "v", cb.x() + cb.w() / 2, cb.y() + (cb.h() - 8) / 2, 0xFFFFFFFF, true);
        }
    }

    public static void drawDivider(GuiGraphicsExtractor g, Palette p, int x1, int y, int x2) {
        if (!p.minecraftNative()) {
            g.fill(x1, y, x2, y + 1, p.panelBorder());
            return;
        }
        g.fill(x1, y, x2, y + 1, 0xFF8B8B8B);
        g.fill(x1, y + 1, x2, y + 2, 0xFFF0F0F0);
    }

    public static int mcButtonTextColor(Palette p, int neoColor, boolean hovered) {
        if (neoColor == p.okColor()) {
            return hovered ? 0xFF80FF80 : 0xFF55FF55;
        }
        if (neoColor == p.infoText()) {
            return hovered ? 0xFF80FFFF : 0xFF55FFFF;
        }
        if (neoColor == p.accentText()) {
            return 0xFFFFFF55;
        }
        if (neoColor == p.warnColor()) {
            return 0xFFFFAA00;
        }
        if (neoColor == p.dangerText()) {
            return hovered ? 0xFFFF8080 : 0xFFFF5555;
        }
        if (neoColor == p.textMuted()) {
            return hovered ? 0xFFFFFFFF : 0xFFD0D0D0;
        }
        return hovered ? 0xFFFFFFA0 : 0xFFFFFFFF;
    }

    private static void drawRecessedBevel(
            GuiGraphicsExtractor g,
            int x,
            int y,
            int x2,
            int y2,
            int topLeft,
            int bottomRight,
            int cornerBlend
    ) {
        if (x2 - x < 2 || y2 - y < 2) {
            return;
        }
        g.fill(x, y, x2 - 1, y + 1, topLeft);
        g.fill(x, y + 1, x + 1, y2 - 1, topLeft);
        g.fill(x + 1, y2 - 1, x2, y2, bottomRight);
        g.fill(x2 - 1, y + 1, x2, y2 - 1, bottomRight);
        g.fill(x2 - 1, y, x2, y + 1, cornerBlend);
        g.fill(x, y2 - 1, x + 1, y2, cornerBlend);
    }
}
