package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.ProgressionTree;
import id.arunika.sfrecipes.data.ProgressionTree.ResolvedTier;
import id.arunika.sfrecipes.data.ProgressionTree.TierDef;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ProgressionTreeTest {
    private static RecipeIndex index;

    @BeforeAll
    static void init() {
        index = new RecipeIndex(SlimefunData.loadFromClasspath());
    }

    @Test
    void allCuratedMilestonesExistAreUniqueAndHaveCraftableRecipes() {
        Set<String> seen = new HashSet<>();
        int total = 0;
        for (TierDef tier : ProgressionTree.CURATED_TIERS) {
            assertFalse(tier.itemKeys().isEmpty());
            for (String key : tier.itemKeys()) {
                assertTrue(seen.add(key), "Duplicate milestone key: " + key);
                assertNotNull(index.getItem(key), "Missing milestone item in database: " + key);
                assertNotNull(CraftPlanner.selectPrimaryRecipe(index, key, false),
                        "Milestone item should have a craftable primary recipe: " + key);
                total++;
            }
        }
        assertEquals(104, total);
    }

    @Test
    void resolveTiersCountsAutomatedMilestonesAndSeparatesCustomItems() {
        Set<String> auto = Set.of("DURALUMIN_INGOT", "STEEL_INGOT", "NTW_CONTROLLER");
        List<ResolvedTier> tiers = ProgressionTree.resolveTiers(index, auto);
        assertEquals(7, tiers.size());
        assertEquals(104, ProgressionTree.curatedMilestoneCount(tiers));
        assertEquals(2, ProgressionTree.curatedAutomatedCount(tiers));
        assertEquals(1, ProgressionTree.customAutomatedCount(tiers));
        ResolvedTier custom = tiers.get(tiers.size() - 1);
        assertEquals("custom", custom.id());
        assertEquals(List.of("NTW_CONTROLLER"), custom.itemKeys());
    }
}
