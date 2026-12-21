package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.PlannerState.HudStepEntry;
import id.arunika.sfrecipes.data.PlannerState.Readiness;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * [hud-resep] Recipe card of the in-world HUD: the grid plus "have/need" for the whole amount.
 * Its source is either one step of the Craft Planner or a single recipe pinned by the player.
 */
public record RecipeCard(
        String itemKey,
        String displayName,
        int qty,
        RecipeDef recipe,
        List<Ingredient> ingredients,
        boolean pinned,
        int position,
        int total
) {
    public static final int MAX_QTY = 9999;

    public record Ingredient(String key, SlotIngredient slot, int have, int need) {
        public boolean enough() {
            return have >= need;
        }
    }

    // [hud-resep-langkah] langkah yang sedang tampil; manual = dipilih pemain dengan tombol pindah
    private static String shownKey = null;
    private static boolean manual = false;
    private static boolean wasReady = false;

    public static RecipeCard ofStep(CraftStep step, Map<String, Integer> stock, int position, int total) {
        return new RecipeCard(step.itemKey(), step.displayName(), step.produced(), step.recipe(),
                ingredients(step.recipe(), step.stepIngredients(), stock), false, position, total);
    }

    /** Card for a pinned recipe; {@code qty} counts output items, so the ingredients follow whole batches. */
    public static RecipeCard ofPinned(RecipeIndex index, RecipeDef recipe, int qty, Map<String, Integer> stock) {
        int perBatch = Math.max(1, recipe.output().count());
        long batches = ((long) Math.max(1, qty) + perBatch - 1) / perBatch;
        Map<String, Integer> needs = new LinkedHashMap<>();
        for (SlotIngredient slot : recipe.grid()) {
            if (slot != null && slot.id() != null && !slot.id().isEmpty()) {
                int add = (int) Math.min(Integer.MAX_VALUE, Math.max(1, slot.count()) * batches);
                needs.merge(slot.id(), add, (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
            }
        }
        String key = recipe.output().id();
        return new RecipeCard(key, index.getDisplayName(key), (int) Math.min(Integer.MAX_VALUE, batches * perBatch),
                recipe, ingredients(recipe, needs, stock), true, 0, 0);
    }

    private static List<Ingredient> ingredients(RecipeDef recipe, Map<String, Integer> needs, Map<String, Integer> stock) {
        Map<String, SlotIngredient> slots = new LinkedHashMap<>();
        for (SlotIngredient slot : recipe.grid()) {
            if (slot != null) {
                slots.putIfAbsent(slot.id(), slot);
            }
        }
        List<Ingredient> out = new ArrayList<>();
        needs.forEach((key, need) -> out.add(new Ingredient(key, slots.get(key),
                stock == null ? 0 : PlannerState.countAvailable(recipe, key, stock), need)));
        return List.copyOf(out);
    }

    /**
     * [hud-resep-langkah] Picks the step to show. A step chosen by the player stays until it is done.
     * Otherwise the first ready step is shown and kept until it is done, even after its ingredients
     * moved from the inventory into a machine.
     */
    public static int pickStep(List<HudStepEntry> steps) {
        if (steps.isEmpty()) {
            resetStep();
            return -1;
        }
        int shown = indexOf(steps, shownKey);
        if (shown < 0) {
            manual = false;
        } else if (manual || wasReady || steps.get(shown).readiness() != Readiness.MISSING) {
            wasReady |= steps.get(shown).readiness() != Readiness.MISSING;
            return shown;
        }
        int pick = firstWith(steps, Readiness.FULL_READY);
        if (pick < 0) {
            pick = firstWith(steps, Readiness.PARTIAL_READY);
        }
        wasReady = pick >= 0;
        pick = Math.max(0, pick);
        shownKey = steps.get(pick).step().itemKey();
        return pick;
    }

    /** Moves the shown step by {@code delta}, wrapping around at both ends. */
    public static void moveStep(List<HudStepEntry> steps, int delta) {
        int at = pickStep(steps);
        if (at >= 0) {
            shownKey = steps.get(Math.floorMod(at + delta, steps.size())).step().itemKey();
            manual = true;
        }
    }

    public static void resetStep() {
        shownKey = null;
        manual = false;
        wasReady = false;
    }

    private static int indexOf(List<HudStepEntry> steps, String key) {
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).step().itemKey().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    private static int firstWith(List<HudStepEntry> steps, Readiness readiness) {
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).readiness() == readiness) {
                return i;
            }
        }
        return -1;
    }

    // [hud-resep-pin] satu resep yang disematkan, disimpan di konfigurasi supaya tetap ada setelah keluar game

    public static boolean isPinned(ViewerConfig cfg, RecipeDef recipe) {
        return cfg != null && recipe != null && recipe.id().equals(cfg.pinnedRecipeId)
                && recipe.output().id().equals(cfg.pinnedRecipeItem);
    }

    public static void pin(ViewerConfig cfg, RecipeDef recipe, int qty) {
        cfg.pinnedRecipeItem = recipe.output().id();
        cfg.pinnedRecipeId = recipe.id();
        cfg.pinnedRecipeQty = Math.max(1, Math.min(MAX_QTY, qty));
        PlannerState.markDirty();
    }

    public static void unpin(ViewerConfig cfg) {
        cfg.pinnedRecipeItem = null;
        cfg.pinnedRecipeId = null;
        cfg.pinnedRecipeQty = 1;
        PlannerState.markDirty();
    }

    /** The pinned recipe, or null when nothing is pinned or the recipe no longer exists in the data. */
    public static RecipeDef pinnedRecipe(ViewerConfig cfg, RecipeIndex index) {
        if (cfg == null || index == null || cfg.pinnedRecipeId == null) {
            return null;
        }
        for (RecipeDef r : index.database().recipes()) {
            if (isPinned(cfg, r)) {
                return r;
            }
        }
        return null;
    }

    /** Next amount for the +/- buttons: one batch, or with Shift the next multiple of 64. */
    public static int stepQty(int qty, int perBatch, int dir, boolean shift) {
        int step = shift ? 64 : Math.max(1, perBatch);
        int next = dir > 0 ? (qty / step + 1) * step : ((qty + step - 1) / step - 1) * step;
        return Math.max(Math.max(1, Math.min(perBatch, MAX_QTY)), Math.min(MAX_QTY, next));
    }
}
