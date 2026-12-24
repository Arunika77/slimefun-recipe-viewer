package id.arunika.sfrecipes.ui;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.PonderScene;
import id.arunika.sfrecipes.data.PonderScenes;
import id.arunika.sfrecipes.data.WikiText;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Predicate;

/**
 * [ponder] Baris "Hold [W] to Ponder" di tooltip item Networks, seperti di mod Create. Tombolnya mengikuti tombol maju
 * milik pemain. Tooltip digambar setiap frame selama itemnya ditunjuk, jadi lamanya ditahan dihitung dari situ.
 */
public final class PonderHint {
    private static final float HOLD_SECONDS = 0.7f;
    private static final int BARS = 24;

    private static String lastKey;
    private static Screen lastScreen;
    private static long lastFrame;
    private static float held;
    /** Tombolnya harus sempat dilepas di layar ini: W yang masih tertekan dari berjalan tidak dihitung. */
    private static boolean armed;
    private static PonderScene pending;
    /** Uji klien menggantinya, karena keadaan keyboard asli tidak bisa dipalsukan. */
    private static Predicate<InputConstants.Key> pressed =
            key -> InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key.getValue());

    private PonderHint() {
    }

    public static void onTooltip(ItemStack stack, List<Component> lines) {
        Screen screen = Minecraft.getInstance().gui.screen();
        if (screen == null || lines.isEmpty()) {
            return;
        }
        Component line = line(SlimefunRecipeViewerClient.STACK_FACTORY.identifyStack(stack));
        if (line != null) {
            lines.add(1, line);
        }
    }

    /** Baris petunjuk untuk item itu, null kalau tidak punya adegan. Panggil sekali per frame. */
    public static Component line(String key) {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.gui.screen();
        PonderScene scene = key == null || screen instanceof PonderScreen ? null : PonderScenes.forItem(key);
        InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(mc.options.keyUp);
        if (scene == null || bound.getValue() < 0 || bound.getType() == InputConstants.Type.MOUSE) {
            return null;
        }
        long now = System.nanoTime();
        float seconds = (now - lastFrame) / 1e9f;
        lastFrame = now;
        boolean down = pressed.test(bound) && !typing(screen);
        if (screen != lastScreen) {
            lastScreen = screen;
            armed = false;
        }
        armed |= !down;
        if (!key.equals(lastKey) || seconds > 0.3f) {
            lastKey = key;
            held = 0;
            seconds = 0;
        }
        held = Math.max(0, Math.min(HOLD_SECONDS, down && armed ? held + seconds : held - seconds * 2));
        if (held >= HOLD_SECONDS) {
            held = 0;
            armed = false;
            pending = scene;
        }
        WikiText.setIndonesian(WikiText.wantsIndonesian(SlimefunRecipeViewerClient.CONFIG.wikiLanguage, mc.options.languageCode));
        if (held > 0) {
            int done = Math.round(BARS * held / HOLD_SECONDS);
            return Component.literal("|".repeat(done)).withStyle(ChatFormatting.WHITE)
                    .append(Component.literal("|".repeat(BARS - done)).withStyle(ChatFormatting.DARK_GRAY));
        }
        String[] parts = WikiText.tr("Hold [{0}] to Ponder").split("\\{0}", 2);
        return Component.literal(parts[0]).withStyle(ChatFormatting.DARK_GRAY)
                .append(bound.getDisplayName().copy().withStyle(ChatFormatting.WHITE))
                .append(Component.literal(parts[1]).withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Layarnya dibuka di tick berikutnya: tooltip dipanggil di tengah menggambar layar lama. */
    public static void tick(Minecraft mc) {
        PonderScene scene = pending;
        pending = null;
        if (scene != null && mc.gui.screen() != null) {
            mc.gui.setScreen(new PonderScreen(mc.gui.screen(), SlimefunRecipeViewerClient.INDEX,
                    SlimefunRecipeViewerClient.STACK_FACTORY, scene));
        }
    }

    private static boolean typing(Screen screen) {
        return screen.getFocused() instanceof EditBox box && box.isFocused()
                || screen.children().stream().anyMatch(c -> c instanceof EditBox box && box.isFocused());
    }
}
