package id.arunika.sfrecipes.automake;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;
import id.arunika.sfrecipes.data.TrackedChestState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * [pindai-mesin] Membuka mesin di sekitar pemain satu per satu supaya isinya tercatat {@link MachineReader}. Hanya
 * membuka dan menutup menu, tidak pernah mengklik isinya. Klien tidak tahu blok mana yang mesin, jadi calonnya dipilih dari
 * jenis blok; jenis yang berkali-kali tidak membuka apa pun dianggap hiasan dan dilewati.
 */
public final class MachineScanner {
    private static final Logger LOG = LoggerFactory.getLogger("sfrecipes-pindai");
    private static final int HEIGHT = 6;
    private static final int MIN_RANGE = 6;
    private static final int OPEN_TIMEOUT = 40;
    private static final int MIN_OPEN_TIMEOUT = 12;
    private static final int CONTENT_TIMEOUT = 60;
    /** Menu dibiarkan terbuka sebentar sesudah isinya datang, lalu jeda sebelum mesin berikutnya. */
    private static final int READ_TICKS = 5;
    private static final int PAUSE = 6;
    private static final int DECORATION = 4;
    private static final int MAX_NO_PATH = 12;
    private static final int MAX_WALKS = 4;

    private enum Phase { IDLE, NEXT, WALK, CLICK, WAIT, READ }

    private static Phase phase = Phase.IDLE;
    private static final Set<BlockPos> todo = new LinkedHashSet<>();
    private static final Set<BlockPos> tried = new HashSet<>();
    /** Jenis blok ke jumlah klik tanpa hasil; dihapus begitu satu blok sejenis ternyata mesin. */
    private static final Map<String, Integer> misses = new HashMap<>();
    private static final Set<String> machines = new HashSet<>();
    private static BlockPos target;
    private static BlockPos goal;
    private static int walks;
    private static int noPath;
    private static int ticks;
    private static int wait;
    private static int read;
    private static int skipped;
    private static int slotBefore;
    /** Menu paling lambat terbuka sejauh ini (tick), supaya blok hiasan tidak ditunggu 2 detik satu per satu. */
    private static int slowest;

    private MachineScanner() {
    }

    public static boolean isRunning() {
        return phase != Phase.IDLE;
    }

    public static String status() {
        return "Scanning machines: " + read + " read, " + (todo.size() + (target == null ? 0 : 1)) + " left";
    }

    public static int readCount() {
        return read;
    }

    /** @param again juga membuka mesin yang sudah tercatat */
    public static void start(Minecraft client, ViewerConfig cfg, boolean again) {
        if (isRunning() || client.player == null || client.level == null) {
            return;
        }
        if (AutoMakeController.isRunning()) {
            say(client, "Stop AutoMake first", false);
            return;
        }
        slotBefore = client.player.getInventory().getSelectedSlot();
        if (!emptyHand(client)) {
            say(client, "Keep one hotbar slot empty, machines only open with an empty hand", false);
            return;
        }
        todo.clear();
        misses.clear();
        machines.clear();
        target = null;
        read = 0;
        skipped = 0;
        noPath = 0;
        wait = 0;
        slowest = 0;
        Set<BlockPos> known = new HashSet<>();
        for (Entry e : MachineReader.visible(client, Double.MAX_VALUE)) {
            machines.add(e.block);
            known.add(new BlockPos(e.x, e.y, e.z));
        }
        collect(client, Math.max(MIN_RANGE, cfg.autoMakeWalkRange), again ? Set.of() : known);
        if (todo.isEmpty()) {
            client.player.getInventory().setSelectedSlot(slotBefore);
            say(client, again ? "No machine found around you" : "No new machine found around you", false);
            return;
        }
        LOG.info("[pindai] {} calon", todo.size());
        phase = Phase.NEXT;
    }

    public static void stop(Minecraft client, String reason) {
        if (!isRunning()) {
            return;
        }
        boolean open = (phase == Phase.READ || phase == Phase.WAIT) && client.gui.screen() instanceof AbstractContainerScreen<?>;
        phase = Phase.IDLE;
        target = null;
        todo.clear();
        AutoMakeWalker.release(client);
        if (client.player != null) {
            if (open) {
                client.player.closeContainer();
            }
            client.player.getInventory().setSelectedSlot(slotBefore);
            say(client, reason + ". " + read + (read == 1 ? " machine read" : " machines read") + (skipped > 0 ? ", " + skipped + " could not be reached" : ""), true);
        }
    }

    private static void say(Minecraft client, String text, boolean ok) {
        LOG.info("[pindai] {}", text);
        client.player.sendSystemMessage(Component.literal("[Machine Scan] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.YELLOW)));
    }

    /** Blok sejenis mesin yang punya sisi terbuka. */
    private static void collect(Minecraft client, int range, Set<BlockPos> known) {
        Set<String> blocks = new HashSet<>();
        for (SlimefunItemDef def : SlimefunRecipeViewerClient.INDEX.database().items().values()) {
            if (Kind.fromTitle(def.name()) != null) {
                blocks.add(def.base());
            }
        }
        BlockPos me = client.player.blockPosition();
        for (BlockPos at : BlockPos.betweenClosed(me.offset(-range, -HEIGHT, -range), me.offset(range, HEIGHT, range))) {
            if (client.level.getBlockState(at).isAir() || !client.level.isLoaded(at) || known.contains(at)
                    || !blocks.contains(MachineReader.blockAt(client, at))) {
                continue;
            }
            for (Direction d : Direction.values()) {
                if (!client.level.getBlockState(at.relative(d)).canOcclude()) {
                    todo.add(at.immutable());
                    break;
                }
            }
        }
    }

    /** Barang di tangan bisa membatalkan klik (lihat AutoMakeStations.freeHand); di sini barang pemain tidak dipindah. */
    private static boolean emptyHand(Minecraft client) {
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
        return false;
    }

    public static void tick(Minecraft client, ViewerConfig cfg) {
        if (!isRunning()) {
            return;
        }
        if (!client.player.isAlive()) {
            stop(client, "Stopped: you died");
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        boolean menu = client.gui.screen() instanceof AbstractContainerScreen<?>
                && client.player.containerMenu != client.player.inventoryMenu;
        switch (phase) {
            case NEXT -> next(client, cfg);
            case WALK -> walk(client);
            case CLICK -> click(client);
            case WAIT -> {
                if (menu) {
                    slowest = Math.max(slowest, ticks);
                    phase = Phase.READ;
                    ticks = 0;
                } else if (++ticks > (slowest == 0 ? OPEN_TIMEOUT : Math.clamp(slowest * 3L + 5, MIN_OPEN_TIMEOUT, OPEN_TIMEOUT))) {
                    miss(client);
                }
            }
            case READ -> {
                if (!menu) {
                    stop(client, "Stopped: the menu was closed");
                    return;
                }
                Entry e = MachineReader.current();
                boolean here = e != null && target.equals(new BlockPos(e.x, e.y, e.z));
                if (++ticks < READ_TICKS || !here && ticks < CONTENT_TIMEOUT && isMachineMenu(client)) {
                    return;
                }
                client.player.closeContainer();
                if (here) {
                    read++;
                    machines.add(e.block);
                }
                done();
            }
            default -> {
            }
        }
    }

    private static boolean isMachineMenu(Minecraft client) {
        return Kind.fromTitle(client.gui.screen().getTitle().getString()) != null;
    }

    private static void done() {
        target = null;
        phase = Phase.NEXT;
        wait = PAUSE;
    }

    private static void miss(Minecraft client) {
        String block = MachineReader.blockAt(client, target);
        if (!machines.contains(block) && misses.merge(block, 1, Integer::sum) >= DECORATION) {
            LOG.info("[pindai] {} dianggap hiasan", block);
            todo.removeIf(p -> MachineReader.blockAt(client, p).equals(block));
        }
        done();
    }

    private static void next(Minecraft client, ViewerConfig cfg) {
        if (client.gui.screen() != null) {
            return; // pemain membuka layar lain: lanjut sesudah ditutup
        }
        if (target == null) {
            Vec3 eye = client.player.getEyePosition();
            double best = Double.MAX_VALUE;
            for (BlockPos p : todo) {
                double d = eye.distanceToSqr(Vec3.atCenterOf(p));
                if (d < best) {
                    best = d;
                    target = p;
                }
            }
            if (target == null) {
                stop(client, "Finished");
                return;
            }
            todo.remove(target);
            tried.clear();
            walks = 0;
        }
        BlockHitResult hit = AutoMakeStations.visibleHit(client, target);
        if (hit != null) {
            noPath = 0;
            Vec3 d = hit.getLocation().subtract(client.player.getEyePosition());
            client.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            client.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
            phase = Phase.CLICK;
            wait = 3; // beri waktu arah pandang baru sampai ke server
            return;
        }
        if (cfg.autoMakeWalkRange <= 0 || client.player.getAbilities().flying) {
            skipped++;
            target = null;
            return;
        }
        if (!client.player.onGround()) {
            return;
        }
        List<AutoMakePath.Node> path = ++walks > MAX_WALKS ? null : AutoMakeWalker.find(client, List.of(target), tried);
        if (path == null) {
            skipped++;
            target = null;
            if (++noPath >= MAX_NO_PATH) {
                stop(client, "Stopped: no path to the remaining machines");
            }
            return;
        }
        AutoMakePath.Node end = path.get(path.size() - 1);
        goal = new BlockPos(end.x(), end.y(), end.z());
        AutoMakeWalker.follow(path);
        phase = Phase.WALK;
    }

    private static void walk(Minecraft client) {
        if (client.gui.screen() != null) {
            AutoMakeWalker.release(client);
            return;
        }
        AutoMakeWalker.Result r = AutoMakeWalker.tick(client);
        if (r != AutoMakeWalker.Result.WALKING) {
            if (r == AutoMakeWalker.Result.ARRIVED) {
                tried.add(goal);
            }
            phase = Phase.NEXT;
            wait = 4;
        }
    }

    private static void click(Minecraft client) {
        BlockHitResult hit = AutoMakeStations.visibleHit(client, target);
        if (hit == null || client.gui.screen() != null) {
            phase = Phase.NEXT;
            return;
        }
        if (client.player.isShiftKeyDown()) {
            return;
        }
        if (!emptyHand(client)) {
            stop(client, "Stopped: keep one hotbar slot empty");
            return;
        }
        client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
        phase = Phase.WAIT;
        ticks = 0;
    }

    /** Dunia berganti atau keluar: lupakan semuanya tanpa menyentuh pemain. */
    public static void leave(Minecraft client) {
        if (isRunning()) {
            phase = Phase.IDLE;
            target = null;
            todo.clear();
            AutoMakeWalker.release(client);
        }
    }
}
