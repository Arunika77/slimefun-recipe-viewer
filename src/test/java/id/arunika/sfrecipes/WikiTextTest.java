package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.NetworksWiki;
import id.arunika.sfrecipes.data.NetworksWiki.Family;
import id.arunika.sfrecipes.data.SlimeTinkerData;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.WikiText;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [wiki-bahasa] Setiap teks data wiki harus punya terjemahan, dan terjemahan tidak boleh mengubah nama item. */
class WikiTextTest {
    private final Map<String, String> dict = WikiText.dictionary();

    @AfterEach
    void english() {
        WikiText.setIndonesian(false);
    }

    @Test
    void everyNetworksTextIsTranslated() {
        Set<String> missing = new TreeSet<>();
        NetworksWiki wiki = NetworksWiki.get();
        for (Family f : wiki.families()) {
            need(missing, f.what());
            f.how().forEach(s -> need(missing, s));
            f.know().forEach(s -> need(missing, s));
            f.items().values().forEach(s -> need(missing, s));
        }
        for (String page : List.of("start", "modes", "craft")) {
            for (List<String> b : wiki.page(page)) {
                // unsur sebelum ini berupa jenis blok, nomor, kunci item, atau nama yang memang tetap Inggris
                int from = switch (b.get(0)) {
                    case "step", "pick" -> 3;
                    case "mode" -> 2;
                    default -> 1;
                };
                b.subList(from, b.size()).forEach(s -> need(missing, s));
            }
        }
        assertEquals(Set.of(), missing);
    }

    @Test
    void everyTinkerTextIsTranslated() {
        Set<String> missing = new TreeSet<>();
        SlimeTinkerData data = SlimeTinkerData.loadFromClasspath();
        data.allMaterials().forEach(m -> m.traits().values().forEach(t -> need(missing, t.description())));
        data.modifiers().forEach(m -> need(missing, m.description()));
        assertEquals(Set.of(), missing);
    }

    private void need(Set<String> missing, String text) {
        if (!text.isEmpty() && !dict.containsKey(text)) {
            missing.add(text);
        }
    }

    @Test
    void namesStayAsTheyAreInTheGame() {
        for (SlimefunData.SlimefunItemDef item : SlimefunData.loadFromClasspath().items().values()) {
            String name = item.name() == null ? "" : item.name();
            for (String shown : List.of(name, name.replace(" Chicken", ""), name.replaceFirst("^.*Plant: ", ""))) {
                assertEquals(shown, dict.getOrDefault(shown, shown), item.key());
            }
        }
        for (var m : SlimeTinkerData.loadFromClasspath().allMaterials()) {
            assertEquals(m.name(), dict.getOrDefault(m.name(), m.name()));
            m.traits().values().forEach(t -> assertEquals(t.name(), dict.getOrDefault(t.name(), t.name())));
        }
    }

    @Test
    void placeholdersMatchAndNothingIsTranslatedTwice() {
        Pattern slot = Pattern.compile("\\{\\d}");
        dict.forEach((en, id) -> {
            assertFalse(id.isBlank(), en);
            assertEquals(slots(slot, en), slots(slot, id), en);
            assertEquals(id, dict.getOrDefault(id, id), en);
        });
    }

    private static Set<String> slots(Pattern p, String s) {
        Set<String> out = new TreeSet<>();
        Matcher m = p.matcher(s);
        while (m.find()) {
            out.add(m.group());
        }
        return out;
    }

    @Test
    void followsMinecraftUnlessChosen() {
        assertTrue(WikiText.wantsIndonesian("auto", "id_id"));
        assertFalse(WikiText.wantsIndonesian("auto", "en_us"));
        assertFalse(WikiText.wantsIndonesian("en", "id_id"));
        assertTrue(WikiText.wantsIndonesian("id", "en_us"));
        assertTrue(WikiText.wantsIndonesian(null, "id_id"));
    }

    @Test
    void searchKnowsBothLanguages() {
        SlimeTinkerData data = SlimeTinkerData.loadFromClasspath();
        assertEquals(0, data.searchTraits("melebur", null, null).size());
        int english = data.searchTraits("smelts", null, null).size();
        WikiText.setIndonesian(true);
        assertTrue(english > 0);
        assertEquals(english, data.searchTraits("melebur", null, null).size());
        assertEquals(english, data.searchTraits("smelts", null, null).size());
        assertEquals("Cari di 7 item", WikiText.t("Search {0} items", 7));
    }
}
