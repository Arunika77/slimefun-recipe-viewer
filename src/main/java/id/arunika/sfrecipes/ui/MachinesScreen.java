package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.MachineReader;
import id.arunika.sfrecipes.automake.MachineScanner;
import id.arunika.sfrecipes.data.FishProgress;
import id.arunika.sfrecipes.data.FishProgress.Fish;
import id.arunika.sfrecipes.data.FishProgress.Source;
import id.arunika.sfrecipes.data.FishProgress.Use;
import id.arunika.sfrecipes.data.MachineMemory;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.MachineMemory.State;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.TrackedChestState;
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

import static id.arunika.sfrecipes.data.WikiText.t;

/**
 * [isi-mesin] Isi semua mesin yang pernah dibuka di dunia ini, dikelompokkan per ikan atau tanaman, dan tombol pindai.
 * [progres-ikan] Dua tab lain: ikan mana yang sudah dan belum masuk Magic Aquarium atau Fish Refinery.
 */
public final class MachinesScreen extends WikiScreen {
    private static final String HOW = "Open a Fish Refinery, Magic Aquarium, Propagation or Garden Cloche once, and its "
            + "contents stay visible on the block. Click a row to find those machines.";

    private static final Kind[] FISH_TABS = {null, Kind.AQUARIUM, Kind.REFINERY};
    // pilihan terakhir diingat selama game berjalan, karena layar ini ditutup tiap kali mesinnya dicari
    private static int lastTab;
    private static Source source = Source.ALL;
    private static boolean missing;

    private final Scroll list = new Scroll();
    private final FishProgress progress;

    public MachinesScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory) {
        super("Machine Contents", returnScreen, index, stackFactory);
        this.progress = new FishProgress(index.database().items().values());
        this.tab = lastTab;
    }

    @Override
    protected String iconKey() {
        return "MF_MAGIC_AQUARIUM";
    }

    @Override
    protected String[] tabs() {
        return new String[]{"Machines", "Aquarium progress", "Refinery progress"};
    }

    @Override
    protected void openTab(int at) {
        super.openTab(at);
        lastTab = at;
        list.pos = 0;
    }

    @Override
    protected String hint() {
        if (tab > 0) {
            return "Only machines with a label are counted";
        }
        String shown = MachineLabelRenderer.highlighted();
        return shown == null ? "Contents are from the last time each machine was opened" : "Showing: " + shown;
    }

    @Override
    protected void filterChanged() {
        list.pos = 0;
    }

    @Override
    protected void drawTab() {
        if (tab > 0) {
            drawProgress(FISH_TABS[tab]);
            return;
        }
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

    // ---- [progres-ikan] ----

    private void drawProgress(Kind kind) {
        Rect b = body();
        int y = b.y();
        progress.count(SlimefunRecipeViewerClient.MACHINES.on(TrackedChestState.resolveServerId(this.minecraft)));
        String[] sources = new String[3];
        for (Source s : Source.values()) {
            String name = s == Source.ALL ? "All {0}/{1}" : s == Source.VANILLA ? "Vanilla {0}/{1}" : "Slimefun {0}/{1}";
            sources[s.ordinal()] = t(name, progress.done(kind, s), progress.total(s));
        }
        choices(new Rect(b.x(), y, b.w(), 16), sources, source.ordinal(), i -> {
            source = Source.values()[i];
            list.pos = 0;
        });
        y += 19;
        int done = progress.done(kind, source);
        int total = progress.total(source);
        g.fill(b.x(), y, b.x() + b.w(), y + 4, p.tabInactiveBg());
        g.fill(b.x(), y, b.x() + b.w() * done / Math.max(1, total), y + 4, p.selectedBorder());
        y += 7;
        String in = kind == Kind.AQUARIUM ? "In an Aquarium: {0}" : "In a Refinery: {0}";
        choices(new Rect(b.x(), y, b.w(), 16), new String[]{t(in, done), t("Not yet: {0}", total - done)}, missing ? 1 : 0, i -> {
            missing = i == 1;
            list.pos = 0;
        });
        y += 19;
        filter(new Rect(b.x(), y, b.w(), 15), "Search a fish or rarity: lead, epic...");
        y += 18;

        List<Fish> found = progress.list(kind, source, !missing, query());
        int at = begin(list, new Rect(b.x(), y, b.w(), b.y() + b.h() - y));
        if (found.isEmpty()) {
            boolean searching = !query().isEmpty();
            at = wrap(searching ? "No fish matches." : missing ? "Every fish is in. Nothing left to do here."
                    : "None yet. Open the machines once, or use Scan new in the Machines tab.",
                    innerX(list.view), at, innerW(list.view), p.textMuted());
        }
        for (Fish f : found) {
            if (visible(at, 26)) {
                fishRow(new Rect(innerX(list.view), at, innerW(list.view), 24), kind, f);
            }
            at += 26;
        }
        end(list, at);
    }

    private void fishRow(Rect r, Kind kind, Fish f) {
        Use here = progress.use(kind, f.key());
        Kind otherKind = kind == Kind.AQUARIUM ? Kind.REFINERY : Kind.AQUARIUM;
        Use other = progress.use(otherKind, f.key());
        Predicate<Entry> test = e -> progress.holds(e, kind, f.key());
        boolean find = here.machines > 0 && MachineReader.here(this.minecraft).stream().anyMatch(test);
        boolean hov = row(r, f.name(), false, button -> {
            if (button == 1 || here.machines == 0) {
                openRecipe(f.key(), false);
            } else if (find) {
                MachineLabelRenderer.highlight(f.name(), test);
                this.minecraft.gui.setScreen(null);
            }
        });
        icon(f.key(), r.x() + 3, r.y() + 4);

        String count = here.machines == 0 ? "" : here.units == here.machines ? here.machines + "x"
                : here.machines + "x (= " + here.units + ")";
        int cw = this.font.width(count);
        say(count, r.x() + r.w() - cw - 5, r.y() + 3, p.infoText());
        sayFit(f.name(), r.x() + 23, r.y() + 3, r.w() - 34 - cw, p.accentText());

        String otherText = otherKind == Kind.AQUARIUM
                ? other.machines > 0 ? t("already in {0} Aquarium", other.machines) : t("not in an Aquarium yet")
                : other.machines > 0 ? t("already in {0} Refinery", other.machines) : t("not in a Refinery yet");
        String first = here.machines == 0 ? f.rarity() + " " + f.chance()
                : here.attention > 0 ? t("{0} need attention", here.attention) : t("all fine");
        sayFit(first + ", " + otherText, r.x() + 23, r.y() + 13, r.w() - 26,
                here.machines == 0 && other.machines > 0 ? p.infoText() : p.textPrimary());
        if (hov) {
            if (here.machines == 0) {
                tip(f.name(), "Click: show recipe");
            } else {
                tip(f.name(), find ? "Click: show these machines in the world" : "These machines are in another world.",
                        "Right-click: show recipe");
            }
        }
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
