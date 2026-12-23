package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.ConfiguratorLog;
import id.arunika.sfrecipes.data.ConfiguratorLog.Line;
import id.arunika.sfrecipes.data.ConfiguratorLog.Result;
import id.arunika.sfrecipes.data.ConfiguratorLog.Type;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ConfiguratorLogTest {
    private static List<Line> lines(String... messages) {
        return Stream.of(messages).map(ConfiguratorLog::parse).toList();
    }

    private static Result fill(Kind kind, String... messages) {
        return ConfiguratorLog.fill(kind, lines(messages), n -> new Cell(null, n, 1), null);
    }

    @Test
    void readsMessages() {
        assertEquals(new Line(Type.ADDED, "Reinforced Alloy Ingot Fish"),
                ConfiguratorLog.parse("\u00a7bReinforced Alloy Ingot Fish\u00a7a was successfully added"));
        assertEquals(Type.MISSING, ConfiguratorLog.parse("\u00a76Not enough items to fill the machine").type());
        assertEquals(Type.OTHER, ConfiguratorLog.parse("Configuration successfully set").type());
        assertEquals(Type.OTHER, ConfiguratorLog.parse("The input configurator is set to the following machine: MF_MAGIC_AQUARIUM").type());
        assertEquals(Type.OTHER, ConfiguratorLog.parse("Magic Aquarium has no input slots").type());
        assertNull(ConfiguratorLog.parse("Taka is now AFK."));
    }

    @Test
    void fillsMachine() {
        Result two = fill(Kind.AQUARIUM, "Coal Fish was successfully added", "Coal Fish was successfully added");
        assertEquals("Coal Fish", two.subjects().get(1).name);
        assertNull(two.supply());
        // urutan slot Propagation dimulai dari nectar
        Result plants = fill(Kind.PROPAGATION, "Genetic Nectar was successfully added",
                "Cultivation Plant: Coal was successfully added", "Not enough items to fill the machine");
        assertEquals("Genetic Nectar", plants.supply().name);
        assertEquals("Cultivation Plant: Coal", plants.subjects().get(0).name);
        assertNull(plants.subjects().get(1));
        assertNull(fill(Kind.CLOCHE, "Not enough items to fill the machine").subjects().get(0));
    }

    @Test
    void keepsPelletsButNotNectar() {
        Cell old = new Cell(null, "old", 5);
        List<Line> added = lines("A was successfully added");
        assertEquals(old, ConfiguratorLog.fill(Kind.AQUARIUM, added, n -> new Cell(null, n, 1), old).supply());
        assertNull(ConfiguratorLog.fill(Kind.PROPAGATION, added, n -> new Cell(null, n, 1), old).supply());
    }

    @Test
    void splitsQuickClicks() {
        List<Line> four = lines("A was successfully added", "A was successfully added",
                "A was successfully added", "Not enough items to fill the machine");
        assertEquals(List.of(four.subList(0, 2), four.subList(2, 4)), ConfiguratorLog.split(four, Kind.AQUARIUM, 3));
        assertEquals(1, ConfiguratorLog.split(four.subList(0, 2), Kind.AQUARIUM, 3).size());
        assertEquals(2, ConfiguratorLog.split(four.subList(0, 2), Kind.REFINERY, 2).size());
        assertEquals(List.of(), ConfiguratorLog.split(four, Kind.AQUARIUM, 1));
    }
}
