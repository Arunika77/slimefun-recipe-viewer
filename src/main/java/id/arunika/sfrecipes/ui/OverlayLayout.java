package id.arunika.sfrecipes.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure geometry math for the JEI-style right item list panel and left bookmarks panel.
 * Kept free of Minecraft classes so it can be thoroughly unit-tested offline.
 */
public final class OverlayLayout {
    public static final int SLOT_SIZE = 18;
    public static final int MARGIN = 6;
    public static final int PADDING = 5;
    public static final int HEADER_H = 18;
    public static final int TAB_BAR_H = 18;
    public static final int TAB_GAP = 2;
    public static final int MIN_TAB_W = 16;
    public static final int FOOTER_H = 20;
    public static final int MIN_PANEL_W = PADDING * 2 + SLOT_SIZE * 2; // 46px
    public static final int PLANNER_MIN_W = 326; // the planner's third row needs this much

    private OverlayLayout() {
    }

    public record Rect(int x, int y, int w, int h) {
        public boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    public record PanelLayout(
            boolean visible,
            Rect panel,
            Rect header,
            Rect prevBtn,
            Rect nextBtn,
            Rect planBtn,
            Rect actionBtn,
            Rect tabBar,
            Rect gridArea,
            Rect searchBar,
            Rect clearBtn,
            int cols,
            int rows,
            int perPage
    ) {
        public static final PanelLayout HIDDEN = new PanelLayout(
                false,
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                new Rect(0, 0, 0, 0),
                0, 0, 0
        );

        public Rect slotRect(int indexOnPage) {
            if (!visible || cols <= 0 || indexOnPage < 0 || indexOnPage >= perPage) {
                return null;
            }
            int col = indexOnPage % cols;
            int row = indexOnPage / cols;
            return new Rect(gridArea.x() + col * SLOT_SIZE, gridArea.y() + row * SLOT_SIZE, SLOT_SIZE, SLOT_SIZE);
        }

        public int slotIndexAt(double mx, double my) {
            if (!visible || !gridArea.contains(mx, my)) {
                return -1;
            }
            int col = (int) ((mx - gridArea.x()) / SLOT_SIZE);
            int row = (int) ((my - gridArea.y()) / SLOT_SIZE);
            if (col < 0 || col >= cols || row < 0 || row >= rows) {
                return -1;
            }
            return row * cols + col;
        }
    }

    public static PanelLayout computeRightPanel(int screenW, int screenH, int containerRight, int maxColumns) {
        return computeRightPanel(screenW, screenH, containerRight, maxColumns, 0);
    }

    public static PanelLayout computeRightPanel(
            int screenW,
            int screenH,
            int containerRight,
            int maxColumns,
            boolean showTabs
    ) {
        return computeRightPanel(screenW, screenH, containerRight, maxColumns, showTabs ? 2 : 0);
    }

    public static int computeTabRowCount(int tabBarW, int tabCount) {
        if (tabBarW <= 0 || tabCount <= 1) {
            return 0;
        }
        int maxPerRow = Math.max(1, (tabBarW + TAB_GAP) / (MIN_TAB_W + TAB_GAP));
        return (tabCount + maxPerRow - 1) / maxPerRow;
    }

    public static PanelLayout computeRightPanel(
            int screenW,
            int screenH,
            int containerRight,
            int maxColumns,
            int tabCount
    ) {
        int availW = screenW - MARGIN - (containerRight + MARGIN);
        int availH = screenH - MARGIN * 2;
        if (availW < MIN_PANEL_W) {
            return PanelLayout.HIDDEN;
        }

        int cols = Math.min(Math.max(2, maxColumns), Math.max(0, (availW - PADDING * 2) / SLOT_SIZE));
        int tabBarW = cols * SLOT_SIZE;
        boolean showTabs = tabCount > 1;
        int tabRows = showTabs ? computeTabRowCount(tabBarW, tabCount) : 0;
        int tabBarH = showTabs ? tabRows * TAB_BAR_H + (tabRows - 1) * TAB_GAP : 0;
        int tabReserve = showTabs ? (tabBarH + 2) : 0;
        if (availH < HEADER_H + tabReserve + FOOTER_H + SLOT_SIZE + PADDING * 2) {
            return PanelLayout.HIDDEN;
        }

        int rows = Math.max(1, (availH - HEADER_H - tabReserve - FOOTER_H - PADDING * 2) / SLOT_SIZE);
        int panelW = cols * SLOT_SIZE + PADDING * 2;
        int panelH = availH;
        int x = screenW - MARGIN - panelW;
        int y = MARGIN;

        Rect panel = new Rect(x, y, panelW, panelH);
        Rect header = new Rect(x + PADDING, y + PADDING, panelW - PADDING * 2, HEADER_H);
        Rect prevBtn = new Rect(header.x(), header.y() + 1, 14, 14);
        Rect actionBtn = new Rect(header.x() + header.w() - 14, header.y() + 1, 14, 14);
        Rect planBtn = header.w() >= 96
                ? new Rect(actionBtn.x() - 16, header.y() + 1, 14, 14)
                : new Rect(0, 0, 0, 0);
        int nextAnchor = planBtn.w() > 0 ? planBtn.x() : actionBtn.x();
        Rect nextBtn = new Rect(nextAnchor - 16, header.y() + 1, 14, 14);

        Rect tabBar = showTabs
                ? new Rect(x + PADDING, y + PADDING + HEADER_H + 1, panelW - PADDING * 2, tabBarH)
                : new Rect(0, 0, 0, 0);
        int gridY = showTabs ? (tabBar.y() + tabBar.h() + 2) : (y + PADDING + HEADER_H + 2);
        Rect gridArea = new Rect(x + PADDING, gridY, cols * SLOT_SIZE, rows * SLOT_SIZE);

        int searchY = y + panelH - PADDING - 16;
        Rect clearBtn = new Rect(x + panelW - PADDING - 14, searchY, 14, 16);
        Rect searchBar = new Rect(x + PADDING, searchY, Math.max(20, panelW - PADDING * 2 - 16), 16);

        return new PanelLayout(true, panel, header, prevBtn, nextBtn, planBtn, actionBtn, tabBar, gridArea, searchBar, clearBtn, cols, rows, cols * rows);
    }

    public static List<Rect> computeTabRects(Rect tabBar, int tabCount) {
        if (tabBar == null || tabBar.w() <= 0 || tabBar.h() <= 0 || tabCount <= 0) {
            return List.of();
        }
        int maxPerRow = Math.max(1, (tabBar.w() + TAB_GAP) / (MIN_TAB_W + TAB_GAP));
        int rowCount = Math.max(1, (tabCount + maxPerRow - 1) / maxPerRow);
        int perRow = (tabCount + rowCount - 1) / rowCount;
        List<Rect> rects = new ArrayList<>(tabCount);

        for (int row = 0; row < rowCount; row++) {
            int startIdx = row * perRow;
            int endIdx = Math.min(tabCount, startIdx + perRow);
            int rowItems = endIdx - startIdx;
            if (rowItems <= 0) {
                break;
            }
            int rowY = tabBar.y() + row * (TAB_BAR_H + TAB_GAP);
            int totalGap = TAB_GAP * (rowItems - 1);
            int availW = Math.max(rowItems, tabBar.w() - totalGap);
            int baseW = Math.max(10, availW / rowItems);
            int curX = tabBar.x();
            int rightEdge = tabBar.x() + tabBar.w();
            for (int j = 0; j < rowItems; j++) {
                int w = (j == rowItems - 1)
                        ? Math.max(10, rightEdge - curX)
                        : Math.min(baseW, Math.max(10, rightEdge - curX));
                rects.add(new Rect(curX, rowY, w, TAB_BAR_H));
                curX += w + TAB_GAP;
            }
        }
        return rects;
    }

    public static PanelLayout computeLeftBookmarks(
            int screenW,
            int screenH,
            int containerLeft,
            int maxColumns,
            int bookmarkCount
    ) {
        if (bookmarkCount <= 0) {
            return PanelLayout.HIDDEN;
        }
        int availW = containerLeft - MARGIN * 2;
        int availH = screenH - MARGIN * 2;
        if (availW < MIN_PANEL_W || availH < HEADER_H + SLOT_SIZE + PADDING * 2) {
            return PanelLayout.HIDDEN;
        }

        int cols = Math.min(Math.max(2, maxColumns), Math.max(0, (availW - PADDING * 2) / SLOT_SIZE));
        int rows = Math.max(1, (availH - HEADER_H - PADDING * 2) / SLOT_SIZE);
        int panelW = cols * SLOT_SIZE + PADDING * 2;
        int panelH = availH;
        int x = MARGIN;
        int y = MARGIN;

        Rect panel = new Rect(x, y, panelW, panelH);
        Rect header = new Rect(x + PADDING, y + PADDING, panelW - PADDING * 2, HEADER_H);
        Rect prevBtn = new Rect(header.x(), header.y() + 1, 14, 14);
        Rect nextBtn = new Rect(header.x() + header.w() - 14, header.y() + 1, 14, 14);
        Rect gridArea = new Rect(x + PADDING, y + PADDING + HEADER_H + 2, cols * SLOT_SIZE, rows * SLOT_SIZE);
        Rect zero = new Rect(0, 0, 0, 0);

        return new PanelLayout(true, panel, header, prevBtn, nextBtn, zero, zero, zero, gridArea, zero, zero, cols, rows, cols * rows);
    }

    /**
     * [planner-kiri] Planner window: on the left while the item browser is shown, so the browser keeps its columns.
     * The window narrows down to {@link #PLANNER_MIN_W} before the browser loses any. Bookmarks keep a two-column
     * strip on the far left when that still leaves the browser at least five columns.
     */
    public static Rect computePlannerBox(int screenW, int screenH, int maxColumns, int bookmarkCount, boolean browserVisible) {
        int h = Math.min(320, Math.max(204, screenH - 24));
        int y = (screenH - h) / 2;
        int widest = Math.min(390, Math.max(290, screenW - 24));
        if (browserVisible) {
            int browserW = Math.max(2, maxColumns) * SLOT_SIZE + PADDING * 2 + MARGIN * 2;
            int fiveCols = 5 * SLOT_SIZE + PADDING * 2 + MARGIN * 2;
            int left = MARGIN;
            int bookmarkLeft = MIN_PANEL_W + MARGIN * 2;
            if (bookmarkCount > 0 && screenW - bookmarkLeft - PLANNER_MIN_W >= Math.min(browserW, fiveCols)) {
                left = bookmarkLeft;
            }
            int w = Math.min(widest, Math.max(PLANNER_MIN_W, screenW - left - browserW));
            if (screenW - left - w >= MIN_PANEL_W + MARGIN * 2) {
                return new Rect(left, y, w, h);
            }
        }
        return new Rect((screenW - widest) / 2, y, widest, h);
    }

    public static Rect computePlannerHudRect(
            int screenW,
            int screenH,
            int contentW,
            int contentH,
            PlannerHudAnchor anchor
    ) {
        int w = Math.min(contentW, Math.max(80, screenW - 8));
        int h = Math.min(contentH, Math.max(40, screenH - 8));
        PlannerHudAnchor a = anchor != null ? anchor : PlannerHudAnchor.TOP_LEFT;
        int x = switch (a) {
            case TOP_RIGHT, MIDDLE_RIGHT -> screenW - MARGIN - w;
            case TOP_LEFT, MIDDLE_LEFT -> MARGIN;
        };
        int y = switch (a) {
            case MIDDLE_LEFT, MIDDLE_RIGHT -> Math.max(28, (screenH - h) / 2);
            case TOP_LEFT, TOP_RIGHT -> 28;
        };
        x = Math.max(4, Math.min(x, screenW - w - 4));
        y = Math.max(4, Math.min(y, screenH - h - 4));
        return new Rect(x, y, w, h);
    }
}
