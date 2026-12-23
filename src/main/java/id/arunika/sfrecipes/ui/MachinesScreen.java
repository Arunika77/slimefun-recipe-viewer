package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.MachineReader;
import id.arunika.sfrecipes.automake.MachineScanner;
import id.arunika.sfrecipes.data.MachineMemory;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.MachineMemory.State;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.render.MachineLabelRenderer;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** [isi-mesin] Isi semua mesin yang pernah dibuka di dunia ini, dikelompokkan per ikan atau tanaman, dan tombol pindai. */
public final class MachinesScreen extends WikiScreen {
    private static final String HOW = "Open a Fish Refinery, Magic Aquarium, Propagation or Garden Cloche once, and its "
            + "contents stay visible on the block. Click a row to find those machines.";

    private final Scroll list = new Scroll();

    public MachinesScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory) {
        super("Machine Contents", returnScreen, index, stackFactory);
    }

    @Override
    protected String iconKey() {
        return "MF_MAGIC_AQUARIUM";
    }

    @Override
    protected String[] tabs() {
        return new String[]{"Machines"};
    }

    @Override
    protected String hint() {
        String shown = MachineLabelRenderer.highlighted();
        return shown == null ? "Contents are from the last time each machine was opened" : "Showing: " + shown;
    }

    @Override
    protected void filterChanged() {
        list.pos = 0;
    }

    @Override
    protected void drawTab() {
        Rect b = body();
        int y = b.y();
        if (roomy()) {
            y = note(HOW, b.x(), y, b.w());
        }
        int w = (b.w() - 9) / 4;
        choice(new Rect(b.x(), y, w, 16), "Labels: " + (config.machineLabels ? "ON" : "OFF"), config.machineLabels, () -> {
            config.machineLabels = !config.machineLabels;
            config.saveDefault();
        });
        button(new Rect(b.x() + w + 3, y, w, 16), "Scan new", p.textPrimary(), c -> scan(false),
                "Scan new", "Walks along the machines around you and opens each one that has no label yet.",
                "Uses the AutoMake walking range: " + config.autoMakeWalkRange + " blocks.",
                "Check that your server allows automated clicks.");
        button(new Rect(b.x() + (w + 3) * 2, y, w, 16), "Rescan all", p.textPrimary(), c -> scan(true),
                "Rescan all", "Same, but also opens the machines that already have a label.");
        boolean on = MachineLabelRenderer.highlighted() != null;
        button(new Rect(b.x() + (w + 3) * 3, y, b.w() - (w + 3) * 3, 16), "Clear", on ? p.textPrimary() : p.textMuted(),
                c -> MachineLabelRenderer.clearHighlight(), "Clear", "Stops highlighting machines.");
        y += 20;
        filter(new Rect(b.x(), y, b.w(), 15), "Search: redstone, empty, output full...");
        y += 19;

        List<Entry> all = new ArrayList<>(MachineReader.here(this.minecraft));
        String q = query();
        List<Entry> found = all.stream().filter(e -> e.matches(q)).toList();
        int at = begin(list, new Rect(b.x(), y, b.w(), b.y() + b.h() - y));
        if (found.isEmpty()) {
            at = wrap(all.isEmpty() ? "No machine opened in this world yet." : "Nothing matches.",
                    innerX(list.view), at, innerW(list.view), p.textMuted());
        } else {
            if (!q.isEmpty()) {
                at = group(at, "minecraft:spyglass", "All matches for \"" + q + "\"", found, e -> e.matches(q));
            }
            at = group(at, "minecraft:barrier", "Empty", found, e -> e.state() == State.EMPTY);
            at = group(at, "minecraft:yellow_dye", "Needs attention", found, e -> e.state() == State.WARN);
            Map<String, String> icons = new LinkedHashMap<>();
            Map<String, Integer> sizes = new LinkedHashMap<>();
            for (Entry e : found) {
                for (Cell c : e.subjects) {
                    if (c != null) {
                        icons.putIfAbsent(MachineMemory.shortName(c.name), c.key == null ? "minecraft:barrier" : c.key);
                    }
                }
                e.names().forEach(n -> sizes.merge(n, 1, Integer::sum));
            }
            List<String> names = new ArrayList<>(sizes.keySet());
            names.sort(Comparator.comparingInt((String n) -> -sizes.get(n)).thenComparing(n -> n));
            for (String name : names) {
                at = group(at, icons.get(name), name, found, e -> e.names().contains(name));
            }
        }
        end(list, at);
    }

    private int group(int y, String icon, String name, List<Entry> from, Predicate<Entry> test) {
        List<Entry> in = from.stream().filter(test).toList();
        if (in.isEmpty()) {
            return y;
        }
        if (visible(y, 26)) {
            Map<Kind, Integer> kinds = new EnumMap<>(Kind.class);
            double near = Double.MAX_VALUE;
            for (Entry e : in) {
                kinds.merge(e.kind, 1, Integer::sum);
                near = Math.min(near, this.minecraft.player.distanceToSqr(e.x + 0.5, e.y + 0.5, e.z + 0.5));
            }
            String sub = kinds.entrySet().stream().map(k -> k.getValue() + " " + k.getKey().label)
                    .collect(Collectors.joining(", ")) + ", nearest " + Math.round(Math.sqrt(near)) + " m";
            card(new Rect(innerX(list.view), y, innerW(list.view), 24), icon, name, sub, b -> {
                MachineLabelRenderer.highlight(name, test);
                this.minecraft.gui.setScreen(null);
            });
        }
        return y + 26;
    }

    private void scan(boolean again) {
        this.minecraft.gui.setScreen(null);
        MachineScanner.start(this.minecraft, config, again);
    }

    @Override
    protected void panelItemClicked(String key, boolean rightClick) {
        openRecipe(key, rightClick);
    }
}
