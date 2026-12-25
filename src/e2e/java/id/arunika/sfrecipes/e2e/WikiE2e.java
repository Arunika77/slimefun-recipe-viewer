package id.arunika.sfrecipes.e2e;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.NetworksWiki;
import id.arunika.sfrecipes.data.PonderScene;
import id.arunika.sfrecipes.data.PonderScenes;
import id.arunika.sfrecipes.data.SlimefunWiki;
import id.arunika.sfrecipes.data.WikiText;
import id.arunika.sfrecipes.ui.CraftPlannerScreen;
import id.arunika.sfrecipes.ui.CultivationBreedingWikiScreen;
import id.arunika.sfrecipes.ui.GceGeneticsWikiScreen;
import id.arunika.sfrecipes.ui.NetworksWikiScreen;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.PonderScreen;
import id.arunika.sfrecipes.ui.RecipeViewerScreen;
import id.arunika.sfrecipes.ui.SlimeTinkerWikiScreen;
import id.arunika.sfrecipes.ui.SlimefunWikiScreen;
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
 * Mode "wikiid" membuka semuanya dalam bahasa Indonesia dan mencatat teks yang tidak punya terjemahan.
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
        cfg.wikiLanguage = "auto";
        steps.add(this::unhover);
        if ("wikiid".equals(System.getenv("SFR_E2E"))) {
            size(854, 480);
            indonesian(cfg);
            return;
        }
        if ("ponder".equals(System.getenv("SFR_E2E"))) {
            ponder(cfg);
            return;
        }
        if ("wikiguide".equals(System.getenv("SFR_E2E"))) {
            size(854, 480);
            guide();
            return;
        }
        if (!"wikifoto".equals(System.getenv("SFR_E2E"))) {
            size(854, 480);
            photos("kecil");
            gce();
            cultivation();
            tinker();
            networks();
            slimefun();
            guide();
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

    /** [ponder] Memotret setiap langkah setiap adegan, lalu menguji tombol, daftar, dan tahan W di tooltip. */
    private void ponder(ViewerConfig cfg) {
        size(1280, 720); // skala GUI 2: seluas layar 1920x1080 dengan skala 3
        String film = System.getenv("SFR_PONDER_FILM");
        if (film != null) {
            film(cfg, film);
            return;
        }
        for (PonderScene s : PonderScenes.all()) {
            steps.add(() -> mc.gui.setScreen(new PonderScreen(null, SlimefunRecipeViewerClient.INDEX,
                    SlimefunRecipeViewerClient.STACK_FACTORY, s)));
            for (int i = 0; i < s.steps().size(); i++) {
                String name = String.format("ponder_%s_%02d", s.id(), i + 1);
                float at = s.steps().get(i).span().until() - 6;
                steps.add(() -> {
                    unhover();
                    set("playing", false);
                    set("time", at);
                });
                steps.add(() -> shot(name));
            }
        }
        size(854, 480);
        steps.add(() -> open(3, null));
        steps.add(() -> click("tab:Ponder", 0));
        steps.add(() -> shot("ponder_kecil_tab"));
        steps.add(() -> click("row:Big storage", 0));
        steps.add(() -> { });
        steps.add(() -> {
            check(mc.gui.screen() instanceof PonderScreen, "kartu di tab Ponder membuka adegan");
            check((float) get("time") > 0, "adegan langsung berjalan");
            click("Pause", 0);
            set("time", 0f);
        });
        steps.add(() -> click(">", 0));
        steps.add(() -> {
            PonderScene s = (PonderScene) get("scene");
            check((float) get("time") == s.steps().get(1).span().from(), "tombol > melompat ke langkah 2");
            shot("ponder_kecil_adegan");
            click("List", 0);
        });
        steps.add(() -> { });
        steps.add(() -> {
            shot("ponder_kecil_daftar");
            scrollTo("list", 9999);
        });
        steps.add(() -> { });
        steps.add(() -> click("row:Network power", 0));
        steps.add(() -> {
            check("power".equals(((PonderScene) get("scene")).id()) && !(boolean) get("listOpen"), "daftar berpindah adegan");
            set("time", ((PonderScene) get("scene")).length() - 1);
        });
        steps.add(() -> { });
        steps.add(() -> { });
        steps.add(() -> check(!(boolean) get("playing") && labels("Replay") == 1, "adegan habis: berhenti dan tombolnya Replay"));
        steps.add(() -> click("Next scene", 0));
        steps.add(() -> check("assembly".equals(((PonderScene) get("scene")).id()), "Next scene membuka adegan berikutnya"));
        steps.add(() -> click("<-", 0));
        steps.add(() -> check(mc.gui.screen() instanceof NetworksWikiScreen, "tombol kembali ke wiki"));
        steps.add(() -> open(3, "NTW_EXPANSION_CELL_DRIVE"));
        steps.add(() -> { });
        steps.add(() -> shot("ponder_kecil_rinci"));
        steps.add(() -> click("Ponder", 0));
        steps.add(() -> check(mc.gui.screen() instanceof PonderScreen && "cells".equals(((PonderScene) get("scene")).id()),
                "tombol Ponder di rincian item membuka adegan item itu"));
        hold();
        size(1280, 720);
        for (ViewerTheme theme : ViewerTheme.values()) {
            if (theme != ViewerTheme.AUTO) {
                steps.add(() -> {
                    cfg.theme = theme;
                    mc.gui.setScreen(new PonderScreen(null, SlimefunRecipeViewerClient.INDEX,
                            SlimefunRecipeViewerClient.STACK_FACTORY, PonderScenes.all().get(1)));
                    set("playing", false);
                    set("time", 700f);
                });
                steps.add(() -> { });
                steps.add(() -> shot("ponder_tema_" + theme.name().toLowerCase(java.util.Locale.ROOT)));
            }
        }
        steps.add(() -> {
            cfg.theme = ViewerTheme.VANILLA;
            cfg.wikiLanguage = "id";
            WikiText.recordMissing();
        });
        for (PonderScene s : PonderScenes.all()) {
            steps.add(() -> {
                unhover();
                mc.gui.setScreen(new PonderScreen(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY, s));
                set("playing", false);
                set("time", s.length() / 2);
            });
            steps.add(() -> { });
            steps.add(() -> shot("ponder_id_" + s.id()));
        }
        steps.add(() -> {
            var missing = new java.util.TreeSet<>(WikiText.missing());
            missing.removeIf(s -> s.length() < 3 || s.equals("English")); // tombol "<", "x", dan pilihan bahasanya
            // mouse asli bisa berada di atas jendela uji; nama item di tooltip bloknya memang tetap Inggris
            for (PonderScene s : PonderScenes.all()) {
                s.blocks().forEach(b -> missing.remove(SlimefunRecipeViewerClient.INDEX.getDisplayName(b.key())));
            }
            check(missing.isEmpty(), "semua teks ponder diterjemahkan: " + missing);
            cfg.wikiLanguage = "auto";
        });
    }

    /** SFR_PONDER_FILM=machine,id merekam satu adegan jadi foto berurutan, satu foto tiap 3 tick adegan. */
    private void film(ViewerConfig cfg, String wanted) {
        String[] want = wanted.split(",");
        PonderScene s = PonderScenes.all().stream().filter(x -> x.id().equals(want[0])).findFirst().orElseThrow();
        steps.add(() -> {
            cfg.wikiLanguage = want.length > 1 ? want[1] : "en";
            mc.gui.setScreen(new PonderScreen(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY, s));
            unhover();
            set("playing", false);
        });
        steps.add(() -> { });
        for (int t = 0; t < s.length(); t += 3) {
            int now = t;
            steps.add(() -> {
                if (now > 0) {
                    shot(String.format("film_%s_%04d", s.id(), now / 3)); // gambar dari waktu yang dipasang sebelumnya
                }
                set("time", (float) now);
            });
        }
        steps.add(() -> cfg.wikiLanguage = "auto");
    }

    /** Tahan W pada item Networks di inventory. */
    private void hold() {
        boolean[] down = {false};
        steps.add(() -> {
            try {
                Field f = Class.forName("id.arunika.sfrecipes.ui.PonderHint").getDeclaredField("pressed");
                f.setAccessible(true);
                f.set(null, (java.util.function.Predicate<Object>) k -> down[0]);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            mc.player.getInventory().setItem(0, slimefun("NTW_CONTROLLER", "Network Controller", net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    net.minecraft.resources.Identifier.parse("minecraft:black_stained_glass")), 1));
            mc.player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE));
            mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.ContainerScreen(new net.minecraft.world.inventory.ChestMenu(
                    net.minecraft.world.inventory.MenuType.GENERIC_9x3, 78, mc.player.getInventory(),
                    new net.minecraft.world.SimpleContainer(27), 3), mc.player.getInventory(),
                    net.minecraft.network.chat.Component.literal("Chest")));
        });
        steps.add(() -> hotbar(1));
        steps.add(() -> { });
        steps.add(() -> {
            down[0] = true;
            hotbar(0);
        });
        steps.add(() -> { });
        for (int i = 0; i < 5; i++) {
            steps.add(() -> { });
        }
        steps.add(() -> {
            check(!(mc.gui.screen() instanceof PonderScreen), "W yang sudah tertekan sejak sebelum menunjuk item tidak dihitung");
            down[0] = false;
        });
        steps.add(() -> { });
        steps.add(() -> shot("ponder_kecil_tooltip"));
        steps.add(() -> down[0] = true);
        steps.add(() -> { });
        steps.add(() -> shot("ponder_kecil_tahan"));
        for (int i = 0; i < 5; i++) {
            steps.add(() -> { });
        }
        steps.add(() -> {
            check(mc.gui.screen() instanceof PonderScreen && "first".equals(((PonderScene) get("scene")).id()), "tahan W membuka adegan item itu");
            down[0] = false;
            mc.gui.screen().onClose();
            check(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen, "ditutup: kembali ke peti");
        });
    }

    /** Tunjuk slot hotbar ke-i di layar peti 3 baris. */
    private void hotbar(int i) {
        double s = mc.getWindow().getGuiScale();
        mouse((mc.gui.screen().width / 2 - 88 + 8 + i * 18 + 8) * s, (mc.gui.screen().height / 2 - 83 + 142 + 8) * s);
    }

    private void set(String name, Object value) {
        Object from = mc.gui.screen();
        for (Class<?> c = from.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.set(from, value);
                return;
            } catch (NoSuchFieldException e) {
                // cari di kelas induk
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException(name);
    }

    /** [wiki-bahasa] */
    private void indonesian(ViewerConfig cfg) {
        steps.add(() -> open(0, null));
        steps.add(() -> check(!WikiText.isIndonesian() && labels("Indonesia") == 1, "game berbahasa Inggris: wiki Inggris, tombolnya 'Indonesia'"));
        steps.add(() -> click("Indonesia", 0));
        steps.add(() -> { });
        steps.add(() -> check(WikiText.isIndonesian() && "id".equals(cfg.wikiLanguage) && labels("English") == 1, "tombol mengganti ke Indonesia"));
        steps.add(() -> click("English", 0));
        steps.add(() -> { });
        steps.add(() -> check(!WikiText.isIndonesian() && "en".equals(cfg.wikiLanguage), "tombol mengganti kembali ke Inggris"));
        steps.add(() -> {
            mc.options.languageCode = "id_id";
            open(0, null);
        });
        steps.add(() -> check(!WikiText.isIndonesian(), "pilihan Inggris menang atas bahasa game"));
        steps.add(() -> {
            cfg.wikiLanguage = "auto";
            WikiText.recordMissing();
            open(0, null);
        });
        steps.add(() -> check(WikiText.isIndonesian(), "game berbahasa Indonesia: wiki ikut Indonesia"));
        photos("kecil");
        String[][] pages = {{"Guide", "Breeding"}, {"Guide", "Breeding"}, {"Guide", "Materials"}, {"Start", "Modes", "Autocraft"}, {"Start", "Energy", "Cargo", "Help"}};
        for (int w = 0; w < pages.length; w++) {
            int wiki = w;
            for (String t : pages[w]) {
                steps.add(() -> open(wiki, null));
                steps.add(() -> click("tab:" + t, 0));
                for (int i = 2; i <= (wiki == 3 ? 7 : 4); i++) {
                    String name = prefix() + "gulir_" + wiki + "_" + t.toLowerCase(java.util.Locale.ROOT) + i;
                    steps.add(() -> wheel(-9));
                    steps.add(() -> shot(name));
                }
            }
        }
        steps.add(() -> open(0, "GCE_NETHERITE_CHICKEN_ICON"));
        detail("ayam");
        steps.add(() -> open(1, "CLT_PLANT_DIAMOND"));
        detail("tanaman");
        steps.add(() -> open(2, null));
        steps.add(() -> click("tab:Effects", 0));
        steps.add(() -> type("lebur"));
        steps.add(() -> {
            check(labels("row:") > 0, "cari efek dengan kata Indonesia 'lebur' ada hasilnya");
            shot(prefix() + "efek_lebur");
        });
        steps.add(() -> open(3, "NTW_EXPANSION_ASSEMBLY_DRIVE"));
        detail("assembly");
        steps.add(() -> hover("row:"));
        steps.add(() -> { });
        steps.add(() -> shot(prefix() + "tunjuk"));
        for (var m : SlimefunWiki.machines()) {
            steps.add(() -> open(4, m.key()));
            detail("sf_" + m.key().toLowerCase(java.util.Locale.ROOT));
        }
        steps.add(() -> {
            WikiText.missing().forEach(s -> LOG.info("[e2e] TANPA TERJEMAHAN {}", s));
            mc.options.languageCode = "en_us";
        });
    }

    private void detail(String name) {
        steps.add(() -> { });
        steps.add(() -> shot(prefix() + "rinci_" + name));
        steps.add(() -> scrollTo("detail", 9999));
        steps.add(() -> { });
        steps.add(() -> shot(prefix() + "rinci_" + name + "2"));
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
        steps.add(() -> open(4, null));
        tabs(name + "_sf", "Start", "Machines", "Energy", "Cargo", "Help", "Ponder");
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

    /** [resep-guide] Halaman Guide tiruan, supaya pembacanya teruji di semua versi Minecraft tanpa server. */
    private void guide() {
        String id = "NTW_EXPANSION_TEST_DRIVE";
        steps.add(() -> SlimefunRecipeViewerClient.LEARNED.clear());
        steps.add(() -> guidePage(id, true));
        steps.add(() -> { });
        steps.add(() -> shot(prefix() + "guide_terkunci"));
        steps.add(() -> check(SlimefunRecipeViewerClient.INDEX.getItem(id) != null
                && SlimefunRecipeViewerClient.INDEX.getRecipesFor(id).isEmpty(), "bahan terkunci: item dikenal, resep tidak disimpan"));
        steps.add(() -> SlimefunRecipeViewerClient.CONFIG.learnFromGuide = false);
        steps.add(() -> guidePage(id, false));
        steps.add(() -> { });
        steps.add(() -> check(SlimefunRecipeViewerClient.INDEX.getRecipesFor(id).isEmpty(), "Read Guide OFF: tidak ada yang disimpan"));
        steps.add(() -> mc.gui.setScreen(new id.arunika.sfrecipes.ui.GuideRecipesScreen(null,
                SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY)));
        steps.add(() -> { });
        steps.add(() -> {
            shot(prefix() + "guide_mati");
            click("Read Guide: OFF", 0);
            check(SlimefunRecipeViewerClient.CONFIG.learnFromGuide, "klik Read Guide menyalakannya lagi");
        });
        steps.add(() -> guidePage(id, false));
        steps.add(() -> { });
        steps.add(() -> shot(prefix() + "guide_tersimpan"));
        steps.add(() -> {
            var list = SlimefunRecipeViewerClient.INDEX.getRecipesFor(id);
            check(list.size() == 1 && list.get(0).recipeType().equals("NTW_EXPANSION_WORKBENCH")
                    && list.get(0).grid().get(0).count() == 4 && list.get(0).output().count() == 2, "resep Guide terbaca: " + list);
            var item = SlimefunRecipeViewerClient.INDEX.getItem(id);
            check(item.name().equals("Test Drive") && item.color().equals("aqua") && item.lore().size() == 1,
                    "nama, warna, dan lore terbaca: " + item.name() + " " + item.color());
            check(SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(id, 1).getHoverName().getString().equals("Test Drive"),
                    "gambar item bukan Barrier");
        });
        steps.add(() -> mc.gui.setScreen(new id.arunika.sfrecipes.ui.GuideRecipesScreen(null,
                SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY)));
        steps.add(() -> { });
        steps.add(() -> click("Export", 0));
        steps.add(() -> { });
        steps.add(() -> {
            check(mc.keyboardHandler.getClipboard().contains(id), "Export menyalin resep");
            shot(prefix() + "guide_daftar");
        });
        steps.add(() -> click("row:Test Drive", 0));
        steps.add(() -> { });
        steps.add(() -> {
            check(mc.gui.screen() instanceof RecipeViewerScreen, "klik baris membuka Recipe Viewer");
            shot(prefix() + "guide_resep");
        });
        steps.add(() -> mc.gui.setScreen(new CraftPlannerScreen(null, SlimefunRecipeViewerClient.INDEX,
                SlimefunRecipeViewerClient.STACK_FACTORY, id, 4)));
        steps.add(() -> { });
        steps.add(() -> shot(prefix() + "guide_planner"));
        steps.add(() -> {
            PlannerState.clearPlan(SlimefunRecipeViewerClient.CONFIG, false);
            SlimefunRecipeViewerClient.LEARNED.clear();
            SlimefunRecipeViewerClient.reloadLearned();
            check(SlimefunRecipeViewerClient.INDEX.getItem(id) == null, "sesudah dihapus item tidak dikenal lagi");
        });
    }

    private void guidePage(String id, boolean locked) {
        // tersimpan: susunan Hama Universe (6 baris, judul = nama item); terkunci: susunan Slimefun biasa
        int rows = locked ? 3 : 6;
        var box = new net.minecraft.world.SimpleContainer(rows * 9);
        if (!locked) {
            box.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_DOOR));
            box.setItem(36, slimefun("NTW_OPTIC_CABLE", "Optic Cable", net.minecraft.world.item.Items.STRING, 1));
        }
        var cable = slimefun("NTW_OPTIC_CABLE", "Optic Cable", net.minecraft.world.item.Items.STRING, 4);
        box.setItem(3, locked ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BARRIER) : cable);
        box.setItem(5, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
        box.setItem(10, slimefun("NTW_EXPANSION_WORKBENCH", "Networks Expansion Workbench",
                net.minecraft.world.item.Items.BAMBOO_BLOCK, 1));
        box.setItem(16, slimefun(id, "Test Drive", net.minecraft.world.item.Items.BEACON, 2));
        var inv = mc.player.getInventory();
        var menu = new net.minecraft.world.inventory.ChestMenu(locked ? net.minecraft.world.inventory.MenuType.GENERIC_9x3
                : net.minecraft.world.inventory.MenuType.GENERIC_9x6, 77, inv, box, rows);
        mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.ContainerScreen(menu, inv,
                net.minecraft.network.chat.Component.literal(locked ? "Slimefun Guide" : "Test Drive")));
    }

    private static net.minecraft.world.item.ItemStack slimefun(String id, String name, net.minecraft.world.item.Item base, int count) {
        var st = new net.minecraft.world.item.ItemStack(base, count);
        var pdc = new net.minecraft.nbt.CompoundTag();
        pdc.putString("slimefun:slimefun_item", id);
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.put("PublicBukkitValues", pdc);
        st.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        st.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(name)
                .withStyle(net.minecraft.ChatFormatting.AQUA));
        st.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(
                List.of(net.minecraft.network.chat.Component.literal("Test lore"))));
        return st;
    }

    private void networks() {
        for (String t : List.of("Start", "Modes", "Autocraft")) {
            steps.add(() -> open(3, null));
            steps.add(() -> click("tab:" + t, 0));
            for (int i = 2; i <= (t.equals("Autocraft") ? 10 : 6); i++) {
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
        for (String k : List.of("DRIVE", "WORKSHOP")) {
            String key = k.equals("DRIVE") ? "NTW_EXPANSION_MACHINE_ASSEMBLY_DRIVE" : "NTW_EXPANSION_MACHINE_CARD_WORKSHOP";
            steps.add(() -> open(3, key));
            steps.add(() -> { });
            steps.add(() -> {
                check(key.equals(get("selected")) && SlimefunRecipeViewerClient.INDEX.getRecipesFor(key).size() == 1,
                        "item baru ada di wiki dan punya resep: " + key);
                shot("wiki_kecil_ntw_mesin_" + k.toLowerCase(java.util.Locale.ROOT));
            });
        }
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

    /** [wiki-slimefun] Wiki pemula: bacaan, rincian tiap mesin, dan semua jalan masuknya. */
    private void slimefun() {
        for (String t : List.of("Start", "Energy", "Cargo", "Help")) {
            steps.add(() -> open(4, null));
            steps.add(() -> click("tab:" + t, 0));
            for (int i = 2; i <= 5; i++) {
                String name = "wiki_kecil_sf_" + t.toLowerCase(java.util.Locale.ROOT) + i;
                steps.add(() -> wheel(-9));
                steps.add(() -> shot(name));
            }
        }
        for (var m : SlimefunWiki.machines()) {
            String name = "wiki_kecil_sf_mesin_" + m.key().toLowerCase(java.util.Locale.ROOT);
            steps.add(() -> open(4, m.key()));
            steps.add(() -> { });
            steps.add(() -> {
                check(num("tab") == 1 && get("selected") == m, "wiki terbuka di mesin " + m.key());
                shot(name);
                scrollTo("detail", 9999);
            });
            steps.add(() -> { });
            steps.add(() -> shot(name + "_2"));
        }
        steps.add(() -> open(4, null));
        steps.add(() -> click("Ponder: watch how to build your first machine", 0));
        steps.add(() -> check(mc.gui.screen() instanceof PonderScreen && "sf_table".equals(((PonderScene) get("scene")).id()), "tombol di Start membuka adegan pertama"));
        steps.add(() -> open(4, null));
        steps.add(() -> wheel(-15));
        steps.add(() -> click("read:GRIND_STONE", 0));
        steps.add(() -> { });
        steps.add(() -> check(num("tab") == 1 && "GRIND_STONE".equals(((SlimefunWiki.Machine) get("selected")).key()), "gambar mesin di Start membuka rinciannya"));
        steps.add(() -> click("Ponder", 0));
        steps.add(() -> check(mc.gui.screen() instanceof PonderScreen && "sf_grind".equals(((PonderScene) get("scene")).id()), "tombol Ponder membuka adegan mesin itu"));
        steps.add(() -> open(4, null));
        steps.add(() -> wheel(-15));
        steps.add(() -> click("read:GOLD_PAN", 0));
        steps.add(() -> check(mc.gui.screen() instanceof RecipeViewerScreen, "item biasa di Start membuka resepnya"));
        steps.add(() -> open(4, "GRIND_STONE"));
        steps.add(() -> { });
        steps.add(() -> click("Items made here", 0));
        steps.add(() -> { });
        steps.add(() -> {
            check(mc.gui.screen() instanceof RecipeViewerScreen, "Items made here membuka daftar resep mesin");
            shot("wiki_kecil_sf_dibuat");
            Screen s = mc.gui.screen();
            Rect r = rect(s, "ntwWikiBtnRect");
            s.mouseClicked(new MouseButtonEvent(r.x() + 5, r.y() + 5, new MouseButtonInfo(0, 0)), false);
            check(mc.gui.screen() instanceof SlimefunWikiScreen && "GRIND_STONE".equals(((SlimefunWiki.Machine) get("selected")).key()),
                    "tombol Wiki di halaman resep membuka mesin yang sama");
        });
        // [wiki-energi-kargo] jalan masuk ke halaman jaringan dan adegannya
        steps.add(() -> open(4, "ENERGY_CONNECTOR"));
        steps.add(() -> { });
        steps.add(() -> check(num("tab") == 2, "Energy Connector membuka halaman Energy"));
        steps.add(() -> click("Ponder: 6 blocks", 0));
        steps.add(() -> check(mc.gui.screen() instanceof PonderScreen && "en_range".equals(((PonderScene) get("scene")).id()), "tombol di Energy membuka adegan jarak"));
        steps.add(() -> open(4, "CARGO_INPUT_NODE"));
        steps.add(() -> { });
        steps.add(() -> check(num("tab") == 3, "Cargo Node membuka halaman Cargo"));
        steps.add(() -> click("Ponder: feed a machine", 0));
        steps.add(() -> check(mc.gui.screen() instanceof PonderScreen && "cg_machine".equals(((PonderScene) get("scene")).id()), "tombol di Cargo membuka adegan mesin"));
        steps.add(() -> open(4, "CARGO_MANAGER"));
        steps.add(() -> { });
        steps.add(() -> click("read:CARGO_MANAGER", 0));
        steps.add(() -> { });
        steps.add(() -> {
            check(mc.gui.screen() instanceof RecipeViewerScreen, "Cargo Manager di halaman Cargo membuka resepnya");
            Screen s = mc.gui.screen();
            Rect r = rect(s, "ntwWikiBtnRect");
            s.mouseClicked(new MouseButtonEvent(r.x() + 5, r.y() + 5, new MouseButtonInfo(0, 0)), false);
            check(mc.gui.screen() instanceof SlimefunWikiScreen && num("tab") == 3, "tombol Wiki di resep Cargo Manager membuka halaman Cargo");
        });
        steps.add(() -> open(4, null));
        steps.add(() -> click("tab:Ponder", 0));
        steps.add(() -> click("row:It does not work!", 0));
        steps.add(() -> check("sf_mistakes".equals(((PonderScene) get("scene")).id()), "daftar Ponder membuka adegannya"));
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
            case 4 -> new SlimefunWikiScreen(null, index, stacks, item);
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
