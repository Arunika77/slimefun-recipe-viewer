package id.arunika.sfrecipes.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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
    public boolean plannerUseTrackedChest = true;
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
    public boolean plannerHudVisible = true;
    public PlannerHudAnchor plannerHudAnchor = PlannerHudAnchor.TOP_LEFT;
    public PlannerHudMode plannerHudMode = PlannerHudMode.BOTH;
    public int plannerHudMaxSteps = 6;
    public int plannerHudMaxRaw = 6;
    public String activePlanKey = null;
    public int activePlanQty = 1;
    public Map<String, Integer> activePlanTargets = new LinkedHashMap<>();
    public List<String> activePlanCompleted = new ArrayList<>();
    public List<String> automatedItems = new ArrayList<>();
    public ViewerTheme theme = ViewerTheme.AUTO;
    public boolean keepSearchQuery = true;
    public int maxColumns = 9;
    public String activeAddonTab = "all";
    public List<String> bookmarks = new ArrayList<>();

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
                        loaded.theme = ViewerTheme.AUTO;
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
                    if (loaded.activePlanKey != null && loaded.activePlanKey.isBlank()) {
                        loaded.activePlanKey = null;
                    }
                    loaded.plannerHudMaxSteps = Math.max(1, Math.min(15, loaded.plannerHudMaxSteps));
                    loaded.plannerHudMaxRaw = Math.max(1, Math.min(15, loaded.plannerHudMaxRaw));
                    loaded.activePlanQty = Math.max(1, Math.min(9999, loaded.activePlanQty));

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
                    if (loaded.trackedChestServer != null && loaded.trackedChestServer.isBlank()) {
                        loaded.trackedChestServer = null;
                    }
                    if (loaded.trackedChestDim != null && loaded.trackedChestDim.isBlank()) {
                        loaded.trackedChestDim = null;
                    }
                    if (loaded.trackedChestLabel != null && loaded.trackedChestLabel.isBlank()) {
                        loaded.trackedChestLabel = null;
                    }
                    loaded.trackedChestLastSyncMs = Math.max(0L, loaded.trackedChestLastSyncMs);
                    Map<String, Integer> cleanChest = new LinkedHashMap<>();
                    if (loaded.trackedChestItems != null) {
                        for (Map.Entry<String, Integer> e : loaded.trackedChestItems.entrySet()) {
                            String ck = e.getKey();
                            Integer cv = e.getValue();
                            if (ck != null && !ck.isBlank() && cv != null && cv > 0) {
                                cleanChest.put(ck, cv);
                            }
                        }
                    }
                    loaded.trackedChestItems = cleanChest;
                    loaded.maxColumns = Math.max(2, Math.min(12, loaded.maxColumns));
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
