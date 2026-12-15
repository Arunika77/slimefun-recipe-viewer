package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.SlimeTinkerData;
import id.arunika.sfrecipes.data.SlimeTinkerData.BuildSummary;
import id.arunika.sfrecipes.data.SlimeTinkerData.PartSlot;
import id.arunika.sfrecipes.data.SlimeTinkerData.TraitMatch;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class SlimeTinkerDataTest {
    private static final Pattern CJK_PATTERN = Pattern.compile("[\\u4e00-\\u9fff\\u3400-\\u4dbf]");

    @Test
    void loadsAll57Materials145TraitsAnd6ModifiersWithoutCjk() {
        SlimeTinkerData data = SlimeTinkerData.loadFromClasspath();
        assertEquals(57, data.allMaterials().size());
        assertEquals(145, data.totalTraitCount());
        assertEquals(6, data.modifiers().size());
        assertEquals(14, data.partCosts().size());

        long core = data.allMaterials().stream().filter(m -> "Core".equals(m.addon())).count();
        long dyna = data.allMaterials().stream().filter(m -> "DynaTech".equals(m.addon())).count();
        long ntw = data.allMaterials().stream().filter(m -> "Networks".equals(m.addon())).count();
        assertEquals(49, core);
        assertEquals(5, dyna);
        assertEquals(3, ntw);

        for (var mat : data.allMaterials()) {
            assertFalse(CJK_PATTERN.matcher(mat.name()).find(), "CJK in material name: " + mat.id());
            for (var tr : mat.traits().values()) {
                assertFalse(CJK_PATTERN.matcher(tr.name()).find(), "CJK in trait name: " + tr.traitId());
                assertFalse(CJK_PATTERN.matcher(tr.description()).find(), "CJK in trait desc: " + tr.traitId());
            }
        }
    }

    @Test
    void reverseEffectSearchFindsExpectedMaterialsAndPartSlots() {
        SlimeTinkerData data = SlimeTinkerData.loadFromClasspath();

        List<TraitMatch> smelt = data.searchTraits("smelt", null, null);
        assertTrue(smelt.stream().anyMatch(m ->
                "CORINTHIAN_BRONZE".equals(m.material().id())
                        && m.slot() == PartSlot.HEAD
                        && "Blazing".equals(m.trait().name())));

        List<TraitMatch> hammer = data.searchTraits("3x3", null, null);
        assertTrue(hammer.stream().anyMatch(m ->
                "REINFORCED_ALLOY".equals(m.material().id())
                        && m.slot() == PartSlot.HEAD
                        && "Hammer".equals(m.trait().name())));
        assertTrue(hammer.stream().anyMatch(m ->
                "HARDENED_METAL".equals(m.material().id())
                        && m.slot() == PartSlot.ROD
                        && "Hammer".equals(m.trait().name())));

        List<TraitMatch> nausea = data.searchTraits("nausea", PartSlot.ROD, null);
        assertTrue(nausea.stream().anyMatch(m ->
                "CORINTHIAN_BRONZE".equals(m.material().id()) && "Hot Hot Hot".equals(m.trait().name())));

        List<TraitMatch> poison = data.searchTraits("poison", null, null);
        assertTrue(poison.stream().anyMatch(m -> "LEAD".equals(m.material().id()) && m.slot() == PartSlot.HEAD));
        assertTrue(poison.stream().anyMatch(m -> "LEAD".equals(m.material().id()) && m.slot() == PartSlot.PLATES));
        assertTrue(poison.stream().anyMatch(m -> "LEAD".equals(m.material().id()) && m.slot() == PartSlot.LINKS));

        List<TraitMatch> levitation = data.searchTraits("levitation", PartSlot.LINKS, "DynaTech");
        assertTrue(levitation.stream().anyMatch(m ->
                "GHOSTLY_ESSENCE".equals(m.material().id()) && "Ghost Shadow".equals(m.trait().name())));
    }

    @Test
    void buildSummaryCombinesToolAndArmorBuildsAndResolvesMaterialLookup() {
        SlimeTinkerData data = SlimeTinkerData.loadFromClasspath();

        BuildSummary tool = data.buildSummary(false, "CORINTHIAN_BRONZE", "WARPED_ROOT", "HARDENED_METAL");
        assertFalse(tool.armourMode());
        assertEquals(3, tool.slots().size());
        assertEquals("Blazing", tool.slots().get(0).trait().name());
        assertEquals("Recovery", tool.slots().get(1).trait().name());
        assertEquals("Hammer", tool.slots().get(2).trait().name());
        assertTrue(tool.planItemKeys().contains("CORINTHIAN_BRONZE_INGOT"));
        assertTrue(tool.planItemKeys().contains("HARDENED_METAL_INGOT"));

        BuildSummary armor = data.buildSummary(true, "HARDENED_METAL", "SLIME", "REINFORCED_ALLOY");
        assertTrue(armor.armourMode());
        assertEquals(3, armor.slots().size());
        assertEquals("Tough", armor.slots().get(0).trait().name());
        assertEquals("Elastic", armor.slots().get(1).trait().name());
        assertEquals("Wither Proof", armor.slots().get(2).trait().name());
        assertTrue(armor.planItemKeys().contains("REINFORCED_ALLOY_INGOT"));

        assertEquals("REINFORCED_ALLOY", data.findMaterialForItemKey("REINFORCED_ALLOY_ALLOY").id());
        assertEquals("REINFORCED_ALLOY", data.findMaterialForItemKey("REINFORCED_ALLOY_LIQUID").id());
        assertEquals("REINFORCED_ALLOY", data.findMaterialForItemKey("BLOCK_CAST_REINFORCED").id());
        assertEquals("GOLD", data.findMaterialForItemKey("GOLD_LIQUID").id());
    }
}
