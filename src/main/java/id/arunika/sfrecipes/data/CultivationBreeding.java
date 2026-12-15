package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.SlimefunData.LoreLine;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java breeding tree, probability calculator, and FloraLevelProfile math engine
 * for Sefiraat/MyBezo Cultivation (Crop Sticks, Propagation, Genetic Recombinator, Garden Cloche).
 */
public final class CultivationBreeding {
    public static final int MIN_STAT = 1;
    public static final int MAX_STAT = 10;
    public static final double PROPAGATION_CHILD_CHANCE = 0.25;
    public static final double PROPAGATION_MAX_SECONDS = 180.0;
    public static final double PROPAGATION_MIN_SECONDS = 30.0;
    public static final double DEFAULT_BREED_CHANCE = 0.05;
    public static final double DEFAULT_SPREAD_CHANCE = 0.10;

    public record FloraStats(int level, int speed, int strength) {
        public FloraStats {
            level = clampStat(level);
            speed = clampStat(speed);
            strength = clampStat(strength);
        }

        public String compact() {
            return level + "/" + speed + "/" + strength;
        }
    }

    public record HarvestDrop(
            String itemKey,
            String displayName,
            int defaultCount,
            double dropChance
    ) {
    }

    public record PlantEntry(
            String itemKey,
            String displayName,
            String shortName,
            int tier,
            boolean primal,
            double growthRate,
            String obtainSummary,
            String harvestSummary,
            List<HarvestDrop> drops
    ) {
    }

    public record BreedingRule(
            String childKey,
            String parent1Key,
            String parent2Key,
            double breedChance,
            double spreadChance
    ) {
        public boolean matches(String a, String b) {
            return (parent1Key.equals(a) && parent2Key.equals(b))
                    || (parent1Key.equals(b) && parent2Key.equals(a));
        }

        public String otherParent(String known) {
            return parent1Key.equals(known) ? parent2Key : parent1Key;
        }
    }

    public record OffspringOutcome(
            PlantEntry plant,
            boolean isChild,
            boolean mutatesStats,
            double cropSticksChance,
            double propagationChance
    ) {
    }

    public record CrossResult(
            PlantEntry parent1,
            PlantEntry parent2,
            boolean compatible,
            boolean identicalParents,
            FloraStats averagedStats,
            FloraStats maxMutatedStats,
            double cropSticksMutateChance,
            double cropSticksNoSpawnChance,
            double propagationSeconds,
            List<OffspringOutcome> outcomes
    ) {
    }

    public record ChainStep(
            int stepTier,
            BreedingRule rule,
            PlantEntry parent1,
            PlantEntry parent2,
            PlantEntry child
    ) {
    }

    public record BreedingChain(
            PlantEntry target,
            List<PlantEntry> requiredStarters,
            List<ChainStep> steps
    ) {
    }

    private final List<PlantEntry> allOrdered;
    private final Map<String, PlantEntry> byKey;
    private final List<List<PlantEntry>> byTier;
    private final int maxTier;
    private final Map<String, List<BreedingRule>> rulesByChild;
    private final Map<String, List<BreedingRule>> rulesByParent;
    private final List<BreedingRule> allRules;

    private CultivationBreeding(
            List<PlantEntry> entries,
            List<BreedingRule> rules,
            int maxTier
    ) {
        List<PlantEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparingInt(PlantEntry::tier).thenComparing(PlantEntry::shortName));
        this.allOrdered = Collections.unmodifiableList(sorted);

        Map<String, PlantEntry> map = new HashMap<>();
        List<List<PlantEntry>> buckets = new ArrayList<>(maxTier + 1);
        for (int t = 0; t <= maxTier; t++) {
            buckets.add(new ArrayList<>());
        }
        for (PlantEntry pe : sorted) {
            map.put(pe.itemKey(), pe);
            if (pe.tier() >= 0 && pe.tier() <= maxTier) {
                buckets.get(pe.tier()).add(pe);
            }
        }
        this.byKey = Collections.unmodifiableMap(map);
        List<List<PlantEntry>> frozen = new ArrayList<>(maxTier + 1);
        for (List<PlantEntry> b : buckets) {
            frozen.add(Collections.unmodifiableList(b));
        }
        this.byTier = Collections.unmodifiableList(frozen);
        this.maxTier = maxTier;

        Map<String, List<BreedingRule>> childMap = new HashMap<>();
        Map<String, List<BreedingRule>> parentMap = new HashMap<>();
        for (BreedingRule r : rules) {
            childMap.computeIfAbsent(r.childKey(), k -> new ArrayList<>()).add(r);
            parentMap.computeIfAbsent(r.parent1Key(), k -> new ArrayList<>()).add(r);
            if (!r.parent2Key().equals(r.parent1Key())) {
                parentMap.computeIfAbsent(r.parent2Key(), k -> new ArrayList<>()).add(r);
            }
        }
        childMap.replaceAll((k, v) -> Collections.unmodifiableList(v));
        parentMap.replaceAll((k, v) -> Collections.unmodifiableList(v));
        this.rulesByChild = Collections.unmodifiableMap(childMap);
        this.rulesByParent = Collections.unmodifiableMap(parentMap);
        this.allRules = Collections.unmodifiableList(new ArrayList<>(rules));
    }

    public static CultivationBreeding fromIndex(RecipeIndex index) {
        if (index == null || index.database() == null) {
            return new CultivationBreeding(List.of(), List.of(), 0);
        }

        Map<String, SlimefunItemDef> plantItems = new LinkedHashMap<>();
        for (SlimefunItemDef item : index.database().items().values()) {
            if ("clt_plants".equals(item.group())) {
                plantItems.put(item.key(), item);
            }
        }
        if (plantItems.isEmpty()) {
            return new CultivationBreeding(List.of(), List.of(), 0);
        }

        List<BreedingRule> rules = new ArrayList<>();
        Set<String> seenRuleKeys = new HashSet<>();
        for (RecipeDef r : index.database().recipes()) {
            if (!"CLT_PLANT_BREEDING".equals(r.recipeType()) || r.grid().size() < 6 || r.output() == null) {
                continue;
            }
            var p1Slot = r.grid().get(3);
            var p2Slot = r.grid().get(5);
            if (p1Slot == null || p2Slot == null) {
                continue;
            }
            String child = r.output().id();
            String p1 = p1Slot.id();
            String p2 = p2Slot.id();
            String lo = p1.compareTo(p2) <= 0 ? p1 : p2;
            String hi = p1.compareTo(p2) <= 0 ? p2 : p1;
            String uniq = child + "|" + lo + "|" + hi;
            if (seenRuleKeys.add(uniq)) {
                rules.add(new BreedingRule(child, p1, p2, DEFAULT_BREED_CHANCE, DEFAULT_SPREAD_CHANCE));
            }
        }

        // Compute BFS tier depths from starter plants (plants with 0 incoming breeding rules)
        Set<String> hasParents = new HashSet<>();
        for (BreedingRule rule : rules) {
            hasParents.add(rule.childKey());
        }
        Map<String, Integer> tierMap = new HashMap<>();
        for (String pk : plantItems.keySet()) {
            if (!hasParents.contains(pk)) {
                tierMap.put(pk, 0);
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (BreedingRule rule : rules) {
                Integer t1 = tierMap.get(rule.parent1Key());
                Integer t2 = tierMap.get(rule.parent2Key());
                if (t1 != null && t2 != null) {
                    int nextT = Math.max(t1, t2) + 1;
                    Integer curT = tierMap.get(rule.childKey());
                    if (curT == null || nextT < curT) {
                        tierMap.put(rule.childKey(), nextT);
                        changed = true;
                    }
                }
            }
        }

        int maxTier = 0;
        for (int t : tierMap.values()) {
            if (t > maxTier) {
                maxTier = t;
            }
        }

        // Gather harvest drops per plant from CLT_PLANT_HARVEST recipes
        Map<String, List<HarvestDrop>> harvestsByPlant = new HashMap<>();
        for (RecipeDef r : index.database().recipes()) {
            if (!"CLT_PLANT_HARVEST".equals(r.recipeType()) || r.grid().size() <= 4 || r.output() == null) {
                continue;
            }
            var plantSlot = r.grid().get(4);
            if (plantSlot == null) {
                continue;
            }
            double chance = parseLeadingPercent(r.metaNote());
            harvestsByPlant.computeIfAbsent(plantSlot.id(), k -> new ArrayList<>())
                    .add(new HarvestDrop(
                            r.output().id(),
                            r.output().name(),
                            Math.max(1, r.output().count()),
                            chance
                    ));
        }

        List<PlantEntry> entries = new ArrayList<>(plantItems.size());
        for (SlimefunItemDef item : plantItems.values()) {
            String key = item.key();
            String disp = item.name() != null ? item.name() : key;
            boolean primal = disp.startsWith("Primal Plant:");
            String shortName = simplifyPlantName(disp, key);
            int tier = tierMap.getOrDefault(key, 0);

            double growthRate = 0.01;
            String obtain = "";
            String harvest = "";
            for (LoreLine ll : item.lore()) {
                String txt = ll.text() != null ? ll.text().trim() : "";
                if (txt.startsWith("Growth Rate:")) {
                    growthRate = parsePercentDecimal(txt.substring("Growth Rate:".length()).trim(), growthRate);
                } else if (txt.startsWith("Obtain:")) {
                    obtain = txt.substring("Obtain:".length()).trim();
                } else if (txt.startsWith("Harvests:")) {
                    harvest = txt.substring("Harvests:".length()).trim();
                }
            }
            if (harvest.isEmpty() && primal) {
                harvest = "None (Primal breeding plant)";
            } else if (harvest.isEmpty()) {
                harvest = "None (Breeding intermediate)";
            }

            List<HarvestDrop> drops = harvestsByPlant.getOrDefault(key, List.of());
            entries.add(new PlantEntry(
                    key,
                    disp,
                    shortName,
                    tier,
                    primal,
                    growthRate,
                    obtain,
                    harvest,
                    Collections.unmodifiableList(drops)
            ));
        }

        return new CultivationBreeding(entries, rules, maxTier);
    }

    private static String simplifyPlantName(String displayName, String fallbackKey) {
        if (displayName == null || displayName.isBlank()) {
            return fallbackKey;
        }
        String s = displayName;
        if (s.startsWith("Cultivation Plant: ")) {
            s = s.substring("Cultivation Plant: ".length());
        } else if (s.startsWith("Primal Plant: ")) {
            s = s.substring("Primal Plant: ".length());
        }
        return s.trim();
    }

    private static double parseLeadingPercent(String note) {
        if (note == null || note.isBlank()) {
            return 1.0;
        }
        int pctIdx = note.indexOf('%');
        if (pctIdx <= 0) {
            return 1.0;
        }
        return parsePercentDecimal(note.substring(0, pctIdx + 1).trim(), 1.0);
    }

    private static double parsePercentDecimal(String s, double fallback) {
        if (s == null) {
            return fallback;
        }
        String cleaned = s.replace("%", "").trim();
        try {
            return Double.parseDouble(cleaned) / 100.0;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static int clampStat(int value) {
        return Math.max(MIN_STAT, Math.min(MAX_STAT, value));
    }

    public static int cycleStat(int current, int delta) {
        int next = current + delta;
        if (next > MAX_STAT) {
            return MIN_STAT;
        }
        if (next < MIN_STAT) {
            return MAX_STAT;
        }
        return next;
    }

    /**
     * Exact match to {@code FloraLevelProfile#testMutation} base averages before mutation rolls.
     */
    public static FloraStats averageStats(FloraStats p1, FloraStats p2) {
        int l = (int) Math.ceil((p1.level() + p2.level()) / 2.0);
        int sp = (int) Math.ceil((p1.speed() + p2.speed()) / 2.0);
        int st = (int) Math.ceil((p1.strength() + p2.strength()) / 2.0);
        return new FloraStats(l, sp, st);
    }

    /**
     * Exact match to {@code FloraLevelProfile#testMutation}: {@code 0.1 + avgStrength / 10.0}.
     */
    public static double mutationChancePerStat(int avgStrength) {
        int st = clampStat(avgStrength);
        return Math.min(1.0, 0.1 + (st / 10.0));
    }

    /**
     * Exact match to {@code PlantBreeder#getBaseSeconds}: linearly 180s at Str 1 down to 30s at Str 10.
     */
    public static double propagationSeconds(int avgStrength) {
        int st = clampStat(avgStrength);
        double step = (PROPAGATION_MAX_SECONDS - PROPAGATION_MIN_SECONDS) / (MAX_STAT - 1);
        return PROPAGATION_MAX_SECONDS - (st - 1) * step;
    }

    /**
     * Exact match to {@code HarvestablePlant#getDropAmount}: {@code default + default * (level / 5)}.
     */
    public static int dropAmount(int level, int defaultAmount) {
        int lv = clampStat(level);
        return defaultAmount + (defaultAmount * (lv / 5));
    }

    /**
     * Exact match to {@code GardenCloche}: {@code min(1.0, defaultGrowthRate * level)} per tick at 1x speed.
     */
    public static double clocheChancePerTick(double defaultGrowthRate, int level) {
        return Math.min(1.0, defaultGrowthRate * clampStat(level));
    }

    public List<PlantEntry> allPlants() {
        return allOrdered;
    }

    public int maxTier() {
        return maxTier;
    }

    public List<PlantEntry> plantsByTier(int tier) {
        if (tier < 0 || tier > maxTier) {
            return allOrdered;
        }
        return byTier.get(tier);
    }

    public PlantEntry byKey(String itemKey) {
        return itemKey != null ? byKey.get(itemKey) : null;
    }

    public List<BreedingRule> rulesForChild(String childKey) {
        return rulesByChild.getOrDefault(childKey, List.of());
    }

    public List<BreedingRule> rulesUsingParent(String parentKey) {
        return rulesByParent.getOrDefault(parentKey, List.of());
    }

    public List<BreedingRule> matchingRules(String p1Key, String p2Key) {
        if (p1Key == null || p2Key == null) {
            return List.of();
        }
        List<BreedingRule> out = new ArrayList<>();
        for (BreedingRule r : allRules) {
            if (r.matches(p1Key, p2Key)) {
                out.add(r);
            }
        }
        return out;
    }

    /**
     * Simulates both in-world Crop Sticks crossbreeding (exact permutation average over shuffled pairs)
     * and PlantBreeder (Propagation) machine breeding for the given two plants and stats.
     */
    public CrossResult simulateCross(String p1Key, String p2Key, FloraStats p1Stats, FloraStats p2Stats) {
        PlantEntry p1 = byKey(p1Key);
        PlantEntry p2 = byKey(p2Key);
        FloraStats s1 = p1Stats != null ? p1Stats : new FloraStats(1, 1, 1);
        FloraStats s2 = p2Stats != null ? p2Stats : new FloraStats(1, 1, 1);
        FloraStats avg = averageStats(s1, s2);
        FloraStats maxMut = new FloraStats(
                Math.min(MAX_STAT, avg.level() + 1),
                Math.min(MAX_STAT, avg.speed() + 1),
                Math.min(MAX_STAT, avg.strength() + 1)
        );
        double mutChance = mutationChancePerStat(avg.strength());
        double propSec = propagationSeconds(avg.strength());

        if (p1 == null || p2 == null) {
            return new CrossResult(p1, p2, false, false, avg, maxMut, mutChance, 1.0, propSec, List.of());
        }

        boolean identical = p1.itemKey().equals(p2.itemKey());
        List<BreedingRule> matches = matchingRules(p1Key, p2Key);

        if (matches.isEmpty()) {
            if (!identical) {
                return new CrossResult(p1, p2, false, false, avg, maxMut, mutChance, 1.0, propSec, List.of());
            }
            // Identical plants without a breeding pair always spread-mutate on Crop Sticks and self-copy 100% in Propagation
            List<OffspringOutcome> solo = List.of(
                    new OffspringOutcome(p1, false, true, 1.0, 1.0)
            );
            return new CrossResult(p1, p2, true, true, avg, maxMut, mutChance, 0.0, propSec, solo);
        }

        int k = matches.size();
        double[] childCrop = new double[k];
        double[] spreadFromPairRef = {0.0};
        double[] failAllRef = {0.0};

        if (k <= 6) {
            int[] perm = new int[k];
            for (int i = 0; i < k; i++) {
                perm[i] = i;
            }
            int[] permCount = {0};
            accumulateCropPermutations(matches, perm, 0, childCrop, spreadFromPairRef, failAllRef, permCount);
            double invN = 1.0 / permCount[0];
            for (int i = 0; i < k; i++) {
                childCrop[i] *= invN;
            }
            spreadFromPairRef[0] *= invN;
            failAllRef[0] *= invN;
        } else {
            double pContinue = 1.0;
            for (int i = 0; i < k; i++) {
                BreedingRule r = matches.get(i);
                childCrop[i] = pContinue * r.breedChance() / k;
                spreadFromPairRef[0] += pContinue * Math.max(0.0, r.spreadChance() - r.breedChance()) / k;
                pContinue *= Math.max(0.0, 1.0 - r.spreadChance());
            }
            failAllRef[0] = pContinue;
        }

        Map<String, Double> childCropMap = new LinkedHashMap<>();
        Map<String, Double> childPropMap = new LinkedHashMap<>();
        double perChildProp = PROPAGATION_CHILD_CHANCE / k;
        for (int i = 0; i < k; i++) {
            String ck = matches.get(i).childKey();
            childCropMap.merge(ck, childCrop[i], Double::sum);
            childPropMap.merge(ck, perChildProp, Double::sum);
        }

        List<OffspringOutcome> outcomes = new ArrayList<>();
        List<String> sortedChildKeys = new ArrayList<>(childCropMap.keySet());
        sortedChildKeys.sort(Comparator.comparing(ck -> {
            PlantEntry ce = byKey(ck);
            return ce != null ? ce.shortName() : ck;
        }));
        for (String ck : sortedChildKeys) {
            PlantEntry ce = byKey(ck);
            if (ce != null) {
                outcomes.add(new OffspringOutcome(
                        ce,
                        true,
                        false,
                        childCropMap.get(ck),
                        childPropMap.getOrDefault(ck, 0.0)
                ));
            }
        }

        double noSpawn;
        if (identical) {
            // Identical plants spread even when pair roll fails
            double selfCrop = spreadFromPairRef[0] + failAllRef[0];
            double selfProp = 1.0 - PROPAGATION_CHILD_CHANCE;
            noSpawn = 0.0;
            outcomes.add(new OffspringOutcome(p1, false, true, selfCrop, selfProp));
        } else {
            // In Crop Sticks, mother block spreads (mutated) on spread; in Propagation, random 50/50 of P1 or P2
            double halfOther = (1.0 - PROPAGATION_CHILD_CHANCE) * 0.5;
            noSpawn = failAllRef[0];
            outcomes.add(new OffspringOutcome(p1, false, true, spreadFromPairRef[0], halfOther));
            outcomes.add(new OffspringOutcome(p2, false, false, 0.0, halfOther));
        }

        return new CrossResult(
                p1,
                p2,
                true,
                identical,
                avg,
                maxMut,
                mutChance,
                noSpawn,
                propSec,
                Collections.unmodifiableList(outcomes)
        );
    }

    private static void accumulateCropPermutations(
            List<BreedingRule> rules,
            int[] perm,
            int pos,
            double[] childCrop,
            double[] spreadSum,
            double[] failSum,
            int[] permCount
    ) {
        if (pos == perm.length) {
            permCount[0]++;
            double survive = 1.0;
            for (int idx : perm) {
                BreedingRule r = rules.get(idx);
                childCrop[idx] += survive * r.breedChance();
                spreadSum[0] += survive * Math.max(0.0, r.spreadChance() - r.breedChance());
                survive *= Math.max(0.0, 1.0 - r.spreadChance());
            }
            failSum[0] += survive;
            return;
        }
        for (int i = pos; i < perm.length; i++) {
            int tmp = perm[pos];
            perm[pos] = perm[i];
            perm[i] = tmp;
            accumulateCropPermutations(rules, perm, pos + 1, childCrop, spreadSum, failSum, permCount);
            tmp = perm[pos];
            perm[pos] = perm[i];
            perm[i] = tmp;
        }
    }

    /**
     * Computes a shortest-depth prerequisite chain from Tier 0 primal plants to the given target plant.
     */
    public BreedingChain breedingChainFor(String targetKey) {
        PlantEntry target = byKey(targetKey);
        if (target == null) {
            return null;
        }
        Map<String, ChainStep> stepsByChild = new LinkedHashMap<>();
        Set<String> starterKeys = new LinkedHashSet<>();
        Set<String> visiting = new HashSet<>();
        collectChain(targetKey, stepsByChild, starterKeys, visiting);

        List<PlantEntry> starters = new ArrayList<>();
        for (String sk : starterKeys) {
            PlantEntry pe = byKey(sk);
            if (pe != null) {
                starters.add(pe);
            }
        }
        starters.sort(Comparator.comparing(PlantEntry::shortName));

        List<ChainStep> orderedSteps = new ArrayList<>(stepsByChild.values());
        orderedSteps.sort(Comparator
                .comparingInt(ChainStep::stepTier)
                .thenComparing(s -> s.child().shortName()));

        return new BreedingChain(
                target,
                Collections.unmodifiableList(starters),
                Collections.unmodifiableList(orderedSteps)
        );
    }

    private void collectChain(
            String key,
            Map<String, ChainStep> stepsByChild,
            Set<String> starterKeys,
            Set<String> visiting
    ) {
        if (stepsByChild.containsKey(key) || starterKeys.contains(key) || !visiting.add(key)) {
            return;
        }
        PlantEntry entry = byKey(key);
        if (entry == null) {
            visiting.remove(key);
            return;
        }
        List<BreedingRule> incoming = rulesForChild(key);
        if (incoming.isEmpty()) {
            starterKeys.add(key);
            visiting.remove(key);
            return;
        }
        BreedingRule best = incoming.get(0);
        int bestDepth = ruleDepth(best);
        for (int i = 1; i < incoming.size(); i++) {
            int d = ruleDepth(incoming.get(i));
            if (d < bestDepth) {
                best = incoming.get(i);
                bestDepth = d;
            }
        }
        collectChain(best.parent1Key(), stepsByChild, starterKeys, visiting);
        collectChain(best.parent2Key(), stepsByChild, starterKeys, visiting);

        PlantEntry p1 = byKey(best.parent1Key());
        PlantEntry p2 = byKey(best.parent2Key());
        if (p1 != null && p2 != null) {
            stepsByChild.put(key, new ChainStep(entry.tier(), best, p1, p2, entry));
        }
        visiting.remove(key);
    }

    private int ruleDepth(BreedingRule rule) {
        PlantEntry p1 = byKey(rule.parent1Key());
        PlantEntry p2 = byKey(rule.parent2Key());
        int t1 = p1 != null ? p1.tier() : 99;
        int t2 = p2 != null ? p2.tier() : 99;
        return Math.max(t1, t2) + 1;
    }

    public static String formatPercent(double prob) {
        return GceGenetics.formatPercent(prob);
    }

    public static String formatSeconds(double sec) {
        if (Math.abs(sec - Math.rint(sec)) < 0.05) {
            return String.format(Locale.ROOT, "%.0fs", sec);
        }
        return String.format(Locale.ROOT, "%.1fs", sec);
    }
}
