package id.arunika.sfrecipes;

import id.arunika.sfrecipes.automake.AutoMakeMath;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.CraftPlanner.PlanResult;
import id.arunika.sfrecipes.data.CraftPlanner.RawMaterial;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [alat-vanilla] Diamond Hoe dan Axe dari crafting table: dipilih pemain, dibuat sedikit-sedikit, tidak menumpuk. */
class VanillaToolsTest {
    private static final RecipeIndex INDEX = new RecipeIndex(SlimefunData.loadFromClasspath());
    private static final String HOE = "minecraft:diamond_hoe";
    private static final String AXE = "minecraft:diamond_axe";
    private static final String GC = "DYNATECH_GROWTH_CHAMBER_MARK_2_X64";

    private static Map<String, Integer> per(CraftStep s) {
        Map<String, Integer> out = new LinkedHashMap<>();
        s.recipe().grid().stream().filter(g -> g != null).forEach(g -> out.merge(g.id(), g.count(), Integer::sum));
        return out;
    }

    private static int stackOf(String key) {
        return INDEX.getRecipesFor(key).stream().anyMatch(r -> CraftPlanner.VANILLA_CRAFTING.equals(r.recipeType())) ? 1 : 64;
    }

    private static ViewerConfig config(String target, int qty, boolean picked) {
        ViewerConfig cfg = new ViewerConfig();
        PlannerState.setTarget(cfg, target, qty, false);
        cfg.preferredRecipes = new LinkedHashMap<>();
        if (picked) {
            cfg.preferredRecipes.put(HOE, "vanilla:diamond_hoe");
            cfg.preferredRecipes.put(AXE, "vanilla:diamond_axe");
        }
        return cfg;
    }

    private static PlanResult plan(ViewerConfig cfg, Map<String, Integer> stock) {
        return CraftPlanner.planMulti(INDEX, PlannerState.getTargets(cfg), stock, Set.of(), Set.of(), true,
                PlannerState.autoMakeRecipesMap(INDEX, cfg));
    }

    private static Map<String, Integer> raw(PlanResult p) {
        return p.rawMaterials().stream().collect(Collectors.toMap(RawMaterial::key, RawMaterial::totalNeeded));
    }

    @Test
    void toolsStayRawUntilPicked() {
        Map<String, Integer> before = raw(plan(config(GC, 4, false), Map.of()));
        assertEquals(1024, before.get(HOE));
        assertEquals(512, before.get(AXE));

        Map<String, Integer> after = raw(plan(config(GC, 4, true), Map.of()));
        assertFalse(after.containsKey(HOE) || after.containsKey(AXE));
        assertEquals(1024 * 2 + 512 * 3, after.get("minecraft:diamond") - before.getOrDefault("minecraft:diamond", 0));
        assertEquals(1024 * 2 + 512 * 2, after.get("minecraft:stick") - before.getOrDefault("minecraft:stick", 0));
        assertEquals(1, CraftPlanner.alternativeRecipesFor(INDEX, HOE, false, Set.of(), Map.of()).size());
    }

    /** Item vanilla lain tetap dikumpulkan AutoMake walau di planner dipilih dibuat mesin. */
    @Test
    void autoMakeOnlyCraftsTools() {
        ViewerConfig cfg = config("minecraft:sand", 64, true);
        assertTrue(PlannerState.plannerRecipesMap(INDEX, cfg).containsKey("minecraft:sand"));
        assertEquals(Set.of(HOE, AXE), PlannerState.autoMakeRecipesMap(INDEX, cfg).keySet());
        cfg.plannerVanillaRecipes = false;
        assertTrue(PlannerState.autoMakeRecipesMap(INDEX, cfg).isEmpty());
        assertTrue(INDEX.searchCatalog("", "vanilla").stream().noneMatch(e -> HOE.equals(e.key())));
    }

    @Test
    void onlyTheNormalFastCraftingTableIsAccepted() {
        assertEquals(CraftPlanner.VANILLA_CRAFTING, AutoMakeMath.machineTypeFromTitle("Fast Crafting Table"));
        assertEquals("ENHANCED_CRAFTING_TABLE", AutoMakeMath.machineTypeFromTitle("Fast Enhanced Crafting Table"));
        assertEquals(null, AutoMakeMath.machineTypeFromTitle("Fast Crafting Table (Bedrock)"));
        assertEquals(null, AutoMakeMath.machineTypeFromTitle("Fast Furnace"));
    }

    /** Pesanan Kebat, dijalankan putaran demi putaran dengan aturan yang sama seperti AutoMakeController.plan. */
    @Test
    void wholeOrderFinishesWithoutPilingUpTools() {
        for (int usable : new int[]{35, 20}) {
            ViewerConfig cfg = config(GC, 4, true);
            Map<String, Integer> stock = new LinkedHashMap<>(raw(plan(cfg, Map.of())));
            int most = 0;
            int rounds = 0; int toolRounds = 0;
            while (true) {
                List<CraftStep> pending = plan(cfg, stock).steps().stream().filter(s -> s.toCraft() > 0).toList();
                if (pending.isEmpty()) {
                    break;
                }
                boolean worked = false;
                for (CraftStep s : AutoMakeMath.toolUsersFirst(pending, stock, VanillaToolsTest::per, VanillaToolsTest::stackOf, usable)) {
                    Map<String, Integer> per = per(s);
                    int can = AutoMakeMath.craftable(per, stock);
                    int wanted = !AutoMakeMath.isToolStep(s) ? s.batches()
                            : AutoMakeMath.toolsNow(s, pending, stock, VanillaToolsTest::per, VanillaToolsTest::stackOf, usable);
                    Map<String, Integer> sizes = per.keySet().stream().collect(Collectors.toMap(k -> k, VanillaToolsTest::stackOf));
                    int n = AutoMakeMath.roundSize(wanted, can, per, sizes, s.recipe().output().count(), stackOf(s.itemKey()), usable, Map.of());
                    if (n <= 0) {
                        continue;
                    }
                    per.forEach((k, v) -> stock.merge(k, -v * n, Integer::sum));
                    stock.merge(s.itemKey(), n * s.recipe().output().count(), Integer::sum);
                    worked = true; toolRounds += AutoMakeMath.isToolStep(s) ? 1 : 0;
                    break;
                }
                assertTrue(worked, "macet dengan " + usable + " slot, sesudah " + rounds + " putaran");
                most = Math.max(most, stock.getOrDefault(HOE, 0) + stock.getOrDefault(AXE, 0));
                assertTrue(++rounds < 20000, "tidak selesai: " + usable + " slot, " + stock.get(HOE) + " cangkul, " + pending.stream().map(CraftStep::itemKey).toList());
            }
            assertEquals(4, stock.get(GC));
            assertEquals(0, stock.getOrDefault(HOE, 0) + stock.getOrDefault(AXE, 0));
            assertTrue(most <= usable, most + " alat menumpuk dengan " + usable + " slot");
            System.out.println("[alat] " + usable + " slot: " + rounds + " putaran (" + toolRounds + " membuat alat), paling banyak " + most + " alat");
        }
    }
}
