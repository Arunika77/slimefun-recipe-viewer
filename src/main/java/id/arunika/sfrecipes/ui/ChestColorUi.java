package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.mixin.GuiGraphicsExtractorInvoker;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Shared UI helpers for rendering Colored Chest 16-color palette pickers, swatch buttons,
 * and inline colored square swatches inside Minecraft tooltips.
 */
public final class ChestColorUi {
    public static final int PALETTE_COLS = 8;
    public static final int PALETTE_ROWS = 2;
    public static final int CELL_SIZE = 14;
    public static final int CELL_GAP = 2;
    public static final int PALETTE_W = PALETTE_COLS * CELL_SIZE + (PALETTE_COLS - 1) * CELL_GAP + 10;
    public static final int PALETTE_H = PALETTE_ROWS * CELL_SIZE + (PALETTE_ROWS - 1) * CELL_GAP + 26;

    private ChestColorUi() {
    }

    /**
     * Tooltip row rendering standard text followed cleanly by one or more crisp 8x8 colored squares.
     */
    public record SwatchLine(Component text, List<ChestColor> swatches) implements ClientTooltipComponent {
        @Override
        public int getHeight(Font font) {
            return 10;
        }

        @Override
        public int getWidth(Font font) {
            int textW = font.width(text);
            if (swatches == null || swatches.isEmpty()) {
                return textW;
            }
            return textW + 4 + swatches.size() * 10;
        }

        @Override
        public void extractText(GuiGraphicsExtractor g, Font font, int x, int y) {
            g.text(font, text, x, y, -1, true);
        }

        @Override
        public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor g) {
            if (swatches == null || swatches.isEmpty()) {
                return;
            }
            int sx = x + font.width(text) + 4;
            for (ChestColor c : swatches) {
                g.fill(sx, y, sx + 8, y + 8, c.uiArgb());
                g.outline(sx, y, 8, 8, c.swatchBorderArgb());
                sx += 10;
            }
        }
    }

    public enum HitAction {
        OUTSIDE,
        COLOR,
        CLEAR
    }

    public record PaletteHit(HitAction action, ChestColor color) {
        public static final PaletteHit OUTSIDE = new PaletteHit(HitAction.OUTSIDE, null);
        public static final PaletteHit CLEAR = new PaletteHit(HitAction.CLEAR, null);
    }

    public static ClientTooltipComponent textLine(Component text) {
        return ClientTooltipComponent.create(text.getVisualOrderText());
    }

    public static ClientTooltipComponent swatchLine(Component text, List<ChestColor> swatches) {
        if (swatches == null || swatches.isEmpty()) {
            return textLine(text);
        }
        return new SwatchLine(text, swatches);
    }

    public static void showTooltip(
            GuiGraphicsExtractor g,
            Font font,
            List<ClientTooltipComponent> lines,
            int mouseX,
            int mouseY
    ) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        ((GuiGraphicsExtractorInvoker) g).sfrecipes$setTooltipForNextFrameInternal(
                font, lines, mouseX, mouseY, DefaultTooltipPositioner.INSTANCE, null, true);
    }

    public static void drawSwatchButton(
            GuiGraphicsExtractor g,
            Font font,
            Palette p,
            Rect rect,
            ChestColor current,
            int mouseX,
            int mouseY
    ) {
        boolean hov = rect.contains(mouseX, mouseY);
        if (p.minecraftNative()) {
            MinecraftGuiDraw.drawButton(g, font, p, rect, "", p.textPrimary(), mouseX, mouseY, false);
        } else {
            g.fill(rect.x(), rect.y(), rect.x() + rect.w(), rect.y() + rect.h(),
                    hov ? p.buttonHoverBg() : p.buttonBg());
            g.outline(rect.x(), rect.y(), rect.w(), rect.h(),
                    current != null ? p.infoText() : (hov ? p.slotHoverBorder() : p.panelBorder()));
        }
        int sqX = rect.x() + (rect.w() - 8) / 2;
        int sqY = rect.y() + (rect.h() - 8) / 2;
        if (current != null) {
            g.fill(sqX, sqY, sqX + 8, sqY + 8, current.uiArgb());
            g.outline(sqX, sqY, 8, 8, current.swatchBorderArgb());
        } else {
            // Crisp 2x2 mini rainbow indicator meaning "no color set yet"
            g.fill(sqX, sqY, sqX + 4, sqY + 4, ChestColor.RED.uiArgb());
            g.fill(sqX + 4, sqY, sqX + 8, sqY + 4, ChestColor.YELLOW.uiArgb());
            g.fill(sqX, sqY + 4, sqX + 4, sqY + 8, ChestColor.BLUE.uiArgb());
            g.fill(sqX + 4, sqY + 4, sqX + 8, sqY + 8, ChestColor.LIME.uiArgb());
            g.outline(sqX, sqY, 8, 8, 0xFF1E293B);
        }
    }

    public static Rect computePalettePopupRect(int anchorX, int anchorY, int anchorH, int screenW, int screenH) {
        int px = Math.max(4, Math.min(screenW - PALETTE_W - 4, anchorX));
        int py = anchorY + anchorH + 3;
        if (py + PALETTE_H > screenH - 4) {
            py = Math.max(4, anchorY - PALETTE_H - 3);
        }
        return new Rect(px, py, PALETTE_W, PALETTE_H);
    }

    private static Rect cellRect(Rect pop, int index) {
        int col = index % PALETTE_COLS;
        int row = index / PALETTE_COLS;
        int x = pop.x() + 5 + col * (CELL_SIZE + CELL_GAP);
        int y = pop.y() + 5 + row * (CELL_SIZE + CELL_GAP);
        return new Rect(x, y, CELL_SIZE, CELL_SIZE);
    }

    private static Rect clearRect(Rect pop) {
        return new Rect(pop.x() + 5, pop.y() + pop.h() - 18, pop.w() - 10, 13);
    }

    public static void renderPalettePopup(
            GuiGraphicsExtractor g,
            Font font,
            Palette p,
            Rect pop,
            ChestColor current,
            int mouseX,
            int mouseY
    ) {
        ItemPanelsRenderer.drawPanelBox(g, p, pop, new Rect(pop.x() + 1, pop.y() + 1, pop.w() - 2, pop.h() - 2));
        ChestColor[] all = ChestColor.values();
        ChestColor hovColor = null;
        for (int i = 0; i < all.length; i++) {
            ChestColor c = all[i];
            Rect cr = cellRect(pop, i);
            boolean hov = cr.contains(mouseX, mouseY);
            boolean sel = c == current;
            if (hov) {
                hovColor = c;
            }
            g.fill(cr.x(), cr.y(), cr.x() + cr.w(), cr.y() + cr.h(), c.uiArgb());
            int border = sel ? 0xFFFFFFFF : (hov ? 0xFFFACC15 : c.swatchBorderArgb());
            g.outline(cr.x(), cr.y(), cr.w(), cr.h(), border);
            if (sel) {
                g.outline(cr.x() + 1, cr.y() + 1, cr.w() - 2, cr.h() - 2, 0xFF000000);
            }
        }

        Rect clr = clearRect(pop);
        String clrLabel = current != null ? "Clear Color (Default)" : "Default (No Color)";
        if (p.minecraftNative()) {
            MinecraftGuiDraw.drawButton(g, font, p, clr, clrLabel,
                    current != null ? p.textPrimary() : p.textMuted(), mouseX, mouseY, false);
        } else {
            boolean hovClr = clr.contains(mouseX, mouseY);
            g.fill(clr.x(), clr.y(), clr.x() + clr.w(), clr.y() + clr.h(),
                    hovClr ? p.buttonHoverBg() : p.buttonBg());
            g.outline(clr.x(), clr.y(), clr.w(), clr.h(), hovClr ? p.slotHoverBorder() : p.panelBorder());
            ItemPanelsRenderer.drawCenteredLabel(g, font, clrLabel,
                    clr.x() + clr.w() / 2, clr.y() + 3,
                    current != null ? p.textPrimary() : p.textMuted(), p.textShadow());
        }

        if (hovColor != null) {
            g.setComponentTooltipForNextFrame(font, List.of(
                    Component.literal(hovColor.displayName() + " Chest").withStyle(ChatFormatting.YELLOW)
            ), mouseX, mouseY);
        } else if (clr.contains(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(font, List.of(
                    Component.literal("Restore vanilla chest color").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    public static PaletteHit handlePaletteClick(Rect pop, double mx, double my) {
        if (pop == null || !pop.contains(mx, my)) {
            return PaletteHit.OUTSIDE;
        }
        ChestColor[] all = ChestColor.values();
        for (int i = 0; i < all.length; i++) {
            if (cellRect(pop, i).contains(mx, my)) {
                return new PaletteHit(HitAction.COLOR, all[i]);
            }
        }
        if (clearRect(pop).contains(mx, my)) {
            return PaletteHit.CLEAR;
        }
        return new PaletteHit(HitAction.COLOR, null); // Clicked inside popup padding
    }
}
