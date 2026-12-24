package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.SlimefunData.AddonDef;
import id.arunika.sfrecipes.data.SlimefunData.Database;
import id.arunika.sfrecipes.data.SlimefunData.IconRef;
import id.arunika.sfrecipes.data.SlimefunData.ItemGroupDef;
import id.arunika.sfrecipes.data.SlimefunData.LoreLine;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.RecipeTypeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Fast lookup index for Slimefun4 catalog browsing, search (@group/#lore),
 * recipe/use queries, and live ItemStack identification (To Infinity + server PDC + slimefun-fabric).
 */
public final class RecipeIndex {
    private static final Set<String> HIDDEN_TEMPLATE_KEYS = Set.of(
            "ORGANIC_FOOD", "FERTILIZER", "ENDER_TALISMAN", "DEBUG_FISH"
    );

    /** [vanilla-tab] Addon id of vanilla items that Slimefun machines can make. */
    public static final String VANILLA_TAB = "vanilla";

    public record FilterTab(String id, String name, String shortLabel, IconRef icon, int itemCount) {
    }

    public record CatalogEntry(
            String key,
            SlimefunItemDef item,
            String searchHaystack,
            String groupHaystack,
            String loreHaystack
    ) {
    }

    private Database db;
    private List<CatalogEntry> catalog;
    private List<FilterTab> filterTabs;
    private final Map<String, SlimefunItemDef> bySfIdLower = new HashMap<>();
    private final Map<String, List<SlimefunItemDef>> byBaseAndName = new HashMap<>();
    private final Map<String, List<RecipeDef>> recipesByOutput = new HashMap<>();
    private final Map<String, List<RecipeDef>> usesByIngredient = new HashMap<>();

    public RecipeIndex(Database db) {
        load(db);
    }

    /** [resep-guide] Mengganti isinya di tempat, jadi layar yang memegang indeks ini langsung ikut baru. */
    public void replace(Database db) {
        bySfIdLower.clear();
        byBaseAndName.clear();
        recipesByOutput.clear();
        usesByIngredient.clear();
        load(db);
    }

    private void load(Database db) {
        this.db = db;

        for (SlimefunItemDef item : db.items().values()) {
            bySfIdLower.put(item.key().toLowerCase(Locale.ROOT), item);
            bySfIdLower.put(item.id().toLowerCase(Locale.ROOT), item);
            for (String alias : item.aliases()) {
                if (alias != null && !alias.isBlank()) {
                    bySfIdLower.putIfAbsent(alias.toLowerCase(Locale.ROOT), item);
                }
            }
            String baseNameKey = item.base() + "|" + normalizeName(item.name());
            byBaseAndName.computeIfAbsent(baseNameKey, k -> new ArrayList<>()).add(item);
        }

        // Index recipes by output and by every unique ingredient/tag member
        Map<String, Set<RecipeDef>> usesSets = new HashMap<>();
        for (RecipeDef r : db.recipes()) {
            addOutputKey(r.output(), r);
            for (SlotIngredient slot : r.grid()) {
                if (slot == null) {
                    continue;
                }
                addUseKey(slot.id(), r, usesSets);
                for (String tagMember : slot.tagItems()) {
                    addUseKey(tagMember, r, usesSets);
                }
            }
        }
        // [wiki-slimefun] "uses" sebuah mesin multiblock adalah semua barang yang dibuat di sana
        Set<String> multiblocks = new LinkedHashSet<>();
        for (RecipeDef r : db.recipes()) {
            if ("MULTIBLOCK".equals(r.recipeType()) && r.output() != null) {
                multiblocks.add(r.output().id());
            }
        }
        for (RecipeDef r : db.recipes()) {
            if (multiblocks.contains(r.recipeType())) {
                addUseKey(r.recipeType(), r, usesSets);
            }
        }
        for (Map.Entry<String, Set<RecipeDef>> e : usesSets.entrySet()) {
            usesByIngredient.put(e.getKey(), Collections.unmodifiableList(new ArrayList<>(e.getValue())));
        }

        // Build ordered catalog of Slimefun items (exclude pure internal templates with no recipes/uses)
        List<CatalogEntry> entries = new ArrayList<>();
        for (SlimefunItemDef item : db.items().values()) {
            if (HIDDEN_TEMPLATE_KEYS.contains(item.key())
                    && !recipesByOutput.containsKey(item.key())
                    && !usesByIngredient.containsKey(item.key())) {
                continue;
            }
            ItemGroupDef grp = db.groupByKey().get(item.group());
            String groupName = grp != null ? grp.name() : item.group();

            StringBuilder loreSb = new StringBuilder();
            for (LoreLine l : item.lore()) {
                if (!l.text().isEmpty()) {
                    loreSb.append(' ').append(l.text());
                }
            }
            String loreLower = loreSb.toString().toLowerCase(Locale.ROOT);

            StringBuilder rtNames = new StringBuilder();
            for (RecipeDef r : getRecipesFor(item.key())) {
                RecipeTypeDef rt = db.recipeTypes().get(r.recipeType());
                if (rt != null) {
                    rtNames.append(' ').append(rt.name()).append(' ').append(rt.key());
                }
            }

            AddonDef addon = db.addonById().get(item.addon());
            String addonTok = item.addon() + (addon != null ? " " + addon.name() : "");
            String groupLower = (item.group() + " " + groupName + " " + addonTok + " " + rtNames).toLowerCase(Locale.ROOT);
            String hay = (item.name() + " " + item.key() + " " + item.id() + " " + item.base() + " " + groupLower + " " + loreLower)
                    .toLowerCase(Locale.ROOT);
            entries.add(new CatalogEntry(item.key(), item, hay, groupLower, loreLower));
        }
        // [vanilla-tab] vanilla items made by a Slimefun machine, after the Slimefun items
        for (String key : new TreeSet<>(recipesByOutput.keySet())) {
            if (!key.startsWith("minecraft:")) {
                continue;
            }
            Set<String> machines = new LinkedHashSet<>();
            for (RecipeDef r : getRecipesFor(key)) {
                if (CraftPlanner.VANILLA_CRAFTING.equals(r.recipeType())) {
                    continue; // [alat-vanilla] dibuat di crafting table biasa, bukan di mesin Slimefun
                }
                RecipeTypeDef rt = db.recipeTypes().get(r.recipeType());
                machines.add(rt != null ? rt.name() + " " + rt.key() : r.recipeType());
            }
            if (machines.isEmpty()) {
                continue;
            }
            String group = ("vanilla minecraft " + String.join(" ", machines)).toLowerCase(Locale.ROOT);
            String name = getDisplayName(key);
            SlimefunItemDef item = new SlimefunItemDef(key, key, VANILLA_TAB, VANILLA_TAB, key, name, "white", false, List.of(),
                    "vanilla_fallback", null, null, null, null, null, null, false, List.of());
            entries.add(new CatalogEntry(key, item, (name + " " + key + " " + group).toLowerCase(Locale.ROOT), group, ""));
        }
        this.catalog = Collections.unmodifiableList(entries);

        Map<String, Integer> addonCounts = new LinkedHashMap<>();
        for (CatalogEntry entry : this.catalog) {
            addonCounts.merge(entry.item().addon(), 1, Integer::sum);
        }
        List<FilterTab> tabs = new ArrayList<>();
        tabs.add(new FilterTab("all", "All Items", "All", new IconRef("vanilla", "minecraft:compass", null), this.catalog.size()));
        for (AddonDef addon : db.addons()) {
            int cnt = addonCounts.getOrDefault(addon.id(), 0);
            if (cnt > 0) {
                tabs.add(new FilterTab(addon.id(), addon.name(), addon.shortLabel(), addon.icon(), cnt));
            }
        }
        int vanilla = addonCounts.getOrDefault(VANILLA_TAB, 0);
        if (vanilla > 0) {
            tabs.add(new FilterTab(VANILLA_TAB, "Vanilla (Slimefun machines)", "Vanilla",
                    new IconRef("vanilla", "minecraft:grass_block", null), vanilla));
        }
        this.filterTabs = Collections.unmodifiableList(tabs);
    }

    private void addOutputKey(SlotIngredient out, RecipeDef r) {
        if (out == null) {
            return;
        }
        if ("tag".equals(out.kind())) {
            for (String tagMember : out.tagItems()) {
                recipesByOutput.computeIfAbsent(tagMember, k -> new ArrayList<>()).add(r);
            }
        } else {
            recipesByOutput.computeIfAbsent(out.id(), k -> new ArrayList<>()).add(r);
        }
    }

    private static void addUseKey(String key, RecipeDef r, Map<String, Set<RecipeDef>> usesSets) {
        if (key == null || key.isEmpty()) {
            return;
        }
        usesSets.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(r);
    }

    public Database database() {
        return db;
    }

    public List<CatalogEntry> allCatalog() {
        return catalog;
    }

    public List<FilterTab> filterTabs() {
        return filterTabs;
    }

    public AddonDef getAddon(String id) {
        return id != null ? db.addonById().get(id) : null;
    }

    public SlimefunItemDef getItem(String key) {
        return key != null ? db.items().get(key) : null;
    }

    public RecipeTypeDef getRecipeType(String key) {
        return key != null ? db.recipeTypes().get(key) : null;
    }

    public ItemGroupDef getGroup(String key) {
        return key != null ? db.groupByKey().get(key) : null;
    }

    public List<RecipeDef> getRecipesFor(String itemKey) {
        if (itemKey == null || itemKey.isEmpty()) {
            return List.of();
        }
        List<RecipeDef> list = recipesByOutput.get(itemKey);
        return list != null ? Collections.unmodifiableList(list) : List.of();
    }

    public List<RecipeDef> getUsesFor(String itemKey) {
        if (itemKey == null || itemKey.isEmpty()) {
            return List.of();
        }
        List<RecipeDef> list = usesByIngredient.get(itemKey);
        return list != null ? Collections.unmodifiableList(list) : List.of();
    }

    /**
     * Groups recipes by RecipeType key preserving insertion order.
     */
    public Map<String, List<RecipeDef>> groupByRecipeType(Collection<RecipeDef> list) {
        Map<String, List<RecipeDef>> grouped = new LinkedHashMap<>();
        for (RecipeDef r : list) {
            grouped.computeIfAbsent(r.recipeType(), k -> new ArrayList<>()).add(r);
        }
        return grouped;
    }

    /**
     * Filters catalog items using space-separated tokens:
     * `@token` matches group or recipe machine, `#token` matches lore, plain token matches name/ID/base/group/lore.
     */
    public List<CatalogEntry> searchCatalog(String rawQuery) {
        return searchCatalog(rawQuery, "all");
    }

    public List<CatalogEntry> searchCatalog(String rawQuery, String addonFilterId) {
        boolean filterByAddon = addonFilterId != null && !addonFilterId.isBlank() && !"all".equalsIgnoreCase(addonFilterId);
        if ((rawQuery == null || rawQuery.isBlank()) && !filterByAddon) {
            return catalog;
        }
        String[] tokens = (rawQuery == null || rawQuery.isBlank())
                ? new String[0]
                : rawQuery.trim().toLowerCase(Locale.ROOT).split("\\s+");
        List<CatalogEntry> out = new ArrayList<>();
        for (CatalogEntry entry : catalog) {
            if (filterByAddon && !addonFilterId.equalsIgnoreCase(entry.item().addon())) {
                continue;
            }
            boolean ok = true;
            for (String tok : tokens) {
                if (tok.isEmpty()) {
                    continue;
                }
                if (tok.startsWith("@") && tok.length() > 1) {
                    if (!entry.groupHaystack().contains(tok.substring(1))) {
                        ok = false;
                        break;
                    }
                } else if (tok.startsWith("#") && tok.length() > 1) {
                    if (!entry.loreHaystack().contains(tok.substring(1))) {
                        ok = false;
                        break;
                    }
                } else if (!entry.searchHaystack().contains(tok)) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                out.add(entry);
            }
        }
        return out;
    }

    /**
     * Identifies an in-game ItemStack into a Slimefun key (e.g. "PORTABLE_CRAFTER") or vanilla ID ("minecraft:oak_log")
     * if it participates in any recipe or use. Returns null if unknown and unrelated to any recipe.
     */
    /** [kartu-mob] Semua Mob Data Card InfinityExpansion2 ber-id sama; jenis mobnya hanya ada di data tambahan. */
    public static final String MOB_CARD_ID = "IE_MOB_DATA_CARD";

    /** Kunci kartu untuk satu mob, atau null kalau mobnya tidak ada di data. */
    public String mobCardKey(String mobId) {
        if (mobId == null || mobId.isBlank()) {
            return null;
        }
        SlimefunItemDef hit = bySfIdLower.get((MOB_CARD_ID + "_" + mobId.trim()).toLowerCase(Locale.ROOT));
        return hit != null ? hit.key() : null;
    }

    public String identifyItemKey(
            String registryId,
            String customNamePlain,
            List<String> loreLines,
            String explicitSlimefunId
    ) {
        if (explicitSlimefunId != null && !explicitSlimefunId.isBlank()) {
            SlimefunItemDef hit = bySfIdLower.get(explicitSlimefunId.trim().toLowerCase(Locale.ROOT));
            if (hit != null) {
                return hit.key();
            }
        }

        if (registryId != null && registryId.startsWith("slimefun:")) {
            String path = registryId.substring("slimefun:".length()).toLowerCase(Locale.ROOT);
            SlimefunItemDef hit = bySfIdLower.get(path);
            if (hit != null) {
                return hit.key();
            }
        }

        if (registryId != null && customNamePlain != null && !customNamePlain.isBlank()) {
            String lookup = registryId + "|" + normalizeName(customNamePlain);
            List<SlimefunItemDef> candidates = byBaseAndName.get(lookup);
            if (candidates != null && !candidates.isEmpty()) {
                if (candidates.size() == 1) {
                    return candidates.get(0).key();
                }
                // Disambiguate Organic Food / Organic Fertilizer via Content lore line
                if (loreLines != null) {
                    for (SlimefunItemDef cand : candidates) {
                        if (cand.citLore() != null && matchesLoreLine(loreLines, cand.citLore())) {
                            return cand.key();
                        }
                        for (LoreLine cl : cand.lore()) {
                            if (cl.text().startsWith("Content:") && matchesLoreLine(loreLines, cl.text())) {
                                return cand.key();
                            }
                        }
                    }
                }
                return candidates.get(0).key();
            }
        }

        if (registryId != null && (recipesByOutput.containsKey(registryId) || usesByIngredient.containsKey(registryId))) {
            return registryId;
        }
        return null;
    }

    private static boolean matchesLoreLine(List<String> actualLines, String needle) {
        String lowNeedle = needle.toLowerCase(Locale.ROOT);
        for (String line : actualLines) {
            String low = line.toLowerCase(Locale.ROOT);
            if (low.contains(lowNeedle) || lowNeedle.contains(low)) {
                return true;
            }
        }
        return false;
    }

    public static String normalizeName(String raw) {
        if (raw == null) {
            return "";
        }
        // Strip legacy § color codes if present and collapse surrounding whitespace
        return raw.replaceAll("§[0-9a-fk-orA-FK-OR]", "").trim().toLowerCase(Locale.ROOT);
    }

    public String getDisplayName(String key) {
        if (key == null) {
            return "";
        }
        SlimefunItemDef sf = db.items().get(key);
        if (sf != null) {
            return sf.name();
        }
        if (key.startsWith("minecraft:potion#")) {
            String suffix = key.substring("minecraft:potion#".length()).toLowerCase(Locale.ROOT);
            return switch (suffix) {
                case "strong_swiftness" -> "Potion of Swiftness II";
                case "strong_strength" -> "Potion of Strength II";
                case "strong_healing" -> "Potion of Healing II";
                case "strong_slowness" -> "Potion of Slowness IV";
                case "weakness" -> "Potion of Weakness";
                default -> "Potion (" + formatTitleWords(suffix) + ")";
            };
        }
        String shortId = key.contains(":") ? key.substring(key.indexOf(':') + 1) : key;
        return formatTitleWords(shortId);
    }

    private static String formatTitleWords(String snake) {
        String[] parts = snake.split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }
}
