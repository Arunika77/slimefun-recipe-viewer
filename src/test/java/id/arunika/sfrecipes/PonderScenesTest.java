package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.NetworksWiki;
import id.arunika.sfrecipes.data.PonderScene;
import id.arunika.sfrecipes.data.PonderScene.Block;
import id.arunika.sfrecipes.data.PonderScene.Flow;
import id.arunika.sfrecipes.data.PonderScenes;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.SlimefunNet;
import id.arunika.sfrecipes.data.WikiText;
import id.arunika.sfrecipes.render.PonderCamera;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [ponder] Naskah adegan harus cocok dengan data item, dan alirannya harus lewat jalan yang benar-benar tersambung. */
class PonderScenesTest {
    private final List<PonderScene> all = PonderScenes.all();

    @Test
    void everySceneUsesKnownItems() {
        var items = SlimefunData.loadFromClasspath().items();
        Set<String> unknown = new TreeSet<>();
        for (PonderScene s : all) {
            for (String key : s.keys()) {
                if (!key.startsWith("minecraft:") && !items.containsKey(key)) {
                    unknown.add(s.id() + ": " + key);
                }
            }
        }
        assertEquals(Set.of(), unknown);
    }

    @Test
    void everyFamilyLinkExists() {
        Set<String> titles = NetworksWiki.get().families().stream().map(NetworksWiki.Family::title).collect(Collectors.toSet());
        Set<String> wrong = new TreeSet<>(PonderScenes.byFamily().keySet());
        wrong.removeAll(titles);
        assertEquals(Set.of(), wrong);
        assertEquals(new HashSet<>(PonderScenes.networks()), new HashSet<>(PonderScenes.byFamily().values()), "tiap adegan terbuka dari minimal satu item");
        assertNotNull(PonderScenes.forItem("NTW_CONTROLLER"));
    }

    @Test
    void everyTextIsTranslated() {
        Set<String> missing = new TreeSet<>();
        for (PonderScene s : all) {
            for (String text : s.texts()) {
                if (text.chars().anyMatch(Character::isLetter) && !WikiText.dictionary().containsKey(text)) {
                    missing.add(text);
                }
            }
        }
        assertEquals(Set.of(), missing);
    }

    @Test
    void flowsFollowConnectedBlocks() {
        for (PonderScene s : all) {
            for (Flow f : s.flows()) {
                int[][] c = f.cells();
                String where = s.id() + " " + f.item();
                float t = f.span().from() + 1;
                Block end = s.blockAt(c[c.length - 1][0], c[c.length - 1][1], c[c.length - 1][2], t);
                if (f.hand()) {
                    assertTrue(end != null || s.blockAt(c[0][0], c[0][1], c[0][2], t) != null, where + ": tidak masuk atau keluar dari blok");
                    continue;
                }
                assertNotNull(end, where + ": tujuannya kosong");
                assertNotNull(s.blockAt(c[0][0], c[0][1], c[0][2], t), where + ": asalnya kosong");
                for (int i = 1; i < c.length; i++) {
                    int step = Math.abs(c[i][0] - c[i - 1][0]) + Math.abs(c[i][1] - c[i - 1][1]) + Math.abs(c[i][2] - c[i - 1][2]);
                    assertEquals(1, step, where + ": lompat di sel " + i);
                    // Line Transfer menggambar barangnya di atas deretan mesin, selain itu harus lewat blok
                    if (s.network() != null) {
                        assertTrue(s.blockAt(c[i][0], c[i][1], c[i][2], t) != null || onWire(s, c[i], t), where + ": di luar garis sambungan, sel " + i);
                    } else if (!s.id().equals("line")) {
                        assertNotNull(s.blockAt(c[i][0], c[i][1], c[i][2], t), where + ": tidak ada blok di sel " + i);
                    }
                }
            }
        }
    }

    private static boolean onWire(PonderScene s, int[] c, float t) {
        return SlimefunNet.lines(s, t).stream().anyMatch(l -> between(l.from().x(), c[0], l.to().x()) && between(l.from().y(), c[1], l.to().y())
                && between(l.from().z(), c[2], l.to().z()));
    }

    private static boolean between(int a, int x, int b) {
        return x >= Math.min(a, b) && x <= Math.max(a, b);
    }

    @Test
    void oneControllerAndNoOverlap() {
        for (PonderScene s : all) {
            for (float t = 0; t < s.length(); t += 4) {
                Set<String> cells = new HashSet<>();
                int controllers = 0;
                for (Block b : s.blocks()) {
                    if (b.span().at(t)) {
                        assertTrue(cells.add(b.x() + "," + b.y() + "," + b.z()), s.id() + ": dua blok di sel yang sama");
                        controllers += b.key().equals("NTW_CONTROLLER") ? 1 : 0;
                    }
                }
                // adegan pertama memang memperlihatkan controller kedua yang terlepas
                assertTrue(controllers <= (s.id().equals("first") ? 2 : 1), s.id() + ": controller lebih dari satu");
            }
        }
    }

    @Test
    void stepsAreReadable() {
        for (PonderScene s : all) {
            float end = 0;
            for (PonderScene.Step step : s.steps()) {
                assertEquals(end, step.span().from(), 0.01f, s.id() + ": langkah tidak bersambung");
                end = step.span().until();
                float seconds = (end - step.span().from()) / 20;
                assertTrue(step.text().length() / seconds <= 18, s.id() + ": terlalu cepat untuk dibaca: " + step.text());
                assertTrue(step.text().length() <= 170, s.id() + ": terlalu panjang: " + step.text());
            }
            assertEquals(s.length(), end, 0.01f);
            assertEquals(s.steps().size() - 1, s.stepAt(s.length()));
            assertFalse(s.steps().size() < 5, s.id());
        }
    }

    @Test
    void cameraKeepsUpAndRight() {
        PonderCamera cam = new PonderCamera();
        cam.frame(new int[]{0, 0, 0, 5, 2, 3}, 0, 0, 400, 200, 30);
        Vector3f origin = cam.project(0, 0, 0);
        assertTrue(cam.project(0, 1, 0).y < origin.y, "atas ada di atas");
        assertTrue(cam.project(1, 0, 0).x > origin.x, "x positif ke kanan");
        assertTrue(cam.project(0, 0, 1).z > origin.z, "z positif ke arah penonton");
        assertTrue(cam.project(0, 0, 1).y > origin.y, "dilihat dari atas: yang dekat lebih rendah");
        assertEquals(3, cam.visibleFaces(0, 0, 0).length);
        for (int i = 0; i < 8; i++) {
            Vector3f v = cam.project((i & 1) * 5, (i >> 1 & 1) * 2, (i >> 2) * 3);
            assertTrue(v.x >= 0 && v.x <= 400 && v.y >= 30 && v.y <= 200, "sudut " + i + " muat di layar: " + v);
        }
        Vector3f middle = cam.project(2.5f, 0.5f, 1.5f);
        assertTrue(cam.covers(2, 0, 1, middle.x, middle.y));
        assertFalse(cam.covers(0, 0, 0, middle.x, middle.y));
    }
}
