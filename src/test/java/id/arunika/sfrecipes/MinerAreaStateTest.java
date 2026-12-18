package id.arunika.sfrecipes;

import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.MinerAreaEntry;
import id.arunika.sfrecipes.data.MinerAreaState;
import id.arunika.sfrecipes.data.MinerAreaState.NextSuggestion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MinerAreaStateTest {

    @Test
    void advancedMinerNextCenterTilingProducesZeroOverlapZeroGapAndRespectsPlayerDirection() {
        ViewerConfig cfg = new ViewerConfig();
        String srv = "hamauniverse.my.id";
        String dim = "minecraft:overworld";

        // Single 11x11 (radius=5) Advanced Industrial Miner centered at (100, 64, 200) -> X[95..105], Z[195..205]
        MinerAreaState.recordActivation(cfg, srv, dim, 100, 64, 200, MinerAreaState.ADVANCED_RADIUS, 1000L, false);
        List<MinerAreaEntry> entries = MinerAreaState.entriesForDimension(cfg, srv, dim);
        assertEquals(1, entries.size());

        // Player at center looking East (+X): best suggested next center must be (111, 64, 200) -> X[106..116]
        List<NextSuggestion> eastView = MinerAreaState.suggestNextCenters(
                entries, MinerAreaState.ADVANCED_RADIUS, 100.5, 64.0, 200.5, 1.0, 0.0, 4);
        assertEquals(4, eastView.size());
        NextSuggestion bestEast = eastView.get(0);
        assertEquals(111, bestEast.x());
        assertEquals(64, bestEast.y());
        assertEquals(200, bestEast.z());
        assertEquals(11, bestEast.diameter());
        assertEquals("E (+X)", bestEast.directionLabel());
        assertFalse(MinerAreaState.overlapsAny(entries, bestEast.x(), bestEast.z(), MinerAreaState.ADVANCED_RADIUS));

        // Player looking North (-Z): best suggested center shifts cleanly to (100, 64, 189)
        List<NextSuggestion> northView = MinerAreaState.suggestNextCenters(
                entries, MinerAreaState.ADVANCED_RADIUS, 100.5, 64.0, 200.5, 0.0, -1.0, 4);
        assertEquals(100, northView.get(0).x());
        assertEquals(189, northView.get(0).z());
    }

    @Test
    void overlapDetectionHandlesMixedRadiusAndClusterCornerFill() {
        ViewerConfig cfg = new ViewerConfig();
        String srv = "local";
        String dim = "minecraft:overworld";

        // 3 corners of a 2x2 11x11 grid: (0,0), (11,0), (0,11)
        MinerAreaState.recordActivation(cfg, srv, dim, 0, 64, 0, 5, 100L, false);
        MinerAreaState.recordActivation(cfg, srv, dim, 11, 64, 0, 5, 200L, false);
        MinerAreaState.recordActivation(cfg, srv, dim, 0, 64, 11, 5, 300L, false);
        List<MinerAreaEntry> entries = MinerAreaState.entriesForDimension(cfg, srv, dim);

        // Adjacent 11 blocks away is flush (no overlap), 10 blocks overlaps
        assertTrue(MinerAreaState.overlapsAny(entries, 10, 11, 5));
        assertFalse(MinerAreaState.overlapsAny(entries, 11, 11, 5));

        // Basic 7x7 (radius=3) next to 11x11 (radius=5): stride is 3+1+5 = 9
        assertTrue(MinerAreaState.overlapsAny(entries, 19, 0, 3));
        assertFalse(MinerAreaState.overlapsAny(entries, 20, 0, 3));

        // Corner slot (11, 11) touches 2 mined areas and near player at (11, 64, 11) wins easily
        List<NextSuggestion> cands = MinerAreaState.suggestNextCenters(
                entries, 5, 11.0, 64.0, 11.0, 0.0, 0.0, 4);
        assertFalse(cands.isEmpty());
        assertEquals(11, cands.get(0).x());
        assertEquals(11, cands.get(0).z());
        assertEquals(2, cands.get(0).touchingEdges());
    }

    @Test
    void chatFinishParsingManualToggleAndConfigPersistence(@TempDir Path tmp) throws Exception {
        assertEquals(248, MinerAreaState.parseFinishedOresFromChat(
                "§eYour Industrial Miner has finished! It obtained a total of 248 ore(s)!"));
        assertEquals(-1, MinerAreaState.parseFinishedOresFromChat(
                "&eYour Industrial Miner has finished!"));
        assertNull(MinerAreaState.parseFinishedOresFromChat(
                "[HamaUniverse] Cleared 144 entities successfully."));

        ViewerConfig cfg = new ViewerConfig();
        String srv = "hamauniverse.my.id";
        String dim = "minecraft:overworld";

        MinerAreaEntry first = MinerAreaState.recordActivation(cfg, srv, dim, 50, 64, -30, 5, 1000L, false);
        assertFalse(first.completed);

        MinerAreaEntry finished = MinerAreaState.markLatestFinishedFromChat(cfg, srv, dim, 248, 5000L, false);
        assertSame(first, finished);
        assertTrue(finished.completed);
        assertEquals(248, finished.oresMined);

        // Toggling anywhere inside [45..55, -35..-25] removes the existing area cleanly instead of duplicating
        assertNull(MinerAreaState.toggleManualMark(cfg, srv, dim, 53, 64, -27, 5, 6000L, false));
        assertTrue(MinerAreaState.entriesForDimension(cfg, srv, dim).isEmpty());

        // Manual mark when empty creates a completed zone
        MinerAreaEntry added = MinerAreaState.toggleManualMark(cfg, srv, dim, 50, 64, -30, 5, 7000L, false);
        assertNotNull(added);
        assertTrue(added.completed);

        cfg.minerAreaOverlayEnabled = false;
        cfg.minerDefaultRadius = 3;
        Path p = tmp.resolve("miner-config.json");
        cfg.save(p);

        String rawJson = Files.readString(p) + "\n";
        assertTrue(rawJson.contains("\"minerDefaultRadius\": 3"));
        ViewerConfig reloaded = ViewerConfig.load(p);
        assertFalse(reloaded.minerAreaOverlayEnabled);
        assertEquals(3, reloaded.minerDefaultRadius);
        assertEquals(1, MinerAreaState.entriesForDimension(reloaded, srv, dim).size());
    }
}
