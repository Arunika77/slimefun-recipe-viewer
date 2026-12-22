package id.arunika.sfrecipes.mixin;

import id.arunika.sfrecipes.compat.Mc12111;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** [mc-1.21.11] Sesudah isi layar, sebelum tooltip, supaya tooltip tetap di atas panel. */
@Mixin(Screen.class)
public abstract class ScreenForegroundMixin {
    @Inject(method = "renderWithTooltipAndSubtitles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;renderDeferredElements()V"))
    private void sfrecipes$afterForeground(GuiGraphics graphics, int mouseX, int mouseY, float tickDelta, CallbackInfo ci) {
        Mc12111.fireForeground((Screen) (Object) this, graphics, mouseX, mouseY, tickDelta);
    }
}
