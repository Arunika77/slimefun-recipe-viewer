package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.GceGenetics;
import id.arunika.sfrecipes.data.GceGenetics.BreedingPair;
import id.arunika.sfrecipes.data.GceGenetics.ChickenEntry;
import id.arunika.sfrecipes.data.GceGenetics.OffspringChance;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class GceGeneticsTest {
    private static GceGenetics genetics;

    @BeforeAll
    static void init() {
        RecipeIndex index = new RecipeIndex(SlimefunData.loadFromClasspath());
        genetics = GceGenetics.fromIndex(index);
    }

    @Test
    void loadsAll64ChickensWithExpectedTierDistribution() {
        assertEquals(64, genetics.allChickens().size());
        int[] expectedCounts = {1, 6, 15, 20, 15, 6, 1};
        for (int t = 0; t <= 6; t++) {
            assertEquals(expectedCounts[t], genetics.chickensByTier(t).size(), "Unexpected count for tier " + t);
        }
        ChickenEntry feather = genetics.byTyping(63);
        assertNotNull(feather);
        assertEquals("GCE_FEATHER_CHICKEN_ICON", feather.itemKey());
        assertEquals("BBCCDDFFSSWW", feather.pureDna());

        ChickenEntry bone = genetics.byTyping(31);
        assertNotNull(bone);
        assertEquals("GCE_BONE_CHICKEN_ICON", bone.itemKey());
        assertEquals("bbCCDDFFSSWW", bone.pureDna());

        ChickenEntry netherite = genetics.byTyping(0);
        assertNotNull(netherite);
        assertEquals("GCE_NETHERITE_CHICKEN_ICON", netherite.itemKey());
        assertEquals("bbccddffssww", netherite.pureDna());
    }

    @Test
    void dnaEncodeDecodeAndExcitationSpeedMatchSource() {
        int[] ironDustStates = GceGenetics.parseDna("bbCCddFFssWW");
        assertEquals(21, GceGenetics.typingFromStates(ironDustStates));
        assertEquals("bbCCddFFssWW", GceGenetics.formatDna(ironDustStates));
        assertEquals("GCE_IRON_DUST_CHICKEN_ICON", genetics.byTyping(21).itemKey());

        // Tier 0 pure: 14 + 0 - 2*6 = 2s; Tier 0 all heterozygous: 14 + 0 - 0 = 14s
        assertEquals(2, GceGenetics.excitationSeconds(GceGenetics.parseDna("BBCCDDFFSSWW"), 1));
        assertEquals(14, GceGenetics.excitationSeconds(GceGenetics.parseDna("BbCcDdFfSsWw"), 1));

        // Tier 6 pure (Netherite): 14 + 6 - 0 = 20s (T1) / 10s (Boosted) / 2s (Ultimate)
        ChickenEntry netherite = genetics.byTyping(0);
        assertEquals(20, netherite.pureSecT1());
        assertEquals(10, netherite.pureSecT2());
        assertEquals(2, netherite.pureSecT3());
    }

    @Test
    void punnettCrossMatchesCalcChanceCommandExactly() {
        // Bone (31) x Cobblestone (47) -> 100% Feather (visual), 0% pure
        List<OffspringChance> boneXCobble = genetics.calculateCross(
                GceGenetics.pureStatesForTyping(31),
                GceGenetics.pureStatesForTyping(47)
        );
        assertEquals(1, boneXCobble.size());
        assertEquals(63, boneXCobble.get(0).chicken().typing());
        assertEquals(1.0, boneXCobble.get(0).totalChance(), 1e-9);
        assertEquals(0.0, boneXCobble.get(0).pureChance(), 1e-9);

        // BbCcDDFFSSWW x BbCcDDFFSSWW -> Feather 56.25%, Bone 18.75%, Cobblestone 18.75%, Coal 6.25%
        int[] f1Coal = GceGenetics.parseDna("BbCcDDFFSSWW");
        List<OffspringChance> f2Coal = genetics.calculateCross(f1Coal, f1Coal);
        Map<Integer, OffspringChance> byType = f2Coal.stream()
                .collect(Collectors.toMap(o -> o.chicken().typing(), o -> o));
        assertEquals(4, byType.size());
        assertEquals(0.5625, byType.get(63).totalChance(), 1e-9);
        assertEquals(0.0625, byType.get(63).pureChance(), 1e-9);
        assertEquals(0.1875, byType.get(31).totalChance(), 1e-9);
        assertEquals(0.1875, byType.get(47).totalChance(), 1e-9);
        assertEquals(0.0625, byType.get(15).totalChance(), 1e-9);
        assertEquals(0.0625, byType.get(15).pureChance(), 1e-9);
        double totalSum = f2Coal.stream().mapToDouble(OffspringChance::totalChance).sum();
        assertEquals(1.0, totalSum, 1e-9);

        // Diamond (1 = BBccddffssww) x Emerald (32 = bbccddffssWW) -> 100% Sulfate (33), F1 = BbccddffssWw
        List<OffspringChance> diaXEm = genetics.calculateCross(
                GceGenetics.pureStatesForTyping(1),
                GceGenetics.pureStatesForTyping(32)
        );
        assertEquals(1, diaXEm.size());
        assertEquals(33, diaXEm.get(0).chicken().typing());

        // Gen 2: BbccddffssWw x BbccddffssWw -> 6.25% Netherite
        int[] f1Neth = GceGenetics.parseDna("BbccddffssWw");
        Map<Integer, OffspringChance> f2Neth = genetics.calculateCross(f1Neth, f1Neth).stream()
                .collect(Collectors.toMap(o -> o.chicken().typing(), o -> o));
        assertEquals(0.0625, f2Neth.get(0).totalChance(), 1e-9);
        assertEquals(0.0625, f2Neth.get(0).pureChance(), 1e-9);

        // Backcross shortcut: bbccddffssWw x bbccddffssWw -> 25% Netherite
        int[] backcrossParent = GceGenetics.parseDna("bbccddffssWw");
        Map<Integer, OffspringChance> bcRes = genetics.calculateCross(backcrossParent, backcrossParent).stream()
                .collect(Collectors.toMap(o -> o.chicken().typing(), o -> o));
        assertEquals(0.25, bcRes.get(0).totalChance(), 1e-9);
        assertEquals(0.25, bcRes.get(0).pureChance(), 1e-9);

        // Verify exactGenotypeChance matches CalcChanceCommand (BbccddffssWw x BbccddffssWw -> bbccddffssWw = 1/8)
        assertEquals(0.125, GceGenetics.exactGenotypeChance(
                f1Neth, f1Neth, GceGenetics.parseDna("bbccddffssWw")), 1e-9);
    }

    @Test
    void optimalPairsMatchMendelianTierMinusOneRule() {
        assertTrue(genetics.optimalPairsFor(63).isEmpty());
        assertTrue(genetics.optimalPairsFor(31).isEmpty());

        List<BreedingPair> coalPairs = genetics.optimalPairsFor(15);
        assertEquals(1, coalPairs.size());
        assertEquals("GCE_BONE_CHICKEN_ICON", coalPairs.get(0).parent1().itemKey());
        assertEquals("GCE_COBBLESTONE_CHICKEN_ICON", coalPairs.get(0).parent2().itemKey());
        assertEquals("BbCcDDFFSSWW", coalPairs.get(0).f1Dna());

        int[] expectedCounts = {0, 0, 1, 3, 6, 10, 15};
        for (ChickenEntry target : genetics.allChickens()) {
            List<BreedingPair> pairs = genetics.optimalPairsFor(target.typing());
            assertEquals(expectedCounts[target.tier()], pairs.size(), "Pair count mismatch for " + target.itemKey());
            for (BreedingPair pair : pairs) {
                assertEquals(target.tier() - 1, pair.parent1().tier());
                assertEquals(target.tier() - 1, pair.parent2().tier());
                assertEquals(target.typing(), pair.parent1().typing() & pair.parent2().typing());
                assertEquals(0.0625, pair.f2Chance(), 1e-9);
            }
        }
    }
}
