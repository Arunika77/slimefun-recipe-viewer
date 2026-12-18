package id.arunika.sfrecipes.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.data.TrackedChestState.ColoredChestRenderTarget;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Coordinates in-world Colored Chest rendering:
 * 1) Keeps Better Block Entities (BBE, if installed) in immediate BlockEntityRenderer mode ONLY for
 *    actively colored Chest/EnderChest/Shulker containers so vanilla/mixin tinting renders cleanly
 *    even when closed.
 * 2) Renders translucent color tint coats + sharp edge outlines on Barrel containers during
 *    {@code LevelRenderEvents.COLLECT_SUBMITS}.
 */
public final class ColoredChestRenderer {
    private static final double EPS = 0.0025;
    private static boolean bbeChecked = false;
    private static Class<?> bbeExtClass = null;
    private static Method bbeIsSupportedMethod = null;
    private static Method bbeSetSupportedMethod = null;

    private static final Set<Long> overriddenBbePositions = new HashSet<>();

    private ColoredChestRenderer() {
    }

    public static void tickWorldSync(Minecraft client) {
        if (client == null || client.level == null || SlimefunRecipeViewerClient.CONFIG == null) {
            return;
        }
        ensureBbeReflection();
        if (bbeExtClass == null) {
            return;
        }

        List<ColoredChestRenderTarget> active = TrackedChestState.getColoredEntriesForDimension(
                client, SlimefunRecipeViewerClient.CONFIG);
        Set<Long> desired = new HashSet<>();
        for (ColoredChestRenderTarget entry : active) {
            ChestTarget t = entry.target();
            BlockPos p1 = new BlockPos(t.x(), t.y(), t.z());
            desired.add(p1.asLong());
            disableBbeForPos(client, p1);
            if (t.hasPair()) {
                BlockPos p2 = new BlockPos(t.x2(), t.y2(), t.z2());
                desired.add(p2.asLong());
                disableBbeForPos(client, p2);
            }
        }

        // Restore BBE terrain optimization if a chest lost its color or was removed.
        if (!overriddenBbePositions.isEmpty()) {
            var it = overriddenBbePositions.iterator();
            while (it.hasNext()) {
                long packed = it.next();
                if (!desired.contains(packed)) {
                    it.remove();
                    restoreBbeForPos(client, BlockPos.of(packed));
                }
            }
        }
    }

    public static void markChestSectionDirty(Minecraft client, ChestTarget target) {
        if (client == null || client.level == null || target == null) {
            return;
        }
        BlockPos p1 = new BlockPos(target.x(), target.y(), target.z());
        syncBbeAndDirty(client, p1, TrackedChestState.getRenderColorForBlock(client, p1) != null);
        if (target.hasPair()) {
            BlockPos p2 = new BlockPos(target.x2(), target.y2(), target.z2());
            syncBbeAndDirty(client, p2, TrackedChestState.getRenderColorForBlock(client, p2) != null);
        }
    }

    private static void syncBbeAndDirty(Minecraft client, BlockPos pos, boolean hasColor) {
        ensureBbeReflection();
        if (bbeExtClass != null) {
            BlockEntity be = client.level.getBlockEntity(pos);
            if (be != null && bbeExtClass.isInstance(be)) {
                try {
                    if (hasColor) {
                        bbeSetSupportedMethod.invoke(be, false);
                        overriddenBbePositions.add(pos.asLong());
                    } else {
                        bbeSetSupportedMethod.invoke(be, true);
                        overriddenBbePositions.remove(pos.asLong());
                    }
                } catch (Exception ignored) {
                }
            }
        }
        markBlockAndSectionDirty(client, pos);
    }

    private static void disableBbeForPos(Minecraft client, BlockPos pos) {
        BlockEntity be = client.level.getBlockEntity(pos);
        if (be == null || !bbeExtClass.isInstance(be)) {
            return;
        }
        try {
            boolean supported = (boolean) bbeIsSupportedMethod.invoke(be);
            if (supported) {
                bbeSetSupportedMethod.invoke(be, false);
                overriddenBbePositions.add(pos.asLong());
                markBlockAndSectionDirty(client, pos);
            }
        } catch (Exception ignored) {
        }
    }

    private static void restoreBbeForPos(Minecraft client, BlockPos pos) {
        BlockEntity be = client.level.getBlockEntity(pos);
        if (be == null || !bbeExtClass.isInstance(be)) {
            return;
        }
        try {
            boolean supported = (boolean) bbeIsSupportedMethod.invoke(be);
            if (!supported) {
                bbeSetSupportedMethod.invoke(be, true);
                markBlockAndSectionDirty(client, pos);
            }
        } catch (Exception ignored) {
        }
    }

    private static void markBlockAndSectionDirty(Minecraft client, BlockPos pos) {
        if (client.level == null) {
            return;
        }
        BlockState state = client.level.getBlockState(pos);
        client.level.sendBlockUpdated(pos, state, state, 3);
        client.level.setSectionDirtyWithNeighbors(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
    }

    private static void ensureBbeReflection() {
        if (bbeChecked) {
            return;
        }
        bbeChecked = true;
        try {
            Class<?> ext = Class.forName("betterblockentities.client.render.immediate.blockentity.extentions.BlockEntityExt");
            bbeIsSupportedMethod = ext.getMethod("bbe$isSupportedBlockEntity");
            bbeSetSupportedMethod = ext.getMethod("bbe$setSupportedBlockEntity", boolean.class);
            bbeExtClass = ext;
        } catch (Throwable ignored) {
            bbeExtClass = null;
        }
    }

    /**
     * Renders colored translucent tint faces + crisp outline on tracked {@link BarrelBlock} containers
     * (since Barrels are chunk terrain models rather than BlockEntityRenderers).
     */
    public static void onCollectSubmits(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        if (client == null || client.level == null || cfg == null) {
            return;
        }
        List<ColoredChestRenderTarget> colored = TrackedChestState.getColoredEntriesForDimension(client, cfg);
        if (colored.isEmpty()) {
            return;
        }

        Vec3 camPos = context.levelState().cameraRenderState.pos;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();

        for (ColoredChestRenderTarget entry : colored) {
            ChestTarget t = entry.target();
            renderBarrelIfMatch(client, t.x(), t.y(), t.z(), entry.color(), camPos, poseStack, collector);
            if (t.hasPair()) {
                renderBarrelIfMatch(client, t.x2(), t.y2(), t.z2(), entry.color(), camPos, poseStack, collector);
            }
        }
    }

    private static void renderBarrelIfMatch(
            Minecraft client,
            int x,
            int y,
            int z,
            ChestColor color,
            Vec3 camPos,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        BlockPos pos = new BlockPos(x, y, z);
        if (pos.distToCenterSqr(camPos) > 96.0 * 96.0) {
            return;
        }
        BlockState state = client.level.getBlockState(pos);
        if (!(state.getBlock() instanceof BarrelBlock)) {
            return;
        }
        VoxelShape shape = state.getShape(client.level, pos);
        if (shape.isEmpty()) {
            return;
        }

        double camLocalX = camPos.x() - pos.getX();
        double camLocalY = camPos.y() - pos.getY();
        double camLocalZ = camPos.z() - pos.getZ();
        int fillArgb = 0x7A000000 | (color.worldTintArgb() & 0x00FFFFFF);
        int lineArgb = color.uiArgb();

        poseStack.pushPose();
        poseStack.translate(pos.getX() - camPos.x(), pos.getY() - camPos.y(), pos.getZ() - camPos.z());
        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.debugQuads(),
                (pose, consumer) -> emitVisibleFaces(pose, consumer, shape, camLocalX, camLocalY, camLocalZ, fillArgb)
        );
        collector.submitShapeOutline(poseStack, shape, RenderTypes.lines(), lineArgb, 2.0F, true);
        poseStack.popPose();
    }

    private static void emitVisibleFaces(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            VoxelShape shape,
            double camLocalX,
            double camLocalY,
            double camLocalZ,
            int argb
    ) {
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
            if (camLocalX > minX && camLocalX < maxX
                    && camLocalY > minY && camLocalY < maxY
                    && camLocalZ > minZ && camLocalZ < maxZ) {
                return;
            }
            float x0 = (float) (minX - EPS);
            float y0 = (float) (minY - EPS);
            float z0 = (float) (minZ - EPS);
            float x1 = (float) (maxX + EPS);
            float y1 = (float) (maxY + EPS);
            float z1 = (float) (maxZ + EPS);

            if (camLocalY > maxY) {
                emitQuad(pose, consumer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, argb);
            }
            if (camLocalY < minY) {
                emitQuad(pose, consumer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, argb);
            }
            if (camLocalZ < minZ) {
                emitQuad(pose, consumer, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, argb);
            }
            if (camLocalZ > maxZ) {
                emitQuad(pose, consumer, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, argb);
            }
            if (camLocalX < minX) {
                emitQuad(pose, consumer, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, argb);
            }
            if (camLocalX > maxX) {
                emitQuad(pose, consumer, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, argb);
            }
        });
    }

    private static void emitQuad(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int argb
    ) {
        consumer.addVertex(pose, x0, y0, z0).setColor(argb);
        consumer.addVertex(pose, x1, y1, z1).setColor(argb);
        consumer.addVertex(pose, x2, y2, z2).setColor(argb);
        consumer.addVertex(pose, x3, y3, z3).setColor(argb);
    }
}
