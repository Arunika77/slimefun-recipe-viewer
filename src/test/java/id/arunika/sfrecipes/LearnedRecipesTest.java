package id.arunika.sfrecipes;

import id.arunika.sfrecipes.automake.AutoMakeMath;
import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.LearnedRecipes;
import id.arunika.sfrecipes.data.LearnedRecipes.GuideItem;
import id.arunika.sfrecipes.data.LearnedRecipes.Status;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.SlimefunData.LoreLine;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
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

/** [resep-guide] Membaca halaman resep Slimefun Guide. ID item baru di sini hanya contoh. */
class LearnedRecipesTest {
    private static final SlimefunData.Database DATA = SlimefunData.loadFromClasspath();
    private static final String NEW = "NTW_EXPANSION_TEST_DRIVE";
    private static final GuideItem WORKBENCH = sf("NTW_EXPANSION_WORKBENCH", "Networks Expansion Workbench", 1);

    private static GuideItem sf(String id, String name, int count) {
        return new GuideItem(id, "minecraft:chiseled_bookshelf", name, true, count, "aqua", false,
                List.of(new LoreLine("Test", "gray", false)), null, null, null, false);
    }

    private static GuideItem vanilla(String id, String name, boolean named, int count) {
        return new GuideItem(null, id, name, named, count, "white", false, List.of(), null, null, null, false);
    }

    private static List<GuideItem> page(GuideItem type, GuideItem out, GuideItem... grid) {
        List<GuideItem> slots = new ArrayList<>(Arrays.asList(new GuideItem[27]));
        slots.set(0, vanilla("minecraft:enchanted_book", "Back", true, 1));
        int[] at = {3, 4, 5, 12, 13, 14, 21, 22, 23};
        for (int i = 0; i < grid.length; i++) {
            slots.set(at[i], grid[i]);
        }
        slots.set(10, type);
        slots.set(16, out);
        return slots;
    }

    @Test
    void newItemGetsRecipePlanAndAutoMake() {
        LearnedRecipes learned = new LearnedRecipes(DATA, null);
        var r = learned.read(page(WORKBENCH, sf(NEW, "Test Drive", 2),
                sf("NTW_OPTIC_CABLE", "Optic Cable", 4), null, vanilla("minecraft:diamond", "Diamond", false, 3)));
        assertEquals(Status.SAVED, r.status());
        assertTrue(r.changed());

        RecipeIndex index = new RecipeIndex(DATA);
        assertNull(index.getItem(NEW));
        index.replace(learned.merged());
        RecipeDef recipe = index.getRecipesFor(NEW).getFirst();
        assertEquals("NTW_EXPANSION_WORKBENCH", recipe.recipeType());
        assertTrue(AutoMakeMath.isSupported(recipe.recipeType()));
        assertEquals(2, recipe.output().count());
        assertEquals(4, recipe.grid().get(0).count());
        assertNull(recipe.grid().get(1));
        assertEquals("minecraft:diamond", recipe.grid().get(2).id());
        assertEquals("networks_expansion", index.getItem(NEW).addon());
        assertEquals(1, index.searchCatalog("@guide test drive").size());
        assertEquals(NEW, index.identifyItemKey("minecraft:stone", "x", List.of(), NEW));
        assertTrue(index.getUsesFor("NTW_OPTIC_CABLE").contains(recipe));
        assertEquals(recipe, CraftPlanner.selectPrimaryRecipe(index, NEW, true));
        // membaca halaman yang sama lagi tidak memuat ulang apa pun
        assertFalse(learned.read(page(WORKBENCH, sf(NEW, "Test Drive", 2),
                sf("NTW_OPTIC_CABLE", "Optic Cable", 4), null, vanilla("minecraft:diamond", "Diamond", false, 3))).changed());
    }

    @Test
    void mobCardSavedUnderTheSharedIdIsDropped(@TempDir Path dir) {
        Path file = dir.resolve("guide.json");
        GuideItem infuser = sf("IE_MOB_DATA_INFUSER", "Mob Data Infuser", 1);
        GuideItem beef = vanilla("minecraft:beef", "Raw Beef", false, 64);
        LearnedRecipes old = new LearnedRecipes(DATA, file);
        old.read(page(infuser, sf(RecipeIndex.MOB_CARD_ID, "Mob Data Card", 1), beef));
        old.read(page(WORKBENCH, sf(NEW, "Test Drive", 1), beef));
        assertEquals(2, old.keys().size());
        LearnedRecipes loaded = new LearnedRecipes(DATA, file);
        assertEquals(List.of(NEW), loaded.keys());
        assertNull(new RecipeIndex(loaded.merged()).getItem(RecipeIndex.MOB_CARD_ID));
        assertEquals(Status.BUNDLED,
                loaded.read(page(infuser, sf("IE_MOB_DATA_CARD_COW", "Mob Data Card", 1), beef)).status());
    }

    @Test
    void lockedIngredientIsNeverSavedAsBarrier() {
        LearnedRecipes learned = new LearnedRecipes(DATA, null);
        var r = learned.read(page(WORKBENCH, sf(NEW, "Test Drive", 1),
                vanilla("minecraft:barrier", "Cell Drive", true, 1), sf("NTW_OPTIC_CABLE", "Optic Cable", 1)));
        assertEquals(Status.LOCKED, r.status());
        assertTrue(learned.keys().isEmpty());
        assertTrue(new RecipeIndex(learned.merged()).getRecipesFor(NEW).isEmpty());
    }

    @Test
    void newMachineAndNewIngredientAreKeptToo() {
        LearnedRecipes learned = new LearnedRecipes(DATA, null);
        learned.read(page(sf("ZZTEST_WORKSHOP", "Card Workshop", 1), sf(NEW, "Test Drive", 1), sf("ZZTEST_PART", "Part", 5)));
        RecipeIndex index = new RecipeIndex(learned.merged());
        RecipeDef recipe = index.getRecipesFor(NEW).getFirst();
        assertEquals("Card Workshop", index.getRecipeType(recipe.recipeType()).name());
        assertFalse(AutoMakeMath.isSupported(recipe.recipeType()));
        assertNotNull(index.getItem("ZZTEST_PART"));
        assertNotNull(index.getItem("ZZTEST_WORKSHOP"));
        assertNotNull(index.getAddon(index.getItem("ZZTEST_PART").addon()));
    }

    @Test
    void bundledAndOtherPagesAreLeftAlone() {
        LearnedRecipes learned = new LearnedRecipes(DATA, null);
        assertEquals(Status.BUNDLED, learned.read(page(WORKBENCH, sf("NTW_EXPANSION_ASSEMBLY_DRIVE", "Assembly Drive", 1),
                vanilla("minecraft:dirt", "Dirt", false, 1))).status());
        assertEquals(Status.NOT_RECIPE, learned.read(page(WORKBENCH, vanilla("minecraft:dirt", "Dirt", false, 1))).status());
        assertEquals(Status.NOT_RECIPE, learned.read(page(null, null)).status());
        assertEquals(Status.TOO_BIG, learned.read(page(sf("IE_INFINITY_WORKBENCH", "Infinity Workbench (6x6)", 1),
                sf(NEW, "Test Drive", 1), vanilla("minecraft:dirt", "Dirt", false, 1))).status());
        assertEquals(Status.NO_RECIPE, learned.read(page(WORKBENCH, sf(NEW, "Test Drive", 1))).status());
        assertTrue(learned.keys().isEmpty());
        assertTrue(LearnedRecipes.isGuideTitle("Slimefun Guide"));
        assertFalse(LearnedRecipes.isGuideTitle("Fast Expansion Workbench"));
    }

    @Test
    void pageTitledWithItemNameIsAlsoRead() {
        LearnedRecipes learned = new LearnedRecipes(DATA, null);
        var slots = page(WORKBENCH, sf(NEW, "Test Drive", 1), sf("NTW_OPTIC_CABLE", "Optic Cable", 1));
        assertEquals(Status.NOT_RECIPE, learned.read("Large Chest", slots).status());
        // menu mesin dengan item Slimefun di kotak hias bukan halaman resep
        slots.set(9, sf("NTW_OPTIC_CABLE", "Optic Cable", 1));
        assertEquals(Status.NOT_RECIPE, learned.read("Test Drive", slots).status());
        assertTrue(learned.keys().isEmpty());
        slots.set(9, null);
        assertEquals(Status.SAVED, learned.read("\u00a73Test Drive", slots).status());
        // nama kosong tidak boleh cocok dengan semua judul
        assertFalse(LearnedRecipes.isItemTitle("Large Chest", ""));
        assertFalse(LearnedRecipes.isItemTitle("Large Chest", "Air"));
    }

    @Test
    void networksPageWithoutIdsIsNeverSaved() {
        LearnedRecipes learned = new LearnedRecipes(DATA, null);
        GuideItem bench = vanilla("minecraft:bamboo_block", "Networks Expansion Workbench", true, 1);
        GuideItem cable = vanilla("minecraft:string", "Optic Cable", true, 1);
        var slots = page(bench, vanilla("minecraft:beacon", "Test Drive", true, 1), cable);
        slots.set(0, null);
        slots.set(1, vanilla("minecraft:enchanted_book", "Back", true, 1));
        assertEquals(Status.NO_ID, learned.read("Test Drive", slots).status());
        assertEquals(Status.NOT_RECIPE, learned.read("Large Chest", slots).status());
        assertTrue(learned.keys().isEmpty());
        // sudah tersimpan lewat pencarian: tidak diminta lagi
        learned.read(page(WORKBENCH, sf(NEW, "Test Drive", 1), sf("NTW_OPTIC_CABLE", "Optic Cable", 1)));
        assertEquals(Status.SAVED, learned.read("Test Drive", slots).status());
        slots.set(16, vanilla("minecraft:beacon", "Assembly Drive", true, 1));
        assertEquals(Status.BUNDLED, learned.read("Assembly Drive", slots).status());
        // Slimefun memotong kata cari yang panjang di judul
        assertTrue(LearnedRecipes.isSearchTitle("Searching for: Machine Asse...", "Machine Assembly Drive"));
        assertFalse(LearnedRecipes.isSearchTitle("Machine Assembly Drive", "Machine Assembly Drive"));
        assertFalse(LearnedRecipes.isSearchTitle("Large Chest", "Machine Assembly Drive"));
    }

    @Test
    void savedFileIsReadBackAndReleaseDataWins(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("guide.json");
        LearnedRecipes learned = new LearnedRecipes(DATA, file);
        learned.read(page(WORKBENCH, sf(NEW, "Test Drive", 1), sf("NTW_OPTIC_CABLE", "Optic Cable", 1)));
        LearnedRecipes again = new LearnedRecipes(DATA, file);
        assertEquals(List.of(NEW), again.keys());
        assertEquals(learned.export(), again.export());

        // rilis berikutnya sudah memuat resepnya: catatan Guide tidak dipakai dan tidak diekspor lagi
        LearnedRecipes later = new LearnedRecipes(learned.merged(), file);
        assertTrue(later.keys().isEmpty());
        assertFalse(later.export().contains("guide:" + NEW));
        assertEquals(1, new RecipeIndex(later.merged()).getRecipesFor(NEW).size());

        again.clear();
        assertTrue(new LearnedRecipes(DATA, file).keys().isEmpty());
        Files.writeString(file, "{rusak");
        assertTrue(new LearnedRecipes(DATA, file).keys().isEmpty());
        assertTrue(Files.exists(dir.resolve("guide.json.broken")));
    }
}
