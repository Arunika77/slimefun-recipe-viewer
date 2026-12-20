package id.arunika.sfrecipes.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Curated Slimefun4 + Addon progression milestones organized in 6 tiers.
 * Marking an item as automated (auto-produced) turns it into a leaf node in {@link CraftPlanner},
 * skipping manual dust-to-ingot and intermediate sub-steps across all plans.
 */
public final class ProgressionTree {
    public record TierDef(String id, String title, List<String> itemKeys) {
    }

    public record ResolvedTier(String id, String title, List<String> itemKeys, int automatedCount) {
    }

    public static final List<TierDef> CURATED_TIERS = List.of(
            new TierDef(
                    "tier1_ingots",
                    "Tier 1: Base Ingots",
                    List.of(
                            "COPPER_INGOT", "TIN_INGOT", "SILVER_INGOT", "LEAD_INGOT", "ALUMINUM_INGOT",
                            "ZINC_INGOT", "MAGNESIUM_INGOT", "SILICON", "GOLD_4K", "GOLD_6K",
                            "GOLD_8K", "GOLD_10K", "GOLD_12K", "GOLD_14K", "GOLD_16K",
                            "GOLD_18K", "GOLD_20K", "GOLD_22K", "GOLD_24K"
                    )
            ),
            new TierDef(
                    "tier2_early_alloys",
                    "Tier 2: Early Alloys & Carbon",
                    List.of(
                            "BRONZE_INGOT", "DURALUMIN_INGOT", "BILLON_INGOT", "BRASS_INGOT",
                            "ALUMINUM_BRASS_INGOT", "ALUMINUM_BRONZE_INGOT", "CORINTHIAN_BRONZE_INGOT",
                            "SOLDER_INGOT", "STEEL_INGOT", "CARBON", "COMPRESSED_CARBON",
                            "CARBON_CHUNK", "FERROSILICON", "REDSTONE_ALLOY"
                    )
            ),
            new TierDef(
                    "tier3_adv_alloys",
                    "Tier 3: Advanced Alloys & Gems",
                    List.of(
                            "DAMASCUS_STEEL_INGOT", "HARDENED_METAL_INGOT", "REINFORCED_ALLOY_INGOT",
                            "GILDED_IRON", "COBALT_INGOT", "NICKEL_INGOT", "SYNTHETIC_SAPPHIRE",
                            "SYNTHETIC_DIAMOND", "SYNTHETIC_EMERALD", "CARBONADO", "HARDENED_GLASS",
                            "REINFORCED_CLOTH", "STEEL_PLATE", "REINFORCED_PLATE"
                    )
            ),
            new TierDef(
                    "tier4_tech",
                    "Tier 4: Tech Components",
                    List.of(
                            "COPPER_WIRE", "BATTERY", "HEATING_COIL", "ELECTRIC_MOTOR",
                            "COOLING_UNIT", "ELECTRO_MAGNET", "ADVANCED_CIRCUIT_BOARD",
                            "ANDROID_MEMORY_CORE", "POWER_CRYSTAL", "PLASTIC_SHEET", "SOLAR_PANEL",
                            "CARGO_MOTOR", "SMALL_CAPACITOR", "MEDIUM_CAPACITOR", "BIG_CAPACITOR"
                    )
            ),
            new TierDef(
                    "tier5_nuclear_magic",
                    "Tier 5: Nuclear & Magic",
                    List.of(
                            "URANIUM", "SMALL_URANIUM", "BOOSTED_URANIUM", "BLISTERING_INGOT",
                            "BLISTERING_INGOT_2", "BLISTERING_INGOT_3", "MAGIC_LUMP_1",
                            "MAGIC_LUMP_2", "MAGIC_LUMP_3", "ENDER_LUMP_1", "ENDER_LUMP_2",
                            "ENDER_LUMP_3", "MAGICAL_GLASS", "BLANK_RUNE"
                    )
            ),
            new TierDef(
                    "tier6_addons",
                    "Tier 6: Addon Core Materials",
                    List.of(
                            "NTW_SYNTHETIC_EMERALD_SHARD", "NTW_OPTIC_GLASS", "NTW_OPTIC_CABLE",
                            "NTW_OPTIC_STAR", "NTW_RADIOACTIVE_OPTIC_STAR", "NTW_SHRINKING_BASE",
                            "NTW_SIMPLE_NANOBOTS", "NTW_ADVANCED_NANOBOTS", "NTW_AI_CORE",
                            "NTW_EMPOWERED_AI_CORE", "IE_MAGSTEEL", "IE_MAGNONIUM", "IE_TITANIUM",
                            "IE_MACHINE_CIRCUIT", "IE_MACHINE_CORE", "IE_MACHINE_PLATE",
                            "IE_VOID_DUST", "IE_VOID_INGOT", "IE_MYTHRIL", "IE_ADAMANTITE",
                            "SUPREME_CORE_STONE", "SUPREME_CORE_COAL", "SUPREME_CORE_IRON",
                            "SUPREME_CORE_GOLD", "SUPREME_CORE_DIAMOND", "SUPREME_CORE_EMERALD",
                            "SUPREME_CORE_NETHERITE", "SUPREME_THORNIUM_INGOT"
                    )
            )
    );

    private static final Set<String> CURATED_SET;

    static {
        Set<String> s = new HashSet<>();
        for (TierDef tier : CURATED_TIERS) {
            s.addAll(tier.itemKeys());
        }
        CURATED_SET = Collections.unmodifiableSet(s);
    }

    private ProgressionTree() {
    }

    public static boolean isCuratedMilestone(String key) {
        return key != null && CURATED_SET.contains(key);
    }

    public static List<ResolvedTier> resolveTiers(RecipeIndex index, Set<String> automatedItems) {
        Set<String> auto = automatedItems != null ? automatedItems : Set.of();
        List<ResolvedTier> out = new ArrayList<>();
        for (TierDef tier : CURATED_TIERS) {
            List<String> available = new ArrayList<>();
            int count = 0;
            for (String key : tier.itemKeys()) {
                if (index == null || index.getItem(key) != null) {
                    available.add(key);
                    if (auto.contains(key)) {
                        count++;
                    }
                }
            }
            if (!available.isEmpty()) {
                out.add(new ResolvedTier(tier.id(), tier.title(), Collections.unmodifiableList(available), count));
            }
        }

        List<String> customKeys = new ArrayList<>();
        for (String key : auto) {
            if (!CURATED_SET.contains(key) && !CraftPlanner.isVanilla(key)) {
                customKeys.add(key);
            }
        }
        if (!customKeys.isEmpty()) {
            out.add(new ResolvedTier(
                    "custom",
                    "Custom Automated",
                    Collections.unmodifiableList(customKeys),
                    customKeys.size()
            ));
        }
        return Collections.unmodifiableList(out);
    }

    public static int curatedMilestoneCount(List<ResolvedTier> tiers) {
        int total = 0;
        for (ResolvedTier t : tiers) {
            if (!"custom".equals(t.id())) {
                total += t.itemKeys().size();
            }
        }
        return total;
    }

    public static int curatedAutomatedCount(List<ResolvedTier> tiers) {
        int total = 0;
        for (ResolvedTier t : tiers) {
            if (!"custom".equals(t.id())) {
                total += t.automatedCount();
            }
        }
        return total;
    }

    public static int customAutomatedCount(List<ResolvedTier> tiers) {
        for (ResolvedTier t : tiers) {
            if ("custom".equals(t.id())) {
                return t.itemKeys().size();
            }
        }
        return 0;
    }
}
