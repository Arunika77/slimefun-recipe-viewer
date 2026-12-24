package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.data.NetworksWiki;
import id.arunika.sfrecipes.data.NetworksWiki.Family;
import id.arunika.sfrecipes.data.PonderScene;
import id.arunika.sfrecipes.data.PonderScenes;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static id.arunika.sfrecipes.data.WikiText.t;
import static id.arunika.sfrecipes.data.WikiText.tr;

/** [wiki-networks] Wiki Networks: panduan awal, semua item, mode transfer, dan autocrafting. */
public final class NetworksWikiScreen extends WikiScreen {
    private static final int START = 0;
    private static final int ITEMS = 1;
    private static final int MODES = 2;
    private static final int CRAFT = 3;
    private static final int PONDER = 4;
    private static final int ROW = 20;
    private static final String[] CATS = {"All", "Basics", "Grids", "Storage", "Cells", "Move", "Craft", "Tools"};

    /** Satu baris daftar: satu keluarga, atau satu item saat mencari. */
    private record Entry(String key, String name, int count) {
    }

    private final NetworksWiki wiki = NetworksWiki.get();
    private int cat;
    private String selected = "NTW_CONTROLLER";
    private boolean reveal;
    private List<Entry> rows;

    private final Scroll[] pages = {new Scroll(), null, new Scroll(), new Scroll(), new Scroll()};
    private final Scroll list = new Scroll();
    private final Scroll detail = new Scroll();

    public NetworksWikiScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory, String initialItemKey) {
        super("Networks Wiki", returnScreen, index, stackFactory);
        if (wiki.familyOf(initialItemKey) != null) {
            tab = ITEMS;
            select(initialItemKey);
        }
    }

    @Override
    protected String iconKey() {
        return "NTW_CONTROLLER";
    }

    @Override
    protected String[] tabs() {
        return new String[]{"Start", "Items", "Modes", "Autocraft", "Ponder"};
    }

    @Override
    protected String hint() {
        return tab == PONDER ? "Click a scene to watch it."
                : tab == ITEMS ? "Pick an item on the left. Click its picture to see the recipe."
                : "Scroll to read. Click any item to read more about it.";
    }

    @Override
    protected void drawTab() {
        switch (tab) {
            case START -> page("start");
            case MODES -> page("modes");
            case CRAFT -> page("craft");
            case PONDER -> drawPonder();
            default -> drawItems();
        }
    }

    @Override
    protected void filterChanged() {
        list.pos = 0;
        rows = null;
    }

    @Override
    protected void panelItemClicked(String key, boolean rightClick) {
        if (rightClick || wiki.familyOf(key) == null) {
            openRecipe(key, rightClick);
        } else {
            openItem(key);
        }
    }

    private void select(String key) {
        selected = key;
        detail.pos = 0;
        reveal = true;
    }

    private void openItem(String key) {
        openTab(ITEMS);
        cat = 0;
        filterBox.setValue("");
        rows = null;
        select(key);
    }

    private void openPage(String name) {
        openTab("modes".equals(name) ? MODES : CRAFT);
    }

    // ---- halaman bacaan ----

    private void page(String name) {
        Rect view = body();
        Scroll scroll = pages[tab];
        int y = begin(scroll, view);
        int x = innerX(view);
        int w = innerW(view);
        int nameW = Math.min(92, w / 3);
        boolean first = true;
        if (tab == START) {
            button(new Rect(x, y, w, 17), "Ponder: watch how it works", p.okColor(), b -> openTab(PONDER), "Short 3D scenes, step by step");
            y += 22;
        }
        for (List<String> b : wiki.page(name)) {
            y = switch (b.get(0)) {
                case "section" -> section(b.get(1), x, first ? y : y + 5, w);
                case "text" -> wrap(b.get(1), x, y, w, p.textPrimary()) + 3;
                case "note" -> note(b.get(1), x, y + 2, w);
                case "fact" -> fact(b.get(1), b.get(2), nameW, x, y, w) + 2;
                case "step" -> itemBlock(b.get(2), b.get(1) + ". " + tr(b.get(3)), b.get(4), x, y, w);
                case "pick" -> itemBlock(b.get(1), b.get(2), b.get(3), x, y, w);
                case "mode" -> mode(b, x, y, w);
                default -> throw new IllegalStateException("Unknown block " + b.get(0));
            };
            first = false;
        }
        end(scroll, y);
    }

    /** Gambar item di kiri; diklik membuka penjelasannya. */
    private int itemBlock(String key, String title, String text, int x, int y, int w) {
        Rect r = new Rect(x, y, 18, 18);
        MinecraftGuiDraw.drawItemSlot(g, p, r, over(r), false, false);
        icon(key, x + 1, y + 1);
        hit(r, "read:" + key, b -> openItem(key));
        if (over(r)) {
            tip(index.getDisplayName(key), "Click: read more");
        }
        sayFit(title, x + 24, y, w - 24, p.accentText());
        return Math.max(wrap(text, x + 24, y + 11, w - 24, p.textPrimary()), y + 19) + 5;
    }

    private int mode(List<String> b, int x, int y, int w) {
        say(b.get(1), x, y, p.accentText());
        y += 11;
        y = fact("Push", b.get(2), 50, x + 6, y, w - 6);
        y = fact("Grab", b.get(3), 50, x + 6, y, w - 6);
        return fact("Good for", b.get(4), 50, x + 6, y, w - 6) + 5;
    }

    /** [ponder] Daftar adegan. */
    private void drawPonder() {
        Rect view = body();
        int y = begin(pages[PONDER], view);
        int x = innerX(view);
        int w = innerW(view);
        y = wrap("Short 3D scenes that show how a network works. New to Networks? Start with the first one.", x, y, w, p.textPrimary()) + 4;
        for (PonderScene s : PonderScenes.all()) {
            card(new Rect(x, y, w, 24), s.icon(), s.title(), s.about(), b -> ponder(s));
            y += 26;
        }
        end(pages[PONDER], y);
    }

    private void ponder(PonderScene scene) {
        this.minecraft.gui.setScreen(new PonderScreen(this, index, stackFactory, scene));
    }

    // ---- daftar item ----

    private List<Entry> rows() {
        if (rows != null) {
            return rows;
        }
        rows = new ArrayList<>();
        String q = query();
        for (Family f : wiki.families()) {
            if (cat > 0 && !CATS[cat].equals(f.cat())) {
                continue;
            }
            if (q.isEmpty()) {
                String key = f.items().keySet().iterator().next();
                rows.add(new Entry(key, f.items().size() == 1 ? index.getDisplayName(key) : f.title(), f.items().size()));
                continue;
            }
            for (String key : f.items().keySet()) {
                String name = index.getDisplayName(key);
                if ((name + " " + f.title()).toLowerCase(Locale.ROOT).contains(q)) {
                    rows.add(new Entry(key, name, 1));
                }
            }
        }
        return rows;
    }

    private void drawItems() {
        Rect b = body();
        choices(new Rect(b.x(), b.y(), b.w(), 15), CATS, cat, i -> {
            cat = i;
            list.pos = 0;
            rows = null;
            if (!rows().isEmpty()) {
                selected = rows().get(0).key();
                detail.pos = 0;
            }
        });
        int lw = b.w() * 42 / 100;
        filter(new Rect(b.x(), b.y() + 18, lw, 15), t("Search {0} items", wiki.itemCount()));

        Rect view = new Rect(b.x(), b.y() + 36, lw, b.h() - 36);
        List<Entry> shown = rows();
        boolean searching = !query().isEmpty();
        Family current = wiki.familyOf(selected);
        if (reveal) {
            reveal = false;
            for (int i = 0; i < shown.size(); i++) {
                if (wiki.familyOf(shown.get(i).key()) == current) {
                    list.pos = Math.max(0, i * ROW - view.h() / 2 + ROW);
                    list.content = Math.max(list.content, shown.size() * ROW);
                    break;
                }
            }
        }
        int y = begin(list, view);
        int x = innerX(view);
        int w = innerW(view);
        for (Entry e : shown) {
            if (visible(y, ROW)) {
                boolean sel = searching ? e.key().equals(selected) : wiki.familyOf(e.key()) == current;
                row(new Rect(x, y, w, ROW - 2), e.name(), sel, btn -> {
                    selected = e.key();
                    detail.pos = 0;
                });
                icon(e.key(), x + 2, y + 1);
                String count = e.count() > 1 ? "x" + e.count() : "";
                int cw = this.font.width(count);
                sayFit(e.name(), x + 22, y + 5, w - 26 - (cw > 0 ? cw + 3 : 0), sel ? p.accentText() : p.textPrimary());
                say(count, x + w - cw - 3, y + 5, p.textMuted());
            }
            y += ROW;
        }
        if (shown.isEmpty()) {
            y = wrap("No item found.", x, y, w, p.textMuted());
        }
        end(list, y);
        drawDetail(current, new Rect(b.x() + lw + 4, b.y() + 18, b.w() - lw - 4, b.h() - 18));
    }

    private void drawDetail(Family f, Rect view) {
        int y = begin(detail, view);
        int x = innerX(view);
        int w = innerW(view);
        recipeSlot(selected, x, y);
        String variant = f.items().get(selected);
        int nameEnd = wrap(index.getDisplayName(selected), x + 24, y + (variant.isEmpty() ? 5 : 0), w - 24, p.accentText());
        if (!variant.isEmpty()) {
            nameEnd = wrap(variant, x + 24, nameEnd + 1, w - 24, p.textMuted());
        }
        y = Math.max(nameEnd, y + 20) + 4;
        y = wrap(f.what(), x, y, w, p.textPrimary()) + 5;

        PonderScene scene = PonderScenes.forItem(selected);
        if (scene != null) {
            button(new Rect(x, y, w, 15), "Ponder", p.okColor(), b -> ponder(scene), "Watch how it works", scene.title());
            y += 18;
        }
        int bw = f.more().isEmpty() ? w : (w - 4) / 2;
        button(new Rect(x, y, bw, 15), "Recipe", p.okColor(), b -> openRecipe(selected, false), "Show how to craft it");
        if (!f.more().isEmpty()) {
            button(new Rect(x + bw + 4, y, bw, 15), "modes".equals(f.more()) ? "Modes" : "Autocraft", p.infoText(),
                    b -> openPage(f.more()), "Read more in the other tab");
        }
        y += 21;

        y = bullets("How to use", f.how(), x, y, w);
        y = bullets("Good to know", f.know(), x, y, w);
        if (f.items().size() > 1) {
            y = section(t("All {0} versions", f.items().size()), x, y, w);
            for (Map.Entry<String, String> v : f.items().entrySet()) {
                int h = v.getValue().isEmpty() ? ROW : 26;
                if (visible(y, h)) {
                    String key = v.getKey();
                    if (card(new Rect(x, y, w, h - 2), key, index.getDisplayName(key), v.getValue(), b -> {
                        if (b == 1) {
                            openRecipe(key, false);
                        } else {
                            selected = key;
                            detail.pos = 0;
                        }
                    })) {
                        tip(index.getDisplayName(key), v.getValue().isEmpty() ? new String[]{"Click: select", "Right-click: show recipe"}
                                : new String[]{v.getValue(), "Click: select", "Right-click: show recipe"});
                    }
                }
                y += h;
            }
        }
        end(detail, y + 3);
    }

    private int bullets(String title, List<String> texts, int x, int y, int w) {
        if (texts.isEmpty()) {
            return y;
        }
        y = section(title, x, y, w);
        for (String text : texts) {
            g.fill(x + 1, y + 3, x + 4, y + 6, p.infoText());
            y = wrap(text, x + 9, y, w - 9, p.textPrimary()) + 3;
        }
        return y + 4;
    }
}
