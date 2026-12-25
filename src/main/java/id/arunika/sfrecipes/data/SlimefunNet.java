package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.PonderScene.Block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * [wiki-energi-kargo] Aturan sambungan jaringan Energy dan Cargo, ditiru dari {@code Network.discoverNeighbors} di
 * Slimefun: dari pusat dan setiap penyambung, lurus ke enam arah, menembus blok lain. Jangkauannya dihitung sebagai blok
 * di antara dua bagian (Slimefun mencari sampai range + 1). Dipakai untuk menggambar garis di Ponder dan mengujinya.
 */
public final class SlimefunNet {
    public enum Kind {
        ENERGY(6, "ENERGY_REGULATOR",
                Set.of("ENERGY_CONNECTOR", "SMALL_CAPACITOR", "MEDIUM_CAPACITOR", "BIG_CAPACITOR", "LARGE_CAPACITOR"),
                Set.of("COAL_GENERATOR", "SOLAR_GENERATOR", "SOLAR_GENERATOR_2", "LAVA_GENERATOR", "BIO_REACTOR", "COMBUSTION_REACTOR",
                        "ELECTRIC_FURNACE", "ELECTRIC_ORE_GRINDER", "ELECTRIC_GOLD_PAN")),
        CARGO(5, "CARGO_MANAGER", Set.of("CARGO_CONNECTOR_NODE"),
                Set.of("CARGO_INPUT_NODE", "CARGO_OUTPUT_NODE", "CARGO_OUTPUT_NODE_2"));

        /** Paling banyak sekian blok di antara dua bagian. */
        public final int range;
        public final String core;
        /** Bagian yang meneruskan sambungan. */
        public final Set<String> relays;
        /** Bagian yang hanya menerima sambungan. */
        public final Set<String> ends;

        Kind(int range, String core, Set<String> relays, Set<String> ends) {
            this.range = range;
            this.core = core;
            this.relays = relays;
            this.ends = ends;
        }

        /** Item ini punya penjelasan di halaman jaringan ini. */
        public boolean has(String key) {
            return core.equals(key) || relays.contains(key) || ends.contains(key);
        }
    }

    public record Line(Block from, Block to) {
    }

    private SlimefunNet() {
    }

    /** Semua sambungan pada waktu itu, dari pusat ke luar. Pusat kedua tidak ikut, sama seperti di Slimefun. */
    public static List<Line> lines(PonderScene scene, float t) {
        List<Line> out = new ArrayList<>();
        Kind net = scene.network();
        Block core = net == null ? null : scene.blocks().stream().filter(b -> b.key().equals(net.core) && b.span().at(t)).findFirst().orElse(null);
        if (core == null) {
            return out;
        }
        Set<Block> seen = new LinkedHashSet<>(Set.of(core));
        Deque<Block> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            Block at = queue.poll();
            for (int axis = 0; axis < 3; axis++) {
                for (int side = -1; side <= 1; side += 2) {
                    Block last = at;
                    for (int i = 1; i <= net.range + 1; i++) {
                        int d = i * side;
                        Block b = scene.blockAt(at.x() + (axis == 0 ? d : 0), at.y() + (axis == 1 ? d : 0), at.z() + (axis == 2 ? d : 0), t);
                        if (b == null || !net.relays.contains(b.key()) && !net.ends.contains(b.key())) {
                            continue;
                        }
                        if (seen.add(b)) {
                            out.add(new Line(last, b));
                            if (net.relays.contains(b.key())) {
                                queue.add(b);
                            }
                        }
                        if (net.relays.contains(b.key())) {
                            last = b; // garis berikutnya mulai dari sini, supaya tidak bertumpuk
                        }
                    }
                }
            }
        }
        return out;
    }

    public static boolean connected(PonderScene scene, Block b, float t) {
        return lines(scene, t).stream().anyMatch(l -> l.to().equals(b) || l.from().equals(b));
    }
}
