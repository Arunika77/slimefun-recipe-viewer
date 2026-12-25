package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.data.PonderScene;
import id.arunika.sfrecipes.data.PonderScenes;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import id.arunika.sfrecipes.data.SlimefunNet;
import id.arunika.sfrecipes.data.SlimefunWiki;
import id.arunika.sfrecipes.data.SlimefunWiki.Machine;
import id.arunika.sfrecipes.data.WikiText;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;

/** [wiki-slimefun] Wiki pemula Slimefun: langkah awal, cara menyusun mesin dasar, dan arti pesan yang sering muncul. */
public final class SlimefunWikiScreen extends WikiScreen {
    private static final int START = 0;
    private static final int MACHINES = 1;
    private static final int ENERGY = 2;
    private static final int CARGO = 3;
    private static final int HELP = 4;
    private static final int PONDER = 5;
    private static final int ROW = 20;
    /** Satu blok di gambar susunan mesin. */
    private static final int CELL = 20;

    private final Scroll[] pages = {new Scroll(), null, new Scroll(), new Scroll(), new Scroll(), new Scroll()};
    private final Scroll list = new Scroll();
    private final Scroll detail = new Scroll();
    private Machine selected = SlimefunWiki.machines().get(0);
    private boolean reveal;

    public SlimefunWikiScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory, String initialItemKey) {
        super("Slimefun Wiki", returnScreen, index, stackFactory);
        if (SlimefunWiki.machine(initialItemKey) != null) {
            tab = MACHINES;
            select(initialItemKey);
        } else if (SlimefunWiki.network(initialItemKey) != null) {
            tab = networkTab(initialItemKey);
        }
    }

    private static int networkTab(String key) {
        return SlimefunWiki.network(key) == SlimefunNet.Kind.ENERGY ? ENERGY : CARGO;
    }

    @Override
    protected String iconKey() {
        return "ENHANCED_CRAFTING_TABLE";
    }

    @Override
    protected String[] tabs() {
        return new String[]{"Start", "Machines", "Energy", "Cargo", "Help", "Ponder"};
    }

    @Override
    protected String hint() {
        return switch (tab) {
            case PONDER -> "Click a scene to watch it.";
            case MACHINES -> "Pick a machine on the left. The picture shows how to build it.";
            default -> "Scroll to read. Click any item to read more about it.";
        };
    }

    @Override
    protected void drawTab() {
        switch (tab) {
            case START -> page("start", "sf_table", "Ponder: watch how to build your first machine");
            case HELP -> page("help", "sf_mistakes", "Ponder: watch the common mistakes");
            case ENERGY -> page("energy", "en_start", "Ponder: first power", "en_range", "Ponder: 6 blocks", "en_chain", "Ponder: go further");
            case CARGO -> page("cargo", "cg_start", "Ponder: first items", "cg_range", "Ponder: 5 blocks", "cg_channel", "Ponder: channels",
                    "cg_machine", "Ponder: feed a machine");
            case PONDER -> drawPonder();
            default -> drawMachines();
        }
    }

    @Override
    protected void panelItemClicked(String key, boolean rightClick) {
        if (rightClick) {
            openRecipe(key, true);
        } else {
            readItem(key);
        }
    }

    private void select(String key) {
        selected = SlimefunWiki.machine(key);
        detail.pos = 0;
        reveal = true;
    }

    /** Mesin dasar dan bagian jaringan membuka penjelasannya, item lain membuka resepnya. */
    @Override
    protected void readItem(String key) {
        if (SlimefunWiki.machine(key) != null) {
            openTab(MACHINES);
            select(key);
        } else if (SlimefunWiki.network(key) != null && networkTab(key) != tab) {
            openTab(networkTab(key));
        } else {
            openRecipe(key, false);
        }
    }

    private void ponder(PonderScene scene) {
        this.minecraft.gui.setScreen(new PonderScreen(this, index, stackFactory, scene));
    }

    /** {@code scenes}: id adegan dan tulisan tombolnya, bergantian. */
    private void page(String name, String... scenes) {
        Rect view = body();
        Scroll scroll = pages[tab];
        int y = begin(scroll, view);
        int x = innerX(view);
        int w = innerW(view);
        int columns = Math.min(2, scenes.length / 2);
        for (int i = 0; i < scenes.length / 2; i++) {
            String id = scenes[i * 2];
            PonderScene scene = PonderScenes.slimefun().stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
            // tombol terakhir yang sendirian di barisnya selebar halaman
            boolean alone = columns == 1 || i % 2 == 0 && i == scenes.length / 2 - 1;
            int bw = alone ? w : (w - 4) / 2;
            button(new Rect(i % columns == 0 ? x : x + w - bw, y, bw, 17), scenes[i * 2 + 1], p.okColor(), b -> ponder(scene), "Short 3D scenes, step by step");
            if (alone || i % 2 == 1) {
                y += 19;
            }
        }
        y = blocks(SlimefunWiki.page(name), x, y + 3, w);
        end(scroll, y);
    }

    private void drawPonder() {
        Rect view = body();
        int y = begin(pages[PONDER], view);
        int x = innerX(view);
        int w = innerW(view);
        y = wrap("Short 3D scenes that show how to build and use each machine. New to Slimefun? Start with the first one.", x, y, w, p.textPrimary()) + 4;
        for (PonderScene s : PonderScenes.slimefun()) {
            card(new Rect(x, y, w, 24), s.icon(), s.title(), s.about(), b -> ponder(s));
            y += 26;
        }
        end(pages[PONDER], y);
    }

    // ---- mesin dasar ----

    private void drawMachines() {
        Rect b = body();
        int lw = b.w() * 38 / 100;
        List<Machine> all = SlimefunWiki.machines();
        Rect view = new Rect(b.x(), b.y(), lw, b.h());
        if (reveal) {
            reveal = false;
            list.pos = Math.max(0, all.indexOf(selected) * ROW - view.h() / 2 + ROW);
            list.content = Math.max(list.content, all.size() * ROW);
        }
        int y = begin(list, view);
        int x = innerX(view);
        int w = innerW(view);
        for (Machine m : all) {
            if (visible(y, ROW)) {
                String name = index.getDisplayName(m.key());
                row(new Rect(x, y, w, ROW - 2), name, m == selected, btn -> {
                    selected = m;
                    detail.pos = 0;
                });
                icon(m.key(), x + 2, y + 1);
                sayFit(name, x + 22, y + 5, w - 26, m == selected ? p.accentText() : p.textPrimary());
            }
            y += ROW;
        }
        end(list, y);
        drawDetail(selected, new Rect(b.x() + lw + 4, b.y(), b.w() - lw - 4, b.h()));
    }

    private void drawDetail(Machine m, Rect view) {
        int y = begin(detail, view);
        int x = innerX(view);
        int w = innerW(view);
        recipeSlot(m.key(), x, y);
        y = Math.max(wrap(index.getDisplayName(m.key()), x + 24, y + 5, w - 24, p.accentText()), y + 20) + 4;
        y = wrap(m.what(), x, y, w, p.textPrimary()) + 5;

        PonderScene scene = m.scene();
        // mesin multiblock tidak punya resep; yang berguna adalah daftar barang yang dibuat di sana
        boolean built = m.click() >= 0;
        boolean list = !built || !index.getUsesFor(m.key()).isEmpty();
        int bw = scene == null || !list ? w : (w - 4) / 2;
        if (scene != null) {
            button(new Rect(x, y, bw, 15), "Ponder", p.okColor(), b -> ponder(scene), "Watch how it works", scene.title());
        }
        if (list) {
            button(new Rect(x + w - bw, y, bw, 15), built ? "Items made here" : "Recipe", p.infoText(), b -> openRecipe(m.key(), built),
                    built ? "Show the recipes that use this machine" : "Show how to craft it");
        }
        y += 21;

        RecipeDef layout = SlimefunWiki.layout(index.getRecipesFor(m.key()));
        if (layout != null) {
            y = section("How to build it", x, y, w);
            y = drawLayout(m, layout.grid(), x, y, w) + 4;
        }
        y = bullets("How to use", m.how(), x, y, w);
        y = bullets("Good to know", m.know(), x, y, w);
        end(detail, y + 3);
    }

    /** Susunan mesin dilihat dari depan. Petak yang diklik diberi bingkai hijau, daftar bloknya di sebelah kanan. */
    private int drawLayout(Machine m, List<SlotIngredient> grid, int x, int y, int w) {
        int minC = 2;
        int maxC = 0;
        int minR = 2;
        int maxR = 0;
        for (int i = 0; i < 9; i++) {
            if (grid.get(i) != null) {
                minC = Math.min(minC, i % 3);
                maxC = Math.max(maxC, i % 3);
                minR = Math.min(minR, i / 3);
                maxR = Math.max(maxR, i / 3);
            }
        }
        int gw = CELL * (maxC - minC + 1);
        for (int i = 0; i < 9; i++) {
            SlotIngredient block = grid.get(i);
            if (block == null) {
                continue;
            }
            Rect r = new Rect(x + (i % 3 - minC) * CELL, y + (i / 3 - minR) * CELL, CELL, CELL);
            MinecraftGuiDraw.drawItemSlot(g, p, r, over(r), false, false);
            icon(block.id(), r.x() + 2, r.y() + 2);
            if (i == m.click()) {
                g.outline(r.x(), r.y(), r.w(), r.h(), p.okColor());
                g.outline(r.x() + 1, r.y() + 1, r.w() - 2, r.h() - 2, p.okColor());
            }
            if (over(r)) {
                tip(blockName(block), i == m.click() ? new String[]{"Right-click this block to use the machine"} : new String[0]);
            }
        }
        int tx = x + gw + 8;
        int tw = w - gw - 8;
        int ty = y;
        // dari baris atas ke bawah, supaya sejajar dengan gambarnya
        for (int row = minR; row <= maxR; row++) {
            StringBuilder names = new StringBuilder();
            for (int c = 0; c < 3; c++) {
                SlotIngredient block = grid.get(row * 3 + c);
                if (block != null) {
                    names.append(names.isEmpty() ? "" : ", ").append(blockName(block));
                }
            }
            int end = wrap(names.toString(), tx, ty + (lines(names.toString(), tw) == 1 ? 6 : 0), tw, p.textPrimary());
            ty = Math.max(ty + CELL, end + 2);
        }
        y = Math.max(ty, y + CELL * (maxR - minR + 1)) + 3;
        return wrap("Seen from the front. Right-click the block with the green frame to use the machine.", x, y, w, p.textMuted()) + 3;
    }

    private String blockName(SlotIngredient block) {
        return "minecraft:flint_and_steel".equals(block.id()) ? WikiText.tr("Fire (use Flint and Steel)")
                : index.getDisplayName(block.id());
    }
}
