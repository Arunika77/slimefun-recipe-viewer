package id.arunika.sfrecipes.render;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** [ponder] Potret satu adegan pada satu saat, siap digambar oleh {@link PonderRenderer}. */
public record PonderView(List<Solid> solids, List<Loose> loose, Quaternionf rotation, Vector3f center,
                         float shiftX, float shiftY, int x0, int y0, int x1, int y1, float scale,
                         ScreenRectangle scissorArea, ScreenRectangle bounds) implements PictureInPictureRenderState {
    /** Satu blok; {@code head} terisi untuk kepala bertekstur, yang tidak bisa digambar dari BlockState saja. */
    public record Solid(BlockState state, ItemStack head, float x, float y, float z, float size) {
    }

    /** Barang yang melayang dan selalu menghadap penonton. */
    public record Loose(ItemStack stack, float x, float y, float z, float size) {
    }

    /** Gambarnya setengah lebar dan tinggi {@code area} dari titik tengahnya; pusat kamera boleh bergeser dari situ. */
    public static PonderView of(List<Solid> solids, List<Loose> loose, PonderCamera camera, int x, int y, int w, int h) {
        return new PonderView(solids, loose, new Quaternionf(camera.rotation()), new Vector3f(camera.center()),
                camera.midX() - (x + w / 2f), camera.midY() - (y + h / 2f), x, y, x + w, y + h, camera.scale(), null,
                PictureInPictureRenderState.getBounds(x, y, x + w, y + h, null));
    }
}
