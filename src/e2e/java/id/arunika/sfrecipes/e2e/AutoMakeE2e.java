package id.arunika.sfrecipes.e2e;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.automake.AutoMakeController;
import id.arunika.sfrecipes.automake.AutoMakeStations;
import id.arunika.sfrecipes.automake.MachineReader;
import id.arunika.sfrecipes.automake.MachineScanner;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.StationEntry;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.State;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.mixin.AbstractContainerScreenAccessor;
import id.arunika.sfrecipes.render.MachineLabelRenderer;
import id.arunika.sfrecipes.ui.CraftPlannerScreen;
import id.arunika.sfrecipes.ui.MachinesScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * [automake-e2e] Uji AutoMake di Paper sungguhan: klien menaruh Fast Machine, Fluffy Barrel, peti, dan sumber
 * daya, menandainya lewat tombol di menu, lalu menjalankan AutoMake dan menghitung hasilnya.
 * Jalankan lewat src/e2e/uji_automake.py. Tidak ikut ke jar.
 */
public final class AutoMakeE2e implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("automake-e2e");
    private static final int Y = -60;

    private record Step(String name, Runnable start, BooleanSupplier done, int limit) {
    }

    private final List<Step> steps = new ArrayList<>();
    private int at = -1;
    private int ticks;
    private int stopAt;
    private int dustBefore;
    private int lateMenus;
    private int pass;
    private int fail;
    private Minecraft mc;
    private ViewerConfig cfg;

    @Override
    public void onInitializeClient() {
        if ("paket".equals(System.getenv("SFR_E2E"))) {
            PackE2e pack = new PackE2e();
            ClientTickEvents.START_CLIENT_TICK.register(pack::before);
            ClientTickEvents.END_CLIENT_TICK.register(pack::tick);
            return;
        }
        if ("planner".equals(System.getenv("SFR_E2E"))) {
            PlannerE2e planner = new PlannerE2e();
            ClientTickEvents.END_CLIENT_TICK.register(planner::tick);
            return;
        }
        if ("dunia".equals(System.getenv("SFR_E2E"))) {
            DuniaE2e dunia = new DuniaE2e();
            ClientTickEvents.END_CLIENT_TICK.register(dunia::tick);
            return;
        }
        String mode = String.valueOf(System.getenv("SFR_E2E"));
        if (mode.startsWith("wiki") || mode.equals("ponder")) {
            WikiE2e wiki = new WikiE2e();
            ClientTickEvents.END_CLIENT_TICK.register(wiki::tick);
            return;
        }
        if ("hud".equals(System.getenv("SFR_E2E"))) {
            HudE2e hud = new HudE2e();
            ClientTickEvents.END_CLIENT_TICK.register(hud::tick);
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        if (client.player == null || client.level == null) {
            return;
        }
        if (at < 0) {
            mc = client;
            cfg = SlimefunRecipeViewerClient.CONFIG;
            script();
            at = 0;
            ticks = -60;
        }
        if (at >= steps.size()) {
            return;
        }
        if (stopAt > 0) {
            if (--stopAt == 0) {
                finish();
            }
            return;
        }
        Step s = steps.get(at);
        ticks++;
        if ("foto".equals(System.getenv("SFR_E2E"))) {
            mc.gui.hud.getChat().clearMessages(false); // pesan perintah jangan ikut terfoto
        }
        if (ticks < 0) {
            return;
        }
        if (ticks == 0) {
            LOG.info("[e2e] langkah {} {}", at, s.name());
            s.start().run();
            return;
        }
        boolean ok = s.done().getAsBoolean();
        if (!ok && ticks > s.limit()) {
            dump();
            shot("automake_gagal");
            check(false, "langkah '" + s.name() + "' kehabisan waktu, status=" + AutoMakeController.statusText());
            stopAt = 20; // beri waktu foto tersimpan
            return;
        }
        if (ok) {
            at++;
            ticks = -1;
        }
    }

    // ------------------------------------------------------------------ naskah uji

    private void script() {
        cfg.autoMakeStations.clear();
        cfg.trackedChests.clear();
        cfg.autoMakeActionDelay = 5;
        cfg.autoMakeMoveDelay = 2;
        add("siapkan lahan", () -> {
            cmd("gamemode survival");
            cmd("difficulty peaceful");
            cmd("time set day");
            cmd("clear");
            cmd("fill -6 " + Y + " -1 6 " + (Y + 4) + " 6 air");
            cmd("fill -6 " + Y + " -1 6 " + (Y + 4) + " -1 stone");
            cmd("tp AutoTest 0.5 " + Y + " 2.6 180 0");
            cmd("sf research AutoTest all");
        }, () -> ticks > 100, 140);

        if ("nama".equals(System.getenv("SFR_E2E"))) {
            nameScript();
            return;
        }
        if ("mesin".equals(System.getenv("SFR_E2E"))) {
            machineScript();
            return;
        }
        if ("grid".equals(System.getenv("SFR_E2E"))) {
            gridScript();
            return;
        }
        if ("guide".equals(System.getenv("SFR_E2E"))) {
            guideScript();
            return;
        }
        if ("alat".equals(System.getenv("SFR_E2E"))) {
            toolScript();
            return;
        }
        if ("ipn".equals(System.getenv("SFR_E2E"))) {
            slotLockScript();
            return;
        }
        if ("pinggir".equals(System.getenv("SFR_E2E"))) {
            edgeScript();
            return;
        }
        if ("network".equals(System.getenv("SFR_E2E"))) {
            networkScript();
            return;
        }
        if ("kartu".equals(System.getenv("SFR_E2E"))) {
            cardScript();
            return;
        }
        if ("lanjut".equals(System.getenv("SFR_E2E"))) {
            pauseScript();
            return;
        }
        if ("foto".equals(System.getenv("SFR_E2E"))) {
            photoScript();
            return;
        }
        if ("warna".equals(System.getenv("SFR_E2E"))) {
            colorScript();
            return;
        }
        if ("sisa".equals(System.getenv("SFR_E2E"))) {
            leftoverScript();
            return;
        }
        if ("penuh".equals(System.getenv("SFR_E2E"))) { // mode singkat, hanya skenario Optic Cable
            place("FM_FAST_ENHANCED_CRAFTING_TABLE", -2, 0);
            place("ENERGY_REGULATOR", 0, 0);
            place("IE_INFINITY_PANEL", 3, 0);
            openAt(-2, 0, "tandai mesin", this::clickMark, () -> ticks > 5);
            add("penyangga", () -> cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]"), () -> ticks > 20, 40);
            add("catat penyangga", () -> track(-3, 1, true), () -> ticks > 5, 20);
            handScript();
            crowdedScript(10, 100);
            crowdedScript(25, 50);
            add("selesai", this::finish, () -> true, 5);
            return;
        }
        place("FM_FAST_SMELTERY", -3, 0);
        place("FM_FAST_ENHANCED_CRAFTING_TABLE", -2, 0);
        place("FM_FAST_GRIND_STONE", -1, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("FM_FAST_ORE_CRUSHER", 1, 0);
        place("FM_FAST_COMPRESSOR", 2, 0);
        String[] dusts = {"ALUMINUM_DUST", "COPPER_DUST", "SILVER_DUST", "TIN_DUST"};
        for (int i = 0; i < dusts.length; i++) {
            place("MINI_FLUFFY_BARREL", -2 + i, 1);
        }
        add("peti", () -> {
            cmd("setblock 2 " + (Y + 1) + " 0 chest[facing=south]");
            cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]");
            cmd("clear");
            give("minecraft:iron_pickaxe", 8);
            give("minecraft:lava_bucket", 8);
            give("minecraft:water_bucket", 8);
            give("minecraft:smooth_stone", 48);
            give("minecraft:sandstone", 32);
            give("minecraft:stone_bricks", 32);
        }, () -> ticks > 30, 60);
        openAt(2, 1, "isi peti", () -> { }, () -> moveAll());
        for (int i = 0; i < dusts.length; i++) {
            String dust = dusts[i];
            fillBarrel(-2 + i, 1, dust, 1000);
        }
        for (int x : new int[]{-3, -2, -1, 1, 2}) {
            openAt(x, 0, "tandai mesin " + x, this::clickMark, () -> ticks > 5);
        }
        add("cek tanda", () -> {
            track(2, 1, false);
            track(-3, 1, true);
            check(cfg.autoMakeStations.size() == 9, "9 blok ditandai lewat tombol (" + cfg.autoMakeStations.size() + ")");
            StationEntry b = cfg.autoMakeStations.stream().filter(e -> "ALUMINUM_DUST".equals(e.type)).findFirst().orElse(null);
            check(b != null && b.stored == 1000, "isi barrel terbaca 1000 Aluminum Dust (" + (b == null ? "-" : b.stored) + ")");
        }, () -> ticks > 5, 20);

        // --- tanpa daya: klik ditolak, bahan utuh, dan menutup menu menghentikan AutoMake
        run("tanpa daya", "BRONZE_INGOT", 1, () -> {
            cmd("clear");
            cmd("sf give AutoTest COPPER_INGOT 1");
        }, () -> AutoMakeController.statusText().contains("energy"), 20 * 40, () -> { });
        add("tutup menu", () -> mc.player.closeContainer(), () -> !AutoMakeController.isRunning() && ticks > 20, 60);
        add("cek tanpa daya", () -> {
            check(AutoMakeController.statusText().contains("menu was closed"), "menutup menu menghentikan AutoMake");
            check(count("BRONZE_INGOT") == 0, "tanpa daya tidak ada hasil");
        }, () -> true, 5);
        openAt(-3, 0, "ambil sisa di smeltery", () -> { }, this::moveAllOut);
        place("IE_INFINITY_PANEL", 3, 0);

        // --- bahan kurang: ditolak sebelum memakan apa pun
        run("bahan kurang", "BILLON_INGOT", 5000, () -> cmd("clear"), () -> !AutoMakeController.isRunning(), 20 * 60,
                () -> check(AutoMakeController.statusText().startsWith("Missing within 32 blocks") && AutoMakeController.totalCrafts() == 0,
                        "bahan kurang ditolak di awal: " + AutoMakeController.statusText()));

        // --- 5 mesin, 10 langkah, bahan dari peti dan barrel
        run("lima mesin", "SMG_GENERATOR_SAND_X8", 1, () -> cmd("clear"), () -> !AutoMakeController.isRunning(), 20 * 240, () -> {
            check(AutoMakeController.lastRunSucceeded(), "rencana 5 mesin selesai: " + AutoMakeController.statusText());
            check(AutoMakeController.scannedPlaces() == 5, "membaca 3 barrel + 2 peti, Tin Dust dilewati ("
                    + AutoMakeController.scannedPlaces() + ")");
            check(count("SMG_GENERATOR_SAND_X8") == 1, "hasil tepat 1 (" + count("SMG_GENERATOR_SAND_X8") + ")");
            check(count("BILLON_INGOT") == 0 && count("DURALUMIN_INGOT") == 0, "bahan antara habis terpakai");
            int silver = stored("SILVER_DUST") + count("SILVER_DUST") + chest("SILVER_DUST");
            check(silver == 1000 - 64, "Silver Dust terpakai tepat 64 (sisa " + silver + ": barrel " + stored("SILVER_DUST")
                    + ", inventori " + count("SILVER_DUST") + ", peti " + chest("SILVER_DUST") + ")");
        });

        // --- lebih dari 512 craft, inventori sesak, jumlah harus tepat
        run("600 ingot", "TIN_INGOT", 600, () -> {
            cmd("clear");
            give("minecraft:dirt", 64 * 22);
            dustBefore = stored("TIN_DUST"); // uji tanpa daya sudah mengambil satu tumpukan
        }, () -> !AutoMakeController.isRunning(), 20 * 240, () -> {
            check(AutoMakeController.lastRunSucceeded(), "600 Tin Ingot selesai: " + AutoMakeController.statusText());
            check(AutoMakeController.scannedPlaces() == 3, "membaca 1 barrel + 2 peti ("
                    + AutoMakeController.scannedPlaces() + ")");
            int total = count("TIN_INGOT") + chest("TIN_INGOT");
            check(total == 600, "Tin Ingot tepat 600 (" + total + ", di peti penyangga " + chest("TIN_INGOT") + ")");
            check(stored("TIN_DUST") + count("TIN_DUST") + chest("TIN_DUST") == dustBefore - 600, "Tin Dust terpakai tepat 600 dari " + dustBefore + " (sisa "
                    + (stored("TIN_DUST") + count("TIN_DUST") + chest("TIN_DUST")) + ")");
            check(dustBefore == 1000 - 64, "catatan barrel sesudah dibuka ulang tepat 936 (" + dustBefore + ")");
            check(count("minecraft:dirt") == 64 * 22, "barang lain di inventori tidak disentuh");
        });
        // --- target yang juga bahan target lain: yang sudah jadi tidak boleh dimakan
        run("dua target", "COPPER_INGOT", 5, () -> {
            cmd("clear");
            cmd("sf give AutoTest COPPER_INGOT 2");
        }, () -> !AutoMakeController.isRunning(), 20 * 60, () -> {
            check(AutoMakeController.lastRunSucceeded(), "dua target selesai: " + AutoMakeController.statusText());
            int bronze = count("BRONZE_INGOT") + chest("BRONZE_INGOT");
            int copper = count("COPPER_INGOT") + chest("COPPER_INGOT");
            check(bronze == 3, "Bronze tepat 3 (" + bronze + ")");
            check(copper == 5, "Copper total tepat 5, 2 lama ikut dihitung (" + copper + ")");
        });
        // --- [planner-target] Start sekali lagi dengan rencana yang sama tidak membuat apa pun
        run("dua target lagi", "COPPER_INGOT", 5, () -> { }, () -> !AutoMakeController.isRunning(), 20 * 60, () -> {
            check(AutoMakeController.lastRunSucceeded() && AutoMakeController.totalCrafts() == 0,
                    "Start ulang tidak membuat lagi: " + AutoMakeController.statusText());
            var hud = PlannerState.computeNow(mc, id.arunika.sfrecipes.SlimefunRecipeViewerClient.INDEX,
                    id.arunika.sfrecipes.SlimefunRecipeViewerClient.STACK_FACTORY, cfg);
            check(hud.steps().stream().allMatch(s -> s.toCraft() <= 0), "checklist planner selesai semua");
        });
        crowdedScript(25, 50);
        // --- [e2e-jalan] barrel 20 blok dari mesin, di balik tembok dan undakan
        add("siapkan lahan jauh", () -> {
            cmd("setblock 20 " + Y + " -1 stone");
            cmd("tp AutoTest 20.5 " + Y + " 2.6 180 0");
        }, () -> ticks > 40, 60);
        place("MINI_FLUFFY_BARREL", 20, 0);
        fillBarrel(20, 0, "ZINC_DUST", 300);
        add("tembok dan undakan", () -> {
            cmd("fill 10 " + Y + " -8 10 " + (Y + 2) + " 5 stone");
            cmd("fill 14 " + Y + " -16 14 " + Y + " 16 stone");
        }, () -> ticks > 10, 20);
        run("jalan", "BRASS_INGOT", 10, () -> cmd("clear"), () -> !AutoMakeController.isRunning(), 20 * 180, () -> {
            check(AutoMakeController.lastRunSucceeded(), "berjalan selesai: " + AutoMakeController.statusText());
            check(count("BRASS_INGOT") == 10, "Brass tepat 10 (" + count("BRASS_INGOT") + ")");
            check(AutoMakeController.walkCount() >= 2, "berjalan bolak-balik (" + AutoMakeController.walkCount() + "x)");
            int wall = 0;
            for (BlockPos p : BlockPos.betweenClosed(10, Y, -8, 10, Y + 2, 5)) {
                wall += mc.level.getBlockState(p).isAir() ? 0 : 1;
            }
            check(wall == 3 * 14, "tembok utuh (" + wall + " dari 42)");
            check(!mc.options.keyUp.isDown() && !mc.options.keyJump.isDown(), "tombol gerak dilepas");
        });
        // --- catatan barrel salah: baru ketahuan sesudah tempat yang ditunda ikut diperiksa
        run("catatan salah", "BRASS_INGOT", 1, () -> {
            cmd("clear");
            StationEntry z = cfg.autoMakeStations.stream().filter(e -> e.x == 20).findFirst().orElseThrow();
            z.type = "GOLD_DUST";
            z.stored = 5;
        }, () -> !AutoMakeController.isRunning(), 20 * 120, () -> check(AutoMakeController.lastRunSucceeded()
                && count("BRASS_INGOT") == 1, "catatan barrel yang salah ditemukan sendiri: " + AutoMakeController.statusText()));
        // --- berhenti di tengah jalan harus melepas tombol
        run("berhenti", "BRASS_INGOT", 1, () -> {
            cmd("clear");
            cmd("tp AutoTest 20.5 " + Y + " 2.6 180 0");
        }, () -> {
            if (AutoMakeController.statusText().startsWith("Walking") && mc.player.getX() < 18) {
                AutoMakeController.stop(mc, "Stopped by you");
            }
            return !AutoMakeController.isRunning();
        }, 20 * 60, () -> {
            check(AutoMakeController.statusText().equals("Stopped by you"), "bisa dihentikan saat berjalan");
            check(!mc.options.keyUp.isDown(), "tombol maju dilepas saat dihentikan");
        });
        add("cek diam", () -> check(mc.player.getDeltaMovement().horizontalDistance() < 0.01,
                "pemain diam sesudah dihentikan"), () -> true, 5);
        // --- barrel terkurung kaca: ditolak, bukan menabrak-nabrak
        run("buntu", "BRASS_INGOT", 1, () -> {
            cmd("clear");
            // [e2e-sisa] sisa Zinc Dust sudah dikembalikan ke penyangga, jadi kosongkan supaya benar-benar buntu
            cmd("setblock -3 " + (Y + 1) + " 0 air");
            cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]");
            cmd("tp AutoTest 0.5 " + Y + " 2.6 180 0");
            cmd("fill 17 " + (Y - 1) + " -2 23 " + (Y + 3) + " 5 glass outline");
        }, () -> !AutoMakeController.isRunning(), 20 * 60, () -> check(AutoMakeController.statusText().contains("no path to Fluffy Barrel")
                && AutoMakeController.totalCrafts() == 0, "barrel terkurung ditolak: " + AutoMakeController.statusText()));
        run("jalan mati", "BRASS_INGOT", 1, () -> {
            cfg.autoMakeWalkRange = 0;
        }, () -> !AutoMakeController.isRunning(), 20 * 60, () -> {
            check(AutoMakeController.statusText().startsWith("Missing within reach") && AutoMakeController.walkCount() == 0,
                    "mode jalan mati tetap di tempat: " + AutoMakeController.statusText());
            cfg.autoMakeWalkRange = 32;
        });
        add("foto layar", () -> mc.gui.setScreen(autoMakeTab()), () -> {
            if (ticks == 20) {
                shot("automake_layar");
            }
            return ticks > 30;
        }, 60);
        add("selesai", this::finish, () -> true, 5);
    }

    // ------------------------------------------------------------------ alat bantu

    /** [e2e-tangan] Item yang dilaporkan menghalangi peti terbuka: hotbar penuh item itu, peti harus tetap terbuka. */
    private void handScript() {
        for (String id : new String[]{"NTW_OPTIC_CABLE", "NTW_OPTIC_GLASS", "NTW_SYNTHETIC_EMERALD_SHARD", "COPPER_WIRE",
                "CARBONADO", "CARBON", "COMPRESSED_CARBON", "CARBON_CHUNK", "ELECTRO_MAGNET"}) {
            add("pegang " + id, () -> {
                cmd("clear");
                cmd("sf give AutoTest " + id + " 576");
                mc.player.getInventory().setSelectedSlot(0);
            }, () -> count(id) >= 576 && ticks > 10, 100);
            BlockPos pos = new BlockPos(-3, Y + 1, 0);
            add("klik langsung " + id, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    AutoMakeStations.visibleHit(mc, pos)), () -> ticks > 15, 30);
            add("catat " + id, () -> {
                LOG.info("[e2e] INFO memegang {}: peti {}", id,
                        mc.gui.screen() instanceof AbstractContainerScreen<?> ? "terbuka" : "TIDAK terbuka");
                mc.player.closeContainer();
            }, () -> ticks > 5, 20);
            add("klik tangan kosong " + id, () -> {
                mc.player.getInventory().setSelectedSlot(0);
                check(AutoMakeStations.freeHand(mc, java.util.Set.of(id)) && mc.player.getMainHandItem().isEmpty(),
                        id + ": tangan dikosongkan");
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, AutoMakeStations.visibleHit(mc, pos));
            }, () -> ticks > 15, 30);
            add("periksa " + id, () -> {
                check(mc.gui.screen() instanceof AbstractContainerScreen<?>, id + ": peti terbuka");
                mc.player.closeContainer();
                check(count(id) == 576, id + ": tidak ada yang hilang (" + count(id) + ")");
            }, () -> ticks > 5, 20);
        }
    }

    /**
     * @param junk tumpukan tanah yang memenuhi inventori; 25 membuat isi mesin (10 tumpukan) tidak muat sekaligus
     */
    private void crowdedScript(int junk, int crafts) {
        // --- [e2e-penuh] kejadian di server: hasil 16 per craft, inventori sesak, sebagian bahan tertinggal di mesin
        add("kaca untuk mesin", () -> {
            cmd("clear");
            cmd("setblock -3 " + (Y + 1) + " 0 air");
            cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]");
            cmd("sf give AutoTest NTW_OPTIC_GLASS 640");
        }, () -> count("NTW_OPTIC_GLASS") >= 640, 100);
        openAt(-2, 0, "titip bahan di mesin", () -> { }, this::moveAll);
        run("penuh " + junk, "NTW_OPTIC_CABLE", crafts * 16, () -> {
            give("minecraft:dirt", 64 * junk);
            cmd("sf give AutoTest COPPER_WIRE 256");
            cmd("sf give AutoTest NTW_SYNTHETIC_EMERALD_SHARD 128");
        }, () -> !AutoMakeController.isRunning(), 20 * 180, () -> {
            check(AutoMakeController.lastRunSucceeded() && AutoMakeController.totalCrafts() == crafts,
                    "Optic Cable dengan inventori sesak: " + AutoMakeController.statusText());
            int cable = count("NTW_OPTIC_CABLE") + chest("NTW_OPTIC_CABLE");
            check(cable == crafts * 16, "Optic Cable tepat " + crafts * 16 + " (" + cable + ", di penyangga " + chest("NTW_OPTIC_CABLE") + ")");
            int glass = count("NTW_OPTIC_GLASS") + chest("NTW_OPTIC_GLASS");
            int wire = count("COPPER_WIRE") + chest("COPPER_WIRE");
            int shard = count("NTW_SYNTHETIC_EMERALD_SHARD") + chest("NTW_SYNTHETIC_EMERALD_SHARD");
            check(glass == 640 - 6 * crafts && wire == 256 - 2 * crafts && shard == 128 - crafts, "sisa bahan kembali semua (" + glass + ", " + wire + ", " + shard + ")");
            check(count("minecraft:dirt") == 64 * junk, "barang lain tidak ikut disimpan");
        });
        add("kosongkan penyangga", () -> {
            cmd("clear");
            cmd("setblock -3 " + (Y + 1) + " 0 air");
            cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]");
        }, () -> ticks > 10, 20);
    }

    private int mostTools;

    /** [e2e-alat] Mode SFR_E2E=alat: Diamond Hoe dan Axe dibuat di Fast Crafting Table lalu langsung dipakai. */
    /** [resep-guide] Baca resep dari Guide server, bandingkan dengan data asli, lalu buat salah satunya. */
    private void guideScript() {
        GuideE2e guide = new GuideE2e(mc);
        String made = GuideE2e.CRAFTED;
        String drive = "NTW_EXPANSION_ASSEMBLY_DRIVE";
        List<String> wrong = new ArrayList<>();
        int[] read = {0, 0};
        add("sembunyikan item", () -> {
            cmd("sf research AutoTest reset");
            try {
                guide.hide();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            check(SlimefunRecipeViewerClient.INDEX.getRecipesFor(drive).isEmpty(), "item uji tidak ada di data mod");
        }, () -> ticks > 30, 60);
        add("bahan terkunci", () -> guide.search(mc, GuideE2e.LOCKED), () -> {
            boolean ok = guide.opened(mc, GuideE2e.LOCKED, ticks);
            if (ok) {
                shot("guide_terkunci");
            }
            return ok;
        }, 200);
        add("cek terkunci", () -> check("LOCKED".equals(GuideE2e.status(mc))
                && SlimefunRecipeViewerClient.INDEX.getRecipesFor(GuideE2e.LOCKED).isEmpty(),
                "resep dengan bahan terkunci tidak disimpan"), () -> true, 5);
        add("buka research", () -> cmd("sf research AutoTest all"), () -> ticks > 160, 180);
        // halaman resep milik Networks (judul = nama item, tanpa ID): satu klik pada tombolnya harus menyimpan resepnya
        add("telusuri menu Networks", () -> guide.walkFrom(mc), () -> ticks % 10 == 0
                && guide.walk(mc, "networks expansion", "cell storage", "assembly drive"), 400);
        add("menu Networks tanpa ID", () -> { }, () -> ticks > 40, 60);
        add("klik tombol simpan", () -> {
            shot("guide_networks");
            var s = mc.gui.screen();
            check(s != null && s.getTitle().getString().contains("Assembly Drive")
                    && SlimefunRecipeViewerClient.INDEX.getRecipesFor(drive).isEmpty(),
                    "halaman Networks terbuka dan belum disimpan: " + (s == null ? "-" : s.getTitle().getString()));
            if (s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> c) {
                int top = ((id.arunika.sfrecipes.mixin.AbstractContainerScreenAccessor) c).sfrecipes$getTopPos();
                net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(c).invoker().allowMouseClick(c,
                        new net.minecraft.client.input.MouseButtonEvent(c.width / 2.0, Math.max(1, top - 17) + 7,
                                new net.minecraft.client.input.MouseButtonInfo(0, 0)));
            }
        }, () -> !SlimefunRecipeViewerClient.INDEX.getRecipesFor(drive).isEmpty(), 100);
        add("cek tombol simpan", () -> {
            String diff = guide.diff(drive);
            check(diff.isEmpty(), "satu klik di halaman Networks menyimpan resep yang sama dengan data asli " + diff);
            shot("guide_networks2");
        }, () -> true, 5);
        for (String key : guide.hidden) {
            boolean[] ok = {false};
            add("baca " + key, () -> {
                ok[0] = false;
                guide.search(mc, key);
            }, () -> {
                ok[0] = guide.opened(mc, key, ticks);
                if (ok[0] && key.equals(drive)) {
                    shot("guide_tersimpan");
                }
                return ok[0] || ticks > 60;
            }, 80);
            add("cek " + key, () -> {
                String diff = ok[0] ? guide.diff(key) : "halaman tidak terbuka";
                boolean must = key.startsWith("NTW_") || key.equals(GuideE2e.LOCKED);
                if (ok[0]) {
                    read[0]++;
                }
                if (diff.isEmpty()) {
                    read[1]++;
                } else {
                    wrong.add(key);
                    LOG.info("[e2e] BEDA {} {}", key, diff);
                }
                if (must) {
                    check(diff.isEmpty(), "resep " + key + " sama dengan data asli " + diff);
                }
            }, () -> true, 5);
        }
        add("ringkas baca", () -> {
            LOG.info("[e2e] BACA terbuka={} sama={} dari={} beda={}", read[0], read[1], guide.hidden.size(), wrong);
            check(read[0] >= 8, "banyak halaman terbaca (" + read[0] + ")");
            mc.player.closeContainer();
        }, () -> ticks > 5, 20);
        add("daftar resep Guide", () -> mc.gui.setScreen(new id.arunika.sfrecipes.ui.GuideRecipesScreen(null,
                SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY)), () -> {
            if (ticks == 10) {
                check(GuideE2e.click(mc.gui.screen(), "Export"), "tombol Export ada");
            }
            if (ticks == 20) {
                shot("guide_daftar");
                String out = SlimefunRecipeViewerClient.LEARNED.export();
                try {
                    check(java.nio.file.Files.readString(mc.gameDirectory.toPath().resolve("slimefun-recipe-viewer-export.json"))
                            .equals(out), "berkas ekspor tersimpan utuh");
                } catch (java.io.IOException e) {
                    check(false, "ekspor: " + e);
                }
                check(mc.keyboardHandler.getClipboard().equals(out), "ekspor tersalin");
                check(!out.contains("AutoTest") && !out.contains("127.0.0.1"), "ekspor tanpa nama pemain dan alamat server");
            }
            return ticks > 30;
        }, 60);
        add("resep di Viewer", () -> GuideE2e.click(mc.gui.screen(), "row:Core of Life"), () -> {
            if (ticks == 15) {
                check(mc.gui.screen() instanceof id.arunika.sfrecipes.ui.RecipeViewerScreen, "klik baris membuka Recipe Viewer");
                shot("guide_resep");
            }
            return ticks > 25;
        }, 60);
        add("pengaturan", () -> mc.gui.setScreen(new id.arunika.sfrecipes.ui.ViewerConfigScreen(null)), () -> {
            if (ticks == 10) {
                shot("guide_pengaturan");
            }
            return ticks > 20;
        }, 60);
        add("tutup layar", () -> mc.gui.setScreen(null), () -> ticks > 5, 20);

        // AutoMake membuat item yang resepnya hanya diketahui dari Guide
        place("FM_FAST_EXPANSION_WORKBENCH", -2, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 2, 0);
        openAt(-2, 0, "tandai mesin", this::clickMark, () -> ticks > 5);
        run("resep Guide", made, 2, () -> {
            cmd("clear");
            java.util.Map<String, Integer> need = new java.util.LinkedHashMap<>();
            guide.fullIndex.getRecipesFor(made).getFirst().grid().stream().filter(java.util.Objects::nonNull)
                    .forEach(s -> need.merge(s.id(), s.count() * 2, Integer::sum));
            need.forEach((k, n) -> cmd("sf give AutoTest " + k + " " + n));
        }, () -> !AutoMakeController.isRunning(), 20 * 60, () -> check(AutoMakeController.lastRunSucceeded() && count(made) == 2,
                "AutoMake membuat 2 " + made + ": " + AutoMakeController.statusText() + " (" + count(made) + ")"));

        add("lupakan semua", () -> mc.gui.setScreen(new id.arunika.sfrecipes.ui.GuideRecipesScreen(null,
                SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY)), () -> {
            if (ticks == 10) {
                GuideE2e.click(mc.gui.screen(), "Forget all");
                check(!SlimefunRecipeViewerClient.LEARNED.keys().isEmpty(), "klik pertama belum menghapus");
            }
            if (ticks == 20) {
                GuideE2e.click(mc.gui.screen(), "Click again");
                check(SlimefunRecipeViewerClient.LEARNED.keys().isEmpty()
                        && SlimefunRecipeViewerClient.INDEX.getRecipesFor(made).isEmpty(), "klik kedua menghapus semuanya");
            }
            return ticks > 25;
        }, 60);
        add("selesai", this::finish, () -> true, 5);
    }

    private void toolScript() {
        String hoe = "minecraft:diamond_hoe";
        String axe = "minecraft:diamond_axe";
        place("FM_FAST_ENHANCED_CRAFTING_TABLE", -2, 0);
        place("FM_FAST_CRAFTING_TABLE", -1, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 2, 0);
        openAt(-2, 0, "tandai meja Slimefun", this::clickMark, () -> ticks > 5);
        add("penyangga", () -> {
            cmd("setblock -2 " + (Y + 1) + " 0 barrel[facing=south]");
            cfg.preferredRecipes.put(hoe, "vanilla:diamond_hoe");
            cfg.preferredRecipes.put(axe, "vanilla:diamond_axe");
        }, () -> ticks > 20, 40);
        add("catat penyangga", () -> track(-2, 1, true), () -> ticks > 5, 20);

        run("tanpa meja", "PROGRAMMABLE_ANDROID_FARMER", 40, () -> toolMaterials("PROGRAMMABLE_ANDROID", 40),
                () -> !AutoMakeController.isRunning(), 20 * 60, () -> check(AutoMakeController.statusText().contains("Fast Crafting Table")
                        && AutoMakeController.totalCrafts() == 0, "meja belum ditandai: " + AutoMakeController.statusText()));
        add("kosongkan tangan", () -> cmd("clear"), () -> ticks > 10, 20);
        openAt(-1, 0, "tandai Fast Crafting Table", this::clickMark, () -> ticks > 5);
        add("cek tanda alat", () -> check(cfg.autoMakeStations.stream().anyMatch(e -> "VANILLA_CRAFTING_TABLE".equals(e.type)),
                "Fast Crafting Table bisa ditandai"), () -> true, 5);

        // bahan dibawa di inventori; alat milik pemain (dipakai / di-enchant) tidak boleh ikut
        runTools("cangkul", "PROGRAMMABLE_ANDROID_FARMER", 40, hoe, () -> toolMaterials("PROGRAMMABLE_ANDROID", 40), 0, () -> {
            check(have("PROGRAMMABLE_ANDROID") == 0 && have("ELECTRIC_MOTOR") == 128 - 40, "bahan Android tepat ("
                    + have("PROGRAMMABLE_ANDROID") + ", " + have("ELECTRIC_MOTOR") + ")");
            check(have("minecraft:diamond") == 320 - 160 && have("minecraft:stick") == 320 - 160, "Diamond dan Stick tersisa tepat 160 ("
                    + have("minecraft:diamond") + ", " + have("minecraft:stick") + ")");
        });
        runTools("kapak sesak", "TREE_GROWTH_ACCELERATOR", 30, axe, () -> {
            cmd("sf give AutoTest CARBONADO 30");
            cmd("sf give AutoTest MAGNESIUM_SALT 60");
            cmd("sf give AutoTest BIG_CAPACITOR 30");
            cmd("sf give AutoTest ELECTRIC_MOTOR 64");
            give("minecraft:diamond", 128);
            give("minecraft:stick", 128);
            give("minecraft:dirt", 64 * 18);
        }, 18, () -> check(count("minecraft:dirt") == 64 * 18, "barang lain tidak disentuh"));
        add("foto planner", () -> {
            PlannerState.clearPlan(cfg, false);
            cfg.preferredRecipes.remove(axe);
            PlannerState.setTarget(cfg, "DYNATECH_GROWTH_CHAMBER_MARK_2_X64", 4, false);
            mc.gui.setScreen(new CraftPlannerScreen(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY, null, 1));
        }, () -> {
            if (ticks == 20) {
                shot("alat_planner");
            }
            return ticks > 30;
        }, 60);
        add("selesai", this::finish, () -> true, 5);
    }

    private void toolMaterials(String extra, int n) {
        cmd("clear");
        cmd("sf give AutoTest " + extra + " " + n);
        cmd("sf give AutoTest ELECTRIC_MOTOR 128");
        give("minecraft:diamond", 320);
        give("minecraft:stick", 320);
    }

    private int have(String key) {
        return count(key) + chest(key);
    }

    private void runTools(String name, String key, int qty, String tool, Runnable items, int junk, Runnable verify) {
        run(name, key, qty, () -> {
            cmd("clear");
            cmd("setblock -2 " + (Y + 1) + " 0 air");
            cmd("setblock -2 " + (Y + 1) + " 0 barrel[facing=south]");
            items.run();
            cmd("give AutoTest " + tool + "[damage=5]");
            cmd("give AutoTest " + tool + "[enchantments={efficiency:3}]");
            mostTools = 0;
        }, () -> {
            mostTools = Math.max(mostTools, count(tool));
            return !AutoMakeController.isRunning();
        }, 20 * 240, () -> {
            check(AutoMakeController.lastRunSucceeded(), name + " selesai: " + AutoMakeController.statusText());
            check(have(key) == qty, name + ": hasil tepat " + qty + " (" + have(key) + ")");
            check(count(tool) == 2 && chest(tool) == 0, name + ": dua alat pemain utuh, tidak ada alat sisa (" + count(tool) + ", " + chest(tool) + ")");
            check(mostTools > 3 && mostTools <= 36 - junk, name + ": paling banyak membawa " + mostTools + " alat");
            int dropped = mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    mc.player.getBoundingBox().inflate(12)).size();
            check(dropped == 0, name + ": tidak ada barang jatuh (" + dropped + ")");
            verify.run();
        });
    }

    private StationEntry grid() {
        return cfg.autoMakeStations.stream().filter(e -> "grid".equals(e.kind)).findFirst().orElse(new StationEntry());
    }

    private int net(String key) {
        return grid().items.getOrDefault(key, 0);
    }

    private id.arunika.sfrecipes.automake.AutoMakeController.Preview preview() {
        return AutoMakeController.preview(mc, cfg, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY);
    }

    /**
     * [e2e-nama] Mode SFR_E2E=nama: ambil tiap id di berkas SFR_IDS lewat /sf give, lalu tulis dasar dan custom_name
     * yang dikirim server ke run/e2e/nama.json. Dipakai untuk membuat pack yang memilih tekstur lewat nama.
     */
    private void nameScript() {
        List<String> ids;
        try {
            ids = java.nio.file.Files.readAllLines(java.nio.file.Path.of(System.getenv("SFR_IDS")));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        var out = new com.google.gson.JsonObject();
        for (int i = 0; i < ids.size(); i += 30) {
            List<String> part = ids.subList(i, Math.min(ids.size(), i + 30));
            add("kosongkan", () -> cmd("clear"), () -> ticks > 3, 40);
            add("ambil " + i, () -> part.forEach(id -> cmd("sf give AutoTest " + id)), () -> ticks > 12, 40);
            add("catat " + i, () -> {
                var ops = mc.level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
                for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
                    var data = st.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    var name = st.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
                    if (data == null || name == null) {
                        continue;
                    }
                    String id = data.copyTag().getCompoundOrEmpty("PublicBukkitValues").getStringOr("slimefun:slimefun_item", "");
                    var row = new com.google.gson.JsonObject();
                    row.addProperty("base", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
                    row.add("name", net.minecraft.network.chat.ComponentSerialization.CODEC.encodeStart(ops, name).getOrThrow());
                    row.add("data", net.minecraft.world.item.component.CustomData.CODEC.encodeStart(ops, data).getOrThrow());
                    var lore = st.get(net.minecraft.core.component.DataComponents.LORE);
                    if (lore != null) {
                        row.add("lore", net.minecraft.world.item.component.ItemLore.CODEC.encodeStart(ops, lore).getOrThrow());
                    }
                    out.add(id, row);
                }
            }, () -> true, 5);
        }
        add("selesai", () -> {
            try {
                java.nio.file.Files.writeString(mc.gameDirectory.toPath().resolve("nama.json"), out.toString());
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            check(out.size() > 1000, "nama tercatat: " + out.size() + " dari " + ids.size() + " id");
            finish();
        }, () -> true, 5);
    }

    /** [e2e-lanjut] Mode singkat (SFR_E2E=lanjut): planner membaca network, jeda lalu lanjut, penyangga penuh, filter. */
    private void pauseScript() {
        place("FM_FAST_SMELTERY", -2, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 2, 0);
        place("NTW_CONTROLLER", 0, 1);
        place("NTW_CELL", 1, 1);
        place("NTW_GRID", -1, 1);
        add("penyangga", () -> cmd("setblock -2 " + (Y + 1) + " 0 barrel[facing=south]"), () -> ticks > 20, 40);
        add("catat penyangga", () -> track(-2, 1, true), () -> ticks > 5, 20);
        openAt(-2, 0, "tandai mesin", this::clickMark, () -> ticks > 5);
        add("ambil debu", () -> {
            cmd("clear");
            cmd("sf give AutoTest COPPER_DUST 1600");
        }, () -> count("COPPER_DUST") == 1600 && ticks > 20, 100);
        openAt(-1, 1, "isi network", () -> { }, this::moveAll);
        openAt(-1, 1, "tandai grid", this::clickMark, () -> ticks > 5);
        add("planner membaca network", () -> {
            PlannerState.clearPlan(cfg, false);
            PlannerState.setTarget(cfg, "COPPER_INGOT", 1000, false);
            var plan = PlannerState.computeNow(mc, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY, cfg);
            check(count("COPPER_DUST") == 0 && plan.rawMaterials().stream().allMatch(r -> r.remaining() == 0),
                    "planner: 1000 Copper Dust terpenuhi dari network");
            check(preview().missing().isEmpty(), "layar AutoMake: bahan cukup");
            int last = 0;
            for (int qty : new int[]{1, 4, 8, 16, 32, 64}) {
                PlannerState.setTarget(cfg, "SUPREME_BASIC_VENTUS_GENERATOR", qty, false);
                int need = preview().storage().needed();
                check(need >= last, qty + "x Ventus Generator: " + preview().storage().text());
                last = need;
            }
        }, () -> ticks > 5, 20);

        run("jeda", "COPPER_INGOT", 1000, () -> {
            cmd("clear");
            give("minecraft:dirt", 64 * 22);
        }, () -> {
            // [automake-henti] tombol V sungguhan di dalam menu mesin
            if (AutoMakeController.totalCrafts() > 0 && AutoMakeController.isRunning()
                    && mc.gui.screen() instanceof AbstractContainerScreen<?> menu) {
                ScreenKeyboardEvents.allowKeyPress(menu).invoker().allowKeyPress(menu, new KeyEvent(InputConstants.KEY_V, 0, 0));
                check(!AutoMakeController.isRunning() && mc.gui.screen() instanceof CraftPlannerScreen, "V di menu mesin menghentikan dan membuka planner");
                check(PlannerState.getTargets(cfg).equals(Map.of("COPPER_INGOT", 1000)), "V tidak mengganti target");
            }
            return !AutoMakeController.isRunning();
        }, 20 * 120, () -> {
            check(AutoMakeController.scannedPlaces() == 2, "putaran pertama membaca grid dan penyangga ("
                    + AutoMakeController.scannedPlaces() + ")");
            check(AutoMakeController.canContinue(cfg), "bisa dilanjutkan sesudah " + AutoMakeController.totalCrafts() + " craft");
        });
        run("lanjut", "COPPER_INGOT", 1000, () -> { }, () -> !AutoMakeController.isRunning(), 20 * 120, () -> {
            check(AutoMakeController.lastRunSucceeded(), "dilanjutkan sampai selesai: " + AutoMakeController.statusText());
            check(AutoMakeController.scannedPlaces() == 0, "tidak membuka wadah lagi (" + AutoMakeController.scannedPlaces() + ")");
            int total = count("COPPER_INGOT") + chest("COPPER_INGOT");
            check(total == 1000, "Copper tepat 1000 (" + total + ")");
            int dust = net("COPPER_DUST") + count("COPPER_DUST") + chest("COPPER_DUST");
            check(dust == 600, "Copper Dust tersisa 600 (" + dust + ")");
        });

        // [automake-henti] V di dunia, dan menu yang telat dibuka server sesudah dihentikan
        run("henti dunia", "COPPER_INGOT", 1100, () -> { }, () -> {
            if (AutoMakeController.isRunning() && mc.gui.screen() == null && ticks > 1) {
                KeyMapping.click(InputConstants.Type.values()[0].getOrCreate(InputConstants.KEY_V));
            }
            return !AutoMakeController.isRunning();
        }, 20 * 20, () -> check(mc.gui.screen() instanceof CraftPlannerScreen, "V di dunia menghentikan dan membuka planner"));
        run("menu telat", "COPPER_INGOT", 1100, () -> mc.gui.setScreen(null), () -> {
            if (AutoMakeController.isRunning() && mc.gui.screen() == null && ticks > 1) {
                // server lokal menjawab dalam satu tick, jadi klik terakhir ditiru sesudah dihentikan
                SlimefunRecipeViewerClient.stopAutoMake(mc);
                lateMenus = 0;
                ScreenEvents.AFTER_INIT.register((c, s, w, h) -> lateMenus += s instanceof AbstractContainerScreen<?> ? 1 : 0);
                BlockPos pos = new BlockPos(-2, Y + 1, 0);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, 0.5), Direction.SOUTH, pos, false));
            }
            return !AutoMakeController.isRunning() && ticks > 60;
        }, 20 * 20, () -> {
            check(lateMenus > 0, "server memang membuka menu sesudah dihentikan (" + lateMenus + ")");
            check(mc.gui.screen() instanceof CraftPlannerScreen && mc.player.containerMenu == mc.player.inventoryMenu,
                    "menu yang telat terbuka ditutup, planner tetap tampil");
        });
        add("tutup planner", () -> mc.gui.setScreen(null), () -> ticks > 5, 20);

        add("ambil tanah", () -> {
            cmd("clear");
            give("minecraft:dirt", 64 * 27);
        }, () -> ticks > 30, 60);
        openAt(-2, 1, "penuhi penyangga", () -> { }, () -> {
            moveAll();
            return ticks > 100;
        });
        run("penuh", "COPPER_INGOT", 1080, () -> {
            cmd("clear");
            give("minecraft:dirt", 64 * 30);
        }, () -> !AutoMakeController.isRunning(), 20 * 120, () -> {
            check(AutoMakeController.statusText().startsWith("The buffer chest is full"), "penyangga penuh: "
                    + AutoMakeController.statusText());
            check(cfg.trackedChests.get(0).freeSlots == 0, "slot kosong penyangga tercatat 0 ("
                    + cfg.trackedChests.get(0).freeSlots + ")");
            check(AutoMakeController.totalCrafts() >= 64, "tidak dicicil satu-satu (" + AutoMakeController.totalCrafts() + " craft)");
            var room = preview().storage();
            check(room.needed() > room.free(), "perkiraan: " + room.text());
        });
        add("layar kurang ruang", () -> mc.gui.setScreen(autoMakeTab()), () -> {
            if (ticks == 20) {
                shot("lanjut_layar");
            }
            return ticks > 40;
        }, 60);
        add("tutup layar", () -> mc.gui.setScreen(null), () -> ticks > 5, 20);

        for (String filter : new String[]{"copper", "tin"}) { // satu cocok dengan isi network, satu tidak
            openAt(-1, 1, "pasang filter " + filter, () -> mc.gameMode.handleContainerInput(
                    mc.player.containerMenu.containerId, 35, 0, ContainerInput.PICKUP, mc.player), () -> ticks > 20);
            add("tulis filter " + filter, () -> mc.player.connection.sendChat(filter), () -> ticks > 40, 60);
            add("tutup grid", () -> mc.player.closeContainer(), () -> ticks > 5, 20);
            run("filter " + filter, "COPPER_INGOT", 5000, () -> cmd("clear"), () -> !AutoMakeController.isRunning(), 20 * 60,
                    () -> check(AutoMakeController.statusText().contains("search filter")
                            && AutoMakeController.totalCrafts() == 0, "filter " + filter + " ketahuan: "
                            + AutoMakeController.statusText()));
        }
        add("selesai", this::finish, () -> true, 5);
    }

    /** [e2e-grid] Mode singkat (SFR_E2E=grid): bahan hanya dari Network Grid, 2 halaman, lalu Advanced Grid. */
    private void gridScript() {
        place("FM_FAST_SMELTERY", -2, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 2, 0);
        place("NTW_CONTROLLER", 0, 1);
        place("NTW_CELL", 1, 1);
        place("NTW_GRID", -1, 1);
        place("NTW_EXPANSION_GRID_NEW_STYLE", 0, 2);
        openAt(-2, 0, "tandai mesin", this::clickMark, () -> ticks > 5);
        // 48 jenis yang namanya sebelum "Tin Dust" mengisi halaman 1, jadi Tin Dust ada di halaman 2
        String[] colors = {"black", "blue", "brown", "cyan", "gray", "green", "light_blue", "light_gray", "lime", "magenta",
                "orange", "pink", "purple", "red"};
        List<String> filler = new ArrayList<>();
        for (String block : new String[]{"wool", "concrete", "terracotta", "stained_glass"}) {
            for (String color : colors) {
                filler.add("minecraft:" + color + "_" + block);
            }
        }
        for (int part = 0; part < 2; part++) {
            List<String> some = filler.subList(part * 24, part * 24 + 24);
            boolean dust = part == 1;
            add("ambil isi network", () -> {
                cmd("clear");
                some.forEach(id -> give(id, 1));
                if (dust) {
                    cmd("sf give AutoTest COPPER_DUST 256");
                    cmd("sf give AutoTest TIN_DUST 128");
                }
            }, () -> ticks > 60, 100);
            openAt(-1, 1, "isi network " + part, () -> { }, this::moveAll);
        }
        openAt(-1, 1, "tandai grid", this::clickMark, () -> ticks > 5);

        run("grid biasa", "BRONZE_INGOT", 100, () -> cmd("clear"), () -> !AutoMakeController.isRunning(), 20 * 120, () -> {
            check(AutoMakeController.lastRunSucceeded(), "100 Bronze dari network: " + AutoMakeController.statusText());
            check(grid().items.size() == 49, "kedua halaman terbaca, 49 jenis tersisa sesudah Tin Dust diambil semua (" + grid().items.size() + ")");
            check(count("BRONZE_INGOT") == 100, "Bronze tepat 100 (" + count("BRONZE_INGOT") + ")");
            check(net("COPPER_DUST") + count("COPPER_DUST") == 56, "Copper Dust tersisa 56 (network " + net("COPPER_DUST")
                    + ", inventori " + count("COPPER_DUST") + ")");
            check(net("TIN_DUST") + count("TIN_DUST") == 28, "Tin Dust tersisa 28 (network " + net("TIN_DUST")
                    + ", inventori " + count("TIN_DUST") + ")");
        });
        openAt(-1, 1, "kembalikan sisa", () -> { }, this::moveAll);
        run("grid sedikit", "BRONZE_INGOT", 103, () -> { }, () -> !AutoMakeController.isRunning(), 20 * 120, () -> {
            check(AutoMakeController.lastRunSucceeded(), "3 Bronze lagi: " + AutoMakeController.statusText());
            check(AutoMakeController.totalCrafts() == 6, "Bronze di network ikut dihitung, hanya 6 craft ("
                    + AutoMakeController.totalCrafts() + ")");
            check(count("COPPER_DUST") == 0 && count("TIN_DUST") == 0, "jumlah kecil diambil per biji, tanpa kelebihan");
            check(net("COPPER_DUST") == 50 && net("TIN_DUST") == 25, "sisa network 50 dan 25 (" + net("COPPER_DUST") + ", "
                    + net("TIN_DUST") + ")");
        });
        add("ganti grid", () -> cfg.autoMakeStations.removeIf(e -> "grid".equals(e.kind)), () -> ticks > 5, 20);
        openAt(0, 2, "tandai Advanced Grid", this::clickMark, () -> ticks > 5);
        run("advanced grid", "COPPER_INGOT", 45, () -> cmd("clear"), () -> !AutoMakeController.isRunning(), 20 * 120, () -> {
            check(AutoMakeController.lastRunSucceeded(), "45 Copper dari Advanced Grid: " + AutoMakeController.statusText());
            check(count("COPPER_INGOT") == 45, "Copper tepat 45 (" + count("COPPER_INGOT") + ")");
            check(net("COPPER_DUST") + count("COPPER_DUST") == 5, "Copper Dust tersisa 5 (network " + net("COPPER_DUST")
                    + ", inventori " + count("COPPER_DUST") + ")");
        });
        run("grid kurang", "COPPER_INGOT", 90, () -> cmd("clear"), () -> !AutoMakeController.isRunning(), 20 * 120, () ->
                check(AutoMakeController.statusText().startsWith("Missing") && AutoMakeController.totalCrafts() == 0,
                        "bahan kurang ditolak di awal: " + AutoMakeController.statusText()));
        add("selesai", this::finish, () -> true, 5);
    }

    /** [e2e-kunci] Mode singkat (SFR_E2E=ipn, butuh jar IPN di SFR_E2E_MODS): bahan di slot peti yang disangka terkunci. */
    private void slotLockScript() {
        place("FM_FAST_ENHANCED_CRAFTING_TABLE", -2, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 3, 0);
        openAt(-2, 0, "tandai mesin", this::clickMark, () -> ticks > 5);
        add("peti ganda", () -> {
            cmd("clear");
            cmd("setblock 1 " + (Y + 1) + " 0 chest[facing=south,type=right]");
            cmd("setblock 2 " + (Y + 1) + " 0 chest[facing=south,type=left]");
            cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]");
            cmd("sf give AutoTest NTW_SYNTHETIC_EMERALD_SHARD 1");
            cmd("sf give AutoTest COPPER_WIRE 2");
            cmd("sf give AutoTest NTW_OPTIC_GLASS 6");
        }, () -> count("NTW_OPTIC_GLASS") == 6 && ticks > 20, 100);
        openAt(1, 1, "isi slot 36, 37, 44", () -> {
            var menu = mc.player.containerMenu;
            check(menu.slots.size() == 90, "peti ganda terbuka (" + menu.slots.size() + " slot)");
            int[] to = {36, 37, 44};
            int n = 0;
            for (int i = 54; i < 90 && n < 3; i++) {
                if (menu.getSlot(i).hasItem()) {
                    clickSlot(i);
                    clickSlot(to[n++]);
                }
            }
        }, () -> ticks > 20);
        add("kunci slot 0, 1, 8", () -> {
            try {
                Class<?> c = Class.forName("org.anti_ad.mc.ipnext.event.LockSlotsHandler");
                @SuppressWarnings("unchecked")
                java.util.Set<Integer> locked = (java.util.Set<Integer>) c.getMethod("getLockedInvSlotsStoredValue")
                        .invoke(c.getField("INSTANCE").get(null));
                locked.addAll(List.of(0, 1, 8));
                check(true, "slot dikunci di IPN");
            } catch (ReflectiveOperationException e) {
                check(false, "IPN tidak termuat: " + e);
            }
            track(1, 1, false);
            track(-3, 1, true);
        }, () -> ticks > 5, 20);
        openAt(1, 1, "klik biasa di slot 36", () -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, 36, 0,
                ContainerInput.QUICK_MOVE, mc.player), () -> {
            if (ticks == 20) {
                check(mc.player.containerMenu.getSlot(36).hasItem(), "penyebabnya terulang: klik biasa ditolak IPN");
            }
            return ticks > 20;
        });
        run("kunci", "NTW_OPTIC_CABLE", 16, () -> { }, () -> !AutoMakeController.isRunning(), 20 * 60, () -> {
            check(AutoMakeController.lastRunSucceeded() && AutoMakeController.totalCrafts() == 1,
                    "Optic Cable dari slot yang disangka terkunci: " + AutoMakeController.statusText());
            int cable = count("NTW_OPTIC_CABLE") + chest("NTW_OPTIC_CABLE");
            check(cable == 16, "Optic Cable tepat 16 (" + cable + ")");
        });
        openAt(-3, 1, "simpan dari slot 36 di barrel", () -> {
            var menu = mc.player.containerMenu;
            for (int i = 27; i < 63 && !menu.getSlot(36).hasItem(); i++) {
                if (menu.getSlot(i).hasItem()) {
                    clickSlot(i);
                    clickSlot(36);
                }
            }
            check(menu.getSlot(36).hasItem(), "ada barang di slot 36");
            mc.gameMode.handleContainerInput(menu.containerId, 36, 0, ContainerInput.QUICK_MOVE, mc.player);
        }, () -> {
            var menu = mc.player.containerMenu;
            if (ticks == 20) {
                check(menu.getSlot(36).hasItem(), "klik biasa dari inventori utama juga ditolak IPN");
                try {
                    var m = AutoMakeController.class.getDeclaredMethod("click", net.minecraft.client.Minecraft.class,
                            net.minecraft.world.inventory.AbstractContainerMenu.class, int.class, int.class, ContainerInput.class);
                    m.setAccessible(true);
                    m.invoke(null, mc, menu, 36, 0, ContainerInput.QUICK_MOVE);
                } catch (ReflectiveOperationException e) {
                    check(false, "klik AutoMake: " + e);
                }
            }
            if (ticks == 40) {
                check(!menu.getSlot(36).hasItem(), "klik AutoMake dari slot yang sama berhasil");
            }
            return ticks > 40;
        });
        crowdedScript(25, 50);
        add("selesai", this::finish, () -> true, 5);
    }

    /** [e2e-pinggir] Mode singkat (SFR_E2E=pinggir): mesin terjangkau dari tengah blok, tetapi tidak dari pinggir tempat berdiri. */
    private void edgeScript() {
        place("FM_FAST_ENHANCED_CRAFTING_TABLE", -2, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 3, 0);
        openAt(-2, 0, "tandai mesin", this::clickMark, () -> ticks > 5);
        BlockPos machine = new BlockPos(-2, Y, 0);
        double[] reach = {0};
        add("berdiri di pinggir", () -> {
            cmd("clear");
            cmd("fill -5 " + (Y - 3) + " 5 1 " + (Y - 1) + " 8 air");
            cmd("tp AutoTest -1.5 " + Y + " 5.25 180 0");
        }, () -> ticks > 20, 40);
        add("atur jangkauan", () -> {
            try {
                var m = AutoMakeStations.class.getDeclaredMethod("visibleHit", net.minecraft.client.Minecraft.class,
                        Vec3.class, double.class, BlockPos.class);
                m.setAccessible(true);
                Vec3 center = new Vec3(-1.5, Y + 1.62, 4.5);
                for (double r = 2; r < 7 && reach[0] == 0; r += 0.02) {
                    if (m.invoke(null, mc, center, r, machine) != null) {
                        reach[0] = r + 0.54;
                    }
                }
            } catch (ReflectiveOperationException e) {
                check(false, "visibleHit: " + e);
            }
            cmd("attribute AutoTest minecraft:block_interaction_range base set " + reach[0]);
        }, () -> ticks > 10, 20);
        run("pinggir", "NTW_OPTIC_CABLE", 16, () -> {
            cmd("sf give AutoTest NTW_SYNTHETIC_EMERALD_SHARD 1");
            cmd("sf give AutoTest COPPER_WIRE 2");
            cmd("sf give AutoTest NTW_OPTIC_GLASS 6");
            check(mc.player.onGround() && mc.player.getZ() > 5.2 && AutoMakeStations.visibleHit(mc, machine) == null,
                    "mesin tidak terjangkau dari pinggir (jangkauan " + reach[0] + ")");
        }, () -> !AutoMakeController.isRunning(), 20 * 60, () -> check(AutoMakeController.lastRunSucceeded()
                && count("NTW_OPTIC_CABLE") == 16, "bergeser ke tengah blok lalu jadi: " + AutoMakeController.statusText()));
        add("selesai", this::finish, () -> true, 5);
    }

    /** [e2e-network] Mode singkat (SFR_E2E=network): Fast Quantum Workbench dan Fast Expansion Workbench, dua tingkat. */
    private void networkScript() {
        place("FM_FAST_QUANTUM_WORKBENCH", -2, 0);
        place("FM_FAST_EXPANSION_WORKBENCH", -1, 0);
        place("FM_FAST_STORAGE_UPGRADE_TABLE", 1, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 3, 0);
        openAt(-2, 0, "tandai quantum", this::clickMark, () -> ticks > 5);
        openAt(-1, 0, "tandai expansion", this::clickMark, () -> ticks > 5);
        openAt(1, 0, "tandai upgrade table", this::clickMark, () -> ticks > 5);
        add("penyangga", () -> cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]"), () -> ticks > 20, 40);
        add("catat penyangga", () -> {
            track(-3, 1, true);
            check(cfg.autoMakeStations.stream().anyMatch(e -> "NTW_QUANTUM_WORKBENCH".equals(e.type))
                    && cfg.autoMakeStations.stream().anyMatch(e -> "NTW_EXPANSION_WORKBENCH".equals(e.type)), "kedua mesin dikenali");
        }, () -> ticks > 5, 20);
        add("kosongkan tas", () -> cmd("clear"), () -> ticks > 10, 20);
        run("quantum", "NTW_QUANTUM_STORAGE_9", 3, () -> {
            // [isi-tersimpan] storage tingkat 0 yang berisi: bukan bahan, dan harus tetap ada sesudahnya
            cmd("give AutoTest white_terracotta[custom_data={PublicBukkitValues:{\"slimefun:slimefun_item\":"
                    + "\"NTW_QUANTUM_STORAGE_0\",\"networks:quantum_storage\":{\"networks:amount\":64L}}}]");
            give("minecraft:oak_planks", 24);
            give("minecraft:chest", 3);
            give("minecraft:glass", 24);
        }, () -> !AutoMakeController.isRunning(), 20 * 90, () -> {
            check(AutoMakeController.lastRunSucceeded() && AutoMakeController.totalCrafts() == 6,
                    "Quantum Storage dua tingkat: " + AutoMakeController.statusText());
            int made = count("NTW_QUANTUM_STORAGE_9") + chest("NTW_QUANTUM_STORAGE_9");
            check(made == 3, "Quantum Storage tepat 3 (" + made + ")");
            check(count("NTW_QUANTUM_STORAGE_0") == 1, "storage yang berisi tidak terpakai (" + count("NTW_QUANTUM_STORAGE_0") + ")");
        });
        add("kosongkan tas 2", () -> cmd("clear"), () -> ticks > 10, 20);
        run("expansion", "NTW_EXPANSION_CELL_2", 20, () -> {
            cmd("sf give AutoTest NTW_CELL 20");
            cmd("sf give AutoTest NTW_OPTIC_GLASS 160");
            cmd("sf give AutoTest NTW_OPTIC_CABLE 160");
        }, () -> !AutoMakeController.isRunning(), 20 * 90, () -> {
            check(AutoMakeController.lastRunSucceeded() && AutoMakeController.totalCrafts() == 40,
                    "Expansion Cell dua tingkat: " + AutoMakeController.statusText());
            int made = count("NTW_EXPANSION_CELL_2") + chest("NTW_EXPANSION_CELL_2");
            check(made == 20, "Expansion Cell tepat 20 (" + made + ")");
        });
        add("kosongkan tas 3", () -> cmd("clear"), () -> ticks > 10, 20);
        run("drawer", "NTW_EXPANSION_CARGO_STORAGE_UNIT_3", 2, () -> {
            // [isi-tersimpan] drawer II yang sudah terikat data: bukan bahan, dan harus tetap ada sesudahnya
            cmd("give AutoTest white_terracotta[custom_data={PublicBukkitValues:{\"slimefun:slimefun_item\":"
                    + "\"NTW_EXPANSION_CARGO_STORAGE_UNIT_2\",\"networks:container_id\":7}}]");
            cmd("sf give AutoTest NTW_OPTIC_CABLE 12");
            cmd("sf give AutoTest NTW_BRIDGE 2");
            cmd("sf give AutoTest NTW_QUANTUM_STORAGE_1 4");
            cmd("sf give AutoTest NTW_QUANTUM_STORAGE_9 8");
            cmd("sf give AutoTest NTW_QUANTUM_STORAGE_10 8");
            cmd("sf give AutoTest NTW_OPTIC_GLASS 16");
        }, () -> !AutoMakeController.isRunning(), 20 * 90, () -> {
            check(AutoMakeController.lastRunSucceeded() && AutoMakeController.totalCrafts() == 6,
                    "Drawer III tiga tingkat: " + AutoMakeController.statusText());
            int made = count("NTW_EXPANSION_CARGO_STORAGE_UNIT_3") + chest("NTW_EXPANSION_CARGO_STORAGE_UNIT_3");
            check(made == 2, "Drawer III tepat 2 (" + made + ")");
            check(count("NTW_EXPANSION_CARGO_STORAGE_UNIT_2") == 1, "drawer yang terikat data tidak terpakai");
        });
        add("selesai", this::finish, () -> true, 5);
    }

    /** [e2e-kartu] Mode singkat (SFR_E2E=kartu): Mob Data Card di Fast Mob Data Infuser, melebihi satu kali daya penuh. */
    private void cardScript() {
        place("FM_FAST_MOB_DATA_INFUSER_2", -2, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 3, 0);
        openAt(-2, 0, "tandai infuser", this::clickMark, () -> ticks > 5);
        add("penyangga", () -> {
            check(cfg.autoMakeStations.stream().anyMatch(e -> "IE_MOB_DATA_INFUSER".equals(e.type)), "infuser dikenali");
            cmd("clear");
            cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]");
        }, () -> ticks > 20, 40);
        add("catat penyangga", () -> track(-3, 1, true), () -> ticks > 5, 20);
        // 11 kartu muat satu putaran, tetapi daya penuh mesin hanya cukup untuk 10
        run("cod", "IE_MOB_DATA_CARD_COD", 11, () -> {
            give("minecraft:cod", 128 * 11);
            cmd("sf give AutoTest IE_MOB_DATA_CARD_EMPTY 11");
        }, () -> !AutoMakeController.isRunning(), 20 * 150, () -> {
            check(AutoMakeController.lastRunSucceeded() && AutoMakeController.totalCrafts() == 11,
                    "Cod Data Card: " + AutoMakeController.statusText());
            int made = count("IE_MOB_DATA_CARD_COD") + chest("IE_MOB_DATA_CARD_COD");
            check(made == 11, "Cod Data Card tepat 11 (" + made + ")");
            check(count("minecraft:cod") + chest("minecraft:cod") == 0, "ikan terpakai pas");
        });
        add("kosongkan tas", () -> cmd("clear"), () -> ticks > 10, 20);
        run("golem", "IE_MOB_DATA_CARD_IRON_GOLEM", 2, () -> {
            give("minecraft:iron_block", 512);
            give("minecraft:pumpkin", 128);
            cmd("sf give AutoTest IE_MOB_DATA_CARD_EMPTY 2");
        }, () -> !AutoMakeController.isRunning(), 20 * 90, () -> {
            check(AutoMakeController.lastRunSucceeded(), "Iron Golem Data Card: " + AutoMakeController.statusText());
            int made = count("IE_MOB_DATA_CARD_IRON_GOLEM") + chest("IE_MOB_DATA_CARD_IRON_GOLEM");
            check(made == 2, "Iron Golem Data Card tepat 2 (" + made + ")");
        });
        add("selesai", this::finish, () -> true, 5);
    }

    /** [e2e-sisa] Mode singkat (SFR_E2E=sisa): inventori sesak oleh sisa bahan, putaran harus tetap besar. */
    private void leftoverScript() {
        place("FM_FAST_EXPANSION_WORKBENCH", -1, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("IE_INFINITY_PANEL", 3, 0);
        openAt(-1, 0, "tandai expansion", this::clickMark, () -> ticks > 5);
        // sisa langkah yang sudah selesai: tidak ada lagi di rencana
        leftoverRun("langkah lama", () -> {
            cmd("sf give AutoTest COPPER_WIRE 768");
            cmd("sf give AutoTest NTW_SYNTHETIC_EMERALD_SHARD 512");
        }, 160);
        // kelebihan bahan langkah yang sedang dikerjakan
        leftoverRun("bahan sendiri", () -> cmd("sf give AutoTest NTW_OPTIC_GLASS 1280"), 1280 + 160);
        add("selesai", this::finish, () -> true, 5);
    }

    private void leftoverRun(String name, Runnable junk, int glass) {
        add("isi untuk " + name, () -> {
            cmd("clear");
            cmd("setblock -3 " + (Y + 1) + " 0 air");
            cmd("setblock 2 " + (Y + 1) + " 0 air");
            cmd("setblock -3 " + (Y + 1) + " 0 barrel[facing=south]");
            cmd("setblock 2 " + (Y + 1) + " 0 chest[facing=south]");
            cmd("sf give AutoTest NTW_OPTIC_GLASS 160");
            cmd("sf give AutoTest CRAFTER_SMART_PORT 64");
            cmd("sf give AutoTest NTW_EXPANSION_ANCIENT_ALTAR_BLUEPRINT 128");
            cmd("sf give AutoTest NTW_SIMPLE_NANOBOTS 64");
            cmd("sf give AutoTest NTW_AUTO_CRAFTER 64");
        }, () -> ticks > 40, 80);
        openAt(2, 1, "simpan bahan " + name, () -> { }, this::moveAll);
        add("catat peti " + name, () -> {
            track(2, 1, false);
            track(-3, 1, true);
        }, () -> ticks > 5, 20);
        run("sisa " + name, "NTW_EXPANSION_AUTO_ANCIENT_ALTAR", 40, () -> {
            give("minecraft:dirt", 64 * 6);
            junk.run();
        }, () -> !AutoMakeController.isRunning(), 20 * 200, () -> {
            check(AutoMakeController.lastRunSucceeded() && AutoMakeController.totalCrafts() == 40,
                    "sisa " + name + ": " + AutoMakeController.statusText());
            check(AutoMakeController.rounds() <= 3, "selesai dalam " + AutoMakeController.rounds() + " putaran");
            int made = count("NTW_EXPANSION_AUTO_ANCIENT_ALTAR") + chest("NTW_EXPANSION_AUTO_ANCIENT_ALTAR");
            check(made == 40, "hasil tepat 40 (" + made + ")");
            int left = count("NTW_OPTIC_GLASS") + chest("NTW_OPTIC_GLASS");
            check(left == glass - 160, "Optic Glass utuh, sisa " + left);
            int port = count("CRAFTER_SMART_PORT") + chest("CRAFTER_SMART_PORT");
            check(port == 24 && count("CRAFTER_SMART_PORT") == 0, "Smart Port sisa " + port + " kembali ke peti, di inventori "
                    + count("CRAFTER_SMART_PORT"));
            int wire = count("COPPER_WIRE") + chest("COPPER_WIRE");
            check(wire == (glass == 160 ? 768 : 0), "Copper Wire utuh (" + wire + ")");
            check(count("minecraft:dirt") == 64 * 6, "barang pemain tidak ikut disimpan");
        });
    }

    /** [e2e-mesin] Mode singkat (SFR_E2E=mesin): label isi mesin, daftar, sorotan, dan pemindai di mesin sungguhan. */
    private void machineScript() {
        add("bersihkan catatan", () -> {
            cfg.overlayVisible = false;
            cfg.plannerHudVisible = false;
            cfg.autoMakeWalkRange = 16;
            cmd("gamerule send_command_feedback false");
            cmd("time set noon");
            cmd("setblock 12 " + Y + " -1 stone");
            for (Entry e : new ArrayList<>(MachineReader.here(mc))) {
                SlimefunRecipeViewerClient.MACHINES.remove(e);
            }
        }, () -> ticks > 10, 20);
        place("MF_FISH_REFINERY_1", -3, 0);
        place("MF_FISH_REFINERY_3_X64", -2, 0);
        place("MF_MAGIC_AQUARIUM", -1, 0);
        place("CLT_PROPAGATION", 0, 0);
        place("CLT_GARDEN_CLOCHE", 1, 0);
        place("CLT_GARDEN_CLOCHE_X8", 2, 0);
        place("MF_MAGIC_AQUARIUM", 3, 0);
        add("mesin baru", () -> { }, () -> ticks > 20, 40);
        add("mesin baru kosong", () -> {
            for (int x = -3; x <= 3; x++) {
                Entry e = machine(x);
                check(e != null && e.state() == State.EMPTY && "Placed".equals(e.how), "mesin baru langsung ditandai kosong: " + x
                        + " " + (e == null ? null : e.title));
            }
        }, () -> true, 5);
        fillMachine(-3, "MF_FISH_REDSTONE 20", 10);
        fillMachine(-1, "MF_FISH_COAL 1", 10, "MF_FISH_REDSTONE 1", 16, "MF_PELLET 5", 13);
        fillMachine(0, "CLT_PLANT_COAL 1", 10, "CLT_PLANT_EARTH 1", 16);
        fillMachine(1, "CLT_PLANT_REDSTONE 1", 20);
        fillMachine(3, "MF_FISH_REDSTONE 1", 10);
        fillMachine(3, "MF_FISH_REDSTONE 1", 16, "MF_PELLET 9", 13);
        openAt(-2, 0, "refinery kosong", () -> { }, () -> ticks > 40);
        openAt(2, 0, "cloche kosong", () -> { }, () -> ticks > 10);
        add("periksa catatan", () -> machineContents("dibuka"), () -> true, 5);
        // mesin jauh, hiasan sejenis, dan satu mesin tertutup dari atas
        add("jalan ke mesin jauh", () -> cmd("tp AutoTest 12.5 " + Y + " 2.6 180 0"), () -> ticks > 20, 40);
        place("CLT_GARDEN_CLOCHE", 12, 0);
        add("hiasan", () -> {
            cmd("clear");
            cmd("setblock 1 " + (Y + 1) + " 0 stone");
            cmd("fill -4 " + Y + " 5 3 " + Y + " 5 prismarine_bricks");
            cmd("tp AutoTest 0.5 " + Y + " 3.6 180 12");
        }, () -> ticks > 60, 80);
        add("label tampil", () -> {
            int[] shown = MachineLabelRenderer.shown();
            check(shown[0] == 8 && shown[1] == 0, "8 label tampil, tanpa sorotan (" + shown[0] + ", " + shown[1] + ")");
            check(mc.gui.screen() == null, "tidak ada layar yang terbuka");
        }, () -> {
            if (ticks == 5) {
                shot("mesin_label");
            }
            return ticks > 15;
        }, 30);
        add("dekat", () -> cmd("tp AutoTest -0.5 " + Y + " 2.2 180 25"), () -> {
            if (ticks == 30) {
                shot("mesin_rincian");
            }
            return ticks > 40;
        }, 60);
        add("dekat propagation", () -> cmd("tp AutoTest 0.5 " + Y + " 2.2 180 25"), () -> {
            if (ticks == 30) {
                shot("mesin_rincian2");
            }
            return ticks > 40;
        }, 60);
        add("tombol J mati", () -> {
            KeyMapping.click(InputConstants.Type.values()[0].getOrCreate(InputConstants.KEY_J));
        }, () -> ticks > 15, 20);
        add("label mati", () -> check(!cfg.machineLabels && MachineLabelRenderer.shown()[0] == 0, "tombol J mematikan label"),
                () -> true, 5);
        add("cari redstone", () -> MachineLabelRenderer.highlight("redstone", e -> e.matches("redstone")), () -> {
            if (ticks == 20) {
                shot("mesin_sorot");
            }
            return ticks > 30;
        }, 40);
        add("sorotan", () -> {
            int[] shown = MachineLabelRenderer.shown();
            check(shown[0] == 4 && shown[1] == 4, "4 mesin berisi redstone tersorot walau label mati (" + shown[1] + ")");
            KeyMapping.click(InputConstants.Type.values()[0].getOrCreate(InputConstants.KEY_J));
        }, () -> ticks > 15, 20);
        add("hapus sorotan", () -> {
            check(MachineLabelRenderer.highlighted() == null && !cfg.machineLabels, "tombol J menghapus sorotan dulu");
            KeyMapping.click(InputConstants.Type.values()[0].getOrCreate(InputConstants.KEY_J));
        }, () -> ticks > 15, 20);
        add("daftar", () -> {
            check(cfg.machineLabels, "tombol J menyalakan label lagi");
            mc.gui.setScreen(new MachinesScreen(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY));
        }, () -> {
            if (ticks == 20) {
                shot("mesin_daftar");
            }
            return ticks > 30;
        }, 40);
        add("pindai yang baru", () -> {
            mc.gui.setScreen(null);
            check(machine(12) != null, "mesin jauh sudah ditandai saat ditaruh");
            SlimefunRecipeViewerClient.MACHINES.remove(machine(12));
            MachineScanner.start(mc, cfg, false);
            check(MachineScanner.isRunning(), "pemindai jalan");
        }, () -> {
            if (ticks == 40) {
                shot("mesin_pindai");
            }
            return !MachineScanner.isRunning();
        }, 20 * 60);
        add("hasil pindai baru", () -> {
            check(MachineScanner.readCount() == 1, "hanya mesin yang belum tercatat dibuka (" + MachineScanner.readCount() + ")");
            Entry far = machine(12);
            check(far != null && far.state() == State.EMPTY, "cloche jauh tercatat kosong");
            for (Entry e : new ArrayList<>(MachineReader.here(mc))) {
                SlimefunRecipeViewerClient.MACHINES.remove(e);
            }
            cmd("tp AutoTest 0.5 " + Y + " 3.6 180 12");
        }, () -> ticks > 20, 40);
        add("pindai semua", () -> MachineScanner.start(mc, cfg, true), () -> !MachineScanner.isRunning(), 20 * 90);
        add("hasil pindai semua", () -> {
            check(MachineScanner.readCount() == 8, "delapan mesin terbaca (" + MachineScanner.readCount() + ")");
            machineContents("dipindai");
            check(mc.gui.screen() == null && mc.player.containerMenu == mc.player.inventoryMenu, "menu tertutup");
            check(!mc.options.keyUp.isDown() && !mc.options.keyJump.isDown(), "tombol jalan dilepas");
        }, () -> ticks > 5, 20);
        add("pindai lalu berhenti", () -> MachineScanner.start(mc, cfg, true), () -> {
            if (MachineScanner.readCount() == 2 && MachineScanner.isRunning()) {
                MachineScanner.stop(mc, "Stopped by you");
            }
            return !MachineScanner.isRunning();
        }, 20 * 30);
        add("sesudah berhenti", () -> { }, () -> ticks > 40, 60);
        add("mesin dibongkar", () -> {
            check(MachineScanner.readCount() == 2 && mc.gui.screen() == null, "berhenti di tengah jalan, menu tertutup");
            cmd("setblock 2 " + Y + " 0 air");
        }, () -> ticks > 60, 80);
        add("catatan terhapus", () -> check(machine(2) == null && machine(1) != null, "mesin yang dibongkar dilupakan"),
                () -> true, 5);
        // [pantau-mesin] Input Configurator sungguhan: salin cloche berisi Redstone, tempel ke cloche baru
        add("ke depan cloche", () -> cmd("tp AutoTest 2.5 " + Y + " 2.6 180 25"), () -> ticks > 20, 40);
        // bekas setblock masih tercatat di Slimefun, jadi server menolak mesin baru di sini
        add("ambil cloche", () -> {
            cmd("clear");
            cmd("setblock 4 " + Y + " -1 stone");
            cmd("sf give AutoTest CLT_GARDEN_CLOCHE 1");
        }, () -> ticks > 25, 60);
        add("taruh lalu ditolak", () -> {
            mc.player.getInventory().setSelectedSlot(0);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(
                    new Vec3(2.5, Y + 0.5, 0), Direction.SOUTH, new BlockPos(2, Y, -1), false));
        }, () -> ticks > 40, 60);
        add("tidak berlabel", () -> check(mc.level.getBlockState(new BlockPos(2, Y, 0)).isAir() && machine(2) == null,
                "mesin yang ditolak server tidak diberi label"), () -> true, 5);
        place("CLT_GARDEN_CLOCHE", 4, 0);
        add("ambil configurator", () -> {
            cmd("clear");
            cmd("sf give AutoTest WF_INPUT_CONFIGURATOR 1");
            cmd("sf give AutoTest CLT_PLANT_REDSTONE 1");
        }, () -> ticks > 25 && count("CLT_PLANT_REDSTONE") == 1, 80);
        configure("salin", 1, true);
        add("sesudah menyalin", () -> check("[Redstone]".equals(machine(1).names().toString()), "menyalin tidak mengubah catatan"),
                () -> true, 5);
        configure("tempel", 4, false);
        add("sesudah menempel", () -> {
            Entry e = machine(4);
            check(e != null && e.state() == State.OK && "[Redstone]".equals(e.names().toString()) && "Filled".equals(e.how)
                    && e.subjects.get(0).count == 1 && "CLT_PLANT_REDSTONE".equals(e.subjects.get(0).key),
                    "Input Configurator: label terisi tanpa membuka mesin (" + (e == null ? null : e.how + " " + e.names()) + ")");
        }, () -> ticks > 5, 10);
        openAt(4, 0, "cloche hasil tempel", () -> { }, () -> ticks > 10);
        add("cocok dengan isi asli", () -> check(machine(4).how == null && "[Redstone]".equals(machine(4).names().toString()),
                "isi asli mesin sama dengan labelnya"), () -> true, 5);
        configure("tempel tanpa bahan", 4, false);
        add("bahan kurang", () -> check(machine(4).state() == State.EMPTY && "Filled".equals(machine(4).how),
                "bahan kurang: isi lama dijatuhkan, label jadi Empty"), () -> ticks > 5, 10);
        openAt(4, 0, "cloche yang dikosongkan", () -> { }, () -> ticks > 10);
        add("memang kosong", () -> check(machine(4).how == null && machine(4).state() == State.EMPTY, "mesinnya memang kosong"),
                () -> true, 5);
        // Propagation versi lokal menolak configurator ("has no input slots"): label dan isinya harus tetap
        add("dinding propagation", () -> cmd("setblock 5 " + Y + " -1 stone"), () -> ticks > 5, 20);
        place("CLT_PROPAGATION", 5, 0);
        fillMachine(5, "CLT_GENETIC_NECTAR 5", 13);
        add("nectar tercatat", () -> check(machine(5).supply != null && machine(5).supply.count == 5, "nectar lama tercatat"),
                () -> true, 5);
        add("ambil configurator lagi", () -> {
            cmd("clear");
            cmd("sf give AutoTest WF_INPUT_CONFIGURATOR 1");
            cmd("sf give AutoTest CLT_PLANT_COAL 1");
            cmd("sf give AutoTest CLT_PLANT_EARTH 1");
        }, () -> ticks > 25 && count("CLT_PLANT_EARTH") == 1, 80);
        configure("salin propagation", 0, true);
        configure("tempel propagation", 5, false);
        add("propagation ditolak", () -> propagation("label"), () -> true, 5);
        openAt(5, 0, "propagation hasil tempel", () -> { }, () -> ticks > 10);
        add("propagation cocok", () -> propagation("isi asli"), () -> true, 5);
        add("selesai", this::finish, () -> true, 5);
    }

    /** Di SlimeFrame, klik kanan sambil jongkok menyalin dan klik kanan biasa menempel. */
    private void configure(String name, int x, boolean copy) {
        add("jongkok " + name, () -> {
            mc.player.getInventory().setSelectedSlot(0);
            mc.options.keyShift.setDown(copy);
        }, () -> ticks > 8, 20);
        add(name, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                AutoMakeStations.visibleHit(mc, new BlockPos(x, Y, 0))), () -> ticks > 20, 40);
        add("berdiri " + name, () -> mc.options.keyShift.setDown(false), () -> ticks > 5, 20);
    }

    private void propagation(String how) {
        Entry e = machine(5);
        check(e != null && e.how == null && e.names().isEmpty() && e.supply != null && e.supply.count == 5,
                "Propagation menolak configurator (" + how + "): " + (e == null ? null : e.how + " " + e.names() + " nectar="
                        + (e.supply == null ? 0 : e.supply.count)));
    }

    private Entry machine(int x) {
        return SlimefunRecipeViewerClient.MACHINES.get(TrackedChestState.resolveServerId(mc),
                mc.level.dimension().identifier().toString(), x, Y, 0);
    }

    private void machineContents(String how) {
        String[] want = {"-3 REFINERY OK [Redstone Fish] null", "-2 REFINERY EMPTY [] Empty",
                "-1 AQUARIUM WARN [Coal Fish, Redstone Fish] Two different fish",
                "0 PROPAGATION WARN [Coal, Earth] No Genetic Nectar", "1 CLOCHE OK [Redstone] null", "2 CLOCHE EMPTY [] Empty",
                "3 AQUARIUM OK [Redstone Fish] null"};
        for (int i = 0; i < want.length; i++) {
            Entry e = machine(i - 3);
            // mesin uji tidak diberi listrik; masalah itu saja yang diabaikan
            String problem = e == null ? null : "Not enough energy".equals(e.problem()) || "No Power".equals(e.problem())
                    ? null : e.problem();
            String got = e == null ? "tidak ada" : (i - 3) + " " + e.kind + " "
                    + (problem == null ? State.OK : e.state()) + " " + e.names() + " " + problem;
            LOG.info("[e2e] {} -> {} status={}", how, got, e == null ? null : e.trouble);
            check(got.equals(want[i]), how + ": " + got);
        }
        check(machine(-3) != null && machine(-3).subjects.get(0).count == 20, how + ": jumlah ikan 20");
    }

    /** Isi: pasangan "ID jumlah" dan nomor slot di menu mesin. */
    private void fillMachine(int x, Object... pairs) {
        int n = pairs.length / 2;
        add("bahan mesin " + x, () -> {
            cmd("clear");
            for (int i = 0; i < n; i++) {
                cmd("sf give AutoTest " + pairs[i * 2]);
            }
        }, () -> ticks > 15 && !mc.player.getInventory().getItem(n - 1).isEmpty(), 60);
        openAt(x, 0, "isi mesin " + x, () -> { }, () -> {
            int step = ticks / 4 - 1;
            if (ticks % 4 == 0 && step >= 0 && step < n * 2) {
                int hotbar = mc.player.containerMenu.slots.size() - 9;
                clickSlot(step % 2 == 0 ? hotbar + step / 2 : (Integer) pairs[step / 2 * 2 + 1]);
            }
            return ticks > n * 8 + 40;
        });
    }

    /** [e2e-foto] Mode singkat (SFR_E2E=foto): foto layar AutoMake untuk README, dari permainan sungguhan. */
    private void photoScript() {
        add("cuaca", () -> {
            cmd("gamerule send_command_feedback false");
            cfg.overlayVisible = false; // panel item dan HUD menutupi mesin di foto
            cfg.plannerHudVisible = false;
            cmd("weather clear");
        }, () -> ticks > 10, 20);
        place("FM_FAST_SMELTERY", -2, 0);
        place("FM_FAST_ENHANCED_CRAFTING_TABLE", -1, 0);
        place("ENERGY_REGULATOR", 0, 0);
        place("FM_FAST_COMPRESSOR", 1, 0);
        place("IE_INFINITY_PANEL", 2, 0);
        place("MINI_FLUFFY_BARREL", -1, 1);
        place("MINI_FLUFFY_BARREL", 0, 1);
        add("peti", () -> {
            cmd("setblock -2 " + (Y + 1) + " 0 barrel[facing=south]");
            cmd("setblock 1 " + (Y + 1) + " 0 chest[facing=south]");
        }, () -> ticks > 20, 40);
        fillBarrel(-1, 1, "COPPER_DUST", 1000);
        fillBarrel(0, 1, "TIN_DUST", 1000);
        openAt(-2, 0, "foto tombol tanda", () -> cmd("time set noon"), () -> {
            if (ticks == 20) {
                shot("foto_tandai");
            }
            return ticks > 40;
        });
        for (int x : new int[]{-2, -1, 1}) {
            openAt(x, 0, "tandai mesin " + x, this::clickMark, () -> ticks > 5);
        }
        add("layar AutoMake", () -> {
            track(1, 1, false);
            track(-2, 1, true);
            PlannerState.clearPlan(cfg, false);
            PlannerState.setTarget(cfg, "BRONZE_INGOT", 256, false);
            cfg.autoMakeActionDelay = new ViewerConfig().autoMakeActionDelay; // tampilkan nilai bawaan
            cfg.autoMakeMoveDelay = new ViewerConfig().autoMakeMoveDelay;
            cmd("clear");
            cmd("time set noon");
            cfg.overlayVisible = true; // di layar planner, browser item memang tampil di sebelahnya
            mc.gui.setScreen(autoMakeTab());
        }, () -> {
            if (ticks == 30) {
                shot("foto_layar");
            }
            return ticks > 50;
        }, 80);
        add("dinding mesin", () -> {
            cfg.overlayVisible = false;
            mc.gui.setScreen(null);
            cmd("tp AutoTest 0.5 " + Y + " 4.4 180 8");
        }, () -> {
            if (ticks == 40) {
                shot("foto_dinding");
            }
            return ticks > 60;
        }, 80);
        add("kembali", () -> {
            cmd("tp AutoTest 0.5 " + Y + " 2.6 180 0");
            cfg.autoMakeActionDelay = 5;
            cfg.autoMakeMoveDelay = 2;
        }, () -> ticks > 10, 20);
        add("foto bekerja", () -> AutoMakeController.start(mc, cfg), () -> {
            if (mc.gui.screen() instanceof AbstractContainerScreen<?> && ticks % 15 == 0) {
                shot("foto_kerja_" + ticks);
            }
            return !AutoMakeController.isRunning();
        }, 20 * 120);
        add("hasil foto", () -> check(AutoMakeController.lastRunSucceeded()
                        && count("BRONZE_INGOT") + chest("BRONZE_INGOT") == 256,
                "256 Bronze jadi: " + AutoMakeController.statusText()), () -> ticks > 5, 20);
        add("selesai", this::finish, () -> true, 5);
    }

    /** [e2e-warna] Mode singkat (SFR_E2E=warna): peti merah, biru, dan polos berjajar, lalu difoto. */
    private void colorScript() {
        add("peti berwarna", () -> {
            cmd("setblock -2 " + Y + " 0 chest[facing=south,type=right]");
            cmd("setblock -1 " + Y + " 0 chest[facing=south,type=left]");
            cmd("setblock 1 " + Y + " 0 chest[facing=south]");
            cmd("setblock 3 " + Y + " 0 chest[facing=south]"); cmd("setblock 0 " + Y + " 0 barrel[facing=south]");
            cmd("tp AutoTest 0.5 " + Y + " 4.6 180 15");
        }, () -> ticks > 30, 60);
        add("warnai", () -> {
            track(-2, 0, false);
            track(1, 0, false);
            TrackedChestState.setEntryColor(cfg, cfg.trackedChests.get(0), id.arunika.sfrecipes.data.ChestColor.RED, false);
            TrackedChestState.setEntryColor(cfg, cfg.trackedChests.get(1), id.arunika.sfrecipes.data.ChestColor.BLUE, false);
            check(cfg.trackedChests.get(0).hasPair, "peti ganda terbaca sebagai pasangan");
        }, () -> {
            if (ticks == 40) {
                shot("peti_warna");
            }
            return ticks > 60;
        }, 80);
        // [e2e-buffer] tombol Buffer di bawah menu peti: ganda (menu tinggi) dan tunggal
        for (int i = 0; i < 2; i++) {
            int chest = i;
            openAt(i == 0 ? -2 : 1, 0, "tombol buffer " + i, () -> {
                clickBuffer();
                check(cfg.trackedChests.get(chest).buffer, "klik menyalakan buffer peti " + chest);
                check(!cfg.trackedChests.get(1 - chest).buffer, "peti lain tidak ikut berubah");
            }, () -> {
                if (ticks == 10) {
                    shot("buffer_peti_" + chest);
                }
                return ticks > 30;
            });
            openAt(i == 0 ? -2 : 1, 0, "matikan buffer " + i, () -> {
                clickBuffer();
                check(!cfg.trackedChests.get(chest).buffer, "klik kedua mematikan buffer peti " + chest);
            }, () -> ticks > 5);
        }
        openAt(0, 0, "peti tanpa track", () -> { }, () -> {
            if (ticks == 10) {
                shot("buffer_tanpa_track");
            }
            return ticks > 30;
        });
        add("tab AutoMake", () -> mc.gui.setScreen(autoMakeTab()), () -> {
            if (ticks == 20) {
                shot("buffer_layar_j");
            }
            return ticks > 40;
        }, 60);
        add("selesai", this::finish, () -> true, 5);
    }

    private void add(String name, Runnable start, BooleanSupplier done, int limit) {
        steps.add(new Step(name, start, done, limit));
    }

    private void place(String id, int x, int up) {
        add("ambil " + id, () -> {
            cmd("clear");
            cmd("sf give AutoTest " + id + " 1");
        }, () -> !mc.player.getInventory().getItem(0).isEmpty() && ticks > 8, 600);
        add("taruh " + id, () -> {
            mc.player.getInventory().setSelectedSlot(0);
        }, () -> {
            if (ticks == 4) {
                // ditaruh menempel ke dinding belakang, jadi tidak membuka menu blok di bawahnya
                Vec3 loc = new Vec3(x + 0.5, Y + up + 0.5, 0);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(loc, Direction.SOUTH, new BlockPos(x, Y + up, -1), false));
            }
            return ticks > 12 && !mc.level.getBlockState(new BlockPos(x, Y + up, 0)).isAir();
        }, 60);
    }

    private void fillBarrel(int x, int up, String dust, int n) {
        add("ambil " + dust, () -> {
            cmd("clear");
            cmd("sf give AutoTest " + dust + " " + n);
        }, () -> count(dust) >= n, 100);
        // [e2e-tombol] menandai lewat tombol yang sama dengan yang diklik pemain
        openAt(x, up, "isi barrel " + dust, () -> {
        }, () -> {
            // [e2e-barrel] isi <= 1 tumpukan langsung pindah ke slot hasil dan barrel kembali kosong,
            // jadi diisi bertahap lewat slot masuk, bukan lewat Insert All
            var menu = mc.player.containerMenu;
            if (ticks % 2 == 0) {
                for (int k = menu.slots.size() - 36; k < menu.slots.size(); k++) {
                    if (menu.getSlot(k).hasItem()) {
                        mc.gameMode.handleContainerInput(menu.containerId, k, 0, ContainerInput.QUICK_MOVE, mc.player);
                        break;
                    }
                }
            }
            return count(dust) == 0 && ticks > 60 && !menu.getSlot(19).hasItem() && !menu.getSlot(20).hasItem();
        });
        openAt(x, up, "tandai barrel " + dust, this::clickMark, () -> ticks > 5);
    }

    private void openAt(int x, int up, String name, Runnable inside, BooleanSupplier done) {
        add("buka " + name, () -> {
            BlockPos pos = new BlockPos(x, Y + up, 0);
            BlockHitResult hit = AutoMakeStations.visibleHit(mc, pos);
            check(hit != null, "blok " + pos.toShortString() + " terlihat");
            if (hit != null) {
                AutoMakeStations.freeHand(mc, java.util.Set.of());
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            }
        }, () -> mc.gui.screen() instanceof AbstractContainerScreen<?> && ticks > 15, 100);
        add(name, inside, done, 600);
        add("tutup " + name, () -> mc.player.closeContainer(), () -> ticks > 5, 20);
    }

    private void run(String name, String key, int qty, Runnable prepare, BooleanSupplier until, int limit, Runnable verify) {
        add("siapkan " + name, () -> {
            if (!name.startsWith("lanjut")) { // skenario lain menguji pembacaan penuh
                cfg.autoMakeStations.forEach(e -> e.lastSyncMs = 0);
                cfg.trackedChests.forEach(e -> e.lastSyncMs = 0);
            }
            prepare.run();
            PlannerState.clearPlan(cfg, false);
            PlannerState.setTarget(cfg, key, qty, false);
            if (name.startsWith("dua target")) {
                PlannerState.addTarget(cfg, "BRONZE_INGOT", 3, false);
            }
        }, () -> ticks > 30, 60);
        add("jalankan " + name, () -> AutoMakeController.start(mc, cfg), () -> {
            if (mc.gui.screen() instanceof AbstractContainerScreen<?> && ticks % 100 == 60) {
                shot("automake_" + name.replace(' ', '_') + "_" + ticks);
            }
            return until.getAsBoolean();
        }, limit);
        add("hasil " + name, verify, () -> ticks > 10, 20);
    }

    private static CraftPlannerScreen autoMakeTab() {
        return CraftPlannerScreen.openAutoMake(null, SlimefunRecipeViewerClient.INDEX, SlimefunRecipeViewerClient.STACK_FACTORY);
    }

    private void clickMark() {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
        AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
        double x = a.sfrecipes$getLeftPos() + 20;
        double y = Math.min(screen.height - 16, a.sfrecipes$getTopPos() + a.sfrecipes$getImageHeight() + 3) + 6;
        ScreenMouseEvents.allowMouseClick(screen).invoker()
                .allowMouseClick(screen, new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0)));
    }

    /** Posisi tombol dihitung sendiri dengan aturan yang sama: baris kedua di bawah menu, atau di atas kalau tidak muat. */
    private void clickBuffer() {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
        AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
        int below = a.sfrecipes$getTopPos() + a.sfrecipes$getImageHeight() + 19;
        double y = (below + 14 <= screen.height ? below : a.sfrecipes$getTopPos() - 17) + 6;
        LOG.info("[e2e] tinggi layar {}, tombol buffer di {}", screen.height, y);
        ScreenMouseEvents.allowMouseClick(screen).invoker().allowMouseClick(screen,
                new MouseButtonEvent(a.sfrecipes$getLeftPos() + 20, y, new MouseButtonInfo(0, 0)));
    }

    private boolean moveAll() {
        var menu = mc.player.containerMenu;
        for (int i = menu.slots.size() - 36; i < menu.slots.size(); i++) {
            if (menu.getSlot(i).hasItem()) {
                mc.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
                return false;
            }
        }
        return ticks > 20;
    }

    private boolean moveAllOut() {
        var menu = mc.player.containerMenu;
        for (int i = 0; i < 36; i++) {
            if (menu.getSlot(i).hasItem()) {
                mc.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
                return false;
            }
        }
        return ticks > 20;
    }

    private void clickSlot(int slot) {
        mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, ContainerInput.PICKUP, mc.player);
    }

    private void track(int x, int up, boolean buffer) {
        var t = TrackedChestState.fromWorldBlock(mc, mc.level, new BlockPos(x, Y + up, 0));
        TrackedChestState.addOrUpdateTarget(cfg, t, true, false).buffer = buffer;
    }

    private int count(String key) {
        int n = 0;
        for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
            if (key.equals(SlimefunRecipeViewerClient.STACK_FACTORY.identifyStack(st))) {
                n += st.getCount();
            } else if (key.equals("minecraft:dirt") && st.is(net.minecraft.world.item.Items.DIRT)) {
                n += st.getCount();
            }
        }
        return n;
    }

    private int stored(String key) {
        return cfg.autoMakeStations.stream().filter(e -> key.equals(e.type)).mapToInt(e -> e.stored).sum();
    }

    private int chest(String key) {
        Map<String, Integer> m = TrackedChestState.getActiveCachedItems(mc, cfg);
        return m == null ? 0 : m.getOrDefault(key, 0);
    }

    private void give(String id, int n) {
        cmd("give AutoTest " + id + " " + n);
    }

    private void cmd(String c) {
        mc.player.connection.sendCommand(c);
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, m -> { });
    }

    private void check(boolean ok, String what) {
        if (ok) {
            pass++;
            LOG.info("[e2e] PASS {}", what);
        } else {
            fail++;
            LOG.error("[e2e] FAIL {}", what);
        }
    }

    private void dump() {
        var menu = mc.player.containerMenu;
        String title = mc.gui.screen() == null ? "-" : mc.gui.screen().getTitle().getString();
        LOG.info("[e2e] menu '{}' slot={} kursor={}", title, menu.slots.size(), menu.getCarried());
        for (int i = 0; i < menu.slots.size(); i++) {
            ItemStack st = menu.getSlot(i).getItem();
            if (!st.isEmpty() && !st.getHoverName().getString().isBlank()) {
                LOG.info("[e2e]   {}: {}x {} [{}]", i, st.getCount(), st.getHoverName().getString(),
                        SlimefunRecipeViewerClient.STACK_FACTORY.identifyStack(st));
            }
        }
    }

    private void finish() {
        LOG.info("[e2e] HASIL pass={} fail={}", pass, fail);
        at = steps.size();
        mc.stop();
    }
}
