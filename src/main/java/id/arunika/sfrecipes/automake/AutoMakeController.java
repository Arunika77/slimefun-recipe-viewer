package id.arunika.sfrecipes.automake;

import id.arunika.sfrecipes.automake.AutoMakeMath.CraftClick;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.StationEntry;
import id.arunika.sfrecipes.config.ViewerConfig.TrackedChestEntry;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.CraftPlanner.PlanResult;
import id.arunika.sfrecipes.data.CraftPlanner.RawMaterial;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * [automake] Menjalankan rencana Crafting Planner dengan Fast Machine yang ditandai. Blok yang tidak terjangkau
 * didatangi dengan berjalan kalau autoMakeWalkRange lebih dari 0. Alurnya: baca isi semua sumber, hitung rencana, ambil bahan, isi mesin, pilih resep,
 * craft, ambil hasil, lalu hitung ulang rencana dari stok yang ada. Setiap langkah menunggu bukti dari server
 * sebelum lanjut, jadi server yang lambat hanya membuatnya menunggu, bukan salah hitung.
 */
public final class AutoMakeController {
    private static final Logger LOG = LoggerFactory.getLogger("sfrecipes-automake");

    // [automake-slot] tata letak Fast Machine
    private static final int INPUTS = 36;
    private static final int[] PREVIEWS = {36, 37, 38, 39, 40, 41, 45, 46, 47, 48, 49, 50};
    private static final int SCROLL_DOWN = 51;
    private static final int CHOICE = 52;
    private static final int CRAFT = 53;

    private static final int OPEN_TIMEOUT = 100;
    private static final int OPERATION_TIMEOUT = 20 * 240;
    private static final int MAX_CRAFT_RETRIES = 25;

    private enum Phase { IDLE, PLAN, AIM, WALK, OPEN, WAIT_SCREEN, OPERATE, CLOSE }

    private enum Kind { SCAN, WITHDRAW, DEPOSIT, MACHINE, CLEAR }

    private enum Sub { CLEAR, LOAD, SELECT, SELECTED, CRAFT, CONFIRM, UNLOAD }

    /** Sumber atau tujuan yang bisa dibuka: tepat satu dari station atau chest terisi. */
    private record Place(StationEntry station, TrackedChestEntry chest) {
        List<BlockPos> positions() {
            if (station != null) {
                return List.of(AutoMakeStations.posOf(station));
            }
            BlockPos a = new BlockPos(chest.x, chest.y, chest.z);
            return chest.hasPair ? List.of(a, new BlockPos(chest.x2, chest.y2, chest.z2)) : List.of(a);
        }

        String dimension() {
            return station != null ? station.dimension : chest.dimension;
        }
    }

    private record Operation(Kind kind, Place place, String key, int need) {
    }

    private record Job(String itemKey, int crafts, Map<String, Integer> perCraft, int output, StationEntry machine) {
    }

    private static Phase phase = Phase.IDLE;
    private static Sub sub = Sub.CLEAR;
    private static Operation op;
    private static Job job;
    private static final Deque<Place> toScan = new ArrayDeque<>();
    private static int wait;
    private static int ticks;
    private static int opTicks;
    private static int openTries;
    private static int failures;
    private static int retries;
    private static int pages;
    private static int stuckClicks;
    /** [automake-ditolak] quickMove terakhir gagal karena kliknya tidak berpengaruh, bukan karena inventori penuh. */
    private static boolean refused;
    private static int lastClickSlot;
    private static int lastClickCount;
    private static int craftsDone;
    private static int stableTicks;
    private static int lastTracked;
    private static int trackedBefore;
    private static int totalCrafts;
    private static boolean checkedMaterials;
    private static boolean depositTried;
    /** [automake-sisa] Mesin yang masih berisi sisa bahan dan harus dikosongkan sebelum langkah berikutnya. */
    private static final Deque<Place> toClear = new ArrayDeque<>();
    private static boolean machinesChecked;
    /** [automake-lanjut] Mesin yang tercatat kosong; baru dibuka kalau bahan ternyata kurang. */
    private static final List<Place> uncheckedMachines = new ArrayList<>();
    /** Simpan semua barang rencana ke penyangga dulu, karena sesuatu tidak muat di inventori. */
    private static boolean storeAll;
    private static int roomTries;
    /** Isi barrel dan inventori saat menu dibuka, -1 kalau belum dicatat. */
    private static int barrelBefore = -1;
    private static int heldBefore;
    /** [automake-grid] Tahap membaca grid, lihat {@link #gridTurn}. */
    private enum GridStage { REFRESH, REWIND, FORWARD }

    private static GridStage gridStage = GridStage.REFRESH;
    private static final Map<String, Integer> gridSeen = new LinkedHashMap<>();
    private static int gridWanted;
    /** Jumlah yang ditunggu masuk inventori sesudah klik, 0 kalau tidak sedang menunggu. */
    private static int gridExpect;
    private static int gridHeld;
    private static int gridTries;
    private static boolean gridFresh;
    /** Grid tampil kosong. Filter yang tidak cocok dengan apa pun tampil sama persis dengan network kosong. */
    private static boolean gridBlank;
    private static final Set<Place> fullBuffers = new HashSet<>();
    private static Set<String> planKeys = Set.of();
    /** [automake-sisa-bahan] Seluruh pohon resep target, termasuk langkah yang sudah selesai dan hilang dari rencana. */
    private static Set<String> treeKeys = Set.of();
    /** [automake-sisa-bahan] Barang yang pernah diambil atau dibuat AutoMake selama game ini jalan. */
    private static final Set<String> touched = new HashSet<>();
    /** [automake-sisa-bahan] Isi inventori milik pemain saat mulai; jumlah ini tidak ikut dikembalikan di akhir. */
    private static Map<String, Integer> carried;
    private static boolean returning;
    private static boolean returned;
    private static int rounds;
    /**
     * [automake-target] Target berarti jumlah total yang ingin dimiliki, sama seperti di planner: stok lama dan yang
     * sudah jadi dihitung, dan yang terpakai sebagai bahan target lain otomatis masuk kebutuhan.
     */
    private static final Map<String, Integer> targets = new LinkedHashMap<>();
    private static boolean scanChosen;
    private static final List<Place> skipped = new ArrayList<>();
    /** [automake-jalan] Titik awal putaran (jarak diukur dari sini) dan tempat yang ternyata tidak ada jalannya. */
    private static Vec3 origin;
    private static final Set<Place> blocked = new LinkedHashSet<>();
    private static int walkTries;
    /** [automake-pinggir] Tempat berdiri yang sudah didatangi untuk {@link #op} tetapi ternyata tidak menjangkaunya. */
    private static final Set<BlockPos> triedStands = new HashSet<>();
    private static BlockPos walkGoal;
    private static int walks;
    private static int scanned;
    private static String status = "Idle";
    private static boolean lastRunOk;

    private AutoMakeController() {
    }

    public static boolean isRunning() {
        return phase != Phase.IDLE;
    }

    public static String statusText() {
        return status;
    }

    /** True kalau putaran terakhir selesai karena semua target sudah ada. */
    public static boolean lastRunSucceeded() {
        return lastRunOk;
    }

    public static int totalCrafts() {
        return totalCrafts;
    }

    /** Jumlah barrel dan peti yang dibuka untuk dibaca isinya di awal putaran terakhir. */
    public static int scannedPlaces() {
        return scanned;
    }

    /** Berapa kali berjalan ke blok yang tidak terjangkau selama putaran terakhir. */
    public static int walkCount() {
        return walks;
    }

    // ------------------------------------------------------------------ mulai dan berhenti

    public static void start(Minecraft client, ViewerConfig cfg) {
        if (client.player == null || client.level == null || isRunning()) {
            return;
        }
        MachineScanner.stop(client, "Stopped: AutoMake started"); // [pindai-mesin] keduanya membuka menu
        lastRunOk = false;
        totalCrafts = 0;
        rounds = 0;
        carried = null;
        returning = false;
        returned = false;
        if (!PlannerState.hasActivePlan(cfg)) {
            finish(client, false, "Set a target in the Crafting Planner first");
            return;
        }
        targets.clear();
        PlannerState.getTargets(cfg).forEach((k, v) -> targets.put(k, Math.max(1, v)));
        toScan.clear();
        toClear.clear();
        machinesChecked = false;
        storeAll = false;
        roomTries = 0;
        fullBuffers.clear();
        gridBlank = false;
        blocked.clear();
        skipped.clear();
        uncheckedMachines.clear();
        origin = client.player.position();
        walks = 0;
        scanChosen = false;
        scanned = 0;
        op = null;
        job = null;
        failures = 0;
        checkedMaterials = false;
        depositTried = false;
        wait = 0;
        phase = Phase.PLAN;
        setStatus("Reading marked storage");
        if (client.gui.screen() != null) {
            client.gui.setScreen(null);
        }
    }

    public static void stop(Minecraft client, String reason) {
        if (isRunning()) {
            finish(client, false, reason);
        }
    }

    private static void finish(Minecraft client, boolean ok, String message) {
        boolean closeMenu = phase == Phase.OPERATE || phase == Phase.CLOSE;
        phase = Phase.IDLE;
        AutoMakeWalker.release(client);
        forgetOpenStation();
        blocked.clear();
        op = null;
        job = null;
        toScan.clear();
        lastRunOk = ok;
        status = message;
        LOG.info("[automake] selesai ok={} craft={} pesan={}", ok, totalCrafts, message);
        if (client.player != null) {
            if (closeMenu && client.gui.screen() instanceof AbstractContainerScreen<?>) {
                client.player.closeContainer();
            }
            client.player.sendSystemMessage(Component.literal("[AutoMake] ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(message).withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.YELLOW)));
        }
    }

    /** [automake-lanjut] Menu yang ditinggal di tengah pekerjaan isinya tidak pasti, jadi dibaca lagi saat dilanjutkan. */
    private static void forgetOpenStation() {
        if (op != null && op.place().station() != null && (phase == Phase.OPERATE || phase == Phase.IDLE)
                && !(op.kind() == Kind.MACHINE && sub == Sub.CLEAR)) {
            op.place().station().lastSyncMs = 0;
        }
    }

    private static boolean fresh(long lastSyncMs) {
        return AutoMakeMath.isFresh(lastSyncMs, System.currentTimeMillis());
    }

    /** True kalau putaran terakhir berhenti sebelum selesai dan targetnya masih sama. */
    public static boolean canContinue(ViewerConfig cfg) {
        return !isRunning() && !lastRunOk && totalCrafts > 0 && targets.equals(PlannerState.getTargets(cfg));
    }

    private static void setStatus(String text) {
        if (!text.equals(status)) {
            status = text;
            LOG.info("[automake] {}", text);
        }
    }

    // ------------------------------------------------------------------ putaran per tick

    public static void tick(Minecraft client, ViewerConfig cfg, RecipeIndex index, SlimefunStackFactory stacks) {
        if (!isRunning()) {
            return;
        }
        if (client.player == null || client.level == null || client.gameMode == null) {
            phase = Phase.IDLE;
            AutoMakeWalker.release(client);
            forgetOpenStation();
            status = "Stopped: left the world";
            return;
        }
        if (!client.player.isAlive()) {
            finish(client, false, "Stopped: you died");
            return;
        }
        if (phase == Phase.OPERATE && !(client.gui.screen() instanceof AbstractContainerScreen<?>)) {
            finish(client, false, "Stopped: the menu was closed");
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        switch (phase) {
            case PLAN -> {
                if (client.gui.screen() == null) {
                    plan(client, cfg, index, stacks);
                }
            }
            case AIM -> aim(client, cfg);
            case WALK -> walk(client);
            case OPEN -> open(client);
            case WAIT_SCREEN -> waitScreen(client, cfg);
            case OPERATE -> {
                if (++opTicks > OPERATION_TIMEOUT) {
                    finish(client, false, "Stopped: the server did not respond in time");
                    return;
                }
                operate(client, cfg, index, stacks, client.player.containerMenu);
            }
            case CLOSE -> {
                client.player.closeContainer();
                op = null;
                phase = Phase.PLAN;
                wait = cfg.autoMakeActionDelay;
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ rencana

    private static void plan(Minecraft client, ViewerConfig cfg, RecipeIndex index, SlimefunStackFactory stacks) {
        if (carried == null) {
            carried = inventoryCounts(client, stacks);
            carried.keySet().removeAll(touched); // sisa putaran sebelumnya, bukan bawaan pemain
        }
        if (!scanChosen) {
            scanChosen = true;
            chooseScans(client, cfg, index);
        }
        if (!toScan.isEmpty()) {
            Place next = nearest(client, toScan);
            toScan.remove(next);
            begin(new Operation(Kind.SCAN, next, null, 0));
            return;
        }
        if (storeAll) {
            storeAll = false;
            Place buffer = bufferFor(client, cfg);
            if (buffer != null && hasDepositable(client, stacks, Set.of())) {
                depositKeep = Set.of();
                begin(new Operation(Kind.DEPOSIT, buffer, null, 0));
                return;
            }
        }
        if (!toClear.isEmpty()) {
            begin(new Operation(Kind.CLEAR, toClear.poll(), null, 0));
            return;
        }
        if (job != null) {
            gather(client, cfg, index, stacks);
            return;
        }
        Map<String, Integer> inv = inventoryCounts(client, stacks);
        Map<String, Integer> stock = stock(client, cfg, inv);
        PlanResult plan = CraftPlanner.planMulti(index, targets, stock, Set.of(),
                PlannerState.automatedSet(cfg), true, PlannerState.autoMakeRecipesMap(index, cfg));

        List<String> missing = new ArrayList<>();
        Set<String> related = new LinkedHashSet<>(targets.keySet());
        for (RawMaterial rm : plan.rawMaterials()) {
            related.add(rm.key());
            if (rm.remaining() > 0) {
                missing.add(rm.remaining() + "x " + rm.displayName());
            }
        }
        List<CraftStep> pending = new ArrayList<>();
        for (CraftStep s : plan.steps()) {
            related.add(s.itemKey());
            if (s.toCraft() > 0) {
                pending.add(s);
            }
        }
        // [automake-sisa-bahan] langkah yang selesai hilang dari rencana, tetapi sisa bahannya masih di inventori. Alat yang
        // tidak bisa ditumpuk hanya ikut kalau AutoMake sendiri yang mengambilnya, supaya beliung pemain tidak tersimpan
        for (String k : treeKeys) {
            if (touched.contains(k) || maxStackOf(k, stacks) > 1) {
                related.add(k);
            }
        }
        planKeys = related;

        if (pending.isEmpty() && missing.isEmpty()) {
            Place buffer = returned || totalCrafts == 0 ? null : bufferFor(client, cfg);
            if (buffer != null && inv.keySet().stream().anyMatch(k -> returnable(k, inv, 1))) {
                returned = true;
                depositKeep = Set.copyOf(targets.keySet());
                begin(new Operation(Kind.DEPOSIT, buffer, null, 0));
                returning = true;
                return;
            }
            finish(client, true, totalCrafts == 0
                    ? "Nothing to craft: the targets are already in stock"
                    : "Done: all targets are ready (" + totalCrafts + " crafts)");
            return;
        }
        if (!machinesChecked) {
            // [automake-sisa] bahan yang tertinggal di mesin belum terhitung sebagai stok, jadi diambil dulu
            machinesChecked = true;
            Set<String> types = new LinkedHashSet<>();
            pending.forEach(s -> types.add(s.recipeType()));
            for (String type : types) {
                StationEntry m = machineFor(client, cfg, type);
                if (m != null) {
                    (fresh(m.lastSyncMs) ? uncheckedMachines : toClear).add(new Place(m, null));
                }
            }
            if (!toClear.isEmpty()) {
                setStatus("Checking the machines for leftovers");
                return;
            }
        }
        if (!checkedMaterials) {
            // [automake-cek] jangan mulai memakan bahan kalau rencananya belum bisa selesai
            if (!missing.isEmpty()) {
                if (!skipped.isEmpty()) {
                    LOG.info("[automake] bahan kurang menurut catatan, periksa {} tempat lain", skipped.size());
                    setStatus("Checking the other marked storage");
                    toScan.addAll(skipped);
                    skipped.clear();
                    return;
                }
                if (!uncheckedMachines.isEmpty()) {
                    toClear.addAll(uncheckedMachines);
                    uncheckedMachines.clear();
                    return;
                }
                finish(client, false, missingText(cfg, missing));
                return;
            }
            Set<String> noMachine = new LinkedHashSet<>();
            for (CraftStep s : pending) {
                if (walkableMachine(client, cfg, s.recipeType()) == null) {
                    noMachine.add(AutoMakeMath.isSupported(s.recipeType())
                            ? AutoMakeMath.machineName(s.recipeType())
                            : s.recipeType() + " (not supported)");
                }
            }
            if (!noMachine.isEmpty()) {
                finish(client, false, "No marked machine within " + (cfg.autoMakeWalkRange > 0
                        ? cfg.autoMakeWalkRange + " blocks: " : "reach: ")
                        + shorten(new ArrayList<>(noMachine)) + blockedText());
                return;
            }
            checkedMaterials = true;
            Storage room = storage(client, cfg, stacks, plan);
            LOG.info("[automake] penyangga: perlu {} slot, ada {}", room.needed(), room.free());
            if (room.needed() > room.free()) {
                client.player.sendSystemMessage(Component.literal("[AutoMake] ").withStyle(ChatFormatting.AQUA)
                        .append(Component.literal(room.text()).withStyle(ChatFormatting.YELLOW)));
            }
        }

        boolean cramped = false;
        java.util.function.Function<CraftStep, Map<String, Integer>> perStep = x -> perCraft(x.recipe());
        java.util.function.ToIntFunction<String> stackSize = k -> maxStackOf(k, stacks);
        Set<String> toolKeys = new HashSet<>();
        plan.steps().stream().filter(AutoMakeMath::isToolStep).forEach(s -> toolKeys.add(s.itemKey()));
        if (pending.stream().anyMatch(AutoMakeMath::isToolStep)) {
            pending = AutoMakeMath.toolUsersFirst(pending, stock, perStep, stackSize, usableSlots(client, stacks, planKeys) - 1);
        }
        for (CraftStep s : pending) {
            Map<String, Integer> per = perCraft(s.recipe());
            int stockCrafts = AutoMakeMath.craftable(per, stock);
            StationEntry machine = machineFor(client, cfg, s.recipeType());
            if (stockCrafts <= 0 || machine == null) {
                continue;
            }
            int wanted = s.batches();
            if (AutoMakeMath.isToolStep(s)) { // [alat-sedikit]
                Set<String> movable = bufferFor(client, cfg) != null ? planKeys : per.keySet();
                wanted = AutoMakeMath.toolsNow(s, pending, stock, perStep, stackSize,
                        usableSlots(client, stacks, movable) - 1);
                if (wanted <= 0) {
                    continue;
                }
            }
            int usable = usableSlots(client, stacks, per.keySet()) - 1; // [automake-tangan] satu slot untuk tangan kosong
            // [automake-simpan] kosongkan inventori sesudah tiap putaran, supaya putaran berikutnya tetap besar
            Map<String, Integer> maxStack = new LinkedHashMap<>();
            per.keySet().forEach(k -> maxStack.put(k, maxStackOf(k, stacks)));
            int output = Math.max(1, s.recipe().output().count());
            int outputStack = maxStackOf(s.itemKey(), stacks);
            int crafts = AutoMakeMath.roundSize(wanted, stockCrafts, per, maxStack, output, outputStack, usable, inv);
            if (!depositTried) {
                // [automake-sisa-bahan] kelebihan bahan langkah ini ikut disimpan kalau itu yang mengecilkan putaran
                int emptied = AutoMakeMath.roundSize(wanted, stockCrafts, per, maxStack, output, outputStack,
                        usableSlots(client, stacks, planKeys) - 1, Map.of());
                boolean all = AutoMakeMath.worthEmptying(crafts, emptied);
                // [alat-sedikit] alat yang baru dibuat jangan disimpan dulu lalu diambil lagi satu per satu
                Set<String> keep = new HashSet<>(per.keySet());
                if (all) {
                    keep.retainAll(toolKeys);
                }
                if (all || totalCrafts > 0 || usable < 12) {
                    depositTried = true;
                    Place buffer = bufferFor(client, cfg);
                    if (buffer != null && hasDepositable(client, stacks, keep)) {
                        if (all) {
                            LOG.info("[automake] simpan sisa bahan dulu: {} craft per putaran jadi {}", crafts, emptied);
                        }
                        job = null;
                        begin(new Operation(Kind.DEPOSIT, buffer, null, 0));
                        depositKeep = keep;
                        return;
                    }
                }
            }
            if (crafts <= 0) {
                finish(client, false, fullText(client, cfg, "Inventory is too full"));
                return;
            }
            // [automake-penuh] jangan mencicil satu-satu: coba langkah lain yang memakai isi inventori, kalau tidak ada berhenti
            if (AutoMakeMath.isCramped(crafts, Math.min(wanted, stockCrafts)) && bufferFor(client, cfg) == null
                    && hasDepositable(client, stacks, per.keySet())) {
                cramped = true;
                continue;
            }
            job = new Job(s.itemKey(), crafts, per, output, machine);
            rounds++;
            LOG.info("[automake] pekerjaan {} x{} di {}", s.itemKey(), crafts, machine.type);
            gather(client, cfg, index, stacks);
            return;
        }
        if (cramped) {
            finish(client, false, fullText(client, cfg, "Inventory is full"));
            return;
        }
        if (!skipped.isEmpty()) { // catatan yang dipercaya ternyata meleset
            toScan.addAll(skipped);
            skipped.clear();
            return;
        }
        if (!uncheckedMachines.isEmpty()) {
            toClear.addAll(uncheckedMachines);
            uncheckedMachines.clear();
            return;
        }
        finish(client, false, missing.isEmpty()
                ? "Stopped: no step can be crafted from what is within reach"
                : missingText(cfg, missing));
    }

    /**
     * [automake-pindai] Yang dibuka di awal: barrel dan peti yang tercatat berisi bahan target, ditambah peti dan
     * barrel kosong yang terjangkau tanpa berjalan. Sisanya ditunda, dan baru diperiksa kalau bahan ternyata kurang
     * (catatannya bisa basi karena diisi ulang atau isinya diganti).
     */
    private static void chooseScans(Minecraft client, ViewerConfig cfg, RecipeIndex index) {
        // stok kosong membuat rencana memuat seluruh pohon resep, bukan hanya yang masih kurang
        PlanResult full = CraftPlanner.planMulti(index, targets, Map.of(), Set.of(),
                PlannerState.automatedSet(cfg), true, PlannerState.autoMakeRecipesMap(index, cfg));
        Set<String> used = new HashSet<>(targets.keySet());
        full.steps().forEach(s -> used.add(s.itemKey()));
        full.rawMaterials().forEach(r -> used.add(r.key()));
        treeKeys = Set.copyOf(used);
        List<Place> all = sources(client, cfg);
        for (Place p : all) {
            if (fresh(p.station() != null ? p.station().lastSyncMs : p.chest().lastSyncMs)) {
                skipped.add(p); // [automake-lanjut] isinya masih tercatat dari putaran sebelumnya
                continue;
            }
            boolean here = hitFor(client, p) != null;
            boolean useful;
            if (p.station() == null) {
                useful = here || contents(p).keySet().stream().anyMatch(used::contains);
            } else if (isGrid(p)) {
                useful = here || contents(p).isEmpty() || contents(p).keySet().stream().anyMatch(used::contains);
            } else {
                useful = AutoMakeMath.barrelNeedsScan(p.station().type, p.station().stored, used)
                        && (here || p.station().stored > 0);
            }
            (useful ? toScan : skipped).add(p);
        }
        scanned = toScan.size();
        LOG.info("[automake] mulai, membaca {} dari {} sumber dalam jangkauan", scanned, all.size());
    }

    private static Set<String> depositKeep = Set.of();

    private static void gather(Minecraft client, ViewerConfig cfg, RecipeIndex index, SlimefunStackFactory stacks) {
        Map<String, Integer> inv = inventoryCounts(client, stacks);
        for (Map.Entry<String, Integer> e : job.perCraft().entrySet()) {
            int need = e.getValue() * job.crafts();
            if (inv.getOrDefault(e.getKey(), 0) >= need) {
                continue;
            }
            Place from = pickSource(client, cfg, e.getKey(), need - inv.getOrDefault(e.getKey(), 0));
            if (from == null) {
                LOG.info("[automake] sumber {} habis, hitung ulang", e.getKey());
                job = null;
                if (++failures > 3) {
                    finish(client, false, "Ran out of " + index.getDisplayName(e.getKey()));
                }
                return;
            }
            setStatus("Taking " + index.getDisplayName(e.getKey()) + " (" + need + ")");
            begin(new Operation(Kind.WITHDRAW, from, e.getKey(), need));
            return;
        }
        setStatus("Crafting " + index.getDisplayName(job.itemKey()) + " x" + job.crafts() + " in "
                + AutoMakeMath.machineName(job.machine().type));
        begin(new Operation(Kind.MACHINE, new Place(job.machine(), null), job.itemKey(), job.crafts()));
    }

    private static void begin(Operation next) {
        op = next;
        returning = false;
        if (next.key() != null) {
            touched.add(next.key());
        }
        barrelBefore = -1;
        gridStage = GridStage.REFRESH;
        gridSeen.clear();
        gridWanted = 0;
        gridExpect = 0;
        gridTries = 0;
        gridFresh = true;
        openTries = 0;
        walkTries = 0;
        phase = Phase.AIM;
    }

    // ------------------------------------------------------------------ membuka blok

    private static BlockHitResult hitFor(Minecraft client, Place place) {
        if (!client.level.dimension().identifier().toString().equals(place.dimension())) {
            return null;
        }
        for (BlockPos pos : place.positions()) {
            BlockHitResult hit = AutoMakeStations.visibleHit(client, pos);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    private static void aim(Minecraft client, ViewerConfig cfg) {
        if (client.gui.screen() != null) {
            return;
        }
        BlockHitResult hit = hitFor(client, op.place());
        if (hit == null) {
            if (cfg.autoMakeWalkRange <= 0) {
                finish(client, false, "Stopped: " + placeText(op.place()) + " is out of reach or blocked");
                return;
            }
            if (client.player.getAbilities().flying) {
                finish(client, false, "Stopped: land first, AutoMake can only walk for now");
                return;
            }
            if (!client.player.onGround()) {
                return; // tunggu mendarat, jalur dihitung dari lantai
            }
            if (walkTries == 0) {
                triedStands.clear();
            }
            List<AutoMakePath.Node> path = ++walkTries > 5 ? null
                    : AutoMakeWalker.find(client, op.place().positions(), triedStands);
            if (path == null) {
                noPath(client);
                return;
            }
            setStatus("Walking to " + placeText(op.place()));
            if (walkTries == 1) {
                walks++;
            }
            LOG.info("[automake] jalur {} langkah, percobaan {}", path.size(), walkTries);
            AutoMakePath.Node goal = path.get(path.size() - 1);
            walkGoal = new BlockPos(goal.x(), goal.y(), goal.z());
            AutoMakeWalker.follow(path);
            phase = Phase.WALK;
            return;
        }
        Vec3 d = hit.getLocation().subtract(client.player.getEyePosition());
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        client.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        client.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, flat)));
        phase = Phase.OPEN;
        wait = 3; // beri waktu arah pandang baru sampai ke server
    }

    private static void walk(Minecraft client) {
        if (client.gui.screen() != null) {
            AutoMakeWalker.release(client); // layar terbuka: berhenti dulu, lanjut sesudah ditutup
            return;
        }
        AutoMakeWalker.Result r = AutoMakeWalker.tick(client);
        if (r != AutoMakeWalker.Result.WALKING) {
            if (r == AutoMakeWalker.Result.STUCK) {
                LOG.info("[automake] tersangkut di {}, cari jalur lagi", client.player.blockPosition().toShortString());
            } else {
                triedStands.add(walkGoal); // hanya terpakai kalau dari sini bloknya tetap tidak terjangkau
            }
            phase = Phase.AIM;
            wait = 4; // biarkan berhenti penuh dan posisinya sampai ke server
        }
    }

    /** [automake-jalan] Tidak ada jalan ke blok ini: lupakan dan hitung ulang, kecuali kalau itu mesinnya. */
    private static void noPath(Minecraft client) {
        LOG.info("[automake] tidak ada jalan ke {}", placeText(op.place()));
        if (op.kind() == Kind.MACHINE) {
            finish(client, false, "Stopped: no path to " + placeText(op.place()));
            return;
        }
        blocked.add(op.place());
        if (op.kind() == Kind.WITHDRAW) {
            job = null;
        } else if (op.kind() == Kind.DEPOSIT) {
            depositTried = false;
        }
        op = null;
        phase = Phase.PLAN;
    }

    private static void open(Minecraft client) {
        BlockHitResult hit = hitFor(client, op.place());
        if (hit == null || client.gui.screen() != null) {
            phase = Phase.AIM;
            return;
        }
        if (client.player.isShiftKeyDown()) {
            return; // jongkok sambil memegang blok berarti menaruh blok, bukan membuka menu
        }
        if (!AutoMakeStations.freeHand(client, planKeys)) {
            finish(client, false, "Stopped: keep one inventory slot empty, chests only open with an empty hand");
            return;
        }
        client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
        swing(client);
        phase = Phase.WAIT_SCREEN;
        ticks = 0;
    }

    /** [automake-26.3] swing(hand) hanya ada di 26.2; di 26.3 ayunan ini cuma animasi lokal, jadi boleh dilewati. */
    private static void swing(Minecraft client) {
        try {
            net.minecraft.world.entity.LivingEntity.class.getMethod("swing", InteractionHand.class)
                    .invoke(client.player, InteractionHand.MAIN_HAND);
        } catch (ReflectiveOperationException ignored) {
            // 26.3
        }
    }

    private static void waitScreen(Minecraft client, ViewerConfig cfg) {
        if (client.gui.screen() instanceof AbstractContainerScreen<?> screen
                && client.player.containerMenu != client.player.inventoryMenu) {
            String title = screen.getTitle().getString();
            StationEntry st = op.place().station();
            boolean right = st == null
                    ? TrackedChestState.isStorageMenu(client.player.containerMenu)
                    && AutoMakeMath.machineTypeFromTitle(title) == null
                    : AutoMakeStations.KIND_MACHINE.equals(st.kind)
                    ? st.type.equals(AutoMakeMath.machineTypeFromTitle(title))
                    : isGrid(op.place()) ? AutoMakeMath.isGridTitle(title) : AutoMakeMath.isBarrelTitle(title);
            if (!right) {
                finishWithMenu(client, "Stopped: " + placeText(op.place()) + " opened \"" + title + "\" instead");
                return;
            }
            phase = Phase.OPERATE;
            sub = Sub.CLEAR;
            opTicks = 0;
            ticks = 0;
            retries = 0;
            pages = 0;
            craftsDone = 0;
            resetStuck();
            wait = Math.max(6, cfg.autoMakeActionDelay);
            return;
        }
        if (++ticks > OPEN_TIMEOUT) {
            if (++openTries >= 3) {
                finish(client, false, "Stopped: " + placeText(op.place()) + " did not open");
                return;
            }
            phase = Phase.AIM;
        }
    }

    private static void finishWithMenu(Minecraft client, String message) {
        phase = Phase.OPERATE;
        finish(client, false, message);
    }

    // ------------------------------------------------------------------ bekerja di dalam menu

    private static void operate(Minecraft client, ViewerConfig cfg, RecipeIndex index,
                                SlimefunStackFactory stacks, AbstractContainerMenu menu) {
        if (!menu.getCarried().isEmpty()) {
            // sisa prediksi klien sesudah klik tombol; server mengirim ulang isi yang benar
            if (++ticks > 200) {
                finish(client, false, "Stopped: an item is stuck on the cursor");
            }
            return;
        }
        switch (op.kind()) {
            case SCAN -> {
                if (isGrid(op.place())) {
                    scanGrid(client, cfg, stacks, menu);
                    return;
                }
                sync(client, cfg, stacks, menu);
                phase = Phase.CLOSE;
            }
            case WITHDRAW -> {
                if (isGrid(op.place())) {
                    withdrawGrid(client, cfg, stacks, menu);
                } else {
                    withdraw(client, cfg, stacks, menu);
                }
            }
            case DEPOSIT -> deposit(client, cfg, stacks, menu);
            case CLEAR -> clear(client, cfg, stacks, menu);
            case MACHINE -> machine(client, cfg, index, stacks, menu);
        }
    }

    private static void sync(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks, AbstractContainerMenu menu) {
        Place p = op.place();
        if (p.station() != null) {
            AutoMakeStations.syncBarrel(p.station(), menu, stacks);
            cfg.saveDefault();
        } else {
            ChestTarget target = TrackedChestState.targetFromEntry(p.chest());
            TrackedChestState.recordFreeSlots(cfg, target, menu, client.player.getInventory());
            TrackedChestState.updateCachedItems(cfg, target,
                    TrackedChestState.scanContainerMenu(menu, client.player.getInventory(), stacks),
                    System.currentTimeMillis(), true);
        }
    }

    private static RecipeIndex index() {
        return id.arunika.sfrecipes.SlimefunRecipeViewerClient.INDEX;
    }

    private static void withdraw(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks, AbstractContainerMenu menu) {
        int held = inventoryCounts(client, stacks).getOrDefault(op.key(), 0);
        StationEntry barrel = op.place().station();
        if (barrel != null && barrelBefore < 0 && AutoMakeStations.syncBarrel(barrel, menu, stacks)) {
            barrelBefore = barrel.stored;
            heldBefore = held;
        }
        int missing = op.need() - held;
        if (missing <= 0) {
            sync(client, cfg, stacks, menu);
            if (barrel != null && barrelBefore >= 0) {
                AutoMakeStations.settleBarrel(barrel, barrelBefore - (held - heldBefore));
                cfg.saveDefault();
            }
            phase = Phase.CLOSE;
            return;
        }
        List<Integer> slots = new ArrayList<>();
        if (op.place().station() != null) {
            // [automake-barrel] hanya dua slot hasil; barrel mengisinya lagi tiap beberapa tick
            for (int s : AutoMakeStations.BARREL_OUTPUT) {
                slots.add(s);
            }
        } else {
            for (int i = 0; i < containerSize(menu); i++) {
                slots.add(i);
            }
        }
        int slot = pick(menu, slots, op.key(), missing, stacks);
        if (slot >= 0) {
            if (!quickMove(client, menu, slot, cfg)) {
                sync(client, cfg, stacks, menu);
                if (refused) {
                    finish(client, false, "Stopped: could not take " + index().getDisplayName(op.key()) + " out of "
                            + placeText(op.place()) + ". The server or another mod blocks that slot; move the item to another slot");
                    return;
                }
                if (!makeRoom(client, cfg, stacks)) {
                    finish(client, false, fullText(client, cfg, "Inventory is full"));
                }
                return;
            }
            fullBuffers.remove(op.place()); // ada tempat lagi di peti ini
            ticks = 0;
            return;
        }
        if (op.place().station() == null || ++ticks > 100) {
            // isinya kurang dari catatan; catatan diperbarui, rencana dihitung ulang
            sync(client, cfg, stacks, menu);
            if (op.place().station() != null) {
                op.place().station().stored = 0;
            }
            phase = Phase.CLOSE;
        }
    }

    // ------------------------------------------------------------------ Network Grid

    private static final String GRID_FILTER_TEXT = "The Network Grid has a search filter on: right-click its filter button to clear it, then start again";

    private static boolean isGrid(Place p) {
        return p.station() != null && AutoMakeStations.KIND_GRID.equals(p.station().kind);
    }

    /**
     * [automake-grid] Grid tidak diperbarui selama tidak ada yang membukanya, jadi yang pertama tampil bisa basi; klik
     * halaman memaksanya menghitung ulang. Sesudah itu mundur ke halaman 1 lalu maju satu per satu.
     *
     * @return true kalau halaman yang tampil sudah benar dan boleh dibaca
     */
    private static boolean gridReady(Minecraft client, ViewerConfig cfg, AbstractContainerMenu menu) {
        int[] page = AutoMakeStations.gridPage(menu);
        if (gridStage == GridStage.REFRESH || (gridStage == GridStage.REWIND && page != null && page[0] > 1)) {
            gridStage = GridStage.REWIND;
            turnGrid(client, cfg, menu, AutoMakeStations.GRID_PREVIOUS);
            return false;
        }
        gridStage = GridStage.FORWARD;
        // halaman berikutnya belum datang dari server; jangan klik dua kali supaya tidak ada halaman yang terlewat
        return page == null || page[0] >= gridWanted || ++ticks > 60;
    }

    /** False kalau sudah di halaman terakhir. */
    private static boolean nextGridPage(Minecraft client, ViewerConfig cfg, AbstractContainerMenu menu) {
        int[] page = AutoMakeStations.gridPage(menu);
        if (page == null || page[0] >= page[1]) {
            return false;
        }
        gridWanted = page[0] + 1;
        turnGrid(client, cfg, menu, AutoMakeStations.GRID_NEXT);
        return true;
    }

    private static void turnGrid(Minecraft client, ViewerConfig cfg, AbstractContainerMenu menu, int slot) {
        click(client, menu, slot, 0, ContainerInput.PICKUP);
        ticks = 0;
        wait = Math.max(20, cfg.autoMakeActionDelay);
    }

    private static void scanGrid(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks, AbstractContainerMenu menu) {
        if (!gridReady(client, cfg, menu)) {
            return;
        }
        if (AutoMakeStations.gridFiltered(menu)) {
            finish(client, false, GRID_FILTER_TEXT);
            return;
        }
        gridSeen.putAll(AutoMakeStations.readGrid(menu, stacks));
        if (nextGridPage(client, cfg, menu)) {
            return;
        }
        gridBlank = gridSeen.isEmpty();
        StationEntry grid = op.place().station();
        grid.items = new LinkedHashMap<>(gridSeen);
        grid.lastSyncMs = System.currentTimeMillis();
        cfg.saveDefault();
        LOG.info("[automake] network berisi {} jenis barang", gridSeen.size());
        phase = Phase.CLOSE;
    }

    /** [automake-grid] Shift + klik di grid mengirim barang langsung ke inventori: satu tumpukan, atau satu biji. */
    private static void withdrawGrid(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks, AbstractContainerMenu menu) {
        Map<String, Integer> items = op.place().station().items;
        int held = inventoryCounts(client, stacks).getOrDefault(op.key(), 0);
        if (gridExpect > 0) {
            // klien menebak dulu sebelum server menjawab, jadi tunggu jumlahnya masuk dan berhenti berubah
            stableTicks = held == lastTracked ? stableTicks + 1 : 0;
            lastTracked = held;
            int got = held - gridHeld;
            if (got > 0 && stableTicks >= (got >= gridExpect ? 3 : 30)) {
                items.merge(op.key(), -got, Integer::sum);
                gridExpect = 0;
                gridTries = 0;
                ticks = 0;
                wait = cfg.autoMakeMoveDelay;
            } else if (++ticks > 80) {
                gridExpect = 0;
                ticks = 0;
                if (++gridTries >= 3) {
                    LOG.info("[automake] network tidak memberi {}", op.key());
                    closeGrid(cfg, items, true);
                }
            }
            return;
        }
        int missing = op.need() - held;
        if (missing <= 0) {
            closeGrid(cfg, items, false);
            return;
        }
        if (!gridReady(client, cfg, menu)) {
            return;
        }
        for (int slot = 0; slot < 54; slot++) {
            int there = AutoMakeStations.gridAmount(menu, slot);
            if (there <= 0 || !op.key().equals(stacks.identifyIngredient(menu.getSlot(slot).getItem()))) {
                continue;
            }
            int max = maxStackOf(op.key(), stacks);
            boolean full = missing > 8 || max == 1;
            int amount = full ? Math.min(max, there) : 1;
            if (!roomFor(client, stacks, op.key(), amount)) {
                if (!makeRoom(client, cfg, stacks)) {
                    finish(client, false, fullText(client, cfg, "Inventory is full"));
                }
                return;
            }
            boolean advanced = client.gui.screen() != null
                    && AutoMakeMath.isAdvancedGrid(client.gui.screen().getTitle().getString());
            // angka di grid bisa terlambat sesudah klik sebelumnya, jadi hanya klik pertama yang boleh menaikkan catatan
            items.merge(op.key(), there, gridFresh ? (old, now) -> now : Math::min);
            gridFresh = false;
            gridHeld = held;
            gridExpect = amount;
            lastTracked = -1;
            stableTicks = 0;
            ticks = 0;
            click(client, menu, slot, AutoMakeMath.gridButton(advanced, full), ContainerInput.QUICK_MOVE);
            return;
        }
        if (AutoMakeStations.gridFiltered(menu)) {
            finish(client, false, GRID_FILTER_TEXT);
            return;
        }
        if (++ticks > 20 && !nextGridPage(client, cfg, menu)) {
            closeGrid(cfg, items, true); // tidak ada lagi di network; rencana dihitung ulang
        }
    }

    private static void closeGrid(ViewerConfig cfg, Map<String, Integer> items, boolean gone) {
        if (gone || items.getOrDefault(op.key(), 0) <= 0) {
            items.remove(op.key());
        }
        cfg.saveDefault();
        phase = Phase.CLOSE;
    }

    /** Barang dari grid berketerangan tambahan, jadi tumpukan yang sama dicari lewat kuncinya. Satu slot tetap kosong. */
    private static boolean roomFor(Minecraft client, SlimefunStackFactory stacks, String key, int amount) {
        int empty = 0;
        int merge = 0;
        for (ItemStack held : client.player.getInventory().getNonEquipmentItems()) {
            if (held.isEmpty()) {
                empty++;
            } else if (key.equals(stacks.identifyIngredient(held))) {
                merge += held.getMaxStackSize() - held.getCount();
            }
        }
        return empty >= 2 || merge >= amount;
    }

    private static void deposit(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks, AbstractContainerMenu menu) {
        for (int i = containerSize(menu); i < menu.slots.size(); i++) {
            String key = stacks.identifyIngredient(menu.getSlot(i).getItem());
            if (key == null || !planKeys.contains(key) || depositKeep.contains(key)) {
                continue;
            }
            if (returning && !returnable(key, inventoryCounts(client, stacks), menu.getSlot(i).getItem().getCount())) {
                continue;
            }
            if (quickMove(client, menu, i, cfg)) {
                return;
            }
            fullBuffers.add(op.place());
            depositTried = false; // coba peti penyangga lain kalau ada
            storeAll = depositKeep.isEmpty();
            returned = false;
            break;
        }
        setStatus(returning ? "Returning leftover materials" : "Storing finished items");
        sync(client, cfg, stacks, menu);
        phase = Phase.CLOSE;
    }

    /** [automake-sisa-bahan] Sisa yang dibawa AutoMake sendiri dan boleh disimpan tanpa mengurangi bawaan pemain. */
    private static boolean returnable(String key, Map<String, Integer> inv, int amount) {
        return touched.contains(key) && treeKeys.contains(key) && !targets.containsKey(key)
                && inv.getOrDefault(key, 0) - amount >= carried.getOrDefault(key, 0);
    }

    /** Jumlah putaran mesin sejak mulai. */
    public static int rounds() {
        return rounds;
    }

    /** [automake-sisa] Pindahkan semua isi slot bahan mesin ke inventori. */
    private static void clear(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks, AbstractContainerMenu menu) {
        for (int i = 0; i < INPUTS; i++) {
            if (menu.getSlot(i).hasItem()) {
                String key = stacks.identifyIngredient(menu.getSlot(i).getItem());
                if (key != null) {
                    touched.add(key);
                }
                if (!quickMove(client, menu, i, cfg)) {
                    leaveInMachine(client, cfg, stacks);
                }
                return;
            }
        }
        resetStuck();
        markEmptied(cfg);
        phase = Phase.CLOSE;
    }

    private static void markEmptied(ViewerConfig cfg) {
        op.place().station().lastSyncMs = System.currentTimeMillis();
        cfg.saveDefault();
    }

    /** Isi mesin tidak muat di inventori: simpan ke penyangga, lalu kembali mengambil sisanya. */
    private static void leaveInMachine(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks) {
        Place machine = op.place();
        if (makeRoom(client, cfg, stacks)) {
            toClear.addFirst(machine);
        } else {
            finish(client, false, "Inventory is full: some items are still in the "
                    + AutoMakeMath.machineName(machine.station().type));
        }
    }

    /** False kalau tidak ada penyangga, tidak ada yang bisa disimpan, atau sudah dicoba berkali-kali. */
    private static boolean makeRoom(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks) {
        if (++roomTries > 6 || bufferFor(client, cfg) == null || !hasDepositable(client, stacks, Set.of())) {
            return false;
        }
        LOG.info("[automake] inventori penuh, simpan ke penyangga dulu");
        job = null;
        storeAll = true;
        phase = Phase.CLOSE;
        return true;
    }

    private static void machine(Minecraft client, ViewerConfig cfg, RecipeIndex index,
                                SlimefunStackFactory stacks, AbstractContainerMenu menu) {
        switch (sub) {
            case CLEAR, UNLOAD -> {
                for (int i = 0; i < INPUTS; i++) {
                    if (menu.getSlot(i).hasItem()) {
                        if (!quickMove(client, menu, i, cfg)) {
                            depositTried = false;
                            leaveInMachine(client, cfg, stacks);
                        }
                        return;
                    }
                }
                resetStuck();
                if (sub == Sub.CLEAR) {
                    op.place().station().lastSyncMs = 0; // mulai berisi bahan
                    cfg.saveDefault();
                    sub = Sub.LOAD;
                    return;
                }
                depositTried = false;
                if (craftsDone > 0) {
                    failures = 0;
                    roomTries = 0;
                }
                job = null;
                markEmptied(cfg);
                phase = Phase.CLOSE;
            }
            case LOAD -> {
                Map<String, Integer> loaded = machineCounts(menu, stacks);
                for (Map.Entry<String, Integer> e : job.perCraft().entrySet()) {
                    int short_ = e.getValue() * job.crafts() - loaded.getOrDefault(e.getKey(), 0);
                    if (short_ <= 0) {
                        continue;
                    }
                    List<Integer> slots = new ArrayList<>();
                    for (int i = containerSize(menu); i < menu.slots.size(); i++) {
                        slots.add(i);
                    }
                    int slot = pick(menu, slots, e.getKey(), short_, stacks);
                    if (slot < 0 || !quickMove(client, menu, slot, cfg)) {
                        LOG.info("[automake] bahan {} kurang {} saat mengisi", e.getKey(), short_);
                        sub = Sub.UNLOAD;
                        if (++failures > 3) {
                            finish(client, false, "Stopped: could not load " + index.getDisplayName(e.getKey()));
                        }
                    }
                    return;
                }
                sub = Sub.SELECT;
                ticks = 0;
                wait = Math.max(5, cfg.autoMakeActionDelay);
            }
            case SELECT -> {
                // server mungkin menolak sebagian perpindahan; pastikan isinya masih lengkap
                if (AutoMakeMath.craftable(job.perCraft(), machineCounts(menu, stacks)) < job.crafts() - craftsDone) {
                    sub = Sub.LOAD;
                    return;
                }
                for (int slot : PREVIEWS) {
                    if (job.itemKey().equals(stacks.identifyIngredient(menu.getSlot(slot).getItem()))) {
                        click(client, menu, slot, 0, ContainerInput.PICKUP);
                        sub = Sub.SELECTED;
                        ticks = 0;
                        wait = Math.max(5, cfg.autoMakeActionDelay);
                        return;
                    }
                }
                if (++ticks > 60 && pages < 8
                        && stacks.identifyIngredient(menu.getSlot(PREVIEWS[PREVIEWS.length - 1]).getItem()) != null) {
                    pages++;
                    ticks = 0;
                    click(client, menu, SCROLL_DOWN, 0, ContainerInput.PICKUP);
                    wait = Math.max(15, cfg.autoMakeActionDelay);
                } else if (ticks > 200) {
                    finish(client, false, "Stopped: " + AutoMakeMath.machineName(job.machine().type)
                            + " does not offer " + index.getDisplayName(job.itemKey()));
                }
            }
            case SELECTED -> {
                if (job.itemKey().equals(stacks.identifyIngredient(menu.getSlot(CHOICE).getItem()))) {
                    sub = Sub.CRAFT;
                } else if (++ticks > 100) {
                    sub = Sub.SELECT;
                    ticks = 0;
                }
            }
            case CRAFT -> {
                int remaining = job.crafts() - craftsDone;
                CraftClick c = AutoMakeMath.chooseClick(remaining,
                        AutoMakeMath.craftable(job.perCraft(), machineCounts(menu, stacks)));
                if (c == null) {
                    sub = Sub.UNLOAD;
                    return;
                }
                if (retries % 2 == 1) {
                    c = CraftClick.ONE; // [daya-sebagian] mesin menolak klik besar walau dayanya cukup untuk satu craft
                }
                trackedBefore = machineCounts(menu, stacks).getOrDefault(trackedKey(), 0);
                lastTracked = trackedBefore;
                stableTicks = 0;
                ticks = 0;
                LOG.info("[automake] klik {} sisa={}", c, remaining);
                click(client, menu, CRAFT, c.button, c.shift ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
                sub = Sub.CONFIRM;
                wait = 2;
            }
            case CONFIRM -> {
                // [automake-bukti] craft dihitung dari bahan yang benar-benar berkurang, bukan dari jumlah klik
                int now = machineCounts(menu, stacks).getOrDefault(trackedKey(), 0);
                stableTicks = now == lastTracked ? stableTicks + 1 : 0;
                lastTracked = now;
                int made = (trackedBefore - now) / job.perCraft().get(trackedKey());
                if (made > 0 && stableTicks >= 3) {
                    craftsDone += made;
                    totalCrafts += made;
                    retries = 0;
                    LOG.info("[automake] jadi {} craft ({}/{})", made, craftsDone, job.crafts());
                    setStatus("Crafting " + index.getDisplayName(job.itemKey()) + " "
                            + craftsDone + "/" + job.crafts());
                    sub = Sub.CRAFT;
                    wait = cfg.autoMakeActionDelay;
                } else if (++ticks > 60) {
                    // daya kurang: server menolak klik tanpa memakan bahan, jadi aman dicoba lagi
                    if (++retries > MAX_CRAFT_RETRIES) {
                        finish(client, false, "Stopped: " + AutoMakeMath.machineName(job.machine().type)
                                + " is not crafting. Check its energy and your research");
                        return;
                    }
                    setStatus("Waiting for " + AutoMakeMath.machineName(job.machine().type) + " energy");
                    sub = Sub.CRAFT;
                    wait = Math.max(20, cfg.autoMakeActionDelay);
                }
            }
        }
    }

    private static String trackedKey() {
        return job.perCraft().keySet().iterator().next();
    }

    // ------------------------------------------------------------------ klik

    /**
     * Shift-klik satu slot. False kalau slot yang sama sudah diklik berkali-kali tanpa berkurang,
     * artinya tujuan penuh.
     */
    private static boolean quickMove(Minecraft client, AbstractContainerMenu menu, int slot, ViewerConfig cfg) {
        int count = menu.getSlot(slot).getItem().getCount();
        refused = false;
        if (slot < containerSize(menu) && !keepsHandFree(client, menu.getSlot(slot).getItem())) {
            resetStuck();
            return false;
        }
        if (slot == lastClickSlot && count == lastClickCount) {
            if (++stuckClicks >= 4) {
                LOG.info("[automake] klik di slot {} ({}) ditolak 4 kali", slot, menu.getSlot(slot).getItem().getHoverName().getString());
                refused = true;
                resetStuck();
                return false;
            }
        } else {
            stuckClicks = 0;
        }
        lastClickSlot = slot;
        lastClickCount = count;
        click(client, menu, slot, 0, ContainerInput.QUICK_MOVE);
        wait = cfg.autoMakeMoveDelay;
        return true;
    }

    /** [automake-tangan] True kalau sesudah {@code st} masuk inventori masih ada satu slot kosong untuk membuka peti. */
    private static boolean keepsHandFree(Minecraft client, ItemStack st) {
        int empty = 0;
        int merge = 0;
        for (ItemStack held : client.player.getInventory().getNonEquipmentItems()) {
            if (held.isEmpty()) {
                empty++;
            } else if (ItemStack.isSameItemSameComponents(held, st)) {
                merge += held.getMaxStackSize() - held.getCount();
            }
        }
        return empty >= 2 || merge >= st.getCount();
    }

    private static void resetStuck() {
        stuckClicks = 0;
        lastClickSlot = -1;
        lastClickCount = -1;
    }

    private static void click(Minecraft client, AbstractContainerMenu menu, int slot, int button, ContainerInput type) {
        SlotLockCompat.clicking(menu.getSlot(0));
        try {
            client.gameMode.handleContainerInput(menu.containerId, slot, button, type, client.player);
        } finally {
            SlotLockCompat.clicking(null);
        }
    }

    private static int pick(AbstractContainerMenu menu, List<Integer> slots, String key, int need,
                            SlimefunStackFactory stacks) {
        int[] counts = new int[slots.size()];
        for (int i = 0; i < counts.length; i++) {
            ItemStack st = menu.getSlot(slots.get(i)).getItem();
            counts[i] = key.equals(stacks.identifyIngredient(st)) ? st.getCount() : 0;
        }
        int at = AutoMakeMath.pickStack(counts, need);
        return at < 0 ? -1 : slots.get(at);
    }

    // ------------------------------------------------------------------ stok

    private static int containerSize(AbstractContainerMenu menu) {
        return menu.slots.size() - 36;
    }

    private static Map<String, Integer> machineCounts(AbstractContainerMenu menu, SlimefunStackFactory stacks) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < INPUTS; i++) {
            Slot s = menu.getSlot(i);
            String key = stacks.identifyIngredient(s.getItem());
            if (key != null) {
                out.merge(key, s.getItem().getCount(), Integer::sum);
            }
        }
        return out;
    }

    private static Map<String, Integer> inventoryCounts(Minecraft client, SlimefunStackFactory stacks) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (ItemStack st : client.player.getInventory().getNonEquipmentItems()) {
            String key = stacks.identifyIngredient(st);
            if (key != null) {
                out.merge(key, st.getCount(), Integer::sum);
            }
        }
        return out;
    }

    private static int usableSlots(Minecraft client, SlimefunStackFactory stacks, Set<String> keys) {
        int n = 0;
        for (ItemStack st : client.player.getInventory().getNonEquipmentItems()) {
            if (st.isEmpty() || keys.contains(stacks.identifyIngredient(st))) {
                n++;
            }
        }
        return n;
    }

    private static boolean hasDepositable(Minecraft client, SlimefunStackFactory stacks, Set<String> keep) {
        for (ItemStack st : client.player.getInventory().getNonEquipmentItems()) {
            String key = stacks.identifyIngredient(st);
            if (key != null && planKeys.contains(key) && !keep.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private static int maxStackOf(String key, SlimefunStackFactory stacks) {
        ItemStack st = key.startsWith("minecraft:") ? stacks.getStackForVanilla(key, 1) : stacks.getStackForSlimefun(key, 1);
        return st == null || st.isEmpty() ? 64 : Math.max(1, st.getMaxStackSize());
    }

    private static Map<String, Integer> perCraft(RecipeDef recipe) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (SlotIngredient s : recipe.grid()) {
            if (s != null && s.id() != null && !s.id().isEmpty()) {
                out.merge(s.id(), Math.max(1, s.count()), Integer::sum);
            }
        }
        return out;
    }

    private static Map<String, Integer> contents(Place p) {
        if (isGrid(p)) {
            return p.station().items;
        }
        if (p.station() != null) {
            return p.station().type == null || p.station().stored <= 0
                    ? Map.of() : Map.of(p.station().type, p.station().stored);
        }
        return p.chest().items == null ? Map.of() : p.chest().items;
    }

    /** Barrel dan peti terlacak yang aktif dan bisa dipakai: terjangkau, atau cukup dekat untuk didatangi. */
    private static List<Place> sources(Minecraft client, ViewerConfig cfg) {
        String server = TrackedChestState.resolveServerId(client);
        List<Place> out = new ArrayList<>();
        List<Place> grids = new ArrayList<>();
        for (StationEntry e : AutoMakeStations.forServer(cfg, server)) {
            if (AutoMakeStations.KIND_BARREL.equals(e.kind)) {
                addIfUsable(client, cfg, out, new Place(e, null));
            } else if (AutoMakeStations.KIND_GRID.equals(e.kind)) {
                addIfUsable(client, cfg, grids, new Place(e, null));
            }
        }
        if (!grids.isEmpty()) {
            out.add(gridFor(client, grids)); // dua grid di network yang sama menampilkan isi yang sama, jadi pakai satu saja
        }
        if (cfg.plannerUseTrackedChest) {
            for (TrackedChestEntry e : TrackedChestState.entriesForServer(cfg, server)) {
                if (e.enabled) {
                    addIfUsable(client, cfg, out, new Place(null, e));
                }
            }
        }
        return out;
    }

    /** Grid yang sama dipakai sepanjang putaran: yang terdekat dari titik awal, bukan dari posisi sekarang. */
    private static Place gridFor(Minecraft client, List<Place> grids) {
        Vec3 from = isRunning() && origin != null ? origin : client.player.position();
        Place best = grids.get(0);
        for (Place p : grids) {
            if (from.distanceToSqr(Vec3.atCenterOf(p.positions().get(0)))
                    < from.distanceToSqr(Vec3.atCenterOf(best.positions().get(0)))) {
                best = p;
            }
        }
        return best;
    }

    private static void addIfUsable(Minecraft client, ViewerConfig cfg, List<Place> out, Place p) {
        if (!blocked.contains(p) && usable(client, cfg, p)) {
            out.add(p);
        }
    }

    private static boolean usable(Minecraft client, ViewerConfig cfg, Place p) {
        return hitFor(client, p) != null || inWalkRange(client, cfg, p);
    }

    private static boolean inWalkRange(Minecraft client, ViewerConfig cfg, Place p) {
        if (cfg.autoMakeWalkRange <= 0 || client.level == null || client.player == null
                || !client.level.dimension().identifier().toString().equals(p.dimension())) {
            return false;
        }
        Vec3 from = isRunning() && origin != null ? origin : client.player.position();
        return from.distanceTo(Vec3.atCenterOf(p.positions().get(0))) <= cfg.autoMakeWalkRange;
    }

    private static double distance(Minecraft client, Place p) {
        return client.player.position().distanceTo(Vec3.atCenterOf(p.positions().get(0)));
    }

    private static Place nearest(Minecraft client, Iterable<Place> places) {
        Place best = null;
        for (Place p : places) {
            if (best == null || distance(client, p) < distance(client, best)) {
                best = p;
            }
        }
        return best;
    }

    /** Utamakan yang terjangkau dari sini, lalu yang terdekat dan cukup isinya, lalu yang isinya terbanyak. */
    private static Place pickSource(Minecraft client, ViewerConfig cfg, String key, int missing) {
        Place best = null;
        double bestScore = Double.MAX_VALUE;
        for (Place p : sources(client, cfg)) {
            int have = contents(p).getOrDefault(key, 0);
            if (have <= 0) {
                continue;
            }
            double score = (hitFor(client, p) != null ? 0 : 1.0E9)
                    + (have >= missing ? distance(client, p) : 1.0E6 - Math.min(have, 900000));
            if (score < bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return best;
    }

    /** Mesin untuk langkah ini yang benar-benar ada jalannya; yang buntu dicatat supaya tidak dipilih lagi. */
    private static StationEntry walkableMachine(Minecraft client, ViewerConfig cfg, String recipeType) {
        StationEntry e;
        while ((e = machineFor(client, cfg, recipeType)) != null) {
            Place p = new Place(e, null);
            if (hitFor(client, p) != null || AutoMakeWalker.find(client, p.positions()) != null) {
                return e;
            }
            blocked.add(p);
        }
        return null;
    }

    private static String missingText(ViewerConfig cfg, List<String> missing) {
        return (cfg.autoMakeWalkRange > 0 ? "Missing within " + cfg.autoMakeWalkRange + " blocks: "
                : "Missing within reach: ") + shorten(missing) + blockedText()
                + (gridBlank ? ". The Network Grid shows no items: check its search filter" : "");
    }

    private static String blockedText() {
        return blocked.isEmpty() ? "" : " (no path to " + placeText(blocked.iterator().next()) + ")";
    }

    private static Map<String, Integer> stock(Minecraft client, ViewerConfig cfg, Map<String, Integer> inv) {
        Map<String, Integer> stock = new LinkedHashMap<>(inv);
        for (Place p : sources(client, cfg)) {
            contents(p).forEach((k, v) -> stock.merge(k, v, Integer::sum));
        }
        return stock;
    }

    // ------------------------------------------------------------------ [automake-puncak] perkiraan ruang

    /** Slot tambahan yang diperlukan pada puncaknya, dan slot yang tersedia di penyangga dan inventori. */
    public record Storage(int needed, int free, int buffers) {
        public String text() {
            String s = "Buffer space: needs about " + needed + " slots, " + free + " free";
            int more = (needed - free + 53) / 54;
            return needed <= free ? s : s + " (add " + more + " empty double chest" + (more == 1 ? ")" : "s)");
        }
    }

    /** Untuk layar AutoMake, dihitung dari catatan terakhir tanpa membuka apa pun. */
    public record Preview(List<String> missing, Storage storage) {
    }

    /** Null kalau belum ada target. */
    public static Preview preview(Minecraft client, ViewerConfig cfg, RecipeIndex index, SlimefunStackFactory stacks) {
        if (client.player == null || client.level == null || !PlannerState.hasActivePlan(cfg)) {
            return null;
        }
        PlanResult plan = CraftPlanner.planMulti(index, PlannerState.getTargets(cfg),
                stock(client, cfg, inventoryCounts(client, stacks)), Set.of(),
                PlannerState.automatedSet(cfg), true, PlannerState.autoMakeRecipesMap(index, cfg));
        List<String> missing = new ArrayList<>();
        for (RawMaterial rm : plan.rawMaterials()) {
            if (rm.remaining() > 0) {
                missing.add(rm.remaining() + "x " + rm.displayName());
            }
        }
        return new Preview(missing, storage(client, cfg, stacks, plan));
    }

    private static Storage storage(Minecraft client, ViewerConfig cfg, SlimefunStackFactory stacks, PlanResult plan) {
        Map<String, Integer> sizes = new java.util.HashMap<>();
        // [alat-sedikit] alat dibuat lalu langsung dipakai, jadi tidak menumpuk di penyangga
        plan.steps().stream().filter(AutoMakeMath::isToolStep).filter(s -> !plan.targets().containsKey(s.itemKey()))
                .forEach(s -> sizes.put(s.itemKey(), Integer.MAX_VALUE / 2));
        java.util.function.ToIntFunction<String> max = k -> sizes.computeIfAbsent(k, x -> maxStackOf(x, stacks));
        Map<String, Integer> inside = inventoryCounts(client, stacks);
        Map<String, Integer> outside = new LinkedHashMap<>();
        int free = 0;
        int buffers = 0;
        for (Place p : sources(client, cfg)) {
            boolean buffer = p.chest() != null && p.chest().buffer;
            contents(p).forEach((k, v) -> (buffer ? inside : outside).merge(k, v, Integer::sum));
            if (buffer) {
                buffers++;
                free += p.chest().freeSlots >= 0 ? p.chest().freeSlots
                        : Math.max(0, (p.chest().hasPair ? 54 : 27) - AutoMakeMath.slotsFor(contents(p), max));
            }
        }
        int empty = 0;
        for (ItemStack st : client.player.getInventory().getNonEquipmentItems()) {
            empty += st.isEmpty() ? 1 : 0;
        }
        free += Math.max(0, empty - 18); // separuh inventori dipakai untuk membawa bahan dan hasil
        int peak = AutoMakeMath.peakExtraSlots(plan.steps(), outside, inside, max);
        return new Storage(peak + peak / 10, free, buffers); // tumpukan yang tidak penuh memakan tempat lebih
    }

    private static String fullText(Minecraft client, ViewerConfig cfg, String otherwise) {
        long buffers = sources(client, cfg).stream().filter(p -> p.chest() != null && p.chest().buffer).count();
        if (buffers > 0 && bufferFor(client, cfg) == null) {
            return (buffers == 1 ? "The buffer chest is full" : "All " + buffers + " buffer chests are full")
                    + ": turn on another buffer chest, then start again to continue";
        }
        return otherwise + ": free some slots or turn on a buffer chest";
    }

    private static Place bufferFor(Minecraft client, ViewerConfig cfg) {
        List<Place> near = new ArrayList<>();
        List<Place> far = new ArrayList<>();
        for (Place p : sources(client, cfg)) {
            if (p.chest() != null && p.chest().buffer && !fullBuffers.contains(p)) {
                (hitFor(client, p) != null ? near : far).add(p);
            }
        }
        return nearest(client, near.isEmpty() ? far : near);
    }

    private static StationEntry machineFor(Minecraft client, ViewerConfig cfg, String recipeType) {
        List<Place> far = new ArrayList<>();
        for (StationEntry e : AutoMakeStations.forServer(cfg, TrackedChestState.resolveServerId(client))) {
            Place p = new Place(e, null);
            if (AutoMakeStations.KIND_MACHINE.equals(e.kind) && e.type.equals(recipeType)
                    && !blocked.contains(p) && usable(client, cfg, p)) {
                if (hitFor(client, p) != null) {
                    return e;
                }
                far.add(p);
            }
        }
        Place best = nearest(client, far);
        return best == null ? null : best.station();
    }

    /** Untuk layar AutoMake: apakah blok ini bisa dipakai dari posisi sekarang. */
    public static boolean inReach(Minecraft client, StationEntry e) {
        return hitFor(client, new Place(e, null)) != null;
    }

    public static boolean inReach(Minecraft client, TrackedChestEntry e) {
        return hitFor(client, new Place(null, e)) != null;
    }

    /** Untuk layar AutoMake: tidak terjangkau dari sini, tetapi cukup dekat untuk didatangi. */
    public static boolean canWalkTo(Minecraft client, ViewerConfig cfg, StationEntry e) {
        return inWalkRange(client, cfg, new Place(e, null));
    }

    public static boolean canWalkTo(Minecraft client, ViewerConfig cfg, TrackedChestEntry e) {
        return inWalkRange(client, cfg, new Place(null, e));
    }

    private static String placeText(Place p) {
        BlockPos pos = p.positions().get(0);
        String name = p.station() == null ? "Chest"
                : AutoMakeStations.KIND_MACHINE.equals(p.station().kind)
                ? AutoMakeMath.machineName(p.station().type) : isGrid(p) ? "Network Grid" : "Fluffy Barrel";
        return name + " (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }

    private static String shorten(List<String> parts) {
        int limit = 5;
        if (parts.size() <= limit) {
            return String.join(", ", parts);
        }
        return String.join(", ", parts.subList(0, limit)) + " +" + (parts.size() - limit) + " more";
    }
}
