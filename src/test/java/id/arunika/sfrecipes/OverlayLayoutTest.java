package id.arunika.sfrecipes;

import id.arunika.sfrecipes.ui.OverlayLayout;
import id.arunika.sfrecipes.ui.OverlayLayout.PanelLayout;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.PlannerHudAnchor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OverlayLayoutTest {
    @Test
    void panelsFitWithoutOverlapAcrossResolutions() {
        // 1920x1080 GUI scale 2 -> 960x540, standard chest width 176
        int containerLeft = (960 - 176) / 2;
        int containerRight = containerLeft + 176;
        PanelLayout right = OverlayLayout.computeRightPanel(960, 540, containerRight, 9);
        PanelLayout left = OverlayLayout.computeLeftBookmarks(960, 540, containerLeft, 9, 5);

        assertTrue(right.visible());
        assertTrue(left.visible());
        assertTrue(right.panel().x() > containerRight, "Right panel must not overlap container");
        assertTrue(right.panel().x() + right.panel().w() <= 960);
        assertTrue(right.planBtn().w() > 0, "Planner button must appear in normal panel width");
        assertTrue(right.nextBtn().x() + right.nextBtn().w() <= right.planBtn().x());
        assertTrue(right.planBtn().x() + right.planBtn().w() <= right.actionBtn().x());
        assertTrue(left.panel().x() + left.panel().w() < containerLeft, "Left bookmarks must not overlap container");
        assertEquals(9, right.cols());
    }

    @Test
    void plannerSitsLeftAndLeavesTheBrowserItsColumns() {
        int[][] screens = {{960, 540}, {640, 360}, {624, 360}, {480, 270}, {427, 240}, {320, 240}};
        for (int[] s : screens) {
            for (int bookmarks : new int[]{0, 5}) {
                Rect box = OverlayLayout.computePlannerBox(s[0], s[1], 9, bookmarks, true);
                PanelLayout right = OverlayLayout.computeRightPanel(s[0], s[1], box.x() + box.w(), 9, 12);
                String at = s[0] + "x" + s[1] + " bookmarks=" + bookmarks + " " + box;
                assertTrue(box.x() >= 0 && box.x() + box.w() <= s[0], at);
                assertTrue(box.y() >= 0 && box.y() + box.h() <= s[1], at);
                if (s[0] >= 624) {
                    assertEquals(9, right.cols(), at);
                    assertEquals(bookmarks > 0, OverlayLayout.computeLeftBookmarks(s[0], s[1], box.x(), 9, bookmarks).visible(), at);
                } else if (s[0] >= 427) {
                    assertTrue(right.cols() >= 3, at + " cols=" + right.cols());
                }
            }
        }
        Rect hidden = OverlayLayout.computePlannerBox(640, 360, 9, 5, false);
        assertEquals((640 - hidden.w()) / 2, hidden.x(), "Without the browser the planner stays centered");
    }

    @Test
    void hidesGracefullyWhenScreenTooNarrowOrNoBookmarks() {
        PanelLayout narrow = OverlayLayout.computeRightPanel(220, 200, 198, 9);
        assertFalse(narrow.visible());

        PanelLayout emptyBm = OverlayLayout.computeLeftBookmarks(960, 540, 392, 9, 0);
        assertFalse(emptyBm.visible());
    }

    @Test
    void plannerHudAnchorsStayWithinScreenBounds() {
        for (PlannerHudAnchor anchor : PlannerHudAnchor.values()) {
            Rect normal = OverlayLayout.computePlannerHudRect(640, 360, 178, 190, anchor);
            assertTrue(normal.x() >= 4);
            assertTrue(normal.y() >= 28, "HUD should clear top-left FPS text at 640x360 for " + anchor);
            assertTrue(normal.x() + normal.w() <= 640 - 4);
            assertTrue(normal.y() + normal.h() <= 360 - 4);

            Rect tiny = OverlayLayout.computePlannerHudRect(240, 160, 178, 220, anchor);
            assertTrue(tiny.x() >= 4);
            assertTrue(tiny.y() >= 4);
            assertTrue(tiny.x() + tiny.w() <= 240);
            assertTrue(tiny.y() + tiny.h() <= 160);
        }
    }

    @Test
    void rightPanelWithAddonTabsFitsWithoutOverlapOnWideAndNarrowScreens() {
        PanelLayout wide = OverlayLayout.computeRightPanel(960, 540, 568, 9, true);
        assertTrue(wide.visible());
        assertTrue(wide.tabBar().w() > 0);
        assertTrue(wide.header().y() + wide.header().h() <= wide.tabBar().y());
        assertTrue(wide.tabBar().y() + wide.tabBar().h() < wide.gridArea().y());
        assertTrue(wide.gridArea().y() + wide.gridArea().h() <= wide.searchBar().y());

        List<Rect> wideTabs = OverlayLayout.computeTabRects(wide.tabBar(), 3);
        assertEquals(3, wideTabs.size());
        for (int i = 0; i < wideTabs.size(); i++) {
            Rect t = wideTabs.get(i);
            assertTrue(t.x() >= wide.tabBar().x());
            assertTrue(t.x() + t.w() <= wide.tabBar().x() + wide.tabBar().w());
            if (i > 0) {
                Rect prev = wideTabs.get(i - 1);
                assertTrue(prev.x() + prev.w() <= t.x());
            }
        }

        // Narrow right panel beside 390px CraftPlannerScreen at 640x360
        int plannerRight = (640 + 390) / 2;
        PanelLayout narrow = OverlayLayout.computeRightPanel(640, 360, plannerRight, 9, true);
        assertTrue(narrow.visible());
        List<Rect> narrowTabs = OverlayLayout.computeTabRects(narrow.tabBar(), 3);
        assertEquals(3, narrowTabs.size());
        assertEquals(narrow.tabBar().x() + narrow.tabBar().w(),
                narrowTabs.get(2).x() + narrowTabs.get(2).w());
    }

    @Test
    void multiRowFilterTabsWrapCleanlyOnNarrowAndBusyPanels() {
        // 6 tabs on 6-column right panel (108px inner width) -> 1 row of 6 tabs, >=16px each
        PanelLayout sixCol = OverlayLayout.computeRightPanel(960, 540, 820, 6, 6);
        assertTrue(sixCol.visible());
        assertEquals(6, sixCol.cols());
        assertEquals(OverlayLayout.TAB_BAR_H, sixCol.tabBar().h());
        List<Rect> tabs6 = OverlayLayout.computeTabRects(sixCol.tabBar(), 6);
        assertEquals(6, tabs6.size());
        for (int i = 0; i < tabs6.size(); i++) {
            Rect t = tabs6.get(i);
            assertTrue(t.w() >= OverlayLayout.MIN_TAB_W, "Tab width too small: " + t.w());
            assertEquals(sixCol.tabBar().y(), t.y());
            if (i > 0) {
                assertTrue(tabs6.get(i - 1).x() + tabs6.get(i - 1).w() <= t.x());
            }
        }

        // 6 tabs on 5-column panel (90px inner width) -> wraps into 2 balanced rows (3 + 3)
        PanelLayout fiveCol = OverlayLayout.computeRightPanel(640, 360, 520, 9, 6);
        assertTrue(fiveCol.visible());
        assertEquals(5, fiveCol.cols());
        assertEquals(OverlayLayout.TAB_BAR_H * 2 + OverlayLayout.TAB_GAP, fiveCol.tabBar().h());
        assertTrue(fiveCol.tabBar().y() + fiveCol.tabBar().h() < fiveCol.gridArea().y());
        List<Rect> wrapped6 = OverlayLayout.computeTabRects(fiveCol.tabBar(), 6);
        assertEquals(6, wrapped6.size());
        assertEquals(wrapped6.get(0).y(), wrapped6.get(2).y());
        assertTrue(wrapped6.get(3).y() > wrapped6.get(2).y());
        assertEquals(wrapped6.get(3).y(), wrapped6.get(5).y());
        for (Rect t : wrapped6) {
            assertTrue(t.x() >= fiveCol.tabBar().x());
            assertTrue(t.x() + t.w() <= fiveCol.tabBar().x() + fiveCol.tabBar().w());
            assertTrue(t.y() + t.h() <= fiveCol.tabBar().y() + fiveCol.tabBar().h());
        }

        // 7 tabs on 6-column panel (108px inner width) -> wraps into 2 rows (4 + 3)
        PanelLayout sevenTabs = OverlayLayout.computeRightPanel(960, 540, 820, 6, 7);
        List<Rect> wrapped7 = OverlayLayout.computeTabRects(sevenTabs.tabBar(), 7);
        assertEquals(7, wrapped7.size());
        assertTrue(wrapped7.get(4).y() > wrapped7.get(3).y());

        // 8 tabs on 6-column panel (108px inner width) -> wraps into 2 balanced rows (4 + 4)
        PanelLayout eightTabs = OverlayLayout.computeRightPanel(960, 540, 820, 6, 8);
        List<Rect> wrapped8 = OverlayLayout.computeTabRects(eightTabs.tabBar(), 8);
        assertEquals(8, wrapped8.size());
        assertEquals(wrapped8.get(0).y(), wrapped8.get(3).y());
        assertTrue(wrapped8.get(4).y() > wrapped8.get(3).y());
        assertEquals(wrapped8.get(4).y(), wrapped8.get(7).y());

        // 9 tabs on 6-column panel (108px inner width) -> wraps into 2 balanced rows (5 + 4)
        PanelLayout nineTabs = OverlayLayout.computeRightPanel(960, 540, 820, 6, 9);
        List<Rect> wrapped9 = OverlayLayout.computeTabRects(nineTabs.tabBar(), 9);
        assertEquals(9, wrapped9.size());
        assertEquals(wrapped9.get(0).y(), wrapped9.get(4).y());
        assertTrue(wrapped9.get(5).y() > wrapped9.get(4).y());
        assertEquals(wrapped9.get(5).y(), wrapped9.get(8).y());

        // 10 tabs on 6-column panel (108px inner width) -> wraps into 2 balanced rows (5 + 5)
        PanelLayout tenTabs = OverlayLayout.computeRightPanel(960, 540, 820, 6, 10);
        List<Rect> wrapped10 = OverlayLayout.computeTabRects(tenTabs.tabBar(), 10);
        assertEquals(10, wrapped10.size());
        assertEquals(wrapped10.get(0).y(), wrapped10.get(4).y());
        assertTrue(wrapped10.get(5).y() > wrapped10.get(4).y());
        assertEquals(wrapped10.get(5).y(), wrapped10.get(9).y());
        for (Rect t : wrapped10) {
            assertTrue(t.w() >= OverlayLayout.MIN_TAB_W, "Tab width too small: " + t.w());
            assertTrue(t.x() >= tenTabs.tabBar().x());
            assertTrue(t.x() + t.w() <= tenTabs.tabBar().x() + tenTabs.tabBar().w());
            assertTrue(t.y() + t.h() <= tenTabs.tabBar().y() + tenTabs.tabBar().h());
        }

        // 11 tabs on 6-column panel (108px inner width) -> wraps into 2 balanced rows (6 + 5)
        PanelLayout elevenTabs = OverlayLayout.computeRightPanel(960, 540, 820, 6, 11);
        List<Rect> wrapped11 = OverlayLayout.computeTabRects(elevenTabs.tabBar(), 11);
        assertEquals(11, wrapped11.size());
        assertEquals(wrapped11.get(0).y(), wrapped11.get(5).y());
        assertTrue(wrapped11.get(6).y() > wrapped11.get(5).y());
        assertEquals(wrapped11.get(6).y(), wrapped11.get(10).y());
        for (Rect t : wrapped11) {
            assertTrue(t.w() >= OverlayLayout.MIN_TAB_W, "Tab width too small: " + t.w());
            assertTrue(t.x() >= elevenTabs.tabBar().x());
            assertTrue(t.x() + t.w() <= elevenTabs.tabBar().x() + elevenTabs.tabBar().w());
            assertTrue(t.y() + t.h() <= elevenTabs.tabBar().y() + elevenTabs.tabBar().h());
        }

        // 12 tabs on 6-column panel (108px inner width) & 9-column panel (162px) -> 2 balanced rows (6 + 6)
        for (int cols : new int[]{6, 9}) {
            int containerRight = cols == 6 ? 820 : 568;
            PanelLayout twelveTabs = OverlayLayout.computeRightPanel(960, 540, containerRight, cols, 12);
            List<Rect> wrapped12 = OverlayLayout.computeTabRects(twelveTabs.tabBar(), 12);
            assertEquals(12, wrapped12.size());
            assertEquals(wrapped12.get(0).y(), wrapped12.get(5).y());
            assertTrue(wrapped12.get(6).y() > wrapped12.get(5).y());
            assertEquals(wrapped12.get(6).y(), wrapped12.get(11).y());
            for (Rect t : wrapped12) {
                assertTrue(t.w() >= OverlayLayout.MIN_TAB_W, "Tab width too small: " + t.w());
                assertTrue(t.x() >= twelveTabs.tabBar().x());
                assertTrue(t.x() + t.w() <= twelveTabs.tabBar().x() + twelveTabs.tabBar().w());
                assertTrue(t.y() + t.h() <= twelveTabs.tabBar().y() + twelveTabs.tabBar().h());
            }
        }
    }
}
