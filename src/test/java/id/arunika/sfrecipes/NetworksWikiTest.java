package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.NetworksWiki;
import id.arunika.sfrecipes.data.NetworksWiki.Family;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [wiki-networks] Isi wiki harus mencakup setiap item Networks dan hanya menunjuk item yang ada. */
class NetworksWikiTest {
    private static final Map<String, Integer> BLOCKS = Map.of(
            "section", 2, "text", 2, "note", 2, "fact", 3, "step", 5, "pick", 4, "mode", 5);
    private static final Set<String> CATS = Set.of("Basics", "Grids", "Storage", "Cells", "Move", "Craft", "Tools");

    private final NetworksWiki wiki = NetworksWiki.get();
    private final SlimefunData.Database data = SlimefunData.loadFromClasspath();

    @Test
    void everyNetworksItemIsExplainedOnce() {
        Set<String> items = data.items().values().stream().filter(i -> "networks_expansion".equals(i.addon()))
                .map(SlimefunData.SlimefunItemDef::key).collect(Collectors.toSet());
        Set<String> seen = new HashSet<>();
        for (Family f : wiki.families()) {
            for (String key : f.items().keySet()) {
                assertTrue(seen.add(key), key + " is in two families");
            }
        }
        assertEquals(items, seen);
        assertEquals(items.size(), wiki.itemCount());
    }

    @Test
    void familiesAreComplete() {
        for (Family f : wiki.families()) {
            assertTrue(CATS.contains(f.cat()), f.title());
            assertFalse(f.what().isBlank(), f.title());
            assertFalse(f.how().isEmpty(), f.title());
            assertTrue(Set.of("", "modes", "craft").contains(f.more()), f.title());
        }
    }

    @Test
    void pagesUseKnownBlocksAndItems() {
        for (String page : List.of("start", "modes", "craft")) {
            assertFalse(wiki.page(page).isEmpty());
            for (List<String> b : wiki.page(page)) {
                assertEquals(BLOCKS.get(b.get(0)), b.size(), b.toString());
                if (b.get(0).equals("step") || b.get(0).equals("pick")) {
                    String key = b.get(b.get(0).equals("step") ? 2 : 1);
                    assertTrue(wiki.familyOf(key) != null, key);
                }
            }
        }
    }

    /** Kalau data resep diperbarui dari commit lain, isi wiki harus ditinjau ulang juga. */
    @Test
    void wikiMatchesTheRecipeDataCommit() {
        assertTrue(data.sourceCommit().contains("networks_expansion:" + wiki.commit().substring(0, 8)), data.sourceCommit());
    }
}
