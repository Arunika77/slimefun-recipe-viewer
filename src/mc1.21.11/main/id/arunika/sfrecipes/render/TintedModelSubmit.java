package id.arunika.sfrecipes.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;

/** [warna-peti] Versi 1.21.11: dipanggil langsung karena refleksi lewat nama gagal di jar yang dipetakan ulang. */
public final class TintedModelSubmit {
    private TintedModelSubmit() {
    }

    public static boolean available() {
        return true;
    }

    public static <S> void submit(OrderedSubmitNodeCollector collector, Model<? super S> model, S state, PoseStack pose,
                                  RenderType type, int light, int overlay, int tint,
                                  ModelFeatureRenderer.CrumblingOverlay breaking) {
        collector.submitModel(model, state, pose, type, light, overlay, tint, null, 0, breaking);
    }
}
