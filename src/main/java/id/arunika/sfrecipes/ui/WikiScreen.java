package id.arunika.sfrecipes.ui;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.WikiText;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.RecipeViewerScreen.ViewRequest;
import id.arunika.sfrecipes.ui.ViewerTheme.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import static id.arunika.sfrecipes.data.WikiText.t;
import static id.arunika.sfrecipes.data.WikiText.tr;

/**
 * [wiki-dasar] Dasar bersama wiki GCE, Cultivation, dan Tinker: bingkai, tab, kotak cari, area gulir, dan
 * potongan isi (judul bagian, langkah, kartu, catatan). Area klik dicatat saat digambar (lihat {@link #hits}),
 * jadi posisi klik tidak pernah berbeda dari yang terlihat.
 * [wiki-bahasa] Fungsi teks di sini menerjemahkan sendiri lewat {@link WikiText}; kalimat berisian memakai WikiText.t.
 * Label area klik tetap Inggris di semua bahasa.
 */
abstract class WikiScreen extends Screen {
    protected static final int LINE = 10;
    private static final int PAD = 5;
    private static final int BAR = 7;

    /** Label tombol dan baris juga dipakai uji klien untuk menemukan yang harus diklik. */
    protected record Hit(Rect area, String label, IntConsumer click) {
    }

    /** Satu area gulir. Tinggi isinya diketahui sesudah digambar. */
    protected static final class Scroll {
        int pos;
        int content;
        Rect view = new Rect(0, 0, 0, 0);

        int max() {
            return Math.max(0, content - view.h());
        }

        void clamp() {
            pos = Math.max(0, Math.min(pos, max()));
        }
    }

    protected final Screen returnScreen;
    protected final RecipeIndex index;
    protected final SlimefunStackFactory stackFactory;
    protected final ViewerConfig config;
    protected ItemPanelsRenderer panels;
    protected EditBox filterBox;

    protected int tab;
    protected int boxX;
    protected int boxY;
    protected int boxW;
    protected int boxH;

    // Hanya berlaku selama satu kali gambar
    protected GuiGraphicsExtractor g;
    protected Palette p;
    protected int mx;
    protected int my;
    private Rect clip;
    private List<Component> tip;
    private boolean filterShown;
    private final List<Hit> hits = new ArrayList<>();
    private final List<Scroll> scrolls = new ArrayList<>();
    private Scroll dragging;

    protected WikiScreen(String title, Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory) {
        super(Component.literal(title));
        this.returnScreen = returnScreen;
        this.index = index;
        this.stackFactory = stackFactory;
        this.config = SlimefunRecipeViewerClient.CONFIG;
        applyLanguage();
    }

    private void applyLanguage() {
        WikiText.setIndonesian(WikiText.wantsIndonesian(config.wikiLanguage,
                net.minecraft.client.Minecraft.getInstance().options.languageCode));
    }

    private void switchLanguage() {
        config.wikiLanguage = WikiText.isIndonesian() ? "en" : "id";
        config.saveDefault();
        applyLanguage();
        filterChanged();
    }

    protected abstract String iconKey();

    protected abstract String[] tabs();

    protected abstract String hint();

    protected String heading() {
        return this.title.getString();
    }

    /** [ponder] Layar lebar: tanpa daftar item di samping, tanpa tab, dan tanpa kotak cari. */
    protected boolean wide() {
        return false;
    }

    protected abstract void drawTab();

    protected abstract void panelItemClicked(String key, boolean rightClick);

    /** Kotak cari berubah: kembalikan daftar ke atas. */
    protected void filterChanged() {
    }

    // ---- bingkai ----

    @Override
    protected void init() {
        applyLanguage(); // bahasa game bisa berganti selagi layar ini menunggu di belakang
        this.panels = new ItemPanelsRenderer(this.minecraft, index, stackFactory, this.font);
        this.addWidget(this.panels.getSearchBox());
        String typed = filterBox != null ? filterBox.getValue() : "";
        this.filterBox = new EditBox(this.font, 0, 0, 120, 14, Component.literal("Search")) {
            @Override
            public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
                return null;
            }
        };
        this.filterBox.setBordered(false);
        this.filterBox.setMaxLength(48);
        this.filterBox.setValue(typed);
        this.filterBox.setFocused(false);
        this.filterBox.setResponder(q -> filterChanged());
        this.addWidget(this.filterBox);

        // Sisakan sekitar 117 piksel di tiap sisi untuk daftar item
        this.boxW = wide() ? Math.min(720, this.width - 12)
                : Math.max(306, Math.min(460, Math.max(Math.min(390, this.width - 24), this.width - 234)));
        this.boxH = wide() ? Math.min(440, this.height - 10) : Math.max(204, Math.min(330, this.height - 24));
        this.boxX = (this.width - this.boxW) / 2;
        this.boxY = (this.height - this.boxH) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
        g = graphics;
        p = panels.resolvePalette();
        mx = mouseX;
        my = mouseY;
        clip = null;
        tip = null;
        filterShown = false;
        hits.clear();
        scrolls.clear();

        g.fill(0, 0, this.width, this.height, config.transparentOverlay ? 0x44000000 : 0x77000000);
        if (!wide()) {
            panels.render(g, this.font, this.width, this.height, boxX, boxX + boxW, mouseX, mouseY, tickDelta);
        }
        ItemPanelsRenderer.drawPanelBox(g, p, new Rect(boxX, boxY, boxW, boxH), new Rect(boxX + 4, boxY + 4, boxW - 8, 19));

        button(new Rect(boxX + 6, boxY + 6, 16, 14), "<-", p.textPrimary(), b -> onClose(), "Back");
        button(new Rect(boxX + boxW - 21, boxY + 6, 14, 14), "x", p.textPrimary(), b -> onClose(), "Close");
        // [wiki-bahasa] tombolnya bertuliskan bahasa tujuan
        button(new Rect(boxX + boxW - 79, boxY + 6, 55, 14), WikiText.isIndonesian() ? "English" : "Indonesia", p.infoText(),
                b -> switchLanguage(), WikiText.isIndonesian() ? "Read this wiki in English" : "Baca wiki ini dalam bahasa Indonesia");
        icon(iconKey(), boxX + 26, boxY + 5);
        sayFit(heading(), boxX + 46, boxY + 9, boxW - 130, p.accentText());

        String[] names = tabs();
        int tabW = (boxW - 12 - 3 * (names.length - 1)) / Math.max(1, names.length);
        for (int i = 0; i < names.length; i++) {
            int at = i;
            Rect r = new Rect(boxX + 6 + i * (tabW + 3), boxY + 26, tabW, 16);
            MinecraftGuiDraw.drawModeTab(g, this.font, p, r, tr(names[i]), tab == i, over(r));
            hits.add(new Hit(r, "tab:" + names[i], b -> openTab(at)));
        }

        drawTab();
        filterBox.visible = filterShown;
        filterBox.active = filterShown;
        if (filterShown) {
            filterBox.extractRenderState(g, mouseX, mouseY, tickDelta);
        }
        sayFit(hint(), boxX + 7, boxY + boxH - 12, boxW - 14, p.hintColor());

        String panelItem = wide() ? null : panels.getHoveredKey(mouseX, mouseY);
        if (panelItem != null) {
            panels.renderItemTooltip(g, this.font, stack(panelItem), panelItem, mouseX, mouseY);
        } else if (tip != null) {
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component c : tip) {
                lines.addAll(this.font.split(c, 230));
            }
            g.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }

    protected void openTab(int at) {
        if (tab != at) {
            tab = at;
            filterBox.setValue("");
        }
        blurFilter();
    }

    protected Rect body() {
        return new Rect(boxX + 6, boxY + 46, boxW - 12, boxH - 61);
    }

    /** Layar cukup tinggi untuk keterangan tambahan. */
    protected boolean roomy() {
        return body().h() >= 190;
    }

    // ---- teks ----

    protected void say(String text, int x, int y, int color) {
        g.text(this.font, tr(text), x, y, color, p.textShadow());
    }

    protected String fit(String english, int w) {
        String text = tr(english);
        return this.font.width(text) <= w ? text
                : this.font.plainSubstrByWidth(text, Math.max(0, w - this.font.width("..."))).stripTrailing() + "...";
    }

    /** Satu baris. Kalau tidak muat, diberi "..." dan teks lengkapnya muncul saat ditunjuk. */
    protected void sayFit(String english, int x, int y, int w, int color) {
        String text = tr(english);
        String shown = fit(text, w);
        say(shown, x, y, color);
        if (!shown.equals(text) && over(new Rect(x, y - 1, w, LINE))) {
            tipIfNone(text);
        }
    }

    protected int wrap(String text, int x, int y, int w, int color) {
        for (FormattedCharSequence line : this.font.split(Component.literal(tr(text)), Math.max(40, w))) {
            g.text(this.font, line, x, y, color, p.textShadow());
            y += LINE;
        }
        return y;
    }

    protected int lines(String text, int w) {
        return this.font.split(Component.literal(tr(text)), Math.max(40, w)).size();
    }

    // ---- tunjuk dan klik ----

    protected boolean over(Rect r) {
        return r.contains(mx, my) && (clip == null || clip.contains(mx, my));
    }

    protected void tip(String title, String... more) {
        tip = new ArrayList<>();
        tip.add(Component.literal(tr(title)).withStyle(ChatFormatting.YELLOW));
        for (String line : more) {
            boolean action = line.startsWith("Click") || line.startsWith("Right-click") || line.startsWith("Klik");
            tip.add(Component.literal(tr(line)).withStyle(action
                    ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }
    }

    private void tipIfNone(String text) {
        if (tip == null) {
            tip = List.of(Component.literal(text));
        }
    }

    protected void hit(Rect r, String label, IntConsumer click) {
        if (clip == null) {
            hits.add(new Hit(r, label, click));
            return;
        }
        int top = Math.max(r.y(), clip.y());
        int bottom = Math.min(r.y() + r.h(), clip.y() + clip.h());
        if (bottom > top) {
            hits.add(new Hit(new Rect(r.x(), top, r.w(), bottom - top), label, click));
        }
    }

    protected void button(Rect r, String label, int color, IntConsumer click, String... help) {
        boolean hov = over(r);
        MinecraftGuiDraw.drawButton(g, this.font, p, r, tr(label), color, hov ? mx : -1, hov ? my : -1, false);
        hit(r, label, click);
        if (hov && help.length > 0) {
            tip(help[0], java.util.Arrays.copyOfRange(help, 1, help.length));
        }
    }

    protected void choice(Rect r, String label, boolean active, Runnable click) {
        boolean hov = over(r);
        MinecraftGuiDraw.drawPill(g, this.font, p, r, tr(label), active, hov,
                active ? p.tabActiveBg() : (hov ? p.buttonHoverBg() : p.buttonBg()),
                active ? p.selectedBorder() : p.panelBorder(),
                active ? p.accentText() : p.textPrimary());
        hit(r, label, b -> click.run());
    }

    /** Sederet pilihan selebar area. */
    protected void choices(Rect area, String[] labels, int active, IntConsumer pick) {
        int w = (area.w() - 2 * (labels.length - 1)) / labels.length;
        for (int i = 0; i < labels.length; i++) {
            int at = i;
            int x = area.x() + i * (w + 2);
            choice(new Rect(x, area.y(), i == labels.length - 1 ? area.x() + area.w() - x : w, area.h()),
                    labels[i], active == i, () -> pick.accept(at));
        }
    }

    /** Latar baris yang bisa diklik; true kalau sedang ditunjuk. */
    protected boolean row(Rect r, String label, boolean selected, IntConsumer click) {
        boolean hov = over(r);
        MinecraftGuiDraw.drawCard(g, p, r, selected ? p.selectedBg() : (hov ? p.slotHoverBg() : p.slotBg()),
                selected || hov ? p.selectedBorder() : p.slotBorder(), selected || hov);
        hit(r, "row:" + label, click);
        return hov;
    }

    // ---- area gulir ----

    /** Mulai area gulir; hasilnya y isi pertama. Akhiri dengan {@link #end}. */
    protected int begin(Scroll s, Rect view) {
        MinecraftGuiDraw.drawInsetPanel(g, p, view, p.headerBg(), p.panelBorder());
        s.view = view;
        scrolls.add(s);
        clip = view;
        g.enableScissor(view.x() + 1, view.y() + 1, view.x() + view.w() - 1, view.y() + view.h() - 1);
        return view.y() + PAD - s.pos;
    }

    protected int innerX(Rect view) {
        return view.x() + PAD;
    }

    protected int innerW(Rect view) {
        return view.w() - PAD * 2 - BAR;
    }

    /** Baris di luar area tidak perlu digambar. */
    protected boolean visible(int y, int h) {
        return clip == null || (y + h > clip.y() && y < clip.y() + clip.h());
    }

    protected void end(Scroll s, int bottom) {
        s.content = bottom + s.pos - s.view.y() + 2;
        s.clamp();
        g.disableScissor();
        clip = null;
        if (s.max() > 0) {
            Rect t = track(s);
            int th = thumb(s);
            int ty = t.y() + (t.h() - th) * s.pos / s.max();
            g.fill(t.x(), t.y(), t.x() + t.w(), t.y() + t.h(), p.tabInactiveBg());
            g.fill(t.x(), ty, t.x() + t.w(), ty + th, s == dragging || t.contains(mx, my) ? p.selectedBorder() : p.textMuted());
        }
    }

    private static Rect track(Scroll s) {
        return new Rect(s.view.x() + s.view.w() - 7, s.view.y() + 2, 5, s.view.h() - 4);
    }

    private static int thumb(Scroll s) {
        return Math.max(14, track(s).h() * s.view.h() / Math.max(1, s.content));
    }

    private void dragTo(double y) {
        Rect t = track(dragging);
        int th = thumb(dragging);
        dragging.pos = (int) Math.round((y - t.y() - th / 2.0) * dragging.max() / Math.max(1, t.h() - th));
        dragging.clamp();
    }

    // ---- potongan isi ----

    protected ItemStack stack(String key) {
        return key.startsWith("minecraft:") ? stackFactory.getStackForVanilla(key, 1) : stackFactory.getStackForSlimefun(key, 1);
    }

    protected void icon(String key, int x, int y) {
        g.fakeItem(stack(key), x, y);
    }

    /** Pita judul bagian. */
    protected int section(String title, int x, int y, int w) {
        g.fill(x, y, x + w, y + 13, p.infoBg());
        g.fill(x, y, x + 2, y + 13, p.infoText());
        sayFit(title, x + 6, y + 3, w - 8, p.infoText());
        return y + 18;
    }

    /** Kotak catatan. */
    protected int note(String text, int x, int y, int w) {
        int h = lines(text, w - 12) * LINE + 6;
        g.fill(x, y, x + w, y + h, p.selectedBg());
        g.fill(x, y, x + 2, y + h, p.selectedBorder());
        wrap(text, x + 7, y + 4, w - 12, p.textPrimary());
        return y + h + 6;
    }

    /** Slot item; diklik membuka resepnya. */
    protected void recipeSlot(String key, int x, int y) {
        Rect r = new Rect(x, y, 18, 18);
        MinecraftGuiDraw.drawItemSlot(g, p, r, over(r), false, false);
        icon(key, x + 1, y + 1);
        hit(r, "item:" + key, b -> openRecipe(key, b == 1));
        if (over(r)) {
            tip(index.getDisplayName(key), "Click: show recipe");
        }
    }

    /** Langkah bernomor (nomor 0 = tanpa nomor) dengan gambar alatnya. */
    protected int step(int no, String key, String title, String text, int x, int y, int w) {
        recipeSlot(key, x, y);
        sayFit((no > 0 ? no + ". " : "") + tr(title), x + 24, y, w - 24, p.accentText());
        return Math.max(wrap(text, x + 24, y + 11, w - 24, p.textPrimary()), y + 19) + 5;
    }

    /** Nama di kiri, keterangan yang dibungkus di kanan. */
    protected int fact(String name, String text, int nameW, int x, int y, int w) {
        say(name, x, y, p.textMuted());
        return wrap(text, x + nameW, y, w - nameW, p.textPrimary()) + 1;
    }

    /** Kartu dua baris: gambar, nama, keterangan. */
    protected boolean card(Rect r, String key, String name, String sub, IntConsumer click) {
        boolean hov = row(r, name, false, click);
        icon(key, r.x() + 3, r.y() + (r.h() - 16) / 2);
        if (sub.isEmpty()) {
            sayFit(name, r.x() + 23, r.y() + (r.h() - 8) / 2, r.w() - 26, p.accentText());
        } else {
            sayFit(name, r.x() + 23, r.y() + 3, r.w() - 26, p.accentText());
            sayFit(sub, r.x() + 23, r.y() + 13, r.w() - 26, p.textPrimary());
        }
        return hov;
    }

    // ---- halaman bacaan ----

    /** Item di halaman bacaan diklik. */
    protected void readItem(String key) {
        openRecipe(key, false);
    }

    /** Satu halaman bacaan: tiap blok berisi jenisnya lalu teksnya. Hasilnya y di bawah blok terakhir. */
    protected int blocks(List<List<String>> page, int x, int y, int w) {
        int nameW = Math.min(92, w / 3);
        boolean first = true;
        for (List<String> b : page) {
            y = switch (b.get(0)) {
                case "section" -> section(b.get(1), x, first ? y : y + 5, w);
                case "text" -> wrap(b.get(1), x, y, w, p.textPrimary()) + 3;
                case "note" -> note(b.get(1), x, y + 2, w);
                case "fact" -> fact(b.get(1), b.get(2), nameW, x, y, w) + 2;
                case "step" -> itemBlock(b.get(2), b.get(1) + ". " + tr(b.get(3)), b.get(4), x, y, w);
                case "pick" -> itemBlock(b.get(1), b.get(2), b.get(3), x, y, w);
                case "mode" -> mode(b, x, y, w);
                case "range" -> range(b.get(1), b.get(2), Integer.parseInt(b.get(3)), Integer.parseInt(b.get(4)), x, y, w);
                default -> throw new IllegalStateException("Unknown block " + b.get(0));
            };
            first = false;
        }
        return y;
    }

    /** Gambar item di kiri; diklik membuka penjelasannya. */
    private int itemBlock(String key, String title, String text, int x, int y, int w) {
        Rect r = new Rect(x, y, 18, 18);
        MinecraftGuiDraw.drawItemSlot(g, p, r, over(r), false, false);
        icon(key, x + 1, y + 1);
        hit(r, "read:" + key, b -> readItem(key));
        if (over(r)) {
            tip(index.getDisplayName(key), "Click: read more");
        }
        sayFit(title, x + 24, y, w - 24, p.accentText());
        return Math.max(wrap(text, x + 24, y + 11, w - 24, p.textPrimary()), y + 19) + 5;
    }

    /** [wiki-energi-kargo] Dua bagian jaringan dengan {@code count} blok bernomor di antaranya; lebih dari {@code max} terputus. */
    private int range(String from, String to, int count, int max, int x, int y, int w) {
        boolean ok = count <= max;
        int color = ok ? p.okColor() : p.dangerText();
        int cell = Math.min(16, (w - 40) / count);
        int end = x + 20 + count * cell;
        recipeSlot(from, x, y);
        for (int i = 0; i < count; i++) {
            int cx = x + 19 + i * cell;
            g.fill(cx, y + 2, cx + cell - 1, y + 16, p.slotBg());
            g.outline(cx, y + 2, cell - 1, 14, color);
            String no = String.valueOf(i + 1);
            say(no, cx + (cell - 1 - this.font.width(no)) / 2 + 1, y + 5, p.textPrimary());
        }
        recipeSlot(to, end, y);
        String text = t(ok ? "{0} blocks: connected" : "{0} blocks: too far", count);
        int room = x + w - end - 24;
        if (this.font.width(text) <= room) {
            say(text, end + 24, y + 5, color);
            return y + 23;
        }
        say(text, x, y + 21, color);
        return y + 34;
    }

    private int mode(List<String> b, int x, int y, int w) {
        say(b.get(1), x, y, p.accentText());
        y += 11;
        y = fact("Push", b.get(2), 50, x + 6, y, w - 6);
        y = fact("Grab", b.get(3), 50, x + 6, y, w - 6);
        return fact("Good for", b.get(4), 50, x + 6, y, w - 6) + 5;
    }

    protected int bullets(String title, List<String> texts, int x, int y, int w) {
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

    /** Kotak cari selebar area, dengan tombol hapus. */
    protected void filter(Rect area, String placeholder) {
        Rect field = new Rect(area.x(), area.y(), area.w() - 17, area.h());
        filterShown = true;
        MinecraftGuiDraw.drawSearchField(g, p, field, filterBox.isFocused(), false);
        boolean darkField = p.minecraftNative();
        filterBox.setX(field.x() + 4);
        filterBox.setY(field.y() + 4);
        filterBox.setWidth(field.w() - 8);
        filterBox.setHeight(12);
        filterBox.setTextColor(darkField ? 0xFFF3F4F6 : p.textPrimary());
        filterBox.setTextShadow(darkField || p.textShadow());
        if (filterBox.getValue().isEmpty() && !filterBox.isFocused()) {
            g.text(this.font, fit(placeholder, field.w() - 10), field.x() + 4, field.y() + 4,
                    darkField ? 0xFFB6BCC6 : p.textMuted(), darkField || p.textShadow());
        }
        button(new Rect(area.x() + area.w() - 15, area.y(), 15, area.h()), "x", p.textPrimary(), b -> filterBox.setValue(""), "Clear search");
    }

    protected String query() {
        return filterBox == null ? "" : filterBox.getValue().trim().toLowerCase(java.util.Locale.ROOT);
    }

    protected void openRecipe(String key, boolean uses) {
        this.minecraft.gui.setScreen(new RecipeViewerScreen(this, index, stackFactory, new ViewRequest(key, uses)));
    }

    // ---- masukan ----

    private void blurFilter() {
        filterBox.setFocused(false);
        if (this.getFocused() == filterBox) {
            this.setFocused(null);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (!wide() && panels.handleMouseClick(event, this, this::panelItemClicked,
                () -> this.minecraft.gui.setScreen(new ViewerConfigScreen(this)),
                () -> this.minecraft.gui.setScreen(new CraftPlannerScreen(this, index, stackFactory, null, 1)))) {
            blurFilter();
            return true;
        }
        double x = event.x();
        double y = event.y();
        if (filterShown && x >= filterBox.getX() - 4 && x < filterBox.getX() + filterBox.getWidth() + 4
                && y >= filterBox.getY() - 4 && y < filterBox.getY() + 12) {
            this.setFocused(filterBox);
            filterBox.setFocused(true);
            panels.getSearchBox().setFocused(false);
            filterBox.mouseClicked(event, false);
            return true;
        }
        blurFilter();
        for (Scroll s : scrolls) {
            if (s.max() > 0 && track(s).contains(x, y)) {
                dragging = s;
                dragTo(y);
                return true;
            }
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.area().contains(x, y)) {
                h.click().accept(event.button());
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging != null) {
            dragTo(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!wide() && panels.handleMouseScroll(x, y, scrollY)) {
            return true;
        }
        for (Scroll s : scrolls) {
            if (s.view.contains(x, y)) {
                s.pos -= (int) (scrollY * 20);
                s.clamp();
                return true;
            }
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (filterBox.isFocused()) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                blurFilter();
            } else {
                filterBox.keyPressed(event);
            }
            return true;
        }
        if (!wide() && panels.handleKeyPressed(event, this)) {
            return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_BACKSPACE) {
            onClose();
            return true;
        }
        boolean uses = SlimefunRecipeViewerClient.isShowUsesKey(event);
        boolean bookmark = SlimefunRecipeViewerClient.isBookmarkKey(event);
        boolean plan = SlimefunRecipeViewerClient.isPlanItemKey(event);
        if (!wide() && (uses || bookmark || plan || SlimefunRecipeViewerClient.isShowRecipesKey(event))) {
            String hov = panels.getHoveredKey(this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow()),
                    this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow()));
            if (hov != null) {
                if (bookmark) {
                    config.toggleBookmark(hov);
                } else if (plan) {
                    this.minecraft.gui.setScreen(new CraftPlannerScreen(this, index, stackFactory, hov, 1, event.hasShiftDown()));
                } else {
                    openRecipe(hov, uses);
                }
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (filterBox.isFocused()) {
            return filterBox.charTyped(event);
        }
        return !wide() && panels.handleCharTyped(event, this) || super.charTyped(event);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.returnScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
