package id.arunika.sfrecipes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.ui.InventoryEffectsHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adjusts vanilla active effect layout beside Inventory / Creative screens so effects
 * respect the right-hand Slimefun Recipe Viewer panel and optionally omit opaque
 * background frames.
 */
@Mixin(EffectsInInventory.class)
public abstract class EffectsInInventoryMixin {
    @Shadow
    @Final
    private AbstractContainerScreen<?> screen;

    @ModifyExpressionValue(
            method = {"canSeeEffects", "extractRenderState"},
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;width:I"
            )
    )
    private int sfrecipes$clampAvailableScreenWidth(int originalWidth) {
        AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) this.screen;
        int containerRight = acc.sfrecipes$getLeftPos() + acc.sfrecipes$getImageWidth();
        return InventoryEffectsHelper.computeEffectiveRightEdge(
                SlimefunRecipeViewerClient.CONFIG,
                SlimefunRecipeViewerClient.INDEX,
                originalWidth,
                this.screen.height,
                containerRight
        );
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void sfrecipes$skipEffectBackground(
            GuiGraphicsExtractor graphics,
            Font font,
            Component name,
            Component duration,
            int x,
            int y,
            boolean ambient,
            int maxWidth,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (InventoryEffectsHelper.shouldHideEffectBackground(SlimefunRecipeViewerClient.CONFIG)) {
            int nameWidth = 32 + font.width(name) + 7;
            int durationWidth = 32 + font.width(duration) + 7;
            cir.setReturnValue(Math.min(maxWidth, Math.max(nameWidth, durationWidth)));
        }
    }
}
