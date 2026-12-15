package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.CultivationBreeding;
import id.arunika.sfrecipes.data.CultivationBreeding.BreedingChain;
import id.arunika.sfrecipes.data.CultivationBreeding.ChainStep;
import id.arunika.sfrecipes.data.CultivationBreeding.CrossResult;
import id.arunika.sfrecipes.data.CultivationBreeding.FloraStats;
import id.arunika.sfrecipes.data.CultivationBreeding.OffspringOutcome;
import id.arunika.sfrecipes.data.CultivationBreeding.PlantEntry;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CultivationBreedingTest {
    private static CultivationBreeding breeding;

    @BeforeAll
    static void init() {
        RecipeIndex index = new RecipeIndex(SlimefunData.loadFromClasspath());
        breeding = CultivationBreeding.fromIndex(index);
    }

    @Test
    void loadsAll89PlantsAndReachableTreeWith7StartersAndMaxTier8() {
        assertEquals(89, breeding.allPlants().size());
        assertEquals(7, breeding.plantsByTier(0).size());
        assertEquals(8, breeding.maxTier());

        Set<String> starters = new HashSet<>();
        for (PlantEntry pe : breeding.plantsByTier(0)) {
            starters.add(pe.itemKey());
            assertTrue(pe.primal());
        }
        assertTrue(starters.contains("CLT_PLANT_DARKNESS"));
        assertTrue(starters.contains("CLT_PLANT_LIGHT"));
        assertTrue(starters.contains("CLT_PLANT_EARTH"));
        assertTrue(starters.contains("CLT_PLANT_WATER"));
        assertTrue(starters.contains("CLT_PLANT_FIRE"));
        assertTrue(starters.contains("CLT_PLANT_AIR"));
        assertTrue(starters.contains("CLT_PLANT_POWER"));

        int reachable = 0;
        for (int t = 0; t <= breeding.maxTier(); t++) {
            reachable += breeding.plantsByTier(t).size();
        }
        assertEquals(89, reachable);
    }

    @Test
    void crossSimulationMatchesCropSticksAndPropagationRules() {
        FloraStats base = new FloraStats(1, 1, 1);

        // 1. Single-child distinct pair: Earth + Water -> Dirt
        CrossResult dirtRes = breeding.simulateCross("CLT_PLANT_EARTH", "CLT_PLANT_WATER", base, base);
        assertTrue(dirtRes.compatible());
        assertFalse(dirtRes.identicalParents());
        OffspringOutcome dirtChild = dirtRes.outcomes().stream()
                .filter(o -> "CLT_PLANT_DIRT".equals(o.plant().itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(0.05, dirtChild.cropSticksChance(), 1e-9);
        assertEquals(0.25, dirtChild.propagationChance(), 1e-9);
        assertEquals(0.90, dirtRes.cropSticksNoSpawnChance(), 1e-9);

        // 2. Shared-parent 2-child pair: Coal + Earth -> Raw Iron or Raw Copper
        // Permutations average (0.05 + 0.90 * 0.05) / 2 = 0.0475 each on Crop Sticks, 12.5% each in Propagation
        CrossResult oreRes = breeding.simulateCross("CLT_PLANT_COAL", "CLT_PLANT_EARTH", base, base);
        assertTrue(oreRes.compatible());
        OffspringOutcome iron = oreRes.outcomes().stream()
                .filter(o -> "CLT_PLANT_RAW_IRON".equals(o.plant().itemKey()))
                .findFirst().orElseThrow();
        OffspringOutcome copper = oreRes.outcomes().stream()
                .filter(o -> "CLT_PLANT_RAW_COPPER".equals(o.plant().itemKey()))
                .findFirst().orElseThrow();
        assertEquals(0.0475, iron.cropSticksChance(), 1e-9);
        assertEquals(0.0475, copper.cropSticksChance(), 1e-9);
        assertEquals(0.125, iron.propagationChance(), 1e-9);
        assertEquals(0.125, copper.propagationChance(), 1e-9);
        assertEquals(0.81, oreRes.cropSticksNoSpawnChance(), 1e-9);

        // 3. Self-breeding pair: Darkness + Darkness -> Spider (MyBezo commit 71a7007: always spreads when breed fails)
        CrossResult spiderRes = breeding.simulateCross("CLT_PLANT_DARKNESS", "CLT_PLANT_DARKNESS", base, base);
        assertTrue(spiderRes.compatible());
        assertTrue(spiderRes.identicalParents());
        OffspringOutcome spiderChild = spiderRes.outcomes().stream()
                .filter(o -> o.isChild() && "CLT_PLANT_SPIDER".equals(o.plant().itemKey()))
                .findFirst().orElseThrow();
        OffspringOutcome darkSelf = spiderRes.outcomes().stream()
                .filter(o -> !o.isChild() && "CLT_PLANT_DARKNESS".equals(o.plant().itemKey()))
                .findFirst().orElseThrow();
        assertEquals(0.05, spiderChild.cropSticksChance(), 1e-9);
        assertEquals(0.95, darkSelf.cropSticksChance(), 1e-9);
        assertEquals(0.0, spiderRes.cropSticksNoSpawnChance(), 1e-9);
        assertEquals(0.25, spiderChild.propagationChance(), 1e-9);
        assertEquals(0.75, darkSelf.propagationChance(), 1e-9);

        // 4. Same-plant clone without child pair: Dirt + Dirt -> 100% spread-mutate / clone
        CrossResult cloneRes = breeding.simulateCross("CLT_PLANT_DIRT", "CLT_PLANT_DIRT", base, base);
        assertTrue(cloneRes.compatible());
        assertEquals(1, cloneRes.outcomes().size());
        assertEquals(1.0, cloneRes.outcomes().get(0).cropSticksChance(), 1e-9);
        assertEquals(1.0, cloneRes.outcomes().get(0).propagationChance(), 1e-9);

        // 5. Incompatible distinct pair: Dirt + Diamond -> not compatible
        CrossResult badRes = breeding.simulateCross("CLT_PLANT_DIRT", "CLT_PLANT_DIAMOND", base, base);
        assertFalse(badRes.compatible());
        assertTrue(badRes.outcomes().isEmpty());
    }

    @Test
    void breedingChainsReachEndgamePlantsFromStartersOnly() {
        for (String targetKey : new String[]{"CLT_PLANT_DIAMOND", "CLT_PLANT_WITHER", "CLT_PLANT_ENDER_DRAGON"}) {
            BreedingChain chain = breeding.breedingChainFor(targetKey);
            assertNotNull(chain);
            assertFalse(chain.requiredStarters().isEmpty());
            assertFalse(chain.steps().isEmpty());

            Set<String> available = new HashSet<>();
            for (PlantEntry s : chain.requiredStarters()) {
                assertEquals(0, s.tier());
                available.add(s.itemKey());
            }
            for (ChainStep step : chain.steps()) {
                assertTrue(available.contains(step.parent1().itemKey()),
                        "Missing parent1 " + step.parent1().itemKey() + " before step " + step.child().itemKey());
                assertTrue(available.contains(step.parent2().itemKey()),
                        "Missing parent2 " + step.parent2().itemKey() + " before step " + step.child().itemKey());
                available.add(step.child().itemKey());
            }
            assertTrue(available.contains(targetKey));
            assertEquals(targetKey, chain.steps().get(chain.steps().size() - 1).child().itemKey());
        }
    }

    @Test
    void floraLevelProfileMathMatchesCultivationSource() {
        FloraStats avg = CultivationBreeding.averageStats(new FloraStats(1, 2, 3), new FloraStats(4, 5, 6));
        assertEquals(3, avg.level());
        assertEquals(4, avg.speed());
        assertEquals(5, avg.strength());

        assertEquals(0.2, CultivationBreeding.mutationChancePerStat(1), 1e-9);
        assertEquals(1.0, CultivationBreeding.mutationChancePerStat(9), 1e-9);
        assertEquals(1.0, CultivationBreeding.mutationChancePerStat(10), 1e-9);

        assertEquals(180.0, CultivationBreeding.propagationSeconds(1), 1e-6);
        assertEquals(30.0, CultivationBreeding.propagationSeconds(10), 1e-6);

        assertEquals(2, CultivationBreeding.dropAmount(1, 2));
        assertEquals(4, CultivationBreeding.dropAmount(5, 2));
        assertEquals(6, CultivationBreeding.dropAmount(10, 2));
    }
}
