package id.arunika.sfrecipes.render;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/**
 * [ponder] Menggambar adegan ke tekstur di dalam GUI, lewat jalur yang sama dengan gambar pemain di layar inventory.
 * Bloknya memakai model dunia, jadi tampilannya mengikuti resource pack pemain.
 */
public final class PonderRenderer extends PictureInPictureRenderer<PonderView> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();

    @Override
    public Class<PonderView> getRenderStateClass() {
        return PonderView.class;
    }

    @Override
    protected String getTextureLabel() {
        return "slimefunrecipeviewer ponder";
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2f;
    }

    @Override
    protected void renderToTexture(PonderView view, PoseStack pose, SubmitNodeCollector out) {
        Minecraft mc = Minecraft.getInstance();
        mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
        pose.translate(view.shiftX() / view.scale(), view.shiftY() / view.scale(), 0);
        pose.rotateAround(view.rotation(), 0, 0, 0); // mulPose(Quaternionf) tidak ada lagi di 26.3
        pose.translate(-view.center().x, -view.center().y, -view.center().z);
        // barang pipih menghadap penonton, bukan lampu, jadi gelap; pakai cahaya sisi atas blok
        Matrix3f lit = new Matrix3f(pose.last().normal()).rotateX((float) -Math.PI / 2);

        BlockModelResolver resolver = new BlockModelResolver(mc.getModelManager());
        Map<BlockState, BlockModelRenderState> models = new HashMap<>();
        for (PonderView.Solid s : view.solids()) {
            pose.pushPose();
            pose.translate(s.x() + 0.5f, s.y() + 0.5f, s.z() + 0.5f);
            pose.scale(s.size(), s.size(), s.size());
            if (s.head() != null) {
                item(mc, s.head(), ItemDisplayContext.NONE, pose, null, out);
            } else {
                pose.translate(-0.5f, -0.5f, -0.5f);
                models.computeIfAbsent(s.state(), k -> {
                    BlockModelRenderState m = new BlockModelRenderState();
                    resolver.update(m, k, CONTEXT);
                    return m;
                }).submit(pose, out, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            }
            pose.popPose();
        }

        // kebalikan putaran kamera, lalu setengah putaran: sisi depan barang menghadap penonton
        Quaternionf face = new Quaternionf(view.rotation()).conjugate().rotateX((float) Math.PI);
        SubmitNodeCollector early = early(out);
        for (PonderView.Loose l : view.loose()) {
            pose.pushPose();
            pose.translate(l.x(), l.y(), l.z());
            pose.rotateAround(face, 0, 0, 0);
            pose.scale(l.size(), l.size(), l.size());
            item(mc, l.stack(), ItemDisplayContext.GUI, pose, lit, early);
            pose.popPose();
        }
    }

    /**
     * Penampung yang digambar lebih dulu dari blok. Kaca ikut menulis kedalaman, jadi barang di dalamnya hilang kalau
     * digambar sesudah kacanya.
     */
    private static SubmitNodeCollector early(SubmitNodeCollector out) {
        OrderedSubmitNodeCollector first = out.order(-1);
        return (SubmitNodeCollector) Proxy.newProxyInstance(PonderRenderer.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class},
                (self, method, args) -> method.getReturnType() == OrderedSubmitNodeCollector.class ? first : method.invoke(first, args));
    }

    /** {@code flat}: arah permukaan untuk barang pipih; null berarti ikut putaran barangnya. */
    private static void item(Minecraft mc, ItemStack stack, ItemDisplayContext context, PoseStack pose, Matrix3f flat, SubmitNodeCollector out) {
        ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, stack, context, mc.level, null, 0);
        if (flat != null && !state.usesBlockLight()) {
            pose.last().normal().set(flat);
        }
        state.submit(pose, out, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }
}
