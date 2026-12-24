package id.arunika.sfrecipes.data;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * [wiki-bahasa] Teks wiki dalam bahasa Indonesia. Kuncinya teks Inggris yang ada di kode dan data, jadi teks tanpa
 * terjemahan (nama item, nama efek) tampil apa adanya. Terjemahannya di wiki_id.json.
 */
public final class WikiText {
    private static final String PATH = "/assets/slimefunrecipeviewer/wiki_id.json";
    private static Map<String, String> dictionary;
    private static boolean indonesian;
    /** Hanya untuk uji: teks yang digambar tanpa terjemahan. Null = tidak dicatat. */
    private static Set<String> missing;
    private static final Set<String> done = new HashSet<>();

    private WikiText() {
    }

    public static synchronized Map<String, String> dictionary() {
        if (dictionary == null) {
            try (InputStream in = WikiText.class.getResourceAsStream(PATH)) {
                if (in == null) {
                    throw new IllegalStateException("Missing " + PATH);
                }
                dictionary = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8),
                        new TypeToken<Map<String, String>>() { }.getType());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return dictionary;
    }

    /** {@code setting}: "auto" mengikuti bahasa Minecraft, selain itu "id" atau "en". */
    public static boolean wantsIndonesian(String setting, String gameLanguage) {
        if ("id".equals(setting) || "en".equals(setting)) {
            return "id".equals(setting);
        }
        return gameLanguage != null && gameLanguage.startsWith("id_");
    }

    public static void setIndonesian(boolean on) {
        indonesian = on;
    }

    public static boolean isIndonesian() {
        return indonesian;
    }

    public static String tr(String text) {
        if (!indonesian || text == null) {
            return text;
        }
        String found = dictionary().get(text);
        if (missing != null) {
            if (found != null) {
                done.add(found);
            } else if (!done.contains(text)) {
                missing.add(text);
            }
        }
        return found != null ? found : text;
    }

    /** Kalimat dengan isian {0}, {1}, ... */
    public static String t(String template, Object... args) {
        String out = tr(template);
        for (int i = 0; i < args.length; i++) {
            out = out.replace("{" + i + "}", String.valueOf(args[i]));
        }
        if (missing != null) {
            done.add(out);
        }
        return out;
    }

    /** Untuk kata yang artinya tergantung tempatnya, jadi tidak bisa lewat kamus. */
    public static String pick(String en, String id) {
        if (missing != null) {
            done.add(id);
        }
        return indonesian ? id : en;
    }

    public static void recordMissing() {
        missing = new TreeSet<>();
    }

    public static Set<String> missing() {
        return missing == null ? Set.of() : missing;
    }
}
