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
                int x = (mc.gui.screen().width - Math.min(390, Math.max(290, mc.gui.screen().width - 24))) / 2 + 70;
                int y = (mc.gui.screen().height - Math.min(272, Math.max(204, mc.gui.screen().height - 24))) / 2 + 54;
                mc.gui.screen().mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0)), false);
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
            case 120 -> shot(mc, "planner_lump");
            case 130 -> {
                PlannerState.setPreferredRecipe(cfg, "MAGIC_LUMP_1", null, true);
                PlannerState.clearPlan(cfg, true);
                LOG.info("[e2e] HASIL pass={} fail={}", pass, fail);
                mc.stop();
            }
            default -> {
            }
        }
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
