package id.arunika.sfrecipes.automake;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/**
 * [automake-jalur] Pencari jalur jalan kaki (A*). Hanya berjalan, melompat satu blok, dan turun paling banyak tiga
 * blok; tidak pernah membongkar atau menaruh blok. Tidak menyentuh kelas Minecraft supaya bisa diuji unit.
 */
public final class AutoMakePath {
    public static final double STEP = 0.6;
    static final double JUMP = 1.2;
    static final double DROP = 3.05;

    private AutoMakePath() {
    }

    /** Satu tempat berdiri: kolom blok dan tinggi kaki yang sebenarnya (slab dan karpet tidak bulat). */
    public record Node(int x, int y, int z, double feet) {
        public double centerX() {
            return x + 0.5;
        }

        public double centerZ() {
            return z + 0.5;
        }
    }

    public interface Grid {
        /** Tinggi kaki kalau berdiri di sel ini, NaN kalau tidak bisa atau berbahaya. */
        double floor(int x, int y, int z);

        /** Apakah badan pemain muat bergerak lurus dari a ke b, termasuk ruang untuk melompat. */
        boolean open(Node a, Node b);

        /** Batas pencarian. */
        boolean inside(int x, int y, int z);
    }

    private record Key(int x, int y, int z) {
    }

    private static final class Open {
        final Node node;
        final Open parent;
        final double cost;
        final double score;

        Open(Node node, Open parent, double cost, double score) {
            this.node = node;
            this.parent = parent;
            this.cost = cost;
            this.score = score;
        }
    }

    /**
     * @param tx titik tujuan, hanya untuk mengarahkan pencarian; yang menentukan sampai adalah {@code goal}
     * @return tempat-tempat yang dilalui tanpa titik awal, kosong kalau titik awal sudah memenuhi, null kalau buntu
     */
    public static List<Node> find(Grid grid, Node start, double tx, double ty, double tz,
                                  Predicate<Node> goal, int maxNodes) {
        Map<Key, Double> best = new HashMap<>();
        Map<Key, Double> floors = new HashMap<>();
        PriorityQueue<Open> queue = new PriorityQueue<>((a, b) -> Double.compare(a.score, b.score));
        queue.add(new Open(start, null, 0, 0));
        best.put(new Key(start.x, start.y, start.z), 0.0);
        int expanded = 0;
        while (!queue.isEmpty()) {
            Open cur = queue.poll();
            if (cur.cost > best.getOrDefault(new Key(cur.node.x, cur.node.y, cur.node.z), Double.MAX_VALUE)) {
                continue;
            }
            if (goal.test(cur.node)) {
                List<Node> path = new ArrayList<>();
                for (Open o = cur; o.parent != null; o = o.parent) {
                    path.add(o.node);
                }
                Collections.reverse(path);
                return path;
            }
            if (++expanded > maxNodes) {
                return null;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    Node next = neighbour(grid, floors, cur.node, dx, dz);
                    if (next == null) {
                        continue;
                    }
                    double rise = next.feet - cur.node.feet;
                    double cost = cur.cost + (dx != 0 && dz != 0 ? 1.4143 : 1)
                            + (rise > STEP ? 1 : rise < -STEP ? 0.5 : 0);
                    Key key = new Key(next.x, next.y, next.z);
                    if (cost < best.getOrDefault(key, Double.MAX_VALUE)) {
                        best.put(key, cost);
                        // bloknya bisa diraih dari beberapa meter, jadi jarak itu tidak ikut dihitung
                        double h = Math.max(0, Math.sqrt(sq(next.centerX() - tx) + sq(next.feet - ty)
                                + sq(next.centerZ() - tz)) - 6);
                        queue.add(new Open(next, cur, cost, cost + h));
                    }
                }
            }
        }
        return null;
    }

    private static Node neighbour(Grid grid, Map<Key, Double> floors, Node from, int dx, int dz) {
        int x = from.x + dx;
        int z = from.z + dz;
        for (int y = from.y + 2; y >= from.y - 3; y--) {
            if (!grid.inside(x, y, z)) {
                continue;
            }
            int fy = y;
            double feet = floors.computeIfAbsent(new Key(x, y, z), k -> grid.floor(x, fy, z));
            if (Double.isNaN(feet)) {
                continue;
            }
            double rise = feet - from.feet;
            if (rise > JUMP) {
                continue;
            }
            if (rise < -DROP) {
                return null;
            }
            // serong hanya di lantai yang kurang lebih rata, supaya tidak melompat ke sudut
            if (dx != 0 && dz != 0 && Math.abs(rise) > STEP) {
                return null;
            }
            Node next = new Node(x, y, z, feet);
            if (grid.open(from, next)) {
                return next;
            }
        }
        return null;
    }

    private static double sq(double v) {
        return v * v;
    }
}
