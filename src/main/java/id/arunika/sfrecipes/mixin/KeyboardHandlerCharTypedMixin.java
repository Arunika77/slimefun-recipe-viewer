package id.arunika.sfrecipes.mixin;

import id.arunika.sfrecipes.ui.ContainerOverlayController;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bridges missing ScreenKeyboardEvents.allowCharType in Fabric API 1.21.11 so typing
 * into our container search box never double-types or leaks into Creative/RecipeBook inputs.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerCharTypedMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(
            method = "charTyped(JLnet/minecraft/client/input/CharacterEvent;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/Screen;charTyped(Lnet/minecraft/client/input/CharacterEvent;)Z"
            ),
            cancellable = true
    )
    private void sfrecipes$interceptContainerCharTyped(long windowPointer, CharacterEvent event, CallbackInfo ci) {
        if (this.minecraft.screen instanceof AbstractContainerScreen<?> acs
                && ContainerOverlayController.dispatchCharTyped(acs, event)) {
            ci.cancel();
        }
    }
}
