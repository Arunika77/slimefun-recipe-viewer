package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.SlimefunData.LoreLine;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java Mendelian genetics engine for GeneticChickengineering (GCE).
 * Models the 6 allele loci (b, c, d, f, s, w), 64 resource phenotypes,
 * Punnett square offspring probability calculations, Excitation Chamber speed,
 * and optimal Tier (k-1) x (k-1) breeding pair synthesis.
 */
public final class GceGenetics {
    public static final char[] ALLELES = {'b', 'c', 'd', 'f', 's', 'w'};
    public static final String[] ALLELE_NAMES = {"Bone", "Cobblestone", "Dirt", "Flint", "Sand", "Water"};
    public static final int[] ALLELE_TYPING = {31, 47, 55, 59, 61, 62};
    public static final int STATE_REC = 0; // xx (homozygous recessive)
    public static final int STATE_HET = 1; // Xx (heterozygous carrier)
    public static final int STATE_DOM = 3; // XX (homozygous dominant)

    private static final int GENE_COUNT = 6;
    private static final int TYPE_COUNT = 64;

    public record ChickenEntry(
            int typing,
            int tier,
            String itemKey,
            String displayName,
            String productName,
            String pureDna,
            String alleleFormula,
            int pureSecT1,
            int pureSecT2,
            int pureSecT3
    ) {
    }

    public record BreedingPair(
            ChickenEntry parent1,
            ChickenEntry parent2,
            String f1Dna,
            int[] f1States,
            ChickenEntry f1VisualType,
            double f2Chance,
            double backcrossChance
    ) {
    }

    public record OffspringChance(
            ChickenEntry chicken,
            double totalChance,
            double pureChance
    ) {
    }

    private final ChickenEntry[] byTyping = new ChickenEntry[TYPE_COUNT];
    private final Map<String, ChickenEntry> byKey = new HashMap<>();
    private final List<ChickenEntry> allOrdered;
    private final List<List<ChickenEntry>> byTier;

    private GceGenetics(List<ChickenEntry> entries) {
        List<ChickenEntry> sorted = new ArrayList<>(entries);
        sorted.sort((a, b) -> {
            if (a.tier() != b.tier()) {
                return Integer.compare(a.tier(), b.tier());
            }
            return Integer.compare(b.typing(), a.typing());
        });
        List<List<ChickenEntry>> tierBuckets = new ArrayList<>(GENE_COUNT + 1);
        for (int t = 0; t <= GENE_COUNT; t++) {
            tierBuckets.add(new ArrayList<>());
        }
        for (ChickenEntry entry : sorted) {
            if (entry.typing() >= 0 && entry.typing() < TYPE_COUNT) {
                byTyping[entry.typing()] = entry;
            }
            byKey.put(entry.itemKey(), entry);
            if (entry.tier() >= 0 && entry.tier() <= GENE_COUNT) {
                tierBuckets.get(entry.tier()).add(entry);
            }
        }
        this.allOrdered = Collections.unmodifiableList(sorted);
        List<List<ChickenEntry>> frozenTiers = new ArrayList<>(GENE_COUNT + 1);
        for (List<ChickenEntry> bucket : tierBuckets) {
            frozenTiers.add(Collections.unmodifiableList(bucket));
        }
        this.byTier = Collections.unmodifiableList(frozenTiers);
    }

    public static GceGenetics fromIndex(RecipeIndex index) {
        if (index == null || index.database() == null) {
            return new GceGenetics(List.of());
        }
        List<ChickenEntry> found = new ArrayList<>();
        for (SlimefunItemDef item : index.database().items().values()) {
            if (!"gce_chickens".equals(item.group())) {
                continue;
            }
            String dna = null;
            String product = null;
            for (LoreLine ll : item.lore()) {
                String txt = ll.text() != null ? ll.text().trim() : "";
                if (txt.startsWith("DNA:")) {
                    String candidate = txt.substring(4).trim();
                    if (candidate.length() >= 12) {
                        dna = candidate.substring(0, 12);
                    }
                } else if (txt.startsWith("Produces:")) {
                    product = txt.substring(9).trim();
                }
            }
            if (dna == null) {
                continue;
            }
            int[] states = parseDna(dna);
            int typing = typingFromStates(states);
            int tier = tierFromTyping(typing);
            int[] pureStates = pureStatesForTyping(typing);
            String pureDna = formatDna(pureStates);
            String formula = alleleFormulaForTyping(typing);
            String disp = item.name() != null ? item.name() : item.key();
            if (product == null || product.isEmpty()) {
                product = disp.replace(" Chicken", "");
            }
            found.add(new ChickenEntry(
                    typing,
                    tier,
                    item.key(),
                    disp,
                    product,
                    pureDna,
                    formula,
                    excitationSeconds(pureStates, 1),
                    excitationSeconds(pureStates, 2),
                    excitationSeconds(pureStates, 10)
            ));
        }
        return new GceGenetics(found);
    }

    private static String alleleFormulaForTyping(int typing) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < GENE_COUNT; i++) {
            int bit = (typing >> (5 - i)) & 1;
            if (bit == 0) {
                if (!sb.isEmpty()) {
                    sb.append('+');
                }
                sb.append(ALLELES[i]);
            }
        }
        return sb.isEmpty() ? "none (wild)" : sb.toString();
    }

    public static int[] pureStatesForTyping(int typing) {
        int[] states = new int[GENE_COUNT];
        for (int i = 0; i < GENE_COUNT; i++) {
            int bit = (typing >> (5 - i)) & 1;
            states[i] = bit == 1 ? STATE_DOM : STATE_REC;
        }
        return states;
    }

    public static int typingFromStates(int[] states) {
        if (states == null || states.length != GENE_COUNT) {
            throw new IllegalArgumentException("Expected 6 gene states");
        }
        int typing = 0;
        for (int i = 0; i < GENE_COUNT; i++) {
            if (states[i] > STATE_REC) {
                typing |= 1 << (5 - i);
            }
        }
        return typing;
    }

    public static int tierFromTyping(int typing) {
        return GENE_COUNT - Integer.bitCount(typing & 0x3F);
    }

    public static int strengthFromStates(int[] states) {
        if (states == null || states.length != GENE_COUNT) {
            return 0;
        }
        int str = 0;
        for (int i = 0; i < GENE_COUNT; i++) {
            if (states[i] == STATE_DOM) {
                str++;
            }
        }
        return str;
    }

    public static int excitationSeconds(int[] states, int speed) {
        int typing = typingFromStates(states);
        int tier = tierFromTyping(typing);
        int str = strengthFromStates(states);
        int spd = Math.max(1, speed);
        return Math.max(1, (14 + tier - 2 * str) / spd);
    }

    public static String formatDna(int[] states) {
        if (states == null || states.length != GENE_COUNT) {
            throw new IllegalArgumentException("Expected 6 gene states");
        }
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < GENE_COUNT; i++) {
            sb.append(formatGene(i, states[i]));
        }
        return sb.toString();
    }

    public static String formatGene(int geneIndex, int state) {
        if (geneIndex < 0 || geneIndex >= GENE_COUNT) {
            throw new IllegalArgumentException("Invalid gene index: " + geneIndex);
        }
        char low = ALLELES[geneIndex];
        char up = Character.toUpperCase(low);
        return switch (normalizeState(state)) {
            case STATE_REC -> "" + low + low;
            case STATE_HET -> "" + up + low;
            default -> "" + up + up;
        };
    }

    public static int[] parseDna(String dna12) {
        if (dna12 == null || dna12.length() != 12) {
            throw new IllegalArgumentException("DNA string must be 12 characters: " + dna12);
        }
        int[] states = new int[GENE_COUNT];
        for (int i = 0; i < GENE_COUNT; i++) {
            char expected = ALLELES[i];
            char c1 = dna12.charAt(2 * i);
            char c2 = dna12.charAt(2 * i + 1);
            if (Character.toLowerCase(c1) != expected || Character.toLowerCase(c2) != expected) {
                throw new IllegalArgumentException("Invalid allele at gene " + i + " in DNA: " + dna12);
            }
            boolean u1 = Character.isUpperCase(c1);
            boolean u2 = Character.isUpperCase(c2);
            if (u1 && u2) {
                states[i] = STATE_DOM;
            } else if (!u1 && !u2) {
                states[i] = STATE_REC;
            } else {
                states[i] = STATE_HET;
            }
        }
        return states;
    }

    public static int cycleState(int state) {
        return switch (normalizeState(state)) {
            case STATE_DOM -> STATE_HET;
            case STATE_HET -> STATE_REC;
            default -> STATE_DOM;
        };
    }

    private static int normalizeState(int state) {
        if (state <= STATE_REC) {
            return STATE_REC;
        }
        return state >= STATE_DOM ? STATE_DOM : STATE_HET;
    }

    private static int upperCount(int state) {
        return switch (normalizeState(state)) {
            case STATE_REC -> 0;
            case STATE_HET -> 1;
            default -> 2;
        };
    }

    public static double singleGeneProb(int p1, int p2, int target) {
        int u1 = upperCount(p1);
        int u2 = upperCount(p2);
        int normTarget = normalizeState(target);
        int matches = 0;
        for (int a = 0; a < 2; a++) {
            boolean dom1 = a < u1;
            for (int b = 0; b < 2; b++) {
                boolean dom2 = b < u2;
                int childState = (dom1 && dom2) ? STATE_DOM : ((dom1 || dom2) ? STATE_HET : STATE_REC);
                if (childState == normTarget) {
                    matches++;
                }
            }
        }
        return matches * 0.25;
    }

    public static double exactGenotypeChance(int[] p1, int[] p2, int[] child) {
        if (p1 == null || p2 == null || child == null
                || p1.length != GENE_COUNT || p2.length != GENE_COUNT || child.length != GENE_COUNT) {
            throw new IllegalArgumentException("Expected 6 gene states per DNA");
        }
        double chance = 1.0;
        for (int i = 0; i < GENE_COUNT; i++) {
            chance *= singleGeneProb(p1[i], p2[i], child[i]);
        }
        return chance;
    }

    public static int[] combinePureToF1States(int p1Typing, int p2Typing) {
        int[] f1 = new int[GENE_COUNT];
        for (int i = 0; i < GENE_COUNT; i++) {
            int b1 = (p1Typing >> (5 - i)) & 1;
            int b2 = (p2Typing >> (5 - i)) & 1;
            if (b1 == 0 && b2 == 0) {
                f1[i] = STATE_REC;
            } else if (b1 == 1 && b2 == 1) {
                f1[i] = STATE_DOM;
            } else {
                f1[i] = STATE_HET;
            }
        }
        return f1;
    }

    public static int[] breedRepresentativeF1States(int[] p1States, int[] p2States) {
        if (p1States == null || p2States == null || p1States.length != GENE_COUNT || p2States.length != GENE_COUNT) {
            return pureStatesForTyping(63);
        }
        int[] out = new int[GENE_COUNT];
        for (int i = 0; i < GENE_COUNT; i++) {
            int s1 = normalizeState(p1States[i]);
            int s2 = normalizeState(p2States[i]);
            if (s1 == STATE_REC && s2 == STATE_REC) {
                out[i] = STATE_REC;
            } else if (s1 == STATE_DOM && s2 == STATE_DOM) {
                out[i] = STATE_DOM;
            } else {
                out[i] = STATE_HET;
            }
        }
        return out;
    }

    public List<ChickenEntry> allChickens() {
        return allOrdered;
    }

    public List<ChickenEntry> chickensByTier(int tier) {
        if (tier < 0 || tier > GENE_COUNT) {
            return allOrdered;
        }
        return byTier.get(tier);
    }

    public ChickenEntry byTyping(int typing) {
        if (typing < 0 || typing >= TYPE_COUNT) {
            return null;
        }
        return byTyping[typing];
    }

    public ChickenEntry byKey(String itemKey) {
        return itemKey != null ? byKey.get(itemKey) : null;
    }

    public List<OffspringChance> calculateCross(int[] p1States, int[] p2States) {
        if (p1States == null || p2States == null || p1States.length != GENE_COUNT || p2States.length != GENE_COUNT) {
            return List.of();
        }
        double[] pRec = new double[GENE_COUNT];
        double[] pHet = new double[GENE_COUNT];
        double[] pDom = new double[GENE_COUNT];
        for (int i = 0; i < GENE_COUNT; i++) {
            pRec[i] = singleGeneProb(p1States[i], p2States[i], STATE_REC);
            pHet[i] = singleGeneProb(p1States[i], p2States[i], STATE_HET);
            pDom[i] = singleGeneProb(p1States[i], p2States[i], STATE_DOM);
        }

        List<OffspringChance> results = new ArrayList<>();
        for (int typing = 0; typing < TYPE_COUNT; typing++) {
            ChickenEntry entry = byTyping[typing];
            if (entry == null) {
                continue;
            }
            double totalProb = 1.0;
            double pureProb = 1.0;
            for (int i = 0; i < GENE_COUNT; i++) {
                int bit = (typing >> (5 - i)) & 1;
                if (bit == 1) {
                    totalProb *= (pHet[i] + pDom[i]);
                    pureProb *= pDom[i];
                } else {
                    totalProb *= pRec[i];
                    pureProb *= pRec[i];
                }
            }
            if (totalProb > 1e-12) {
                results.add(new OffspringChance(entry, totalProb, pureProb));
            }
        }
        results.sort((a, b) -> {
            int cmp = Double.compare(b.totalChance(), a.totalChance());
            if (cmp != 0) {
                return cmp;
            }
            if (a.chicken().tier() != b.chicken().tier()) {
                return Integer.compare(b.chicken().tier(), a.chicken().tier());
            }
            return Integer.compare(a.chicken().typing(), b.chicken().typing());
        });
        return Collections.unmodifiableList(results);
    }

    public List<BreedingPair> optimalPairsFor(int targetTyping) {
        int tier = tierFromTyping(targetTyping);
        if (tier < 2) {
            return List.of();
        }
        List<Integer> rec = new ArrayList<>(tier);
        for (int i = 0; i < GENE_COUNT; i++) {
            if (((targetTyping >> (5 - i)) & 1) == 0) {
                rec.add(i);
            }
        }
        List<BreedingPair> pairs = new ArrayList<>();
        for (int ia = 0; ia < rec.size(); ia++) {
            for (int ib = ia + 1; ib < rec.size(); ib++) {
                int a = rec.get(ia);
                int b = rec.get(ib);
                int p1Typing = targetTyping | (1 << (5 - b));
                int p2Typing = targetTyping | (1 << (5 - a));
                ChickenEntry p1 = byTyping(p1Typing);
                ChickenEntry p2 = byTyping(p2Typing);
                if (p1 == null || p2 == null) {
                    continue;
                }
                int[] f1States = combinePureToF1States(p1Typing, p2Typing);
                ChickenEntry f1Vis = byTyping(typingFromStates(f1States));
                pairs.add(new BreedingPair(
                        p1,
                        p2,
                        formatDna(f1States),
                        f1States,
                        f1Vis,
                        0.0625,
                        0.25
                ));
            }
        }
        return Collections.unmodifiableList(pairs);
    }

    public static String formatPercent(double prob) {
        double pct = prob * 100.0;
        if (Math.abs(pct - Math.rint(pct)) < 1e-4) {
            return String.format(java.util.Locale.ROOT, "%.0f%%", pct);
        }
        String formatted = String.format(java.util.Locale.ROOT, "%.2f", pct);
        if (formatted.endsWith("0")) {
            formatted = formatted.substring(0, formatted.length() - 1);
        }
        return formatted + "%";
    }
}
