package id.arunika.sfrecipes;

import id.arunika.sfrecipes.automake.AutoMakePath;
import id.arunika.sfrecipes.automake.AutoMakePath.Node;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [automake-uji] Pencari jalur di peta huruf: angka = tinggi lantai, # = tembok, spasi = jurang. */
class AutoMakePathTest {
    private record Map2(String... rows) implements AutoMakePath.Grid {
        int height(int x, int z) {
            if (z < 0 || z >= rows.length || x < 0 || x >= rows[z].length()) {
                return -99;
            }
            char c = rows[z].charAt(x);
            return c == '#' ? 99 : c == ' ' ? -99 : c - '0';
        }

        @Override
        public double floor(int x, int y, int z) {
            return height(x, z) == y ? y : Double.NaN;
        }

        @Override
        public boolean open(Node a, Node b) {
            double high = Math.max(a.feet(), b.feet());
            return height(a.x(), b.z()) <= high && height(b.x(), a.z()) <= high;
        }

        @Override
        public boolean inside(int x, int y, int z) {
            return true;
        }
    }

    private static List<Node> go(Map2 m, int x, int z, int tx, int tz) {
        int y = m.height(x, z);
        return AutoMakePath.find(m, new Node(x, y, z, y), tx + 0.5, m.height(tx, tz), tz + 0.5,
                n -> n.x() == tx && n.z() == tz, 5000);
    }

    @Test
    void walksAroundWallsWithoutCuttingCorners() {
        Map2 m = new Map2(
                "00000",
                "0###0",
                "00000");
        List<Node> p = go(m, 1, 2, 1, 0);
        assertNotNull(p);
        assertEquals(4, p.size(), "memutar lewat sisi kiri tanpa memotong sudut: " + p);
    }

    @Test
    void jumpsOneBlockButNotTwo() {
        assertNotNull(go(new Map2("0123"), 0, 0, 3, 0));
        assertNull(go(new Map2("0222"), 0, 0, 3, 0));
    }

    @Test
    void dropsAtMostThreeBlocks() {
        assertNotNull(go(new Map2("3000"), 0, 0, 3, 0));
        assertNull(go(new Map2("4000"), 0, 0, 3, 0));
    }

    @Test
    void reportsNoPathAndAlreadyThere() {
        assertNull(go(new Map2("00#00"), 0, 0, 4, 0));
        assertNull(go(new Map2("00 00"), 0, 0, 4, 0));
        assertTrue(go(new Map2("000"), 1, 0, 1, 0).isEmpty());
    }
}
