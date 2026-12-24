package id.arunika.sfrecipes;

import id.arunika.sfrecipes.automake.AutoMakeMath;
import id.arunika.sfrecipes.automake.AutoMakeMath.CraftClick;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [automake-uji] Hitungan AutoMake: klik tidak pernah berlebih, putaran selalu muat dibawa. */
class AutoMakeMathTest {
    @Test
    void clicksAlwaysEndAtExactlyTheWantedAmount() {
        for (int wanted = 1; wanted <= 512; wanted++) {
            for (int loaded : new int[]{wanted, wanted + 1, wanted + 63, 2304}) {
                int made = 0;
                int have = loaded;
                int clicks = 0;
                CraftClick c;
                while ((c = AutoMakeMath.chooseClick(wanted - made, have)) != null) {
                    int crafts = Math.min(c.amount, have);
                    made += crafts;
                    have -= crafts;
                    assertTrue(++clicks <= 30, "terlalu banyak klik untuk " + wanted);
                }
                assertEquals(wanted, made);
            }
        }
    }

    @Test
    void exactLoadUsesOneMaxClick() {
        assertEquals(CraftClick.MAX, AutoMakeMath.chooseClick(512, 512));
        assertEquals(CraftClick.MAX, AutoMakeMath.chooseClick(37, 37));
        assertEquals(CraftClick.STACK, AutoMakeMath.chooseClick(100, 128));
        assertEquals(CraftClick.SIXTEEN, AutoMakeMath.chooseClick(20, 64));
        assertEquals(CraftClick.ONE, AutoMakeMath.chooseClick(3, 64));
        assertNull(AutoMakeMath.chooseClick(0, 64));
        assertNull(AutoMakeMath.chooseClick(5, 0));
    }

    @Test
    void roundFitsInventoryAndEnergy() {
        Map<String, Integer> per = Map.of("A", 1, "B", 4);
        Map<String, Integer> stack = Map.of("A", 64, "B", 64);
        assertEquals(512, AutoMakeMath.roundSize(5000, 5000, Map.of("A", 1), stack, 1, 64, 36, Map.of()));
        int n = AutoMakeMath.roundSize(5000, 5000, per, stack, 1, 64, 20, Map.of());
        assertTrue(n > 0 && AutoMakeMath.ingredientStacks(n, per, stack) + 2 <= 20);
        assertEquals(10, AutoMakeMath.roundSize(10, 99, per, stack, 1, 64, 36, Map.of()));
        assertEquals(3, AutoMakeMath.roundSize(10, 3, per, stack, 1, 64, 36, Map.of()));
        // hasil yang tidak bisa ditumpuk dibatasi jumlah slot
        assertEquals(19, AutoMakeMath.roundSize(500, 500, Map.of("A", 1), stack, 1, 1, 20, Map.of()));
        // inventori hampir penuh: tetap bisa satu craft, tidak bisa kalau bahannya sendiri tidak muat
        assertEquals(1, AutoMakeMath.roundSize(10, 10, per, stack, 1, 64, 2, Map.of()));
        assertEquals(0, AutoMakeMath.roundSize(10, 10, per, stack, 1, 64, 1, Map.of()));
    }

    @Test
    void leavesRoomForLeftoversNextToTheOutput() {
        // kejadian nyata: 19 slot, 16 hasil per craft; dulu 76 craft = tepat 19 tumpukan lalu macet
        Map<String, Integer> cable = Map.of("GLASS", 6, "WIRE", 2, "SHARD", 1);
        for (int slots : new int[]{19, 26, 36}) {
            int n = AutoMakeMath.roundSize(199, 199, cable, Map.of(), 16, 64, slots, Map.of());
            assertTrue(n > 0 && (n * 16 + 63) / 64 + 3 <= slots, slots + " slot: " + n);
        }
        // bahan berlebih yang sudah dibawa juga memakan tempat
        int plain = AutoMakeMath.roundSize(199, 199, cable, Map.of(), 16, 64, 26, Map.of());
        int heavy = AutoMakeMath.roundSize(199, 199, cable, Map.of(), 16, 64, 26, Map.of("WIRE", 64 * 12));
        assertTrue(heavy < plain, heavy + " < " + plain);
    }

    @Test
    void heldIngredientsNeedNoSpareSlot() {
        // [automake-sisa-bahan] kejadian nyata: bahan 12 craft sudah di tangan, 7 slot, tetapi dibuat satu per satu
        Map<String, Integer> per = Map.of("GLASS", 4, "CABLE", 3, "NANOBOTS", 1, "CRAFTER", 1);
        Map<String, Integer> held = Map.of("GLASS", 48, "CABLE", 36, "NANOBOTS", 12, "CRAFTER", 12);
        assertEquals(12, AutoMakeMath.roundSize(12, 99, per, Map.of(), 1, 64, 7, held));
        assertEquals(1, AutoMakeMath.roundSize(12, 99, per, Map.of(), 1, 64, 7, Map.of()));
    }

    @Test
    void emptiesTheInventoryOnlyWhenItPaysOff() {
        assertTrue(AutoMakeMath.worthEmptying(1, 32));
        assertTrue(AutoMakeMath.worthEmptying(0, 1));
        assertFalse(AutoMakeMath.worthEmptying(32, 32));
        assertFalse(AutoMakeMath.worthEmptying(60, 64));
        assertFalse(AutoMakeMath.worthEmptying(5, 0));
    }

    @Test
    void picksStacksWithoutExcessWhenPossible() {
        assertEquals(1, AutoMakeMath.pickStack(new int[]{64, 30, 10}, 40));
        assertEquals(0, AutoMakeMath.pickStack(new int[]{64, 30, 10}, 64));
        assertEquals(2, AutoMakeMath.pickStack(new int[]{64, 30, 10}, 5));
        assertEquals(-1, AutoMakeMath.pickStack(new int[]{0, 0}, 5));
    }

    @Test
    void barrelRefillBehindClosedMenuIsNotCountedTwice() {
        // 1000 = status 872 + slot hasil 128; diambil 64 lalu ditutup sebelum slot terisi lagi
        assertEquals(0, AutoMakeMath.hiddenPush(872, 128, 0, 872, 64));
        // dibuka lagi: status basi 872, slot sudah 128, isi sebenarnya 936
        int hidden = AutoMakeMath.hiddenPush(872, 64, 0, 872, 128);
        assertEquals(936, 872 + 128 - hidden);
        // dibuka sekali lagi tanpa perubahan: tetap 936
        assertEquals(64, AutoMakeMath.hiddenPush(872, 128, hidden, 872, 128));
        // status diperbarui server: koreksi hilang
        assertEquals(0, AutoMakeMath.hiddenPush(872, 128, hidden, 744, 128));
    }

    @Test
    void takingWhileTheBarrelRefillsIsStillCounted() {
        // kejadian di uji: isi 936 (status basi 872), diambil 64, slot terisi lagi sebelum status diperbarui
        assertEquals(936, 872 + 128 - AutoMakeMath.hiddenPush(872, 128, 64, 872, 128), "membaca menu saja: salah 64");
        int hidden = AutoMakeMath.hiddenFor(872, 128, 936 - 64);
        assertEquals(872, 872 + 128 - AutoMakeMath.hiddenPush(872, 128, hidden, 872, 128));
        assertEquals(872, 744 + 128 - AutoMakeMath.hiddenPush(872, 128, hidden, 744, 128));
    }

    @Test
    void onlyUsefulBarrelsAreOpened() {
        java.util.Set<String> used = java.util.Set.of("TIN_DUST", "TIN_INGOT");
        assertTrue(AutoMakeMath.barrelNeedsScan("TIN_DUST", 500, used));
        assertFalse(AutoMakeMath.barrelNeedsScan("GOLD_DUST", 500, used));
        assertTrue(AutoMakeMath.barrelNeedsScan("GOLD_DUST", 0, used));
        assertTrue(AutoMakeMath.barrelNeedsScan(null, 0, used));
    }

    /** [isi-tersimpan] Penyimpanan Networks yang berisi tidak boleh dihitung sebagai bahan. */
    @Test
    void filledStoragesAreNotIngredients() {
        assertTrue(AutoMakeMath.holdsContents(java.util.List.of("slimefun:slimefun_item", "networks:quantum_storage")));
        assertTrue(AutoMakeMath.holdsContents(java.util.List.of("networks-changed:CONTAINER_ID")));
        assertTrue(AutoMakeMath.holdsContents(java.util.List.of("networks:cell_uuid")));
        assertFalse(AutoMakeMath.holdsContents(java.util.List.of("slimefun:slimefun_item", "slimefun:item_charge")));
        assertFalse(AutoMakeMath.holdsContents(java.util.List.of()));
    }

    @Test
    void readsMenuTitlesAndBarrelStatus() {
        assertEquals("SMELTERY", AutoMakeMath.machineTypeFromTitle("Fast Smeltery"));
        assertEquals("ENHANCED_CRAFTING_TABLE", AutoMakeMath.machineTypeFromTitle("Fast Enhanced Crafting Table"));
        assertEquals("NTW_QUANTUM_WORKBENCH", AutoMakeMath.machineTypeFromTitle("Fast Quantum Workbench"));
        assertEquals("NTW_EXPANSION_WORKBENCH", AutoMakeMath.machineTypeFromTitle("Fast Expansion Workbench"));
        assertEquals("NTW_STORAGE_UNIT_UPGRADE_TABLE", AutoMakeMath.machineTypeFromTitle("Fast Storage Upgrade Table"));
        assertEquals("IE_MOB_DATA_INFUSER", AutoMakeMath.machineTypeFromTitle("Fast Mob Data Infuser"));
        assertNull(AutoMakeMath.machineTypeFromTitle("Fast Mob Data Infuser (Bedrock)"));
        assertNull(AutoMakeMath.machineTypeFromTitle("Fast Quantum Workbench (Bedrock)"));
        assertNull(AutoMakeMath.machineTypeFromTitle("Fast Smeltery (Bedrock)"));
        assertNull(AutoMakeMath.machineTypeFromTitle("Chest"));
        assertTrue(AutoMakeMath.isBarrelTitle("Mini Fluffy Barrel"));
        assertFalse(AutoMakeMath.isBarrelTitle("Barrel"));
        assertEquals(12345, AutoMakeMath.parseStored("Items Stored: 12345 / 172800"));
        assertEquals(12345, AutoMakeMath.parseStored("Items Stored: 12,345 / 172,800"));
        assertEquals(0, AutoMakeMath.parseStored("Items Stored: 0 / 172800"));
        assertEquals(-1, AutoMakeMath.parseStored("Insert All"));
    }

    @Test
    void networkGridTexts() {
        assertTrue(AutoMakeMath.isGridTitle("Network Grid"));
        assertTrue(AutoMakeMath.isGridTitle("Advanced Grid"));
        assertFalse(AutoMakeMath.isGridTitle("Network Crafting Grid"));
        assertEquals(1234, AutoMakeMath.parseGridAmount("Amount: 1,234"));
        assertEquals(7, AutoMakeMath.parseGridAmount("Amount: 7"));
        assertEquals(-1, AutoMakeMath.parseGridAmount("Click to withdraw"));
        assertEquals(-1, AutoMakeMath.parseGridAmount(null));
        org.junit.jupiter.api.Assertions.assertArrayEquals(new int[]{2, 3}, AutoMakeMath.parseGridPage("Page 2 / 3"));
        assertEquals(null, AutoMakeMath.parseGridPage("Page"));
        // grid biasa: Shift + kanan = satu tumpukan; Advanced Grid: Shift + kiri
        assertEquals(1, AutoMakeMath.gridButton(false, true));
        assertEquals(0, AutoMakeMath.gridButton(false, false));
        assertEquals(0, AutoMakeMath.gridButton(true, true));
        assertEquals(1, AutoMakeMath.gridButton(true, false));
    }

    private static id.arunika.sfrecipes.data.CraftPlanner.CraftStep step(String key, int produced, Map<String, Integer> uses) {
        return new id.arunika.sfrecipes.data.CraftPlanner.CraftStep(1, key, key, "SMELTERY", null, produced, 0, produced,
                produced, produced, 0, false, uses);
    }

    @Test
    void peakIsInTheMiddleOfThePlan() {
        // 640 A dan 640 B dibuat dulu (20 slot), lalu jadi 640 C (10 slot), lalu 10 D
        var steps = java.util.List.of(step("A", 640, Map.of("DUST", 640)), step("B", 640, Map.of("DUST", 640)),
                step("C", 640, Map.of("A", 640, "B", 640)), step("D", 10, Map.of("C", 640)));
        assertEquals(20, AutoMakeMath.peakExtraSlots(steps, Map.of("DUST", 5000), Map.of(), k -> 64));
        // debu di inventori atau penyangga: memakainya melegakan slot, jadi tidak ada tambahan
        assertEquals(0, AutoMakeMath.peakExtraSlots(steps, Map.of(), Map.of("DUST", 1280), k -> 64));
        // dilanjutkan sesudah A dan B jadi: puncak sudah lewat
        assertEquals(0, AutoMakeMath.peakExtraSlots(steps.subList(2, 4), Map.of(), Map.of("A", 640, "B", 640), k -> 64));
        assertEquals(650, AutoMakeMath.peakExtraSlots(steps, Map.of("DUST", 5000), Map.of(),
                k -> k.equals("A") ? 1 : 64));
    }

    @Test
    void crampedRoundsAndFreshRecords() {
        assertTrue(AutoMakeMath.isCramped(1, 900)); // kejadian nyata: 1 Copper Ingot per putaran
        assertFalse(AutoMakeMath.isCramped(1, 4));
        assertFalse(AutoMakeMath.isCramped(512, 5000));
        long now = 10_000_000_000L;
        assertTrue(AutoMakeMath.isFresh(now - 60_000, now));
        assertFalse(AutoMakeMath.isFresh(0, now));
        assertFalse(AutoMakeMath.isFresh(now - 3 * 60 * 60 * 1000L, now));
        assertTrue(AutoMakeMath.isGridFilter("You are searching for: dust"));
        assertFalse(AutoMakeMath.isGridFilter("Amount: 5"));
    }

    @Test
    void plannerCountsOneGridAndAllBarrels() {
        var cfg = new id.arunika.sfrecipes.config.ViewerConfig();
        for (int i = 0; i < 2; i++) {
            var grid = new id.arunika.sfrecipes.config.ViewerConfig.StationEntry();
            grid.serverId = "s";
            grid.kind = "grid";
            grid.lastSyncMs = 10 + i;
            grid.items.put("TIN_DUST", 100 + i);
            cfg.autoMakeStations.add(grid);
            var barrel = new id.arunika.sfrecipes.config.ViewerConfig.StationEntry();
            barrel.serverId = "s";
            barrel.kind = "barrel";
            barrel.type = "TIN_DUST";
            barrel.stored = 5;
            cfg.autoMakeStations.add(barrel);
        }
        assertEquals(111, id.arunika.sfrecipes.automake.AutoMakeStations.plannerStock(cfg, "s").get("TIN_DUST"));
        cfg.plannerUseTrackedChest = false;
        assertTrue(id.arunika.sfrecipes.automake.AutoMakeStations.plannerStock(cfg, "s").isEmpty());
    }
}
