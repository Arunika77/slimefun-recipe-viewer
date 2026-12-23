package id.arunika.sfrecipes.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.MachineReader;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.State;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * [isi-mesin] Label isi di mesin yang pernah dibuka: gambar dan nama, selebar satu blok supaya deretan mesin yang rapat
 * tidak saling menimpa. Label melayang di atas mesin, atau menempel di sisi yang terlihat kalau di atasnya ada blok lain.
 */
public final class MachineLabelRenderer {
    private static final int FULL_BRIGHT_LIGHT = 0x00F000F0;
    private static final int MAX_LABELS = 128;
    private static final int REFRESH = 10;
    private static final double FIND_RANGE = 96;
    /** Lebar satu blok dalam piksel huruf pada {@link #TEXT}. */
    private static final int TEXT_W = 78;
    private static final float TEXT = 0.0122F;
    private static final float ICON = 0.36F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFFF6B6B;
    private static final int YELLOW = 0xFFFFD24A;
    private static final int BACKGROUND = 0x90000000;
    private static final int FOUND = 0xFF2EE6FF;

    private static final VoxelShape BLOCK = Shapes.create(-0.01, -0.01, -0.01, 1.01, 1.01, 1.01);
    private static final VoxelShape BEAM = Shapes.create(0.46, 1.0, 0.46, 0.54, 6.0, 0.54);

    private record Line(FormattedCharSequence text, int width, int color) {
    }

    private record Label(BlockPos pos, List<ItemStackRenderState> icons, List<Line> lines, boolean above, boolean found) {
    }

    private static List<Label> labels = List.of();
    private static int refreshIn;
    /** Pencarian yang sedang disorot, null kalau tidak ada. */
    private static Predicate<Entry> search;
    private static String searchText;

    private MachineLabelRenderer() {
    }

    public static void highlight(String text, Predicate<Entry> matches) {
        search = matches;
        searchText = text;
        refreshIn = 0;
    }

    public static void clearHighlight() {
        highlight(null, null);
    }

    public static String highlighted() {
        return searchText;
    }

    /** Label yang sedang tampil dan yang disorot; dipakai uji klien. */
    public static int[] shown() {
        return new int[]{labels.size(), (int) labels.stream().filter(Label::found).count()};
    }

    public static void tick(Minecraft client) {
        if (--refreshIn > 0) {
            return;
        }
        refreshIn = REFRESH;
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        if (!cfg.machineLabels && search == null) {
            labels = List.of();
            return;
        }
        double near = cfg.machineLabelRange * cfg.machineLabelRange;
        List<Entry> all = MachineReader.visible(client, search == null ? cfg.machineLabelRange : FIND_RANGE);
        all.removeIf(e -> !(search != null && search.test(e)) && !(cfg.machineLabels && distance(client, e) <= near));
        all.sort(Comparator.comparingDouble(e -> distance(client, e)));
        List<Label> next = new ArrayList<>();
        for (Entry e : all.subList(0, Math.min(MAX_LABELS, all.size()))) {
            next.add(label(client, e));
        }
        labels = next;
    }

    private static double distance(Minecraft client, Entry e) {
        return client.player.distanceToSqr(e.x + 0.5, e.y + 0.5, e.z + 0.5);
    }

    private static Label label(Minecraft client, Entry e) {
        List<ItemStackRenderState> icons = new ArrayList<>();
        for (Cell c : e.subjects) {
            if (c != null) {
                ItemStackRenderState s = new ItemStackRenderState();
                client.getItemModelResolver().updateForTopItem(s, stack(c), ItemDisplayContext.GUI, client.level, null, 0);
                icons.add(s);
            }
        }
        List<Line> lines = new ArrayList<>();
        List<String> names = e.names();
        if (names.size() == 2) {
            add(client.font, lines, names.get(0) + " +", 1, WHITE);
            add(client.font, lines, names.get(1), 1, WHITE);
        } else if (names.size() == 1) {
            Cell only = e.subjects.stream().filter(c -> c != null).findFirst().orElseThrow();
            add(client.font, lines, names.get(0) + (e.subjects.size() == 1 && only.count > 1 ? " x" + only.count : ""), 2, WHITE);
        }
        String problem = e.problem();
        if (problem != null) {
            add(client.font, lines, problem, 2, e.state() == State.EMPTY ? RED : YELLOW);
        }
        BlockPos pos = new BlockPos(e.x, e.y, e.z);
        return new Label(pos, icons, lines, !covers(client, pos.above()),
                search != null && search.test(e));
    }

    public static ItemStack stack(Cell c) {
        SlimefunStackFactory stacks = SlimefunRecipeViewerClient.STACK_FACTORY;
        if (c.key == null) {
            return stacks.getStackForVanilla("minecraft:tropical_fish", 1);
        }
        return c.key.startsWith("minecraft:") ? stacks.getStackForVanilla(c.key, 1) : stacks.getStackForSlimefun(c.key, 1);
    }

    private static void add(Font font, List<Line> out, String text, int max, int color) {
        List<FormattedCharSequence> parts = font.split(Component.literal(text), TEXT_W);
        for (FormattedCharSequence part : parts.subList(0, Math.min(max, parts.size()))) {
            out.add(new Line(part, font.width(part), color));
        }
    }

    public static void onCollectSubmits(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (labels.isEmpty() || client.player == null || client.level == null || client.gui.hud.isHidden()) {
            return;
        }
        CameraRenderState cameraState = context.levelState().cameraRenderState;
        Vec3 cam = cameraState.pos;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        for (Label l : labels) {
            poseStack.pushPose();
            poseStack.translate(l.pos.getX() - cam.x(), l.pos.getY() - cam.y(), l.pos.getZ() - cam.z());
            if (l.found) {
                collector.submitShapeOutline(poseStack, BLOCK, RenderTypes.lines(), FOUND, 4.0F, false);
                collector.submitShapeOutline(poseStack, BEAM, RenderTypes.lines(), FOUND, 3.0F, false);
            }
            float height = (l.icons.isEmpty() ? 0 : ICON + 0.03F) + l.lines.size() * 10 * TEXT;
            if (l.above) {
                poseStack.translate(0.5, 1.08 + height / 2, 0.5);
                poseStack.last().rotate(cameraState.orientation);
            } else {
                Direction side = side(client, l.pos, cam);
                if (side == null) {
                    poseStack.popPose();
                    continue;
                }
                poseStack.translate(0.5 + side.getStepX() * 0.53, 0.5, 0.5 + side.getStepZ() * 0.53);
                poseStack.last().rotate(Axis.YP.rotationDegrees(side == Direction.SOUTH ? 0 : side == Direction.EAST ? 90
                        : side == Direction.NORTH ? 180 : 270));
            }
            draw(poseStack, collector, l, height);
            poseStack.popPose();
        }
    }

    /** Blok penuh, termasuk kaca: label di dalamnya tampak seperti label blok itu, bukan label mesinnya. */
    private static boolean covers(Minecraft client, BlockPos pos) {
        BlockState state = client.level.getBlockState(pos);
        return state.canOcclude() || state.isCollisionShapeFullBlock(client.level, pos);
    }

    /** Letak label: UP di atas mesin, atau sisi yang menghadap kamera kalau di atasnya ada blok, null kalau tertutup. */
    public static Direction place(Minecraft client, BlockPos pos, Vec3 cam) {
        return covers(client, pos.above()) ? side(client, pos, cam) : Direction.UP;
    }

    /** Sisi datar yang terbuka dan paling menghadap kamera, null kalau tidak ada. */
    private static Direction side(Minecraft client, BlockPos pos, Vec3 cam) {
        double dx = cam.x() - pos.getX() - 0.5;
        double dz = cam.z() - pos.getZ() - 0.5;
        Direction best = null;
        double bestFacing = 0.5;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            double facing = dx * d.getStepX() + dz * d.getStepZ();
            if (facing > bestFacing && !covers(client, pos.relative(d))) {
                best = d;
                bestFacing = facing;
            }
        }
        return best;
    }

    /** Titik nol di tengah label, x ke kanan, y ke atas, z ke arah pemain. */
    private static void draw(PoseStack poseStack, SubmitNodeCollector collector, Label l, float height) {
        float y = height / 2;
        for (int i = 0; i < l.icons.size(); i++) {
            poseStack.pushPose();
            poseStack.translate((i - (l.icons.size() - 1) / 2F) * (ICON + 0.08F), y - ICON / 2, 0);
            poseStack.scale(ICON, ICON, 0.02F);
            l.icons.get(i).submit(poseStack, collector, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        if (!l.icons.isEmpty()) {
            y -= ICON + 0.03F;
        }
        poseStack.pushPose();
        poseStack.translate(0, y, 0.01F);
        poseStack.scale(TEXT, -TEXT, TEXT);
        for (int i = 0; i < l.lines.size(); i++) {
            Line line = l.lines.get(i);
            collector.submitText(poseStack, -line.width / 2F, i * 10 + 1, line.text, false, Font.DisplayMode.NORMAL,
                    FULL_BRIGHT_LIGHT, line.color, BACKGROUND, 0);
        }
        poseStack.popPose();
    }
}
