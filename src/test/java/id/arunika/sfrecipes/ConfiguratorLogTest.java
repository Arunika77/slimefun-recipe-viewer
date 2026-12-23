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
        return ConfiguratorLog.fill(kind, lines(messages), n -> new Cell(null, n, 1));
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
    void readsAquariumFromHamaUniverse() {
        String fish = "Hardened Metal Ingot Fish was successfully added";
        Result full = fill(Kind.AQUARIUM, fish, fish, "Fish Pellet was successfully added");
        assertEquals("Fish Pellet", full.supply().name);
        assertEquals("Hardened Metal Ingot Fish", full.subjects().get(1).name);
        // pelletnya habis di tas: pellet lama sudah dijatuhkan, jadi mesinnya tanpa pellet
        Result noPellet = fill(Kind.AQUARIUM, fish, fish, "Not enough items to fill the machine");
        assertNull(noPellet.supply());
        assertEquals("Hardened Metal Ingot Fish", noPellet.subjects().get(1).name);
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
