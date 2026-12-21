package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.TrackedChestEntry;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Tracks multiple player-chosen storage containers (Chest, Double Chest, Barrel, Ender Chest, Shulker Box)
 * per server and merges their cached item snapshots when computing Crafting Planner requirements.
 */
public final class TrackedChestState {
    private static volatile ChestTarget lastInteractedTarget;
    private static volatile long lastInteractedMs;
    private static volatile boolean colorCacheDirty = true;
    private static volatile ViewerConfig cachedColorConfig = null;
    private static volatile String cachedColorServer = null;
    private static volatile String cachedColorDim = null;
    private static volatile Map<Long, ChestColor> cachedPosColors = Map.of();
    private static volatile List<ColoredChestRenderTarget> cachedDimColoredList = List.of();

    public record ChestTarget(
            String serverId,
            String dimension,
            int x,
            int y,
            int z,
            boolean hasPair,
            int x2,
            int y2,
            int z2,
            String label
    ) {
        public static ChestTarget canonical(
                String serverId,
                String dimension,
                int x,
                int y,
                int z,
                Integer x2,
                Integer y2,
                Integer z2,
                String label
        ) {
            boolean paired = x2 != null && y2 != null && z2 != null && !(x == x2 && y == y2 && z == z2);
            if (!paired) {
                return new ChestTarget(serverId, dimension, x, y, z, false, 0, 0, 0, label);
            }
            if (compareCoords(x, y, z, x2, y2, z2) <= 0) {
                return new ChestTarget(serverId, dimension, x, y, z, true, x2, y2, z2, label);
            }
            return new ChestTarget(serverId, dimension, x2, y2, z2, true, x, y, z, label);
        }

        private static int compareCoords(int x1, int y1, int z1, int x2, int y2, int z2) {
            if (x1 != x2) {
                return Integer.compare(x1, x2);
            }
            if (y1 != y2) {
                return Integer.compare(y1, y2);
            }
            return Integer.compare(z1, z2);
        }

        private static boolean sameCoord(int ax, int ay, int az, int bx, int by, int bz) {
            return ax == bx && ay == by && az == bz;
        }

        public boolean matchesBlock(ChestTarget other) {
            if (other == null) {
                return false;
            }
            if (!Objects.equals(serverId, other.serverId) || !Objects.equals(dimension, other.dimension)) {
                return false;
            }
            if (sameCoord(x, y, z, other.x, other.y, other.z)) {
                return true;
            }
            if (other.hasPair && sameCoord(x, y, z, other.x2, other.y2, other.z2)) {
                return true;
            }
            if (hasPair && sameCoord(x2, y2, z2, other.x, other.y, other.z)) {
                return true;
            }
            return hasPair && other.hasPair && sameCoord(x2, y2, z2, other.x2, other.y2, other.z2);
        }

        public String coordsText() {
            return x + ", " + y + ", " + z;
        }

        public String shortCoords() {
            String coords = coordsText();
            return (label != null && !label.isBlank()) ? label + " (" + coords + ")" : coords;
        }

        public String displayNameWithDim() {
            String dim = formatDimShort(dimension);
            String lbl = (label != null && !label.isBlank()) ? label : "Chest";
            return dim.isEmpty() ? lbl : lbl + " [" + dim + "]";
        }
    }

    /**
     * Per-chest item contribution record used by Planner tooltips to identify which chest holds an item.
     */
    public record ChestItemContribution(TrackedChestEntry entry, ChestTarget target, int count) {
    }

    /**
     * Cached in-world colored container target (including both halves when paired).
     */
    public record ColoredChestRenderTarget(ChestTarget target, ChestColor color) {
    }

    public static void invalidateColorCache() {
        colorCacheDirty = true;
    }

    public static ChestColor getEntryColor(TrackedChestEntry entry) {
        return entry != null ? ChestColor.byId(entry.color) : null;
    }

    public static void setEntryColor(
            ViewerConfig cfg,
            TrackedChestEntry entry,
            ChestColor color,
            boolean save
    ) {
        if (cfg == null || entry == null) {
            return;
        }
        entry.color = color != null ? color.id() : null;
        invalidateColorCache();
        PlannerState.markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    private TrackedChestState() {
    }

    public static boolean isStorageBlock(Block block) {
        return block instanceof AbstractChestBlock<?>
                || block instanceof BarrelBlock
                || block instanceof ShulkerBoxBlock;
    }

    public static boolean isStorageMenu(AbstractContainerMenu menu) {
        return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu;
    }

    public static String resolveServerId(Minecraft client) {
        if (client != null && client.getCurrentServer() != null
                && client.getCurrentServer().ip != null
                && !client.getCurrentServer().ip.isBlank()) {
            return client.getCurrentServer().ip;
        }
        return "local";
    }

    public static ChestTarget fromWorldBlock(Minecraft client, Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (!isStorageBlock(state.getBlock())) {
            return null;
        }
        String srv = resolveServerId(client);
        String dim = level.dimension().identifier().toString();
        if (state.getBlock() instanceof ChestBlock
                && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            return ChestTarget.canonical(srv, dim, pos.getX(), pos.getY(), pos.getZ(),
                    other.getX(), other.getY(), other.getZ(), "Double Chest");
        }
        return ChestTarget.canonical(srv, dim, pos.getX(), pos.getY(), pos.getZ(),
                null, null, null, state.getBlock().getName().getString());
    }

    public static void recordBlockInteract(
            Minecraft client,
            Player player,
            Level level,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (level == null || !level.isClientSide() || hit == null) {
            return;
        }
        if (player != null && player.isShiftKeyDown() && !player.getItemInHand(hand).isEmpty()) {
            return;
        }
        ChestTarget target = fromWorldBlock(client, level, hit.getBlockPos());
        if (target != null) {
            lastInteractedTarget = target;
            lastInteractedMs = System.currentTimeMillis();
        }
    }

    public static ChestTarget consumeRecentInteract(Minecraft client, long maxAgeMs) {
        ChestTarget t = lastInteractedTarget;
        long ts = lastInteractedMs;
        if (t == null) {
            return null;
        }
        if ((System.currentTimeMillis() - ts) > maxAgeMs) {
            lastInteractedTarget = null;
            return null;
        }
        if (!Objects.equals(t.serverId(), resolveServerId(client))) {
            return null;
        }
        if (client != null && client.level != null
                && !Objects.equals(t.dimension(), client.level.dimension().identifier().toString())) {
            return null;
        }
        lastInteractedTarget = null;
        lastInteractedMs = 0L;
        return t;
    }

    public static ChestTarget targetFromEntry(TrackedChestEntry entry) {
        if (entry == null || entry.dimension == null || entry.dimension.isBlank()) {
            return null;
        }
        return ChestTarget.canonical(
                entry.serverId,
                entry.dimension,
                entry.x,
                entry.y,
                entry.z,
                entry.hasPair ? entry.x2 : null,
                entry.hasPair ? entry.y2 : null,
                entry.hasPair ? entry.z2 : null,
                entry.label
        );
    }

    public static List<TrackedChestEntry> entries(ViewerConfig cfg) {
        if (cfg == null || cfg.trackedChests == null) {
            return List.of();
        }
        return cfg.trackedChests;
    }

    public static boolean matchesServer(TrackedChestEntry entry, String currentServerId) {
        if (entry == null || entry.dimension == null || entry.dimension.isBlank()) {
            return false;
        }
        return entry.serverId == null
                || currentServerId == null
                || entry.serverId.equals(currentServerId);
    }

    public static List<TrackedChestEntry> entriesForServer(ViewerConfig cfg, String currentServerId) {
        List<TrackedChestEntry> all = entries(cfg);
        if (all.isEmpty()) {
            return List.of();
        }
        List<TrackedChestEntry> out = new ArrayList<>();
        for (TrackedChestEntry entry : all) {
            if (matchesServer(entry, currentServerId)) {
                out.add(entry);
            }
        }
        return out;
    }

    public static boolean hasTrackedChest(ViewerConfig cfg) {
        return !entries(cfg).isEmpty();
    }

    public static boolean hasTrackedChest(ViewerConfig cfg, String currentServerId) {
        return !entriesForServer(cfg, currentServerId).isEmpty();
    }

    public static int activeChestCount(ViewerConfig cfg, String currentServerId) {
        if (cfg == null || !cfg.plannerUseTrackedChest) {
            return 0;
        }
        int count = 0;
        for (TrackedChestEntry entry : entriesForServer(cfg, currentServerId)) {
            if (entry.enabled) {
                count++;
            }
        }
        return count;
    }

    public static TrackedChestEntry findMatchingEntry(ViewerConfig cfg, ChestTarget target) {
        if (cfg == null || cfg.trackedChests == null || target == null) {
            return null;
        }
        for (TrackedChestEntry entry : cfg.trackedChests) {
            ChestTarget candidate = targetFromEntry(entry);
            if (candidate != null && candidate.matchesBlock(target)) {
                return entry;
            }
        }
        return null;
    }

    public static boolean matchesConfigured(ViewerConfig cfg, ChestTarget target) {
        return findMatchingEntry(cfg, target) != null;
    }

    private static void applyTargetGeometry(TrackedChestEntry entry, ChestTarget target) {
        entry.serverId = target.serverId();
        entry.dimension = target.dimension();
        entry.x = target.x();
        entry.y = target.y();
        entry.z = target.z();
        entry.hasPair = target.hasPair();
        entry.x2 = target.x2();
        entry.y2 = target.y2();
        entry.z2 = target.z2();
        entry.label = target.label();
    }

    /**
     * Adds a tracked chest or updates an existing matching chest's canonical geometry
     * (for example, upgrading a single chest to a double chest without losing cached items).
     */
    public static TrackedChestEntry addOrUpdateTarget(
            ViewerConfig cfg,
            ChestTarget target,
            boolean clearItemsIfNewOrReset,
            boolean save
    ) {
        if (cfg == null || target == null) {
            return null;
        }
        if (cfg.trackedChests == null) {
            cfg.trackedChests = new ArrayList<>();
        }
        TrackedChestEntry existing = findMatchingEntry(cfg, target);
        if (existing != null) {
            applyTargetGeometry(existing, target);
            existing.enabled = true;
            if (clearItemsIfNewOrReset) {
                if (existing.items == null) {
                    existing.items = new LinkedHashMap<>();
                } else {
                    existing.items.clear();
                }
                existing.lastSyncMs = 0L;
            }
            cfg.plannerUseTrackedChest = true;
            invalidateColorCache();
            PlannerState.markDirty();
            if (save) {
                cfg.saveDefault();
            }
            return existing;
        }
        TrackedChestEntry created = new TrackedChestEntry();
        applyTargetGeometry(created, target);
        created.enabled = true;
        created.lastSyncMs = 0L;
        created.items = new LinkedHashMap<>();
        cfg.trackedChests.add(created);
        cfg.plannerUseTrackedChest = true;
        invalidateColorCache();
        PlannerState.markDirty();
        if (save) {
            cfg.saveDefault();
        }
        return created;
    }

    public static boolean removeTarget(ViewerConfig cfg, ChestTarget target, boolean save) {
        if (cfg == null || cfg.trackedChests == null || target == null) {
            return false;
        }
        boolean removed = cfg.trackedChests.removeIf(e -> {
            ChestTarget t = targetFromEntry(e);
            return t != null && t.matchesBlock(target);
        });
        if (removed) {
            invalidateColorCache();
            PlannerState.markDirty();
            if (save) {
                cfg.saveDefault();
            }
        }
        return removed;
    }

    public static boolean removeEntry(ViewerConfig cfg, TrackedChestEntry targetEntry, boolean save) {
        if (cfg == null || cfg.trackedChests == null || targetEntry == null) {
            return false;
        }
        boolean removed = cfg.trackedChests.removeIf(e -> e == targetEntry);
        if (!removed) {
            ChestTarget target = targetFromEntry(targetEntry);
            return target != null && removeTarget(cfg, target, save);
        }
        invalidateColorCache();
        PlannerState.markDirty();
        if (save) {
            cfg.saveDefault();
        }
        return true;
    }

    public static boolean toggleEntryEnabled(ViewerConfig cfg, TrackedChestEntry entry, boolean save) {
        if (cfg == null || entry == null) {
            return false;
        }
        entry.enabled = !entry.enabled;
        invalidateColorCache();
        PlannerState.markDirty();
        if (save) {
            cfg.saveDefault();
        }
        return entry.enabled;
    }

    public static void clearAllTrackedChests(ViewerConfig cfg, String serverId, boolean save) {
        if (cfg == null || cfg.trackedChests == null || cfg.trackedChests.isEmpty()) {
            return;
        }
        boolean changed;
        if (serverId == null) {
            changed = !cfg.trackedChests.isEmpty();
            cfg.trackedChests.clear();
        } else {
            changed = cfg.trackedChests.removeIf(e -> matchesServer(e, serverId));
        }
        if (changed) {
            invalidateColorCache();
            PlannerState.markDirty();
            if (save) {
                cfg.saveDefault();
            }
        }
    }

    public static boolean updateCachedItems(
            ViewerConfig cfg,
            ChestTarget target,
            Map<String, Integer> scanned,
            long nowMs,
            boolean save
    ) {
        if (cfg == null || target == null) {
            return false;
        }
        TrackedChestEntry entry = findMatchingEntry(cfg, target);
        if (entry == null) {
            return false;
        }
        if (!entry.hasPair && target.hasPair()) {
            applyTargetGeometry(entry, target);
            invalidateColorCache();
        }
        Map<String, Integer> next = new LinkedHashMap<>();
        if (scanned != null) {
            for (Map.Entry<String, Integer> e : scanned.entrySet()) {
                String k = e.getKey();
                Integer v = e.getValue();
                if (k != null && !k.isBlank() && v != null && v > 0) {
                    next.put(k, v);
                }
            }
        }
        boolean changed = entry.lastSyncMs == 0L || !Objects.equals(entry.items, next);
        entry.items = next;
        entry.lastSyncMs = Math.max(1L, nowMs);
        if (changed) {
            PlannerState.markDirty();
        }
        if (save) {
            cfg.saveDefault();
        }
        return changed;
    }

    /** [automake-slot] Catat slot kosong peti yang sedang terbuka; panggil sebelum {@link #updateCachedItems}. */
    public static void recordFreeSlots(ViewerConfig cfg, ChestTarget target, AbstractContainerMenu menu, Inventory playerInv) {
        TrackedChestEntry entry = findMatchingEntry(cfg, target);
        if (entry != null) {
            entry.freeSlots = (int) menu.slots.stream()
                    .filter(s -> s.container != playerInv && !s.hasItem()).count();
        }
    }

    public static Map<String, Integer> scanContainerMenu(
            AbstractContainerMenu menu,
            Inventory playerInv,
            SlimefunStackFactory stackFactory
    ) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (menu == null || stackFactory == null) {
            return counts;
        }
        for (Slot slot : menu.slots) {
            if (slot == null || slot.container == playerInv || !slot.hasItem()) {
                continue;
            }
            ItemStack st = slot.getItem();
            if (st.isEmpty()) {
                continue;
            }
            String key = stackFactory.identifyIngredient(st);
            if (key != null) {
                counts.merge(key, st.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    public static Map<String, Integer> getActiveCachedItems(Minecraft client, ViewerConfig cfg) {
        return getActiveCachedItems(cfg, resolveServerId(client));
    }

    public static Map<String, Integer> getActiveCachedItems(ViewerConfig cfg, String currentServerId) {
        if (cfg == null || !cfg.plannerUseTrackedChest) {
            return null;
        }
        Map<String, Integer> merged = null;
        for (TrackedChestEntry entry : entriesForServer(cfg, currentServerId)) {
            if (!entry.enabled || entry.items == null || entry.items.isEmpty()) {
                continue;
            }
            if (merged == null) {
                merged = new LinkedHashMap<>();
            }
            for (Map.Entry<String, Integer> e : entry.items.entrySet()) {
                String k = e.getKey();
                Integer v = e.getValue();
                if (k != null && !k.isBlank() && v != null && v > 0) {
                    merged.merge(k, v, Integer::sum);
                }
            }
        }
        return merged;
    }

    public static int getActiveCount(ViewerConfig cfg, String currentServerId, String key) {
        if (key == null || key.isBlank() || cfg == null || !cfg.plannerUseTrackedChest) {
            return 0;
        }
        long sum = 0L;
        for (TrackedChestEntry entry : entriesForServer(cfg, currentServerId)) {
            if (!entry.enabled || entry.items == null) {
                continue;
            }
            int v = entry.items.getOrDefault(key, 0);
            if (v > 0) {
                sum += v;
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    public static List<ChestItemContribution> getItemContributions(
            ViewerConfig cfg,
            String currentServerId,
            String key
    ) {
        if (key == null || key.isBlank() || cfg == null || !cfg.plannerUseTrackedChest) {
            return List.of();
        }
        List<ChestItemContribution> out = new ArrayList<>();
        for (TrackedChestEntry entry : entriesForServer(cfg, currentServerId)) {
            if (!entry.enabled || entry.items == null) {
                continue;
            }
            int v = entry.items.getOrDefault(key, 0);
            if (v > 0) {
                ChestTarget t = targetFromEntry(entry);
                if (t != null) {
                    out.add(new ChestItemContribution(entry, t, v));
                }
            }
        }
        out.sort(Comparator.comparingInt(ChestItemContribution::count).reversed());
        return out;
    }

    /**
     * Returns distinct ChestColors assigned to active chests containing {@code key},
     * ordered by descending stack count.
     */
    public static List<ChestColor> getItemColors(ViewerConfig cfg, String currentServerId, String key) {
        List<ChestItemContribution> contribs = getItemContributions(cfg, currentServerId, key);
        if (contribs.isEmpty()) {
            return List.of();
        }
        Set<ChestColor> unique = new LinkedHashSet<>();
        for (ChestItemContribution c : contribs) {
            ChestColor col = getEntryColor(c.entry());
            if (col != null) {
                unique.add(col);
            }
        }
        return unique.isEmpty() ? List.of() : List.copyOf(unique);
    }

    private static void ensureRenderColorCache(ViewerConfig cfg, String serverId, String dim) {
        if (!colorCacheDirty
                && cachedColorConfig == cfg
                && Objects.equals(cachedColorServer, serverId)
                && Objects.equals(cachedColorDim, dim)) {
            return;
        }
        Map<Long, ChestColor> posMap = new HashMap<>();
        List<ColoredChestRenderTarget> targets = new ArrayList<>();
        if (cfg != null && dim != null) {
            for (TrackedChestEntry e : entriesForServer(cfg, serverId)) {
                ChestColor col = getEntryColor(e);
                if (col == null || !dim.equals(e.dimension)) {
                    continue;
                }
                ChestTarget t = targetFromEntry(e);
                if (t == null) {
                    continue;
                }
                posMap.put(BlockPos.asLong(t.x(), t.y(), t.z()), col);
                if (t.hasPair()) {
                    posMap.put(BlockPos.asLong(t.x2(), t.y2(), t.z2()), col);
                }
                targets.add(new ColoredChestRenderTarget(t, col));
            }
        }
        cachedPosColors = posMap;
        cachedDimColoredList = targets;
        cachedColorConfig = cfg;
        cachedColorServer = serverId;
        cachedColorDim = dim;
        colorCacheDirty = false;
    }

    /**
     * Pure lookup used by tests and renderers to resolve a block coordinate's assigned chest color.
     */
    public static ChestColor getRenderColor(
            ViewerConfig cfg,
            String serverId,
            String dim,
            int x,
            int y,
            int z
    ) {
        if (cfg == null || dim == null) {
            return null;
        }
        ensureRenderColorCache(cfg, serverId, dim);
        return cachedPosColors.get(BlockPos.asLong(x, y, z));
    }

    /**
     * Fast hot-path lookup used during in-world Chest/Shulker rendering.
     */
    public static ChestColor getRenderColorForBlock(Minecraft client, BlockPos pos) {
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        if (cfg == null || client == null || client.level == null || pos == null) {
            return null;
        }
        String srv = resolveServerId(client);
        String dim = client.level.dimension().identifier().toString();
        ensureRenderColorCache(cfg, srv, dim);
        if (cachedPosColors.isEmpty()) {
            return null;
        }
        return cachedPosColors.get(pos.asLong());
    }

    public static List<ColoredChestRenderTarget> getColoredEntriesForDimension(Minecraft client, ViewerConfig cfg) {
        if (cfg == null || client == null || client.level == null) {
            return List.of();
        }
        String srv = resolveServerId(client);
        String dim = client.level.dimension().identifier().toString();
        ensureRenderColorCache(cfg, srv, dim);
        return cachedDimColoredList;
    }

    public static int totalItemCount(TrackedChestEntry entry) {
        if (entry == null || entry.items == null || entry.items.isEmpty()) {
            return 0;
        }
        long sum = 0L;
        for (int v : entry.items.values()) {
            if (v > 0) {
                sum += v;
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    public static int distinctTypeCount(TrackedChestEntry entry) {
        return (entry != null && entry.items != null) ? entry.items.size() : 0;
    }

    public static int totalItemCount(ViewerConfig cfg, String currentServerId) {
        if (cfg == null) {
            return 0;
        }
        long sum = 0L;
        for (TrackedChestEntry entry : entriesForServer(cfg, currentServerId)) {
            if (!cfg.plannerUseTrackedChest || entry.enabled) {
                sum += totalItemCount(entry);
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    public static int distinctTypeCount(ViewerConfig cfg, String currentServerId) {
        Map<String, Integer> merged = getActiveCachedItems(cfg, currentServerId);
        return merged != null ? merged.size() : 0;
    }

    public static long latestSyncMs(ViewerConfig cfg, String currentServerId) {
        long latest = 0L;
        for (TrackedChestEntry entry : entriesForServer(cfg, currentServerId)) {
            if (entry.lastSyncMs > latest) {
                latest = entry.lastSyncMs;
            }
        }
        return latest;
    }

    public static List<Map.Entry<String, Integer>> topItems(TrackedChestEntry entry, int limit) {
        if (entry == null || entry.items == null || entry.items.isEmpty() || limit <= 0) {
            return List.of();
        }
        return entry.items.entrySet().stream()
                .filter(e -> e.getValue() != null && e.getValue() > 0)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .toList();
    }

    public static String formatDimShort(String dimId) {
        if (dimId == null || dimId.isBlank()) {
            return "";
        }
        return switch (dimId) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "End";
            default -> {
                int colon = dimId.indexOf(':');
                yield colon >= 0 && colon + 1 < dimId.length() ? dimId.substring(colon + 1) : dimId;
            }
        };
    }

    public static String formatShortListSummary(ViewerConfig cfg, String currentServerId, int maxShown) {
        List<TrackedChestEntry> list = entriesForServer(cfg, currentServerId);
        if (list.isEmpty()) {
            return "None";
        }
        StringBuilder sb = new StringBuilder();
        int shown = Math.min(list.size(), Math.max(1, maxShown));
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            TrackedChestEntry e = list.get(i);
            ChestTarget t = targetFromEntry(e);
            sb.append(t != null ? t.shortCoords() : (e.x + ", " + e.y + ", " + e.z));
            if (!e.enabled) {
                sb.append(" [Paused]");
            }
        }
        if (list.size() > shown) {
            sb.append(" (+").append(list.size() - shown).append(" more)");
        }
        return sb.toString();
    }

    public static String formatRelativeSyncAge(long lastSyncMs, long nowMs) {
        if (lastSyncMs <= 0L) {
            return "Never (open chest)";
        }
        long sec = Math.max(0L, (nowMs - lastSyncMs) / 1000L);
        if (sec < 5L) {
            return "just now";
        }
        if (sec < 60L) {
            return sec + "s ago";
        }
        long min = sec / 60L;
        if (min < 60L) {
            return min + "m ago";
        }
        long hr = min / 60L;
        return hr + "h ago";
    }
}
