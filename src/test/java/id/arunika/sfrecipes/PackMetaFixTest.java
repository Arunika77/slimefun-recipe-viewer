package id.arunika.sfrecipes;

import com.google.gson.JsonParser;
import id.arunika.sfrecipes.data.PackMetaFix;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

class PackMetaFixTest {
    @Test
    void completesOnlyOverlaysThatReachNewFormats() {
        String out = PackMetaFix.complete("""
                {"pack":{"pack_format":64},"overlays":{"entries":[
                {"directory":"lama","formats":[46,55]},{"directory":"baru","formats":[63,9999]},
                {"directory":"objek","formats":{"min_inclusive":42,"max_inclusive":90}}]}}""");
        var e = JsonParser.parseString(out).getAsJsonObject().getAsJsonObject("overlays").getAsJsonArray("entries");
        assertFalse(e.get(0).getAsJsonObject().has("min_format"));
        assertEquals(63, e.get(1).getAsJsonObject().get("min_format").getAsInt());
        assertEquals(9999, e.get(1).getAsJsonObject().get("max_format").getAsInt());
        assertEquals(42, e.get(2).getAsJsonObject().get("min_format").getAsInt());
    }

    @Test
    void leavesEverythingElseUntouched() {
        for (String s : new String[]{"{\"animation\":{}}", "{\"overlays\": rusak", "{\"overlays\":[]}",
                "{\"overlays\":{\"entries\":[{\"directory\":\"a\",\"min_format\":84,\"max_format\":99}]}}"}) {
            assertSame(s, PackMetaFix.complete(s));
        }
    }
}
