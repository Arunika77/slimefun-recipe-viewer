package id.arunika.sfrecipes.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.ui.InventoryEffectsMode;
import id.arunika.sfrecipes.ui.PlannerHudAnchor;
import id.arunika.sfrecipes.ui.PlannerHudMode;
import id.arunika.sfrecipes.ui.ViewerTheme;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persistent configuration and JEI-style bookmarks stored in config/slimefun-recipe-viewer.json.
 */
public final class ViewerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "slimefun-recipe-viewer.json";

    public boolean overlayVisible = true;
    public boolean transparentOverlay = true;
    public InventoryEffectsMode inventoryEffects = InventoryEffectsMode.COMPACT_NO_BG;
    public boolean plannerSubtractInventory = true;
    public boolean plannerAutoChecklist = true;
    /** [planner-vanilla] vanilla ingredients may be made in Slimefun machines, chosen per item */
    public boolean plannerVanillaRecipes = true;
    public boolean plannerUseTrackedChest = true;
    public List<TrackedChestEntry> trackedChests = new ArrayList<>();
    // Legacy single-chest fields kept for automatic one-time config migration.
    public String trackedChestServer = null;
    public String trackedChestDim = null;
    public int trackedChestX = 0;
    public int trackedChestY = 0;
    public int trackedChestZ = 0;
    public boolean trackedChestHasPair = false;
    public int trackedChestX2 = 0;
    public int trackedChestY2 = 0;
    public int trackedChestZ2 = 0;
    public String trackedChestLabel = null;
    public long trackedChestLastSyncMs = 0L;
    public Map<String, Integer> trackedChestItems = new LinkedHashMap<>();

    /**
     * Persistent snapshot entry for one tracked storage container (Chest, Double Chest, Barrel, Shulker).
     */
    public static final class TrackedChestEntry {
        public String serverId = null;
        public String dimension = null;
        public int x = 0;
        public int y = 0;
        public int z = 0;
        public boolean hasPair = false;
        public int x2 = 0;
        public int y2 = 0;
        public int z2 = 0;
        public String label = null;
        public String color = null;
        public boolean enabled = true;
        public long lastSyncMs = 0L;
        public Map<String, Integer> items = new LinkedHashMap<>();
        // [automake] peti ini boleh dipakai AutoMake untuk menaruh barang saat inventori penuh
        public boolean buffer = false;
        /** [automake-slot] Slot kosong saat terakhir dibuka, -1 kalau belum pernah dihitung. */
        public int freeSlots = -1;
    }

    /**
     * [automake] Blok yang ditandai untuk AutoMake: Fast Machine ("machine") atau Fluffy Barrel ("barrel").
     */
    public static final class StationEntry {
        public String serverId = null;
        public String dimension = null;
        public int x = 0;
        public int y = 0;
        public int z = 0;
        public String kind = null;
        /** Mesin: jenis resep (mis. SMELTERY). Barrel: id item yang tersimpan, null kalau kosong. */
        public String type = null;
        /** Hanya barrel: jumlah isi saat terakhir dibuka. */
        public int stored = 0;
        public long lastSyncMs = 0L;
        /** [automake-barrel] Angka status dan isi slot hasil saat terakhir dibaca, lihat AutoMakeMath.hiddenPush. */
        public int seenStatus = -1;
        public int seenOut = 0;
        public int hiddenPush = 0;
        /** [automake-grid] Hanya Network Grid: isi network saat terakhir dibaca. */
        public Map<String, Integer> items = new LinkedHashMap<>();
    }

    public List<StationEntry> autoMakeStations = new ArrayList<>();
    /** [automake] Jeda antar aksi besar (buka blok, pilih resep, klik craft), dalam tick. */
    public int autoMakeActionDelay = 20;
    /** [automake] Jeda antar pindah barang di dalam satu menu, dalam tick. */
    public int autoMakeMoveDelay = 4;
    /** [automake-jalan] Jarak terjauh (blok) yang boleh didatangi dengan berjalan, 0 = tetap di tempat. */
    public int autoMakeWalkRange = 32;

    /**
     * Persistent area marker for a Slimefun Industrial Miner / Advanced Industrial Miner footprint.
     */
    public static final class MinerAreaEntry {
        public String serverId = null;
        public String dimension = null;
        public int x = 0;
        public int y = 0;
        public int z = 0;
        public int radius = 5;
        public boolean completed = false;
        public long createdAtMs = 0L;
        public long completedAtMs = 0L;
        public int oresMined = -1;
    }

    public boolean minerAreaOverlayEnabled = true;
    public boolean minerNextSuggestionEnabled = true;
    public boolean minerHudVisible = true;
    public int minerDefaultRadius = 5;
    public List<MinerAreaEntry> minerAreas = new ArrayList<>();
    public boolean plannerHudVisible = true;
    public PlannerHudAnchor plannerHudAnchor = PlannerHudAnchor.TOP_LEFT;
    public PlannerHudMode plannerHudMode = PlannerHudMode.BOTH;
    public int plannerHudMaxSteps = 6;
    public int plannerHudMaxRaw = 6;
    /** [hud-resep-pin] Resep yang disematkan ke HUD; jumlah dihitung dalam item hasil. */
    public String pinnedRecipeItem = null;
    public String pinnedRecipeId = null;
    public int pinnedRecipeQty = 1;
    public String activePlanKey = null;
    public int activePlanQty = 1;
    public Map<String, Integer> activePlanTargets = new LinkedHashMap<>();
    public List<String> activePlanCompleted = new ArrayList<>();
    public List<String> automatedItems = new ArrayList<>();
    public Map<String, String> preferredRecipes = new LinkedHashMap<>();
    public ViewerTheme theme = ViewerTheme.VANILLA;
    public boolean keepSearchQuery = true;
    /** [isi-mesin] Label isi di mesin yang pernah dibuka, sampai jarak sekian blok. */
    public boolean machineLabels = true;
    public int machineLabelRange = 20;
    /** [resep-guide] Simpan resep baru dari Slimefun Guide yang dibuka pemain. */
    public boolean learnFromGuide = true;
    /** [wiki-bahasa] "auto" mengikuti bahasa Minecraft, "id", atau "en". */
    public String wikiLanguage = "auto";
    public int maxColumns = 9;
    public String activeAddonTab = "all";
    public List<String> bookmarks = new ArrayList<>();

    public static Path learnedPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("slimefun-recipe-viewer-guide.json");
    }

    /** [isi-mesin] Berkas sendiri: ditulis tiap mesin ditutup, dan isinya bisa ratusan mesin. */
    public static Path machinesPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("slimefun-recipe-viewer-machines.json");
    }

    public static Path defaultPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    public static ViewerConfig loadDefault() {
        return load(defaultPath());
    }

    public static ViewerConfig load(Path path) {
        if (path != null && Files.exists(path)) {
            try {
                String raw = Files.readString(path, StandardCharsets.UTF_8);
                ViewerConfig loaded = GSON.fromJson(raw, ViewerConfig.class);
                if (loaded != null) {
                    if (loaded.theme == null) {
                        loaded.theme = ViewerTheme.VANILLA;
                    }
                    if (loaded.inventoryEffects == null) {
                        loaded.inventoryEffects = InventoryEffectsMode.COMPACT_NO_BG;
                    }
                    if (loaded.plannerHudAnchor == null) {
                        loaded.plannerHudAnchor = PlannerHudAnchor.TOP_LEFT;
                    }
                    if (loaded.plannerHudMode == null) {
                        loaded.plannerHudMode = PlannerHudMode.BOTH;
                    }
                    if (loaded.activePlanCompleted == null) {
                        loaded.activePlanCompleted = new ArrayList<>();
                    }
                    if (loaded.automatedItems == null) {
                        loaded.automatedItems = new ArrayList<>();
                    }
                    Map<String, String> cleanPreferred = new LinkedHashMap<>();
                    if (loaded.preferredRecipes != null) {
                        for (Map.Entry<String, String> e : loaded.preferredRecipes.entrySet()) {
                            String pk = e.getKey();
                            String pv = e.getValue();
                            if (pk != null && !pk.isBlank() && pv != null && !pv.isBlank()) {
                                cleanPreferred.put(pk, pv);
                            }
                        }
                    }
                    loaded.preferredRecipes = cleanPreferred;
                    if (loaded.activePlanKey != null && loaded.activePlanKey.isBlank()) {
                        loaded.activePlanKey = null;
                    }
                    loaded.plannerHudMaxSteps = Math.max(1, Math.min(15, loaded.plannerHudMaxSteps));
                    loaded.plannerHudMaxRaw = Math.max(1, Math.min(15, loaded.plannerHudMaxRaw));
                    loaded.activePlanQty = Math.max(1, Math.min(9999, loaded.activePlanQty));
                    loaded.pinnedRecipeQty = Math.max(1, Math.min(9999, loaded.pinnedRecipeQty));

                    Map<String, Integer> cleanTargets = new LinkedHashMap<>();
                    if (loaded.activePlanTargets != null) {
                        for (Map.Entry<String, Integer> e : loaded.activePlanTargets.entrySet()) {
                            String tk = e.getKey();
                            Integer tv = e.getValue();
                            if (tk != null && !tk.isBlank() && tv != null) {
                                cleanTargets.put(tk, Math.max(1, Math.min(9999, tv)));
                            }
                        }
                    }
                    if (cleanTargets.isEmpty() && loaded.activePlanKey != null) {
                        cleanTargets.put(loaded.activePlanKey, loaded.activePlanQty);
                    }
                    loaded.activePlanTargets = cleanTargets;
                    if (!cleanTargets.isEmpty()) {
                        Map.Entry<String, Integer> first = cleanTargets.entrySet().iterator().next();
                        loaded.activePlanKey = first.getKey();
                        loaded.activePlanQty = first.getValue();
                    }
                    if (loaded.activeAddonTab == null || loaded.activeAddonTab.isBlank()) {
                        loaded.activeAddonTab = "all";
                    }
                    if (loaded.bookmarks == null) {
                        loaded.bookmarks = new ArrayList<>();
                    }
                    List<TrackedChestEntry> cleanChests = new ArrayList<>();
                    if (loaded.trackedChests != null) {
                        for (TrackedChestEntry rawEntry : loaded.trackedChests) {
                            TrackedChestEntry sanitized = sanitizeChestEntry(rawEntry);
                            if (sanitized != null) {
                                cleanChests.add(sanitized);
                            }
                        }
                    }
                    if (cleanChests.isEmpty() && loaded.trackedChestDim != null && !loaded.trackedChestDim.isBlank()) {
                        TrackedChestEntry migrated = new TrackedChestEntry();
                        migrated.serverId = trimToNull(loaded.trackedChestServer);
                        migrated.dimension = loaded.trackedChestDim.trim();
                        migrated.x = loaded.trackedChestX;
                        migrated.y = loaded.trackedChestY;
                        migrated.z = loaded.trackedChestZ;
                        migrated.hasPair = loaded.trackedChestHasPair;
                        migrated.x2 = loaded.trackedChestX2;
                        migrated.y2 = loaded.trackedChestY2;
                        migrated.z2 = loaded.trackedChestZ2;
                        migrated.label = trimToNull(loaded.trackedChestLabel);
                        migrated.enabled = true;
                        migrated.lastSyncMs = Math.max(0L, loaded.trackedChestLastSyncMs);
                        migrated.items = sanitizeItemCounts(loaded.trackedChestItems);
                        cleanChests.add(migrated);
                    }
                    loaded.trackedChests = cleanChests;
                    // Clear migrated legacy fields so future saves remain compact.
                    loaded.trackedChestServer = null;
                    loaded.trackedChestDim = null;
                    loaded.trackedChestX = 0;
                    loaded.trackedChestY = 0;
                    loaded.trackedChestZ = 0;
                    loaded.trackedChestHasPair = false;
                    loaded.trackedChestX2 = 0;
                    loaded.trackedChestY2 = 0;
                    loaded.trackedChestZ2 = 0;
                    loaded.trackedChestLabel = null;
                    loaded.trackedChestLastSyncMs = 0L;
                    loaded.trackedChestItems = new LinkedHashMap<>();
                    loaded.maxColumns = Math.max(2, Math.min(12, loaded.maxColumns));
                    loaded.minerDefaultRadius = (loaded.minerDefaultRadius == 3) ? 3 : 5;
                    List<MinerAreaEntry> cleanMiners = new ArrayList<>();
                    if (loaded.minerAreas != null) {
                        for (MinerAreaEntry rawMiner : loaded.minerAreas) {
                            MinerAreaEntry sanitizedMiner = sanitizeMinerEntry(rawMiner);
                            if (sanitizedMiner != null) {
                                cleanMiners.add(sanitizedMiner);
                            }
                        }
                    }
                    loaded.minerAreas = cleanMiners;
                    List<StationEntry> cleanStations = new ArrayList<>();
                    if (loaded.autoMakeStations != null) {
                        for (StationEntry st : loaded.autoMakeStations) {
                            if (st != null && st.dimension != null && !st.dimension.isBlank()
                                    && ("barrel".equals(st.kind) || "grid".equals(st.kind) || ("machine".equals(st.kind) && st.type != null))) {
                                st.stored = Math.max(0, st.stored);
                                st.items = sanitizeItemCounts(st.items);
                                cleanStations.add(st);
                            }
                        }
                    }
                    loaded.autoMakeStations = cleanStations;
                    loaded.autoMakeActionDelay = Math.max(2, Math.min(200, loaded.autoMakeActionDelay));
                    loaded.autoMakeMoveDelay = Math.max(1, Math.min(40, loaded.autoMakeMoveDelay));
                    loaded.autoMakeWalkRange = Math.max(0, Math.min(64, loaded.autoMakeWalkRange));
                    loaded.machineLabelRange = Math.max(4, Math.min(64, loaded.machineLabelRange));
                    return loaded;
                }
            } catch (Exception ignored) {
                // Fall back to defaults on corrupt config file
            }
        }
        ViewerConfig def = new ViewerConfig();
        def.save(path);
        return def;
    }

    private static TrackedChestEntry sanitizeChestEntry(TrackedChestEntry raw) {
        if (raw == null || raw.dimension == null || raw.dimension.isBlank()) {
            return null;
        }
        TrackedChestEntry clean = new TrackedChestEntry();
        clean.serverId = trimToNull(raw.serverId);
        clean.dimension = raw.dimension.trim();
        clean.x = raw.x;
        clean.y = raw.y;
        clean.z = raw.z;
        clean.hasPair = raw.hasPair && !(raw.x == raw.x2 && raw.y == raw.y2 && raw.z == raw.z2);
        clean.x2 = clean.hasPair ? raw.x2 : 0;
        clean.y2 = clean.hasPair ? raw.y2 : 0;
        clean.z2 = clean.hasPair ? raw.z2 : 0;
        clean.label = trimToNull(raw.label);
        ChestColor parsedColor = ChestColor.byId(raw.color);
        clean.color = parsedColor != null ? parsedColor.id() : null;
        clean.enabled = raw.enabled;
        clean.buffer = raw.buffer;
        clean.freeSlots = Math.max(-1, Math.min(54, raw.freeSlots));
        clean.lastSyncMs = Math.max(0L, raw.lastSyncMs);
        clean.items = sanitizeItemCounts(raw.items);
        return clean;
    }

    private static MinerAreaEntry sanitizeMinerEntry(MinerAreaEntry raw) {
        if (raw == null || raw.dimension == null || raw.dimension.isBlank()) {
            return null;
        }
        MinerAreaEntry clean = new MinerAreaEntry();
        clean.serverId = trimToNull(raw.serverId);
        clean.dimension = raw.dimension.trim();
        clean.x = raw.x;
        clean.y = raw.y;
        clean.z = raw.z;
        clean.radius = Math.max(1, Math.min(16, raw.radius <= 0 ? 5 : raw.radius));
        clean.completed = raw.completed;
        clean.createdAtMs = Math.max(0L, raw.createdAtMs);
        clean.completedAtMs = Math.max(0L, raw.completedAtMs);
        clean.oresMined = Math.max(-1, raw.oresMined);
        return clean;
    }

    private static Map<String, Integer> sanitizeItemCounts(Map<String, Integer> raw) {
        Map<String, Integer> clean = new LinkedHashMap<>();
        if (raw != null) {
            for (Map.Entry<String, Integer> e : raw.entrySet()) {
                String k = e.getKey();
                Integer v = e.getValue();
                if (k != null && !k.isBlank() && v != null && v > 0) {
                    clean.put(k, v);
                }
            }
        }
        return clean;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public void saveDefault() {
        save(defaultPath());
    }

    public void save(Path path) {
        if (path == null) {
            return;
        }
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public boolean isBookmarked(String key) {
        return key != null && bookmarks.contains(key);
    }

    public boolean toggleBookmark(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        if (bookmarks.contains(key)) {
            bookmarks.remove(key);
            saveDefault();
            return false;
        }
        bookmarks.add(key);
        saveDefault();
        return true;
    }
}
