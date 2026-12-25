package id.arunika.sfrecipes.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * [ponder] Satu adegan 3D yang menjelaskan cara kerja sebuah mesin, seperti Ponder di mod Create.
 * Isinya garis waktu murni dalam tick (20 per detik): setiap benda punya awal dan akhir, jadi keadaan pada waktu
 * mana pun bisa dihitung langsung dan adegannya bebas dimajukan, dimundurkan, atau dijeda.
 * Sumbu x ke kanan, y ke atas, z ke arah penonton. Adegannya sendiri ditulis di {@link PonderScenes}.
 */
public final class PonderScene {
    /** Lama blok turun ke tempatnya. */
    public static final float DROP = 8;
    /** Kecepatan barang yang mengalir, blok per tick. */
    public static final float SPEED = 0.11f;
    private static final float FOREVER = Float.MAX_VALUE;

    /** Rentang waktu tampil. Akhirnya baru diketahui saat langkahnya ditutup. */
    public static final class Span {
        private final float from;
        private float until = FOREVER;

        private Span(float from) {
            this.from = from;
        }

        public float from() {
            return from;
        }

        public float until() {
            return until;
        }

        public boolean at(float t) {
            return t >= from && t < until;
        }
    }

    public enum Mood { FOCUS, GOOD, BAD }

    /** {@code what}: kunci item Slimefun, atau blok vanilla. Boleh diikuti "[facing=west]". */
    public record Block(String what, int x, int y, int z, Span span) {
        public String key() {
            int i = what.indexOf('[');
            return i < 0 ? what : what.substring(0, i);
        }

        boolean on(int px, int py, int pz) {
            return x == px && y == py && z == pz;
        }

        /** 0 = belum ada, 1 = utuh. Masuk dan keluar dengan halus. */
        public float presence(float t) {
            if (t < span.from || t >= span.until + DROP) {
                return 0;
            }
            float in = Math.min(1, (t - span.from) / DROP);
            float out = t < span.until ? 1 : 1 - (t - span.until) / DROP;
            float k = Math.min(in, out);
            return 1 - (1 - k) * (1 - k);
        }
    }

    /** Barang yang berjalan dari sel ke sel, satu setiap {@code every} tick. {@code hand}: dipindahkan dengan tangan. */
    public record Flow(String item, int[][] cells, float every, boolean hand, Span span) {
        float length() {
            float sum = 0;
            for (int i = 1; i < cells.length; i++) {
                sum += distance(cells[i - 1], cells[i]);
            }
            return sum;
        }
    }

    public record Mark(Mood mood, int x, int y, int z, Span span) {
    }

    public record Arrow(int[] a, int[] b, Span span) {
    }

    /** Papan nama di atas blok. Teks kosong = nama itemnya saja. */
    public record Tag(String item, String text, int x, int y, int z, Span span) {
    }

    /** Petunjuk klik di atas blok. */
    public record Click(boolean right, String text, int x, int y, int z, Span span) {
    }

    /** Isi menu: tiap unsur "KUNCI*jumlah", "" untuk slot kosong, dan awalan "!" untuk slot bermasalah. */
    /** {@code side}: papannya di samping bangunan, supaya blok di atasnya tetap kelihatan. */
    public record Slots(String title, int columns, List<String> items, boolean side, int x, int y, int z, Span span) {
    }

    /** Hitungan blok di antara dua bagian jaringan, bernomor 1 sampai habis. */
    public record Count(int[] a, int[] b, Span span) {
        /** Sel di antaranya, berurutan. */
        public int[][] between() {
            int n = Math.max(Math.abs(b[0] - a[0]), Math.max(Math.abs(b[1] - a[1]), Math.abs(b[2] - a[2])));
            int[][] out = new int[n - 1][];
            for (int i = 1; i < n; i++) {
                out[i - 1] = new int[]{a[0] + (b[0] - a[0]) / n * i, a[1] + (b[1] - a[1]) / n * i, a[2] + (b[2] - a[2]) / n * i};
            }
            return out;
        }
    }

    public record Step(String text, Span span) {
    }

    /** Satu barang yang sedang berjalan, posisinya di tengah barang. */
    public record Moving(String item, float x, float y, float z) {
    }

    private final String id;
    private final String icon;
    private final String title;
    private final String about;
    private final List<Step> steps;
    private final List<Block> blocks;
    private final List<Flow> flows;
    private final List<Mark> marks;
    private final List<Arrow> arrows;
    private final List<Tag> tags;
    private final List<Click> clicks;
    private final List<Slots> slots;
    private final List<Count> counts;
    private final SlimefunNet.Kind network;
    private final float length;

    private PonderScene(Builder b) {
        id = b.id;
        icon = b.icon;
        title = b.title;
        about = b.about;
        steps = List.copyOf(b.steps);
        blocks = List.copyOf(b.blocks);
        flows = List.copyOf(b.flows);
        marks = List.copyOf(b.marks);
        arrows = List.copyOf(b.arrows);
        tags = List.copyOf(b.tags);
        clicks = List.copyOf(b.clicks);
        slots = List.copyOf(b.slots);
        counts = List.copyOf(b.counts);
        network = b.network;
        length = b.now;
    }

    public String id() {
        return id;
    }

    public String icon() {
        return icon;
    }

    public String title() {
        return title;
    }

    public String about() {
        return about;
    }

    public float length() {
        return length;
    }

    public List<Step> steps() {
        return steps;
    }

    public List<Block> blocks() {
        return blocks;
    }

    public List<Flow> flows() {
        return flows;
    }

    public List<Mark> marks() {
        return marks;
    }

    public List<Arrow> arrows() {
        return arrows;
    }

    public List<Tag> tags() {
        return tags;
    }

    public List<Click> clicks() {
        return clicks;
    }

    public List<Slots> slots() {
        return slots;
    }

    public List<Count> counts() {
        return counts;
    }

    /** Jaringan yang garis sambungannya digambar, null untuk adegan lain. */
    public SlimefunNet.Kind network() {
        return network;
    }

    /** Langkah yang sedang dibacakan. */
    public int stepAt(float t) {
        int at = 0;
        for (int i = 0; i < steps.size(); i++) {
            if (t >= steps.get(i).span.from) {
                at = i;
            }
        }
        return at;
    }

    /** Blok yang menempati sel itu, null kalau kosong. */
    public Block blockAt(int x, int y, int z, float t) {
        for (Block b : blocks) {
            if (b.on(x, y, z) && b.span.at(t)) {
                return b;
            }
        }
        return null;
    }

    public List<Moving> moving(float t) {
        List<Moving> out = new ArrayList<>();
        for (Flow f : flows) {
            float travel = f.length() / SPEED;
            float last = Math.min(f.span.until, t);
            if (t >= f.span.until && !f.hand) {
                continue; // alirannya diputus, barang di jalan ikut hilang
            }
            for (float start = f.span.from; start < last; start += f.every) {
                float done = (t - start) / travel;
                if (done >= 0 && done <= 1) {
                    out.add(along(f, done));
                }
            }
        }
        return out;
    }

    private static Moving along(Flow f, float done) {
        float left = done * f.length();
        int[][] c = f.cells;
        for (int i = 1; i < c.length; i++) {
            float d = distance(c[i - 1], c[i]);
            if (left <= d || i == c.length - 1) {
                float k = Math.min(1, left / d);
                // barang yang dipindahkan tangan melengkung di atas blok
                float lift = f.hand ? (float) Math.sin(Math.PI * done) * 0.9f : 0;
                return new Moving(f.item, mix(c[i - 1][0], c[i][0], k) + 0.5f, mix(c[i - 1][1], c[i][1], k) + 0.5f + lift,
                        mix(c[i - 1][2], c[i][2], k) + 0.5f);
            }
            left -= d;
        }
        throw new IllegalStateException("Flow with one cell");
    }

    private static float mix(float a, float b, float k) {
        return a + (b - a) * k;
    }

    private static float distance(int[] a, int[] b) {
        float dx = a[0] - b[0];
        float dy = a[1] - b[1];
        float dz = a[2] - b[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** {minX, minY, minZ, maxX, maxY, maxZ} semua blok yang pernah tampil, batas atas eksklusif. */
    public int[] bounds() {
        int[] r = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Block b : blocks) {
            int[] p = {b.x, b.y, b.z};
            for (int i = 0; i < 3; i++) {
                r[i] = Math.min(r[i], p[i]);
                r[i + 3] = Math.max(r[i + 3], p[i] + 1);
            }
        }
        return r;
    }

    /** Semua kunci item yang dipakai, supaya uji bisa memastikan datanya ada. */
    public Set<String> keys() {
        Set<String> out = new LinkedHashSet<>();
        out.add(icon);
        blocks.forEach(b -> out.add(b.key()));
        flows.forEach(f -> out.add(f.item));
        tags.forEach(t -> out.add(t.item));
        slots.forEach(s -> s.items.stream().map(PonderScene::slotKey).filter(k -> !k.isEmpty()).forEach(out::add));
        return out;
    }

    /** Semua kalimat, supaya uji bisa memastikan terjemahannya ada. */
    public Set<String> texts() {
        Set<String> out = new LinkedHashSet<>(List.of(title, about));
        steps.forEach(s -> out.add(s.text));
        tags.forEach(t -> out.add(t.text));
        clicks.forEach(c -> out.add(c.text));
        slots.forEach(s -> out.add(s.title));
        out.remove("");
        return out;
    }

    public static boolean slotBad(String slot) {
        return slot.startsWith("!");
    }

    public static String slotKey(String slot) {
        String s = slotBad(slot) ? slot.substring(1) : slot;
        int star = s.indexOf('*');
        return star < 0 ? s : s.substring(0, star);
    }

    public static int slotCount(String slot) {
        int star = slot.indexOf('*');
        return star < 0 ? 1 : Integer.parseInt(slot.substring(star + 1));
    }

    static Builder of(String id, String icon, String title, String about) {
        return new Builder(id, icon, title, about);
    }

    /** Menulis adegan dari awal ke akhir. Penanda, papan nama, dan petunjuk hilang sendiri di akhir langkahnya. */
    static final class Builder {
        private final String id;
        private final String icon;
        private final String title;
        private final String about;
        private final List<Step> steps = new ArrayList<>();
        private final List<Block> blocks = new ArrayList<>();
        private final List<Flow> flows = new ArrayList<>();
        private final List<Mark> marks = new ArrayList<>();
        private final List<Arrow> arrows = new ArrayList<>();
        private final List<Tag> tags = new ArrayList<>();
        private final List<Click> clicks = new ArrayList<>();
        private final List<Slots> slots = new ArrayList<>();
        private final List<Count> counts = new ArrayList<>();
        private SlimefunNet.Kind network;
        private final List<Span> untilStepEnds = new ArrayList<>();
        private float now;

        private Builder(String id, String icon, String title, String about) {
            this.id = id;
            this.icon = icon;
            this.title = title;
            this.about = about;
        }

        /** [wiki-energi-kargo] Gambar garis sambungan jaringan ini, dan bolehkan aliran barang lewat udara di sepanjangnya. */
        Builder network(SlimefunNet.Kind kind) {
            network = kind;
            return this;
        }

        Builder count(int x1, int y1, int z1, int x2, int y2, int z2) {
            counts.add(new Count(new int[]{x1, y1, z1}, new int[]{x2, y2, z2}, forStep()));
            return this;
        }

        /** Blok yang sudah berdiri sebelum adegan mulai. */
        Builder ready(String what, int x, int y, int z) {
            if (!steps.isEmpty()) {
                throw new IllegalStateException("ready() after the first step");
            }
            blocks.add(new Block(what, x, y, z, new Span(-100)));
            return this;
        }

        Builder step(String text) {
            closeStep();
            steps.add(new Step(text, new Span(now)));
            now += 6;
            return this;
        }

        private void closeStep() {
            if (steps.isEmpty()) {
                return;
            }
            Step s = steps.get(steps.size() - 1);
            // cukup lama untuk dibaca pelan
            now = Math.max(now + 10, s.span.from + 30 + s.text.length() * 1.15f);
            s.span.until = now;
            untilStepEnds.forEach(e -> e.until = Math.min(e.until, now));
            untilStepEnds.clear();
        }

        private Span forStep() {
            Span s = new Span(now);
            untilStepEnds.add(s);
            return s;
        }

        Builder place(String what, int x, int y, int z) {
            for (Block b : blocks) {
                if (b.on(x, y, z) && b.span.at(now)) {
                    throw new IllegalStateException(id + ": cell taken at " + x + "," + y + "," + z);
                }
            }
            blocks.add(new Block(what, x, y, z, new Span(now)));
            now += 5;
            return this;
        }

        Builder take(int x, int y, int z) {
            for (Block b : blocks) {
                if (b.on(x, y, z) && b.span.at(now)) {
                    b.span.until = now;
                    // penanda dan papan milik blok itu ikut hilang
                    marks.stream().filter(m -> m.x == x && m.y == y && m.z == z).forEach(m -> m.span.until = Math.min(m.span.until, now));
                    tags.stream().filter(t -> t.x == x && t.y == y && t.z == z).forEach(t -> t.span.until = Math.min(t.span.until, now));
                    now += 4;
                    return this;
                }
            }
            throw new IllegalStateException(id + ": nothing at " + x + "," + y + "," + z);
        }

        Builder pause(float ticks) {
            now += ticks;
            return this;
        }

        private String keyAt(int x, int y, int z) {
            for (Block b : blocks) {
                if (b.on(x, y, z) && b.span.at(now)) {
                    return b.key();
                }
            }
            throw new IllegalStateException(id + ": nothing to name at " + x + "," + y + "," + z);
        }

        Builder tag(int x, int y, int z) {
            return tag(x, y, z, "");
        }

        Builder tag(int x, int y, int z, String text) {
            tags.add(new Tag(keyAt(x, y, z), text, x, y, z, forStep()));
            return this;
        }

        Builder focus(int x, int y, int z) {
            return mark(Mood.FOCUS, x, y, z);
        }

        Builder good(int x, int y, int z) {
            return mark(Mood.GOOD, x, y, z);
        }

        Builder bad(int x, int y, int z) {
            return mark(Mood.BAD, x, y, z);
        }

        private Builder mark(Mood mood, int x, int y, int z) {
            marks.add(new Mark(mood, x, y, z, forStep()));
            return this;
        }

        Builder arrow(int x1, int y1, int z1, int x2, int y2, int z2) {
            arrows.add(new Arrow(new int[]{x1, y1, z1}, new int[]{x2, y2, z2}, forStep()));
            return this;
        }

        Builder click(int x, int y, int z, String text) {
            clicks.add(new Click(true, text, x, y, z, forStep()));
            return this;
        }

        Builder slots(int x, int y, int z, String title, int columns, String... items) {
            return slots(x, y, z, title, columns, false, items);
        }

        /** Isi dispenser, digambar di samping mesinnya. */
        Builder menu(int x, int y, int z, String... items) {
            // judul lain boleh ditulis di depan sembilan slotnya
            boolean titled = items.length == 10;
            return slots(x, y, z, titled ? items[0] : "Dispenser", 3, true, titled ? Arrays.copyOfRange(items, 1, 10) : items);
        }

        private Builder slots(int x, int y, int z, String title, int columns, boolean side, String... items) {
            // menu yang sama berganti isi: yang lama ditutup
            slots.stream().filter(s -> s.x == x && s.y == y && s.z == z).forEach(s -> s.span.until = Math.min(s.span.until, now));
            slots.add(new Slots(title, columns, List.of(items), side, x, y, z, forStep()));
            return this;
        }

        /** Aliran barang sampai {@link #stop()} atau akhir adegan. Sel ditulis x, y, z berurutan. */
        Builder flow(String item, int... xyz) {
            flows.add(new Flow(item, network == null ? cells(xyz) : straight(cells(xyz)), 18, false, new Span(now)));
            return this;
        }

        /** Satu barang yang dipindahkan pemain, tidak lewat jaringan. */
        Builder hand(String item, int... xyz) {
            Flow f = new Flow(item, cells(xyz), 1000, true, new Span(now));
            f.span.until = now + 1;
            flows.add(f);
            now += 8;
            return this;
        }

        Builder stop() {
            flows.forEach(f -> f.span.until = Math.min(f.span.until, now));
            return this;
        }

        /** Isi sel di antara tikungan, jadi jalan lurus cukup ditulis ujungnya. */
        private static int[][] straight(int[][] corners) {
            List<int[]> out = new ArrayList<>(List.of(corners[0]));
            for (int i = 1; i < corners.length; i++) {
                int[] at = out.get(out.size() - 1).clone();
                while (!Arrays.equals(at, corners[i])) {
                    for (int k = 0; k < 3; k++) {
                        at[k] += Integer.signum(corners[i][k] - at[k]);
                    }
                    out.add(at.clone());
                }
            }
            return out.toArray(int[][]::new);
        }

        private static int[][] cells(int... xyz) {
            if (xyz.length < 6 || xyz.length % 3 != 0) {
                throw new IllegalArgumentException("Path needs x, y, z for at least two cells: " + Arrays.toString(xyz));
            }
            int[][] out = new int[xyz.length / 3][];
            for (int i = 0; i < out.length; i++) {
                out[i] = Arrays.copyOfRange(xyz, i * 3, i * 3 + 3);
            }
            return out;
        }

        PonderScene end() {
            closeStep();
            return new PonderScene(this);
        }
    }
}
