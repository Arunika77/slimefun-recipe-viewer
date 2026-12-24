package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.data.GceGenetics;
import id.arunika.sfrecipes.data.GceGenetics.BreedingPair;
import id.arunika.sfrecipes.data.GceGenetics.ChickenEntry;
import id.arunika.sfrecipes.data.GceGenetics.OffspringChance;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;
import java.util.Locale;

import static id.arunika.sfrecipes.data.WikiText.pick;
import static id.arunika.sfrecipes.data.WikiText.t;

/** [wiki-gce] Wiki Genetic Chickengineering: panduan, daftar 64 ayam beserta cara membiakkannya, dan penghitung peluang. */
public final class GceGeneticsWikiScreen extends WikiScreen {
    private static final int GUIDE = 0;
    private static final int CHICKENS = 1;
    private static final int BREEDING = 2;
    private static final int ROW = 20;
    private static final String[] TIERS = {"All", "T0", "T1", "T2", "T3", "T4", "T5", "T6"};

    private final GceGenetics genetics;
    private int tierFilter = -1; // -1 = semua
    private int selected = 0; // Netherite
    private int[] p1 = GceGenetics.pureStatesForTyping(31); // Bone
    private int[] p2 = GceGenetics.pureStatesForTyping(47); // Cobblestone
    private List<OffspringChance> chicks = List.of();
    private boolean reveal;

    private final Scroll guide = new Scroll();
    private final Scroll list = new Scroll();
    private final Scroll detail = new Scroll();
    private final Scroll result = new Scroll();

    public GceGeneticsWikiScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory, String initialItemKey) {
        super("Genetic Chickengineering Wiki", returnScreen, index, stackFactory);
        this.genetics = GceGenetics.fromIndex(index);
        ChickenEntry initial = genetics.byKey(initialItemKey);
        if (initial != null) {
            tab = CHICKENS;
            select(initial.typing());
            List<BreedingPair> pairs = genetics.optimalPairsFor(initial.typing());
            p1 = GceGenetics.pureStatesForTyping(pairs.isEmpty() ? initial.typing() : pairs.get(0).parent1().typing());
            p2 = GceGenetics.pureStatesForTyping(pairs.isEmpty() ? initial.typing() : pairs.get(0).parent2().typing());
        }
        cross();
    }

    @Override
    protected String iconKey() {
        return "GCE_POCKET_CHICKEN";
    }

    @Override
    protected String[] tabs() {
        return new String[]{"Guide", "Chickens", "Breeding"};
    }

    @Override
    protected String hint() {
        return switch (tab) {
            case GUIDE -> "Scroll to read. Click any item to see its recipe.";
            case CHICKENS -> "Pick a chicken on the left to see how to get it.";
            default -> "Click a gene to change it. The side list picks a parent.";
        };
    }

    @Override
    protected void drawTab() {
        switch (tab) {
            case GUIDE -> drawGuide();
            case CHICKENS -> drawChickens();
            default -> drawBreeding();
        }
    }

    @Override
    protected void filterChanged() {
        list.pos = 0;
    }

    @Override
    protected void panelItemClicked(String key, boolean rightClick) {
        ChickenEntry ce = genetics.byKey(key);
        if (ce == null) {
            openRecipe(key, rightClick);
        } else if (tab == BREEDING) {
            setParent(rightClick ? 2 : 1, ce.typing());
        } else {
            openChicken(ce.typing());
        }
    }

    private void cross() {
        chicks = genetics.calculateCross(p1, p2);
        result.pos = 0;
    }

    private void setParent(int no, int typing) {
        if (no == 1) {
            p1 = GceGenetics.pureStatesForTyping(typing);
        } else {
            p2 = GceGenetics.pureStatesForTyping(typing);
        }
        cross();
    }

    private void select(int typing) {
        selected = typing;
        detail.pos = 0;
        reveal = true;
    }

    private void openChicken(int typing) {
        openTab(CHICKENS);
        tierFilter = -1;
        filterBox.setValue("");
        select(typing);
    }

    private static String shortName(ChickenEntry ce) {
        return ce.displayName().replace(" Chicken", "");
    }

    // ---- panduan ----

    private void drawGuide() {
        Rect view = body();
        int y = begin(guide, view);
        int x = innerX(view);
        int w = innerW(view);

        y = section("How it works", x, y, w);
        y = wrap("Every chicken has 6 genes. The genes that are switched on decide which item it makes.", x, y, w, p.textPrimary()) + 3;
        y = wrap("More genes on means a higher tier: Tier 0 makes Feathers, and Tier 6 has all six on and makes Netherite.",
                x, y, w, p.textPrimary()) + 7;

        y = section("Reading a gene", x, y, w);
        y = gene(GceGenetics.STATE_REC, "On. Decides what the chicken makes.", x, y, w);
        y = gene(GceGenetics.STATE_HET, "Hidden. Does nothing here, but chicks can inherit it.", x, y, w);
        y = gene(GceGenetics.STATE_DOM, "Off. Each one makes the chicken 2 seconds faster.", x, y, w) + 4;

        y = section("The 6 basic genes (Tier 1)", x, y, w);
        int cw = (w - 4) / 2;
        for (int i = 0; i < GceGenetics.ALLELES.length; i++) {
            int typing = GceGenetics.ALLELE_TYPING[i];
            ChickenEntry ce = genetics.byTyping(typing);
            if (ce != null) {
                Rect r = new Rect(x + (i % 2) * (cw + 4), y + (i / 2) * 22, cw, 20);
                String name = GceGenetics.formatGene(i, GceGenetics.STATE_REC) + " = " + GceGenetics.ALLELE_NAMES[i];
                if (card(r, ce.itemKey(), name, "", b -> openChicken(typing))) {
                    tip(ce.displayName(), "Click: see how to get it");
                }
            }
        }
        y += 3 * 22 + 5;

        y = section("Step by step", x, y, w);
        y = step(1, "GCE_CHICKEN_NET", "Catch wild chickens",
                "Use a Chicken Net. Wild chickens have a 30% chance to carry changes, on up to 2 genes.", x, y, w);
        y = step(2, "GCE_GENETIC_SEQUENCER", "Check their genes",
                "The Genetic Sequencer shows the genes of a chicken. It takes 30 seconds and 60 J/s.", x, y, w);
        y = step(3, "GCE_PRIVATE_COOP", "Make a Tier 1 chicken",
                "Put two chickens that hide the same gene (Bb and Bb) in a Private Coop. 1 chick in 4 has it on (bb).", x, y, w);
        y = step(4, "GCE_PRIVATE_COOP", "Go up one tier at a time",
                "Pick your goal in the Chickens tab and breed one of the pairs shown there. "
                        + "Then breed two of their chicks together. 1 chick in 16 is the one you want.", x, y, w);
        y = step(5, "GCE_EXCITATION_CHAMBER", "Put it to work",
                "Place the adult chicken in an Excitation Chamber to get items.", x, y, w);
        y = note("Already have one of the chicken you want? Breed it with one of those chicks. The chance goes up to 1 in 4.", x, y, w);

        y = section("Production speed", x, y, w);
        y = chamber("Chamber", pick("Speed", "Laju"), pick("Power", "Listrik"), p.textMuted(), x, y, w);
        y = chamber("Excitation Chamber", "1x", "100 J/s", p.textPrimary(), x, y, w);
        y = chamber("Boosted", "2x", "150 J/s", p.textPrimary(), x, y, w);
        y = chamber("Ultimate", "10x", "1000 J/s", p.textPrimary(), x, y, w) + 4;
        y = wrap("Seconds per item = 14 + tier - 2 for every gene that is off (BB), divided by the chamber speed. "
                + "It never goes below 1 second.", x, y, w, p.textPrimary()) + 3;
        y = wrap("Chambers marked (8) to (64) take a stack of chickens and multiply both the items and the power used.",
                x, y, w, p.textPrimary()) + 3;
        end(guide, y);
    }

    private int gene(int state, String text, int x, int y, int w) {
        genePill(new Rect(x, y, 26, 13), 0, state, false);
        return Math.max(wrap(text, x + 32, y + 3, w - 32, p.textPrimary()) + 2, y + 16);
    }

    private int chamber(String name, String speed, String power, int color, int x, int y, int w) {
        say(name, x, y, color);
        say(speed, x + w - 100, y, color);
        say(power, x + w - 60, y, color);
        return y + 12;
    }

    private void genePill(Rect r, int gene, int state, boolean hov) {
        int fg = switch (state) {
            case GceGenetics.STATE_REC -> p.accentText();
            case GceGenetics.STATE_HET -> p.infoText();
            default -> p.textMuted();
        };
        int bg = state == GceGenetics.STATE_REC ? p.selectedBg() : (state == GceGenetics.STATE_HET ? p.infoBg() : p.slotBg());
        g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
        MinecraftGuiDraw.drawCard(g, p, r, hov ? p.slotHoverBg() : bg, hov ? p.selectedBorder() : fg, true);
        ItemPanelsRenderer.drawCenteredLabel(g, this.font, GceGenetics.formatGene(gene, state),
                r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2 + 1, fg, p.textShadow());
    }

    // ---- daftar ayam ----

    private List<ChickenEntry> shown() {
        String q = query();
        List<ChickenEntry> all = genetics.chickensByTier(tierFilter);
        return q.isEmpty() ? all : all.stream().filter(c -> (c.displayName() + " " + c.productName())
                .toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    private void drawChickens() {
        Rect b = body();
        choices(new Rect(b.x(), b.y(), b.w(), 15), TIERS, tierFilter + 1, i -> {
            tierFilter = i - 1;
            list.pos = 0;
        });
        int lw = b.w() * 42 / 100;
        filter(new Rect(b.x(), b.y() + 18, lw, 15), t("Search {0} chickens", genetics.allChickens().size()));

        Rect view = new Rect(b.x(), b.y() + 36, lw, b.h() - 36);
        List<ChickenEntry> rows = shown();
        if (reveal) {
            reveal = false;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).typing() == selected) {
                    list.pos = Math.max(0, i * ROW - view.h() / 2 + ROW);
                    list.content = Math.max(list.content, rows.size() * ROW);
                }
            }
        }
        int y = begin(list, view);
        int x = innerX(view);
        int w = innerW(view);
        for (ChickenEntry ce : rows) {
            if (visible(y, ROW)) {
                boolean sel = ce.typing() == selected;
                row(new Rect(x, y, w, ROW - 2), shortName(ce), sel, btn -> {
                    selected = ce.typing();
                    detail.pos = 0;
                });
                icon(ce.itemKey(), x + 2, y + 1);
                sayFit(shortName(ce), x + 22, y + 5, w - 40, sel ? p.accentText() : p.textPrimary());
                say("T" + ce.tier(), x + w - 15, y + 5, p.textMuted());
            }
            y += ROW;
        }
        if (rows.isEmpty()) {
            y = wrap("No chicken found.", x, y, w, p.textMuted());
        }
        end(list, y);
        drawDetail(new Rect(b.x() + lw + 4, b.y() + 18, b.w() - lw - 4, b.h() - 18));
    }

    private void drawDetail(Rect view) {
        int y = begin(detail, view);
        int x = innerX(view);
        int w = innerW(view);
        ChickenEntry ce = genetics.byTyping(selected);
        if (ce == null) {
            end(detail, y);
            return;
        }
        recipeSlot(ce.itemKey(), x, y);
        sayFit(ce.displayName(), x + 24, y, w - 24, p.accentText());
        say("Tier " + ce.tier(), x + 24, y + 11, p.textMuted());
        y += 24;
        y = fact("Makes", ce.productName(), 40, x, y, w);
        say("Genes", x, y + 3, p.textMuted());
        int[] states = GceGenetics.pureStatesForTyping(ce.typing());
        int gw = Math.min(24, (w - 40) / 6);
        for (int i = 0; i < 6; i++) {
            genePill(new Rect(x + 40 + i * gw, y, gw - 2, 13), i, states[i], false);
        }
        y += 17;
        y = fact(pick("Speed", "Laju"), t("1 item every {0}s. Boosted: {1}s. Ultimate: {2}s.",
                ce.pureSecT1(), ce.pureSecT2(), ce.pureSecT3()), 40, x, y, w) + 4;

        int bw = (w - 4) / 2;
        button(new Rect(x, y, bw, 15), "Use as parent 1", p.infoText(), b -> {
            setParent(1, ce.typing());
            openTab(BREEDING);
        }, "Open the Breeding tab with this chicken as parent 1");
        button(new Rect(x + bw + 4, y, bw, 15), "Use as parent 2", p.accentText(), b -> {
            setParent(2, ce.typing());
            openTab(BREEDING);
        }, "Open the Breeding tab with this chicken as parent 2");
        y += 21;

        y = section("How to get it", x, y, w);
        if (ce.tier() == 0) {
            y = wrap("Catch any wild chicken with a Chicken Net. No breeding needed.", x, y, w, p.textPrimary());
        } else if (ce.tier() == 1) {
            int gene = 0;
            while (states[gene] != GceGenetics.STATE_REC) {
                gene++;
            }
            String hidden = GceGenetics.formatGene(gene, GceGenetics.STATE_HET);
            y = wrap(t("1. Catch wild chickens and check their genes. Look for two with {0}.", hidden), x, y, w, p.textPrimary()) + 3;
            y = wrap(t("2. Breed those two. 1 chick in 4 is {0}.", GceGenetics.formatGene(gene, GceGenetics.STATE_REC)),
                    x, y, w, p.textPrimary());
        } else {
            List<BreedingPair> pairs = genetics.optimalPairsFor(ce.typing());
            y = wrap(pairs.size() == 1 ? "1. Breed this pair:" : t("1. Breed any one of these {0} pairs:", pairs.size()),
                    x, y, w, p.textPrimary()) + 2;
            for (BreedingPair bp : pairs) {
                if (visible(y, ROW)) {
                    String names = shortName(bp.parent1()) + " + " + shortName(bp.parent2());
                    if (row(new Rect(x, y, w, ROW - 2), names, false, b -> {
                        p1 = GceGenetics.pureStatesForTyping(bp.parent1().typing());
                        p2 = GceGenetics.pureStatesForTyping(bp.parent2().typing());
                        cross();
                        openTab(BREEDING);
                    })) {
                        tip(names, t("Genes of every chick: {0}", bp.f1Dna()), "Click: open this pair in the Breeding tab");
                    }
                    icon(bp.parent1().itemKey(), x + 2, y + 1);
                    icon(bp.parent2().itemKey(), x + 20, y + 1);
                    String shown = fit(names, w - 42);
                    say(shown, x + 40, y + 5, p.accentText());
                }
                y += ROW;
            }
            y = wrap(t("2. Breed two of their chicks together. 1 in 16 (6.25%) is a pure {0}.", ce.displayName()),
                    x, y + 2, w, p.textPrimary());
        }
        end(detail, y + 3);
    }

    // ---- penghitung ----

    private void drawBreeding() {
        Rect b = body();
        parent(1, p1, new Rect(b.x(), b.y(), b.w(), 35));
        parent(2, p2, new Rect(b.x(), b.y() + 37, b.w(), 35));

        int[] next = GceGenetics.breedRepresentativeF1States(p1, p2);
        String dna = GceGenetics.formatDna(next);
        int y = b.y() + 75;
        button(new Rect(b.x(), y, 40, 15), "Swap", p.textPrimary(), btn -> {
            int[] t = p1;
            p1 = p2;
            p2 = t;
            cross();
        }, "Swap the two parents");
        button(new Rect(b.x() + 43, y, 100, 15), "Breed the chicks", p.okColor(), btn -> {
            p1 = next.clone();
            p2 = next.clone();
            cross();
        }, "Go to the next generation", t("Both parents become a chick with the genes {0}.", dna));
        button(new Rect(b.x() + 146, y, 40, 15), "Reset", p.textPrimary(), btn -> {
            p1 = GceGenetics.pureStatesForTyping(31);
            p2 = GceGenetics.pureStatesForTyping(47);
            cross();
        }, "Back to Bone + Cobblestone");
        sayFit(t("Typical chick: {0}", dna), b.x() + 192, y + 4, b.w() - 192, p.infoText());

        y += 20;
        int pureX = b.x() + b.w() - 48;
        int allX = pureX - 52;
        say(t("Possible chicks ({0})", chicks.size()), b.x() + 3, y, p.accentText());
        say("Chance", allX, y, p.textMuted());
        say("Pure", pureX, y, p.textMuted());
        if (over(new Rect(allX, y - 1, 48, 10))) {
            tip("Chance", "How often a chick makes this item.");
        } else if (over(new Rect(pureX, y - 1, 40, 10))) {
            tip("Pure", "How often a chick makes this item and has every other gene off (BB). Pure chickens are the fastest.");
        }
        y += 11;

        Rect view = new Rect(b.x(), y, b.w(), b.y() + b.h() - y);
        int cy = begin(result, view);
        int x = innerX(view);
        int w = innerW(view);
        for (OffspringChance oc : chicks) {
            if (visible(cy, ROW)) {
                ChickenEntry ce = oc.chicken();
                if (row(new Rect(x, cy, w, ROW - 2), shortName(ce), false, btn -> {
                    if (btn == 1) {
                        setParent(1, ce.typing());
                    } else {
                        openChicken(ce.typing());
                    }
                })) {
                    tip(ce.displayName(), t("Makes {0}. Pure genes: {1}", ce.productName(), ce.pureDna()),
                            "Click: how to get it", "Right-click: use as parent 1");
                }
                icon(ce.itemKey(), x + 2, cy + 1);
                sayFit(shortName(ce) + "  (Tier " + ce.tier() + ")", x + 22, cy + 5, allX - x - 26, p.textPrimary());
                say(GceGenetics.formatPercent(oc.totalChance()), allX, cy + 5, p.okColor());
                say(GceGenetics.formatPercent(oc.pureChance()), pureX, cy + 5,
                        oc.pureChance() > 1e-12 ? p.accentText() : p.textMuted());
            }
            cy += ROW;
        }
        if (dna.chars().filter(Character::isLowerCase).count() > 0 && !java.util.Arrays.equals(p1, next)) {
            cy = note("Next: press Breed the chicks to see what you get when you breed two of these chicks.", x, cy + 4, w);
        }
        end(result, cy);
    }

    private void parent(int no, int[] states, Rect r) {
        MinecraftGuiDraw.drawInsetPanel(g, p, r, p.headerBg(), p.panelBorder());
        ChickenEntry ce = genetics.byTyping(GceGenetics.typingFromStates(states));
        say("Parent " + no, r.x() + 5, r.y() + 6, no == 1 ? p.infoText() : p.accentText());
        if (ce != null) {
            icon(ce.itemKey(), r.x() + 52, r.y() + 1);
            sayFit(t("{0}, 1 item every {1}s", ce.displayName(), GceGenetics.excitationSeconds(states, 1)),
                    r.x() + 71, r.y() + 6, r.w() - 135, p.textPrimary());
        }
        button(new Rect(r.x() + r.w() - 61, r.y() + 3, 58, 13), "Make pure", p.textPrimary(), b -> setParent(no, GceGenetics.typingFromStates(states)),
                "Turn all hidden genes (Bb) off");
        int gw = (r.w() - 8) / 6;
        for (int i = 0; i < 6; i++) {
            int gene = i;
            Rect pill = new Rect(r.x() + 4 + i * gw, r.y() + 19, gw - 2, 13);
            boolean hov = over(pill);
            genePill(pill, i, states[i], hov);
            hit(pill, "gene:" + no + ":" + i, b -> {
                states[gene] = GceGenetics.cycleState(states[gene]);
                cross();
            });
            if (hov) {
                tip(t("Gene {0} ({1})", GceGenetics.ALLELES[i], GceGenetics.ALLELE_NAMES[i]), switch (states[i]) {
                    case GceGenetics.STATE_REC -> "On: decides what the chicken makes.";
                    case GceGenetics.STATE_HET -> "Hidden: does nothing here, but half of the chicks inherit it.";
                    default -> "Off: the chicken is 2 seconds faster.";
                }, "Click: change this gene");
            }
        }
    }
}
