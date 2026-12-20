package id.arunika.sfrecipes.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * [pack-lama] Pack buatan ItemsAdder untuk 1.21.x (mis. Slimefun Resourcepack xMikux) menulis overlay "formats": [63, 9999]
 * tanpa min_format/max_format. Game 26.x menolak seluruh pack karenanya, jadi isian itu dilengkapi saat pack.mcmeta dibaca.
 * Berkas pack sendiri tidak diubah.
 */
public final class PackMetaFix {
    /** Format terakhir yang masih boleh memakai "formats" saja. */
    private static final int LAST_OLD_FORMAT = 64;

    private PackMetaFix() {
    }

    /** Isi yang sudah dilengkapi, atau teks asli kalau tidak ada yang perlu diubah. */
    public static String complete(String json) {
        if (!json.contains("\"overlays\"")) {
            return json;
        }
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            boolean changed = false;
            for (JsonElement el : root.getAsJsonObject("overlays").getAsJsonArray("entries")) {
                JsonObject entry = el.getAsJsonObject();
                if (entry.has("min_format") || entry.has("max_format") || !entry.has("formats")) {
                    continue;
                }
                int min;
                int max;
                JsonElement formats = entry.get("formats");
                if (formats instanceof JsonArray a) {
                    min = a.get(0).getAsInt();
                    max = a.get(1).getAsInt();
                } else if (formats instanceof JsonObject o) {
                    min = o.get("min_inclusive").getAsInt();
                    max = o.get("max_inclusive").getAsInt();
                } else {
                    continue;
                }
                if (max > LAST_OLD_FORMAT) {
                    entry.addProperty("min_format", min);
                    entry.addProperty("max_format", max);
                    changed = true;
                }
            }
            return changed ? root.toString() : json;
        } catch (RuntimeException e) {
            return json; // biar game yang melaporkan pack.mcmeta yang rusak
        }
    }
}
