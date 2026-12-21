package id.arunika.sfrecipes.e2e;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeCard;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import id.arunika.sfrecipes.ui.PlannerHudMode;
import id.arunika.sfrecipes.ui.RecipeViewerScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;

/** [e2e-hud] Mode SFR_E2E=hud: kartu resep di HUD dan tombol Pin, lihat uji_planner.py. */
final class HudE2e {
    private static final Logger LOG = LoggerFactory.getLogger("automake-e2e");
    private boolean world;
    private int ticks;
    private int pass;
    private int fail;
    private String first;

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
                mc.gui.setScreen(null);
                RecipeCard.unpin(cfg);
                cfg.plannerHudVisible = true;
                cfg.plannerHudMode = PlannerHudMode.RECIPE;
                PlannerState.clearPlan(cfg, false);
                PlannerState.setTarget(cfg, "REINFORCED_ALLOY_INGOT", 64, false);
                give(mc, "IRON_DUST", 64);
                give(mc, "CARBON", 20);
            }
            case 60 -> {
                RecipeCard card = PlannerState.liveStepCard();
                first = card.itemKey();
                check(!card.ingredients().isEmpty() && card.total() > 3, "kartu langkah " + first + " " + card.position() + "/" + card.total());
                shot(mc, "hud_langkah");
            }
            case 65 -> press(InputConstants.KEY_RIGHT);
            case 70 -> {
                check(!first.equals(PlannerState.liveStepCard().itemKey()), "panah kanan pindah langkah");
                mc.options.keyShift.setDown(true);
            }
            case 73 -> press(InputConstants.KEY_RIGHT);
            case 75 -> {
                mc.options.keyShift.setDown(false);
                check(first.equals(PlannerState.liveStepCard().itemKey()), "Shift + panah kanan kembali");
                for (int i = 0; i < 50 && !"STEEL_INGOT".equals(PlannerState.liveStepCard().itemKey()); i++) {
                    RecipeCard.moveStep(PlannerState.liveSteps(), 1);
                }
                RecipeCard card = PlannerState.liveStepCard();
                check("STEEL_INGOT".equals(card.itemKey()) && card.ingredients().stream()
                        .anyMatch(i -> i.key().equals("CARBON") && i.have() == 20 && !i.enough()), "bahan di inventori terhitung");
            }
            case 90 -> shot(mc, "hud_baja");
            case 100 -> view(mc, "STEEL_INGOT");
            case 110 -> {
                click(mc, "pinPlusRect", true);
                click(mc, "pinBtnRect", false);
                check(cfg.pinnedRecipeId != null && cfg.pinnedRecipeQty == 64, "Pin menyimpan resep x64, qty=" + cfg.pinnedRecipeQty);
            }
            case 120 -> shot(mc, "hud_layar_resep");
            case 130 -> mc.gui.setScreen(null);
            case 145 -> shot(mc, "hud_pin_dan_planner");
            case 150 -> PlannerState.clearPlan(cfg, false);
            case 165 -> {
                check(live(mc, cfg) != null && live(mc, cfg).pinned(), "pin tampil tanpa rencana planner");
                shot(mc, "hud_pin_saja");
            }
            case 168 -> mc.gui.setScreen(new id.arunika.sfrecipes.ui.CraftPlannerScreen(null, SlimefunRecipeViewerClient.INDEX,
                    SlimefunRecipeViewerClient.STACK_FACTORY, null, 1));
            case 172 -> PlannerE2e.clickRect(mc, "hudModeBtnRect", 0);
            case 175 -> {
                check(cfg.pinnedRecipeId == null, "tombol HUD di planner melepas pin");
                pinWhere(cfg, 36);
                view(mc, cfg.pinnedRecipeItem);
            }
            case 190 -> shot(mc, "hud_layar_6x6");
            case 195 -> {
                click(mc, "pinBtnRect", false);
                check(cfg.pinnedRecipeId == null, "tombol Unpin di layar resep melepas pin");
                click(mc, "pinBtnRect", false);
                check(cfg.pinnedRecipeId != null, "tombol Pin di layar resep menyematkan");
                mc.gui.setScreen(null);
            }
            case 210 -> shot(mc, "hud_6x6");
            case 215 -> {
                pinWhere(cfg, 9);
                cfg.transparentOverlay = !cfg.transparentOverlay;
                PlannerState.setTarget(cfg, "REINFORCED_ALLOY_INGOT", 64, false);
            }
            case 235 -> shot(mc, "hud_9_bahan");
            case 240 -> {
                cfg.transparentOverlay = !cfg.transparentOverlay;
                RecipeCard.unpin(cfg);
                cfg.plannerHudMode = PlannerHudMode.BOTH;
            }
            case 255 -> shot(mc, "hud_mode_lama");
            case 265 -> {
                PlannerState.clearPlan(cfg, true);
                LOG.info("[e2e] HASIL pass={} fail={}", pass, fail);
                mc.stop();
            }
            default -> {
            }
        }
    }

    /** Menyematkan resep berukuran {@code slots} yang jenis bahannya paling banyak, kasus terpadat untuk tata letak. */
    private static void pinWhere(ViewerConfig cfg, int slots) {
        RecipeDef r = SlimefunRecipeViewerClient.INDEX.database().recipes().stream()
                .filter(x -> x.grid().size() == slots && "sf".equals(x.output().kind()))
                .max(Comparator.comparingLong(x -> x.grid().stream().filter(s -> s != null).map(s -> s.id()).distinct().count()))
                .orElseThrow();
        RecipeCard.pin(cfg, r, 9999);
    }

    private static RecipeCard live(Minecraft mc, ViewerConfig cfg) {
        return PlannerState.livePinnedCard(mc, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY, cfg);
    }

    private static void give(Minecraft mc, String key, int n) {
        mc.player.getInventory().add(SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(key, n));
    }

    private static void view(Minecraft mc, String key) {
        mc.gui.setScreen(new RecipeViewerScreen(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY,
                new RecipeViewerScreen.ViewRequest(key, false)));
    }

    private static void press(int code) {
        KeyMapping.click(InputConstants.Type.values()[0].getOrCreate(code)); // KEYSYM di 26.2, KEYBOARD di 26.3
    }

    private void click(Minecraft mc, String rect, boolean shift) {
        try {
            var m = RecipeViewerScreen.class.getDeclaredMethod(rect);
            m.setAccessible(true);
            Rect r = (Rect) m.invoke(mc.gui.screen());
            mc.gui.screen().mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2, r.y() + r.h() / 2,
                    new MouseButtonInfo(0, shift ? 1 : 0)), false);
        } catch (ReflectiveOperationException e) {
            check(false, rect + ": " + e);
        }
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
