package id.arunika.sfrecipes.automake;

import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.StationEntry;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * [automake] Penanda Fast Machine dan Fluffy Barrel: menyimpan, mencari, dan membaca isi barrel.
 */
public final class AutoMakeStations {
    public static final String KIND_MACHINE = "machine";
    public static final String KIND_BARREL = "barrel";
    /** [automake-grid] Network Grid: satu blok yang menampilkan seluruh isi network. */
    public static final String KIND_GRID = "grid";

    /** Letak tombol filter: grid biasa 35, Advanced Grid 26. */
    private static final int[] GRID_FILTER = {35, 26};
    static final int GRID_PREVIOUS = 44;
    static final int GRID_NEXT = 53;

    static final int[] BARREL_OUTPUT = {24, 25};
    private static final int BARREL_STATUS = 22;
    private static final int BARREL_DISPLAY = 31;

    private static BlockPos lastPos;
    private static String lastDim;
    private static long lastMs;

    private AutoMakeStations() {
    }

    /** Menu yang sedang terbuka dan bisa ditandai. */
    public record Candidate(String serverId, String dimension, BlockPos pos, String kind, String type) {
    }

    public static void recordBlockInteract(Player player, Level level, BlockHitResult hit) {
        if (level == null || !level.isClientSide() || hit == null || player == null) {
            return;
        }
        lastPos = hit.getBlockPos().immutable();
        lastDim = level.dimension().identifier().toString();
        lastMs = System.currentTimeMillis();
    }

    /** [isi-mesin] Blok yang baru saja diklik kanan di dimensi ini, null kalau sudah lewat 5 detik. */
    static BlockPos recentClick(Minecraft client) {
        return lastPos != null && client.level != null && System.currentTimeMillis() - lastMs <= 5000L
                && client.level.dimension().identifier().toString().equals(lastDim) ? lastPos : null;
    }

    /** Mengenali menu dari judulnya dan mencocokkannya dengan blok yang baru diklik. */
    public static Candidate identify(Minecraft client, String title, AbstractContainerMenu menu) {
        if (lastPos == null || client.level == null || System.currentTimeMillis() - lastMs > 5000L
                || menu.slots.size() < 45 + 36) {
            return null;
        }
        String dim = client.level.dimension().identifier().toString();
        if (!dim.equals(lastDim)) {
            return null;
        }
        String server = TrackedChestState.resolveServerId(client);
        String machine = AutoMakeMath.machineTypeFromTitle(title);
        if (machine != null && menu.slots.size() == 54 + 36) {
            return new Candidate(server, dim, lastPos, KIND_MACHINE, machine);
        }
        if (AutoMakeMath.isBarrelTitle(title)) {
            return new Candidate(server, dim, lastPos, KIND_BARREL, null);
        }
        if (AutoMakeMath.isGridTitle(title) && menu.slots.size() == 54 + 36) {
            return new Candidate(server, dim, lastPos, KIND_GRID, null);
        }
        return null;
    }

    public static List<StationEntry> forServer(ViewerConfig cfg, String serverId) {
        List<StationEntry> out = new ArrayList<>();
        for (StationEntry e : cfg.autoMakeStations) {
            if (e.serverId == null || e.serverId.equals(serverId)) {
                out.add(e);
            }
        }
        return out;
    }

    public static StationEntry find(ViewerConfig cfg, Candidate c) {
        for (StationEntry e : cfg.autoMakeStations) {
            if (e.x == c.pos().getX() && e.y == c.pos().getY() && e.z == c.pos().getZ()
                    && Objects.equals(e.dimension, c.dimension()) && Objects.equals(e.serverId, c.serverId())) {
                return e;
            }
        }
        return null;
    }

    public static StationEntry mark(ViewerConfig cfg, Candidate c) {
        StationEntry e = find(cfg, c);
        if (e == null) {
            e = new StationEntry();
            cfg.autoMakeStations.add(e);
        }
        e.serverId = c.serverId();
        e.dimension = c.dimension();
        e.x = c.pos().getX();
        e.y = c.pos().getY();
        e.z = c.pos().getZ();
        e.kind = c.kind();
        e.type = c.type();
        cfg.saveDefault();
        return e;
    }

    public static void remove(ViewerConfig cfg, StationEntry e) {
        if (cfg.autoMakeStations.removeIf(x -> x == e)) {
            cfg.saveDefault();
        }
    }

    public static BlockPos posOf(StationEntry e) {
        return new BlockPos(e.x, e.y, e.z);
    }

    /** [automake-barrel] Membaca jenis dan jumlah isi barrel yang sedang terbuka. */
    public static boolean syncBarrel(StationEntry e, AbstractContainerMenu menu, SlimefunStackFactory stacks) {
        int stored = AutoMakeMath.parseStored(menu.getSlot(BARREL_STATUS).getItem().getHoverName().getString());
        if (stored < 0) {
            return false;
        }
        String key = null;
        int out = 0;
        for (int slot : BARREL_OUTPUT) {
            ItemStack st = menu.getSlot(slot).getItem();
            String k = stacks.identifyIngredient(st);
            if (k != null) {
                key = k;
                out += st.getCount();
            }
        }
        if (key == null && stored > 0) {
            key = stacks.identifyIngredient(menu.getSlot(BARREL_DISPLAY).getItem());
        }
        e.type = key;
        e.hiddenPush = AutoMakeMath.hiddenPush(e.seenStatus, e.seenOut, e.hiddenPush, stored, out);
        e.seenStatus = stored;
        e.seenOut = out;
        e.stored = key == null ? 0 : Math.max(out, stored + out - e.hiddenPush);
        e.lastSyncMs = System.currentTimeMillis();
        return true;
    }

    /**
     * [automake-barrel] Sesudah mengambil sendiri, isi sebenarnya diketahui pasti. Slot hasil bisa sudah terisi lagi
     * sebelum angka status diperbarui, sehingga membaca menu saja membuat yang diambil seolah tidak berkurang.
     */
    static void settleBarrel(StationEntry e, int expected) {
        e.stored = Math.max(0, expected);
        e.hiddenPush = AutoMakeMath.hiddenFor(e.seenStatus, e.seenOut, e.stored);
    }

    /** Isi satu halaman grid yang sedang terbuka. */
    static java.util.Map<String, Integer> readGrid(AbstractContainerMenu menu, SlimefunStackFactory stacks) {
        java.util.Map<String, Integer> out = new java.util.LinkedHashMap<>();
        for (int slot = 0; slot < 54; slot++) {
            int n = gridAmount(menu, slot);
            String key = n > 0 ? stacks.identifyIngredient(menu.getSlot(slot).getItem()) : null;
            if (key != null) {
                out.merge(key, n, Integer::sum);
            }
        }
        return out;
    }

    /** Jumlah di network untuk barang di slot ini, dari baris keterangan terakhirnya. Kolom paling kanan berisi tombol. */
    static int gridAmount(AbstractContainerMenu menu, int slot) {
        return slot % 9 == 8 ? -1 : AutoMakeMath.parseGridAmount(lastLore(menu.getSlot(slot).getItem()));
    }

    /** {halaman, jumlah halaman}, null kalau belum tampil. */
    static int[] gridPage(AbstractContainerMenu menu) {
        return AutoMakeMath.parseGridPage(lastLore(menu.getSlot(GRID_NEXT).getItem()));
    }

    /** [automake-grid] Filter pencarian sedang aktif, jadi yang tampil hanya sebagian isi network. */
    static boolean gridFiltered(AbstractContainerMenu menu) {
        for (int slot : GRID_FILTER) {
            if (AutoMakeMath.isGridFilter(lastLore(menu.getSlot(slot).getItem()))) {
                return true;
            }
        }
        return false;
    }

    /**
     * [planner-network] Isi Fluffy Barrel dan satu Network Grid untuk planner. Dua grid bisa berada di network yang sama,
     * jadi hanya yang paling baru dibaca yang dihitung.
     */
    public static java.util.Map<String, Integer> plannerStock(ViewerConfig cfg, String server) {
        java.util.Map<String, Integer> out = new java.util.LinkedHashMap<>();
        if (cfg == null || !cfg.plannerUseTrackedChest) {
            return out;
        }
        StationEntry grid = newestGrid(cfg, server);
        if (grid != null) {
            out.putAll(grid.items);
        }
        for (StationEntry e : forServer(cfg, server)) {
            if (KIND_BARREL.equals(e.kind) && e.type != null && e.stored > 0) {
                out.merge(e.type, e.stored, (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
            }
        }
        return out;
    }

    /** Grid yang paling baru dibaca, null kalau belum ada yang ditandai. */
    public static StationEntry newestGrid(ViewerConfig cfg, String server) {
        StationEntry best = null;
        for (StationEntry e : forServer(cfg, server)) {
            if (KIND_GRID.equals(e.kind) && (best == null || e.lastSyncMs > best.lastSyncMs)) {
                best = e;
            }
        }
        return best;
    }

    private static String lastLore(ItemStack st) {
        var lore = st.get(net.minecraft.core.component.DataComponents.LORE);
        return lore == null || lore.lines().isEmpty() ? null : lore.lines().getLast().getString();
    }

    /** [automake-grid] Pemain membuka grid sendiri: perbarui catatan dari halaman yang terlihat. */
    public static boolean syncGrid(StationEntry e, AbstractContainerMenu menu, SlimefunStackFactory stacks) {
        java.util.Map<String, Integer> seen = readGrid(menu, stacks);
        int[] page = gridPage(menu);
        if (seen.isEmpty() || page == null || gridFiltered(menu)) {
            return false;
        }
        if (page[1] == 1) {
            e.lastSyncMs = System.currentTimeMillis(); // seluruh isinya terlihat
        }
        java.util.Map<String, Integer> next = new java.util.LinkedHashMap<>();
        if (page[1] > 1) {
            next.putAll(e.items);
        }
        next.putAll(seen);
        if (next.equals(e.items)) {
            return false;
        }
        e.items = next;
        return true;
    }

    public static String label(StationEntry e, RecipeIndex index) {
        if (KIND_GRID.equals(e.kind)) {
            return "Network Grid: " + e.items.size() + " item types";
        }
        if (KIND_MACHINE.equals(e.kind)) {
            return AutoMakeMath.machineName(e.type);
        }
        return e.type == null ? "Barrel (empty)" : "Barrel: " + index.getDisplayName(e.type) + " x" + e.stored;
    }

    /**
     * [automake-jangkauan] Titik blok yang benar-benar terlihat dan terjangkau dari posisi pemain sekarang,
     * null kalau terlalu jauh atau terhalang blok lain. Hanya mengklik yang juga bisa diklik pemain sendiri.
     */
    public static BlockHitResult visibleHit(Minecraft client, BlockPos pos) {
        if (client.player == null || client.level == null || !client.level.isLoaded(pos)) {
            return null;
        }
        return visibleHit(client, client.player.getEyePosition(), client.player.blockInteractionRange(), pos);
    }

    /** Sama, tetapi dari titik mata tertentu; dipakai untuk memilih tempat berdiri sebelum berjalan ke sana. */
    static BlockHitResult visibleHit(Minecraft client, Vec3 eye, double range, BlockPos pos) {
        double[][] offsets = {
                {0.5, 0.5, 0.5}, {0.5, 0.5, 0.03}, {0.5, 0.5, 0.97}, {0.03, 0.5, 0.5}, {0.97, 0.5, 0.5},
                {0.5, 0.97, 0.5}, {0.5, 0.03, 0.5}, {0.2, 0.8, 0.2}, {0.8, 0.8, 0.8}, {0.2, 0.8, 0.8}, {0.8, 0.8, 0.2}
        };
        for (double[] o : offsets) {
            Vec3 point = new Vec3(pos.getX() + o[0], pos.getY() + o[1], pos.getZ() + o[2]);
            Vec3 dir = point.subtract(eye);
            if (dir.lengthSqr() < 1.0E-6) {
                continue;
            }
            Vec3 end = eye.add(dir.normalize().scale(range));
            BlockHitResult hit = client.level.clip(new ClipContext(
                    eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, client.player));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
                return hit;
            }
        }
        return null;
    }

    /**
     * [automake-tangan] Banyak bahan Slimefun dan Networks (Optic Cable, Synthetic Emerald Shard, Carbon, ...) membatalkan
     * klik kanan, sehingga peti atau mesin tidak terbuka. Jenisnya tidak bisa ditebak dari bahan dasarnya, jadi selalu
     * klik dengan slot hotbar kosong. Kalau hotbar penuh, satu tumpukan dipindah ke slot kosong di inventori.
     *
     * @param movable barang rencana, dipindah lebih dulu supaya alat milik pemain tetap di hotbar
     * @return false kalau tidak ada slot kosong dan tidak ada barang vanilla yang aman dipegang
     */
    public static boolean freeHand(Minecraft client, java.util.Set<String> movable) {
        var inv = client.player.getInventory();
        if (client.player.getMainHandItem().isEmpty()) {
            return true;
        }
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).isEmpty()) {
                inv.setSelectedSlot(i);
                return true;
            }
        }
        var stacks = id.arunika.sfrecipes.SlimefunRecipeViewerClient.STACK_FACTORY;
        if (client.player.containerMenu == client.player.inventoryMenu) {
            for (int empty = 9; empty < 36; empty++) {
                if (!inv.getItem(empty).isEmpty()) {
                    continue;
                }
                for (int i = 0; i < 9; i++) {
                    String key = stacks.identifyIngredient(inv.getItem(i));
                    if (key != null && movable.contains(key)) {
                        inv.setSelectedSlot(i);
                        break;
                    }
                }
                client.gameMode.handleContainerInput(client.player.inventoryMenu.containerId, empty, inv.getSelectedSlot(),
                        net.minecraft.world.inventory.ContainerInput.SWAP, client.player);
                return true;
            }
        }
        for (int i = 0; i < 9; i++) {
            String key = stacks.identifyIngredient(inv.getItem(i));
            if (key != null && key.startsWith("minecraft:")) {
                inv.setSelectedSlot(i);
                return true;
            }
        }
        return false;
    }
}
