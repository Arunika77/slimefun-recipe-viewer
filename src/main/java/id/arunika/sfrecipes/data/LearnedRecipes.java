package id.arunika.sfrecipes.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import id.arunika.sfrecipes.data.SlimefunData.AddonDef;
import id.arunika.sfrecipes.data.SlimefunData.Database;
import id.arunika.sfrecipes.data.SlimefunData.IconRef;
import id.arunika.sfrecipes.data.SlimefunData.ItemGroupDef;
import id.arunika.sfrecipes.data.SlimefunData.LoreLine;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.RecipeTypeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * [resep-guide] Resep yang dibaca dari halaman resep Slimefun Guide di server, untuk item yang belum ada di data
 * bawaan mod. Disimpan dengan susunan yang sama seperti recipes.json, jadi ekspornya bisa langsung digabung.
 * Data bawaan selalu menang: begitu sebuah resep masuk rilis, catatan dari Guide tidak dipakai lagi.
 */
public final class LearnedRecipes {
    /** Grup item hasil baca; "@guide" di kotak cari menampilkan semuanya. */
    public static final String GROUP = "learned_guide";
    private static final String FALLBACK_ADDON = "learned";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** Letak di menu, dari SurvivalSlimefunGuide.displayItem. */
    private static final int[] GRID = {3, 4, 5, 12, 13, 14, 21, 22, 23};
    private static final int TYPE = 10;
    public static final int OUTPUT = 16;
    /** Kotak hias di sekitar resep; di menu mesin biasa kotak ini bisa berisi item Slimefun. */
    private static final int[] BLANK = {2, 6, 9, 11, 15, 17};

    /**
     * Satu slot menu, tanpa kelas Minecraft supaya bisa diuji.
     *
     * @param sfId      ID Slimefun, null untuk item vanilla
     * @param named     nama item diubah server (mis. gambar mob)
     * @param component nama lengkap dengan warnanya, null kalau tidak ada
     */
    public record GuideItem(String sfId, String vanillaId, String name, boolean named, int count, String color,
                            boolean bold, List<LoreLine> lore, String headHash, JsonElement component,
                            Integer leatherColor, boolean glint) {
    }

    public enum Status {
        /** Bukan halaman resep Slimefun. */
        NOT_RECIPE,
        /** Resepnya sudah ada di data bawaan. */
        BUNDLED,
        /** Ada bahan yang belum di-research, jadi Guide menyembunyikannya. */
        LOCKED,
        /** Guide tidak menampilkan resep untuk item ini. */
        NO_RECIPE,
        /** Mesinnya memakai resep lebih dari 9 kotak; Guide hanya menampilkan sebagian. */
        TOO_BIG,
        /** Halaman resep dari menu Networks, yang menghapus ID item. Resep yang sama terbaca lewat pencarian Guide. */
        NO_ID,
        /** Resep tersimpan. */
        SAVED
    }

    /** @param changed ada yang baru disimpan, jadi daftar resep perlu dimuat ulang */
    public record Result(Status status, String key, String name, boolean changed) {
        static final Result NONE = new Result(Status.NOT_RECIPE, null, "", false);
    }

    private final Database bundled;
    private final Path file;
    private final Map<String, String> bundledKeys = new HashMap<>();
    private final Set<String> bundledOutputs = new HashSet<>();
    private final Set<String> bigTypes = new HashSet<>();
    private JsonObject items = new JsonObject();
    private JsonObject types = new JsonObject();
    private final Map<String, JsonObject> recipes = new LinkedHashMap<>();

    /** @param file null = hanya di memori */
    public LearnedRecipes(Database bundled, Path file) {
        this.bundled = bundled;
        this.file = file;
        for (SlimefunItemDef item : bundled.items().values()) {
            bundledKeys.putIfAbsent(item.id().toUpperCase(Locale.ROOT), item.key());
        }
        for (SlimefunItemDef item : bundled.items().values()) {
            bundledKeys.put(item.key().toUpperCase(Locale.ROOT), item.key());
            item.aliases().forEach(a -> bundledKeys.putIfAbsent(a.toUpperCase(Locale.ROOT), item.key()));
        }
        for (RecipeDef r : bundled.recipes()) {
            if (r.output() != null) {
                bundledOutputs.add(r.output().id());
            }
            if (r.grid().size() > 9) {
                bigTypes.add(r.recipeType());
            }
        }
        load();
    }

    public static boolean isGuideTitle(String title) {
        String t = title == null ? "" : title.toLowerCase(Locale.ROOT);
        return t.contains("slimefun") && (t.contains("guide") || t.contains("指南"));
    }

    /** Sebagian server (Hama Universe) memberi judul halaman resep dengan nama itemnya, bukan "Slimefun Guide". */
    public static boolean isItemTitle(String title, String outputName) {
        String name = RecipeIndex.normalizeName(outputName);
        return !name.isBlank() && RecipeIndex.normalizeName(title).contains(name);
    }

    /** Judul hasil pencarian Guide memuat awal kata yang dicari; Slimefun memotong yang panjang. */
    public static boolean isSearchTitle(String title, String name) {
        String n = RecipeIndex.normalizeName(name);
        String t = RecipeIndex.normalizeName(title);
        return !n.isBlank() && !t.equals(n) && t.contains(n.substring(0, Math.min(8, n.length())));
    }

    // ------------------------------------------------------------------ membaca halaman

    /** Seperti {@link #read(List)}, tetapi menolak menu yang bukan halaman resep Guide. */
    public Result read(String title, List<GuideItem> slots) {
        if (!isGuideTitle(title)) {
            if (slots.size() <= GRID[8] || slots.get(OUTPUT) == null || !isItemTitle(title, slots.get(OUTPUT).name())) {
                return Result.NONE;
            }
            for (int slot : BLANK) {
                if (slots.get(slot) != null && slots.get(slot).sfId() != null) {
                    return Result.NONE;
                }
            }
            if (slots.get(OUTPUT).sfId() == null) {
                return readWithoutId(slots);
            }
        }
        return read(slots);
    }

    /** Tanpa ID, resepnya tidak disimpan: ID karangan membuat AutoMake dan ekspornya salah. */
    private Result readWithoutId(List<GuideItem> slots) {
        GuideItem out = slots.get(OUTPUT);
        GuideItem type = slots.get(TYPE);
        boolean any = false;
        for (int slot : GRID) {
            any |= slots.get(slot) != null;
        }
        if (!out.named() || type == null || !type.named() || slots.get(1) == null || !any) {
            return Result.NONE;
        }
        String name = RecipeIndex.normalizeName(out.name());
        for (SlimefunItemDef d : bundled.items().values()) {
            if (bundledOutputs.contains(d.key()) && RecipeIndex.normalizeName(d.name()).equals(name)) {
                return new Result(Status.BUNDLED, d.key(), out.name(), false);
            }
        }
        for (String key : recipes.keySet()) {
            JsonObject d = items.getAsJsonObject(key);
            if (d != null && RecipeIndex.normalizeName(d.get("name").getAsString()).equals(name)) {
                return new Result(Status.SAVED, key, out.name(), false);
            }
        }
        return new Result(Status.NO_ID, null, out.name(), false);
    }

    /** @param slots isi menu server menurut urutan slot, null untuk slot kosong */
    public Result read(List<GuideItem> slots) {
        if (slots.size() <= GRID[8] || slots.get(OUTPUT) == null || slots.get(OUTPUT).sfId() == null
                || slots.get(TYPE) == null) {
            return Result.NONE;
        }
        GuideItem out = slots.get(OUTPUT);
        String key = keyOf(out.sfId());
        if (bundledOutputs.contains(key)) {
            return new Result(Status.BUNDLED, key, out.name(), false);
        }
        String type = findType(slots.get(TYPE));
        boolean changed = remember(out);
        JsonArray grid = new JsonArray();
        int filled = 0;
        boolean locked = false;
        for (int slot : GRID) {
            GuideItem in = slots.get(slot);
            if (in == null) {
                grid.add(JsonNull.INSTANCE);
                continue;
            }
            if (in.sfId() == null && "minecraft:barrier".equals(in.vanillaId())) {
                locked = true;
                continue;
            }
            filled++;
            changed |= remember(in);
            grid.add(slotOf(in));
        }
        Status status = locked ? Status.LOCKED
                : filled == 0 || "NULL".equals(type) ? Status.NO_RECIPE
                : bigTypes.contains(type) ? Status.TOO_BIG : Status.SAVED;
        if (status == Status.SAVED) {
            changed |= rememberType(type, slots.get(TYPE));
            JsonObject r = new JsonObject();
            boolean multiblock = "MULTIBLOCK".equals(type);
            r.addProperty("id", "guide:" + key);
            r.addProperty("section", multiblock ? "multiblock_structure" : "item_recipe");
            r.addProperty("recipe_type", type);
            r.addProperty("group", GROUP);
            r.addProperty("shape_mode", multiblock ? "multiblock_3x3" : "shaped");
            r.add("output", slotOf(out));
            r.add("grid", grid);
            changed |= !r.equals(recipes.put(key, r));
        }
        if (changed) {
            save();
        }
        return new Result(status, key, out.name(), changed);
    }

    private String keyOf(String sfId) {
        return bundledKeys.getOrDefault(sfId.toUpperCase(Locale.ROOT), sfId);
    }

    /** Mesin dikenali dari ID ikonnya, lalu namanya; kalau tidak ada yang cocok berarti mesin baru. */
    private String findType(GuideItem icon) {
        String name = RecipeIndex.normalizeName(icon.name());
        String byName = null;
        List<String> byIcon = new ArrayList<>();
        for (RecipeTypeDef t : bundled.recipeTypes().values()) {
            boolean sameName = RecipeIndex.normalizeName(t.name()).equals(name);
            if (icon.sfId() != null && (t.key().equalsIgnoreCase(icon.sfId())
                    || "sf".equals(t.icon().kind()) && t.icon().id().equalsIgnoreCase(icon.sfId()))) {
                if (sameName) {
                    return t.key();
                }
                byIcon.add(t.key());
            }
            if (sameName && byName == null) {
                byName = t.key();
            }
        }
        if (!byIcon.isEmpty()) {
            return byIcon.stream().filter(k -> k.equalsIgnoreCase(icon.sfId())).findFirst().orElse(byIcon.getFirst());
        }
        if (byName != null) {
            return byName;
        }
        String id = icon.sfId() != null ? icon.sfId() : name.toUpperCase(Locale.ROOT).replaceAll("[^\\p{L}0-9]+", "_");
        return "GUIDE_" + id;
    }

    private boolean rememberType(String type, GuideItem icon) {
        if (bundled.recipeTypes().containsKey(type)) {
            return false;
        }
        boolean changed = remember(icon);
        JsonObject o = new JsonObject();
        o.addProperty("key", type);
        o.addProperty("name", icon.name());
        JsonArray lore = new JsonArray();
        icon.lore().stream().map(LoreLine::text).filter(t -> !t.isBlank()).forEach(lore::add);
        o.add("lore", lore);
        JsonObject i = new JsonObject();
        i.addProperty("kind", icon.sfId() != null ? "sf" : "vanilla");
        i.addProperty("id", icon.sfId() != null ? keyOf(icon.sfId()) : icon.vanillaId());
        if (icon.headHash() != null) {
            i.addProperty("head_hash", icon.headHash());
        }
        o.add("icon", i);
        o.addProperty("shape_mode", "shaped");
        JsonElement old = types.get(type);
        types.add(type, o);
        return changed || !o.equals(old);
    }

    /** Menyimpan tampilan item Slimefun yang belum ada di data bawaan. */
    private boolean remember(GuideItem it) {
        if (it.sfId() == null || bundled.items().containsKey(keyOf(it.sfId()))) {
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("key", it.sfId());
        o.addProperty("id", it.sfId());
        o.addProperty("addon", guessAddon(it.sfId()));
        o.addProperty("group", GROUP);
        o.addProperty("base", baseOf(it.vanillaId()));
        o.addProperty("name", it.name());
        o.addProperty("color", it.color());
        o.addProperty("bold", it.bold());
        JsonArray lore = new JsonArray();
        for (LoreLine l : it.lore()) {
            JsonObject line = new JsonObject();
            line.addProperty("text", l.text());
            line.addProperty("color", l.color());
            line.addProperty("italic", l.italic());
            lore.add(line);
        }
        o.add("lore", lore);
        o.addProperty("tex_status", "vanilla_fallback");
        if (it.component() != null) {
            o.add("when_component", it.component());
        }
        if (it.headHash() != null) {
            o.addProperty("head_hash", it.headHash());
        }
        if (it.leatherColor() != null) {
            o.addProperty("leather_color", it.leatherColor());
        }
        o.addProperty("enchants", it.glint());
        JsonElement old = items.get(it.sfId());
        items.add(it.sfId(), o);
        return !o.equals(old);
    }

    private static String baseOf(String vanillaId) {
        int hash = vanillaId.indexOf('#');
        return hash < 0 ? vanillaId : vanillaId.substring(0, hash);
    }

    private JsonObject slotOf(GuideItem it) {
        JsonObject o = new JsonObject();
        boolean sf = it.sfId() != null;
        o.addProperty("kind", sf ? "sf" : it.vanillaId().startsWith("minecraft:potion#") ? "potion" : it.named() ? "mob" : "vanilla");
        o.addProperty("id", sf ? keyOf(it.sfId()) : it.vanillaId());
        o.addProperty("name", it.name());
        o.addProperty("count", it.count());
        if (!sf && it.headHash() != null) {
            o.addProperty("head_hash", it.headHash());
        }
        return o;
    }

    /** Awalan ID terpanjang yang dipakai item bawaan, mis. NTW_EXPANSION_ untuk Networks. */
    private String guessAddon(String id) {
        for (int cut = id.lastIndexOf('_'); cut > 0; cut = id.lastIndexOf('_', cut - 1)) {
            String prefix = id.substring(0, cut + 1);
            Map<String, Integer> votes = new HashMap<>();
            for (SlimefunItemDef d : bundled.items().values()) {
                if (d.id().startsWith(prefix)) {
                    votes.merge(d.addon(), 1, Integer::sum);
                }
            }
            if (!votes.isEmpty()) {
                return Collections.max(votes.entrySet(), Map.Entry.comparingByValue()).getKey();
            }
        }
        return FALLBACK_ADDON;
    }

    // ------------------------------------------------------------------ dipakai

    /** Data bawaan ditambah yang dibaca dari Guide. */
    public Database merged() {
        Database extra = SlimefunData.parse(root());
        // semua yang tersimpan sudah ada di data bawaan (sesudah mod diperbarui): grupnya tidak perlu ditampilkan
        if (bundled.items().keySet().containsAll(extra.items().keySet())
                && extra.recipes().stream().allMatch(r -> bundledOutputs.contains(r.output().id()))) {
            return bundled;
        }
        Map<String, SlimefunItemDef> allItems = new LinkedHashMap<>(bundled.items());
        extra.items().forEach(allItems::putIfAbsent);
        Map<String, RecipeTypeDef> allTypes = new LinkedHashMap<>(bundled.recipeTypes());
        extra.recipeTypes().forEach(allTypes::putIfAbsent);
        List<RecipeDef> allRecipes = new ArrayList<>(bundled.recipes());
        extra.recipes().stream().filter(r -> !bundledOutputs.contains(r.output().id())).forEach(allRecipes::add);

        IconRef book = new IconRef("vanilla", "minecraft:enchanted_book", null);
        List<ItemGroupDef> groups = new ArrayList<>(bundled.groups());
        ItemGroupDef group = new ItemGroupDef(GROUP, "Learned from Slimefun Guide", book);
        groups.add(group);
        Map<String, ItemGroupDef> groupByKey = new LinkedHashMap<>(bundled.groupByKey());
        groupByKey.put(GROUP, group);
        List<AddonDef> addons = new ArrayList<>(bundled.addons());
        AddonDef addon = new AddonDef(FALLBACK_ADDON, "Learned from Guide", "Learned", book);
        addons.add(addon);
        Map<String, AddonDef> addonById = new LinkedHashMap<>(bundled.addonById());
        addonById.put(FALLBACK_ADDON, addon);
        return new Database(bundled.sourceCommit(), Collections.unmodifiableList(addons),
                Collections.unmodifiableMap(addonById), Collections.unmodifiableList(groups),
                Collections.unmodifiableMap(groupByKey), Collections.unmodifiableMap(allTypes),
                Collections.unmodifiableMap(allItems), Collections.unmodifiableList(allRecipes));
    }

    /** Item yang resepnya dibaca dari Guide dan belum ada di data bawaan, yang terbaru lebih dulu. */
    public List<String> keys() {
        List<String> out = new ArrayList<>();
        for (String key : recipes.keySet()) {
            if (!bundledOutputs.contains(key)) {
                out.addFirst(key);
            }
        }
        return out;
    }

    public void clear() {
        items = new JsonObject();
        types = new JsonObject();
        recipes.clear();
        save();
    }

    /** Isi berkas ekspor: hanya resep, item, dan mesin. Tidak memuat nama pemain atau alamat server. */
    public String export() {
        JsonObject out = root();
        JsonArray fresh = new JsonArray();
        for (Map.Entry<String, JsonObject> e : recipes.entrySet()) {
            if (!bundledOutputs.contains(e.getKey())) {
                fresh.add(e.getValue());
            }
        }
        out.add("recipes", fresh);
        out.addProperty("source_commit", bundled.sourceCommit());
        return GSON.toJson(out);
    }

    // ------------------------------------------------------------------ berkas

    private JsonObject root() {
        JsonObject root = new JsonObject();
        root.addProperty("format", "slimefun-recipe-viewer-guide-1");
        root.add("groups", new JsonArray());
        root.add("recipe_types", types.deepCopy());
        root.add("items", items.deepCopy());
        JsonArray list = new JsonArray();
        recipes.values().forEach(r -> list.add(r.deepCopy()));
        root.add("recipes", list);
        return root;
    }

    private void load() {
        if (file == null || !Files.exists(file)) {
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            SlimefunData.parse(root); // susunannya harus terbaca utuh sebelum dipakai
            items = root.getAsJsonObject("items");
            types = root.getAsJsonObject("recipe_types");
            for (JsonElement el : root.getAsJsonArray("recipes")) {
                JsonObject r = el.getAsJsonObject();
                recipes.put(r.getAsJsonObject("output").get("id").getAsString(), r);
            }
            // [kartu-mob] sampai 1.43.0 resep semua Mob Data Card tersimpan di satu id umum ini
            items.remove(RecipeIndex.MOB_CARD_ID);
            recipes.remove(RecipeIndex.MOB_CARD_ID);
        } catch (IOException | RuntimeException e) {
            items = new JsonObject();
            types = new JsonObject();
            recipes.clear();
            try { // berkas rusak disimpan, tidak ditimpa
                Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
    }

    private void save() {
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(root()), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
        }
    }
}
