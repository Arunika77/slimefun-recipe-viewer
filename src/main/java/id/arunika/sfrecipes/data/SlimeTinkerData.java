package id.arunika.sfrecipes.data;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java model and query engine for SlimeTinker materials, alloys, traits per tool/armor part slot,
 * reverse effect search, and interactive 3-part build planning.
 */
public final class SlimeTinkerData {
    private static final String RESOURCE_PATH = "/assets/slimefunrecipeviewer/slimetinker_traits.json";
    private static final Gson GSON = new Gson();
    private static volatile SlimeTinkerData cachedInstance;

    public enum PartSlot {
        HEAD("Head", true),
        BINDER("Binder", true),
        ROD("Rod", true),
        PLATES("Plates", false),
        GAMBESON("Gambeson", false),
        LINKS("Links", false);

        private final String displayName;
        private final boolean toolSlot;

        PartSlot(String displayName, boolean toolSlot) {
            this.displayName = displayName;
            this.toolSlot = toolSlot;
        }

        public String displayName() {
            return displayName;
        }

        public boolean isToolSlot() {
            return toolSlot;
        }

        public boolean isArmorSlot() {
            return !toolSlot;
        }
    }

    public record TraitInfo(String traitId, String name, String description, List<String> events) {
    }

    public record AlloyPart(String materialId, String materialName, int parts) {
    }

    public record MeltableForm(String form, String itemKey, int units) {
    }

    public record MaterialInfo(
            String id,
            String name,
            String addon,
            String colorHex,
            int colorRgb,
            String itemKey,
            String liquidKey,
            String alloyKey,
            List<AlloyPart> alloyIngredients,
            List<MeltableForm> meltableForms,
            Map<PartSlot, TraitInfo> traits
    ) {
        public TraitInfo traitFor(PartSlot slot) {
            return traits != null ? traits.get(slot) : null;
        }

        public boolean hasTraitFor(PartSlot slot) {
            return traitFor(slot) != null;
        }

        public String preferredPlannerKey() {
            if (itemKey != null && !itemKey.isBlank() && !itemKey.startsWith("minecraft:")) {
                return itemKey;
            }
            if (meltableForms != null) {
                for (MeltableForm mf : meltableForms) {
                    if (mf.itemKey() != null && !mf.itemKey().startsWith("minecraft:")
                            && !mf.itemKey().startsWith("NUGGET_CAST_")
                            && !mf.itemKey().startsWith("BLOCK_CAST_")
                            && !mf.itemKey().startsWith("INGOT_CAST_")) {
                        return mf.itemKey();
                    }
                }
            }
            return itemKey;
        }

        public String formatSourceFormula() {
            if (alloyIngredients != null && !alloyIngredients.isEmpty()) {
                StringBuilder sb = new StringBuilder("Alloy: ");
                for (int i = 0; i < alloyIngredients.size(); i++) {
                    if (i > 0) {
                        sb.append(" + ");
                    }
                    AlloyPart part = alloyIngredients.get(i);
                    sb.append(part.parts()).append("x ").append(part.materialName());
                }
                return sb.toString();
            }
            if (liquidKey != null && meltableForms != null && !meltableForms.isEmpty()) {
                StringBuilder sb = new StringBuilder("Melt: ");
                int shown = 0;
                for (MeltableForm mf : meltableForms) {
                    if (shown >= 3) {
                        break;
                    }
                    if (shown > 0) {
                        sb.append(", ");
                    }
                    sb.append(mf.form()).append(" (").append(mf.units()).append("u)");
                    shown++;
                }
                return sb.toString();
            }
            if (liquidKey != null) {
                return "Melt: " + cleanVanillaOrSfLabel(itemKey) + " in Smeltery";
            }
            return "Workbench craft directly (no melting needed)";
        }
    }

    public record ModifierInfo(
            String id,
            String name,
            String itemKey,
            String appliesTo,
            String description,
            List<Integer> levelCosts
    ) {
    }

    public record PartCostInfo(String name, String category, String costLabel) {
    }

    public record TraitMatch(MaterialInfo material, PartSlot slot, TraitInfo trait) {
    }

    public record BuildSlotSummary(
            PartSlot slot,
            MaterialInfo material,
            TraitInfo trait,
            String sourceFormula
    ) {
    }

    public record BuildSummary(
            boolean armourMode,
            List<BuildSlotSummary> slots,
            List<String> planItemKeys
    ) {
    }

    private final List<MaterialInfo> materials;
    private final Map<String, MaterialInfo> byId = new LinkedHashMap<>();
    private final Map<String, MaterialInfo> itemKeyToMaterial = new LinkedHashMap<>();
    private final List<ModifierInfo> modifiers;
    private final List<PartCostInfo> partCosts;
    private final int totalTraitCount;

    private SlimeTinkerData(
            List<MaterialInfo> materials,
            List<ModifierInfo> modifiers,
            List<PartCostInfo> partCosts
    ) {
        this.materials = Collections.unmodifiableList(materials);
        this.modifiers = Collections.unmodifiableList(modifiers);
        this.partCosts = Collections.unmodifiableList(partCosts);
        int count = 0;
        for (MaterialInfo mat : materials) {
            byId.put(mat.id(), mat);
            count += mat.traits().size();
            if (mat.itemKey() != null && !mat.itemKey().isBlank()) {
                itemKeyToMaterial.putIfAbsent(mat.itemKey(), mat);
            }
            if (mat.liquidKey() != null && !mat.liquidKey().isBlank()) {
                itemKeyToMaterial.put(mat.liquidKey(), mat);
            }
            if (mat.alloyKey() != null && !mat.alloyKey().isBlank()) {
                itemKeyToMaterial.put(mat.alloyKey(), mat);
            }
            for (MeltableForm mf : mat.meltableForms()) {
                if (mf.itemKey() != null && !mf.itemKey().isBlank()) {
                    if (mf.itemKey().startsWith("NUGGET_CAST_")
                            || mf.itemKey().startsWith("INGOT_CAST_")
                            || mf.itemKey().startsWith("BLOCK_CAST_")) {
                        itemKeyToMaterial.put(mf.itemKey(), mat);
                    } else {
                        itemKeyToMaterial.putIfAbsent(mf.itemKey(), mat);
                    }
                }
            }
        }
        this.totalTraitCount = count;
    }

    public static SlimeTinkerData loadFromClasspath() {
        SlimeTinkerData existing = cachedInstance;
        if (existing != null) {
            return existing;
        }
        try (InputStream is = SlimeTinkerData.class.getResourceAsStream(RESOURCE_PATH)) {
            if (is == null) {
                throw new IllegalStateException("Missing resource: " + RESOURCE_PATH);
            }
            RawDoc raw = GSON.fromJson(new InputStreamReader(is, StandardCharsets.UTF_8), RawDoc.class);
            List<MaterialInfo> mats = new ArrayList<>();
            if (raw.materials != null) {
                for (RawMaterial rm : raw.materials) {
                    List<AlloyPart> alloys = new ArrayList<>();
                    if (rm.alloyIngredients != null) {
                        for (RawAlloyPart ap : rm.alloyIngredients) {
                            alloys.add(new AlloyPart(ap.materialId, ap.materialName, ap.parts));
                        }
                    }
                    List<MeltableForm> forms = new ArrayList<>();
                    if (rm.meltableForms != null) {
                        for (RawMeltableForm mf : rm.meltableForms) {
                            forms.add(new MeltableForm(mf.form, mf.itemKey, mf.units));
                        }
                    }
                    Map<PartSlot, TraitInfo> tMap = new EnumMap<>(PartSlot.class);
                    if (rm.traits != null) {
                        for (Map.Entry<String, RawTrait> e : rm.traits.entrySet()) {
                            PartSlot slot = PartSlot.valueOf(e.getKey());
                            RawTrait rt = e.getValue();
                            tMap.put(slot, new TraitInfo(
                                    rt.traitId,
                                    rt.name,
                                    rt.description,
                                    rt.events != null ? List.copyOf(rt.events) : List.of()
                            ));
                        }
                    }
                    mats.add(new MaterialInfo(
                            rm.id,
                            rm.name,
                            rm.addon,
                            rm.colorHex,
                            parseHexRgb(rm.colorHex),
                            rm.itemKey,
                            rm.liquidKey,
                            rm.alloyKey,
                            Collections.unmodifiableList(alloys),
                            Collections.unmodifiableList(forms),
                            Collections.unmodifiableMap(tMap)
                    ));
                }
            }
            List<ModifierInfo> mods = new ArrayList<>();
            if (raw.modifiers != null) {
                for (RawModifier rm : raw.modifiers) {
                    mods.add(new ModifierInfo(
                            rm.id,
                            rm.name,
                            rm.itemKey,
                            rm.appliesTo,
                            rm.description,
                            rm.levelCosts != null ? List.copyOf(rm.levelCosts) : List.of()
                    ));
                }
            }
            List<PartCostInfo> costs = new ArrayList<>();
            if (raw.partCosts != null) {
                for (RawPartCost rc : raw.partCosts) {
                    costs.add(new PartCostInfo(rc.name, rc.category, rc.costLabel));
                }
            }
            SlimeTinkerData built = new SlimeTinkerData(mats, mods, costs);
            cachedInstance = built;
            return built;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load " + RESOURCE_PATH, e);
        }
    }

    public List<MaterialInfo> allMaterials() {
        return materials;
    }

    public MaterialInfo materialById(String id) {
        return id != null ? byId.get(id) : null;
    }

    public List<ModifierInfo> modifiers() {
        return modifiers;
    }

    public List<PartCostInfo> partCosts() {
        return partCosts;
    }

    public int totalTraitCount() {
        return totalTraitCount;
    }

    public MaterialInfo findMaterialForItemKey(String itemKey) {
        if (itemKey == null || itemKey.isBlank()) {
            return null;
        }
        MaterialInfo direct = itemKeyToMaterial.get(itemKey);
        if (direct != null) {
            return direct;
        }
        String upper = itemKey.toUpperCase(Locale.ROOT);
        if (upper.endsWith("_LIQUID")) {
            return byId.get(upper.substring(0, upper.length() - "_LIQUID".length()));
        }
        if (upper.endsWith("_ALLOY")) {
            return byId.get(upper.substring(0, upper.length() - "_ALLOY".length()));
        }
        return null;
    }

    public List<MaterialInfo> materialsForSlot(PartSlot slot) {
        if (slot == null) {
            return List.of();
        }
        List<MaterialInfo> out = new ArrayList<>();
        for (MaterialInfo mat : materials) {
            if (mat.hasTraitFor(slot)) {
                out.add(mat);
            }
        }
        return out;
    }

    /** [wiki-bahasa] Pencarian mengenali kata Inggris dan kata dari bahasa wiki yang dipakai. */
    private static String translated(TraitInfo trait) {
        return WikiText.isIndonesian() ? WikiText.tr(trait.description()) : "";
    }

    public List<TraitMatch> searchTraits(String query, PartSlot slotFilter, String addonFilter) {
        List<String> tokens = tokenize(query);
        List<TraitMatch> out = new ArrayList<>();
        for (MaterialInfo mat : materials) {
            if (addonFilter != null && !addonFilter.isBlank() && !addonFilter.equalsIgnoreCase(mat.addon())) {
                continue;
            }
            for (PartSlot slot : PartSlot.values()) {
                if (slotFilter != null && slot != slotFilter) {
                    continue;
                }
                TraitInfo tr = mat.traitFor(slot);
                if (tr == null) {
                    continue;
                }
                if (!tokens.isEmpty()) {
                    String hay = (tr.name() + " " + tr.description() + " " + translated(tr) + " " + mat.name() + " "
                            + mat.id() + " " + mat.addon() + " " + slot.displayName())
                            .toLowerCase(Locale.ROOT);
                    if (!matchesAll(hay, tokens)) {
                        continue;
                    }
                }
                out.add(new TraitMatch(mat, slot, tr));
            }
        }
        return out;
    }

    public List<MaterialInfo> searchMaterials(String query, String addonFilter) {
        List<String> tokens = tokenize(query);
        List<MaterialInfo> out = new ArrayList<>();
        for (MaterialInfo mat : materials) {
            if (addonFilter != null && !addonFilter.isBlank() && !addonFilter.equalsIgnoreCase(mat.addon())) {
                continue;
            }
            if (!tokens.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                sb.append(mat.name()).append(' ').append(mat.id()).append(' ').append(mat.addon());
                for (TraitInfo tr : mat.traits().values()) {
                    sb.append(' ').append(tr.name()).append(' ').append(tr.description()).append(' ').append(translated(tr));
                }
                if (!matchesAll(sb.toString().toLowerCase(Locale.ROOT), tokens)) {
                    continue;
                }
            }
            out.add(mat);
        }
        return out;
    }

    public BuildSummary buildSummary(boolean armourMode, String slot1MatId, String slot2MatId, String slot3MatId) {
        PartSlot[] order = armourMode
                ? new PartSlot[]{PartSlot.PLATES, PartSlot.GAMBESON, PartSlot.LINKS}
                : new PartSlot[]{PartSlot.HEAD, PartSlot.BINDER, PartSlot.ROD};
        String[] ids = new String[]{slot1MatId, slot2MatId, slot3MatId};

        List<BuildSlotSummary> slotSummaries = new ArrayList<>(3);
        Set<String> planKeys = new LinkedHashSet<>();

        for (int i = 0; i < 3; i++) {
            PartSlot slot = order[i];
            MaterialInfo mat = resolveMaterialForSlot(ids[i], slot);
            TraitInfo tr = mat != null ? mat.traitFor(slot) : null;
            String formula = mat != null ? mat.formatSourceFormula() : "";
            slotSummaries.add(new BuildSlotSummary(slot, mat, tr, formula));
            if (mat != null) {
                addPlannableKeys(mat, planKeys);
            }
        }
        return new BuildSummary(armourMode, List.copyOf(slotSummaries), List.copyOf(planKeys));
    }

    private MaterialInfo resolveMaterialForSlot(String preferredId, PartSlot slot) {
        MaterialInfo m = materialById(preferredId);
        if (m != null && m.hasTraitFor(slot)) {
            return m;
        }
        List<MaterialInfo> eligible = materialsForSlot(slot);
        return eligible.isEmpty() ? null : eligible.get(0);
    }

    private void addPlannableKeys(MaterialInfo mat, Set<String> out) {
        String key = mat.preferredPlannerKey();
        boolean tinkerExclusiveAlloy = mat.alloyIngredients() != null
                && !mat.alloyIngredients().isEmpty()
                && (key == null || key.isBlank() || key.contains("_CAST_") || "ULTIMANINIUM".equals(mat.id()));
        if (tinkerExclusiveAlloy) {
            for (AlloyPart part : mat.alloyIngredients()) {
                MaterialInfo comp = materialById(part.materialId());
                if (comp != null) {
                    addPlannableKeys(comp, out);
                }
            }
            return;
        }
        if (key != null && !key.isBlank() && !key.startsWith("minecraft:") && !key.contains("_CAST_")) {
            out.add(key);
        }
    }

    private static List<String> tokenize(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        for (String tok : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!tok.isEmpty()) {
                tokens.add(tok);
            }
        }
        return tokens;
    }

    private static boolean matchesAll(String haystack, List<String> tokens) {
        for (String tok : tokens) {
            if (!haystack.contains(tok)) {
                return false;
            }
        }
        return true;
    }

    private static int parseHexRgb(String hex) {
        if (hex == null || hex.isBlank()) {
            return 0xFFAAAAAA;
        }
        String clean = hex.startsWith("#") ? hex.substring(1) : hex;
        try {
            return 0xFF000000 | Integer.parseInt(clean, 16);
        } catch (NumberFormatException e) {
            return 0xFFAAAAAA;
        }
    }

    private static String cleanVanillaOrSfLabel(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Unknown";
        }
        String s = raw.startsWith("minecraft:") ? raw.substring("minecraft:".length()) : raw;
        String[] parts = s.toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return sb.toString();
    }

    private static final class RawDoc {
        @SerializedName("part_costs")
        List<RawPartCost> partCosts;
        List<RawMaterial> materials;
        List<RawModifier> modifiers;
    }

    private static final class RawPartCost {
        String name;
        String category;
        @SerializedName("cost_label")
        String costLabel;
    }

    private static final class RawMaterial {
        String id;
        String name;
        String addon;
        @SerializedName("color_hex")
        String colorHex;
        @SerializedName("item_key")
        String itemKey;
        @SerializedName("liquid_key")
        String liquidKey;
        @SerializedName("alloy_key")
        String alloyKey;
        @SerializedName("alloy_ingredients")
        List<RawAlloyPart> alloyIngredients;
        @SerializedName("meltable_forms")
        List<RawMeltableForm> meltableForms;
        Map<String, RawTrait> traits;
    }

    private static final class RawAlloyPart {
        @SerializedName("material_id")
        String materialId;
        @SerializedName("material_name")
        String materialName;
        int parts;
    }

    private static final class RawMeltableForm {
        String form;
        @SerializedName("item_key")
        String itemKey;
        int units;
    }

    private static final class RawTrait {
        @SerializedName("trait_id")
        String traitId;
        String name;
        String description;
        List<String> events;
    }

    private static final class RawModifier {
        String id;
        String name;
        @SerializedName("item_key")
        String itemKey;
        @SerializedName("applies_to")
        String appliesTo;
        String description;
        @SerializedName("level_costs")
        List<Integer> levelCosts;
    }
}
