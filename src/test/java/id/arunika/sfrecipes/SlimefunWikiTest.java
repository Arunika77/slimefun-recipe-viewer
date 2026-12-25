package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.PonderScene;
import id.arunika.sfrecipes.data.PonderScene.Block;
import id.arunika.sfrecipes.data.PonderScenes;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import id.arunika.sfrecipes.data.SlimefunWiki;
import id.arunika.sfrecipes.data.SlimefunWiki.Machine;
import id.arunika.sfrecipes.data.WikiText;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [wiki-slimefun] Isi wiki pemula dan susunan mesin di adegannya harus cocok dengan data resep. */
class SlimefunWikiTest {
    private final SlimefunData.Database db = SlimefunData.loadFromClasspath();
    private final RecipeIndex index = new RecipeIndex(db);

    @Test
    void everyMachineHasALayoutAndAScene() {
        for (Machine m : SlimefunWiki.machines()) {
            assertTrue(db.items().containsKey(m.key()), m.key());
            assertNotNull(m.scene(), m.key());
            RecipeDef layout = SlimefunWiki.layout(index.getRecipesFor(m.key()));
            if (m.click() < 0) {
                assertNull(layout, m.key());
                assertFalse(index.getRecipesFor(m.key()).isEmpty(), m.key());
            } else {
                assertNotNull(layout, m.key());
                assertNotNull(layout.grid().get(m.click()), m.key() + ": petak yang diklik kosong");
            }
        }
    }

    /** Setiap klik kanan yang membuat barang harus mengenai blok pemicu di mesin yang susunannya benar. */
    @Test
    void scenesBuildTheMachinesLikeTheData() {
        Set<String> clicked = new HashSet<>();
        for (PonderScene s : PonderScenes.slimefun()) {
            for (PonderScene.Click c : s.clicks()) {
                if (s.network() != null || "Gold Pan in your hand".equals(c.text())) {
                    continue; // gravel di tanah atau bagian jaringan, bukan mesin
                }
                List<String> found = SlimefunWiki.machines().stream().filter(m -> m.click() >= 0 && matches(s, c, m)).map(Machine::key).toList();
                assertEquals(1, found.size(), s.id() + ": klik '" + c.text() + "' mengenai " + found);
                clicked.add(found.get(0));
            }
        }
        for (Machine m : SlimefunWiki.machines()) {
            if (m.click() >= 0 && !m.key().equals("MAKESHIFT_SMELTERY")) {
                assertTrue(clicked.contains(m.key()), "mesin belum diperagakan: " + m.key());
            }
        }
    }

    /** Aturan Slimefun: susunan 3x3 boleh menghadap kiri-kanan atau depan-belakang, dan arah bloknya tidak dilihat. */
    private boolean matches(PonderScene s, PonderScene.Click c, Machine m) {
        List<SlotIngredient> grid = SlimefunWiki.layout(index.getRecipesFor(m.key())).grid();
        for (int[] dir : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            boolean ok = true;
            for (int i = 0; i < 9 && ok; i++) {
                SlotIngredient want = grid.get(i);
                if (want == null) {
                    continue;
                }
                int side = i % 3 - m.click() % 3;
                Block b = s.blockAt(c.x() + dir[0] * side, c.y() + m.click() / 3 - i / 3, c.z() + dir[1] * side, c.span().from() + 1);
                String id = want.id().equals("minecraft:flint_and_steel") ? "minecraft:fire" : want.id();
                ok = b != null && b.key().equals(id);
            }
            if (ok) {
                return true;
            }
        }
        return false;
    }

    @Test
    void makeshiftSmelteryIsBuiltAtTheEnd() {
        PonderScene s = PonderScenes.forItem("MAKESHIFT_SMELTERY");
        float t = s.length() - 1;
        List<SlotIngredient> grid = SlimefunWiki.layout(index.getRecipesFor("MAKESHIFT_SMELTERY")).grid();
        for (int i = 0; i < 9; i++) {
            if (grid.get(i) != null) {
                String id = grid.get(i).id().equals("minecraft:flint_and_steel") ? "minecraft:fire" : grid.get(i).id();
                assertEquals(id, s.blockAt(i % 3 - 1, 3 - i / 3, 0, t).key());
            }
        }
    }

    /** Isi dispenser yang benar di adegan harus sama dengan resep aslinya, petak demi petak. */
    @Test
    void shapedRecipesMatchTheData() {
        shaped("sf_table", "GOLD_PAN");
        shaped("sf_mistakes", "GOLD_PAN");
        shaped("sf_armor", "GLOWSTONE_HELMET");
        shaped("sf_workbench", "ENDER_BACKPACK");
    }

    private void shaped(String scene, String output) {
        PonderScene s = PonderScenes.slimefun().stream().filter(x -> x.id().equals(scene)).findFirst().orElseThrow();
        List<String> want = index.getRecipesFor(output).get(0).grid().stream().map(i -> i == null ? "" : i.id()).toList();
        assertTrue(s.slots().stream().anyMatch(x -> x.items().equals(want)), scene + " tidak memuat resep " + output + " " + want);
    }

    @Test
    void usesOfAMachineAreTheItemsMadeThere() {
        assertTrue(index.getUsesFor("ENHANCED_CRAFTING_TABLE").stream().anyMatch(r -> r.output().id().equals("GOLD_PAN")));
        assertTrue(index.getUsesFor("GRIND_STONE").stream().anyMatch(r -> r.output().id().equals("minecraft:gravel")));
        assertTrue(index.getUsesFor("AUTOMATED_PANNING_MACHINE").isEmpty());
    }

    @Test
    void everyTextIsTranslated() {
        Set<String> missing = new TreeSet<>();
        for (Machine m : SlimefunWiki.machines()) {
            need(missing, m.what());
            m.how().forEach(x -> need(missing, x));
            m.know().forEach(x -> need(missing, x));
        }
        for (String page : List.of("start", "energy", "cargo", "help")) {
            for (List<String> b : SlimefunWiki.page(page)) {
                if (b.get(0).equals("range")) {
                    assertTrue(db.items().containsKey(b.get(1)) && db.items().containsKey(b.get(2)), b.toString());
                    assertEquals(SlimefunWiki.network(b.get(1)).range, Integer.parseInt(b.get(4)));
                    continue;
                }
                int from = b.get(0).equals("step") ? 3 : b.get(0).equals("pick") ? 2 : 1;
                if (from > 1) {
                    String key = b.get(from - 1);
                    assertTrue(key.startsWith("minecraft:") || db.items().containsKey(key), key);
                }
                b.subList(from, b.size()).forEach(x -> need(missing, x));
            }
        }
        assertEquals(Set.of(), missing);
    }

    private static void need(Set<String> missing, String text) {
        if (!WikiText.dictionary().containsKey(text)) {
            missing.add(text);
        }
    }
}
