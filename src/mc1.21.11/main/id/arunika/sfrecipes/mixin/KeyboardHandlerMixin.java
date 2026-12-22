package id.arunika.sfrecipes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import id.arunika.sfrecipes.compat.Mc12111;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** [mc-1.21.11] Huruf yang diketik di kotak pencarian mod tidak boleh sampai ke layar di bawahnya. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @WrapOperation(method = "charTyped", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;charTyped(Lnet/minecraft/client/input/CharacterEvent;)Z"))
    private boolean sfrecipes$allowCharType(Screen screen, CharacterEvent event, Operation<Boolean> original) {
        return Mc12111.allowsChar(screen, event) && original.call(screen, event);
    }
}
