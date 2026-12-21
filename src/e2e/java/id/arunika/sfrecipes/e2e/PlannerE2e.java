package id.arunika.sfrecipes.e2e;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.ui.CraftPlannerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** [e2e-planner] Mode SFR_E2E=planner: layar Planner dengan klik dan tombol sungguhan, lihat uji_planner.py. */
final class PlannerE2e {
    private static final Logger LOG = LoggerFactory.getLogger("automake-e2e");
    private boolean world;
    private int ticks;
    private int pass;
    private int fail;

    void tick(Minecraft mc) {
        if (!world) {
            if (mc.gui.overlay() == null && ++ticks == 60) {
                mc.createWorldOpenFlows().createFreshLevel("uji-planner", new LevelSettings("uji-planner", GameType.CREATIVE,
                        LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1, false, false), WorldPresets::createTestWorldDimensions, null);
            }
            world = mc.player != null;
            if (world) {
                ticks = 0;
            }
            return;
        }
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        switch (++ticks) {
            case 40 -> {
                PlannerState.clearPlan(cfg, true);
                open(mc, null);
                check(!PlannerState.hasActivePlan(cfg), "Planner tanpa rencana tetap kosong");
            }
            case 60 -> shot(mc, "planner_kosong");
            case 70 -> {
                key(mc, InputConstants.KEY_E);
                check(mc.gui.screen() == null, "E menutup Planner");
                open(mc, "MAGIC_LUMP_1");
                check(mc.gui.screen() instanceof CraftPlannerScreen, "Planner terbuka lagi");
                clickRect(mc, "qtyDisplayRect", 0);
                key(mc, InputConstants.KEY_BACKSPACE);
                check(mc.gui.screen() != null, "Backspace di kolom kosong tidak menutup Planner");
                for (char c : "2501".toCharArray()) {
                    mc.gui.screen().charTyped(new CharacterEvent(c));
                }
                key(mc, InputConstants.KEY_BACKSPACE);
                check(qty(cfg) == 250, "ketik 2501 lalu Backspace = " + qty(cfg));
            }
            case 90 -> shot(mc, "planner_ketik");
            case 100 -> {
                key(mc, InputConstants.KEY_RETURN);
                check(mc.gui.screen() != null && qty(cfg) == 250, "Enter menyimpan jumlah tanpa menutup");
                PlannerState.setPreferredRecipe(cfg, "MAGIC_LUMP_1", "builtin:GRIND_STONE:18", true);
                key(mc, InputConstants.KEY_E);
                open(mc, null);
                check(PlannerState.hasActivePlan(cfg), "rencana yang dibuat pengguna tetap ada");
            }
            case 112 -> {
                // [planner-hud] satu tombol: tampilan berikutnya, mati sesudah yang terakhir, klik kanan nyala/mati
                boolean on = cfg.plannerHudVisible;
                var mode = cfg.plannerHudMode;
                cfg.plannerHudVisible = true;
                cfg.plannerHudMode = id.arunika.sfrecipes.ui.PlannerHudMode.RECIPE;
                clickRect(mc, "hudModeBtnRect", 0);
                check(!cfg.plannerHudVisible, "tombol HUD mati sesudah tampilan terakhir");
                clickRect(mc, "hudModeBtnRect", 0);
                check(cfg.plannerHudVisible && cfg.plannerHudMode == id.arunika.sfrecipes.ui.PlannerHudMode.BOTH, "tombol HUD menyala lagi");
                cfg.plannerHudVisible = on;
                cfg.plannerHudMode = mode;
                cfg.toggleBookmark("STEEL_INGOT");
            }
            case 114 -> check(rect(mc, "stepListRect").x() < mc.gui.screen().width / 2, "Planner di kiri layar");
            case 120 -> {
                shot(mc, "planner_lump");
                cfg.toggleBookmark("STEEL_INGOT");
            }
            case 130 -> {
                // [vanilla-tab]
                PlannerState.setPreferredRecipe(cfg, "MAGIC_LUMP_1", null, true);
                PlannerState.clearPlan(cfg, true);
                var entries = SlimefunRecipeViewerClient.INDEX.searchCatalog("", "vanilla");
                var bad = entries.stream().map(e -> e.key()).filter(k -> {
                    var st = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForVanilla(k, 1);
                    return !k.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
                }).toList();
                check(entries.size() > 400 && bad.isEmpty(), entries.size() + " item vanilla punya gambar, gagal: " + bad);
                cfg.activeAddonTab = "vanilla";
                // sand dari gravel (Ore Crusher), supaya bahan mentahnya gravel
                var sand = id.arunika.sfrecipes.data.CraftPlanner.selectableRecipesFor(SlimefunRecipeViewerClient.INDEX, "minecraft:sand",
                        true, java.util.Set.of()).stream().filter(r -> r.recipeType().equals("ORE_CRUSHER")
                        && r.grid().stream().anyMatch(i -> i != null && i.id().equals("minecraft:gravel"))).findFirst().orElseThrow();
                PlannerState.setPreferredRecipe(cfg, "minecraft:sand", sand.id(), true);
                open(mc, "minecraft:sand");
            }
            case 150 -> shot(mc, "planner_vanilla_tab");
            case 160 -> {
                rawButton(mc, cfg);
            }
            case 180 -> shot(mc, "planner_vanilla_pilih");
            case 190 -> {
                var pick = rect(mc, "pickerRect");
                for (int py = pick.y() + 28; py < pick.y() + pick.h() && cfg.preferredRecipes.size() < 2; py += 8) {
                    click(mc, pick.x() + pick.w() / 2, py);
                }
                check(cfg.preferredRecipes.containsKey("minecraft:gravel"), "pilihan mesin tersimpan: " + cfg.preferredRecipes);
            }
            case 210 -> shot(mc, "planner_vanilla_hasil");
            case 220 -> {
                cfg.preferredRecipes.clear();
                cfg.activeAddonTab = "all";
                PlannerState.clearPlan(cfg, true);
                mc.gui.setScreen(new id.arunika.sfrecipes.ui.ViewerConfigScreen(null));
            }
            case 240 -> shot(mc, "planner_vanilla_setelan");
            case 245 -> {
                // [automake-panel] tab AutoMake: klik tab, gulir, atur jeda, tandai penyangga
                cfg.trackedChests.clear();
                String server = id.arunika.sfrecipes.data.TrackedChestState.resolveServerId(mc);
                for (int i = 0; i < 14; i++) {
                    var t = new id.arunika.sfrecipes.config.ViewerConfig.TrackedChestEntry();
                    t.serverId = server;
                    t.dimension = mc.level.dimension().identifier().toString();
                    t.x = i;
                    t.label = "Chest";
                    cfg.trackedChests.add(t);
                }
                PlannerState.setTarget(cfg, "REINFORCED_ALLOY_INGOT", 64, true);
                open(mc, null);
                clickTab(mc, "AUTOMAKE");
            }
            case 260 -> shot(mc, "planner_automake");
            case 265 -> {
                int walk = cfg.autoMakeWalkRange;
                clickPanel(mc, "settingRect", 0, 0);
                check(cfg.autoMakeWalkRange != walk, "klik kiri mengubah Walk: " + cfg.autoMakeWalkRange);
                clickPanel(mc, "settingRect", 0, 1);
                check(cfg.autoMakeWalkRange == walk, "klik kanan mengembalikan Walk: " + cfg.autoMakeWalkRange);
                var list = panelRect(mc, "listRect", -1);
                for (int i = 0; i < 30; i++) {
                    mc.gui.screen().mouseScrolled(list.x() + 20, list.y() + 20, 0, -1);
                }
                click(mc, list.x() + list.w() - 30, list.y() + list.h() - 12);
                check(cfg.trackedChests.get(13).buffer && cfg.trackedChests.stream().filter(t -> t.buffer).count() == 1,
                        "gulir ke bawah lalu Buffer mengenai peti terakhir");
                mc.gui.screen().charTyped(new CharacterEvent('9'));
                check(PlannerState.getTargets(cfg).get("REINFORCED_ALLOY_INGOT") == 64, "angka di tab AutoMake tidak mengubah jumlah");
            }
            case 275 -> shot(mc, "planner_automake_gulir");
            case 280 -> {
                clickTab(mc, "PLAN");
            }
            case 290 -> shot(mc, "planner_baja");
            case 292 -> clickTab(mc, "PROGRESS");
            case 300 -> {
                shot(mc, "planner_progress");
                // [planner-kecil] skala GUI 3 = 427x240, dan tema Neo
                mc.options.guiScale().set(3);
                clickTab(mc, "PLAN");
            }
            case 315 -> {
                check(mc.gui.screen().width < 430, "layar kecil " + mc.gui.screen().width + "x" + mc.gui.screen().height);
                var qty = rect(mc, "minerBtnRect");
                check(qty.w() > 0 && qty.x() > rect(mc, "qtyDisplayRect").x() + 110, "baris jumlah tidak bertumpuk di layar kecil");
                shot(mc, "planner_kecil");
            }
            case 318 -> clickTab(mc, "AUTOMAKE");
            case 330 -> shot(mc, "planner_kecil_automake");
            case 332 -> {
                mc.options.guiScale().set(2);
                cfg.theme = id.arunika.sfrecipes.ui.ViewerTheme.NEO_BRUTAL_LIGHT;
            }
            case 345 -> shot(mc, "planner_neo_automake");
            case 347 -> clickTab(mc, "PLAN");
            case 360 -> {
                shot(mc, "planner_neo");
                cfg.theme = id.arunika.sfrecipes.ui.ViewerTheme.NEO_BRUTAL_DARK;
            }
            case 372 -> {
                shot(mc, "planner_neo_gelap");
                cfg.theme = id.arunika.sfrecipes.ui.ViewerTheme.VANILLA;
                cfg.trackedChests.clear();
                PlannerState.clearPlan(cfg, true);
            }
            case 380 -> {
                LOG.info("[e2e] HASIL pass={} fail={}", pass, fail);
                mc.stop();
            }
            default -> {
            }
        }
    }

    /** Kotak tombol planner lewat nama metodenya, supaya uji ikut kalau letaknya berubah. */
    static id.arunika.sfrecipes.ui.OverlayLayout.Rect rect(Minecraft mc, String name) {
        try {
            var m = CraftPlannerScreen.class.getDeclaredMethod(name);
            m.setAccessible(true);
            return (id.arunika.sfrecipes.ui.OverlayLayout.Rect) m.invoke(mc.gui.screen());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
    }

    static void clickRect(Minecraft mc, String name, int button) {
        var r = rect(mc, name);
        mc.gui.screen().mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2, r.y() + r.h() / 2, new MouseButtonInfo(button, 0)), false);
    }

    private static void click(Minecraft mc, int x, int y) {
        mc.gui.screen().mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0)), false);
    }

    /** Menekan tombol "+N" pada bahan mentah pertama; bila meleset, layar resep yang terbuka. */
    private void rawButton(Minecraft mc, ViewerConfig cfg) {
        var screen = mc.gui.screen();
        try {
            var f = CraftPlannerScreen.class.getDeclaredField("plan");
            f.setAccessible(true);
            var plan = (id.arunika.sfrecipes.data.CraftPlanner.PlanResult) f.get(screen);
            check(plan.steps().size() == 1 && plan.steps().get(0).itemKey().equals("minecraft:sand"), "target sand punya langkah mesin");
            var area = CraftPlannerScreen.class.getDeclaredMethod("rawListRect");
            area.setAccessible(true);
            var r = (id.arunika.sfrecipes.ui.OverlayLayout.Rect) area.invoke(screen);
            var m = CraftPlannerScreen.class.getDeclaredMethod("rawMachineBtn",
                    id.arunika.sfrecipes.data.CraftPlanner.RawMaterial.class, int.class, int.class, int.class);
            m.setAccessible(true);
            var b = (id.arunika.sfrecipes.ui.OverlayLayout.Rect) m.invoke(screen, plan.rawMaterials().get(0), r.x() + 2, r.y() + 2, r.w() - 4);
            check(b != null, "bahan mentah " + plan.rawMaterials().get(0).key() + " punya tombol mesin");
            click(mc, b.x() + b.w() / 2, b.y() + b.h() / 2);
            var k = CraftPlannerScreen.class.getDeclaredField("recipePickerKey");
            k.setAccessible(true);
            check(mc.gui.screen() == screen && k.get(screen) != null, "tombol mesin membuka pilihan resep");
        } catch (ReflectiveOperationException | RuntimeException e) {
            check(false, "tombol mesin: " + e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void clickTab(Minecraft mc, String view) {
        try {
            Class type = Class.forName(CraftPlannerScreen.class.getName() + "$View");
            var m = CraftPlannerScreen.class.getDeclaredMethod("tabRect", type);
            m.setAccessible(true);
            var r = (id.arunika.sfrecipes.ui.OverlayLayout.Rect) m.invoke(mc.gui.screen(), Enum.valueOf(type, view));
            click(mc, r.x() + r.w() / 2, r.y() + r.h() / 2);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(view, e);
        }
    }

    private static id.arunika.sfrecipes.ui.OverlayLayout.Rect panelRect(Minecraft mc, String name, int arg) {
        try {
            var f = CraftPlannerScreen.class.getDeclaredField("autoMake");
            f.setAccessible(true);
            Object panel = f.get(mc.gui.screen());
            var m = arg < 0 ? panel.getClass().getDeclaredMethod(name) : panel.getClass().getDeclaredMethod(name, int.class);
            m.setAccessible(true);
            return (id.arunika.sfrecipes.ui.OverlayLayout.Rect) (arg < 0 ? m.invoke(panel) : m.invoke(panel, arg));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
    }

    private static void clickPanel(Minecraft mc, String name, int arg, int button) {
        var r = panelRect(mc, name, arg);
        mc.gui.screen().mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2, r.y() + r.h() / 2, new MouseButtonInfo(button, 0)), false);
    }

    private static int qty(ViewerConfig cfg) {
        return PlannerState.getTargets(cfg).getOrDefault("MAGIC_LUMP_1", 0);
    }

    private static void open(Minecraft mc, String item) {
        mc.gui.setScreen(new CraftPlannerScreen(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY, item, 1));
    }

    private static void key(Minecraft mc, int code) {
        mc.gui.screen().keyPressed(new KeyEvent(code, 0, 0));
    }

    private static void shot(Minecraft mc, String name) {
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
