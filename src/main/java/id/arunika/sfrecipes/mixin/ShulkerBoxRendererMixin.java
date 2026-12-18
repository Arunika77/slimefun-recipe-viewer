package id.arunika.sfrecipes.mixin;

import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.data.TrackedChestState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.ShulkerBoxRenderer;
import net.minecraft.client.renderer.blockentity.state.ShulkerBoxRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Overrides Shulker Box render state color when tracked with a custom {@link ChestColor}.
 */
@Mixin(ShulkerBoxRenderer.class)
public abstract class ShulkerBoxRendererMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/level/block/entity/ShulkerBoxBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/ShulkerBoxRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
            at = @At("RETURN")
    )
    private void sfrecipes$applyTrackedShulkerColor(
            ShulkerBoxBlockEntity be,
            ShulkerBoxRenderState state,
            float partialTick,
            Vec3 cameraPos,
            ModelFeatureRenderer.CrumblingOverlay breakProgress,
            CallbackInfo ci
    ) {
        if (state == null || state.blockPos == null) {
            return;
        }
        ChestColor chestColor = TrackedChestState.getRenderColorForBlock(Minecraft.getInstance(), state.blockPos);
        if (chestColor != null) {
            state.color = chestColor.dyeColor();
        }
    }
}
