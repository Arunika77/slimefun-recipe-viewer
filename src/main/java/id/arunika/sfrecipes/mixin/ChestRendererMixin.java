package id.arunika.sfrecipes.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.render.TintedModelSubmit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.MultiblockChestResources;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders Colored Tracked Chests using our grayscale chest UV sprites tinted with the
 * player-chosen {@link ChestColor}, preserving lid animation and lighting.
 */
@Mixin(ChestRenderer.class)
public abstract class ChestRendererMixin {
    @Unique
    private static final Identifier COLORED_SINGLE_TEX = Identifier.fromNamespaceAndPath(
            SlimefunRecipeViewerClient.MOD_ID, "textures/entity/chest/colored_single.png");
    @Unique
    private static final Identifier COLORED_LEFT_TEX = Identifier.fromNamespaceAndPath(
            SlimefunRecipeViewerClient.MOD_ID, "textures/entity/chest/colored_left.png");
    @Unique
    private static final Identifier COLORED_RIGHT_TEX = Identifier.fromNamespaceAndPath(
            SlimefunRecipeViewerClient.MOD_ID, "textures/entity/chest/colored_right.png");

    @Shadow
    @Final
    private MultiblockChestResources<ChestModel> models;

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void sfrecipes$renderColoredChest(
            ChestRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState,
            CallbackInfo ci
    ) {
        if (state == null || state.blockPos == null) {
            return;
        }
        ChestColor chestColor = TrackedChestState.getRenderColorForBlock(Minecraft.getInstance(), state.blockPos);
        if (chestColor == null) {
            return;
        }

        if (!TintedModelSubmit.available()) {
            return;
        }

        poseStack.pushPose();
        poseStack.mulPose(ChestRenderer.modelTransformation(state.facing));
        float open = 1.0F - state.open;
        open = 1.0F - open * open * open;

        ChestModel model = this.models.select(state.type);
        Identifier tex = switch (state.type) {
            case LEFT -> COLORED_LEFT_TEX;
            case RIGHT -> COLORED_RIGHT_TEX;
            default -> COLORED_SINGLE_TEX;
        };
        RenderType rt = model.renderType(tex);

        try {
            TintedModelSubmit.submit(collector, model, open, poseStack, rt,
                    state.lightCoords, OverlayTexture.NO_OVERLAY, chestColor.worldTintArgb(), state.breakProgress);
            TintedModelSubmit.submitCrumbling(collector.order(1), model, open, poseStack, rt,
                    state.lightCoords, OverlayTexture.NO_OVERLAY, state.breakProgress);
            ci.cancel();
        } catch (Throwable ignored) {
            // Fall back cleanly to vanilla rendering if an unsupported collector variant occurs
        } finally {
            poseStack.popPose();
        }
    }
}
