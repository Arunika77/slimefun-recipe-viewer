package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.AutoMakeController;
import id.arunika.sfrecipes.automake.AutoMakeStations;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.StationEntry;
import id.arunika.sfrecipes.config.ViewerConfig.TrackedChestEntry;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * [automake-panel] Tab AutoMake di dalam planner: status, mesin dan peti yang dipakai, pengaturan jeda, dan tombol mulai.
 * Isinya dihitung di {@link #refresh()}, bukan tiap bingkai, karena jangkauan tiap blok diperiksa dengan raycast.
 */
final class AutoMakePanel {
    private static final int ROW = 20;
    private static final List<Integer> WALK = List.of(0, 16, 32, 48, 64);
    private static final List<Integer> ACTION = List.of(5, 10, 20, 30, 40, 60, 80);
    private static final List<Integer> ITEM = List.of(1, 2, 4, 8, 10, 20);

    private final Minecraft client;
    private final Font font;
    private final ViewerConfig config = SlimefunRecipeViewerClient.CONFIG;
    private final List<Row> rows = new ArrayList<>();
    private AutoMakeController.Preview preview;
    private int scroll = 0;
    private Rect box = new Rect(0, 0, 0, 0);

    private record Row(String label, boolean reach, boolean walk, StationEntry station, TrackedChestEntry chest) {
    }

    AutoMakePanel(Minecraft client, Font font) {
        this.client = client;
        this.font = font;
    }

    void layout(Rect plannerBox) {
        box = plannerBox;
    }

    void refresh() {
        rows.clear();
        RecipeIndex index = SlimefunRecipeViewerClient.INDEX;
        String server = TrackedChestState.resolveServerId(client);
        boolean inWorld = client.player != null && client.level != null;
        for (StationEntry e : AutoMakeStations.forServer(config, server)) {
            rows.add(new Row(AutoMakeStations.label(e, index) + " (" + e.x + ", " + e.y + ", " + e.z + ")",
                    inWorld && AutoMakeController.inReach(client, e),
                    inWorld && AutoMakeController.canWalkTo(client, config, e), e, null));
        }
        for (TrackedChestEntry e : TrackedChestState.entriesForServer(config, server)) {
            var color = TrackedChestState.getEntryColor(e); // warna lebih mudah dikenali daripada koordinat
            rows.add(new Row((color != null ? color.displayName() + " " : "") + (e.label != null ? e.label : "Chest")
                    + " (" + e.x + ", " + e.y + ", " + e.z + ")",
                    inWorld && e.enabled && AutoMakeController.inReach(client, e),
                    inWorld && e.enabled && AutoMakeController.canWalkTo(client, config, e), null, e));
        }
        preview = AutoMakeController.preview(client, config, index, SlimefunRecipeViewerClient.STACK_FACTORY);
        clampScroll();
    }

    // ------------------------------------------------------------------ letak

    Rect listRect() {
        return new Rect(box.x() + 6, box.y() + 78, box.w() - 12, box.h() - 78 - 58);
    }

    Rect settingRect(int i) {
        int w = (box.w() - 12 - 8) / 3;
        return new Rect(box.x() + 6 + i * (w + 4), box.y() + box.h() - 54, w, 16);
    }

    Rect startRect() {
        return new Rect(box.x() + 6, box.y() + box.h() - 35, box.w() - 12, 18);
    }

    private Rect rowRect(int i) {
        Rect list = listRect();
        return new Rect(list.x() + 2, list.y() + 2 + i * ROW - scroll, list.w() - 4, ROW - 1);
    }

    private static Rect rowBtn(Rect row) {
        return new Rect(row.x() + row.w() - 66, row.y() + 2, 64, 15);
    }

    private void clampScroll() {
        scroll = Math.max(0, Math.min(scroll, rows.size() * ROW + 4 - listRect().h()));
    }

    // ------------------------------------------------------------------ gambar

    void render(GuiGraphicsExtractor g, Palette p, int mouseX, int mouseY) {
        int x = box.x() + 8;
        int w = box.w() - 16;
        List<Component> tip = null;

        boolean planned = PlannerState.hasActivePlan(config);
        line(g, targetText(), x, box.y() + 31, w, planned ? p.accentText() : p.warnColor(), p);
        line(g, "Status: " + AutoMakeController.statusText(), x, box.y() + 42, w, p.textMuted(), p);
        if (preview != null) {
            // [automake-puncak] dihitung dari catatan terakhir, jadi bisa dilihat sebelum Start
            boolean enough = preview.missing().isEmpty();
            line(g, enough ? "Materials: all available" : "Missing: " + String.join(", ", preview.missing()),
                    x, box.y() + 53, w, enough ? p.okColor() : p.dangerText(), p);
            var room = preview.storage();
            line(g, room.text(), x, box.y() + 64, w, room.needed() <= room.free() ? p.okColor() : p.warnColor(), p);
            if (!enough && new Rect(x, box.y() + 52, w, 11).contains(mouseX, mouseY)) {
                tip = new ArrayList<>();
                for (String m : preview.missing().subList(0, Math.min(16, preview.missing().size()))) {
                    tip.add(Component.literal(m));
                }
                if (preview.missing().size() > 16) {
                    tip.add(Component.literal("+" + (preview.missing().size() - 16) + " more"));
                }
            }
        }
        if (new Rect(x, box.y() + 41, w, 11).contains(mouseX, mouseY)) {
            tip = List.of(Component.literal(AutoMakeController.statusText()));
        }

        Rect list = listRect();
        MinecraftGuiDraw.drawInsetPanel(g, p, list, p.headerBg(), p.slotBorder());
        if (rows.isEmpty()) {
            g.textWithWordWrap(font, Component.translatable("sfrecipes.automake.empty"),
                    list.x() + 8, list.y() + 10, list.w() - 16, p.textMuted(), p.textShadow());
        }
        g.enableScissor(list.x() + 1, list.y() + 1, list.x() + list.w() - 1, list.y() + list.h() - 1);
        for (int i = 0; i < rows.size(); i++) {
            Rect r = rowRect(i);
            if (r.y() + ROW < list.y() || r.y() > list.y() + list.h()) {
                continue;
            }
            Row row = rows.get(i);
            boolean inList = list.contains(mouseX, mouseY);
            g.text(font, row.reach() ? "In reach" : row.walk() ? "Walk" : "Far", r.x() + 4, r.y() + 5,
                    row.reach() ? p.okColor() : row.walk() ? p.warnColor() : p.dangerText(), p.textShadow());
            Rect btn = rowBtn(r);
            String label = font.plainSubstrByWidth(row.label(), btn.x() - r.x() - 56);
            g.text(font, label, r.x() + 52, r.y() + 5, p.textPrimary(), p.textShadow());
            boolean buffer = row.chest() != null && row.chest().buffer;
            MinecraftGuiDraw.drawButton(g, font, p, btn, row.station() != null
                            ? Component.translatable("sfrecipes.automake.remove").getString()
                            : Component.translatable("sfrecipes.automake.buffer").getString() + (buffer ? ": ON" : ": OFF"),
                    buffer ? p.okColor() : p.textPrimary(), inList ? mouseX : -1, inList ? mouseY : -1, false);
            if (inList && r.contains(mouseX, mouseY)) {
                if (row.chest() != null && btn.contains(mouseX, mouseY)) {
                    tip = List.of(Component.translatable("sfrecipes.automake.buffer.tooltip"));
                } else if (!label.equals(row.label())) {
                    tip = List.of(Component.literal(row.label()));
                }
            }
        }
        g.disableScissor();

        String[] keys = {"walk", "action_delay", "move_delay"};
        String[] values = {config.autoMakeWalkRange == 0 ? "OFF" : config.autoMakeWalkRange + " blocks",
                delayText(config.autoMakeActionDelay), delayText(config.autoMakeMoveDelay)};
        for (int i = 0; i < 3; i++) {
            Rect r = settingRect(i);
            MinecraftGuiDraw.drawButton(g, font, p, r, Component.translatable("sfrecipes.automake." + keys[i]).getString()
                    + ": " + values[i], p.textPrimary(), mouseX, mouseY, false);
            if (r.contains(mouseX, mouseY)) {
                tip = List.of(Component.translatable("sfrecipes.automake." + keys[i] + ".tooltip"));
            }
        }

        boolean running = AutoMakeController.isRunning();
        boolean active = running || planned;
        MinecraftGuiDraw.drawButton(g, font, p, startRect(), Component.translatable(running ? "sfrecipes.automake.stop"
                        : AutoMakeController.canContinue(config) ? "sfrecipes.automake.continue" : "sfrecipes.automake.start").getString(),
                active ? (running ? p.dangerText() : p.okColor()) : p.textMuted(), active ? mouseX : -1, active ? mouseY : -1, false);
        line(g, Component.translatable("sfrecipes.automake.hint",
                        SlimefunRecipeViewerClient.OPEN_PLANNER_MENU_KEY.getTranslatedKeyMessage()).getString(),
                x - 1, box.y() + box.h() - 13, w, p.hintColor(), p);

        if (tip != null) {
            g.setTooltipForNextFrame(font, tip.stream().flatMap(c -> font.split(c, 220).stream()).toList(), mouseX, mouseY);
        }
    }

    private void line(GuiGraphicsExtractor g, String text, int x, int y, int max, int color, Palette p) {
        String t = font.width(text) <= max ? text : font.plainSubstrByWidth(text, max - font.width("...")) + "...";
        g.text(font, t, x, y, color, p.textShadow());
    }

    private static String delayText(int t) {
        return t % 20 == 0 ? (t / 20) + " s" : t + " ticks";
    }

    private String targetText() {
        Map<String, Integer> targets = PlannerState.getTargets(config);
        if (targets.isEmpty()) {
            return "Target: none, choose an item in the list on the right";
        }
        List<String> parts = new ArrayList<>();
        targets.forEach((k, v) -> parts.add(v + "x " + SlimefunRecipeViewerClient.INDEX.getDisplayName(k)));
        return "Target: " + String.join(", ", parts);
    }

    // ------------------------------------------------------------------ klik dan gulir

    /** Klik kiri memilih nilai berikutnya, klik kanan nilai sebelumnya. */
    boolean click(double mx, double my, int btn) {
        int dir = btn == 0 ? 1 : -1;
        if (startRect().contains(mx, my)) {
            if (AutoMakeController.isRunning()) {
                AutoMakeController.stop(client, "Stopped by you");
                refresh();
            } else if (PlannerState.hasActivePlan(config)) {
                AutoMakeController.start(client, config); // menutup layar ini
            }
            return true;
        }
        if (settingRect(0).contains(mx, my)) {
            config.autoMakeWalkRange = step(WALK, config.autoMakeWalkRange, dir);
        } else if (settingRect(1).contains(mx, my)) {
            config.autoMakeActionDelay = step(ACTION, config.autoMakeActionDelay, dir);
        } else if (settingRect(2).contains(mx, my)) {
            config.autoMakeMoveDelay = step(ITEM, config.autoMakeMoveDelay, dir);
        } else if (!listRect().contains(mx, my) || !clickRow(mx, my)) {
            return false;
        }
        config.saveDefault();
        refresh();
        return true;
    }

    private boolean clickRow(double mx, double my) {
        for (int i = 0; i < rows.size(); i++) {
            if (rowBtn(rowRect(i)).contains(mx, my)) {
                Row row = rows.get(i);
                if (row.station() != null) {
                    AutoMakeStations.remove(config, row.station());
                } else {
                    row.chest().buffer = !row.chest().buffer;
                }
                return true;
            }
        }
        return false;
    }

    /** Nilai di config bisa di luar daftar (diubah lewat berkas): lanjut ke nilai daftar terdekat di arah itu. */
    static int step(List<Integer> values, int current, int dir) {
        if (dir > 0) {
            return values.stream().filter(v -> v > current).findFirst().orElse(values.get(0));
        }
        return values.stream().filter(v -> v < current).reduce((a, b) -> b).orElse(values.get(values.size() - 1));
    }

    boolean scroll(double mx, double my, double dy) {
        if (dy == 0 || !listRect().contains(mx, my)) {
            return false;
        }
        scroll += dy > 0 ? -ROW : ROW;
        clampScroll();
        return true;
    }
}
