package id.arunika.sfrecipes;

import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.PlannerState.HudStepEntry;
import id.arunika.sfrecipes.data.PlannerState.Readiness;
import id.arunika.sfrecipes.data.RecipeCard;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** [hud-resep] */
class RecipeCardTest {
    private static RecipeIndex index;

    @BeforeAll
    static void init() {
        index = new RecipeIndex(SlimefunData.loadFromClasspath());
    }

    @BeforeEach
    void reset() {
        RecipeCard.resetStep();
    }

    private static CraftStep steel(int qty) {
        return CraftPlanner.plan(index, "STEEL_INGOT", qty, null, Set.of()).steps().stream()
                .filter(s -> "STEEL_INGOT".equals(s.itemKey())).findFirst().orElseThrow();
    }

    private static int need(RecipeCard card, String key) {
        return card.ingredients().stream().filter(i -> key.equals(i.key())).findFirst().orElseThrow().need();
    }

    @Test
    void stepCardShowsNeedForTheWholeStep() {
        RecipeCard card = RecipeCard.ofStep(steel(64), Map.of("IRON_DUST", 64, "CARBON", 10), 2, 5);
        assertEquals(64, card.qty());
        assertEquals(3, card.ingredients().size());
        for (RecipeCard.Ingredient i : card.ingredients()) {
            assertEquals(64, i.need());
            assertEquals("IRON_DUST".equals(i.key()), i.enough(), i.key());
        }
    }

    @Test
    void pinnedCardMatchesThePlannerForEveryAmount() {
        RecipeDef recipe = steel(1).recipe();
        for (int qty : new int[]{1, 7, 64, 500}) {
            RecipeCard card = RecipeCard.ofPinned(index, recipe, qty, null);
            steel(qty).stepIngredients().forEach((k, n) -> assertEquals(n, need(card, k), k));
        }
    }

    @Test
    void pinnedAmountRoundsUpToWholeBatches() {
        RecipeDef multi = index.database().recipes().stream()
                .filter(r -> r.output().count() == 4 && r.grid().stream().anyMatch(s -> s != null)).findFirst().orElseThrow();
        RecipeCard card = RecipeCard.ofPinned(index, multi, 5, Map.of());
        assertEquals(8, card.qty());
        String key = card.ingredients().get(0).key();
        assertEquals(2 * need(RecipeCard.ofPinned(index, multi, 1, Map.of()), key), need(card, key));
    }

    @Test
    void everyRecipeGivesACard() {
        for (RecipeDef r : index.database().recipes()) {
            RecipeCard card = RecipeCard.ofPinned(index, r, RecipeCard.MAX_QTY, Map.of());
            assertTrue(card.ingredients().stream().allMatch(i -> i.need() > 0 && i.slot() != null), r.id());
        }
    }

    private static List<HudStepEntry> entries(Readiness... r) {
        List<CraftStep> steps = CraftPlanner.plan(index, "REINFORCED_ALLOY_INGOT", 1, null, Set.of()).steps();
        List<HudStepEntry> out = new ArrayList<>();
        for (int i = 0; i < r.length; i++) {
            out.add(new HudStepEntry(steps.get(i), r[i]));
        }
        return out;
    }

    @Test
    void picksTheFirstReadyStepAndKeepsItWhileItsIngredientsAreInTheMachine() {
        Readiness no = Readiness.MISSING;
        Readiness yes = Readiness.FULL_READY;
        assertEquals(-1, RecipeCard.pickStep(List.of()));
        assertEquals(0, RecipeCard.pickStep(entries(no, no, no)));
        assertEquals(1, RecipeCard.pickStep(entries(no, yes, yes)), "langkah yang belum siap memberi jalan");
        assertEquals(1, RecipeCard.pickStep(entries(yes, no, yes)), "bahan yang sudah masuk mesin tidak memindahkan kartu");
        List<HudStepEntry> done = new ArrayList<>(entries(no, no, yes));
        done.remove(1);
        assertEquals(1, RecipeCard.pickStep(done), "selesai, lanjut ke langkah siap berikutnya");
    }

    @Test
    void chosenStepStaysUntilDoneAndMovingWraps() {
        List<HudStepEntry> steps = entries(Readiness.FULL_READY, Readiness.MISSING, Readiness.MISSING);
        RecipeCard.moveStep(steps, -1);
        assertEquals(2, RecipeCard.pickStep(steps));
        RecipeCard.moveStep(steps, 1);
        assertEquals(0, RecipeCard.pickStep(steps));
        RecipeCard.moveStep(steps, 1);
        assertEquals(1, RecipeCard.pickStep(steps));
        steps.remove(1);
        assertEquals(0, RecipeCard.pickStep(steps));
    }

    @Test
    void amountButtons() {
        assertEquals(2, RecipeCard.stepQty(1, 1, 1, false));
        assertEquals(64, RecipeCard.stepQty(1, 1, 1, true));
        assertEquals(128, RecipeCard.stepQty(64, 1, 1, true));
        assertEquals(1, RecipeCard.stepQty(64, 1, -1, true));
        assertEquals(1, RecipeCard.stepQty(1, 1, -1, false));
        assertEquals(8, RecipeCard.stepQty(4, 4, 1, false));
        assertEquals(4, RecipeCard.stepQty(4, 4, -1, false));
        assertEquals(RecipeCard.MAX_QTY, RecipeCard.stepQty(RecipeCard.MAX_QTY, 1, 1, true));
    }

    @Test
    void pinSurvivesRestart(@TempDir Path dir) throws Exception {
        RecipeDef recipe = steel(1).recipe();
        ViewerConfig cfg = new ViewerConfig();
        RecipeCard.pin(cfg, recipe, 64);
        Path file = dir.resolve("c.json");
        cfg.save(file);
        assertTrue(Files.exists(file));
        ViewerConfig back = ViewerConfig.load(file);
        assertEquals(recipe, RecipeCard.pinnedRecipe(back, index));
        assertEquals(64, back.pinnedRecipeQty);
        RecipeCard.unpin(back);
        assertNull(RecipeCard.pinnedRecipe(back, index));
    }
}
