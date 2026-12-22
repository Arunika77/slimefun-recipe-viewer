package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.automake.AutoMakeStations;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.CraftPlanner.PlanResult;
import id.arunika.sfrecipes.data.CraftPlanner.RawMaterial;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

/**
 * Shared persistent Crafting Planner state and throttled live HUD summary cache.
 */
public final class PlannerState {
    private static final long REFRESH_INTERVAL_MS = 250L;

    public enum Readiness {
        FULL_READY,
        PARTIAL_READY,
        MISSING
    }

    public record HudStepEntry(CraftStep step, Readiness readiness) {
    }

    public record OrderedStep(int originalNumber, CraftStep step, boolean done) {
    }

    public record HudSummary(
            String targetKey,
            String targetName,
            int targetQty,
            int targetCount,
            Map<String, Integer> targets,
            int totalSteps,
            int doneSteps,
            boolean allDone,
            List<HudStepEntry> visibleSteps,
            int hiddenSteps,
            List<RawMaterial> visibleRaw,
            int hiddenRaw
    ) {
    }

    private static PlanResult cachedPlan = null;
    private static Map<String, Integer> cachedInv = null;
    private static HudSummary cachedHudSummary = null;
    private static Map<String, Integer> cachedStock = null;
    private static List<HudStepEntry> cachedSteps = List.of();
    private static RecipeCard cachedPin = null;
    private static long pinRefreshMs = 0L;
    private static boolean pinDirty = true;
    private static long lastRefreshMs = 0L;
    private static boolean dirty = true;

    private PlannerState() {
    }

    public static void markDirty() {
        dirty = true;
        pinDirty = true;
    }

    private static void syncLegacyFields(ViewerConfig cfg) {
        if (cfg.activePlanTargets == null || cfg.activePlanTargets.isEmpty()) {
            cfg.activePlanKey = null;
            cfg.activePlanQty = 1;
        } else {
            Map.Entry<String, Integer> first = cfg.activePlanTargets.entrySet().iterator().next();
            cfg.activePlanKey = first.getKey();
            cfg.activePlanQty = first.getValue();
        }
    }

    private static void ensureTargetsInitialized(ViewerConfig cfg) {
        if (cfg.activePlanTargets == null) {
            cfg.activePlanTargets = new LinkedHashMap<>();
        }
        if (cfg.activePlanTargets.isEmpty() && cfg.activePlanKey != null && !cfg.activePlanKey.isBlank()) {
            cfg.activePlanTargets.put(cfg.activePlanKey, Math.max(1, Math.min(9999, cfg.activePlanQty)));
        }
    }

    public static Map<String, Integer> getTargets(ViewerConfig cfg) {
        if (cfg == null) {
            return Map.of();
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        if (cfg.activePlanTargets != null) {
            for (Map.Entry<String, Integer> e : cfg.activePlanTargets.entrySet()) {
                if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null) {
                    out.put(e.getKey(), Math.max(1, Math.min(9999, e.getValue())));
                }
            }
        }
        if (out.isEmpty() && cfg.activePlanKey != null && !cfg.activePlanKey.isBlank()) {
            out.put(cfg.activePlanKey, Math.max(1, Math.min(9999, cfg.activePlanQty)));
        }
        return Collections.unmodifiableMap(out);
    }

    public static boolean hasActivePlan(ViewerConfig cfg) {
        return !getTargets(cfg).isEmpty();
    }

    public static void setTarget(ViewerConfig cfg, String key, int qty, boolean save) {
        if (cfg == null || key == null || key.isBlank()) {
            return;
        }
        ensureTargetsInitialized(cfg);
        boolean singleSame = cfg.activePlanTargets.size() == 1 && cfg.activePlanTargets.containsKey(key);
        if (!singleSame) {
            if (cfg.activePlanCompleted == null) {
                cfg.activePlanCompleted = new ArrayList<>();
            } else {
                cfg.activePlanCompleted.clear();
            }
        }
        cfg.activePlanTargets.clear();
        cfg.activePlanTargets.put(key, Math.max(1, Math.min(9999, qty)));
        syncLegacyFields(cfg);
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static void addTarget(ViewerConfig cfg, String key, int qty, boolean save) {
        if (cfg == null || key == null || key.isBlank()) {
            return;
        }
        ensureTargetsInitialized(cfg);
        int clampedAdd = Math.max(1, Math.min(9999, qty));
        int prev = cfg.activePlanTargets.getOrDefault(key, 0);
        int next = Math.max(1, Math.min(9999, prev + clampedAdd));
        cfg.activePlanTargets.put(key, next);
        if (cfg.activePlanCompleted != null) {
            cfg.activePlanCompleted.remove(key);
        }
        syncLegacyFields(cfg);
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static void setTargetQty(ViewerConfig cfg, String key, int qty, boolean save) {
        if (cfg == null || key == null || key.isBlank()) {
            return;
        }
        ensureTargetsInitialized(cfg);
        cfg.activePlanTargets.put(key, Math.max(1, Math.min(9999, qty)));
        syncLegacyFields(cfg);
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static void removeTarget(ViewerConfig cfg, String key, boolean save) {
        if (cfg == null || key == null || key.isBlank()) {
            return;
        }
        ensureTargetsInitialized(cfg);
        cfg.activePlanTargets.remove(key);
        if (cfg.activePlanTargets.isEmpty()) {
            clearPlan(cfg, save);
            return;
        }
        if (cfg.activePlanCompleted != null) {
            cfg.activePlanCompleted.remove(key);
        }
        syncLegacyFields(cfg);
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static void setQty(ViewerConfig cfg, int qty, boolean save) {
        if (cfg == null) {
            return;
        }
        Map<String, Integer> targets = getTargets(cfg);
        if (!targets.isEmpty()) {
            String firstKey = targets.keySet().iterator().next();
            setTargetQty(cfg, firstKey, qty, save);
        } else {
            cfg.activePlanQty = Math.max(1, Math.min(9999, qty));
            markDirty();
            if (save) {
                cfg.saveDefault();
            }
        }
    }

    public static void toggleCompleted(ViewerConfig cfg, String stepKey, boolean save) {
        if (cfg == null || stepKey == null || stepKey.isBlank()) {
            return;
        }
        if (cfg.activePlanCompleted == null) {
            cfg.activePlanCompleted = new ArrayList<>();
        }
        if (cfg.activePlanCompleted.contains(stepKey)) {
            cfg.activePlanCompleted.remove(stepKey);
        } else {
            cfg.activePlanCompleted.add(stepKey);
        }
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static void clearCompleted(ViewerConfig cfg, boolean save) {
        if (cfg == null) {
            return;
        }
        if (cfg.activePlanCompleted == null) {
            cfg.activePlanCompleted = new ArrayList<>();
        } else {
            cfg.activePlanCompleted.clear();
        }
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static Set<String> automatedSet(ViewerConfig cfg) {
        if (cfg == null || cfg.automatedItems == null || cfg.automatedItems.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(cfg.automatedItems);
    }

    public static boolean isAutomated(ViewerConfig cfg, String key) {
        return cfg != null && key != null && cfg.automatedItems != null && cfg.automatedItems.contains(key);
    }

    public static boolean toggleAutomated(ViewerConfig cfg, String key, boolean save) {
        if (cfg == null || key == null || key.isBlank()) {
            return false;
        }
        if (cfg.automatedItems == null) {
            cfg.automatedItems = new ArrayList<>();
        }
        boolean enabled;
        if (cfg.automatedItems.contains(key)) {
            cfg.automatedItems.remove(key);
            enabled = false;
        } else {
            cfg.automatedItems.add(key);
            enabled = true;
        }
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
        return enabled;
    }

    public static void setAutomatedBulk(ViewerConfig cfg, Collection<String> keys, boolean enable, boolean save) {
        if (cfg == null || keys == null || keys.isEmpty()) {
            return;
        }
        if (cfg.automatedItems == null) {
            cfg.automatedItems = new ArrayList<>();
        }
        if (enable) {
            for (String k : keys) {
                if (k != null && !k.isBlank() && !cfg.automatedItems.contains(k)) {
                    cfg.automatedItems.add(k);
                }
            }
        } else {
            cfg.automatedItems.removeAll(keys);
        }
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static void clearAutomated(ViewerConfig cfg, boolean save) {
        if (cfg == null) {
            return;
        }
        if (cfg.automatedItems == null) {
            cfg.automatedItems = new ArrayList<>();
        } else {
            cfg.automatedItems.clear();
        }
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static Map<String, String> preferredRecipesMap(ViewerConfig cfg) {
        if (cfg == null || cfg.preferredRecipes == null || cfg.preferredRecipes.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(cfg.preferredRecipes);
    }

    /**
     * [alat-vanilla] Recipe picks for AutoMake: vanilla items are collected, except tools and armor the user chose
     * to make in a Fast Crafting Table.
     */
    public static Map<String, String> autoMakeRecipesMap(RecipeIndex index, ViewerConfig cfg) {
        Map<String, String> out = new LinkedHashMap<>(plannerRecipesMap(index, cfg));
        out.entrySet().removeIf(e -> CraftPlanner.isVanilla(e.getKey()) && index.getRecipesFor(e.getKey()).stream()
                .noneMatch(r -> CraftPlanner.VANILLA_CRAFTING.equals(r.recipeType()) && r.id().equals(e.getValue())));
        return out;
    }

    /** [planner-vanilla] Recipe picks without the vanilla ones. */
    public static Map<String, String> slimefunRecipesMap(ViewerConfig cfg) {
        Map<String, String> out = new LinkedHashMap<>(preferredRecipesMap(cfg));
        out.keySet().removeIf(CraftPlanner::isVanilla);
        return out;
    }

    /** [planner-vanilla] Recipe picks for the planner; a vanilla target without a pick uses its first machine recipe. */
    public static Map<String, String> plannerRecipesMap(RecipeIndex index, ViewerConfig cfg) {
        if (cfg == null || !cfg.plannerVanillaRecipes) {
            return slimefunRecipesMap(cfg);
        }
        Map<String, String> out = new LinkedHashMap<>(preferredRecipesMap(cfg));
        for (String key : getTargets(cfg).keySet()) {
            if (CraftPlanner.isVanilla(key) && !out.containsKey(key)) {
                var options = CraftPlanner.alternativeRecipesFor(index, key, true, automatedSet(cfg), out);
                if (!options.isEmpty()) {
                    out.put(key, options.get(0).id());
                }
            }
        }
        return out;
    }

    public static String getPreferredRecipeId(ViewerConfig cfg, String itemKey) {
        if (cfg == null || cfg.preferredRecipes == null || itemKey == null || itemKey.isBlank()) {
            return null;
        }
        return cfg.preferredRecipes.get(itemKey);
    }

    public static void setPreferredRecipe(ViewerConfig cfg, String itemKey, String recipeId, boolean save) {
        if (cfg == null || itemKey == null || itemKey.isBlank()) {
            return;
        }
        if (cfg.preferredRecipes == null) {
            cfg.preferredRecipes = new LinkedHashMap<>();
        }
        if (recipeId == null || recipeId.isBlank()) {
            cfg.preferredRecipes.remove(itemKey);
        } else {
            cfg.preferredRecipes.put(itemKey, recipeId);
        }
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static void clearPlan(ViewerConfig cfg, boolean save) {
        if (cfg == null) {
            return;
        }
        cfg.activePlanKey = null;
        cfg.activePlanQty = 1;
        if (cfg.activePlanTargets == null) {
            cfg.activePlanTargets = new LinkedHashMap<>();
        } else {
            cfg.activePlanTargets.clear();
        }
        if (cfg.activePlanCompleted == null) {
            cfg.activePlanCompleted = new ArrayList<>();
        } else {
            cfg.activePlanCompleted.clear();
        }
        cachedPlan = null;
        cachedInv = null;
        cachedHudSummary = null;
        markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static Map<String, Integer> scanPlayerInventory(Minecraft client, SlimefunStackFactory stackFactory) {
        Map<String, Integer> counts = new HashMap<>();
        if (client == null || client.player == null || stackFactory == null) {
            return counts;
        }
        Inventory inv = client.player.getInventory();
        for (ItemStack st : inv.getNonEquipmentItems()) {
            accumulateStack(st, stackFactory, counts);
        }
        accumulateStack(inv.getItem(Inventory.SLOT_OFFHAND), stackFactory, counts);
        return counts;
    }

    private static void accumulateStack(ItemStack st, SlimefunStackFactory stackFactory, Map<String, Integer> counts) {
        if (st == null || st.isEmpty()) {
            return;
        }
        String key = stackFactory.identifyIngredient(st);
        if (key != null) {
            counts.merge(key, st.getCount(), Integer::sum);
        }
    }

    public static int getCachedInventoryCount(String key) {
        if (key == null || key.isBlank() || cachedInv == null) {
            return 0;
        }
        return cachedInv.getOrDefault(key, 0);
    }

    public static Map<String, Integer> combineStock(
            Map<String, Integer> invCounts,
            Map<String, Integer> chestCounts
    ) {
        if (invCounts == null && chestCounts == null) {
            return null;
        }
        Map<String, Integer> combined = new HashMap<>();
        if (invCounts != null) {
            for (Map.Entry<String, Integer> e : invCounts.entrySet()) {
                if (e.getKey() != null && e.getValue() != null && e.getValue() > 0) {
                    combined.merge(e.getKey(), e.getValue(), (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
                }
            }
        }
        if (chestCounts != null) {
            for (Map.Entry<String, Integer> e : chestCounts.entrySet()) {
                if (e.getKey() != null && e.getValue() != null && e.getValue() > 0) {
                    combined.merge(e.getKey(), e.getValue(), (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
                }
            }
        }
        return combined;
    }

    public static PlanResult computeNow(
            Minecraft client,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            ViewerConfig cfg
    ) {
        if (cfg == null || !hasActivePlan(cfg) || index == null) {
            cachedPlan = null;
            cachedInv = null;
            cachedHudSummary = null;
            cachedStock = null;
            cachedSteps = List.of();
            dirty = false;
            return null;
        }
        Map<String, Integer> liveInv = (client != null && client.player != null && stackFactory != null)
                ? scanPlayerInventory(client, stackFactory)
                : null;
        Map<String, Integer> chestItems = storedStock(client, cfg);
        Map<String, Integer> subtractStock = combineStock(
                cfg.plannerSubtractInventory ? liveInv : null,
                chestItems
        );
        Map<String, Integer> readinessStock = combineStock(liveInv, chestItems);
        Set<String> completed = cfg.activePlanCompleted != null
                ? Set.copyOf(cfg.activePlanCompleted)
                : Set.of();

        PlanResult plan = CraftPlanner.planMulti(
                index,
                getTargets(cfg),
                subtractStock,
                completed,
                automatedSet(cfg),
                cfg.plannerAutoChecklist,
                plannerRecipesMap(index, cfg)
        );
        cachedInv = liveInv;
        cachedStock = readinessStock;
        cachedSteps = remainingSteps(plan, readinessStock);
        cachedPlan = plan;
        cachedHudSummary = buildHudSummary(index, plan, readinessStock, cfg.plannerHudMaxSteps, cfg.plannerHudMaxRaw);
        lastRefreshMs = System.currentTimeMillis();
        dirty = false;
        return plan;
    }

    public static HudSummary getLiveHudSummary(
            Minecraft client,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            ViewerConfig cfg
    ) {
        if (!hasActivePlan(cfg)) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (dirty || cachedHudSummary == null || (now - lastRefreshMs) >= REFRESH_INTERVAL_MS) {
            computeNow(client, index, stackFactory, cfg);
        }
        return cachedHudSummary;
    }

    /** [hud-resep] Card of the current planner step, or null when every step is done. Call after getLiveHudSummary. */
    public static RecipeCard liveStepCard() {
        int at = RecipeCard.pickStep(cachedSteps);
        return at < 0 ? null : RecipeCard.ofStep(cachedSteps.get(at).step(), cachedStock, at + 1, cachedSteps.size());
    }

    /** [hud-resep] All unfinished steps, not cut to the HUD limit. */
    public static List<HudStepEntry> liveSteps() {
        return cachedSteps;
    }

    /** [hud-resep-pin] Live card of the pinned recipe, or null; works without an active plan. */
    public static RecipeCard livePinnedCard(
            Minecraft client,
            RecipeIndex index,
            SlimefunStackFactory stackFactory,
            ViewerConfig cfg
    ) {
        long now = System.currentTimeMillis();
        if (pinDirty || now - pinRefreshMs >= REFRESH_INTERVAL_MS) {
            RecipeDef recipe = RecipeCard.pinnedRecipe(cfg, index);
            cachedPin = recipe == null ? null : RecipeCard.ofPinned(index, recipe, cfg.pinnedRecipeQty,
                    combineStock(scanPlayerInventory(client, stackFactory), storedStock(client, cfg)));
            pinRefreshMs = now;
            pinDirty = false;
        }
        return cachedPin;
    }

    // [planner-network] isi Network Grid dan Fluffy Barrel yang ditandai ikut dihitung, sama seperti di AutoMake
    private static Map<String, Integer> storedStock(Minecraft client, ViewerConfig cfg) {
        return combineStock(TrackedChestState.getActiveCachedItems(client, cfg),
                AutoMakeStations.plannerStock(cfg, TrackedChestState.resolveServerId(client)));
    }

    private static List<HudStepEntry> remainingSteps(PlanResult plan, Map<String, Integer> stock) {
        List<HudStepEntry> out = new ArrayList<>();
        for (CraftStep s : plan.steps()) {
            if (!s.completed() && s.toCraft() > 0) {
                out.add(new HudStepEntry(s, stepReadiness(s, stock)));
            }
        }
        return List.copyOf(out);
    }

    public static Readiness stepReadiness(CraftStep step, Map<String, Integer> invCounts) {
        if (step == null || step.stepIngredients() == null || step.stepIngredients().isEmpty()
                || invCounts == null || invCounts.isEmpty()) {
            return Readiness.MISSING;
        }
        boolean allFull = true;
        boolean allOneBatch = true;
        for (Map.Entry<String, Integer> e : step.stepIngredients().entrySet()) {
            int totalReq = Math.max(0, e.getValue());
            if (totalReq == 0) {
                continue;
            }
            int avail = countAvailable(step.recipe(), e.getKey(), invCounts);
            int perBatchReq = step.batches() > 0 ? Math.max(1, totalReq / step.batches()) : totalReq;
            if (avail < totalReq) {
                allFull = false;
            }
            if (avail < perBatchReq) {
                allOneBatch = false;
            }
        }
        return allFull ? Readiness.FULL_READY : (allOneBatch ? Readiness.PARTIAL_READY : Readiness.MISSING);
    }

    static int countAvailable(
            RecipeDef recipe,
            String ingKey,
            Map<String, Integer> invCounts
    ) {
        if (ingKey != null && ingKey.startsWith("tag:")
                && recipe != null && recipe.grid() != null) {
            Set<String> tagCandidates = new LinkedHashSet<>();
            for (SlotIngredient slot : recipe.grid()) {
                if (slot != null && ingKey.equals(slot.id()) && slot.tagItems() != null) {
                    tagCandidates.addAll(slot.tagItems());
                }
            }
            int sum = 0;
            for (String candidate : tagCandidates) {
                sum += invCounts.getOrDefault(candidate, 0);
            }
            return sum;
        }
        return invCounts.getOrDefault(ingKey, 0);
    }

    public static HudSummary buildHudSummary(
            RecipeIndex index,
            PlanResult plan,
            Map<String, Integer> invCounts,
            int maxSteps,
            int maxRaw
    ) {
        if (plan == null) {
            return null;
        }
        int totalSteps = plan.steps().size();
        List<HudStepEntry> remainingSteps = remainingSteps(plan, invCounts);
        int doneSteps = totalSteps - remainingSteps.size();

        int safeMaxSteps = Math.max(1, maxSteps);
        List<HudStepEntry> visibleSteps = remainingSteps.size() > safeMaxSteps
                ? List.copyOf(remainingSteps.subList(0, safeMaxSteps))
                : List.copyOf(remainingSteps);
        int hiddenSteps = Math.max(0, remainingSteps.size() - visibleSteps.size());

        List<RawMaterial> remainingRaw = plan.rawMaterials().stream()
                .filter(rm -> rm.remaining() > 0)
                .toList();
        int safeMaxRaw = Math.max(1, maxRaw);
        List<RawMaterial> visibleRaw = remainingRaw.size() > safeMaxRaw
                ? List.copyOf(remainingRaw.subList(0, safeMaxRaw))
                : List.copyOf(remainingRaw);
        int hiddenRaw = Math.max(0, remainingRaw.size() - visibleRaw.size());

        boolean allDone = totalSteps > 0 && remainingSteps.isEmpty();
        String targetName = index != null ? index.getDisplayName(plan.targetKey()) : plan.targetKey();
        return new HudSummary(
                plan.targetKey(),
                targetName,
                plan.targetQty(),
                plan.targets() != null ? plan.targets().size() : 1,
                plan.targets() != null ? plan.targets() : Map.of(),
                totalSteps,
                doneSteps,
                allDone,
                visibleSteps,
                hiddenSteps,
                visibleRaw,
                hiddenRaw
        );
    }

    /**
     * Orders crafting steps for display in the Planner screen: all incomplete steps first
     * (preserving their bottom-up topological order and original 1-based step numbers),
     * followed by completed/satisfied (DONE) steps at the bottom.
     */
    public static List<OrderedStep> orderStepsForDisplay(List<CraftStep> steps) {
        if (steps == null || steps.isEmpty()) {
            return List.of();
        }
        List<OrderedStep> pending = new ArrayList<>(steps.size());
        List<OrderedStep> doneList = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            CraftStep s = steps.get(i);
            boolean isDone = s.completed() || s.toCraft() <= 0;
            OrderedStep entry = new OrderedStep(i + 1, s, isDone);
            if (isDone) {
                doneList.add(entry);
            } else {
                pending.add(entry);
            }
        }
        pending.addAll(doneList);
        return List.copyOf(pending);
    }

    public static String compactQty(int n) {
        if (n < 1000) {
            return Integer.toString(n);
        }
        return String.format(Locale.ROOT, "%.1fk", n / 1000.0);
    }

    public static String truncateNameWithEllipsis(
            String name,
            int maxWidth,
            ToIntFunction<String> widthFn,
            BiFunction<String, Integer, String> substrByWidthFn
    ) {
        if (name == null || name.isEmpty() || maxWidth <= 0) {
            return "";
        }
        if (widthFn.applyAsInt(name) <= maxWidth) {
            return name;
        }
        int dotsW = widthFn.applyAsInt("..");
        if (maxWidth <= dotsW) {
            return substrByWidthFn.apply(name, maxWidth);
        }
        String cut = substrByWidthFn.apply(name, maxWidth - dotsW).stripTrailing();
        return cut + "..";
    }

    public static String defaultTagIcon(String tagId) {
        if (tagId == null) {
            return "minecraft:oak_planks";
        }
        return switch (tagId) {
            case "tag:logs" -> "minecraft:oak_log";
            case "tag:planks" -> "minecraft:oak_planks";
            case "tag:leaves" -> "minecraft:oak_leaves";
            case "tag:saplings" -> "minecraft:oak_sapling";
            case "tag:terracotta" -> "minecraft:terracotta";
            default -> "minecraft:oak_planks";
        };
    }
}
