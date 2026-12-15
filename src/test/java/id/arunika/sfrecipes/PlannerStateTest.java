package id.arunika.sfrecipes;

import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.CraftPlanner.PlanResult;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.PlannerState.HudSummary;
import id.arunika.sfrecipes.data.PlannerState.Readiness;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.ui.PlannerHudAnchor;
import id.arunika.sfrecipes.ui.PlannerHudMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PlannerStateTest {
    private static RecipeIndex index;

    @BeforeAll
    static void init() {
        index = new RecipeIndex(SlimefunData.loadFromClasspath());
    }

    @Test
    void stepReadinessDistinguishesMissingPartialAndFullReady() {
        // STEEL_INGOT: needs 1x IRON_DUST, 1x CARBON, 1x IRON_INGOT per batch
        PlanResult single = CraftPlanner.plan(index, "STEEL_INGOT", 1, null, Set.of());
        CraftStep steelSingle = single.steps().stream()
                .filter(s -> "STEEL_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();

        assertEquals(Readiness.MISSING, PlannerState.stepReadiness(steelSingle, Map.of()));
        assertEquals(Readiness.MISSING, PlannerState.stepReadiness(steelSingle, Map.of("IRON_DUST", 1, "CARBON", 1)));
        assertEquals(Readiness.FULL_READY, PlannerState.stepReadiness(steelSingle,
                Map.of("IRON_DUST", 1, "CARBON", 1, "minecraft:iron_ingot", 1)));

        PlanResult multi = CraftPlanner.plan(index, "STEEL_INGOT", 4, null, Set.of());
        CraftStep steelMulti = multi.steps().stream()
                .filter(s -> "STEEL_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(Readiness.PARTIAL_READY, PlannerState.stepReadiness(steelMulti,
                Map.of("IRON_DUST", 2, "CARBON", 2, "minecraft:iron_ingot", 2)));
        assertEquals(Readiness.FULL_READY, PlannerState.stepReadiness(steelMulti,
                Map.of("IRON_DUST", 4, "CARBON", 4, "minecraft:iron_ingot", 4)));
    }

    @Test
    void stepReadinessSupportsTagIngredients() {
        // minecraft:stick TABLE_SAW recipe uses tag:planks with tagItems containing birch_planks
        var tagRecipe = index.getRecipesFor("minecraft:stick").stream()
                .filter(r -> r.grid().stream().anyMatch(s -> s != null && "tag:planks".equals(s.id())))
                .findFirst()
                .orElseThrow();
        CraftStep step = new CraftStep(
                1,
                "minecraft:stick",
                "Stick",
                tagRecipe.recipeType(),
                tagRecipe,
                8,
                0,
                8,
                1,
                8,
                0,
                false,
                Map.of("tag:planks", 2)
        );

        assertEquals(Readiness.MISSING, PlannerState.stepReadiness(step, Map.of()));
        assertEquals(Readiness.MISSING, PlannerState.stepReadiness(step, Map.of("minecraft:birch_planks", 1)));
        assertEquals(Readiness.FULL_READY, PlannerState.stepReadiness(step, Map.of("minecraft:birch_planks", 2)));
    }

    @Test
    void buildHudSummaryFiltersCompletedAndTruncatesCleanly() {
        PlanResult full = CraftPlanner.plan(
                index,
                "REINFORCED_ALLOY_INGOT",
                16,
                Map.of("minecraft:coal", 1024),
                Set.of("CARBON")
        );
        HudSummary summary = PlannerState.buildHudSummary(index, full, Map.of("minecraft:coal", 1024), 2, 2);
        assertNotNull(summary);
        assertEquals("REINFORCED_ALLOY_INGOT", summary.targetKey());
        assertEquals(16, summary.targetQty());
        assertTrue(summary.doneSteps() >= 1);
        assertFalse(summary.allDone());
        assertEquals(2, summary.visibleSteps().size());
        assertEquals(full.steps().size() - summary.doneSteps() - 2, summary.hiddenSteps());
        assertTrue(summary.visibleSteps().stream().noneMatch(e -> "CARBON".equals(e.step().itemKey())));
        // Coal is completely covered by inventory (remaining == 0), so it should NOT appear in missing raw list
        assertTrue(summary.visibleRaw().stream().noneMatch(r -> "minecraft:coal".equals(r.key())));
        assertEquals(Math.max(0, (int) full.rawMaterials().stream().filter(r -> r.remaining() > 0).count() - 2), summary.hiddenRaw());
    }

    @Test
    void viewerConfigPersistsPlannerStateAndUpgradesV110Config(@TempDir Path tmp) throws Exception {
        Path v110 = tmp.resolve("legacy-config.json");
        Files.writeString(v110, """
                {
                  "overlayVisible": true,
                  "transparentOverlay": true,
                  "plannerSubtractInventory": false,
                  "maxColumns": 8,
                  "bookmarks": ["GOLD_PAN"]
                }
                """);
        ViewerConfig upgraded = ViewerConfig.load(v110);
        assertTrue(upgraded.plannerHudVisible);
        assertEquals(PlannerHudAnchor.TOP_LEFT, upgraded.plannerHudAnchor);
        assertEquals(PlannerHudMode.BOTH, upgraded.plannerHudMode);
        assertNull(upgraded.activePlanKey);
        assertNotNull(upgraded.activePlanCompleted);
        assertFalse(upgraded.plannerSubtractInventory);
        assertEquals(8, upgraded.maxColumns);

        // Mutate, save, and reload round-trip
        Path roundTrip = tmp.resolve("saved-config.json");
        upgraded.plannerHudVisible = false;
        upgraded.plannerHudAnchor = PlannerHudAnchor.MIDDLE_RIGHT;
        upgraded.plannerHudMode = PlannerHudMode.STEPS_ONLY;
        upgraded.activePlanKey = "REINFORCED_ALLOY_INGOT";
        upgraded.activePlanQty = 16;
        upgraded.activePlanCompleted = List.of("CARBON", "STEEL_INGOT");
        upgraded.save(roundTrip);

        ViewerConfig reloaded = ViewerConfig.load(roundTrip);
        assertFalse(reloaded.plannerHudVisible);
        assertEquals(PlannerHudAnchor.MIDDLE_RIGHT, reloaded.plannerHudAnchor);
        assertEquals(PlannerHudMode.STEPS_ONLY, reloaded.plannerHudMode);
        assertEquals("REINFORCED_ALLOY_INGOT", reloaded.activePlanKey);
        assertEquals(16, reloaded.activePlanQty);
        assertEquals(List.of("CARBON", "STEEL_INGOT"), reloaded.activePlanCompleted);
    }

    @Test
    void headerNameTruncationPreservesFullQtySuffix() {
        // Fixed 6px-per-char width model simulating tight 120px header space
        String fullName = "Redstone Alloy Ingot";
        String suffix = " x16";
        int maxTitleW = 120;
        int qtyW = suffix.length() * 6;
        int maxNameW = Math.max(12, maxTitleW - qtyW);

        String trimmed = PlannerState.truncateNameWithEllipsis(
                fullName,
                maxNameW,
                s -> s.length() * 6,
                (s, w) -> s.substring(0, Math.min(s.length(), Math.max(0, w / 6)))
        );

        String combined = trimmed + suffix;
        assertTrue(trimmed.endsWith(".."), "Trimmed name should end with '..': " + trimmed);
        assertTrue(combined.endsWith(" x16"), "Full quantity suffix must remain intact: " + combined);
        assertTrue(combined.length() * 6 <= maxTitleW, "Combined header must fit inside maxTitleW");
    }

    @Test
    void orderStepsForDisplayPutsIncompleteFirstAndPreservesOriginalNumbers() {
        PlanResult basePlan = CraftPlanner.plan(index, "REINFORCED_ALLOY_INGOT", 16, null, Set.of());
        assertTrue(basePlan.steps().size() >= 4);
        String key1 = basePlan.steps().get(0).itemKey();
        String key2 = basePlan.steps().get(1).itemKey();

        PlanResult markedPlan = CraftPlanner.plan(index, "REINFORCED_ALLOY_INGOT", 16, null, Set.of(key1, key2));
        var ordered = PlannerState.orderStepsForDisplay(markedPlan.steps());
        assertEquals(markedPlan.steps().size(), ordered.size());

        // Step 3 must now sit at the very top with original number 3 intact
        assertEquals(3, ordered.get(0).originalNumber());
        assertFalse(ordered.get(0).done());

        // All incomplete steps precede all done steps, each preserving strictly ascending topological order
        boolean seenDone = false;
        int prevPendingNum = 0;
        int prevDoneNum = 0;
        for (var entry : ordered) {
            if (entry.done()) {
                seenDone = true;
                assertTrue(entry.originalNumber() > prevDoneNum);
                prevDoneNum = entry.originalNumber();
            } else {
                assertFalse(seenDone, "Incomplete step found after DONE step: " + entry.step().itemKey());
                assertTrue(entry.originalNumber() > prevPendingNum);
                prevPendingNum = entry.originalNumber();
            }
        }
        int n = ordered.size();
        assertTrue(ordered.get(n - 2).done());
        assertEquals(1, ordered.get(n - 2).originalNumber());
        assertTrue(ordered.get(n - 1).done());
        assertEquals(2, ordered.get(n - 1).originalNumber());

        // Auto-done steps (0 toCraft via inventory) must also shift to the bottom
        PlanResult invPlan = CraftPlanner.plan(
                index,
                "REINFORCED_ALLOY_INGOT",
                16,
                Map.of("DAMASCUS_STEEL_INGOT", 32),
                Set.of()
        );
        var invOrdered = PlannerState.orderStepsForDisplay(invPlan.steps());
        var damascusEntry = invOrdered.stream()
                .filter(e -> "DAMASCUS_STEEL_INGOT".equals(e.step().itemKey()))
                .findFirst()
                .orElseThrow();
        assertTrue(damascusEntry.done());
        assertTrue(invOrdered.indexOf(damascusEntry) >= invOrdered.size() - 2);
        assertFalse(invOrdered.get(0).done());
    }

    @Test
    void automatedProgressionPersistsAcrossTargetSwitchesAndClears() {
        ViewerConfig cfg = new ViewerConfig();
        assertTrue(PlannerState.toggleAutomated(cfg, "DURALUMIN_INGOT", false));
        assertTrue(PlannerState.isAutomated(cfg, "DURALUMIN_INGOT"));

        PlannerState.setAutomatedBulk(cfg, List.of("STEEL_INGOT", "DURALUMIN_INGOT", "CARBON"), true, false);
        assertEquals(Set.of("DURALUMIN_INGOT", "STEEL_INGOT", "CARBON"), PlannerState.automatedSet(cfg));

        PlannerState.setTarget(cfg, "REINFORCED_ALLOY_INGOT", 16, false);
        PlannerState.toggleCompleted(cfg, "HARDENED_METAL_INGOT", false);
        PlannerState.setTarget(cfg, "REDSTONE_ALLOY", 8, false);
        assertTrue(cfg.activePlanCompleted.isEmpty());
        // Automated progression milestones survive target switch, reset checkmarks, and clearPlan
        assertEquals(Set.of("DURALUMIN_INGOT", "STEEL_INGOT", "CARBON"), PlannerState.automatedSet(cfg));
        PlannerState.clearCompleted(cfg, false);
        PlannerState.clearPlan(cfg, false);
        assertEquals(Set.of("DURALUMIN_INGOT", "STEEL_INGOT", "CARBON"), PlannerState.automatedSet(cfg));

        PlannerState.setAutomatedBulk(cfg, List.of("STEEL_INGOT"), false, false);
        assertFalse(PlannerState.isAutomated(cfg, "STEEL_INGOT"));
        assertFalse(PlannerState.toggleAutomated(cfg, "DURALUMIN_INGOT", false));
        assertEquals(Set.of("CARBON"), PlannerState.automatedSet(cfg));

        PlannerState.clearAutomated(cfg, false);
        assertTrue(PlannerState.automatedSet(cfg).isEmpty());
    }

    @Test
    void multiTargetStateAddUpdateRemoveAndPersistAcrossConfigReload(@TempDir Path tmp) throws Exception {
        ViewerConfig cfg = new ViewerConfig();
        PlannerState.setTarget(cfg, "CARGO_MANAGER", 1, false);
        PlannerState.addTarget(cfg, "CARGO_CONNECTOR_NODE", 16, false);
        PlannerState.addTarget(cfg, "CARGO_INPUT_NODE", 8, false);
        PlannerState.addTarget(cfg, "CARGO_CONNECTOR_NODE", 4, false); // merges to 20

        Map<String, Integer> expected = new java.util.LinkedHashMap<>();
        expected.put("CARGO_MANAGER", 1);
        expected.put("CARGO_CONNECTOR_NODE", 20);
        expected.put("CARGO_INPUT_NODE", 8);
        assertEquals(expected, PlannerState.getTargets(cfg));

        PlannerState.setTargetQty(cfg, "CARGO_INPUT_NODE", 12, false);
        assertEquals(12, PlannerState.getTargets(cfg).get("CARGO_INPUT_NODE"));

        PlanResult multi = CraftPlanner.planMulti(index, PlannerState.getTargets(cfg), null, Set.of(), Set.of());
        HudSummary hud = PlannerState.buildHudSummary(index, multi, Map.of(), 4, 4);
        assertEquals(3, hud.targetCount());
        assertEquals("CARGO_MANAGER", hud.targetKey());

        Path multiPath = tmp.resolve("multi-config.json");
        cfg.save(multiPath);
        ViewerConfig reloaded = ViewerConfig.load(multiPath);
        assertEquals(PlannerState.getTargets(cfg), PlannerState.getTargets(reloaded));

        PlannerState.removeTarget(reloaded, "CARGO_MANAGER", false);
        assertEquals(2, PlannerState.getTargets(reloaded).size());
        assertEquals("CARGO_CONNECTOR_NODE", reloaded.activePlanKey);
        assertEquals(20, reloaded.activePlanQty);

        PlannerState.removeTarget(reloaded, "CARGO_CONNECTOR_NODE", false);
        PlannerState.removeTarget(reloaded, "CARGO_INPUT_NODE", false);
        assertFalse(PlannerState.hasActivePlan(reloaded));
        assertNull(reloaded.activePlanKey);
    }

    @Test
    void trackedChestCanonicalizesDoubleChestAndPersistsThroughConfig(@TempDir Path tmp) throws Exception {
        ChestTarget leftSide = ChestTarget.canonical(
                "hamauniverse.my.id", "minecraft:overworld", 10, 64, 20, 11, 64, 20, "Double Chest");
        ChestTarget rightSide = ChestTarget.canonical(
                "hamauniverse.my.id", "minecraft:overworld", 11, 64, 20, 10, 64, 20, "Double Chest");
        assertEquals(leftSide, rightSide);
        assertTrue(leftSide.matchesBlock(rightSide));

        ChestTarget upgradedHalf = ChestTarget.canonical(
                "hamauniverse.my.id", "minecraft:overworld", 11, 64, 20, null, null, null, "Chest");
        assertTrue(leftSide.matchesBlock(upgradedHalf));
        assertTrue(upgradedHalf.matchesBlock(rightSide));

        ChestTarget otherDim = ChestTarget.canonical(
                "hamauniverse.my.id", "minecraft:the_nether", 10, 64, 20, null, null, null, "Chest");
        assertFalse(leftSide.matchesBlock(otherDim));

        ChestTarget otherServer = ChestTarget.canonical(
                "other.server", "minecraft:overworld", 10, 64, 20, null, null, null, "Chest");
        assertFalse(leftSide.matchesBlock(otherServer));

        ViewerConfig cfg = new ViewerConfig();
        assertTrue(cfg.plannerAutoChecklist);
        assertTrue(cfg.plannerUseTrackedChest);
        TrackedChestState.setTrackedTarget(cfg, leftSide, true, false);
        assertTrue(TrackedChestState.hasTrackedChest(cfg));
        assertTrue(TrackedChestState.matchesConfigured(cfg, rightSide));

        boolean changed = TrackedChestState.updateCachedItems(
                cfg, Map.of("DAMASCUS_STEEL_INGOT", 32, "INVALID_ZERO", 0), 1_000_000L, false);
        assertTrue(changed);
        assertEquals(32, TrackedChestState.getActiveCount(cfg, "hamauniverse.my.id", "DAMASCUS_STEEL_INGOT"));
        assertEquals(0, TrackedChestState.getActiveCount(cfg, "other.server", "DAMASCUS_STEEL_INGOT"));
        assertEquals(32, TrackedChestState.totalItemCount(cfg));
        assertEquals(1, TrackedChestState.distinctTypeCount(cfg));

        assertEquals("Never (open chest)", TrackedChestState.formatRelativeSyncAge(0L, 1_000_000L));
        assertEquals("just now", TrackedChestState.formatRelativeSyncAge(1_000_000L, 1_002_000L));
        assertEquals("30s ago", TrackedChestState.formatRelativeSyncAge(1_000_000L, 1_030_000L));
        assertEquals("5m ago", TrackedChestState.formatRelativeSyncAge(1_000_000L, 1_300_000L));
        assertEquals("2h ago", TrackedChestState.formatRelativeSyncAge(1_000_000L, 8_200_000L));

        Path cfgPath = tmp.resolve("chest-config.json");
        cfg.plannerAutoChecklist = false;
        cfg.save(cfgPath);
        ViewerConfig reloaded = ViewerConfig.load(cfgPath);
        assertFalse(reloaded.plannerAutoChecklist);
        assertTrue(TrackedChestState.hasTrackedChest(reloaded));
        assertTrue(TrackedChestState.matchesConfigured(reloaded, rightSide));
        assertEquals(32, reloaded.trackedChestItems.get("DAMASCUS_STEEL_INGOT"));
        assertEquals(1, reloaded.trackedChestItems.size());

        TrackedChestState.clearTrackedChest(reloaded, false);
        assertFalse(TrackedChestState.hasTrackedChest(reloaded));
        assertTrue(reloaded.trackedChestItems.isEmpty());
    }
}
