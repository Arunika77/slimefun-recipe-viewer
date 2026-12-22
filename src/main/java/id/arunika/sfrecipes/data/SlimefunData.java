package id.arunika.sfrecipes.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable data records and classpath loader for bundled Slimefun4 recipes and To Infinity metadata.
 */
public final class SlimefunData {
    public static final String RESOURCE_PATH = "/assets/slimefunrecipeviewer/recipes.json";
    /** [alat-vanilla] Resep crafting table untuk alat dan armor vanilla, dibuat oleh tools/export_vanilla_tools.py. */
    private static final String VANILLA_TOOLS_PATH = "/assets/slimefunrecipeviewer/vanilla_tools.json";
    private static final String MODEL_IDS_PATH = "/assets/slimefunrecipeviewer/model_ids.json";

    private SlimefunData() {
    }

    public record IconRef(String kind, String id, String headHash) {
    }

    public record AddonDef(String id, String name, String shortLabel, IconRef icon) {
    }

    public record ItemGroupDef(String key, String name, IconRef icon) {
    }

    public record RecipeTypeDef(String key, String name, List<String> lore, IconRef icon, String shapeMode) {
    }

    public record LoreLine(String text, String color, boolean italic) {
    }

    public record SlimefunItemDef(
            String key,
            String id,
            String addon,
            String group,
            String base,
            String name,
            String color,
            boolean bold,
            List<LoreLine> lore,
            String texStatus,
            JsonElement whenComponent,
            String citLore,
            String headHash,
            Integer leatherColor,
            Integer potionColor,
            Integer fireworkColor,
            boolean enchants,
            List<String> aliases
    ) {
    }

    public record SlotIngredient(
            String kind,
            String id,
            String name,
            int count,
            String note,
            String headHash,
            String base,
            List<String> tagItems
    ) {
    }

    public record RecipeDef(
            String id,
            String section,
            String recipeType,
            String group,
            String shapeMode,
            SlotIngredient output,
            List<SlotIngredient> grid,
            String metaNote
    ) {
    }

    public record Database(
            String sourceCommit,
            List<AddonDef> addons,
            Map<String, AddonDef> addonById,
            List<ItemGroupDef> groups,
            Map<String, ItemGroupDef> groupByKey,
            Map<String, RecipeTypeDef> recipeTypes,
            Map<String, SlimefunItemDef> items,
            List<RecipeDef> recipes
    ) {
    }

    public static Database loadFromClasspath() {
        try (InputStream in = SlimefunData.class.getResourceAsStream(RESOURCE_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Missing bundled resource: " + RESOURCE_PATH);
            }
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                addVanillaTools(root);
                return parse(root);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load " + RESOURCE_PATH, e);
        }
    }

    /** [alat-vanilla] Berkas terpisah supaya recipes.json (dan halaman resep di web) tetap berisi resep Slimefun saja. */
    private static void addVanillaTools(JsonObject root) throws IOException {
        try (InputStream in = SlimefunData.class.getResourceAsStream(VANILLA_TOOLS_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Missing bundled resource: " + VANILLA_TOOLS_PATH);
            }
            JsonObject tools = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject type = tools.getAsJsonObject("recipe_type");
            root.getAsJsonObject("recipe_types").add(type.get("key").getAsString(), type);
            root.getAsJsonArray("recipes").addAll(tools.getAsJsonArray("recipes"));
        }
    }

    /** [model-ids] Nomor custom_model_data per item, dibuat oleh tools/export_model_ids.py. */
    public static Map<String, Integer> loadModelIds() {
        try (InputStream in = SlimefunData.class.getResourceAsStream(MODEL_IDS_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Missing bundled resource: " + MODEL_IDS_PATH);
            }
            Map<String, Integer> out = new java.util.HashMap<>();
            JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()
                    .forEach(e -> out.put(e.getKey(), e.getValue().getAsInt()));
            return out;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load " + MODEL_IDS_PATH, e);
        }
    }

    static Database parse(JsonObject root) {
        String commit = optString(root, "source_commit", "unknown");

        List<AddonDef> addons = new ArrayList<>();
        Map<String, AddonDef> addonById = new LinkedHashMap<>();
        if (root.has("addons") && root.get("addons").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("addons")) {
                JsonObject obj = el.getAsJsonObject();
                String id = obj.get("id").getAsString();
                String name = obj.get("name").getAsString();
                String shortLabel = optString(obj, "short_label", name);
                IconRef icon = parseIcon(obj.has("icon") && obj.get("icon").isJsonObject()
                        ? obj.getAsJsonObject("icon")
                        : null);
                AddonDef addon = new AddonDef(id, name, shortLabel, icon);
                addons.add(addon);
                addonById.put(id, addon);
            }
        }

        List<ItemGroupDef> groups = new ArrayList<>();
        Map<String, ItemGroupDef> groupByKey = new LinkedHashMap<>();
        for (JsonElement el : root.getAsJsonArray("groups")) {
            JsonObject obj = el.getAsJsonObject();
            String key = obj.get("key").getAsString();
            String name = obj.get("name").getAsString();
            IconRef icon = parseIcon(obj.getAsJsonObject("icon"));
            ItemGroupDef g = new ItemGroupDef(key, name, icon);
            groups.add(g);
            groupByKey.put(key, g);
        }

        Map<String, RecipeTypeDef> recipeTypes = new LinkedHashMap<>();
        JsonObject rtMap = root.getAsJsonObject("recipe_types");
        for (Map.Entry<String, JsonElement> entry : rtMap.entrySet()) {
            JsonObject obj = entry.getValue().getAsJsonObject();
            List<String> lore = new ArrayList<>();
            if (obj.has("lore") && obj.get("lore").isJsonArray()) {
                for (JsonElement l : obj.getAsJsonArray("lore")) {
                    lore.add(l.getAsString());
                }
            }
            recipeTypes.put(entry.getKey(), new RecipeTypeDef(
                    obj.get("key").getAsString(),
                    obj.get("name").getAsString(),
                    Collections.unmodifiableList(lore),
                    parseIcon(obj.getAsJsonObject("icon")),
                    optString(obj, "shape_mode", "process_1to1")
            ));
        }

        Map<String, SlimefunItemDef> items = new LinkedHashMap<>();
        JsonObject itemsObj = root.getAsJsonObject("items");
        for (Map.Entry<String, JsonElement> entry : itemsObj.entrySet()) {
            JsonObject obj = entry.getValue().getAsJsonObject();
            List<LoreLine> lore = new ArrayList<>();
            if (obj.has("lore") && obj.get("lore").isJsonArray()) {
                for (JsonElement l : obj.getAsJsonArray("lore")) {
                    JsonObject lo = l.getAsJsonObject();
                    lore.add(new LoreLine(
                            optString(lo, "text", ""),
                            optString(lo, "color", "gray"),
                            optBool(lo, "italic", false)
                    ));
                }
            }
            List<String> aliases = List.of();
            if (obj.has("aliases") && obj.get("aliases").isJsonArray()) {
                JsonArray aArr = obj.getAsJsonArray("aliases");
                List<String> list = new ArrayList<>(aArr.size());
                for (JsonElement aEl : aArr) {
                    list.add(aEl.getAsString());
                }
                aliases = Collections.unmodifiableList(list);
            }
            items.put(entry.getKey(), new SlimefunItemDef(
                    obj.get("key").getAsString(),
                    obj.get("id").getAsString(),
                    optString(obj, "addon", "slimefun"),
                    optString(obj, "group", "misc"),
                    obj.get("base").getAsString(),
                    obj.get("name").getAsString(),
                    optString(obj, "color", "white"),
                    optBool(obj, "bold", false),
                    Collections.unmodifiableList(lore),
                    optString(obj, "tex_status", "vanilla_fallback"),
                    obj.has("when_component") ? obj.get("when_component") : null,
                    optString(obj, "cit_lore", null),
                    optString(obj, "head_hash", null),
                    optInt(obj, "leather_color"),
                    optInt(obj, "potion_color"),
                    optInt(obj, "firework_color"),
                    optBool(obj, "enchants", false),
                    aliases
            ));
        }

        List<RecipeDef> recipes = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("recipes")) {
            JsonObject obj = el.getAsJsonObject();
            SlotIngredient output = parseSlot(obj.getAsJsonObject("output"));
            JsonArray gArr = obj.getAsJsonArray("grid");
            int gridLen = gArr.size() > 9 ? 36 : 9;
            List<SlotIngredient> grid = new ArrayList<>(gridLen);
            for (int i = 0; i < gridLen; i++) {
                JsonElement sel = i < gArr.size() ? gArr.get(i) : null;
                grid.add(sel == null || sel.isJsonNull() ? null : parseSlot(sel.getAsJsonObject()));
            }
            recipes.add(new RecipeDef(
                    obj.get("id").getAsString(),
                    obj.get("section").getAsString(),
                    obj.get("recipe_type").getAsString(),
                    optString(obj, "group", "misc"),
                    optString(obj, "shape_mode", "shaped"),
                    output,
                    Collections.unmodifiableList(grid),
                    optString(obj, "meta_note", null)
            ));
        }

        return new Database(
                commit,
                Collections.unmodifiableList(addons),
                Collections.unmodifiableMap(addonById),
                Collections.unmodifiableList(groups),
                Collections.unmodifiableMap(groupByKey),
                Collections.unmodifiableMap(recipeTypes),
                Collections.unmodifiableMap(items),
                Collections.unmodifiableList(recipes)
        );
    }

    private static IconRef parseIcon(JsonObject obj) {
        if (obj == null) {
            return new IconRef("vanilla", "minecraft:barrier", null);
        }
        return new IconRef(
                optString(obj, "kind", "vanilla"),
                optString(obj, "id", "minecraft:barrier"),
                optString(obj, "head_hash", null)
        );
    }

    private static SlotIngredient parseSlot(JsonObject obj) {
        List<String> tagItems = List.of();
        if (obj.has("tag_items") && obj.get("tag_items").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("tag_items");
            List<String> list = new ArrayList<>(arr.size());
            for (JsonElement el : arr) {
                list.add(el.getAsString());
            }
            tagItems = Collections.unmodifiableList(list);
        }
        return new SlotIngredient(
                obj.get("kind").getAsString(),
                obj.get("id").getAsString(),
                obj.get("name").getAsString(),
                obj.has("count") ? obj.get("count").getAsInt() : 1,
                optString(obj, "note", null),
                optString(obj, "head_hash", null),
                optString(obj, "base", null),
                tagItems
        );
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : fallback;
    }

    private static boolean optBool(JsonObject obj, String key, boolean fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsBoolean() : fallback;
    }

    private static Integer optInt(JsonObject obj, String key) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsInt() : null;
    }
}
