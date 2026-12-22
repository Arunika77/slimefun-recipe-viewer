package id.arunika.sfrecipes.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * [mc-1.21.11] Pengganti API 26.x yang belum ada di 1.21.11. Dipanggil lewat nama.properties, bukan dari sumber 26.x.
 */
public final class Mc12111 {
    private Mc12111() {
    }

    // ------------------------------------------------------------------ event layar

    @FunctionalInterface
    public interface AfterForeground {
        void afterForeground(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float tickDelta);
    }

    @FunctionalInterface
    public interface AllowCharType {
        boolean allowCharType(Screen screen, CharacterEvent event);
    }

    /** Hanya layar terakhir yang disimpan, sama seperti event Fabric yang dibuat ulang setiap layar diinisialisasi. */
    private static Screen foregroundScreen;
    private static Event<AfterForeground> foreground;
    private static Screen charScreen;
    private static Event<AllowCharType> chars;

    public static Event<AfterForeground> afterForeground(Screen screen) {
        foregroundScreen = screen;
        foreground = EventFactory.createArrayBacked(AfterForeground.class, all -> (s, g, x, y, d) -> {
            for (AfterForeground one : all) {
                one.afterForeground(s, g, x, y, d);
            }
        });
        return foreground;
    }

    public static Event<AllowCharType> allowCharType(Screen screen) {
        charScreen = screen;
        chars = EventFactory.createArrayBacked(AllowCharType.class, all -> (s, e) -> {
            for (AllowCharType one : all) {
                if (!one.allowCharType(s, e)) {
                    return false;
                }
            }
            return true;
        });
        return chars;
    }

    public static void fireForeground(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float tickDelta) {
        if (screen == foregroundScreen) {
            foreground.invoker().afterForeground(screen, graphics, mouseX, mouseY, tickDelta);
        }
    }

    public static boolean allowsChar(Screen screen, CharacterEvent event) {
        return screen != charScreen || chars.invoker().allowCharType(screen, event);
    }

    // ------------------------------------------------------------------ garis tepi 3D

    public static void outline(SubmitNodeCollector collector, PoseStack poseStack, VoxelShape shape, RenderType type,
                               int argb, float width, boolean unused) {
        collector.submitCustomGeometry(poseStack, type, (pose, consumer) -> shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> {
            float dx = (float) (x1 - x0);
            float dy = (float) (y1 - y0);
            float dz = (float) (z1 - z0);
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            dx /= len;
            dy /= len;
            dz /= len;
            consumer.addVertex(pose, (float) x0, (float) y0, (float) z0).setColor(argb).setNormal(pose, dx, dy, dz)
                    .setLineWidth(width);
            consumer.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(argb).setNormal(pose, dx, dy, dz)
                    .setLineWidth(width);
        }));
    }

    // ------------------------------------------------------------------ pemain

    public static void message(Minecraft client, Component text) {
        client.player.displayClientMessage(text, false);
    }

    /** Refleksi memakai nama metode gagal di jar yang dipetakan ulang, jadi ayunan tangan dipanggil langsung. */
    @FunctionalInterface
    public interface Swing {
        void invoke(LivingEntity entity, InteractionHand hand) throws ReflectiveOperationException;
    }

    public static Swing method(String name, Class<?> parameter) {
        return LivingEntity::swing;
    }
}
