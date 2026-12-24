package id.arunika.sfrecipes.automake;

import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * [automake] Hitungan murni untuk AutoMake, tanpa kelas Minecraft supaya bisa diuji lewat JUnit.
 */
public final class AutoMakeMath {
    /** [automake-batas] Daya penuh 4096 J dibagi 8 J per craft = 512 craft per klik. */
    public static final int MAX_CRAFTS_PER_CLICK = 512;
    public static final int MACHINE_INPUT_SLOTS = 36;

    /** [automake-mesin] Jenis resep -> judul menu Fast Machine. Semuanya bertata letak slot sama. */
    private static final Map<String, String> MACHINE_TITLES = new LinkedHashMap<>();

    static {
        MACHINE_TITLES.put("ENHANCED_CRAFTING_TABLE", "Fast Enhanced Crafting Table");
        MACHINE_TITLES.put(CraftPlanner.VANILLA_CRAFTING, "Fast Crafting Table"); // [alat-vanilla]
        MACHINE_TITLES.put("SMELTERY", "Fast Smeltery");
        MACHINE_TITLES.put("COMPRESSOR", "Fast Compressor");
        MACHINE_TITLES.put("GRIND_STONE", "Fast Grind Stone");
        MACHINE_TITLES.put("ORE_CRUSHER", "Fast Ore Crusher");
        MACHINE_TITLES.put("PRESSURE_CHAMBER", "Fast Pressure Chamber");
        MACHINE_TITLES.put("ARMOR_FORGE", "Fast Armor Forge");
        MACHINE_TITLES.put("MAGIC_WORKBENCH", "Fast Magic Workbench");
        MACHINE_TITLES.put("JUICER", "Fast Juicer");
        MACHINE_TITLES.put("ANCIENT_ALTAR", "Fast Ancient Altar");
        // [automake-network] meja kerja Networks, turunan BaseFastMachine yang sama
        MACHINE_TITLES.put("NTW_QUANTUM_WORKBENCH", "Fast Quantum Workbench");
        MACHINE_TITLES.put("NTW_EXPANSION_WORKBENCH", "Fast Expansion Workbench");
        // [automake-drawer] beda dari meja manualnya: drawer yang sudah terikat data ditolak, jadi hanya membuat yang baru
        MACHINE_TITLES.put("NTW_STORAGE_UNIT_UPGRADE_TABLE", "Fast Storage Upgrade Table");
        // [kartu-mob] daya penuhnya hanya cukup 10 craft, sisanya menunggu daya terisi lagi
        MACHINE_TITLES.put("IE_MOB_DATA_INFUSER", "Fast Mob Data Infuser");
    }

    /** [isi-tersimpan] Penanda Networks pada Quantum Storage, Cell, Cargo Storage Unit, dan Blueprint yang ada isinya. */
    private static final Set<String> CONTENT_KEYS = Set.of("quantum_storage", "cell_uuid", "container_id", "ntw_blueprint");

    /** [isi-tersimpan] Fast Machine menolak item yang data tambahannya beda dari resep, jadi yang berisi bukan bahan. */
    public static boolean holdsContents(Iterable<String> dataKeys) {
        for (String k : dataKeys) {
            if (CONTENT_KEYS.contains(k.substring(k.indexOf(':') + 1).toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static final Pattern STORED = Pattern.compile(":\\s*([0-9][0-9.,]*)\\s*/");

    private AutoMakeMath() {
    }

    /** Tombol craft Fast Machine: klik kiri 1, kanan 16, Shift + kiri 64, Shift + kanan sebanyak mungkin. */
    public enum CraftClick {
        ONE(1, 0, false),
        SIXTEEN(16, 1, false),
        STACK(64, 0, true),
        MAX(MAX_CRAFTS_PER_CLICK, 1, true);

        public final int amount;
        public final int button;
        public final boolean shift;

        CraftClick(int amount, int button, boolean shift) {
            this.amount = amount;
            this.button = button;
            this.shift = shift;
        }
    }

    /**
     * [automake-klik] Klik terbesar yang tidak membuat lebih dari {@code remaining}. Shift + klik kanan
     * memakai semua bahan di mesin, jadi hanya dipakai kalau isi mesin tidak melebihi sisa kebutuhan.
     */
    public static CraftClick chooseClick(int remaining, int craftableNow) {
        if (remaining <= 0 || craftableNow <= 0) {
            return null;
        }
        if (Math.min(craftableNow, MAX_CRAFTS_PER_CLICK) <= remaining) {
            return CraftClick.MAX;
        }
        if (remaining >= 64) {
            return CraftClick.STACK;
        }
        if (remaining >= 16) {
            return CraftClick.SIXTEEN;
        }
        return CraftClick.ONE;
    }

    /** Berapa kali resep bisa dibuat dari {@code have}. */
    public static int craftable(Map<String, Integer> perCraft, Map<String, Integer> have) {
        if (perCraft == null || perCraft.isEmpty()) {
            return 0;
        }
        int best = Integer.MAX_VALUE;
        for (Map.Entry<String, Integer> e : perCraft.entrySet()) {
            best = Math.min(best, have.getOrDefault(e.getKey(), 0) / Math.max(1, e.getValue()));
        }
        return best;
    }

    /** Slot yang dipakai bahan untuk {@code crafts} kali craft. */
    public static int ingredientStacks(int crafts, Map<String, Integer> perCraft, Map<String, Integer> maxStack) {
        long total = 0;
        for (Map.Entry<String, Integer> e : perCraft.entrySet()) {
            int stack = Math.max(1, maxStack.getOrDefault(e.getKey(), 64));
            long need = (long) crafts * e.getValue();
            total += (need + stack - 1) / stack;
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    private static final long FRESH_MS = 2 * 60 * 60 * 1000L;
    private static final Pattern GRID_AMOUNT = Pattern.compile("(\\d[\\d.,]*)\\s*$");
    private static final Pattern GRID_PAGE = Pattern.compile("(\\d{1,6})\\s*/\\s*(\\d{1,6})\\s*$");

    /**
     * [automake-putaran] Jumlah craft terbesar untuk satu putaran: dibatasi kebutuhan, stok, 512 per klik,
     * dan jumlah slot yang bisa dibawa. Satu slot tambahan per bahan disisakan untuk tumpukan yang tidak pas;
     * sisa itu tetap ada sesudah craft, jadi hasil dan sisa bahan harus muat BERSAMAAN di inventori.
     *
     * @param held bahan yang sudah ada di inventori; kelebihannya juga memakan tempat
     */
    public static int roundSize(
            int wanted,
            int stockCrafts,
            Map<String, Integer> perCraft,
            Map<String, Integer> maxStack,
            int outputPerCraft,
            int outputMaxStack,
            int usableSlots,
            Map<String, Integer> held
    ) {
        int high = Math.min(Math.min(wanted, stockCrafts), MAX_CRAFTS_PER_CLICK);
        for (int n = high; n > 0; n--) {
            int before = 0;
            int left = 0;
            for (Map.Entry<String, Integer> e : perCraft.entrySet()) {
                int stack = Math.max(1, maxStack.getOrDefault(e.getKey(), 64));
                long need = (long) n * e.getValue();
                long have = held.getOrDefault(e.getKey(), 0);
                // [automake-sisa-bahan] slot cadangan hanya untuk bahan yang masih harus diambil; yang sudah dibawa pas
                int spare = have < need ? 1 : 0;
                before += (int) ((Math.max(have, need) + stack - 1) / stack) + spare;
                left += (int) ((Math.max(0, have - need) + stack - 1) / stack) + spare;
            }
            long outItems = (long) n * Math.max(1, outputPerCraft);
            long out = (outItems + Math.max(1, outputMaxStack) - 1) / Math.max(1, outputMaxStack);
            if (ingredientStacks(n, perCraft, maxStack) + perCraft.size() <= MACHINE_INPUT_SLOTS
                    && before <= usableSlots && out + left <= usableSlots) {
                return n;
            }
        }
        // inventori hampir penuh: tetap jalan satu per satu tanpa slot cadangan
        return high > 0 && ingredientStacks(1, perCraft, maxStack) <= Math.min(usableSlots, MACHINE_INPUT_SLOTS) ? 1 : 0;
    }

    /** [alat-vanilla] Langkah yang hasilnya tidak bisa ditumpuk, jadi dibuat sedikit-sedikit. */
    public static boolean isToolStep(CraftStep s) {
        return CraftPlanner.VANILLA_CRAFTING.equals(s.recipeType());
    }

    /**
     * [alat-sedikit] Jumlah alat yang dibuat sekarang: secukupnya untuk satu putaran langkah yang memakainya. 1.024 cangkul
     * memakan 1.024 slot kalau dibuat sekaligus. 0 berarti tunggu: pemakainya belum punya bahan lain, atau alatnya cukup.
     *
     * @param usable slot yang bisa dipakai satu putaran
     */
    public static int toolsNow(CraftStep tool, List<CraftStep> pending, Map<String, Integer> stock,
                               Function<CraftStep, Map<String, Integer>> perCraft, ToIntFunction<String> maxStack, int usable) {
        Set<String> tools = new java.util.HashSet<>();
        pending.stream().filter(AutoMakeMath::isToolStep).forEach(s -> tools.add(s.itemKey()));
        boolean used = false;
        for (CraftStep s : pending) {
            Map<String, Integer> per = perCraft.apply(s);
            int each = per.getOrDefault(tool.itemKey(), 0);
            if (each == 0) {
                continue;
            }
            used = true;
            Map<String, Integer> others = new HashMap<>(per);
            others.keySet().removeAll(tools);
            int ready = others.isEmpty() ? s.batches() : craftable(others, stock);
            Map<String, Integer> sizes = new HashMap<>();
            per.keySet().forEach(k -> sizes.put(k, maxStack.applyAsInt(k)));
            int round = roundSize(s.batches(), ready, per, sizes, Math.max(1, s.recipe().output().count()),
                    maxStack.applyAsInt(s.itemKey()), usable, Map.of());
            if (round > 0) {
                return Math.max(0, Math.min(tool.batches(), round * each - stock.getOrDefault(tool.itemKey(), 0)));
            }
        }
        return used ? 0 : tool.batches();
    }

    /**
     * [alat-sedikit] Langkah yang alatnya sudah siap didahulukan, supaya cangkul terpakai dulu sebelum kapak dibuat dan
     * keduanya tidak menumpuk bersamaan. Urutan lainnya tetap.
     */
    public static List<CraftStep> toolUsersFirst(List<CraftStep> pending, Map<String, Integer> stock,
                                                 Function<CraftStep, Map<String, Integer>> perCraft,
                                                 ToIntFunction<String> maxStack, int usable) {
        List<CraftStep> tools = pending.stream().filter(AutoMakeMath::isToolStep).toList();
        List<CraftStep> first = new java.util.ArrayList<>();
        List<CraftStep> rest = new java.util.ArrayList<>();
        for (CraftStep s : pending) {
            Map<String, Integer> per = perCraft.apply(s);
            boolean ready = !isToolStep(s) && craftable(per, stock) > 0
                    && per.keySet().stream().anyMatch(k -> maxStack.applyAsInt(k) == 1)
                    && tools.stream().filter(t -> per.containsKey(t.itemKey()))
                    .allMatch(t -> toolsNow(t, List.of(t, s), stock, perCraft, maxStack, usable) == 0);
            (ready ? first : rest).add(s);
        }
        first.addAll(rest);
        return first;
    }

    /**
     * [automake-sisa-bahan] True kalau menyimpan semua sisa bahan dulu membuat putaran jauh lebih besar, jadi satu
     * kunjungan ke peti penyangga sepadan. Selisih di bawah seperempat dibiarkan.
     */
    public static boolean worthEmptying(int craftsNow, int craftsWhenEmptied) {
        return craftsWhenEmptied > craftsNow && (craftsWhenEmptied - craftsNow) * 4L >= craftsWhenEmptied;
    }

    /**
     * [automake-tumpukan] Pilih tumpukan yang dipindah untuk kebutuhan {@code need}: yang terbesar selama tidak
     * berlebih, kalau tidak ada yang terkecil. Mengembalikan indeks, -1 kalau kosong semua.
     */
    public static int pickStack(int[] counts, int need) {
        int bestFit = -1;
        int smallest = -1;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] <= 0) {
                continue;
            }
            if (counts[i] <= need && (bestFit < 0 || counts[i] > counts[bestFit])) {
                bestFit = i;
            }
            if (smallest < 0 || counts[i] < counts[smallest]) {
                smallest = i;
            }
        }
        return bestFit >= 0 ? bestFit : smallest;
    }

    /** Jenis resep dari judul menu, null kalau bukan Fast Machine yang didukung (versi Bedrock ditolak). */
    public static String machineTypeFromTitle(String title) {
        if (title == null) {
            return null;
        }
        String t = title.trim().toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> e : MACHINE_TITLES.entrySet()) {
            if (t.equals(e.getValue().toLowerCase(Locale.ROOT))) {
                return e.getKey();
            }
        }
        return null;
    }

    public static boolean isBarrelTitle(String title) {
        return title != null && title.trim().toLowerCase(Locale.ROOT).endsWith("fluffy barrel");
    }

    /** [automake-grid] Grid biasa dan Advanced Grid; grid crafting tata letaknya berbeda, jadi tidak ikut. */
    public static boolean isGridTitle(String title) {
        return title != null && ("network grid".equalsIgnoreCase(title.trim()) || isAdvancedGrid(title));
    }

    public static boolean isAdvancedGrid(String title) {
        return title != null && "advanced grid".equalsIgnoreCase(title.trim());
    }

    /**
     * [automake-grid] Tombol untuk Shift + klik di grid: 0 kiri, 1 kanan. Grid biasa: kanan = satu tumpukan, kiri = satu
     * biji. Advanced Grid kebalikannya.
     */
    public static int gridButton(boolean advanced, boolean fullStack) {
        return advanced == fullStack ? 0 : 1;
    }

    /** "Amount: 1,234" di baris keterangan terakhir -> 1234, -1 kalau baris itu tidak diakhiri angka. */
    public static int parseGridAmount(String line) {
        if (line == null) {
            return -1;
        }
        Matcher m = GRID_AMOUNT.matcher(line);
        if (!m.find()) {
            return -1;
        }
        try {
            return (int) Math.min(1_000_000_000L, Long.parseLong(m.group(1).replaceAll("[.,]", "")));
        } catch (NumberFormatException ex) {
            return 1_000_000_000;
        }
    }

    /** Keterangan tombol filter grid saat filter aktif: "You are searching for: ...". */
    public static boolean isGridFilter(String line) {
        return line != null && line.toLowerCase(Locale.ROOT).contains("searching for");
    }

    /** [automake-lanjut] Catatan isi yang masih dipercaya, jadi wadahnya tidak perlu dibuka lagi di awal. */
    public static boolean isFresh(long lastSyncMs, long nowMs) {
        return lastSyncMs > 0 && nowMs >= lastSyncMs && nowMs - lastSyncMs < FRESH_MS;
    }

    /**
     * [automake-puncak] Tambahan slot terbanyak yang terpakai selama rencana dikerjakan langkah demi langkah. Bahan
     * antara menumpuk sampai langkah yang memakainya jalan, jadi puncaknya biasanya di tengah, bukan di akhir.
     *
     * @param steps    langkah planner, urut dari bahan dasar ke target
     * @param outside  stok di luar penyangga (network, barrel, peti biasa); dipakai lebih dulu dan tidak melegakan slot
     * @param inside   stok di inventori dan peti penyangga; memakainya melegakan slot
     */
    public static int peakExtraSlots(List<CraftStep> steps, Map<String, Integer> outside, Map<String, Integer> inside,
                                     ToIntFunction<String> maxStack) {
        Map<String, Integer> out = new HashMap<>(outside);
        Map<String, Integer> in = new HashMap<>(inside);
        int used = slotsFor(in, maxStack);
        int start = used;
        int peak = used;
        for (CraftStep s : steps) {
            if (s.batches() <= 0) {
                continue;
            }
            for (Map.Entry<String, Integer> e : s.stepIngredients().entrySet()) {
                String key = e.getKey();
                int external = Math.min(out.getOrDefault(key, 0), e.getValue());
                out.merge(key, -external, Integer::sum);
                int held = in.getOrDefault(key, 0);
                int left = Math.max(0, held - (e.getValue() - external));
                used += stacksOf(left, key, maxStack) - stacksOf(held, key, maxStack);
                in.put(key, left);
            }
            int before = in.getOrDefault(s.itemKey(), 0);
            int after = before + s.produced();
            used += stacksOf(after, s.itemKey(), maxStack) - stacksOf(before, s.itemKey(), maxStack);
            in.put(s.itemKey(), after);
            peak = Math.max(peak, used);
        }
        return peak - start;
    }

    /** Slot yang dipakai isi ini kalau ditumpuk rapat. */
    public static int slotsFor(Map<String, Integer> items, ToIntFunction<String> maxStack) {
        int n = 0;
        for (Map.Entry<String, Integer> e : items.entrySet()) {
            n += stacksOf(e.getValue(), e.getKey(), maxStack);
        }
        return n;
    }

    private static int stacksOf(int count, String key, ToIntFunction<String> maxStack) {
        int size = Math.max(1, maxStack.applyAsInt(key));
        return (int) (((long) Math.max(0, count) + size - 1) / size);
    }

    /**
     * [automake-penuh] True kalau ruang inventori tinggal sedikit sehingga sisa craft akan dicicil dalam banyak putaran
     * kecil, satu-dua craft per putaran.
     */
    public static boolean isCramped(int crafts, int wanted) {
        return crafts <= 16 && wanted > crafts * 4;
    }

    /** "Page 2 / 3" -> {2, 3}, null kalau bukan nomor halaman. */
    public static int[] parseGridPage(String line) {
        Matcher m = line == null ? null : GRID_PAGE.matcher(line);
        return m != null && m.find() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    public static String machineName(String recipeType) {
        String name = MACHINE_TITLES.get(recipeType);
        return name != null ? name : recipeType;
    }

    public static boolean isSupported(String recipeType) {
        return MACHINE_TITLES.containsKey(recipeType);
    }

    /** "Items Stored: 12345 / 172800" -> 12345, -1 kalau bukan teks isi barrel. */
    public static int parseStored(String text) {
        if (text == null) {
            return -1;
        }
        Matcher m = STORED.matcher(text);
        if (!m.find()) {
            return -1;
        }
        String digits = m.group(1).replace(",", "").replace(".", "");
        try {
            return (int) Math.min(Integer.MAX_VALUE, Long.parseLong(digits));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /**
     * [automake-barrel] Fluffy Barrel hanya memperbarui "Items Stored" saat menunya dibuka orang, padahal slot
     * hasil tetap diisi ulang dari isinya sesudah menu ditutup. Kalau angka status masih sama tetapi slot hasil
     * bertambah, tambahannya sudah keluar dari isi dan tidak boleh dihitung dua kali.
     *
     * @return jumlah yang harus dikurangkan dari status + slot hasil
     */
    public static int hiddenPush(int seenStatus, int seenOut, int hidden, int status, int out) {
        return status != seenStatus ? 0 : hidden + Math.max(0, out - seenOut);
    }

    /** Koreksi supaya status + slot hasil yang sedang terlihat sama dengan isi yang sudah diketahui. */
    public static int hiddenFor(int status, int out, int stored) {
        return status + out - stored;
    }

    /** [automake-pindai] Barrel perlu dibuka kalau isinya dipakai, atau tercatat kosong dan mungkin sudah diisi. */
    public static boolean barrelNeedsScan(String type, int stored, java.util.Set<String> used) {
        return type == null || stored <= 0 || used.contains(type);
    }
}
