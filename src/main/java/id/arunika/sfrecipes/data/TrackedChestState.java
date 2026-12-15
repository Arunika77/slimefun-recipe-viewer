package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.config.ViewerConfig;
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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Tracks a player-chosen storage container (Chest, Double Chest, Barrel, Ender Chest, Shulker Box)
 * on the current server/world and maintains a cached item snapshot synced whenever that chest is opened.
 */
public final class TrackedChestState {
    private static volatile ChestTarget lastInteractedTarget;
    private static volatile long lastInteractedMs;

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

        public String shortCoords() {
            String coords = x + ", " + y + ", " + z;
            return (label != null && !label.isBlank()) ? label + " (" + coords + ")" : coords;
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

    public static boolean hasTrackedChest(ViewerConfig cfg) {
        return cfg != null && cfg.trackedChestDim != null && !cfg.trackedChestDim.isBlank();
    }

    public static ChestTarget configuredTarget(ViewerConfig cfg) {
        if (!hasTrackedChest(cfg)) {
            return null;
        }
        return new ChestTarget(
                cfg.trackedChestServer,
                cfg.trackedChestDim,
                cfg.trackedChestX,
                cfg.trackedChestY,
                cfg.trackedChestZ,
                cfg.trackedChestHasPair,
                cfg.trackedChestX2,
                cfg.trackedChestY2,
                cfg.trackedChestZ2,
                cfg.trackedChestLabel
        );
    }

    public static boolean matchesConfigured(ViewerConfig cfg, ChestTarget target) {
        ChestTarget configured = configuredTarget(cfg);
        return configured != null && target != null && configured.matchesBlock(target);
    }

    public static void setTrackedTarget(ViewerConfig cfg, ChestTarget target, boolean clearItems, boolean save) {
        if (cfg == null || target == null) {
            return;
        }
        cfg.trackedChestServer = target.serverId();
        cfg.trackedChestDim = target.dimension();
        cfg.trackedChestX = target.x();
        cfg.trackedChestY = target.y();
        cfg.trackedChestZ = target.z();
        cfg.trackedChestHasPair = target.hasPair();
        cfg.trackedChestX2 = target.x2();
        cfg.trackedChestY2 = target.y2();
        cfg.trackedChestZ2 = target.z2();
        cfg.trackedChestLabel = target.label();
        if (clearItems) {
            if (cfg.trackedChestItems == null) {
                cfg.trackedChestItems = new LinkedHashMap<>();
            } else {
                cfg.trackedChestItems.clear();
            }
            cfg.trackedChestLastSyncMs = 0L;
        }
        cfg.plannerUseTrackedChest = true;
        PlannerState.markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static void clearTrackedChest(ViewerConfig cfg, boolean save) {
        if (cfg == null) {
            return;
        }
        cfg.trackedChestServer = null;
        cfg.trackedChestDim = null;
        cfg.trackedChestX = 0;
        cfg.trackedChestY = 0;
        cfg.trackedChestZ = 0;
        cfg.trackedChestHasPair = false;
        cfg.trackedChestX2 = 0;
        cfg.trackedChestY2 = 0;
        cfg.trackedChestZ2 = 0;
        cfg.trackedChestLabel = null;
        cfg.trackedChestLastSyncMs = 0L;
        if (cfg.trackedChestItems == null) {
            cfg.trackedChestItems = new LinkedHashMap<>();
        } else {
            cfg.trackedChestItems.clear();
        }
        PlannerState.markDirty();
        if (save) {
            cfg.saveDefault();
        }
    }

    public static boolean updateCachedItems(ViewerConfig cfg, Map<String, Integer> scanned, long nowMs, boolean save) {
        if (cfg == null) {
            return false;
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
        boolean changed = cfg.trackedChestLastSyncMs == 0L || !Objects.equals(cfg.trackedChestItems, next);
        cfg.trackedChestItems = next;
        cfg.trackedChestLastSyncMs = Math.max(1L, nowMs);
        if (changed) {
            PlannerState.markDirty();
        }
        if (save) {
            cfg.saveDefault();
        }
        return changed;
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
            String key = stackFactory.identifyStack(st);
            if (key != null) {
                counts.merge(key, st.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    public static boolean isActiveForServer(ViewerConfig cfg, String currentServerId) {
        if (!hasTrackedChest(cfg) || !cfg.plannerUseTrackedChest) {
            return false;
        }
        return cfg.trackedChestServer == null
                || currentServerId == null
                || cfg.trackedChestServer.equals(currentServerId);
    }

    public static Map<String, Integer> getActiveCachedItems(Minecraft client, ViewerConfig cfg) {
        return isActiveForServer(cfg, resolveServerId(client)) ? cfg.trackedChestItems : null;
    }

    public static int getActiveCount(ViewerConfig cfg, String currentServerId, String key) {
        if (key == null || key.isBlank() || !isActiveForServer(cfg, currentServerId) || cfg.trackedChestItems == null) {
            return 0;
        }
        return cfg.trackedChestItems.getOrDefault(key, 0);
    }

    public static int totalItemCount(ViewerConfig cfg) {
        if (cfg == null || cfg.trackedChestItems == null || cfg.trackedChestItems.isEmpty()) {
            return 0;
        }
        long sum = 0L;
        for (int v : cfg.trackedChestItems.values()) {
            if (v > 0) {
                sum += v;
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    public static int distinctTypeCount(ViewerConfig cfg) {
        return (cfg != null && cfg.trackedChestItems != null) ? cfg.trackedChestItems.size() : 0;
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
