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

    @Test
    void readsMenuTitlesAndBarrelStatus() {
        assertEquals("SMELTERY", AutoMakeMath.machineTypeFromTitle("Fast Smeltery"));
        assertEquals("ENHANCED_CRAFTING_TABLE", AutoMakeMath.machineTypeFromTitle("Fast Enhanced Crafting Table"));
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
}
