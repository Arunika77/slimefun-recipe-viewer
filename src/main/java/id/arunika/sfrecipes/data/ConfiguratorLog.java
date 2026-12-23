package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Kind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * [pantau-mesin] Pesan chat Input Configurator (SlimeFrame). Saat ditempel, isi lama mesin dijatuhkan lalu tiap slot yang
 * disalin menghasilkan satu pesan: "X was successfully added" atau "Not enough items to fill the machine".
 */
public final class ConfiguratorLog {
    private static final String ADDED = " was successfully added";

    /** OTHER: kliknya menyalin mesin atau ditolak, jadi isi mesin tidak berubah. */
    public enum Type { ADDED, MISSING, OTHER }

    public record Line(Type type, String item) {
    }

    public record Result(List<Cell> subjects, Cell supply) {
    }

    private ConfiguratorLog() {
    }

    public static String plain(String text) {
        return text == null ? "" : text.replaceAll("\u00a7.", "").trim();
    }

    /** Null kalau bukan pesan Input Configurator. */
    public static Line parse(String message) {
        String s = plain(message);
        if (s.endsWith(ADDED)) {
            return new Line(Type.ADDED, s.substring(0, s.length() - ADDED.length()).trim());
        }
        if (s.equals("Not enough items to fill the machine")) {
            return new Line(Type.MISSING, null);
        }
        return s.endsWith("Configuration successfully set") || s.startsWith("The input configurator is ")
                || s.endsWith(" has no input slots") ? new Line(Type.OTHER, null) : null;
    }

    /**
     * Pesan dari beberapa klik cepat bisa tiba bersamaan. Semua klik memakai salinan yang sama, jadi jumlah pesannya sama:
     * dibagi rata ke klik sesedikit mungkin. Kosong kalau tidak bisa dibagi dengan pasti.
     */
    public static List<List<Line>> split(List<Line> lines, Kind kind, int clicks) {
        int most = kind.subjects.length + (kind.supply >= 0 ? 1 : 0);
        for (int n = 1; n <= clicks; n++) {
            int each = lines.size() / n;
            if (lines.size() % n == 0 && each <= most) {
                List<List<Line>> out = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    out.add(List.copyOf(lines.subList(i * each, (i + 1) * each)));
                }
                return out;
            }
        }
        return List.of();
    }

    /**
     * Isi mesin sesudah ditempel. Pellet dan nectar dikenali dari namanya, sisanya ikan atau tanaman menurut urutan.
     * Slot nectar termasuk slot yang dikosongkan; slot pellet belum tentu, jadi pellet yang lama dipertahankan.
     */
    public static Result fill(Kind kind, List<Line> lines, Function<String, Cell> cell, Cell oldSupply) {
        Cell[] subjects = new Cell[kind.subjects.length];
        Cell supply = kind == Kind.PROPAGATION ? null : oldSupply;
        int at = 0;
        for (Line l : lines) {
            if (l.type != Type.ADDED) {
                continue;
            }
            if (kind.supplyName != null && l.item.contains(kind.supplyName)) {
                supply = cell.apply(l.item);
            } else if (at < subjects.length) {
                subjects[at++] = cell.apply(l.item);
            }
        }
        return new Result(Arrays.asList(subjects), supply);
    }
}
