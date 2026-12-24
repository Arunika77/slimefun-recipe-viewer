package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.FishProgress;
import id.arunika.sfrecipes.data.FishProgress.Fish;
import id.arunika.sfrecipes.data.FishProgress.Source;
import id.arunika.sfrecipes.data.MachineMemory;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [progres-ikan] */
class FishProgressTest {
    private static final Cell LAPIS = new Cell("MF_FISH_LAPIS", "Lapis Fish", 1);
    private static final Cell LEAD = new Cell("MF_FISH_SF_LEAD_INGOT", "Lead Ingot Fish", 1);
    private static final Cell PELLET = new Cell("MF_PELLET", "Fish Pellet", 64);

    private final FishProgress progress = new FishProgress(SlimefunData.loadFromClasspath().items().values());

    private static Entry entry(Kind kind, String title, Cell supply, Cell... subjects) {
        Entry e = new Entry();
        e.serverId = "s";
        e.dimension = "d";
        e.kind = kind;
        e.title = title;
        e.block = "minecraft:prismarine";
        e.subjects = new ArrayList<>(Arrays.asList(subjects));
        e.supply = supply;
        return e;
    }

    private static Entry aquarium(Cell supply, Cell a, Cell b) {
        return entry(Kind.AQUARIUM, "Magic Aquarium", supply, a, b);
    }

    private static List<String> keys(List<Fish> fish) {
        return fish.stream().map(Fish::key).toList();
    }

    @Test
    void everyFishIsListedWithItsSource() {
        assertEquals(285, progress.total(Source.ALL));
        assertEquals(213, progress.total(Source.VANILLA));
        assertEquals(72, progress.total(Source.SLIMEFUN));
        for (Fish f : progress.list(Kind.AQUARIUM, Source.ALL, false, "")) {
            assertFalse(f.rarity().isEmpty(), f.key());
            assertTrue(f.chance().endsWith("%"), f.key());
        }
    }

    @Test
    void machinesAreCountedPerFish() {
        progress.count(List.of(aquarium(PELLET, LAPIS, LAPIS), aquarium(null, LAPIS, LAPIS), aquarium(PELLET, LEAD, null),
                aquarium(null, null, null), entry(Kind.REFINERY, "Magic Fish Refinery III (64)", null, LAPIS),
                entry(Kind.REFINERY, "Magic Fish Refinery I", null, LAPIS)));
        var lapis = progress.use(Kind.AQUARIUM, "MF_FISH_LAPIS");
        assertEquals(2, lapis.machines); // dua ikan sejenis di satu mesin tetap satu mesin
        assertEquals(1, lapis.attention);
        assertEquals(1, progress.use(Kind.AQUARIUM, "MF_FISH_SF_LEAD_INGOT").attention); // butuh ikan kedua
        var refinery = progress.use(Kind.REFINERY, "MF_FISH_LAPIS");
        assertEquals(2, refinery.machines);
        assertEquals(65, refinery.units);
        assertEquals(2, progress.done(Kind.AQUARIUM, Source.ALL));
        assertEquals(1, progress.done(Kind.AQUARIUM, Source.VANILLA));
        assertEquals(1, progress.done(Kind.AQUARIUM, Source.SLIMEFUN));
        assertEquals(0, progress.done(Kind.REFINERY, Source.SLIMEFUN));
        progress.count(List.of());
        assertEquals(0, progress.done(Kind.AQUARIUM, Source.ALL));
    }

    @Test
    void missingFishThatAreHalfwayComeFirst() {
        progress.count(List.of(aquarium(PELLET, LEAD, LEAD), aquarium(PELLET, LAPIS, LAPIS), aquarium(PELLET, LAPIS, LAPIS)));
        assertEquals(List.of("MF_FISH_LAPIS", "MF_FISH_SF_LEAD_INGOT"), keys(progress.list(Kind.AQUARIUM, Source.ALL, true, "")));
        List<String> missing = keys(progress.list(Kind.REFINERY, Source.ALL, false, ""));
        assertEquals(285, missing.size());
        assertEquals(List.of("MF_FISH_LAPIS", "MF_FISH_SF_LEAD_INGOT"), missing.subList(0, 2).stream().sorted().toList());
        assertEquals("MF_FISH_SF_LEAD_INGOT", keys(progress.list(Kind.REFINERY, Source.SLIMEFUN, false, "")).get(0));
        assertEquals(List.of("MF_FISH_SF_LEAD_INGOT"), keys(progress.list(Kind.REFINERY, Source.ALL, false, "LEAD ingot")));
    }

    @Test
    void unknownIdFallsBackToTheNameAndOtherItemsAreIgnored() {
        Entry named = aquarium(PELLET, new Cell(null, "Lapis Fish", 1), new Cell(null, "Dirt", 1));
        progress.count(List.of(named));
        assertEquals(1, progress.use(Kind.AQUARIUM, "MF_FISH_LAPIS").machines);
        assertEquals(1, progress.done(Kind.AQUARIUM, Source.ALL));
        assertTrue(progress.holds(named, Kind.AQUARIUM, "MF_FISH_LAPIS"));
        assertFalse(progress.holds(named, Kind.REFINERY, "MF_FISH_LAPIS"));
    }

    @Test
    void allWorldsOfAServerAreCounted() {
        MachineMemory memory = new MachineMemory(null);
        Entry a = aquarium(PELLET, LAPIS, LAPIS);
        Entry b = aquarium(PELLET, LAPIS, LAPIS);
        b.dimension = "nether";
        Entry c = aquarium(PELLET, LAPIS, LAPIS);
        c.serverId = "s2";
        List.of(a, b, c).forEach(memory::put);
        assertEquals(2, memory.on("s").size());
    }
}
