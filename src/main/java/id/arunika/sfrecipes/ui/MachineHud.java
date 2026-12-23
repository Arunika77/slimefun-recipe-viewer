package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.MachineScanner;
import id.arunika.sfrecipes.automake.MachineReader;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.CultivationBreeding;
import id.arunika.sfrecipes.data.CultivationBreeding.BreedingRule;
import id.arunika.sfrecipes.data.MachineMemory;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.MachineMemory.State;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.render.MachineLabelRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** [isi-mesin] Rincian mesin yang sedang dilihat, di kanan bidikan, dan kemajuan pemindai. */
public final class MachineHud {
    private static final int TITLE = 0xFF7FE7FF;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFB8C0CC;
    private static final int RED = 0xFFFF6B6B;
    private static final int YELLOW = 0xFFFFD24A;
    private static final int GREEN = 0xFF7CFC9A;

    private record Row(ItemStack icon, String text, int color) {
    }

    private static CultivationBreeding breeding;
    private static RecipeIndex breedingFrom;

    private MachineHud() {
    }

    public static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        if (cfg == null || client.player == null || client.level == null || client.gui.hud.isHidden()
                || client.getDebugOverlay().showDebugScreen() || client.gui.screen() != null) {
            return;
        }
        if (MachineScanner.isRunning()) {
            draw(g, client.font, g.guiWidth() / 2 - 80, 40, List.of(new Row(null, MachineScanner.status(), TITLE),
                    new Row(null, "Press " + SlimefunRecipeViewerClient.MACHINES_KEY.getTranslatedKeyMessage().getString()
                            + " to stop", GRAY)));
            return;
        }
        Entry e = cfg.machineLabels ? target(client) : null;
        if (e != null) {
            draw(g, client.font, g.guiWidth() / 2 + 14, g.guiHeight() / 2 + 6, rows(e));
        }
    }

    private static Entry target(Minecraft client) {
        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos at = hit.getBlockPos();
        Entry e = SlimefunRecipeViewerClient.MACHINES.get(TrackedChestState.resolveServerId(client),
                client.level.dimension().identifier().toString(), at.getX(), at.getY(), at.getZ());
        return e != null && MachineReader.blockAt(client, at).equals(e.block) ? e : null;
    }

    private static List<Row> rows(Entry e) {
        List<Row> out = new ArrayList<>();
        out.add(new Row(null, e.title, TITLE));
        for (Cell c : e.subjects) {
            if (c != null) {
                out.add(new Row(MachineLabelRenderer.stack(c), MachineMemory.shortName(c.name) + (c.count > 1 ? " x" + c.count : ""), WHITE));
            }
        }
        String child = children(e);
        if (child != null) {
            out.add(new Row(null, "Makes: " + child, GREEN));
        }
        if (e.supply != null) {
            out.add(new Row(MachineLabelRenderer.stack(e.supply), e.supply.name + (e.supply.count > 0 ? " x" + e.supply.count : ""), GRAY));
        }
        if (e.problem() != null) {
            out.add(new Row(null, e.problem(), e.state() == State.EMPTY ? RED : YELLOW));
        }
        out.add(new Row(null, (e.how == null ? "Opened " : e.how + " ") + MachineMemory.age(e.seenMs, System.currentTimeMillis()), GRAY));
        return out;
    }

    /** Anak yang mungkin dari dua tanaman di Propagation, null kalau bukan pasangan yang dikenal data mod. */
    private static String children(Entry e) {
        if (e.kind != Kind.PROPAGATION || e.subjects.contains(null)) {
            return null;
        }
        RecipeIndex index = SlimefunRecipeViewerClient.INDEX;
        if (breeding == null || breedingFrom != index) {
            breeding = CultivationBreeding.fromIndex(index);
            breedingFrom = index;
        }
        List<BreedingRule> rules = breeding.matchingRules(e.subjects.get(0).key, e.subjects.get(1).key);
        return rules.isEmpty() ? null : rules.stream().map(r -> MachineMemory.shortName(index.getDisplayName(r.childKey())))
                .distinct().collect(Collectors.joining(" or "));
    }

    private static void draw(GuiGraphicsExtractor g, Font font, int x, int y, List<Row> rows) {
        int w = 0;
        int h = 5;
        for (Row r : rows) {
            w = Math.max(w, font.width(r.text) + (r.icon == null ? 0 : 19));
            h += r.icon == null ? 11 : 17;
        }
        x = Math.min(x, g.guiWidth() - w - 12);
        y = Math.min(y, g.guiHeight() - h - 44);
        g.fill(x, y, x + w + 10, y + h, 0xA0000000);
        g.fill(x, y, x + 2, y + h, TITLE);
        int at = y + 4;
        for (Row r : rows) {
            if (r.icon == null) {
                g.text(font, r.text, x + 6, at, r.color, true);
                at += 11;
            } else {
                g.fakeItem(r.icon, x + 5, at - 1);
                g.text(font, r.text, x + 24, at + 3, r.color, true);
                at += 17;
            }
        }
    }
}
