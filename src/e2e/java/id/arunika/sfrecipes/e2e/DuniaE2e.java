package id.arunika.sfrecipes.e2e;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.MachineScanner;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.ChestColor;
import id.arunika.sfrecipes.data.MachineMemory;
import id.arunika.sfrecipes.data.MinerAreaState;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.render.MachineLabelRenderer;
import id.arunika.sfrecipes.ui.MachinesScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * [e2e-dunia] Mode SFR_E2E=dunia: yang digambar di dunia (peti berwarna, area miner) dan panel di dalam menu peti,
 * tanpa server. Bagian ini paling sering berubah antar versi Minecraft, lihat uji_planner.py.
 */
final class DuniaE2e {
    private static final Logger LOG = LoggerFactory.getLogger("automake-e2e");
    private static final int Y = 100;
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
                mc.gui.setScreen(null);
                cfg.plannerHudVisible = false;
                cfg.trackedChests.clear();
                cfg.minerAreas.clear();
                cmd(mc, "fill -16 " + (Y - 1) + " -16 16 " + (Y - 1) + " 16 smooth_stone");
                cmd(mc, "tp @s 0.5 " + Y + " 4.6 180 15");
                cmd(mc, "setblock -3 " + Y + " 0 chest[facing=south,type=right]");
                cmd(mc, "setblock -2 " + Y + " 0 chest[facing=south,type=left]");
                cmd(mc, "setblock -1 " + Y + " 0 ender_chest[facing=south]");
                cmd(mc, "setblock 0 " + Y + " 0 chest[facing=south]");
                cmd(mc, "setblock 1 " + Y + " 0 shulker_box");
                cmd(mc, "setblock 2 " + Y + " 0 barrel[facing=up]");
                cmd(mc, "setblock 3 " + Y + " 0 chest[facing=west]");
                cmd(mc, "setblock 4 " + Y + " 0 chest[facing=south]"); // tetap polos sebagai pembanding
                cmd(mc, "time set noon");
            }
            case 80 -> {
                color(mc, cfg, -3, ChestColor.RED);
                color(mc, cfg, -1, ChestColor.LIME);
                color(mc, cfg, 0, ChestColor.BLUE);
                color(mc, cfg, 1, ChestColor.YELLOW);
                color(mc, cfg, 2, ChestColor.ORANGE);
                color(mc, cfg, 3, ChestColor.PURPLE);
                check(cfg.trackedChests.get(0).hasPair, "peti ganda terbaca sebagai pasangan");
                check(cfg.trackedChests.size() == 6, "6 wadah berwarna tercatat");
            }
            case 110 -> shot(mc, "dunia_peti_warna");
            case 115 -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(
                    new Vec3(0.5, Y + 0.5, 0.94), Direction.SOUTH, new BlockPos(0, Y, 0), false));
            case 135 -> {
                check(mc.gui.screen() instanceof AbstractContainerScreen<?>, "peti terbuka");
                EditBox box = searchBox(mc);
                check(box != null, "kotak cari ada di layar peti");
                if (box != null) {
                    mc.gui.screen().setFocused(box);
                    box.setFocused(true);
                    for (char c : "steel e".toCharArray()) {
                        type(mc, c);
                    }
                    check("steel e".equals(box.getValue()), "ketikan masuk tepat sekali: '" + box.getValue() + "'");
                    check(mc.gui.screen() instanceof AbstractContainerScreen<?>, "huruf e tidak menutup peti");
                }
            }
            case 145 -> shot(mc, "dunia_panel_peti");
            case 150 -> {
                EditBox box = searchBox(mc);
                if (box != null) {
                    box.setValue("");
                }
                mc.player.closeContainer();
                cmd(mc, "effect give @s speed 600 1");
                cmd(mc, "effect give @s haste 600 1");
                cmd(mc, "gamemode survival");
            }
            case 165 -> mc.gui.setScreen(new InventoryScreen(mc.player));
            case 185 -> {
                check(mc.gui.screen() instanceof InventoryScreen, "inventori terbuka dengan efek");
                shot(mc, "dunia_efek");
            }
            case 190 -> {
                mc.player.closeContainer();
                cmd(mc, "gamemode creative");
                cfg.trackedChests.clear();
                TrackedChestState.invalidateColorCache();
                String server = TrackedChestState.resolveServerId(mc);
                String dim = mc.level.dimension().identifier().toString();
                var done = MinerAreaState.recordActivation(cfg, server, dim, -6, Y, -6, 3, 1L, false);
                MinerAreaState.toggleCompleted(cfg, done, false);
                MinerAreaState.recordActivation(cfg, server, dim, 2, Y, -6, 3, 2L, false);
                cmd(mc, "setblock 0 " + (Y + 6) + " 13 glass"); // tempat berdiri yang tinggi
                cmd(mc, "tp @s 0.5 " + (Y + 7) + " 13.3 180 28");
            }
            case 220 -> {
                check(MinerAreaState.bestNextCenter(cfg, mc) != null, "saran letak miner berikutnya ada");
                shot(mc, "dunia_miner");
            }
            // [isi-mesin] peti ganda bernama mesin meniru menu Propagation, supaya pencatat dan label teruji di semua versi
            case 230 -> {
                cfg.minerAreas.clear();
                String nbt = "{CustomName:\"Propagation\",Items:[{Slot:0b,id:\"minecraft:gray_stained_glass_pane\",count:1},"
                        + "{Slot:10b,id:\"minecraft:player_head\",count:1,components:{\"minecraft:custom_name\":\"Cultivation Plant: Coal\"}},"
                        + "{Slot:16b,id:\"minecraft:player_head\",count:1,components:{\"minecraft:custom_name\":\"Primal Plant: Earth\"}}]}";
                cmd(mc, "fill -4 " + Y + " 0 4 " + Y + " 0 air");
                cmd(mc, "setblock 0 " + Y + " 0 chest[facing=south,type=right]" + nbt);
                cmd(mc, "setblock 1 " + Y + " 0 chest[facing=south,type=left]{CustomName:\"Propagation\"}");
                cmd(mc, "setblock -2 " + Y + " 0 pink_concrete");
                cmd(mc, "tp @s 0.5 " + Y + " 2.6 180 25");
            }
            case 260 -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(
                    new Vec3(0.5, Y + 0.5, 0.94), Direction.SOUTH, new BlockPos(0, Y, 0), false));
            case 280 -> {
                check(mc.gui.screen() instanceof AbstractContainerScreen<?>, "mesin tiruan terbuka");
                mc.player.closeContainer();
            }
            case 310 -> {
                var e = SlimefunRecipeViewerClient.MACHINES.get(TrackedChestState.resolveServerId(mc),
                        mc.level.dimension().identifier().toString(), 0, Y, 0);
                check(e != null && e.names().equals(java.util.List.of("Coal", "Earth"))
                        && "No Genetic Nectar".equals(e.problem()), "isi mesin tercatat: " + (e == null ? null : e.names() + " " + e.problem()));
                check(e != null && "CLT_PLANT_COAL".equals(e.subjects.get(0).key), "tanaman dikenali");
                check(MachineLabelRenderer.shown()[0] == 1, "label mesin tampil");
                MachineLabelRenderer.highlight("coal", x -> x.matches("coal"));
            }
            case 330 -> {
                check(MachineLabelRenderer.shown()[1] == 1, "mesin tersorot");
                shot(mc, "dunia_mesin");
            }
            case 335 -> mc.gui.setScreen(new MachinesScreen(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY));
            case 350 -> shot(mc, "dunia_mesin_daftar");
            case 355 -> {
                mc.gui.setScreen(null);
                MachineLabelRenderer.clearHighlight();
                MachineScanner.start(mc, cfg, false);
                check(MachineScanner.isRunning(), "pemindai jalan");
            }
            case 480 -> {
                check(!MachineScanner.isRunning() && MachineScanner.readCount() == 0, "blok hiasan dilewati pemindai");
                // akuarium bertumpuk dari kaca: tiap label harus menempel di mesinnya sendiri, bukan di kaca di atasnya
                cmd(mc, "fill -4 " + Y + " 0 4 " + Y + " 0 air");
                cmd(mc, "fill -1 " + Y + " 0 1 " + (Y + 2) + " 0 light_blue_stained_glass");
                cmd(mc, "tp @s 0.5 " + Y + " 4.2 180 -5");
            }
            case 500 -> {
                String[][] fish = {{"LAPIS", "Lapis"}, {"REDSTONE", "Redstone"}, {"COAL", "Coal"}};
                for (int x = -1; x <= 1; x++) {
                    for (int y = 0; y < 3; y++) {
                        var e = new MachineMemory.Entry();
                        e.serverId = TrackedChestState.resolveServerId(mc);
                        e.dimension = mc.level.dimension().identifier().toString();
                        e.x = x;
                        e.y = Y + y;
                        e.z = 0;
                        e.kind = MachineMemory.Kind.AQUARIUM;
                        e.title = "Magic Aquarium";
                        e.block = "minecraft:light_blue_stained_glass";
                        for (int i = 0; i < 2; i++) {
                            e.subjects.add(new MachineMemory.Cell(null, fish[y][1] + " Fish", 1));
                        }
                        e.supply = new MachineMemory.Cell(null, "Fish Pellet", 64);
                        e.seenMs = System.currentTimeMillis();
                        SlimefunRecipeViewerClient.MACHINES.put(e);
                    }
                }
            }
            case 530 -> {
                Vec3 eye = mc.player.getEyePosition();
                check(MachineLabelRenderer.shown()[0] == 9, "sembilan label akuarium: " + MachineLabelRenderer.shown()[0]);
                check(MachineLabelRenderer.place(mc, new BlockPos(0, Y, 0), eye) == Direction.SOUTH
                        && MachineLabelRenderer.place(mc, new BlockPos(0, Y + 1, 0), eye) == Direction.SOUTH,
                        "di bawah kaca, label menempel di sisi depan mesinnya");
                check(MachineLabelRenderer.place(mc, new BlockPos(0, Y + 2, 0), eye) == Direction.UP, "tumpukan teratas berlabel di atas");
                shot(mc, "dunia_akuarium");
                // [pantau-mesin] akuarium di Hama Universe menerima Input Configurator, plugin lokal belum: pesannya ditiru
                String pbv = "{PublicBukkitValues:{\"slimefun:slimefun_item\":\"";
                cmd(mc, "clear");
                cmd(mc, "gamemode survival");
                cmd(mc, "item replace entity @s hotbar.0 with blaze_rod[custom_data=" + pbv
                        + "WF_INPUT_CONFIGURATOR\",\"slimeframe:wf_input_config_machine_id\":\"MF_MAGIC_AQUARIUM\"}}]");
                cmd(mc, "item replace entity @s hotbar.1 with cod[custom_name=\"Redstone Fish\",custom_data=" + pbv
                        + "MF_FISH_REDSTONE\"}}] 5");
                cmd(mc, "item replace entity @s hotbar.3 with brown_dye[custom_name=\"Fish Pellet\",custom_data=" + pbv
                        + "MF_PELLET\"}}] 64");
                cmd(mc, "item replace entity @s hotbar.2 with light_blue_stained_glass[custom_data=" + pbv + "MF_MAGIC_AQUARIUM\"}}] 3");
            }
            case 550 -> {
                if (aquarium(mc, 2) != null) { // sisa uji sebelumnya
                    SlimefunRecipeViewerClient.MACHINES.remove(aquarium(mc, 2));
                }
                mc.player.getInventory().setSelectedSlot(0);
                use(mc, -1);
            }
            case 554 -> use(mc, 0);
            case 558 -> { // dua klik cepat, semua pesannya tiba bersamaan; untuk mesin kedua pelletnya sudah habis
                String added = "{\"text\":\" was successfully added\",\"color\":\"green\"}]";
                for (int i = 0; i < 2; i++) {
                    cmd(mc, "tellraw @s [{\"text\":\"Redstone Fish\"}," + added);
                    cmd(mc, "tellraw @s [{\"text\":\"Redstone Fish\"}," + added);
                    cmd(mc, i == 0 ? "tellraw @s [{\"text\":\"Fish Pellet\"}," + added
                            : "tellraw @s {\"text\":\"Not enough items to fill the machine\"}");
                }
                cmd(mc, "clear @s cod 4");
                cmd(mc, "clear @s brown_dye");
            }
            case 575 -> {
                for (int x = -1; x <= 1; x++) {
                    var e = aquarium(mc, x);
                    boolean filled = x < 1;
                    check(e.names().equals(List.of(filled ? "Redstone Fish" : "Lapis Fish"))
                            && (!filled || "Filled".equals(e.how) && e.subjects.get(1).count == 1
                            && "MF_FISH_REDSTONE".equals(e.subjects.get(0).key) && (x == -1 ? e.supply != null && e.supply.count == 64
                            : e.supply == null && "No Fish Pellet".equals(e.problem()))),
                            "akuarium " + x + (filled ? " terisi" : " tidak berubah") + ": " + e.names() + " " + e.how);
                }
                use(mc, 1);
            }
            case 579 -> cmd(mc, "tellraw @s {\"text\":\"Configuration successfully set\",\"color\":\"green\"}");
            case 585 -> cmd(mc, "tellraw @s {\"text\":\"Coal Fish was successfully added\"}");
            case 595 -> {
                check(aquarium(mc, 1).names().equals(List.of("Lapis Fish")), "menyalin dan pesan tanpa klik tidak mengubah label");
                mc.player.getInventory().setSelectedSlot(2);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(
                        new Vec3(2, Y + 0.5, 0.5), Direction.EAST, new BlockPos(1, Y, 0), false));
            }
            case 600 -> check(aquarium(mc, 2) == null, "mesin baru belum ditandai sebelum server memastikan");
            case 625 -> {
                var e = aquarium(mc, 2);
                check(e != null && "Empty".equals(e.problem()) && "Placed".equals(e.how), "akuarium baru langsung Empty");
                cmd(mc, "tp @s 2.5 " + Y + " 2.6 180 25");
            }
            case 640 -> shot(mc, "dunia_akuarium_baru");
            // [progres-ikan] ditambah kumpulan ikan Slimefun di Refinery (64), jauh dari pemain
            case 645 -> {
                int n = 0;
                for (var d : id.arunika.sfrecipes.data.SlimefunData.loadFromClasspath().items().values()) {
                    if ("mf_fish_slimefun".equals(d.group()) && n < 12) {
                        var e = new MachineMemory.Entry();
                        e.serverId = TrackedChestState.resolveServerId(mc);
                        e.dimension = mc.level.dimension().identifier().toString();
                        e.x = 1000 + n++;
                        e.y = Y;
                        e.kind = MachineMemory.Kind.REFINERY;
                        e.title = "Magic Fish Refinery III (64)";
                        e.block = "minecraft:dark_prismarine";
                        e.subjects.add(new MachineMemory.Cell(d.key(), d.name(), 64));
                        SlimefunRecipeViewerClient.MACHINES.put(e);
                    }
                }
                mc.gui.setScreen(new MachinesScreen(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY));
            }
            case 650 -> press("tab:Aquarium progress");
            case 655 -> {
                check(label("All 3/285") && label("Vanilla 3/213") && label("Slimefun 0/72") && label("Not yet: 282"),
                        "progres Aquarium terhitung");
                check(label("row:Redstone Fish") && label("row:Lapis Fish") && !label("row:Iron Dust Fish"), "daftar ikan yang sudah masuk");
                shot(mc, "dunia_progres_aquarium");
                press("tab:Refinery progress");
            }
            case 660 -> {
                check(label("All 12/285") && label("Slimefun 12/72"), "progres Refinery terhitung");
                shot(mc, "dunia_progres_refinery");
                press("Not yet: 273");
            }
            case 665 -> {
                check(label("row:Lapis Fish") && label("row:Coal Fish"), "ikan yang sudah dibiakkan tampil dulu di daftar belum");
                shot(mc, "dunia_progres_belum");
                press("tab:Aquarium progress");
            }
            case 670 -> press("In an Aquarium: 3");
            case 675 -> press("row:Redstone Fish");
            case 690 -> check(mc.gui.screen() == null && "Redstone Fish".equals(MachineLabelRenderer.highlighted())
                    && MachineLabelRenderer.shown()[1] >= 2, "klik ikan menyorot mesinnya: " + MachineLabelRenderer.shown()[1]);
            case 695 -> {
                LOG.info("[e2e] HASIL pass={} fail={}", pass, fail);
                mc.stop();
            }
            default -> {
            }
        }
    }

    private static MachineMemory.Entry aquarium(Minecraft mc, int x) {
        return SlimefunRecipeViewerClient.MACHINES.get(TrackedChestState.resolveServerId(mc),
                mc.level.dimension().identifier().toString(), x, Y, 0);
    }

    private static void use(Minecraft mc, int x) {
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(
                new Vec3(x + 0.5, Y + 0.5, 1), Direction.SOUTH, new BlockPos(x, Y, 0), false));
    }

    private static void color(Minecraft mc, ViewerConfig cfg, int x, ChestColor color) {
        var target = TrackedChestState.fromWorldBlock(mc, mc.level, new BlockPos(x, Y, 0));
        TrackedChestState.setEntryColor(cfg, TrackedChestState.addOrUpdateTarget(cfg, target, false, false), color, false);
    }

    private static java.util.List<?> hits() {
        try {
            var f = MachinesScreen.class.getSuperclass().getDeclaredField("hits");
            f.setAccessible(true);
            return (java.util.List<?>) f.get(Minecraft.getInstance().gui.screen());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object part(Object hit, String name) {
        try {
            var m = hit.getClass().getDeclaredMethod(name);
            m.setAccessible(true);
            return m.invoke(hit);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean label(String label) {
        return hits().stream().anyMatch(h -> label.equals(part(h, "label")));
    }

    private void press(String label) {
        for (Object h : hits()) {
            if (label.equals(part(h, "label"))) {
                var r = (id.arunika.sfrecipes.ui.OverlayLayout.Rect) part(h, "area");
                Minecraft.getInstance().gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(
                        r.x() + r.w() / 2.0, r.y() + r.h() / 2.0, new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
                return;
            }
        }
        check(false, "tidak ada yang bisa diklik: " + label);
    }

    private static EditBox searchBox(Minecraft mc) {
        if (mc.gui.screen() == null) {
            return null;
        }
        return mc.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .findFirst().orElse(null);
    }

    /** Lewat pintu masuk yang sama dengan papan ketik asli, supaya penyaring ketikan mod ikut teruji. */
    private void type(Minecraft mc, char c) {
        try {
            var m = KeyboardHandler.class.getDeclaredMethod("charTyped", long.class, CharacterEvent.class);
            m.setAccessible(true);
            m.invoke(mc.keyboardHandler, mc.getWindow().handle(), new CharacterEvent(c));
        } catch (ReflectiveOperationException e) {
            check(false, "charTyped: " + e);
        }
    }

    private static void cmd(Minecraft mc, String command) {
        mc.player.connection.sendCommand(command);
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
