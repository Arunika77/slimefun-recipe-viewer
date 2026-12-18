package id.arunika.sfrecipes.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.data.TrackedChestState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.MultiblockChestResources;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.lang.reflect.Method;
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

    @Unique
    private static volatile boolean sfrecipes$submitChecked = false;
    @Unique
    private static Method sfrecipes$submitModel8 = null; // MC 26.2: (Model, S, PoseStack, RenderType, int, int, int, CrumblingOverlay)
    @Unique
    private static Method sfrecipes$submitModel7 = null; // MC 26.3: (Model, S, PoseStack, RenderType, int, int, int)
    @Unique
    private static Method sfrecipes$submitCrumble8 = null; // MC 26.3: (Model, S, PoseStack, RenderType, int, int, int, CrumblingOverlay)

    @Unique
    private static void sfrecipes$ensureSubmitMethods() {
        if (sfrecipes$submitChecked) {
            return;
        }
        try {
            sfrecipes$submitModel8 = OrderedSubmitNodeCollector.class.getMethod(
                    "submitModel",
                    Model.class, Object.class, PoseStack.class, RenderType.class,
                    int.class, int.class, int.class, ModelFeatureRenderer.CrumblingOverlay.class);
        } catch (NoSuchMethodException ignored) {
            sfrecipes$submitModel8 = null;
        }
        if (sfrecipes$submitModel8 == null) {
            try {
                sfrecipes$submitModel7 = OrderedSubmitNodeCollector.class.getMethod(
                        "submitModel",
                        Model.class, Object.class, PoseStack.class, RenderType.class,
                        int.class, int.class, int.class);
            } catch (NoSuchMethodException ignored) {
                sfrecipes$submitModel7 = null;
            }
            try {
                sfrecipes$submitCrumble8 = OrderedSubmitNodeCollector.class.getMethod(
                        "submitCrumblingOverlay",
                        Model.class, Object.class, PoseStack.class, RenderType.class,
                        int.class, int.class, int.class, ModelFeatureRenderer.CrumblingOverlay.class);
            } catch (NoSuchMethodException ignored) {
                sfrecipes$submitCrumble8 = null;
            }
        }
        sfrecipes$submitChecked = true;
    }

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

        sfrecipes$ensureSubmitMethods();
        if (sfrecipes$submitModel8 == null && sfrecipes$submitModel7 == null) {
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
            if (sfrecipes$submitModel8 != null) {
                sfrecipes$submitModel8.invoke(
                        collector, model, open, poseStack, rt,
                        state.lightCoords, OverlayTexture.NO_OVERLAY, chestColor.worldTintArgb(), state.breakProgress);
            } else {
                sfrecipes$submitModel7.invoke(
                        collector, model, open, poseStack, rt,
                        state.lightCoords, OverlayTexture.NO_OVERLAY, chestColor.worldTintArgb());
                if (state.breakProgress != null && sfrecipes$submitCrumble8 != null) {
                    sfrecipes$submitCrumble8.invoke(
                            collector.order(1), model, open, poseStack, rt,
                            state.lightCoords, OverlayTexture.NO_OVERLAY, -1, state.breakProgress);
                }
            }
            ci.cancel();
        } catch (Throwable ignored) {
            // Fall back cleanly to vanilla rendering if an unsupported collector variant occurs
        } finally {
            poseStack.popPose();
        }
    }
}
