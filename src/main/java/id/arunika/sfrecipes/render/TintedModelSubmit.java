package id.arunika.sfrecipes.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.lang.reflect.Method;

/**
 * [warna-peti] Mengirim model berwarna ke perender, untuk 26.2 dan 26.3 sekaligus.
 * Harus memakai submitModel yang PANJANG: (light, overlay, tint, sprite, outline). Pada versi pendek angka ketiganya
 * adalah warna garis tepi, sehingga peti tampil putih dan hanya garisnya yang berwarna.
 */
public final class TintedModelSubmit {
    private static final Method TINTED = find("submitModel", 9, 10);
    private static final Method CRUMBLE = find("submitCrumblingOverlay", 8, 8);

    private TintedModelSubmit() {
    }

    /** Dicari lewat bentuk parameternya karena tipe sprite berbeda: TextureAtlasSprite (26.2), UvMapping (26.3). */
    private static Method find(String name, int min, int max) {
        for (Method m : OrderedSubmitNodeCollector.class.getMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getName().equals(name) && p.length >= min && p.length <= max
                    && p[0] == Model.class && p[3] == RenderType.class
                    && p[4] == int.class && p[5] == int.class && p[6] == int.class
                    && (p.length == 8 || (!p[7].isPrimitive() && p[8] == int.class))) {
                return m;
            }
        }
        return null;
    }

    public static boolean available() {
        return TINTED != null;
    }

    public static void submit(OrderedSubmitNodeCollector collector, Model<?> model, Object state, PoseStack pose,
                              RenderType type, int light, int overlay, int tint,
                              ModelFeatureRenderer.CrumblingOverlay breaking) throws ReflectiveOperationException {
        if (TINTED.getParameterCount() == 10) {
            TINTED.invoke(collector, model, state, pose, type, light, overlay, tint, null, 0, breaking);
        } else {
            TINTED.invoke(collector, model, state, pose, type, light, overlay, tint, null, 0);
        }
    }

    /** Hanya 26.3: retakan saat dihancurkan dikirim terpisah. */
    public static void submitCrumbling(OrderedSubmitNodeCollector collector, Model<?> model, Object state,
                                       PoseStack pose, RenderType type, int light, int overlay,
                                       ModelFeatureRenderer.CrumblingOverlay breaking)
            throws ReflectiveOperationException {
        if (CRUMBLE != null && breaking != null) {
            CRUMBLE.invoke(collector, model, state, pose, type, light, overlay, -1, breaking);
        }
    }
}
