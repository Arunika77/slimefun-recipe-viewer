package id.arunika.sfrecipes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.ui.InventoryEffectsHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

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

    @WrapWithCondition(
            method = "extractBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"
            )
    )
    private boolean sfrecipes$shouldRenderEffectBackground(
            GuiGraphicsExtractor graphics,
            RenderPipeline pipeline,
            Identifier sprite,
            int x,
            int y,
            int width,
            int height
    ) {
        return !InventoryEffectsHelper.shouldHideEffectBackground(SlimefunRecipeViewerClient.CONFIG);
    }
}
