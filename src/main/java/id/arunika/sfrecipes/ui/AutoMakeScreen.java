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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * [automake-layar] Daftar mesin, barrel, dan peti yang dipakai AutoMake, pengaturan jeda, dan tombol mulai.
 */
public final class AutoMakeScreen extends Screen {
    private static final int WIDTH = 400;
    private static final int ROW = 22;
    private static final int LIST_TOP = 72;

    private final Screen parent;
    private final ViewerConfig config = SlimefunRecipeViewerClient.CONFIG;
    private final List<Row> rows = new ArrayList<>();
    private int scroll = 0;
    private AutoMakeController.Preview preview;

    private record Row(String label, boolean reach, boolean walk, StationEntry station, TrackedChestEntry chest) {
    }

    public AutoMakeScreen(Screen parent) {
        super(Component.translatable("sfrecipes.automake.title"));
        this.parent = parent;
    }

    private int visibleRows() {
        return Math.max(2, (this.height - LIST_TOP - 100) / ROW);
    }

    private void collectRows() {
        rows.clear();
        RecipeIndex index = SlimefunRecipeViewerClient.INDEX;
        String server = TrackedChestState.resolveServerId(this.minecraft);
        for (StationEntry e : AutoMakeStations.forServer(config, server)) {
            rows.add(new Row(AutoMakeStations.label(e, index) + " (" + e.x + ", " + e.y + ", " + e.z + ")",
                    AutoMakeController.inReach(this.minecraft, e),
                    AutoMakeController.canWalkTo(this.minecraft, config, e), e, null));
        }
        for (TrackedChestEntry e : TrackedChestState.entriesForServer(config, server)) {
            var color = TrackedChestState.getEntryColor(e); // warna lebih mudah dikenali daripada koordinat
            rows.add(new Row((color != null ? color.displayName() + " " : "") + (e.label != null ? e.label : "Chest") + " (" + e.x + ", " + e.y + ", " + e.z + ")",
                    e.enabled && AutoMakeController.inReach(this.minecraft, e),
                    e.enabled && AutoMakeController.canWalkTo(this.minecraft, config, e), null, e));
        }
    }

    @Override
    protected void init() {
        collectRows();
        preview = AutoMakeController.preview(this.minecraft, config,
                SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY);
        int w = Math.min(WIDTH, this.width - 16);
        int left = (this.width - w) / 2;
        int visible = visibleRows();
        scroll = Math.max(0, Math.min(scroll, rows.size() - visible));

        for (int i = 0; i < visible && i + scroll < rows.size(); i++) {
            Row row = rows.get(i + scroll);
            int y = LIST_TOP + i * ROW;
            if (row.station() != null) {
                this.addRenderableWidget(Button.builder(Component.translatable("sfrecipes.automake.remove"), b -> {
                    AutoMakeStations.remove(config, row.station());
                    this.rebuildWidgets();
                }).bounds(left + w - 70, y, 70, 20).build());
            } else {
                this.addRenderableWidget(CycleButton.onOffBuilder(row.chest().buffer)
                        .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.automake.buffer.tooltip")))
                        .create(left + w - 90, y, 90, 20, Component.translatable("sfrecipes.automake.buffer"), (b, v) -> {
                            row.chest().buffer = v;
                            config.saveDefault();
                            this.rebuildWidgets();
                        }));
            }
        }

        int half = (w - 4) / 2;
        int y = this.height - 70;
        this.addRenderableWidget(CycleButton.<Integer>builder(AutoMakeScreen::walkText, config.autoMakeWalkRange)
                .withValues(withCurrent(List.of(0, 16, 32, 48, 64), config.autoMakeWalkRange))
                .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.automake.walk.tooltip")))
                .create(left, y - 24, w, 20, Component.translatable("sfrecipes.automake.walk"), (b, v) -> {
                    config.autoMakeWalkRange = v;
                    config.saveDefault();
                    this.rebuildWidgets();
                }));
        this.addRenderableWidget(CycleButton.<Integer>builder(AutoMakeScreen::delayText, config.autoMakeActionDelay)
                .withValues(withCurrent(List.of(5, 10, 20, 30, 40, 60, 80), config.autoMakeActionDelay))
                .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.automake.action_delay.tooltip")))
                .create(left, y, half, 20, Component.translatable("sfrecipes.automake.action_delay"), (b, v) -> {
                    config.autoMakeActionDelay = v;
                    config.saveDefault();
                }));
        this.addRenderableWidget(CycleButton.<Integer>builder(AutoMakeScreen::delayText, config.autoMakeMoveDelay)
                .withValues(withCurrent(List.of(1, 2, 4, 8, 10, 20), config.autoMakeMoveDelay))
                .withTooltip(v -> Tooltip.create(Component.translatable("sfrecipes.automake.move_delay.tooltip")))
                .create(left + half + 4, y, half, 20, Component.translatable("sfrecipes.automake.move_delay"), (b, v) -> {
                    config.autoMakeMoveDelay = v;
                    config.saveDefault();
                }));

        boolean running = AutoMakeController.isRunning();
        Button go = Button.builder(Component.translatable(running
                ? "sfrecipes.automake.stop" : AutoMakeController.canContinue(config)
                ? "sfrecipes.automake.continue" : "sfrecipes.automake.start"), b -> {
            if (AutoMakeController.isRunning()) {
                AutoMakeController.stop(this.minecraft, "Stopped by you");
                this.rebuildWidgets();
            } else {
                AutoMakeController.start(this.minecraft, config);
            }
        }).bounds(left, y + 24, half, 20).build();
        go.active = running || PlannerState.hasActivePlan(config);
        this.addRenderableWidget(go);
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                .bounds(left + half + 4, y + 24, half, 20).build());
    }

    private static List<Integer> withCurrent(List<Integer> values, int current) {
        if (values.contains(current)) {
            return values;
        }
        List<Integer> out = new ArrayList<>(values);
        out.add(current);
        out.sort(Integer::compare);
        return out;
    }

    private static Component walkText(int blocks) {
        return Component.literal(blocks == 0 ? "OFF" : "up to " + blocks + " blocks");
    }

    private static Component delayText(int t) {
        return Component.literal(t % 20 == 0 ? (t / 20) + " s" : t + " ticks");
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int max = Math.max(0, rows.size() - visibleRows());
        int next = Math.max(0, Math.min(max, scroll - (int) Math.signum(dy)));
        if (next != scroll) {
            scroll = next;
            this.rebuildWidgets();
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tickDelta) {
        super.extractRenderState(g, mouseX, mouseY, tickDelta);
        int w = Math.min(WIDTH, this.width - 16);
        int left = (this.width - w) / 2;
        g.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
        g.centeredText(this.font, this.font.plainSubstrByWidth(targetText(), w), this.width / 2, 20, 0xFFFFFF55);
        g.centeredText(this.font, fit("Status: " + AutoMakeController.statusText()),
                this.width / 2, 32, 0xFFA0A0A0);
        if (preview != null) {
            // [automake-puncak] dihitung dari catatan terakhir, jadi bisa dilihat sebelum Start
            boolean enough = preview.missing().isEmpty();
            String materials = enough ? "Materials: all available"
                    : "Missing: " + String.join(", ", preview.missing());
            g.centeredText(this.font, fit(materials), this.width / 2, 44, enough ? 0xFF55FF55 : 0xFFFF5555);
            var room = preview.storage();
            g.centeredText(this.font, fit(room.text()), this.width / 2, 56,
                    room.needed() <= room.free() ? 0xFF55FF55 : 0xFFFFAA00);
        }
        if (rows.isEmpty()) {
            g.centeredText(this.font, Component.translatable("sfrecipes.automake.empty"),
                    this.width / 2, LIST_TOP + 20, 0xFFA0A0A0);
        }
        for (int i = 0; i < visibleRows() && i + scroll < rows.size(); i++) {
            Row row = rows.get(i + scroll);
            int y = LIST_TOP + i * ROW + 6;
            g.text(this.font, row.reach() ? "In reach" : row.walk() ? "Walk" : "Far", left, y,
                    row.reach() ? 0xFF55FF55 : row.walk() ? 0xFFFFFF55 : 0xFFFF5555, true);
            g.text(this.font, this.font.plainSubstrByWidth(row.label(), w - 52 - 94), left + 50, y, 0xFFFFFFFF, true);
        }
        g.centeredText(this.font, Component.translatable("sfrecipes.automake.hint"),
                this.width / 2, this.height - 16, 0xFFA0A0A0);
    }

    private String fit(String text) {
        int max = this.width - 16;
        return this.font.width(text) <= max ? text
                : this.font.plainSubstrByWidth(text, max - this.font.width("...")) + "...";
    }

    private String targetText() {
        Map<String, Integer> targets = PlannerState.getTargets(config);
        if (targets.isEmpty()) {
            return "Target: none, choose one in the Crafting Planner";
        }
        List<String> parts = new ArrayList<>();
        targets.forEach((k, v) -> parts.add(v + "x " + SlimefunRecipeViewerClient.INDEX.getDisplayName(k)));
        return "Target: " + String.join(", ", parts);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
