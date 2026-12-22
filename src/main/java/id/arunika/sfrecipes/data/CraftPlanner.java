package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Dependency-graph crafting planner with topological batch aggregation.
 * Sums shared intermediate dependencies across all branches BEFORE applying recipe batching
 * (e.g. 16x Reinforced Alloy Ingot aggregates 16 + 16 = 32x Damascus Steel Ingot into one step).
 */
public final class CraftPlanner {
    public static final Set<String> NON_CRAFT_RECIPE_TYPES = Set.of(
            "ORE_WASHER", "GOLD_PAN", "NETHER_GOLD_PAN", "GEO_MINER", "OIL_PUMP",
            "MOB_DROP", "BARTER_DROP", "PICKAXE_OF_CONTAINMENT", "NUCLEAR_REACTOR",
            "NULL", "SUPREME_QUARRY", "SUPREME_MOB_COLLECTOR", "SUPREME_MOB_TECH_COLLECTOR",
            "SUPREME_VIRTUAL_GARDEN", "SUPREME_VIRTUAL_AQUARIUM", "SUPREME_TECH_GENERATOR",
            "MAGIC_FISHING_CATCH", "MAGIC_FISH_REFINERY", "MAGIC_AQUARIUM",
            "IE_VOID_HARVESTER", "IE_MOB_SIMULATION_CHAMBER", "IE_RESOURCE_SYNTHESIZER",
            "IE_QUARRY", "IE_COBBLE_PRESS", "IE_DECOMPRESSOR", "IE_DUST_EXTRACTOR",
            "IE_INGOT_FORMER", "IE_EXTREME_FREEZER", "IE_URANIUM_EXTRACTOR",
            "IE_STONEWORKS_FACTORY", "IE_VIRTUAL_FARM", "IE_TREE_GROWER",
            "IE_FLOWER_GROWER", "IE_STRAINER_BASE", "IE_SMITHING_TEMPLATE_RANDOMIZER",
            "SMG_MATERIAL_GENERATOR", "GCE_FROM_NET", "GCE_FROM_CHICKEN", "GCE_GENETIC_BREEDING",
            "FOXY_SACRIFICIAL_ALTAR", "FOXY_FISHING", "FOXY_QUEST",
            "FOXY_CUSTOM_MOB_DROP", "FOXY_ELECTRIC_GOLD_REFINERY",
            "FLUFFY_ELECTRIC_DUST_FABRICATOR", "FLUFFY_ELECTRIC_DUST_RECYCLER", "FLUFFY_SMART_FACTORY",
            "DYNATECH_OVENING", "DYNATECH_BLOCK_DROP", "DYNATECH_MATERIAL_HIVE",
            "DYNATECH_MINERALIZED_APIARY", "DYNATECH_ORECHID", "DYNATECH_PETAL_APOTHECARY",
            "DYNATECH_SEED_PLUCKER", "DYNATECH_GROWTH_CHAMBER", "DYNATECH_GROWTH_CHAMBER_OCEAN",
            "DYNATECH_GROWTH_CHAMBER_NETHER", "DYNATECH_GROWTH_CHAMBER_END",
            "DYNATECH_STARDUST_REACTOR", "DYNATECH_CULINARY_GENERATOR",
            "CLT_PLANT_BREEDING", "CLT_PLANT_HARVEST", "CLT_BUSH", "CLT_TREE",
            "CLT_TRADING_FARMER", "CLT_TRADING_FLETCHER", "CLT_TRADING_WANDERING",
            "CLT_MOB", "CLT_VANILLA_DROP", "CLT_BUCKETING",
            "BUMP_GETGOLD_SPADE",
            "ST_SMELTERY_CAST", "ST_SMELTERY_MELT", "ST_SMELTERY_ALLOY",
            "ST_TOOL_STATION", "ST_ARMOUR_STATION", "ST_MOD_STATION",
            "FN_SCRAP_RECYCLER", "FN_GEM_UPGRADER", "FN_GEM_DOWNGRADER",
            "FN_ELECTRIC_DOWNGRADER", "FN_ELECTRIC_COMPRESSOR", "FN_ELECTRIC_INGOT_CONDENSER",
            "FN_ELECTRIC_RECYCLER", "FN_ELECTRIC_TRANSFORMER", "FN_MATERIAL_GENERATOR",
            "WF_LITH_RELIC", "WF_MESO_RELIC", "WF_NEO_RELIC", "WF_AXI_RELIC",
            "WF_RELIC_REWARD", "WF_NOSAM_MINING", "WF_MOB_DROP",
            "WF_CRYOTIC_EXTRACTOR", "WF_THERMIA_EXTRACTOR", "WF_TELLURIUM_SYNTHESIZER",
            "WF_RECYCLER", "WF_ARTIFICIAL_MANGROVE", "WF_PUTRIFIER",
            "WF_SULFATE_PRODUCER", "WF_DUST_GENERATOR",
            "ET_HAMMER", "ET_GOLD_TRANSMUTER", "ET_ELECTRIC_COMPOSTER",
            "ET_COBBLESTONE_GENERATOR", "ET_VAPORIZER", "ET_CONCRETE_FACTORY",
            "ET_PULVERIZER"
    );

    /**
     * [planner-vanilla] Machines left out for Slimefun items that still turn fixed inputs into a fixed vanilla output.
     * Generators, quarries, growers and random drops stay out: their amounts cannot be planned.
     */
    private static final Set<String> VANILLA_MACHINE_TYPES = Set.of(
            "ET_PULVERIZER", "ET_ELECTRIC_COMPOSTER", "ET_CONCRETE_FACTORY", "ET_GOLD_TRANSMUTER",
            "DYNATECH_OVENING", "DYNATECH_SEED_PLUCKER", "IE_INGOT_FORMER", "IE_DECOMPRESSOR",
            "WF_PUTRIFIER", "WF_ARTIFICIAL_MANGROVE", "FN_ELECTRIC_COMPRESSOR", "MAGIC_FISH_REFINERY"
    );

    /** [alat-vanilla] Alat, senjata, dan armor vanilla dari crafting table; satu-satunya item vanilla yang dibuat AutoMake. */
    public static final String VANILLA_CRAFTING = "VANILLA_CRAFTING_TABLE";

    public static final Set<String> BASE_DUSTS = Set.of(
            "IRON_DUST", "GOLD_DUST", "COPPER_DUST", "TIN_DUST", "ZINC_DUST",
            "ALUMINUM_DUST", "MAGNESIUM_DUST", "LEAD_DUST", "SILVER_DUST", "SIFTED_ORE"
    );

    private static final Set<String> CRAFT_ELIGIBLE_SECTIONS = Set.of(
            "item_recipe", "ender_talisman", "multiblock_builtin", "electric_machine"
    );

    private record RecipeSignature(Map<String, Integer> inputs, int outputCount) {
    }

    private CraftPlanner() {
    }

    public record RawMaterial(
            String key,
            String displayName,
            int totalNeeded,
            int inInventory,
            int remaining,
            boolean automated
    ) {
    }

    public record CraftStep(
            int tier,
            String itemKey,
            String displayName,
            String recipeType,
            RecipeDef recipe,
            int totalDemand,
            int usedFromInventory,
            int toCraft,
            int batches,
            int produced,
            int surplus,
            boolean completed,
            Map<String, Integer> stepIngredients
    ) {
    }

    public record PlanResult(
            String targetKey,
            int targetQty,
            Map<String, Integer> targets,
            boolean inventorySubtracted,
            List<RawMaterial> rawMaterials,
            List<CraftStep> steps
    ) {
        public boolean isMultiTarget() {
            return targets != null && targets.size() > 1;
        }
    }

    public static RecipeDef selectPrimaryRecipe(RecipeIndex index, String key, boolean isRoot) {
        return selectPrimaryRecipe(index, key, isRoot, Set.of(), Map.of());
    }

    public static RecipeDef selectPrimaryRecipe(
            RecipeIndex index,
            String key,
            boolean isRoot,
            Set<String> automatedItems
    ) {
        return selectPrimaryRecipe(index, key, isRoot, automatedItems, Map.of());
    }

    public static RecipeDef selectPrimaryRecipe(
            RecipeIndex index,
            String key,
            boolean isRoot,
            Set<String> automatedItems,
            Map<String, String> preferredRecipes
    ) {
        return chooseRecipes(index, isRoot ? Set.of(key) : Set.of(), List.of(key), automatedItems, preferredRecipes).get(key);
    }

    public static boolean isVanilla(String key) {
        return key != null && key.startsWith("minecraft:");
    }

    private static boolean isSelectable(RecipeDef r, boolean vanilla) {
        if (vanilla && VANILLA_MACHINE_TYPES.contains(r.recipeType())) {
            return true;
        }
        return !NON_CRAFT_RECIPE_TYPES.contains(r.recipeType()) && CRAFT_ELIGIBLE_SECTIONS.contains(r.section());
    }

    private static boolean isEligibleLeafStop(String key, boolean isRoot, Set<String> automatedItems) {
        if (key == null || key.isEmpty()) {
            return true;
        }
        if (!isRoot && (key.startsWith("minecraft:") || key.startsWith("tag:") || BASE_DUSTS.contains(key))) {
            return true;
        }
        return !isRoot && automatedItems != null && automatedItems.contains(key);
    }

    private static boolean isDefaultCraftSection(String section) {
        return "item_recipe".equals(section) || "ender_talisman".equals(section);
    }

    private static RecipeSignature signatureOf(RecipeDef r, String targetKey) {
        if (r == null || r.output() == null || r.grid() == null) {
            return null;
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (SlotIngredient s : r.grid()) {
            if (s == null || s.id() == null || s.id().isEmpty()) {
                continue;
            }
            if (s.id().equals(targetKey)) {
                return null; // Reject self-loops
            }
            counts.merge(s.id(), Math.max(1, s.count()), CraftPlanner::saturatedAdd);
        }
        if (counts.isEmpty()) {
            return null;
        }
        return new RecipeSignature(counts, Math.max(1, r.output().count()));
    }

    /**
     * Returns deduplicated selectable crafting recipes for {@code key}, keeping default
     * {@code item_recipe}/{@code ender_talisman} recipes first followed by multiblock and electric alternatives.
     * Vanilla ingredients have options too, but stay raw materials until the user picks one.
     */
    public static List<RecipeDef> selectableRecipesFor(
            RecipeIndex index,
            String key,
            boolean isRoot,
            Set<String> automatedItems
    ) {
        boolean vanilla = isVanilla(key);
        if (index == null || isEligibleLeafStop(key, isRoot || vanilla, automatedItems)
                || vanilla && !isRoot && automatedItems != null && automatedItems.contains(key)) {
            return List.of();
        }
        List<RecipeDef> all = index.getRecipesFor(key);
        if (all.isEmpty()) {
            return List.of();
        }
        List<RecipeDef> primaryTier = new ArrayList<>();
        List<RecipeDef> builtinTier = new ArrayList<>();
        List<RecipeDef> electricTier = new ArrayList<>();
        for (RecipeDef r : all) {
            if (r == null || !isSelectable(r, vanilla)) {
                continue;
            }
            if (isDefaultCraftSection(r.section())) {
                primaryTier.add(r);
            } else if ("multiblock_builtin".equals(r.section())) {
                builtinTier.add(r);
            } else {
                electricTier.add(r);
            }
        }
        List<RecipeDef> ordered = new ArrayList<>(primaryTier.size() + builtinTier.size() + electricTier.size());
        ordered.addAll(primaryTier);
        ordered.addAll(builtinTier);
        ordered.addAll(electricTier);

        Set<RecipeSignature> seen = new HashSet<>();
        List<RecipeDef> unique = new ArrayList<>();
        for (RecipeDef r : ordered) {
            RecipeSignature sig = signatureOf(r, key);
            if (sig != null && seen.add(sig)) {
                unique.add(r);
            }
        }
        return Collections.unmodifiableList(unique);
    }

    /**
     * Returns the recipes the user may pick for {@code key}. Only a loop with the user's OTHER picks hides one:
     * a loop with a default recipe is fine, because chooseRecipes moves that ingredient to another recipe.
     */
    public static List<RecipeDef> alternativeRecipesFor(
            RecipeIndex index,
            String key,
            boolean isRoot,
            Set<String> automatedItems,
            Map<String, String> preferredRecipes
    ) {
        List<RecipeDef> candidates = selectableRecipesFor(index, key, isRoot, automatedItems);
        if (candidates.isEmpty() || candidates.size() == 1 && !isVanilla(key)) {
            return candidates;
        }
        Map<String, RecipeDef> chosen = new HashMap<>();
        applyPreferences(index, Set.of(), automatedItems, preferredRecipes, key, chosen);
        List<RecipeDef> valid = new ArrayList<>(candidates.size());
        for (RecipeDef cand : candidates) {
            if (!leadsTo(chosen, cand, key)) {
                valid.add(cand);
            }
        }
        return Collections.unmodifiableList(valid);
    }

    /**
     * [planner-recipe-choice] Picks one recipe per item for a whole plan, never forming a loop.
     * The user's picks go in first. An item whose default recipe would then loop back uses another recipe
     * (Lump I ground from Lump II makes Lump II come from Lump III); with none left it becomes a raw material.
     */
    private static Map<String, RecipeDef> chooseRecipes(
            RecipeIndex index,
            Set<String> rootKeys,
            Collection<String> startKeys,
            Set<String> automatedItems,
            Map<String, String> preferredRecipes
    ) {
        Map<String, RecipeDef> chosen = new HashMap<>();
        applyPreferences(index, rootKeys, automatedItems, preferredRecipes, null, chosen);
        boolean hasPicks = !chosen.isEmpty();

        Set<String> seen = new HashSet<>(startKeys);
        ArrayDeque<String> queue = new ArrayDeque<>(startKeys);
        while (!queue.isEmpty()) {
            String key = queue.poll();
            boolean isRoot = rootKeys.contains(key);
            RecipeDef pick = chosen.get(key);
            if (index == null || pick == null && isEligibleLeafStop(key, isRoot, automatedItems)) {
                continue;
            }
            if (pick == null) {
                boolean hasDefault = false;
                for (RecipeDef r : index.getRecipesFor(key)) {
                    if (isDefaultCraftSection(r.section()) && !NON_CRAFT_RECIPE_TYPES.contains(r.recipeType())) {
                        hasDefault = true;
                        if (!leadsTo(chosen, r, key)) {
                            pick = r;
                            break;
                        }
                    }
                }
                if (pick == null && hasDefault && hasPicks) {
                    for (RecipeDef r : selectableRecipesFor(index, key, isRoot, automatedItems)) {
                        if (!leadsTo(chosen, r, key)) {
                            pick = r;
                            break;
                        }
                    }
                }
                if (pick == null) {
                    continue;
                }
                chosen.put(key, pick);
            }
            for (SlotIngredient slot : pick.grid()) {
                if (slot != null && slot.id() != null && !slot.id().isEmpty() && seen.add(slot.id())) {
                    queue.add(slot.id());
                }
            }
        }
        return chosen;
    }

    /** Adds the user's recipe picks (except the one for {@code skipKey}), dropping picks that loop with earlier ones. */
    private static void applyPreferences(
            RecipeIndex index,
            Set<String> rootKeys,
            Set<String> automatedItems,
            Map<String, String> preferredRecipes,
            String skipKey,
            Map<String, RecipeDef> chosen
    ) {
        if (preferredRecipes == null) {
            return;
        }
        for (String key : new TreeSet<>(preferredRecipes.keySet())) {
            if (key.equals(skipKey)) {
                continue;
            }
            for (RecipeDef cand : selectableRecipesFor(index, key, rootKeys.contains(key), automatedItems)) {
                if (cand.id().equals(preferredRecipes.get(key))) {
                    if (!leadsTo(chosen, cand, key)) {
                        chosen.put(key, cand);
                    }
                    break;
                }
            }
        }
    }

    /** True when following the chosen recipes from the ingredients of {@code recipe} arrives at {@code key}. */
    private static boolean leadsTo(Map<String, RecipeDef> chosen, RecipeDef recipe, String key) {
        Set<String> seen = new HashSet<>();
        ArrayDeque<RecipeDef> todo = new ArrayDeque<>();
        todo.add(recipe);
        while (!todo.isEmpty()) {
            for (SlotIngredient slot : todo.poll().grid()) {
                if (slot == null || slot.id() == null || !seen.add(slot.id())) {
                    continue;
                }
                if (slot.id().equals(key)) {
                    return true;
                }
                RecipeDef next = chosen.get(slot.id());
                if (next != null) {
                    todo.add(next);
                }
            }
        }
        return false;
    }

    public static PlanResult plan(
            RecipeIndex index,
            String targetKey,
            int targetQty,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys
    ) {
        return plan(index, targetKey, targetQty, inventoryCounts, completedStepKeys, Set.of(), Map.of());
    }

    public static PlanResult plan(
            RecipeIndex index,
            String targetKey,
            int targetQty,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys,
            Set<String> automatedItems
    ) {
        return plan(index, targetKey, targetQty, inventoryCounts, completedStepKeys, automatedItems, Map.of());
    }

    public static PlanResult plan(
            RecipeIndex index,
            String targetKey,
            int targetQty,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys,
            Set<String> automatedItems,
            Map<String, String> preferredRecipes
    ) {
        if (targetKey == null || targetKey.isBlank()) {
            return planMulti(index, Map.of(), inventoryCounts, completedStepKeys, automatedItems, true, preferredRecipes);
        }
        Map<String, Integer> single = new LinkedHashMap<>(1);
        single.put(targetKey, Math.max(1, targetQty));
        return planMulti(index, single, inventoryCounts, completedStepKeys, automatedItems, true, preferredRecipes);
    }

    public static PlanResult planMulti(
            RecipeIndex index,
            Map<String, Integer> rawTargets,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys,
            Set<String> automatedItems
    ) {
        return planMulti(index, rawTargets, inventoryCounts, completedStepKeys, automatedItems, true, Map.of());
    }

    public static PlanResult planMulti(
            RecipeIndex index,
            Map<String, Integer> rawTargets,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys,
            Set<String> automatedItems,
            boolean autoCheckSteps
    ) {
        return planMulti(index, rawTargets, inventoryCounts, completedStepKeys, automatedItems, autoCheckSteps, Map.of());
    }

    public static PlanResult planMulti(
            RecipeIndex index,
            Map<String, Integer> rawTargets,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys,
            Set<String> automatedItems,
            boolean autoCheckSteps,
            Map<String, String> preferredRecipes
    ) {
        boolean useInv = inventoryCounts != null;
        Map<String, Integer> targets = new LinkedHashMap<>();
        if (rawTargets != null) {
            for (Map.Entry<String, Integer> e : rawTargets.entrySet()) {
                String k = e.getKey();
                if (k == null || k.isBlank() || e.getValue() == null) {
                    continue;
                }
                int q = Math.max(1, e.getValue());
                targets.merge(k, q, CraftPlanner::saturatedAdd);
            }
        }
        if (targets.isEmpty()) {
            return new PlanResult("", 0, Map.of(), useInv, List.of(), List.of());
        }

        Map<String, Integer> frozenTargets = Collections.unmodifiableMap(targets);
        Set<String> targetKeys = frozenTargets.keySet();
        String primaryKey = targetKeys.iterator().next();
        int primaryQty = frozenTargets.get(primaryKey);

        Set<String> completed = completedStepKeys != null ? completedStepKeys : Set.of();
        Set<String> auto = automatedItems != null ? automatedItems : Set.of();
        Map<String, String> pref = preferredRecipes != null ? preferredRecipes : Map.of();

        // [planner-target] A target quantity is the total the user wants to own, so finished targets count as stock too.
        // Ignoring them made a finished target (e.g. NTW_CONTROLLER) demand its whole recipe tree again.
        Map<String, Integer> availInv = new HashMap<>();
        if (useInv) {
            for (Map.Entry<String, Integer> e : inventoryCounts.entrySet()) {
                if (e.getValue() != null && e.getValue() > 0) {
                    availInv.put(e.getKey(), e.getValue());
                }
            }
        }

        Map<String, RecipeDef> chosen = chooseRecipes(index, targetKeys, targetKeys, auto, pref);

        // Collect reachable dependency nodes and compute topological depth across all targets
        Set<String> reachable = new LinkedHashSet<>();
        for (String tk : targetKeys) {
            collectReachable(tk, chosen, reachable);
        }

        Map<String, Integer> depthMap = new HashMap<>();
        for (String k : reachable) {
            computeDepth(k, chosen, depthMap);
        }

        List<String> topoDesc = new ArrayList<>(reachable);
        topoDesc.sort((a, b) -> {
            int da = depthMap.getOrDefault(a, 0);
            int db = depthMap.getOrDefault(b, 0);
            if (da != db) {
                return Integer.compare(db, da);
            }
            return a.compareTo(b);
        });

        Map<String, Integer> demand = new HashMap<>(frozenTargets);

        Map<String, Integer> rawTotal = new LinkedHashMap<>();
        Map<String, Integer> rawUsedInv = new LinkedHashMap<>();
        List<CraftStep> stepsTopDown = new ArrayList<>();

        for (String k : topoDesc) {
            int qty = demand.getOrDefault(k, 0);
            if (qty <= 0) {
                continue;
            }
            RecipeDef rec = chosen.get(k);
            if (rec == null) {
                rawTotal.merge(k, qty, CraftPlanner::saturatedAdd);
                if (useInv) {
                    int have = availInv.getOrDefault(k, 0);
                    int used = Math.min(qty, have);
                    if (used > 0) {
                        availInv.put(k, have - used);
                        rawUsedInv.merge(k, used, Integer::sum);
                    }
                }
                continue;
            }

            boolean isDone = completed.contains(k);
            int usedInv = 0;
            if (!isDone && useInv && autoCheckSteps) {
                int have = availInv.getOrDefault(k, 0);
                usedInv = Math.min(qty, have);
                if (usedInv > 0) {
                    availInv.put(k, have - usedInv);
                }
            }
            int toCraft = isDone ? 0 : Math.max(0, qty - usedInv);
            int outPerBatch = Math.max(1, rec.output().count());
            int batches = toCraft > 0 ? (int) (((long) toCraft + outPerBatch - 1) / outPerBatch) : 0;
            int produced = saturatedMul(batches, outPerBatch);
            int surplus = Math.max(0, produced - toCraft);

            Map<String, Integer> stepIngs = new LinkedHashMap<>();
            if (batches > 0) {
                for (SlotIngredient slot : rec.grid()) {
                    if (slot == null) {
                        continue;
                    }
                    int add = saturatedMul(slot.count(), batches);
                    demand.merge(slot.id(), add, CraftPlanner::saturatedAdd);
                    stepIngs.merge(slot.id(), add, CraftPlanner::saturatedAdd);
                }
            }

            stepsTopDown.add(new CraftStep(
                    depthMap.getOrDefault(k, 1),
                    k,
                    index.getDisplayName(k),
                    rec.recipeType(),
                    rec,
                    qty,
                    usedInv,
                    toCraft,
                    batches,
                    produced,
                    surplus,
                    isDone,
                    Collections.unmodifiableMap(stepIngs)
            ));
        }

        // Reverse steps to Bottom-Up crafting order (lowest tier first, targets last)
        List<CraftStep> bottomUp = new ArrayList<>(stepsTopDown);
        Collections.reverse(bottomUp);

        List<RawMaterial> rawList = new ArrayList<>();
        for (Map.Entry<String, Integer> e : rawTotal.entrySet()) {
            String k = e.getKey();
            int needed = e.getValue();
            int inv = rawUsedInv.getOrDefault(k, 0);
            int rem = Math.max(0, needed - inv);
            rawList.add(new RawMaterial(k, index.getDisplayName(k), needed, inv, rem, auto.contains(k)));
        }
        rawList.sort((a, b) -> {
            if (a.remaining() != b.remaining()) {
                return Integer.compare(b.remaining(), a.remaining());
            }
            return Integer.compare(b.totalNeeded(), a.totalNeeded());
        });

        return new PlanResult(primaryKey, primaryQty, frozenTargets, useInv,
                Collections.unmodifiableList(rawList), Collections.unmodifiableList(bottomUp));
    }

    private static void collectReachable(String key, Map<String, RecipeDef> chosen, Set<String> out) {
        RecipeDef r = out.add(key) ? chosen.get(key) : null;
        if (r == null) {
            return;
        }
        for (SlotIngredient s : r.grid()) {
            if (s != null) {
                collectReachable(s.id(), chosen, out);
            }
        }
    }

    private static int computeDepth(String key, Map<String, RecipeDef> chosen, Map<String, Integer> memo) {
        Integer known = memo.get(key);
        if (known != null) {
            return known;
        }
        RecipeDef r = chosen.get(key);
        int depth = 0;
        if (r != null) {
            for (SlotIngredient s : r.grid()) {
                if (s != null) {
                    depth = Math.max(depth, computeDepth(s.id(), chosen, memo));
                }
            }
            depth++;
        }
        memo.put(key, depth);
        return depth;
    }

    private static int saturatedAdd(int a, int b) {
        return (int) Math.min(Integer.MAX_VALUE, (long) a + b);
    }

    private static int saturatedMul(int a, int b) {
        return (int) Math.min(Integer.MAX_VALUE, (long) a * b);
    }

    public static String formatStackSuffix(int count) {
        if (count < 64) {
            return "";
        }
        int stacks = count / 64;
        int rem = count % 64;
        return rem == 0
                ? stacks + "st"
                : stacks + "st+" + rem;
    }

    public static String formatStacks(int count) {
        String suffix = formatStackSuffix(count);
        return suffix.isEmpty()
                ? Integer.toString(count)
                : count + " (" + suffix + ")";
    }

    public static String formatStepBadge(CraftStep step, boolean isDone, boolean includeStacks) {
        if (isDone) {
            return "DONE";
        }
        if (step.usedFromInventory() > 0) {
            String base = step.toCraft() + "/" + step.totalDemand();
            String suffix = includeStacks ? formatStackSuffix(step.toCraft()) : "";
            return suffix.isEmpty() ? base : base + " (" + suffix + ")";
        }
        String base = "x" + step.produced();
        String suffix = includeStacks ? formatStackSuffix(step.produced()) : "";
        return suffix.isEmpty() ? base : base + " (" + suffix + ")";
    }
}
