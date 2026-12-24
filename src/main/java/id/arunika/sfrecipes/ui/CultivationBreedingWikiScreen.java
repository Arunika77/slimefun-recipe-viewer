package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.data.CultivationBreeding;
import id.arunika.sfrecipes.data.CultivationBreeding.BreedingChain;
import id.arunika.sfrecipes.data.CultivationBreeding.BreedingRule;
import id.arunika.sfrecipes.data.CultivationBreeding.ChainStep;
import id.arunika.sfrecipes.data.CultivationBreeding.CrossResult;
import id.arunika.sfrecipes.data.CultivationBreeding.FloraStats;
import id.arunika.sfrecipes.data.CultivationBreeding.OffspringOutcome;
import id.arunika.sfrecipes.data.CultivationBreeding.PlantEntry;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static id.arunika.sfrecipes.data.WikiText.pick;
import static id.arunika.sfrecipes.data.WikiText.t;
import static id.arunika.sfrecipes.data.WikiText.tr;

/** [wiki-cultivation] Wiki Cultivation: panduan, daftar tanaman beserta jalur dari tanaman awal, dan penghitung peluang. */
public final class CultivationBreedingWikiScreen extends WikiScreen {
    private static final int GUIDE = 0;
    private static final int PLANTS = 1;
    private static final int BREEDING = 2;
    private static final int ROW = 20;
    private static final int TALL_ROW = 26;
    private static final String[] STATS = {"Level", "Speed", "Strength"};
    private static final String[] STAT_HELP = {
            "Grows faster. Drops double from level 5 and triple at level 10.",
            "Grows faster when planted in the world.",
            "Copies gain stats more often, and the Propagation machine works faster."
    };

    private final CultivationBreeding breeding;
    private int tierFilter = -1; // -1 = semua
    private String selected = "CLT_PLANT_DIAMOND";
    private String p1 = "CLT_PLANT_COAL";
    private String p2 = "CLT_PLANT_EARTH";
    private FloraStats s1 = new FloraStats(1, 1, 1);
    private FloraStats s2 = new FloraStats(1, 1, 1);
    private CrossResult cross;
    private boolean reveal;

    private final Scroll guide = new Scroll();
    private final Scroll list = new Scroll();
    private final Scroll detail = new Scroll();
    private final Scroll result = new Scroll();

    public CultivationBreedingWikiScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory, String initialItemKey) {
        super("Cultivation Wiki", returnScreen, index, stackFactory);
        this.breeding = CultivationBreeding.fromIndex(index);
        PlantEntry initial = breeding.byKey(initialItemKey);
        if (initial != null) {
            tab = PLANTS;
            select(initial.itemKey());
            List<BreedingRule> from = breeding.rulesForChild(initial.itemKey());
            p1 = from.isEmpty() ? initial.itemKey() : from.get(0).parent1Key();
            p2 = from.isEmpty() ? initial.itemKey() : from.get(0).parent2Key();
        } else if (breeding.byKey(selected) == null && !breeding.allPlants().isEmpty()) {
            selected = breeding.allPlants().get(0).itemKey();
        }
        cross();
    }

    @Override
    protected String iconKey() {
        return "CLT_PLANT_DARKNESS";
    }

    @Override
    protected String[] tabs() {
        return new String[]{"Guide", "Plants", "Breeding"};
    }

    @Override
    protected String hint() {
        return switch (tab) {
            case GUIDE -> "Scroll to read. Click any item to see its recipe.";
            case PLANTS -> "Pick a plant on the left to see how to get it.";
            default -> "Use - and + to set the stats. The side list picks a parent.";
        };
    }

    @Override
    protected void drawTab() {
        switch (tab) {
            case GUIDE -> drawGuide();
            case PLANTS -> drawPlants();
            default -> drawBreeding();
        }
    }

    @Override
    protected void filterChanged() {
        list.pos = 0;
    }

    @Override
    protected void panelItemClicked(String key, boolean rightClick) {
        PlantEntry pe = breeding.byKey(key);
        if (pe == null) {
            openRecipe(key, rightClick);
        } else if (tab == BREEDING) {
            setParent(rightClick ? 2 : 1, pe.itemKey());
        } else {
            openPlant(pe.itemKey());
        }
    }

    private void cross() {
        cross = breeding.simulateCross(p1, p2, s1, s2);
        result.pos = 0;
    }

    private void setParent(int no, String key) {
        if (no == 1) {
            p1 = key;
        } else {
            p2 = key;
        }
        cross();
    }

    private void setStats(int no, FloraStats stats) {
        if (no == 1) {
            s1 = stats;
        } else {
            s2 = stats;
        }
        cross();
    }

    private void select(String key) {
        selected = key;
        detail.pos = 0;
        reveal = true;
    }

    private void openPlant(String key) {
        openTab(PLANTS);
        tierFilter = -1;
        filterBox.setValue("");
        select(key);
    }

    private void openPair(BreedingRule rule) {
        p1 = rule.parent1Key();
        p2 = rule.parent2Key();
        cross();
        openTab(BREEDING);
    }

    private String name(String key) {
        PlantEntry pe = breeding.byKey(key);
        return pe != null ? pe.shortName() : key;
    }

    // ---- panduan ----

    private void drawGuide() {
        Rect view = body();
        int y = begin(guide, view);
        int x = innerX(view);
        int w = innerW(view);
        List<PlantEntry> starters = breeding.plantsByTier(0);

        y = section("How it works", x, y, w);
        y = wrap(t("Plants grow items for you. You find the {0} starter plants in the world, "
                + "and get every other plant by breeding two plants.", starters.size()), x, y, w, p.textPrimary()) + 7;

        y = section("Starter plants and where to find them", x, y, w);
        int cw = (w - 4) / 2;
        for (int i = 0; i < starters.size(); i++) {
            PlantEntry pe = starters.get(i);
            Rect r = new Rect(x + (i % 2) * (cw + 4), y + (i / 2) * 26, cw, 24);
            if (card(r, pe.itemKey(), pe.shortName(), pe.obtainSummary().isEmpty() ? "World" : pe.obtainSummary(),
                    b -> openPlant(pe.itemKey()))) {
                tip(pe.displayName(), t("From: {0}", tr(pe.obtainSummary())), "Click: see what it breeds");
            }
        }
        y += (starters.size() + 1) / 2 * 26 + 5;

        y = section("Breed with Crop Sticks", x, y, w);
        y = step(1, "CLT_PLANT_EARTH", "Grow two plants",
                "Leave exactly 1 empty block between them. Both must be fully grown.", x, y, w);
        y = step(2, "CLT_CROP_STICKS", "Fill the gap",
                "Put Crop Sticks in the empty block, then add a second set on top of them.", x, y, w);
        y = step(3, "CLT_CROP_STICKS", "Wait for a new plant",
                "Each try gives: 5% a new plant, 5% a copy of a parent, 90% nothing. A new plant always starts at level 1.", x, y, w);
        y = note("Two of the same plant always give a copy, and that copy can have better stats. This is how you level up a plant.", x, y, w);

        y = section("Breed with machines", x, y, w);
        y = step(0, "CLT_PROPAGATION", "Propagation",
                "25% a new plant, 75% a copy of a parent. Each try uses 1 Genetic Nectar and takes 180 seconds, "
                        + "or 30 seconds at Strength 10. Uses 750 J/t. It does not unlock the plant in your Plant Codex.", x, y, w);
        y = step(0, "CLT_GENETIC_RECOMBINATOR", "Genetic Recombinator",
                "Raises 1 to 3 random stats by 1 to 3 points, up to 10. Takes 15 seconds and 500 J/t.", x, y, w);
        y = step(0, "CLT_GARDEN_CLOCHE", "Garden Cloche",
                "Grows and harvests a plant for you, 100 J per harvest. Cloches marked (8) to (64) take a stack of plants.", x, y, w) + 2;

        y = section("Plant stats (1 to 10)", x, y, w);
        for (int i = 0; i < 3; i++) {
            y = fact(STATS[i], STAT_HELP[i], 52, x, y, w) + 2;
        }
        y = wrap("Chance for a copy to gain a point in each stat: 20% at Strength 1, up to 100% at Strength 9.",
                x, y, w, p.textPrimary()) + 3;
        end(guide, y);
    }

    // ---- daftar tanaman ----

    private List<PlantEntry> shown() {
        String q = query();
        List<PlantEntry> all = breeding.plantsByTier(tierFilter);
        return q.isEmpty() ? all : all.stream().filter(c -> (c.displayName() + " " + c.harvestSummary())
                .toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    private void drawPlants() {
        Rect b = body();
        String[] tiers = new String[breeding.maxTier() + 2];
        tiers[0] = "All";
        for (int i = 1; i < tiers.length; i++) {
            tiers[i] = "T" + (i - 1);
        }
        choices(new Rect(b.x(), b.y(), b.w(), 15), tiers, tierFilter + 1, i -> {
            tierFilter = i - 1;
            list.pos = 0;
        });
        int lw = b.w() * 42 / 100;
        filter(new Rect(b.x(), b.y() + 18, lw, 15), t("Search {0} plants", breeding.allPlants().size()));

        Rect view = new Rect(b.x(), b.y() + 36, lw, b.h() - 36);
        List<PlantEntry> rows = shown();
        if (reveal) {
            reveal = false;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).itemKey().equals(selected)) {
                    list.pos = Math.max(0, i * ROW - view.h() / 2 + ROW);
                }
            }
        }
        int y = begin(list, view);
        int x = innerX(view);
        int w = innerW(view);
        for (PlantEntry pe : rows) {
            if (visible(y, ROW)) {
                boolean sel = pe.itemKey().equals(selected);
                row(new Rect(x, y, w, ROW - 2), pe.shortName(), sel, btn -> {
                    selected = pe.itemKey();
                    detail.pos = 0;
                });
                icon(pe.itemKey(), x + 2, y + 1);
                sayFit(pe.shortName(), x + 22, y + 5, w - 40, sel ? p.accentText() : p.textPrimary());
                say("T" + pe.tier(), x + w - 15, y + 5, p.textMuted());
            }
            y += ROW;
        }
        if (rows.isEmpty()) {
            y = wrap("No plant found.", x, y, w, p.textMuted());
        }
        end(list, y);
        drawDetail(new Rect(b.x() + lw + 4, b.y() + 18, b.w() - lw - 4, b.h() - 18));
    }

    private void drawDetail(Rect view) {
        int y = begin(detail, view);
        int x = innerX(view);
        int w = innerW(view);
        PlantEntry pe = breeding.byKey(selected);
        if (pe == null) {
            end(detail, y);
            return;
        }
        recipeSlot(pe.itemKey(), x, y);
        sayFit(pe.shortName(), x + 24, y, w - 24, p.accentText());
        say(pe.tier() == 0 ? t("Tier {0}, starter plant", 0) : "Tier " + pe.tier(), x + 24, y + 11, p.textMuted());
        y += 24;
        y = fact("Gives", pe.harvestSummary(), 40, x, y, w);
        if (!pe.drops().isEmpty()) {
            int base = pe.drops().get(0).defaultCount();
            y = fact("Amount", t("{0} per harvest, {1} at level 10", CultivationBreeding.dropAmount(1, base),
                    CultivationBreeding.dropAmount(10, base)), 40, x, y, w);
        }
        y = fact(pick("Growth", "Tumbuh"), t("{0} per tick, {1} at level 10 (in a Cloche)",
                CultivationBreeding.formatPercent(CultivationBreeding.clocheChancePerTick(pe.growthRate(), 1)),
                CultivationBreeding.formatPercent(CultivationBreeding.clocheChancePerTick(pe.growthRate(), 10))), 40, x, y, w) + 4;

        int bw = (w - 4) / 2;
        button(new Rect(x, y, bw, 15), "Use as parent 1", p.infoText(), b -> {
            setParent(1, pe.itemKey());
            openTab(BREEDING);
        }, "Open the Breeding tab with this plant as parent 1");
        button(new Rect(x + bw + 4, y, bw, 15), "Use as parent 2", p.accentText(), b -> {
            setParent(2, pe.itemKey());
            openTab(BREEDING);
        }, "Open the Breeding tab with this plant as parent 2");
        y += 21;

        y = section("How to get it", x, y, w);
        List<BreedingRule> parents = breeding.rulesForChild(pe.itemKey());
        if (parents.isEmpty()) {
            y = wrap(pe.obtainSummary().isEmpty() ? "Found in the world." : t("Found in the world: {0}", tr(pe.obtainSummary())),
                    x, y, w, p.textPrimary()) + 5;
        } else {
            y = wrap(parents.size() == 1 ? "Breed these two plants:" : "Breed one of these pairs:", x, y, w, p.textPrimary()) + 2;
            for (BreedingRule rule : parents) {
                String names = name(rule.parent1Key()) + " + " + name(rule.parent2Key());
                if (visible(y, ROW)) {
                    if (row(new Rect(x, y, w, ROW - 2), names, false, b -> openPair(rule))) {
                        ruleTip(names, rule, "Click: open this pair in the Breeding tab");
                    }
                    icon(rule.parent1Key(), x + 2, y + 1);
                    icon(rule.parent2Key(), x + 20, y + 1);
                    say(fit(names, w - 42), x + 40, y + 5, p.accentText());
                }
                y += ROW;
            }
            y += 4;
        }

        BreedingChain chain = breeding.breedingChainFor(pe.itemKey());
        if (chain != null && chain.steps().size() > 1) {
            y = section(t("From starters: {0} steps", chain.steps().size()), x, y, w);
            y = wrap(t("Collect first: {0}.", chain.requiredStarters().stream().map(PlantEntry::shortName)
                    .collect(Collectors.joining(", "))), x, y, w, p.textPrimary()) + 3;
            int no = 1;
            for (ChainStep cs : chain.steps()) {
                y = plantRow(no++ + ". " + cs.child().shortName(), cs.parent1().shortName() + " + " + cs.parent2().shortName(),
                        cs.child(), cs.rule(), x, y, w);
            }
            y += 4;
        }

        List<BreedingRule> children = breeding.rulesUsingParent(pe.itemKey());
        if (!children.isEmpty()) {
            y = section("Use it to breed", x, y, w);
            for (BreedingRule rule : children) {
                PlantEntry child = breeding.byKey(rule.childKey());
                if (child != null) {
                    y = plantRow(child.shortName(), t("with {0}", name(rule.otherParent(pe.itemKey()))), child, rule, x, y, w);
                }
            }
        }
        end(detail, y + 1);
    }

    private int plantRow(String top, String sub, PlantEntry plant, BreedingRule rule, int x, int y, int w) {
        if (visible(y, TALL_ROW)) {
            if (row(new Rect(x, y, w, TALL_ROW - 2), top, false, b -> {
                if (b == 1) {
                    openPair(rule);
                } else {
                    openPlant(plant.itemKey());
                }
            })) {
                ruleTip(name(rule.parent1Key()) + " + " + name(rule.parent2Key()) + " = " + plant.shortName(), rule,
                        t("Click: open {0}", plant.shortName()), "Right-click: open this pair in the Breeding tab");
            }
            icon(plant.itemKey(), x + 2, y + 4);
            say(fit(top, w - 40), x + 22, y + 3, p.accentText());
            say(fit(sub, w - 24), x + 22, y + 13, p.textPrimary());
            say("T" + plant.tier(), x + w - 15, y + 3, p.textMuted());
        }
        return y + TALL_ROW;
    }

    private void ruleTip(String title, BreedingRule rule, String... clicks) {
        String[] more = new String[clicks.length + 1];
        more[0] = "Crop Sticks: " + CultivationBreeding.formatPercent(rule.breedChance()) + ". Propagation: "
                + CultivationBreeding.formatPercent(CultivationBreeding.PROPAGATION_CHILD_CHANCE) + ".";
        System.arraycopy(clicks, 0, more, 1, clicks.length);
        tip(title, more);
    }

    // ---- penghitung ----

    private void drawBreeding() {
        Rect b = body();
        parent(1, p1, s1, new Rect(b.x(), b.y(), b.w(), 35));
        parent(2, p2, s2, new Rect(b.x(), b.y() + 37, b.w(), 35));
        int y = b.y() + 75;
        button(new Rect(b.x(), y, 40, 15), "Swap", p.textPrimary(), btn -> {
            String t = p1;
            p1 = p2;
            p2 = t;
            FloraStats ts = s1;
            s1 = s2;
            s2 = ts;
            cross();
        }, "Swap the two parents");
        button(new Rect(b.x() + 43, y, 96, 15), "Copy parent 1", p.okColor(), btn -> {
            p2 = p1;
            s2 = s1;
            cross();
        }, "Use the same plant twice", "This is how you level up a plant.");
        button(new Rect(b.x() + 142, y, 60, 15), "Max stats", p.accentText(), btn -> {
            s1 = new FloraStats(10, 10, 10);
            s2 = s1;
            cross();
        }, "Set every stat of both parents to 10");

        String avg = cross.averagedStats().level() + "/" + cross.averagedStats().speed() + "/" + cross.averagedStats().strength();
        String time = CultivationBreeding.formatSeconds(cross.propagationSeconds());
        String gain = CultivationBreeding.formatPercent(cross.cropSticksMutateChance());
        Rect info = new Rect(b.x() + 208, y, b.w() - 208, 15);
        sayFit(t("Propagation time: {0}", time), info.x(), y + 4, info.w(), p.infoText());
        y += 20;
        if (roomy()) {
            sayFit(t("A copy starts at {0} (level/speed/strength), with a {1} chance of +1 for each.", avg, gain),
                    b.x() + 3, y, b.w() - 6, p.textPrimary());
            y += 13;
        }

        int propX = b.x() + b.w() - 72;
        int cropX = propX - 72;
        say("Results", b.x() + 3, y, p.accentText());
        say("Crop Sticks", cropX, y, p.textMuted());
        say("Propagation", propX, y, p.textMuted());
        y += 11;

        Rect view = new Rect(b.x(), y, b.w(), b.y() + b.h() - y);
        int cy = begin(result, view);
        int x = innerX(view);
        int w = innerW(view);
        if (!cross.compatible()) {
            cy = note("These two plants cannot breed. Pick a pair from the Plants tab, or press Copy parent 1.", x, cy, w);
        } else {
            for (OffspringOutcome oc : cross.outcomes()) {
                if (visible(cy, ROW)) {
                    PlantEntry pe = oc.plant();
                    if (row(new Rect(x, cy, w, ROW - 2), pe.shortName(), false, btn -> {
                        if (btn == 1) {
                            setParent(1, pe.itemKey());
                        } else {
                            openPlant(pe.itemKey());
                        }
                    })) {
                        tip(pe.displayName(), oc.isChild() ? "A new plant. From Crop Sticks it starts at 1/1/1."
                                        : (oc.mutatesStats() ? t("A copy with stats {0}, and a {1} chance of +1 for each.", avg, gain)
                                        : "Crop Sticks never copy parent 2."),
                                t("Propagation gives stats {0} in {1}.", avg, time), "Click: open this plant", "Right-click: use as parent 1");
                    }
                    icon(pe.itemKey(), x + 2, cy + 1);
                    sayFit(t(oc.isChild() ? "New: {0}" : "Copy: {0}", pe.shortName()) + "  (T" + pe.tier() + ")", x + 22, cy + 5,
                            cropX - x - 26, oc.isChild() ? p.accentText() : p.textPrimary());
                    chance(oc.cropSticksChance(), cropX, cy + 5, p.okColor());
                    chance(oc.propagationChance(), propX, cy + 5, p.infoText());
                }
                cy += ROW;
            }
            if (cross.cropSticksNoSpawnChance() > 1e-12) {
                say("Nothing happens", x + 22, cy + 3, p.textMuted());
                chance(cross.cropSticksNoSpawnChance(), cropX, cy + 3, p.dangerText());
                chance(0, propX, cy + 3, p.textMuted());
                cy += 14;
            }
        }
        end(result, cy);
    }

    private void chance(double value, int x, int y, int color) {
        boolean any = value > 1e-12;
        say(any ? CultivationBreeding.formatPercent(value) : "-", x, y, any ? color : p.textMuted());
    }

    private void parent(int no, String key, FloraStats stats, Rect r) {
        MinecraftGuiDraw.drawInsetPanel(g, p, r, p.headerBg(), p.panelBorder());
        PlantEntry pe = breeding.byKey(key);
        say("Parent " + no, r.x() + 5, r.y() + 6, no == 1 ? p.infoText() : p.accentText());
        if (pe != null) {
            icon(pe.itemKey(), r.x() + 52, r.y() + 1);
            sayFit(pe.shortName() + "  (Tier " + pe.tier() + ")", r.x() + 71, r.y() + 6, r.w() - 150, p.textPrimary());
        }
        button(new Rect(r.x() + r.w() - 73, r.y() + 3, 34, 13), "Min", p.textPrimary(), b -> setStats(no, new FloraStats(1, 1, 1)), "Set all stats to 1");
        button(new Rect(r.x() + r.w() - 37, r.y() + 3, 34, 13), "Max", p.accentText(), b -> setStats(no, new FloraStats(10, 10, 10)), "Set all stats to 10");
        int[] v = {stats.level(), stats.speed(), stats.strength()};
        int sw = (r.w() - 8) / 3;
        for (int i = 0; i < 3; i++) {
            int stat = i;
            Rect area = new Rect(r.x() + 4 + i * sw, r.y() + 19, sw - (i < 2 ? 12 : 0), 13);
            button(new Rect(area.x(), area.y(), 13, 13), "-", p.textPrimary(), b -> setStats(no, change(stats, stat, -1)), STATS[i], STAT_HELP[i]);
            button(new Rect(area.x() + area.w() - 13, area.y(), 13, 13), "+", p.textPrimary(), b -> setStats(no, change(stats, stat, 1)), STATS[i], STAT_HELP[i]);
            ItemPanelsRenderer.drawCenteredLabel(g, this.font, STATS[i] + " " + v[i], area.x() + area.w() / 2, area.y() + 3,
                    v[i] >= 10 ? p.accentText() : p.textPrimary(), p.textShadow());
            if (over(area)) {
                tip(STATS[i], STAT_HELP[i]);
            }
        }
    }

    private static FloraStats change(FloraStats s, int stat, int by) {
        return new FloraStats(
                CultivationBreeding.clampStat(s.level() + (stat == 0 ? by : 0)),
                CultivationBreeding.clampStat(s.speed() + (stat == 1 ? by : 0)),
                CultivationBreeding.clampStat(s.strength() + (stat == 2 ? by : 0)));
    }
}
