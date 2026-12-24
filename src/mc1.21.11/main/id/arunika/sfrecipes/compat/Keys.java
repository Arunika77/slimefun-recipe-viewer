package id.arunika.sfrecipes.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/** Membaca tombol keyboard langsung, termasuk saat ada layar terbuka. Satu berkas per versi Minecraft. */
public final class Keys {
    private Keys() {
    }

    public static boolean isDown(InputConstants.Key key) {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key.getValue());
    }
}
