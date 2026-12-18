package id.arunika.sfrecipes;

import id.arunika.sfrecipes.render.TintedModelSubmit;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [warna-peti] Warna harus masuk ke permukaan model, bukan ke garis tepinya. */
class TintedModelSubmitTest {
    @Test
    void colorGoesToTheSurfaceAndNotTheOutline() throws Exception {
        assertTrue(TintedModelSubmit.available());
        Object[][] seen = new Object[1][];
        var collector = (OrderedSubmitNodeCollector) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{OrderedSubmitNodeCollector.class}, (proxy, method, args) -> {
                    // cuma metode abstrak yang panjang yang benar-benar sampai ke perender
                    seen[0] = args;
                    return null;
                });
        TintedModelSubmit.submit(collector, null, 0f, null, null, 11, 22, 0xFFE8463B, null);
        assertNotNull(seen[0]);
        assertTrue(seen[0].length >= 9, "versi pendek tidak punya tempat untuk warna permukaan");
        assertEquals(11, seen[0][4]);
        assertEquals(22, seen[0][5]);
        assertEquals(0xFFE8463B, seen[0][6], "warna permukaan");
        assertEquals(0, seen[0][8], "warna garis tepi harus kosong");
    }
}
