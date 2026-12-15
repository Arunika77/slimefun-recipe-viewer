package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    public static final Set<String> BASE_DUSTS = Set.of(
            "IRON_DUST", "GOLD_DUST", "COPPER_DUST", "TIN_DUST", "ZINC_DUST",
            "ALUMINUM_DUST", "MAGNESIUM_DUST", "LEAD_DUST", "SILVER_DUST", "SIFTED_ORE"
    );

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
        return selectPrimaryRecipe(index, key, isRoot, Set.of());
    }

    public static RecipeDef selectPrimaryRecipe(
            RecipeIndex index,
            String key,
            boolean isRoot,
            Set<String> automatedItems
    ) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        if (!isRoot && (key.startsWith("minecraft:") || key.startsWith("tag:") || BASE_DUSTS.contains(key))) {
            return null;
        }
        if (!isRoot && automatedItems != null && automatedItems.contains(key)) {
            return null;
        }
        for (RecipeDef r : index.getRecipesFor(key)) {
            if (("item_recipe".equals(r.section()) || "ender_talisman".equals(r.section()))
                    && !NON_CRAFT_RECIPE_TYPES.contains(r.recipeType())) {
                return r;
            }
        }
        return null;
    }

    public static PlanResult plan(
            RecipeIndex index,
            String targetKey,
            int targetQty,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys
    ) {
        return plan(index, targetKey, targetQty, inventoryCounts, completedStepKeys, Set.of());
    }

    public static PlanResult plan(
            RecipeIndex index,
            String targetKey,
            int targetQty,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys,
            Set<String> automatedItems
    ) {
        if (targetKey == null || targetKey.isBlank()) {
            return planMulti(index, Map.of(), inventoryCounts, completedStepKeys, automatedItems);
        }
        Map<String, Integer> single = new LinkedHashMap<>(1);
        single.put(targetKey, Math.max(1, targetQty));
        return planMulti(index, single, inventoryCounts, completedStepKeys, automatedItems);
    }

    public static PlanResult planMulti(
            RecipeIndex index,
            Map<String, Integer> rawTargets,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys,
            Set<String> automatedItems
    ) {
        return planMulti(index, rawTargets, inventoryCounts, completedStepKeys, automatedItems, true);
    }

    public static PlanResult planMulti(
            RecipeIndex index,
            Map<String, Integer> rawTargets,
            Map<String, Integer> inventoryCounts,
            Set<String> completedStepKeys,
            Set<String> automatedItems,
            boolean autoCheckSteps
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

        // Available mutable inventory pool (do NOT subtract target keys themselves since user wants to craft those MORE)
        Map<String, Integer> availInv = new HashMap<>();
        if (useInv) {
            for (Map.Entry<String, Integer> e : inventoryCounts.entrySet()) {
                if (!targetKeys.contains(e.getKey()) && e.getValue() != null && e.getValue() > 0) {
                    availInv.put(e.getKey(), e.getValue());
                }
            }
        }

        // Collect reachable dependency nodes and compute topological depth across all targets
        Set<String> reachable = new LinkedHashSet<>();
        for (String tk : targetKeys) {
            collectReachable(index, tk, targetKeys, auto, reachable);
        }

        Map<String, Integer> depthMap = new HashMap<>();
        for (String k : reachable) {
            computeDepth(index, k, targetKeys, auto, depthMap, new HashSet<>());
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
            boolean isRoot = targetKeys.contains(k);
            RecipeDef rec = selectPrimaryRecipe(index, k, isRoot, auto);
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
            if (!isDone && useInv && autoCheckSteps && !isRoot) {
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

    private static void collectReachable(
            RecipeIndex index,
            String key,
            Set<String> rootKeys,
            Set<String> auto,
            Set<String> out
    ) {
        if (out.contains(key)) {
            return;
        }
        out.add(key);
        RecipeDef r = selectPrimaryRecipe(index, key, rootKeys.contains(key), auto);
        if (r == null) {
            return;
        }
        for (SlotIngredient s : r.grid()) {
            if (s != null) {
                collectReachable(index, s.id(), rootKeys, auto, out);
            }
        }
    }

    private static int computeDepth(
            RecipeIndex index,
            String key,
            Set<String> rootKeys,
            Set<String> auto,
            Map<String, Integer> memo,
            Set<String> visiting
    ) {
        if (memo.containsKey(key)) {
            return memo.get(key);
        }
        if (visiting.contains(key)) {
            return 0;
        }
        RecipeDef r = selectPrimaryRecipe(index, key, rootKeys.contains(key), auto);
        if (r == null) {
            memo.put(key, 0);
            return 0;
        }
        visiting.add(key);
        int maxChild = 0;
        for (SlotIngredient s : r.grid()) {
            if (s != null) {
                maxChild = Math.max(maxChild, computeDepth(index, s.id(), rootKeys, auto, memo, visiting));
            }
        }
        visiting.remove(key);
        int d = maxChild + 1;
        memo.put(key, d);
        return d;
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
