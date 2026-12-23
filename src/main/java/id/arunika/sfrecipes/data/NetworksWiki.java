package id.arunika.sfrecipes.data;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * [wiki-networks] Isi wiki Networks dari networks_wiki.json. Berkas itu dibuat oleh tools/build_networks_wiki.py;
 * ubah isinya di sana, bukan di JSON-nya.
 */
public final class NetworksWiki {
    private static final String PATH = "/assets/slimefunrecipeviewer/networks_wiki.json";
    private static NetworksWiki instance;

    /** Item yang fungsinya sama. {@code items}: kunci item ke keterangan pembedanya. {@code more}: tab yang membahasnya. */
    public record Family(String cat, String title, LinkedHashMap<String, String> items, String what,
                         List<String> how, List<String> know, String more) {
    }

    private record Root(String commit, List<Family> families, Map<String, List<List<String>>> pages) {
    }

    private final Root root;
    private final Map<String, Family> byKey = new HashMap<>();

    private NetworksWiki(Root root) {
        this.root = root;
        for (Family f : root.families()) {
            for (String key : f.items().keySet()) {
                byKey.put(key, f);
            }
        }
    }

    public static synchronized NetworksWiki get() {
        if (instance == null) {
            try (InputStream in = NetworksWiki.class.getResourceAsStream(PATH)) {
                if (in == null) {
                    throw new IllegalStateException("Missing " + PATH);
                }
                instance = new NetworksWiki(new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Root.class));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return instance;
    }

    /** Commit kode Networks yang menjadi dasar isi wiki. */
    public String commit() {
        return root.commit();
    }

    public List<Family> families() {
        return root.families();
    }

    public Family familyOf(String itemKey) {
        return itemKey == null ? null : byKey.get(itemKey);
    }

    public int itemCount() {
        return byKey.size();
    }

    /** Halaman "start", "modes", atau "craft": daftar blok, unsur pertamanya jenis blok. */
    public List<List<String>> page(String name) {
        return root.pages().get(name);
    }
}
