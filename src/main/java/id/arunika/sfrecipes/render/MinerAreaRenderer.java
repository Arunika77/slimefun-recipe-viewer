package id.arunika.sfrecipes.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.MinerAreaEntry;
import id.arunika.sfrecipes.data.MinerAreaState;
import id.arunika.sfrecipes.data.MinerAreaState.NextSuggestion;
import id.arunika.sfrecipes.data.TrackedChestState;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders 3D bounding outlines for recorded Industrial Miner / Advanced Industrial Miner zones
 * and highlights the optimal non-overlapping center position for placing the next miner.
 */
public final class MinerAreaRenderer {
    private static final double MAX_RENDER_DIST_SQ = 192.0 * 192.0;
    private static final int FULL_BRIGHT_LIGHT = 0x00F000F0;

    private static final VoxelShape CENTER_BLOCK_SHAPE = Shapes.create(0.0, 0.0, 0.0, 1.0, 1.0, 1.0);
    private static final VoxelShape CENTER_INNER_FILL_SHAPE = Shapes.create(0.02, 0.02, 0.02, 0.98, 0.98, 0.98);
    private static final VoxelShape CENTER_AXIS_SHAPE = Shapes.create(0.42, 1.0, 0.42, 0.58, 2.75, 0.58);
    private static final Map<Long, VoxelShape> PERIMETER_SHAPES = new ConcurrentHashMap<>();

    private MinerAreaRenderer() {
    }

    private static VoxelShape perimeterShape(int radius, int heightDeci) {
        long key = (((long) radius) << 32) ^ (heightDeci & 0xFFFFFFFFL);
        return PERIMETER_SHAPES.computeIfAbsent(key, k -> {
            double h = heightDeci / 10.0;
            return Shapes.create(-radius, 0.0, -radius, radius + 1.0, h, radius + 1.0);
        });
    }

    public static void onCollectSubmits(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        if (client == null || client.player == null || client.level == null || cfg == null) {
            return;
        }
        if (!cfg.minerAreaOverlayEnabled) {
            return;
        }

        String serverId = TrackedChestState.resolveServerId(client);
        String dim = client.level.dimension().identifier().toString();
        List<MinerAreaEntry> entries = MinerAreaState.entriesForDimension(cfg, serverId, dim);
        if (entries.isEmpty()) {
            return;
        }

        CameraRenderState cameraState = context.levelState().cameraRenderState;
        Vec3 camPos = cameraState.pos;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        Player player = client.player;

        // 1. Render all recorded mined/active zones within range
        for (MinerAreaEntry e : entries) {
            double dx = (e.x + 0.5) - camPos.x();
            double dz = (e.z + 0.5) - camPos.z();
            if (dx * dx + dz * dz > MAX_RENDER_DIST_SQ) {
                continue;
            }
            int r = Math.max(1, Math.min(16, e.radius));
            int borderArgb = e.completed ? 0xE8FF5A36 : 0xEC38BDF8;
            int centerArgb = e.completed ? 0xAAFF9966 : 0xCC7DD3FC;
            int floorFillArgb = e.completed ? 0x20FF4422 : 0x2238BDF8;

            poseStack.pushPose();
            poseStack.translate(e.x - camPos.x(), e.y - camPos.y(), e.z - camPos.z());

            emitFloorSheet(poseStack, collector, -r + 0.02, r + 0.98, 0.02, camPos.y() - e.y, floorFillArgb);
            collector.submitShapeOutline(poseStack, perimeterShape(r, 13), RenderTypes.lines(), borderArgb, 2.0F, false);
            collector.submitShapeOutline(poseStack, CENTER_BLOCK_SHAPE, RenderTypes.lines(), centerArgb, 1.5F, false);

            poseStack.popPose();
        }

        // 2. Render optimal next non-overlapping center suggestion(s)
        if (!cfg.minerNextSuggestionEnabled) {
            return;
        }
        int targetRadius = cfg.minerDefaultRadius == MinerAreaState.BASIC_RADIUS
                ? MinerAreaState.BASIC_RADIUS
                : MinerAreaState.ADVANCED_RADIUS;
        Vec3 look = player.getLookAngle();
        List<NextSuggestion> suggestions = MinerAreaState.suggestNextCenters(
                entries, targetRadius, player.getX(), player.getY(), player.getZ(), look.x, look.z, 4);
        if (suggestions.isEmpty()) {
            return;
        }

        double wave = 0.72 + 0.28 * Math.sin((System.currentTimeMillis() % 1800L) / 1800.0 * Math.PI * 2.0);
        int pulseAlpha = Math.max(170, Math.min(255, (int) (255 * wave)));
        int nextLineArgb = (pulseAlpha << 24) | 0x22E55E;
        int nextBeaconArgb = (pulseAlpha << 24) | 0x6EE7B7;

        NextSuggestion best = suggestions.get(0);
        double bestDx = (best.x() + 0.5) - camPos.x();
        double bestDz = (best.z() + 0.5) - camPos.z();
        if (bestDx * bestDx + bestDz * bestDz <= MAX_RENDER_DIST_SQ) {
            int br = best.radius();
            poseStack.pushPose();
            poseStack.translate(best.x() - camPos.x(), best.y() - camPos.y(), best.z() - camPos.z());

            emitFloorSheet(poseStack, collector, -br + 0.02, br + 0.98, 0.03, camPos.y() - best.y(), 0x2622E55E);
            collector.submitShapeOutline(poseStack, perimeterShape(br, 9), RenderTypes.lines(), nextLineArgb, 2.5F, false);
            emitBoxFaces(poseStack, collector, 0.02, 0.02, 0.02, 0.98, 0.98, 0.98,
                    camPos.x() - best.x(), camPos.y() - best.y(), camPos.z() - best.z(), 0x5522E55E);
            collector.submitShapeOutline(poseStack, CENTER_BLOCK_SHAPE, RenderTypes.lines(), nextBeaconArgb, 3.0F, false);
            collector.submitShapeOutline(poseStack, CENTER_AXIS_SHAPE, RenderTypes.lines(), nextBeaconArgb, 2.0F, false);

            int distBlocks = (int) Math.round(Math.hypot((best.x() + 0.5) - player.getX(), (best.z() + 0.5) - player.getZ()));
            if (distBlocks <= 96) {
                Component tag = Component.literal("Next " + best.diameter() + "x" + best.diameter() + ": ")
                        .withStyle(ChatFormatting.GREEN)
                        .append(Component.literal(best.coordsText() + " (" + distBlocks + "m)")
                                .withStyle(ChatFormatting.YELLOW));
                collector.submitNameTag(poseStack, new Vec3(0.5, 2.25, 0.5), 0, tag, true, FULL_BRIGHT_LIGHT, cameraState);
            }

            poseStack.popPose();
        }

        // Subtle alternative neighbor center markers so nearby parallel lanes are easy to spot
        for (int i = 1; i < suggestions.size(); i++) {
            NextSuggestion alt = suggestions.get(i);
            double adx = (alt.x() + 0.5) - camPos.x();
            double adz = (alt.z() + 0.5) - camPos.z();
            if (adx * adx + adz * adz > MAX_RENDER_DIST_SQ) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(alt.x() - camPos.x(), alt.y() - camPos.y(), alt.z() - camPos.z());
            collector.submitShapeOutline(poseStack, CENTER_INNER_FILL_SHAPE, RenderTypes.lines(), 0x8838BDF8, 1.5F, false);
            poseStack.popPose();
        }
    }

    private static void emitFloorSheet(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            double minXZ,
            double maxXZ,
            double localY,
            double camLocalY,
            int argb
    ) {
        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, consumer) -> {
            float x0 = (float) minXZ;
            float z0 = (float) minXZ;
            float x1 = (float) maxXZ;
            float z1 = (float) maxXZ;
            float y = (float) localY;
            if (camLocalY >= localY) {
                emitQuad(pose, consumer, x0, y, z0, x0, y, z1, x1, y, z1, x1, y, z0, argb);
            } else {
                emitQuad(pose, consumer, x0, y, z1, x0, y, z0, x1, y, z0, x1, y, z1, argb);
            }
        });
    }

    private static void emitBoxFaces(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ,
            double camLocalX,
            double camLocalY,
            double camLocalZ,
            int argb
    ) {
        if (camLocalX > minX && camLocalX < maxX
                && camLocalY > minY && camLocalY < maxY
                && camLocalZ > minZ && camLocalZ < maxZ) {
            return;
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, consumer) -> {
            float x0 = (float) minX;
            float y0 = (float) minY;
            float z0 = (float) minZ;
            float x1 = (float) maxX;
            float y1 = (float) maxY;
            float z1 = (float) maxZ;
            if (camLocalY > maxY) {
                emitQuad(pose, consumer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, argb);
            }
            if (camLocalY < minY) {
                emitQuad(pose, consumer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, argb);
            }
            if (camLocalZ < minZ) {
                emitQuad(pose, consumer, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, argb);
            }
            if (camLocalZ > maxZ) {
                emitQuad(pose, consumer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, argb);
            }
            if (camLocalX < minX) {
                emitQuad(pose, consumer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, argb);
            }
            if (camLocalX > maxX) {
                emitQuad(pose, consumer, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, argb);
            }
        });
    }

    private static void emitQuad(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float dx, float dy, float dz,
            int argb
    ) {
        consumer.addVertex(pose, ax, ay, az).setColor(argb);
        consumer.addVertex(pose, bx, by, bz).setColor(argb);
        consumer.addVertex(pose, cx, cy, cz).setColor(argb);
        consumer.addVertex(pose, dx, dy, dz).setColor(argb);
    }
}
