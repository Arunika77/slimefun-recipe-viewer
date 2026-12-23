package id.arunika.sfrecipes.e2e;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.NetworksWiki;
import id.arunika.sfrecipes.ui.CraftPlannerScreen;
import id.arunika.sfrecipes.ui.CultivationBreedingWikiScreen;
import id.arunika.sfrecipes.ui.GceGeneticsWikiScreen;
import id.arunika.sfrecipes.ui.NetworksWikiScreen;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.RecipeViewerScreen;
import id.arunika.sfrecipes.ui.SlimeTinkerWikiScreen;
import id.arunika.sfrecipes.ui.ViewerConfigScreen;
import id.arunika.sfrecipes.ui.ViewerTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * [e2e-wiki] Mode SFR_E2E=wiki: membuka semua tab wiki GCE, Cultivation, Tinker, dan Networks, mengklik isinya lewat area klik
 * yang benar-benar digambar di jendela kecil. Mode "wikifoto" memotret tiap tab di jendela besar dan di ketiga tema.
 */
final class WikiE2e {
    private static final Logger LOG = LoggerFactory.getLogger("automake-e2e");
    private static final int GAP = 4;
    private final List<Runnable> steps = new ArrayList<>();
    private Minecraft mc;
    private boolean world;
    private int ticks;
    private int pass;
    private int fail;

    void tick(Minecraft client) {
        mc = client;
        if (!world) {
            if (mc.gui.overlay() == null && ++ticks == 60) {
                mc.createWorldOpenFlows().createFreshLevel("uji-planner", new LevelSettings("uji-planner", GameType.CREATIVE,
                        LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1, false, false), WorldPresets::createTestWorldDimensions, null);
            }
            world = mc.player != null;
            if (world) {
                ticks = 0;
                script();
            }
            return;
        }
        if (++ticks < 40 || ticks % GAP != 0) {
            return;
        }
        if (steps.isEmpty()) {
            LOG.info("[e2e] HASIL pass={} fail={}", pass, fail);
            mc.stop();
            return;
        }
        try {
            steps.remove(0).run();
        } catch (RuntimeException e) {
            check(false, "langkah melempar galat: " + e);
        }
    }

    private void script() {
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        cfg.plannerHudVisible = false;
        cfg.theme = ViewerTheme.VANILLA;
        steps.add(this::unhover);
        if (!"wikifoto".equals(System.getenv("SFR_E2E"))) {
            size(854, 480);
            photos("kecil");
            gce();
            cultivation();
            tinker();
            networks();
            return;
        }
        size(1872, 1080);
        photos("besar");
        for (ViewerTheme theme : ViewerTheme.values()) {
            if (theme != ViewerTheme.VANILLA && theme != ViewerTheme.AUTO) {
                steps.add(() -> cfg.theme = theme);
                photos(theme.name().toLowerCase(java.util.Locale.ROOT));
            }
        }
        steps.add(() -> cfg.theme = ViewerTheme.VANILLA);
    }

    private void size(int w, int h) {
        steps.add(() -> mc.getWindow().setWindowed(w, h));
        steps.add(() -> { });
        steps.add(() -> { });
    }

    private void photos(String name) {
        steps.add(() -> open(0, null));
        tabs(name + "_gce", "Guide", "Chickens", "Breeding");
        steps.add(() -> open(1, null));
        tabs(name + "_cult", "Guide", "Plants", "Breeding");
        steps.add(() -> open(2, null));
        tabs(name + "_tinker", "Guide", "Builder", "Effects", "Materials");
        steps.add(() -> click("Modifiers", 0));
        steps.add(() -> shot(prefix() + name + "_tinker_modifiers"));
        steps.add(() -> open(3, null));
        tabs(name + "_ntw", "Start", "Items", "Modes", "Autocraft");
        steps.add(() -> mc.gui.setScreen(new ViewerConfigScreen(null)));
        steps.add(() -> { });
        steps.add(() -> shot(prefix() + name + "_pengaturan"));
    }

    private void tabs(String name, String... tabs) {
        for (String t : tabs) {
            steps.add(() -> click("tab:" + t, 0));
            steps.add(this::unhover);
            steps.add(() -> shot(prefix() + name + "_" + t.toLowerCase(java.util.Locale.ROOT)));
        }
    }

    /** uji_planner.py menghapus foto lama menurut awalan mode. */
    private static String prefix() {
        return System.getenv("SFR_E2E") + "_";
    }

    private void gce() {
        steps.add(() -> open(0, null));
        steps.add(() -> wheel(-6));
        steps.add(() -> shot("wiki_kecil_gce_guide2"));
        steps.add(() -> wheel(-60));
        steps.add(() -> shot("wiki_kecil_gce_guide3"));
        steps.add(() -> wheel(60));
        steps.add(() -> wheel(-5));
        steps.add(() -> click("row:b", 0)); // kartu gen pertama
        steps.add(() -> check(num("tab") == 1, "kartu gen di Guide membuka tab Chickens"));
        steps.add(() -> type("diam"));
        steps.add(() -> {
            check(labels("row:Diamond") > 0, "cari ayam 'diam' menemukan Diamond");
            click("row:Diamond", 0);
        });
        steps.add(() -> shot("wiki_kecil_gce_diamond"));
        steps.add(() -> click("+", 0));
        steps.add(() -> check(num("tab") == 2, "klik pasangan induk membuka tab Breeding"));
        steps.add(() -> {
            int before = array("p1", 0);
            click("gene:1:0", 0);
            check(array("p1", 0) != before, "klik gen mengubah induk 1");
        });
        steps.add(() -> click("Breed the chicks", 0));
        steps.add(() -> {
            check(java.util.Arrays.equals((int[]) get("p1"), (int[]) get("p2")), "Breed the chicks membuat kedua induk sama");
            shot("wiki_kecil_gce_anak");
        });
        steps.add(() -> click("Reset", 0));
        steps.add(() -> open(0, "GCE_NETHERITE_CHICKEN_ICON"));
        steps.add(() -> check(num("tab") == 1, "membuka wiki dari item ayam langsung ke tab Chickens"));
        steps.add(() -> hover("row:"));
        steps.add(() -> { });
        steps.add(() -> shot("wiki_kecil_gce_tunjuk"));
        steps.add(() -> unhover());
    }

    private void cultivation() {
        steps.add(() -> open(1, null));
        steps.add(() -> wheel(-9));
        steps.add(() -> shot("wiki_kecil_cult_guide2"));
        steps.add(() -> wheel(-60));
        steps.add(() -> shot("wiki_kecil_cult_guide3"));
        steps.add(() -> click("tab:Plants", 0));
        steps.add(() -> type("diamond"));
        steps.add(() -> click("row:Diamond", 0));
        steps.add(() -> {
            scrollTo("detail", 9999);
        });
        steps.add(() -> shot("wiki_kecil_cult_rantai"));
        steps.add(() -> scrollTo("detail", 0));
        steps.add(() -> click("+", 0));
        steps.add(() -> check(num("tab") == 2, "klik pasangan tanaman membuka tab Breeding"));
        steps.add(() -> click("Max stats", 0));
        steps.add(() -> {
            check(String.valueOf(get("s1")).contains("10") && String.valueOf(get("s2")).contains("10"), "Max stats mengisi 10");
            click("-", 0);
        });
        steps.add(() -> check(String.valueOf(get("s1")).contains("9"), "tombol - menurunkan level induk 1: " + get("s1")));
        steps.add(() -> click("Copy parent 1", 0));
        steps.add(() -> {
            check(get("p1").equals(get("p2")), "Copy parent 1 menyamakan kedua induk");
            shot("wiki_kecil_cult_salin");
        });
        steps.add(() -> open(1, "CLT_PLANT_DIAMOND"));
        steps.add(() -> check(num("tab") == 1, "membuka wiki dari item tanaman langsung ke tab Plants"));
    }

    private void tinker() {
        steps.add(() -> open(2, null));
        steps.add(() -> wheel(-7));
        steps.add(() -> shot("wiki_kecil_tinker_guide2"));
        steps.add(() -> wheel(-60));
        steps.add(() -> shot("wiki_kecil_tinker_guide3"));
        steps.add(() -> click("tab:Effects", 0));
        steps.add(() -> type("haste"));
        steps.add(() -> {
            check(labels("row:") > 0, "cari efek 'haste' ada hasilnya");
            shot("wiki_kecil_tinker_haste");
        });
        steps.add(() -> scrollTo("effectInfo", 9999));
        steps.add(() -> click("Use in Builder", 0));
        steps.add(() -> check(num("tab") == 1, "Use in Builder membuka tab Builder"));
        steps.add(() -> click("Armor", 0));
        steps.add(() -> shot("wiki_kecil_tinker_armor"));
        steps.add(() -> click("tab:Materials", 0));
        steps.add(() -> click("Use", 0));
        steps.add(() -> check(num("tab") == 1, "tombol Use di Materials membuka tab Builder"));
        steps.add(() -> click("item:", "material:", 0));
        steps.add(() -> check(mc.gui.screen() instanceof RecipeViewerScreen, "klik gambar bahan membuka resep"));
        steps.add(() -> open(2, null));
        steps.add(() -> click("tab:Builder", 0));
        steps.add(() -> click("Send materials to Planner", 0));
        steps.add(() -> {
            check(mc.gui.screen() instanceof CraftPlannerScreen, "bahan rakitan terkirim ke Planner");
            check(PlannerState.getTargets(SlimefunRecipeViewerClient.CONFIG).size() == 2, "dua bahan jadi target (Warped Roots vanilla): "
                    + PlannerState.getTargets(SlimefunRecipeViewerClient.CONFIG).keySet());
            PlannerState.clearPlan(SlimefunRecipeViewerClient.CONFIG, true);
        });
    }

    private void networks() {
        for (String t : List.of("Start", "Modes", "Autocraft")) {
            steps.add(() -> open(3, null));
            steps.add(() -> click("tab:" + t, 0));
            for (int i = 2; i <= 6; i++) {
                String name = "wiki_kecil_ntw_" + t.toLowerCase(java.util.Locale.ROOT) + i;
                steps.add(() -> wheel(-10));
                steps.add(() -> shot(name));
            }
        }
        steps.add(() -> open(3, null));
        steps.add(() -> click("read:", 0));
        steps.add(() -> check(num("tab") == 1 && "NTW_CONTROLLER".equals(get("selected")), "gambar item di Start membuka tab Items"));
        steps.add(() -> type("drawer vii"));
        steps.add(() -> {
            check(labels("row:Network Drawer VII") > 0, "cari 'drawer vii' menemukan Network Drawer VII");
            click("row:Network Drawer VII", 0);
        });
        steps.add(() -> {
            check("NTW_EXPANSION_CARGO_STORAGE_UNIT_7".equals(get("selected")), "item yang dipilih: " + get("selected"));
            shot("wiki_kecil_ntw_drawer");
        });
        steps.add(() -> scrollTo("detail", 9999));
        steps.add(() -> { });
        steps.add(() -> shot("wiki_kecil_ntw_versi"));
        steps.add(() -> click("row:Network Drawer XIII", 0));
        steps.add(() -> check(String.valueOf(get("selected")).startsWith("NTW_EXPANSION_CARGO_STORAGE_UNIT_13"), "klik versi memilih item itu: " + get("selected")));
        for (String c : List.of("Basics", "Grids", "Storage", "Cells", "Move", "Craft", "Tools")) {
            steps.add(() -> open(3, null));
            steps.add(() -> click("tab:Items", 0));
            steps.add(() -> click(c, 0));
            steps.add(() -> check(labels("row:") > 0 && c.equals(NetworksWiki.get().familyOf((String) get("selected")).cat()),
                    "kategori " + c + " ada isinya dan item pertamanya terpilih"));
        }
        steps.add(() -> shot("wiki_kecil_ntw_tools"));
        steps.add(() -> open(3, "NTW_EXPANSION_ADVANCED_LINE_TRANSFER_PLUS"));
        steps.add(() -> check(num("tab") == 1, "membuka wiki dari item Networks langsung ke tab Items"));
        steps.add(() -> shot("wiki_kecil_ntw_line"));
        steps.add(() -> click("Modes", 0));
        steps.add(() -> check(num("tab") == 2, "tombol Modes membuka tab Modes"));
        steps.add(() -> open(3, "NTW_EXPANSION_ASSEMBLY_DRIVE"));
        steps.add(() -> { });
        steps.add(() -> click("Autocraft", 0));
        steps.add(() -> check(num("tab") == 3, "tombol Autocraft membuka tab Autocraft"));
        steps.add(() -> open(3, "NTW_EXPANSION_ASSEMBLY_DRIVE"));
        steps.add(() -> { });
        steps.add(() -> click("Recipe", 0));
        steps.add(() -> { });
        steps.add(() -> {
            check(mc.gui.screen() instanceof RecipeViewerScreen, "tombol Recipe membuka resep");
            shot("wiki_kecil_ntw_resep");
            Screen s = mc.gui.screen();
            Rect r = rect(s, "ntwWikiBtnRect");
            s.mouseClicked(new MouseButtonEvent(r.x() + 5, r.y() + 5, new MouseButtonInfo(0, 0)), false);
            check(mc.gui.screen() instanceof NetworksWikiScreen && "NTW_EXPANSION_ASSEMBLY_DRIVE".equals(get("selected")),
                    "tombol Wiki di halaman resep membuka item yang sama");
        });
    }

    private static Rect rect(Screen s, String method) {
        try {
            var m = s.getClass().getDeclaredMethod(method);
            m.setAccessible(true);
            return (Rect) m.invoke(s);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- alat ----

    private void open(int wiki, String item) {
        var index = SlimefunRecipeViewerClient.INDEX;
        var stacks = SlimefunRecipeViewerClient.STACK_FACTORY;
        Screen s = switch (wiki) {
            case 0 -> new GceGeneticsWikiScreen(null, index, stacks, item);
            case 1 -> new CultivationBreedingWikiScreen(null, index, stacks, item);
            case 2 -> new SlimeTinkerWikiScreen(null, index, stacks, item);
            default -> new NetworksWikiScreen(null, index, stacks, item);
        };
        mc.gui.setScreen(s);
    }

    private Object get(String name) {
        return get(mc.gui.screen(), name);
    }

    private static Object get(Object from, String name) {
        for (Class<?> c = from.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(from);
            } catch (NoSuchFieldException e) {
                // cari di kelas induk
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("tidak ada " + name + " di " + from.getClass());
    }

    private int num(String name) {
        return (int) get(name);
    }

    private int array(String name, int i) {
        return ((int[]) get(name))[i];
    }

    private Rect find(String... wanted) {
        for (Object hit : (List<?>) get("hits")) {
            String label = (String) get(hit, "label");
            for (String w : wanted) {
                boolean same = w.equals("+") ? label.startsWith("row:") && label.contains(" + ")
                        : (w.endsWith(":") || w.startsWith("row:") ? label.startsWith(w) : label.equals(w));
                if (same) {
                    return (Rect) get(hit, "area");
                }
            }
        }
        return null;
    }

    private int labels(String start) {
        return (int) ((List<?>) get("hits")).stream().filter(h -> ((String) get(h, "label")).startsWith(start)).count();
    }

    private void click(String label, int button) {
        click(label, label, button);
    }

    private void click(String label, String other, int button) {
        Rect r = find(label, other);
        check(r != null, "ada yang bisa diklik: " + label);
        if (r != null) {
            mc.gui.screen().mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0, new MouseButtonInfo(button, 0)), false);
        }
    }

    private void type(String text) {
        EditBox box = (EditBox) get("filterBox");
        mc.gui.screen().mouseClicked(new MouseButtonEvent(box.getX() + 4, box.getY() + 4, new MouseButtonInfo(0, 0)), false);
        for (char c : text.toCharArray()) {
            mc.gui.screen().charTyped(new CharacterEvent(c));
        }
        check(text.equals(box.getValue()), "ketikan masuk ke kotak cari: '" + box.getValue() + "'");
    }

    private void wheel(int clicks) {
        Screen s = mc.gui.screen();
        s.mouseScrolled(s.width / 2.0, s.height / 2.0, 0, clicks);
    }

    private void scrollTo(String scroll, int pos) {
        Object s = get(scroll);
        try {
            Field f = s.getClass().getDeclaredField("pos");
            f.setAccessible(true);
            f.setInt(s, pos);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void hover(String label) {
        Rect r = find(label);
        mouse((r.x() + 30.0) * mc.getWindow().getGuiScale(), (r.y() + 6.0) * mc.getWindow().getGuiScale());
    }

    private void unhover() {
        mouse(0, 0);
    }

    private void mouse(double x, double y) {
        try {
            Field fx = MouseHandler.class.getDeclaredField("xpos");
            Field fy = MouseHandler.class.getDeclaredField("ypos");
            fx.setAccessible(true);
            fy.setAccessible(true);
            fx.setDouble(mc.mouseHandler, x);
            fy.setDouble(mc.mouseHandler, y);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, m -> { });
    }

    private void check(boolean ok, String what) {
        if (ok) {
            pass++;
        } else {
            fail++;
        }
        LOG.info("[e2e] {} {}", ok ? "LULUS" : "GAGAL", what);
    }
}
