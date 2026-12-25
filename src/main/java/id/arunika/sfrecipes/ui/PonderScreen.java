package id.arunika.sfrecipes.ui;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.PonderScene;
import id.arunika.sfrecipes.data.PonderScene.Block;
import id.arunika.sfrecipes.data.PonderScene.Mood;
import id.arunika.sfrecipes.data.PonderScenes;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunNet;
import id.arunika.sfrecipes.mixin.GuiGraphicsExtractorInvoker;
import id.arunika.sfrecipes.render.PonderCamera;
import id.arunika.sfrecipes.render.PonderView;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static id.arunika.sfrecipes.data.WikiText.t;

/**
 * [ponder] Pemutar adegan 3D wiki Networks, meniru Ponder di mod Create: blok muncul satu per satu, barangnya mengalir,
 * dan setiap langkah dijelaskan satu kalimat di bawahnya. Naskahnya di {@link PonderScenes}, waktunya di
 * {@link PonderScene}, gambar 3D-nya di PonderRenderer; layar ini mengurus tombol, papan nama, dan garis penanda.
 */
public final class PonderScreen extends WikiScreen {
    private static final int LIST_W = 150;
    private static final int TOP = 30;
    private static final int YELLOW = 0xFFFFD23F;
    private static final int GREEN = 0xFF3FCB62;
    private static final int RED = 0xFFF0473E;
    private static final int BLUE = 0xFF4FA3FF;
    private static final int PLATE = 0xF01B1F27;
    private static final int PLATE_TEXT = 0xFFF7F8FA;
    private static final int PLATE_SUB = 0xFFFFD98A;

    /** Bentuk blok: keadaan dunia, atau kepala bertekstur. */
    private record Look(BlockState state, ItemStack head, float dx, float dy, float dz) {
        /** Kepala yang menempel di dinding bergeser ke dinding itu. */
        static Look onWall(BlockState state, ItemStack head, String what) {
            int i = what.indexOf("[wall=");
            Direction d = i < 0 ? null : Direction.byName(what.substring(i + 6, what.length() - 1));
            return d == null ? new Look(state, head, 0, 0, 0) : new Look(state, head, d.getStepX() / 4f, 0.25f, d.getStepZ() / 4f);
        }

    }

    private final Map<String, Look> looks = new HashMap<>();
    private final PonderCamera camera = new PonderCamera();
    private final Scroll list = new Scroll();
    /** Alas barang: cukup terang supaya kaca gelap seperti Network Pusher tetap kelihatan. */
    private static final int SLOT = 0xFF7D8694;
    private final List<Rect> plates = new ArrayList<>();
    private PonderScene scene;
    private float time;
    private boolean playing = true;
    private boolean listOpen;
    private long lastFrame;
    private Rect view = new Rect(0, 0, 0, 0);
    private Rect bar = new Rect(0, 0, 0, 0);
    private boolean turning;
    private boolean seeking;

    public PonderScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory, PonderScene scene) {
        super("Ponder", returnScreen, index, stackFactory);
        this.scene = scene;
    }

    // ---- bingkai wiki ----

    @Override
    protected boolean wide() {
        return true;
    }

    @Override
    protected String iconKey() {
        return scene.icon();
    }

    @Override
    protected String heading() {
        return scene.title();
    }

    @Override
    protected String[] tabs() {
        return new String[0];
    }

    @Override
    protected String hint() {
        return "Drag: turn. Scroll: zoom. Space: pause. Left and right arrow: step.";
    }

    @Override
    protected void panelItemClicked(String key, boolean rightClick) {
        openRecipe(key, rightClick);
    }

    @Override
    protected void drawTab() {
        advance();
        Rect b = new Rect(boxX + 6, boxY + 26, boxW - 12, boxH - 41);
        boolean side = b.w() >= 440;
        int left = side ? LIST_W + 4 : 0;
        int w = b.w() - left;
        int x = b.x() + left;

        int textLines = 2;
        for (PonderScene.Step s : scene.steps()) {
            textLines = Math.max(textLines, lines(s.text(), w - 16));
        }
        int controlsY = b.y() + b.h() - 16;
        int captionH = textLines * LINE + 20;
        Rect caption = new Rect(x, controlsY - 4 - captionH, w, captionH);
        view = new Rect(x, b.y(), w, caption.y() - 4 - b.y());

        if (side || listOpen) {
            drawList(side ? new Rect(b.x(), b.y(), LIST_W, b.h()) : view);
        }
        if (side || !listOpen) {
            drawScene();
        }
        drawCaption(caption);
        drawControls(new Rect(x, controlsY, w, 16), side);
    }

    private void advance() {
        long now = System.nanoTime();
        float ticks = Math.min(4, (now - lastFrame) / 50_000_000f);
        lastFrame = now;
        if (playing && !seeking) {
            time += ticks;
            if (time >= scene.length()) {
                time = scene.length();
                playing = false;
            }
        }
    }

    public void open(PonderScene next) {
        scene = next;
        time = 0;
        playing = true;
        listOpen = false;
        camera.reset();
    }

    private void seek(float to) {
        time = Math.max(0, Math.min(scene.length(), to));
    }

    private void togglePlay() {
        if (time >= scene.length()) {
            time = 0;
        }
        playing = !playing;
    }

    /** Ke awal langkah sebelumnya, atau ke awal langkah ini kalau sudah berjalan lebih dari sedetik. */
    private void stepBy(int by) {
        int at = scene.stepAt(time);
        if (by > 0) {
            seek(at + 1 < scene.steps().size() ? scene.steps().get(at + 1).span().from() : scene.length());
        } else {
            boolean restart = time - scene.steps().get(at).span().from() > 20;
            seek(scene.steps().get(restart ? at : Math.max(0, at - 1)).span().from());
        }
    }

    private PonderScene nextScene() {
        List<PonderScene> all = PonderScenes.group(scene);
        return all.get((all.indexOf(scene) + 1) % all.size());
    }

    // ---- bagian layar ----

    private void drawList(Rect area) {
        int y = begin(list, area);
        int x = innerX(area);
        int w = innerW(area);
        for (PonderScene s : PonderScenes.group(scene)) {
            if (visible(y, 26)) {
                Rect r = new Rect(x, y, w, 24);
                card(r, s.icon(), s.title(), s.about(), b -> open(s));
                if (s == scene) {
                    g.outline(r.x(), r.y(), r.w(), r.h(), p.selectedBorder());
                }
            }
            y += 26;
        }
        end(list, y);
    }

    private void drawCaption(Rect r) {
        MinecraftGuiDraw.drawInsetPanel(g, p, r, p.headerBg(), p.panelBorder());
        int at = scene.stepAt(time);
        say(t("Step {0} of {1}", at + 1, scene.steps().size()), r.x() + 8, r.y() + 5, p.textMuted());
        wrap(scene.steps().get(at).text(), r.x() + 8, r.y() + 16, r.w() - 16, p.textPrimary());
    }

    private void drawControls(Rect r, boolean side) {
        int x = r.x();
        button(new Rect(x, r.y(), 16, r.h()), "<", p.textPrimary(), b -> stepBy(-1), "Previous step");
        String play = playing ? "Pause" : time >= scene.length() ? "Replay" : "Play";
        button(new Rect(x + 18, r.y(), 44, r.h()), play, p.okColor(), b -> togglePlay(), "Space does the same");
        button(new Rect(x + 64, r.y(), 16, r.h()), ">", p.textPrimary(), b -> stepBy(1), "Next step");
        int from = x + 84;
        if (!side) {
            button(new Rect(from, r.y(), 42, r.h()), listOpen ? "Scene" : "List", p.infoText(), b -> listOpen = !listOpen,
                    listOpen ? "Back to the scene" : "Show all scenes");
            from += 46;
        }
        int nextW = 74;
        PonderScene next = nextScene();
        Rect nextR = new Rect(r.x() + r.w() - nextW, r.y(), nextW, r.h());
        button(nextR, "Next scene", p.accentText(), b -> open(next), next.title());
        if (time >= scene.length()) {
            g.outline(nextR.x() - 1, nextR.y() - 1, nextR.w() + 2, nextR.h() + 2, p.selectedBorder());
        }

        bar = new Rect(from, r.y() + 4, nextR.x() - 6 - from, 8);
        g.fill(bar.x(), bar.y(), bar.x() + bar.w(), bar.y() + bar.h(), p.tabInactiveBg());
        g.fill(bar.x(), bar.y(), bar.x() + Math.round(bar.w() * time / scene.length()), bar.y() + bar.h(), p.selectedBorder());
        for (PonderScene.Step s : scene.steps()) {
            int sx = bar.x() + Math.round(bar.w() * s.span().from() / scene.length());
            g.fill(sx, bar.y() - 2, sx + 1, bar.y() + bar.h() + 2, p.textMuted());
        }
        hit(new Rect(bar.x(), r.y(), bar.w(), r.h()), "timeline", b -> {
            seeking = true;
            seekTo(mx);
        });
    }

    private void seekTo(double x) {
        seek((float) ((x - bar.x()) / Math.max(1, bar.w())) * scene.length());
    }

    // ---- adegan ----

    private void drawScene() {
        MinecraftGuiDraw.drawInsetPanel(g, p, view, p.headerBg(), p.panelBorder());
        Rect in = new Rect(view.x() + 1, view.y() + 1, view.w() - 2, view.h() - 2);
        g.fillGradient(in.x(), in.y(), in.x() + in.w(), in.y() + in.h(), 0xFF39465C, 0xFF1C222E);
        int[] bounds = scene.bounds();
        camera.frame(bounds, in.x(), in.y(), in.w(), in.h(), Math.min(TOP, in.h() / 6));

        List<PonderView.Solid> solids = new ArrayList<>();
        for (int x = bounds[0] - PonderCamera.FLOOR; x < bounds[3] + PonderCamera.FLOOR; x++) {
            for (int z = bounds[2] - PonderCamera.FLOOR; z < bounds[5] + PonderCamera.FLOOR; z++) {
                String tile = (x + z & 1) == 0 ? "minecraft:white_carpet" : "minecraft:light_gray_carpet";
                solids.add(new PonderView.Solid(look(tile).state(), null, x, -1 / 16f, z, 1));
            }
        }
        for (Block b : scene.blocks()) {
            float k = b.presence(time);
            if (k > 0) {
                Look look = look(b.what());
                solids.add(new PonderView.Solid(look.state(), look.head(), b.x() + look.dx(), b.y() + look.dy() + (1 - k) * 0.8f,
                        b.z() + look.dz(), k));
            }
        }
        List<PonderView.Loose> loose = new ArrayList<>();
        for (PonderScene.Moving m : scene.moving(time)) {
            loose.add(new PonderView.Loose(stack(m.item()), m.x(), m.y(), m.z(), 0.6f));
        }
        ((GuiGraphicsExtractorInvoker) g).sfrecipes$guiRenderState().addPicturesInPictureState(PonderView.of(solids, loose,
                camera, in.x(), in.y(), in.w(), in.h()));

        g.enableScissor(in.x(), in.y(), in.x() + in.w(), in.y() + in.h());
        wires();
        for (PonderScene.Mark m : scene.marks()) {
            if (m.span().at(time)) {
                outline(m);
            }
        }
        for (PonderScene.Arrow a : scene.arrows()) {
            if (a.span().at(time)) {
                arrow(a);
            }
        }
        plates.clear();
        for (PonderScene.Count c : scene.counts()) {
            if (c.span().at(time)) {
                count(c);
            }
        }
        for (PonderScene.Slots s : scene.slots()) {
            if (s.span().at(time)) {
                slotPlate(s, in);
            }
        }
        for (PonderScene.Click c : scene.clicks()) {
            if (c.span().at(time)) {
                clickPlate(c, in);
            }
        }
        for (PonderScene.Tag tag : scene.tags()) {
            if (tag.span().at(time)) {
                tagPlate(tag, in);
            }
        }
        g.disableScissor();

        Block hovered = hoveredBlock();
        if (hovered != null) {
            tip(index.getDisplayName(hovered.key()), "R: recipe. U: uses.");
        }
    }

    private Block hoveredBlock() {
        if (turning || listOpen || !view.contains(mx, my) || plates.stream().anyMatch(r -> r.contains(mx, my))) {
            return null;
        }
        Block best = null;
        float near = Float.NEGATIVE_INFINITY;
        for (Block b : scene.blocks()) {
            if (b.span().at(time) && camera.covers(b.x(), b.y(), b.z(), mx, my)) {
                float z = camera.project(b.x() + 0.5f, b.y() + 0.5f, b.z() + 0.5f).z;
                if (z > near) {
                    near = z;
                    best = b;
                }
            }
        }
        return best;
    }

    private Look look(String what) {
        return looks.computeIfAbsent(what, k -> {
            int bracket = k.indexOf('[');
            String key = bracket < 0 ? k : k.substring(0, bracket);
            String base = key.startsWith("minecraft:") ? key : index.getItem(key).base();
            BlockState state = BuiltInRegistries.BLOCK.getValue(Identifier.parse(base)).defaultBlockState();
            if ("minecraft:player_head".equals(base)) {
                // tanpa nama: dengan nama, pack memilih ikon datarnya dan bukan kepala 3D
                ItemStack head = new ItemStack(Items.PLAYER_HEAD);
                head.set(DataComponents.PROFILE, stack(key).get(DataComponents.PROFILE));
                return Look.onWall(state, head, k);
            }
            if (bracket >= 0) {
                for (String pair : k.substring(bracket + 1, k.length() - 1).split(",")) {
                    String[] kv = pair.split("=");
                    state = with(state, state.getBlock().getStateDefinition().getProperty(kv[0]), kv[1]);
                }
            }
            return new Look(state, null, 0, 0, 0);
        });
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return property == null ? state : property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    // ---- penanda 2D di atas adegan ----

    /** Garis setebal {@code size} piksel GUI di antara dua titik layar. */
    private void line(float x1, float y1, float x2, float y2, float size, int color) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.1f) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x1, y1);
        g.pose().rotate((float) Math.atan2(dy, dx));
        g.pose().scale(len / 100, size / 10);
        g.fill(0, -5, 100, 5, color);
        g.pose().popMatrix();
    }

    /** [wiki-energi-kargo] Garis sambungan jaringan, dengan titik yang berjalan dari pusatnya ke luar. */
    private void wires() {
        if (scene.network() == null) {
            return;
        }
        int color = scene.network() == SlimefunNet.Kind.ENERGY ? YELLOW : BLUE;
        // sambungan baru muncul sesudah bloknya mendarat
        for (SlimefunNet.Line l : SlimefunNet.lines(scene, time)) {
            float age = time - Math.max(l.from().span().from(), l.to().span().from()) - PonderScene.DROP;
            if (age <= 0) {
                continue;
            }
            Vector3f a = middle(l.from());
            Vector3f b = middle(l.to());
            float k = Math.min(1, age / 8);
            float x = a.x + (b.x - a.x) * k;
            float y = a.y + (b.y - a.y) * k;
            line(a.x, a.y, x, y, 3, 0xC0101318);
            line(a.x, a.y, x, y, 1.4f, color);
            if (k == 1) {
                float len = Math.max(1, (float) Math.hypot(b.x - a.x, b.y - a.y));
                for (float at = time * 1.2f % 26; at < len; at += 26) {
                    int px = Math.round(a.x + (b.x - a.x) * at / len);
                    int py = Math.round(a.y + (b.y - a.y) * at / len);
                    g.fill(px - 1, py - 1, px + 2, py + 2, PLATE_TEXT);
                }
            }
        }
    }

    private Vector3f middle(Block b) {
        Look look = look(b.what());
        return camera.project(b.x() + 0.5f + look.dx(), b.y() + 0.5f, b.z() + 0.5f + look.dz());
    }

    /** Nomor blok di antara dua bagian: hijau selama masih terjangkau, merah kalau kejauhan. */
    private void count(PonderScene.Count c) {
        int[][] cells = c.between();
        boolean ok = cells.length <= scene.network().range;
        int shown = Math.min(cells.length, 1 + (int) ((time - c.span().from()) / 6));
        for (int i = 0; i < cells.length; i++) {
            Vector3f at = camera.project(cells[i][0] + 0.5f, cells[i][1] + 0.5f, cells[i][2] + 0.5f);
            String no = String.valueOf(i + 1);
            int w = this.font.width(no) + 6;
            int x = Math.round(at.x - w / 2f);
            int y = Math.round(at.y) - 6;
            plates.add(new Rect(x, y, w, 12)); // papan nama menghindari nomor, juga yang belum muncul
            if (i >= shown) {
                continue;
            }
            g.fill(x, y, x + w, y + 12, PLATE);
            g.outline(x, y, w, 12, ok ? GREEN : RED);
            plateText(no, x + 3, y + 2, PLATE_TEXT);
        }
    }

    private static int moodColor(Mood mood) {
        return switch (mood) {
            case GOOD -> GREEN;
            case BAD -> RED;
            case FOCUS -> YELLOW;
        };
    }

    private void outline(PonderScene.Mark m) {
        float age = time - m.span().from();
        // berdenyut pelan, supaya mata tertarik ke sana
        int alpha = (int) (Math.min(1, age / 6) * (200 + 55 * Math.sin(age / 4)));
        int color = moodColor(m.mood()) & 0xFFFFFF | alpha << 24;
        for (Vector3f[] q : camera.visibleFaces(m.x(), m.y(), m.z())) {
            for (int i = 0; i < 4; i++) {
                Vector3f a = q[i];
                Vector3f b = q[(i + 1) % 4];
                line(a.x, a.y, b.x, b.y, 1.6f, color);
            }
        }
    }

    private void arrow(PonderScene.Arrow a) {
        float k = Math.min(1, (time - a.span().from()) / 10);
        Vector3f from = camera.project(a.a()[0] + 0.5f, a.a()[1] + 0.5f, a.a()[2] + 0.5f);
        Vector3f to = camera.project(a.b()[0] + 0.5f, a.b()[1] + 0.5f, a.b()[2] + 0.5f);
        float x = from.x + (to.x - from.x) * k;
        float y = from.y + (to.y - from.y) * k;
        double angle = Math.atan2(to.y - from.y, to.x - from.x);
        for (int pass = 0; pass < 2; pass++) {
            float size = pass == 0 ? 4 : 2;
            int color = pass == 0 ? 0xFF101318 : YELLOW;
            line(from.x, from.y, x, y, size, color);
            for (int side = -1; side <= 1; side += 2) {
                double back = angle + Math.PI + side * 0.6;
                line(x, y, x + (float) Math.cos(back) * 8, y + (float) Math.sin(back) * 8, size, color);
            }
        }
    }

    /** Cari tempat untuk papan di atas blok, tanpa menutupi papan lain, lalu gambar tangkainya. */
    private Rect plate(int x, int y, int z, int w, int h, Rect in) {
        Vector3f at = camera.project(x + 0.5f, y + 1, z + 0.5f);
        int px = Math.max(in.x() + 3, Math.min(in.x() + in.w() - w - 3, Math.round(at.x - w / 2f)));
        int py = Math.max(in.y() + 3, Math.min(in.y() + in.h() - h - 3, Math.round(at.y) - 9 - h));
        Rect r = new Rect(px, py, w, h);
        for (int i = 0; i < 12 && touches(r); i++) {
            int up = r.y() - 6;
            r = up >= in.y() + 3 ? new Rect(r.x(), up, w, h)
                    // atasnya habis: geser ke samping, menjauhi tengah
                    : new Rect(Math.max(in.x() + 3, Math.min(in.x() + in.w() - w - 3, r.x() + (at.x > in.x() + in.w() / 2f ? 14 : -14))),
                    r.y(), w, h);
        }
        // tangkainya berhenti di papan lain yang ada di bawahnya, tidak melintas di atasnya
        float end = at.y;
        for (Rect o : plates) {
            if (o.y() >= r.y() + h && at.x >= o.x() && at.x <= o.x() + o.w()) {
                end = Math.min(end, o.y());
            }
        }
        plates.add(r);
        if (end > r.y() + h) {
            line(at.x, r.y() + h, at.x, end, 1, PLATE);
        }
        g.fill(r.x(), r.y(), r.x() + w, r.y() + h, PLATE);
        g.outline(r.x(), r.y(), w, h, 0xFF000000);
        return r;
    }

    private boolean touches(Rect r) {
        return plates.stream().anyMatch(o -> r.x() < o.x() + o.w() + 2 && o.x() < r.x() + r.w() + 2
                && r.y() < o.y() + o.h() + 2 && o.y() < r.y() + r.h() + 2);
    }

    private void plateText(String text, int x, int y, int color) {
        g.text(this.font, text, x, y, color, false);
    }

    private void tagPlate(PonderScene.Tag tag, Rect in) {
        String name = (tag.text().isEmpty() ? "" : tag.text() + ". ") + index.getDisplayName(tag.item());
        Rect r = plate(tag.x(), tag.y(), tag.z(), this.font.width(name) + 27, 20, in);
        g.fill(r.x() + 2, r.y() + 2, r.x() + 20, r.y() + 18, SLOT);
        icon(tag.item(), r.x() + 3, r.y() + 2);
        plateText(name, r.x() + 22, r.y() + 6, PLATE_TEXT);
    }

    private void clickPlate(PonderScene.Click c, Rect in) {
        String what = fit(c.right() ? "Right-click" : "Left-click", 200);
        String text = fit(c.text(), 200);
        Rect r = plate(c.x(), c.y(), c.z(), Math.max(this.font.width(what), this.font.width(text)) + 24, 25, in);
        // gambar mouse, tombol yang dipakai berwarna
        int x = r.x() + 5;
        int y = r.y() + 5;
        g.fill(x, y, x + 11, y + 15, PLATE_TEXT);
        g.fill(x + 1, y + 1, x + 10, y + 14, PLATE);
        g.fill(x + 1, y + 6, x + 10, y + 7, PLATE_TEXT);
        g.fill(x + 5, y + 1, x + 6, y + 6, PLATE_TEXT);
        int press = x + (c.right() ? 6 : 1);
        g.fill(press, y + 1, press + 4, y + 6, (int) ((time - c.span().from()) / 8) % 2 == 0 ? YELLOW : PLATE);
        plateText(what, r.x() + 20, r.y() + 4, PLATE_SUB);
        plateText(text, r.x() + 20, r.y() + 14, PLATE_TEXT);
    }

    /** Papan di kanan semua blok yang sedang ada, dengan garis dari bloknya. */
    private Rect sidePlate(PonderScene.Slots s, int w, int h, Rect in) {
        float right = 0;
        for (PonderScene.Block b : scene.blocks()) {
            if (b.span().at(time)) {
                for (int i = 0; i < 4; i++) {
                    right = Math.max(right, camera.project(b.x() + (i & 1), b.y() + 0.5f, b.z() + (i >> 1)).x);
                }
            }
        }
        Vector3f at = camera.project(s.x() + 0.5f, s.y() + 0.5f, s.z() + 1);
        int px = Math.max(in.x() + 3, Math.min(in.x() + in.w() - w - 3, Math.round(right) + 14));
        int py = Math.max(in.y() + 3, Math.min(in.y() + in.h() - h - 3, Math.round(at.y) - h / 2));
        Rect r = new Rect(px, py, w, h);
        plates.add(r);
        line(at.x, at.y, px, at.y, 1, PLATE_TEXT);
        g.fill(px, py, px + w, py + h, PLATE);
        g.outline(px, py, w, h, 0xFF000000);
        return r;
    }

    private void slotPlate(PonderScene.Slots s, Rect in) {
        String title = fit(s.title(), 220);
        int rows = (s.items().size() + s.columns() - 1) / s.columns();
        int gridW = s.columns() * 18;
        int w = Math.max(gridW, this.font.width(title)) + 8;
        int h = rows * 18 + 17;
        Rect r = s.side() ? sidePlate(s, w, h, in) : plate(s.x(), s.y(), s.z(), w, h, in);
        plateText(title, r.x() + 4, r.y() + 4, PLATE_SUB);
        for (int i = 0; i < s.items().size(); i++) {
            String slot = s.items().get(i);
            int x = r.x() + 4 + i % s.columns() * 18;
            int y = r.y() + 14 + i / s.columns() * 18;
            boolean bad = PonderScene.slotBad(slot);
            g.fill(x, y, x + 17, y + 17, bad ? RED : 0xFFA9B1BD);
            g.fill(x + 1, y + 1, x + 16, y + 16, bad ? 0xFF6B2A2A : SLOT);
            String key = PonderScene.slotKey(slot);
            if (key.isEmpty()) {
                continue;
            }
            ItemStack shown = stack(key);
            g.fakeItem(shown, x, y);
            int count = PonderScene.slotCount(slot);
            if (count > 1) {
                g.itemDecorations(this.font, shown, x, y, String.valueOf(count));
            }
        }
    }

    // ---- masukan ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (super.mouseClicked(event, isDoubleClick)) {
            return true;
        }
        if (view.contains(event.x(), event.y()) && !listOpen) {
            turning = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (seeking) {
            seekTo(event.x());
            return true;
        }
        if (turning) {
            camera.drag((float) dx, (float) dy);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        turning = false;
        seeking = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (view.contains(x, y) && !listOpen) {
            camera.zoom((float) scrollY);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_SPACE) {
            togglePlay();
            return true;
        }
        if (event.key() == InputConstants.KEY_LEFT || event.key() == InputConstants.KEY_RIGHT) {
            stepBy(event.key() == InputConstants.KEY_RIGHT ? 1 : -1);
            return true;
        }
        if (this.minecraft.options.keyInventory.matches(event)) {
            onClose();
            return true;
        }
        boolean uses = SlimefunRecipeViewerClient.isShowUsesKey(event);
        if (uses || SlimefunRecipeViewerClient.isShowRecipesKey(event)) {
            Block b = hoveredBlock();
            if (b != null) {
                openRecipe(b.key(), uses);
            }
            return true;
        }
        return super.keyPressed(event);
    }
}
