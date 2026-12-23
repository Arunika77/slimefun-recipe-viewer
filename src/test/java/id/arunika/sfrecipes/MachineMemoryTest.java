package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.MachineMemory;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.MachineMemory.State;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** [isi-mesin] */
class MachineMemoryTest {
    private static final Cell REDSTONE = new Cell("MF_FISH_REDSTONE", "Redstone Fish", 20);
    private static final Cell COAL = new Cell("CLT_PLANT_COAL", "Cultivation Plant: Coal", 1);
    private static final Cell EARTH = new Cell("CLT_PLANT_EARTH", "Primal Plant: Earth", 1);
    private static final Cell SUPPLY = new Cell("X", "Supply", 5);

    private static Entry entry(Kind kind, Cell supply, Cell... subjects) {
        Entry e = new Entry();
        e.serverId = "s";
        e.dimension = "d";
        e.kind = kind;
        e.title = kind.label;
        e.block = "minecraft:prismarine";
        e.subjects = new ArrayList<>(Arrays.asList(subjects));
        e.supply = supply;
        return e;
    }

    @Test
    void everyMachineInTheDataIsRecognisedByItsTitle() {
        int found = 0;
        for (var def : SlimefunData.loadFromClasspath().items().values()) {
            boolean expected = def.key().startsWith("MF_FISH_REFINERY_") || def.key().equals("MF_MAGIC_AQUARIUM")
                    || def.key().startsWith("CLT_GARDEN_CLOCHE") || def.key().equals("CLT_PROPAGATION");
            assertEquals(expected, Kind.fromTitle(def.name()) != null, def.key() + " " + def.name());
            found += expected ? 1 : 0;
        }
        assertEquals(15 + 1 + 5 + 1, found);
        assertEquals(Kind.REFINERY, Kind.fromTitle("\u00a7aMagic Fish Refinery III (64)"));
        assertNull(Kind.fromTitle("Slimefun Guide"));
        assertNull(Kind.fromTitle(null));
    }

    @Test
    void statesFollowTheContents() {
        assertEquals(State.EMPTY, entry(Kind.REFINERY, null, (Cell) null).state());
        assertEquals(State.OK, entry(Kind.REFINERY, null, REDSTONE).state());
        assertEquals("Needs a second fish", entry(Kind.AQUARIUM, SUPPLY, REDSTONE, null).problem());
        assertEquals("Two different fish", entry(Kind.AQUARIUM, SUPPLY, REDSTONE, COAL).problem());
        assertEquals("No Fish Pellet", entry(Kind.AQUARIUM, null, REDSTONE, REDSTONE).problem());
        assertEquals(State.OK, entry(Kind.AQUARIUM, SUPPLY, REDSTONE, REDSTONE).state());
        assertEquals("No Genetic Nectar", entry(Kind.PROPAGATION, null, COAL, EARTH).problem());
        assertEquals("Needs a second plant", entry(Kind.PROPAGATION, SUPPLY, null, EARTH).problem());
        Entry full = entry(Kind.CLOCHE, null, COAL);
        full.outputFull = true;
        assertEquals("Output full", full.problem());
        Entry noPower = entry(Kind.PROPAGATION, SUPPLY, COAL, EARTH);
        noPower.trouble = MachineMemory.troubleFrom("No Power");
        assertEquals(State.WARN, noPower.state());
        for (String fine : new String[]{"Idle", "Producing...", "Hybridizing... 12s", "", null}) {
            assertNull(MachineMemory.troubleFrom(fine));
        }
    }

    @Test
    void namesAreShortAndSearchable() {
        Entry e = entry(Kind.PROPAGATION, null, COAL, EARTH);
        assertEquals(List.of("Coal", "Earth"), e.names());
        assertEquals(List.of("Redstone Fish"), entry(Kind.AQUARIUM, null, REDSTONE, REDSTONE).names());
        assertTrue(e.matches("coal earth"));
        assertTrue(e.matches("nectar"));
        assertTrue(e.matches(" "));
        assertFalse(e.matches("coal redstone"));
        assertEquals("just now", MachineMemory.age(1000, 2000));
        assertEquals("5 min ago", MachineMemory.age(0, 5 * 60_000L));
        assertEquals("3 h ago", MachineMemory.age(0, 200 * 60_000L));
    }

    @Test
    void contentsSurviveARestart(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("m.json");
        MachineMemory m = new MachineMemory(file);
        Entry e = entry(Kind.AQUARIUM, null, REDSTONE, null);
        e.y = -60;
        m.put(e);
        m.save();
        MachineMemory again = new MachineMemory(file);
        Entry back = again.get("s", "d", 0, -60, 0);
        assertNotNull(back);
        assertEquals("Needs a second fish", back.problem());
        assertNull(again.get("lain", "d", 0, -60, 0));
        again.remove(back);
        again.save();
        assertTrue(new MachineMemory(file).in("s", "d").isEmpty());
        Files.writeString(file, "{rusak");
        assertTrue(new MachineMemory(file).in("s", "d").isEmpty());
    }
}
