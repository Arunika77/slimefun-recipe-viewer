package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.PonderScene;
import id.arunika.sfrecipes.data.PonderScene.Block;
import id.arunika.sfrecipes.data.PonderScene.Mood;
import id.arunika.sfrecipes.data.PonderScenes;
import id.arunika.sfrecipes.data.SlimefunNet;
import id.arunika.sfrecipes.data.SlimefunNet.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [wiki-energi-kargo] Yang diperagakan adegan (hijau, merah, hitungan blok, arah node) harus cocok dengan aturan Slimefun. */
class SlimefunNetTest {
    private final List<PonderScene> scenes = PonderScenes.slimefun().stream().filter(s -> s.network() != null).toList();

    private static boolean part(Kind net, Block b) {
        return b != null && (b.key().equals(net.core) || net.relays.contains(b.key()) || net.ends.contains(b.key()));
    }

    @Test
    void bothNetworksHaveScenes() {
        assertEquals(6, Kind.ENERGY.range);
        assertEquals(5, Kind.CARGO.range);
        for (Kind k : Kind.values()) {
            assertTrue(scenes.stream().filter(s -> s.network() == k).count() >= 3);
        }
    }

    /** Hijau = tersambung, merah = tidak, dinilai di akhir langkahnya. */
    @Test
    void marksTellTheTruth() {
        for (PonderScene s : scenes) {
            for (PonderScene.Mark m : s.marks()) {
                float t = m.span().until() - 1;
                Block b = s.blockAt(m.x(), m.y(), m.z(), t);
                // node di cg_start merah karena daftarnya kosong, bukan karena terputus
                if (!part(s.network(), b) || m.mood() == Mood.FOCUS || s.id().equals("cg_start")) {
                    continue;
                }
                assertEquals(m.mood() == Mood.GOOD, SlimefunNet.connected(s, b, t), s.id() + " " + b.key() + " pada " + t);
            }
        }
    }

    @Test
    void countsMatchTheRule() {
        int seen = 0;
        for (PonderScene s : scenes) {
            for (PonderScene.Count c : s.counts()) {
                float t = c.span().until() - 1;
                Block a = s.blockAt(c.a()[0], c.a()[1], c.a()[2], t);
                Block b = s.blockAt(c.b()[0], c.b()[1], c.b()[2], t);
                assertTrue(part(s.network(), a) && part(s.network(), b), s.id() + ": hitungan harus dari bagian ke bagian");
                assertEquals(c.between().length <= s.network().range, SlimefunNet.connected(s, b, t), s.id() + " " + c.between().length);
                seen++;
            }
        }
        assertTrue(seen >= 7);
    }

    /** Node kargo harus menempel di sisi peti atau mesin. */
    @Test
    void nodesHangOnAContainer() {
        for (PonderScene s : scenes) {
            for (Block b : s.blocks()) {
                if (!b.key().startsWith("CARGO_INPUT") && !b.key().startsWith("CARGO_OUTPUT")) {
                    continue;
                }
                int i = b.what().indexOf("[wall=");
                assertTrue(i > 0, s.id() + ": node tanpa arah dinding");
                String side = b.what().substring(i + 6, b.what().length() - 1);
                int dx = side.equals("east") ? 1 : side.equals("west") ? -1 : 0;
                int dz = side.equals("south") ? 1 : side.equals("north") ? -1 : 0;
                Block on = s.blockAt(b.x() + dx, b.y(), b.z() + dz, b.span().from() + 1);
                assertNotNull(on, s.id() + ": node menempel di udara");
                assertTrue(on.key().equals("minecraft:chest") || on.key().startsWith("ELECTRIC_"), s.id() + ": node di " + on.key());
            }
        }
    }
}
