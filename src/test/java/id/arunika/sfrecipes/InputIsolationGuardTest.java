package id.arunika.sfrecipes;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Static guard verifying InventoryProfilesNext (IPN) input-field isolation invariants.
 * IPN checks {@code screen.children()} for a focused {@code EditBox}, so the search box
 * must be registered via {@code Screen#addWidget}, focused via {@code screen.setFocused(searchBox)},
 * and ignore Tab/arrow focus navigation via {@code nextFocusPath}.
 */
class InputIsolationGuardTest {
    private static final Path ROOT = Path.of("src/main");

    @Test
    void searchBoxIsRegisteredChildWidgetWithGuardedFocus() throws IOException {
        String mixinsJson = Files.readString(ROOT.resolve("resources/slimefunrecipeviewer.mixins.json"));
        assertTrue(mixinsJson.contains("\"ScreenWidgetInvoker\""),
                "slimefunrecipeviewer.mixins.json must register ScreenWidgetInvoker");

        String invoker = Files.readString(ROOT.resolve("java/id/arunika/sfrecipes/mixin/ScreenWidgetInvoker.java"));
        assertTrue(invoker.contains("@Invoker(\"addWidget\")"),
                "ScreenWidgetInvoker must invoke Screen#addWidget");

        String panels = Files.readString(ROOT.resolve("java/id/arunika/sfrecipes/ui/ItemPanelsRenderer.java"));
        assertTrue(panels.contains("screen.setFocused(searchBox)"),
                "Focusing SF search bar must set screen.setFocused(searchBox)");
        assertTrue(panels.contains("nextFocusPath(FocusNavigationEvent"),
                "SF searchBox must override nextFocusPath to return null");
        assertTrue(panels.contains("focused instanceof EditBox && focused != searchBox"),
                "isOtherEditBoxFocused must exclude our own searchBox");

        String controller = Files.readString(ROOT.resolve("java/id/arunika/sfrecipes/ui/ContainerOverlayController.java"));
        assertTrue(controller.contains("sfrecipes$addWidget(panels.getSearchBox())"),
                "ContainerOverlayController must register SF searchBox into screen.children()");

        String viewer = Files.readString(ROOT.resolve("java/id/arunika/sfrecipes/ui/RecipeViewerScreen.java"));
        assertTrue(viewer.contains("this.addWidget(this.panels.getSearchBox())"));

        String planner = Files.readString(ROOT.resolve("java/id/arunika/sfrecipes/ui/CraftPlannerScreen.java"));
        assertTrue(planner.contains("this.addWidget(this.panels.getSearchBox())"));

        String wiki = Files.readString(ROOT.resolve("java/id/arunika/sfrecipes/ui/WikiScreen.java"));
        assertTrue(wiki.contains("this.addWidget(this.panels.getSearchBox())"));
        assertTrue(wiki.contains("this.addWidget(this.filterBox)"));
        assertTrue(wiki.contains("nextFocusPath(FocusNavigationEvent"));
        for (String name : new String[]{"GceGenetics", "CultivationBreeding", "SlimeTinker"}) {
            String screen = Files.readString(ROOT.resolve("java/id/arunika/sfrecipes/ui/" + name + "WikiScreen.java"));
            assertTrue(screen.contains("extends WikiScreen"), name + " must use the shared wiki screen");
            assertFalse(screen.contains("void init()") || screen.contains("new EditBox("),
                    name + " must not bypass the shared search box registration");
        }

        String minerScreen = Files.readString(ROOT.resolve("java/id/arunika/sfrecipes/ui/MinerAreasScreen.java"));
        assertTrue(minerScreen.contains("this.addWidget(this.panels.getSearchBox())"),
                "MinerAreasScreen must register SF searchBox into screen.children()");
    }
}
