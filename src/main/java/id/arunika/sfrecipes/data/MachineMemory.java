package id.arunika.sfrecipes.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * [isi-mesin] Catatan isi mesin yang pernah dibuka. Server hanya mengirim isi mesin saat menunya terbuka, jadi yang
 * tampil di dunia selalu isi terakhir yang dilihat pemain. Tidak memakai kelas Minecraft supaya bisa diuji unit.
 */
public final class MachineMemory {
    private static final Gson GSON = new GsonBuilder().create();
    static final int MAX_ENTRIES = 5000;

    /** Tata letak menu tiap jenis mesin, dari kode sumber Magic Fishing dan Cultivation. */
    public enum Kind {
        REFINERY("Refinery", "magic fish refinery i{1,3}( \\(\\d+\\))?", new int[]{10}, -1, 37, true, 0,
                new int[]{13, 14, 15, 16, 22, 23, 24, 25, 31, 32, 33, 34, 40, 41, 42, 43}, null, 54),
        AQUARIUM("Aquarium", "magic aquarium", new int[]{10, 16}, 13, 37, true, 0,
                new int[]{30, 31, 32, 33, 34, 35, 39, 40, 41, 42, 43, 44, 48, 49, 50, 51, 52, 53}, "Fish Pellet", 54),
        PROPAGATION("Propagation", "propagation", new int[]{10, 16}, 13, 37, false, 0,
                new int[]{30, 31, 32, 33, 34, 35, 39, 40, 41, 42, 43, 44, 48, 49, 50, 51, 52, 53}, "Genetic Nectar", 54),
        CLOCHE("Garden Cloche", "garden cloche( \\(\\d+\\))?", new int[]{20}, -1, -1, false, 10,
                new int[]{14, 15, 16, 23, 24, 25, 32, 33, 34}, null, 45);

        public final String label;
        private final Pattern title;
        /** Slot ikan atau tanaman. Isinya tidak pernah dihabiskan mesin, jadi catatannya tidak cepat basi. */
        public final int[] subjects;
        /** Slot pellet atau nectar, -1 kalau tidak ada. */
        public final int supply;
        public final int status;
        /** Slot status baru diperbarui sesudah ada yang membuka menunya (Magic Fishing). */
        public final boolean lateStatus;
        /** Slot yang selalu berisi kaca hias; bukti bahwa isi menu sudah datang dari server. */
        public final int border;
        public final int[] outputs;
        public final String supplyName;
        public final int size;

        Kind(String label, String title, int[] subjects, int supply, int status, boolean lateStatus, int border,
             int[] outputs, String supplyName, int size) {
            this.label = label;
            this.title = Pattern.compile(title);
            this.subjects = subjects;
            this.supply = supply;
            this.status = status;
            this.lateStatus = lateStatus;
            this.border = border;
            this.outputs = outputs;
            this.supplyName = supplyName;
            this.size = size;
        }

        /** Jenis mesin dari judul menunya, null kalau bukan mesin yang dicatat. */
        public static Kind fromTitle(String title) {
            String t = title == null ? "" : title.replaceAll("\u00a7.", "").trim().toLowerCase(Locale.ROOT);
            for (Kind k : values()) {
                if (k.title.matcher(t).matches()) {
                    return k;
                }
            }
            return null;
        }
    }

    public enum State { OK, WARN, EMPTY }

    public static final class Cell {
        /** ID item di data mod, null kalau tidak dikenal. */
        public String key;
        public String name;
        public int count;

        public Cell() {
        }

        public Cell(String key, String name, int count) {
            this.key = key;
            this.name = name;
            this.count = count;
        }

        String identity() {
            return key != null ? key : name;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Cell c && Objects.equals(key, c.key) && Objects.equals(name, c.name) && count == c.count;
        }

        @Override
        public int hashCode() {
            return Objects.hash(key, name, count);
        }
    }

    public static final class Entry {
        public String serverId;
        public String dimension;
        public int x;
        public int y;
        public int z;
        public Kind kind;
        public String title;
        /** Jenis blok saat dibuka; kalau di dunia sudah berbeda, labelnya tidak ditampilkan. */
        public String block;
        /** Sejajar dengan {@link Kind#subjects}, null untuk slot kosong. */
        public List<Cell> subjects = new ArrayList<>();
        public Cell supply;
        /** Pesan masalah dari slot status mesin, null kalau tidak ada masalah atau tidak diketahui. */
        public String trouble;
        public boolean outputFull;
        public long seenMs;
        /** [pantau-mesin] "Placed" atau "Filled" kalau catatannya bukan dari menu yang dibuka, null kalau dibuka. */
        public String how;

        boolean valid() {
            return dimension != null && kind != null && block != null && subjects != null
                    && subjects.size() == kind.subjects.length;
        }

        public State state() {
            return subjects.stream().allMatch(Objects::isNull) ? State.EMPTY : problem() != null ? State.WARN : State.OK;
        }

        /** Alasan mesin ini perlu dilihat, null kalau semuanya lengkap. */
        public String problem() {
            if (subjects.stream().allMatch(Objects::isNull)) {
                return "Empty";
            }
            boolean fish = kind == Kind.AQUARIUM || kind == Kind.REFINERY;
            if (subjects.contains(null)) {
                return fish ? "Needs a second fish" : "Needs a second plant";
            }
            if (kind == Kind.AQUARIUM && !subjects.get(0).identity().equals(subjects.get(1).identity())) {
                return "Two different fish";
            }
            if (outputFull) {
                return "Output full";
            }
            if (kind.supply >= 0 && supply == null) {
                return "No " + kind.supplyName;
            }
            return trouble;
        }

        /** Nama isi tanpa pengulangan, dipakai label dan pencarian. */
        public List<String> names() {
            Set<String> out = new LinkedHashSet<>();
            for (Cell c : subjects) {
                if (c != null) {
                    out.add(shortName(c.name));
                }
            }
            return List.copyOf(out);
        }

        public boolean matches(String query) {
            String all = (String.join(" ", names()) + " " + title + " " + kind.label + " "
                    + Objects.requireNonNullElse(problem(), "")).toLowerCase(Locale.ROOT);
            for (String word : query.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
                if (!all.contains(word)) {
                    return false;
                }
            }
            return true;
        }

        private boolean sameContents(Entry o) {
            return kind == o.kind && Objects.equals(title, o.title) && Objects.equals(block, o.block)
                    && subjects.equals(o.subjects) && Objects.equals(supply, o.supply)
                    && Objects.equals(trouble, o.trouble) && outputFull == o.outputFull;
        }
    }

    /** "Cultivation Plant: Raw Iron" menjadi "Raw Iron"; nama lain tetap. */
    public static String shortName(String name) {
        int at = name == null ? -1 : name.indexOf("Plant: ");
        return at < 0 ? name : name.substring(at + 7);
    }

    /** Pesan slot status yang berarti ada masalah. "Idle", "Producing..." dan hitungan waktu bukan masalah. */
    public static String troubleFrom(String status) {
        String s = status == null ? "" : status.replaceAll("\u00a7.", "").trim();
        String l = s.toLowerCase(Locale.ROOT);
        return s.isEmpty() || l.equals("idle") || l.startsWith("producing") || l.startsWith("hybridizing") ? null : s;
    }

    public static String age(long seenMs, long nowMs) {
        long min = Math.max(0, nowMs - seenMs) / 60_000L;
        return min < 1 ? "just now" : min < 60 ? min + " min ago" : min < 48 * 60 ? min / 60 + " h ago" : min / 1440 + " days ago";
    }

    // ------------------------------------------------------------------ penyimpanan

    private static final class Stored {
        List<Entry> machines = new ArrayList<>();
    }

    private final Path file;
    /** Per server dan dimensi, lalu per posisi. */
    private final Map<String, Map<String, Entry>> places = new HashMap<>();
    private boolean dirty;

    public MachineMemory(Path file) {
        this.file = file;
        if (file == null || !Files.exists(file)) {
            return;
        }
        try {
            Stored s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Stored.class);
            if (s != null && s.machines != null) {
                s.machines.stream().filter(e -> e != null && e.valid()).forEach(e -> place(e.serverId, e.dimension).put(at(e.x, e.y, e.z), e));
            }
        } catch (Exception e) {
            // berkas rusak: mulai kosong, isinya terkumpul lagi saat mesin dibuka
        }
    }

    private Map<String, Entry> place(String server, String dim) {
        return places.computeIfAbsent(server + "|" + dim, k -> new LinkedHashMap<>());
    }

    private static String at(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    /** Semua mesin yang tercatat di dimensi ini. */
    public Collection<Entry> in(String server, String dim) {
        return place(server, dim).values();
    }

    /** Semua mesin yang tercatat di server ini, di dunia mana pun. */
    public List<Entry> on(String server) {
        List<Entry> out = new ArrayList<>();
        places.values().forEach(m -> m.values().stream().filter(e -> Objects.equals(server, e.serverId)).forEach(out::add));
        return out;
    }

    public Entry get(String server, String dim, int x, int y, int z) {
        return place(server, dim).get(at(x, y, z));
    }

    public void put(Entry e) {
        Entry old = place(e.serverId, e.dimension).put(at(e.x, e.y, e.z), e);
        // waktu saja yang berubah tidak perlu langsung ditulis selama menunya masih terbuka
        dirty |= old == null || !old.sameContents(e) || e.seenMs - old.seenMs > 1000;
    }

    public void remove(Entry e) {
        dirty |= place(e.serverId, e.dimension).remove(at(e.x, e.y, e.z)) != null;
    }

    /** Menulis ke berkas sementara dulu, supaya catatan tidak hilang kalau game mati di tengah penulisan. */
    public void save() {
        if (!dirty || file == null) {
            return;
        }
        Stored s = new Stored();
        places.values().forEach(m -> s.machines.addAll(m.values()));
        if (s.machines.size() > MAX_ENTRIES) {
            s.machines.sort(Comparator.comparingLong((Entry e) -> e.seenMs).reversed());
            s.machines = s.machines.subList(0, MAX_ENTRIES);
        }
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(s), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            // dicoba lagi pada penyimpanan berikutnya
        }
    }
}
