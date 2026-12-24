package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.MachineMemory.State;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * [progres-ikan] Ikan Magic Fishing mana yang sudah masuk Magic Aquarium atau Fish Refinery, dan di berapa mesin.
 * Dihitung dari {@link MachineMemory}, jadi mesin yang belum pernah terbaca tidak ikut terhitung.
 */
public final class FishProgress {
    /** @param slimefun true kalau hasilnya barang Slimefun, false kalau barang vanilla */
    public record Fish(String key, String name, boolean slimefun, String rarity, String chance) {
    }

    /** Mesin satu jenis yang berisi satu ikan. */
    public static final class Use {
        public int machines;
        /** Mesin compressed dihitung sesuai ukurannya: Refinery (64) = 64. */
        public int units;
        public int attention;
    }

    public enum Source { ALL, VANILLA, SLIMEFUN }

    private static final Pattern SIZE = Pattern.compile("\\((\\d+)\\)\\s*$");
    private static final Use NONE = new Use();

    private final List<Fish> fish = new ArrayList<>();
    private final Map<String, Fish> byKey = new HashMap<>();
    /** Mesin yang ID ikannya tidak terbaca tetap dikenali lewat namanya. */
    private final Map<String, String> byName = new HashMap<>();
    private final Map<Kind, Map<String, Use>> uses = new HashMap<>();

    public FishProgress(Collection<SlimefunItemDef> items) {
        for (SlimefunItemDef d : items) {
            if (d.group() == null || !d.group().startsWith("mf_fish_")) {
                continue;
            }
            Fish f = new Fish(d.key(), d.name(), d.group().equals("mf_fish_slimefun"), lore(d, "Rarity: "), lore(d, "Catch chance: "));
            fish.add(f);
            byKey.put(f.key(), f);
            byName.put(f.name().toLowerCase(Locale.ROOT), f.key());
        }
    }

    private static String lore(SlimefunItemDef d, String label) {
        for (var line : d.lore()) {
            int at = line.text() == null ? -1 : line.text().indexOf(label);
            if (at >= 0) {
                return line.text().substring(at + label.length()).trim();
            }
        }
        return "";
    }

    /** ID ikan di slot ini, null kalau kosong atau bukan ikan. */
    public String fishKey(Cell c) {
        if (c == null) {
            return null;
        }
        return byKey.containsKey(c.key) ? c.key : c.name == null ? null : byName.get(c.name.toLowerCase(Locale.ROOT));
    }

    public boolean holds(Entry e, Kind kind, String key) {
        return e.kind == kind && e.subjects.stream().anyMatch(c -> key.equals(fishKey(c)));
    }

    public static int size(Entry e) {
        Matcher m = SIZE.matcher(e.title == null ? "" : e.title);
        return m.find() ? Integer.parseInt(m.group(1)) : 1;
    }

    public void count(Collection<Entry> machines) {
        uses.clear();
        for (Entry e : machines) {
            Set<String> keys = new HashSet<>();
            e.subjects.forEach(c -> keys.add(fishKey(c)));
            keys.remove(null);
            for (String key : keys) {
                Use u = uses.computeIfAbsent(e.kind, k -> new HashMap<>()).computeIfAbsent(key, k -> new Use());
                u.machines++;
                u.units += size(e);
                u.attention += e.state() == State.WARN ? 1 : 0;
            }
        }
    }

    public Use use(Kind kind, String key) {
        return uses.getOrDefault(kind, Map.of()).getOrDefault(key, NONE);
    }

    private static boolean from(Fish f, Source source) {
        return source == Source.ALL || f.slimefun() == (source == Source.SLIMEFUN);
    }

    public int total(Source source) {
        return (int) fish.stream().filter(f -> from(f, source)).count();
    }

    public int done(Kind kind, Source source) {
        return (int) fish.stream().filter(f -> from(f, source) && use(kind, f.key()).machines > 0).count();
    }

    /**
     * Yang sudah: mesin terbanyak dulu. Yang belum: ikan yang sudah ada di jenis mesin lain dulu, karena itu yang paling
     * dekat selesai, lalu menurut urutan Guide (umum ke langka).
     */
    public List<Fish> list(Kind kind, Source source, boolean done, String query) {
        Kind other = kind == Kind.AQUARIUM ? Kind.REFINERY : Kind.AQUARIUM;
        String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        List<Fish> out = new ArrayList<>();
        for (Fish f : fish) {
            String text = (f.name() + " " + f.rarity()).toLowerCase(Locale.ROOT);
            boolean match = true;
            for (String w : words) {
                match &= text.contains(w);
            }
            if (match && from(f, source) && use(kind, f.key()).machines > 0 == done) {
                out.add(f);
            }
        }
        out.sort(done ? Comparator.comparingInt((Fish f) -> -use(kind, f.key()).units)
                : Comparator.comparing((Fish f) -> use(other, f.key()).machines == 0));
        return out;
    }
}
