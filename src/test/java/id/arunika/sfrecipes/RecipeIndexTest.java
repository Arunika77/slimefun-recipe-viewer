package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RecipeIndexTest {
    private static RecipeIndex index;

    @BeforeAll
    static void init() {
        index = new RecipeIndex(SlimefunData.loadFromClasspath());
    }

    @Test
    void lookupRecipesAndUsesIncludingTags() {
        assertFalse(index.getRecipesFor("PORTABLE_CRAFTER").isEmpty());
        assertFalse(index.getRecipesFor("ENDER_TALISMAN_ANVIL").isEmpty());
        assertFalse(index.getUsesFor("minecraft:oak_log").isEmpty(), "Tag LOGS should match oak_log uses");
        assertTrue(index.getUsesFor("minecraft:oak_log").stream().anyMatch(r -> "TABLE_SAW".equals(r.recipeType())));
    }

    @Test
    void searchSupportsPlainGroupAndLoreTokens() {
        var crafter = index.searchCatalog("portable crafter");
        assertTrue(crafter.stream().anyMatch(e -> "PORTABLE_CRAFTER".equals(e.key())));

        var altar = index.searchCatalog("@ancient_altar");
        assertFalse(altar.isEmpty());
        assertTrue(altar.stream().anyMatch(e -> "AIR_RUNE".equals(e.key())));

        var radiation = index.searchCatalog("#radiation");
        assertTrue(radiation.stream().anyMatch(e -> "URANIUM".equals(e.key())));
    }

    @Test
    void identifiesBukkitSlimefunSlimefunFabricAndToInfinityStacks() {
        // 1. Server Bukkit PDC explicit ID
        assertEquals("PORTABLE_CRAFTER", index.identifyItemKey("minecraft:player_head", "Anything", List.of(), "PORTABLE_CRAFTER"));
        // 2. slimefun-fabric registry ID
        assertEquals("PORTABLE_CRAFTER", index.identifyItemKey("slimefun:portable_crafter", "Portable Crafter", List.of(), null));
        // 3. To Infinity base + custom_name + lore disambiguation for Organic Fertilizer
        assertEquals("WHEAT_FERTILIZER", index.identifyItemKey(
                "minecraft:player_head",
                "Organic Fertilizer",
                List.of("Content: Wheat"),
                null
        ));
        assertEquals("CARROT_FERTILIZER", index.identifyItemKey(
                "minecraft:player_head",
                "Organic Fertilizer",
                List.of("Content: Carrots"),
                null
        ));
        // 4. Vanilla ingredient participating in Slimefun recipes
        assertEquals("minecraft:flint", index.identifyItemKey("minecraft:flint", "Flint", List.of(), null));
    }

    @Test
    void mobCardsAreToldApartByTheirMob() {
        assertEquals("IE_MOB_DATA_CARD_IRON_GOLEM", index.mobCardKey("iron_golem"));
        assertEquals(null, index.mobCardKey("not_a_mob"));
        assertEquals(null, index.mobCardKey(""));
        for (String mob : List.of("cow", "sheep", "chicken", "villager", "pig", "bee", "salmon", "cod", "pufferfish",
                "slime", "magma_cube", "ghast", "witch", "zombie", "spider", "skeleton", "creeper", "wither_skeleton",
                "enderman", "guardian", "phantom", "iron_golem", "blaze", "wither", "ender_dragon", "vex")) {
            assertTrue(index.getRecipesFor(index.mobCardKey(mob)).stream()
                    .anyMatch(r -> "IE_MOB_DATA_INFUSER".equals(r.recipeType())), mob);
        }
    }

    @Test
    void supportsSupremeSearchRecipesDropsAndLegacyAliases() {
        var supremeEntries = index.searchCatalog("@supreme");
        assertTrue(supremeEntries.size() >= 450, "Expected @supreme group search to return Supreme items");

        assertTrue(index.getRecipesFor("SUPREME_PICKAXE_THORNIUM").stream()
                .anyMatch(r -> "SUPREME_MULTIBLOCK_GEAR".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("SUPREME_THORNIUM_BIT").stream()
                .anyMatch(r -> "SUPREME_QUARRY".equals(r.recipeType())));

        // Legacy SupremeExpansion ID compatibility
        assertEquals("SUPREME_SUPREME_NUGGETS_QUARRY",
                index.identifyItemKey("minecraft:player_head", "Unique Nuggets Quarry", List.of(), "UNIQUENUGGETS_QUARRY"));
        assertEquals("SUPREME_CORE_STONE",
                index.identifyItemKey("minecraft:player_head", "Supreme Stone", List.of(), "RESOURCE_CORE_STONE"));
    }

    @Test
    void filterTabsIsolateSlimefunCoreAndAddonItems() {
        var tabs = index.filterTabs();
        assertEquals(21, tabs.size());
        assertEquals("all", tabs.get(0).id());
        assertEquals("slimefun", tabs.get(1).id());
        assertEquals("supreme", tabs.get(2).id());
        assertEquals("magic_fishing", tabs.get(3).id());
        assertEquals("infinity_expansion2", tabs.get(4).id());
        assertEquals("networks_expansion", tabs.get(5).id());
        assertEquals("smg", tabs.get(6).id());
        assertEquals("gce", tabs.get(7).id());
        assertEquals("foxy_machines", tabs.get(8).id());
        assertEquals("fluffy_machines", tabs.get(9).id());
        assertEquals("dynatech", tabs.get(10).id());
        assertEquals("cultivation", tabs.get(11).id());
        assertEquals("bump", tabs.get(12).id());
        assertEquals("slimetinker", tabs.get(13).id());
        assertEquals("fast_machines", tabs.get(14).id());
        assertEquals("fn_amplifications", tabs.get(15).id());
        assertEquals("slimeframe", tabs.get(16).id());
        assertEquals("flowerpower", tabs.get(17).id());
        assertEquals("extratools", tabs.get(18).id());
        assertEquals("extragear", tabs.get(19).id());
        assertEquals("vanilla", tabs.get(20).id());
        var vanilla = index.searchCatalog("", "vanilla");
        assertEquals(tabs.get(20).itemCount(), vanilla.size());
        assertTrue(vanilla.size() > 400, "vanilla items: " + vanilla.size());
        for (var e : vanilla) {
            assertTrue(e.key().startsWith("minecraft:") && !index.getRecipesFor(e.key()).isEmpty(), e.key());
        }
        assertTrue(index.searchCatalog("gravel", "vanilla").stream().anyMatch(e -> e.key().equals("minecraft:gravel")));
        assertTrue(index.searchCatalog("@crusher sand", "vanilla").stream().anyMatch(e -> e.key().equals("minecraft:sand")));
        // plain crafting and smelting stay out
        assertTrue(index.searchCatalog("", "vanilla").stream().noneMatch(e -> e.key().equals("minecraft:diamond_pickaxe")));
        assertTrue(index.searchCatalog("", "vanilla").stream().noneMatch(e -> e.key().equals("minecraft:crafting_table")));

        var sfOnly = index.searchCatalog("", "slimefun");
        var supOnly = index.searchCatalog("", "supreme");
        var mfOnly = index.searchCatalog("", "magic_fishing");
        var ieOnly = index.searchCatalog("", "infinity_expansion2");
        var ntwOnly = index.searchCatalog("", "networks_expansion");
        var smgOnly = index.searchCatalog("", "smg");
        var gceOnly = index.searchCatalog("", "gce");
        var foxyOnly = index.searchCatalog("", "foxy_machines");
        var fluffyOnly = index.searchCatalog("", "fluffy_machines");
        var dynaOnly = index.searchCatalog("", "dynatech");
        var cltOnly = index.searchCatalog("", "cultivation");
        var bumpOnly = index.searchCatalog("", "bump");
        var stOnly = index.searchCatalog("", "slimetinker");
        var fmOnly = index.searchCatalog("", "fast_machines");
        var fnOnly = index.searchCatalog("", "fn_amplifications");
        var sfmOnly = index.searchCatalog("", "slimeframe");
        var fpOnly = index.searchCatalog("", "flowerpower");
        var etOnly = index.searchCatalog("", "extratools");
        var egOnly = index.searchCatalog("", "extragear");
        assertEquals(667, supOnly.size());
        assertEquals(304, mfOnly.size());
        assertEquals(411, ieOnly.size());
        assertEquals(315, ntwOnly.size());
        assertEquals(108, smgOnly.size());
        assertEquals(87, gceOnly.size());
        assertEquals(80, foxyOnly.size());
        assertEquals(75, fluffyOnly.size());
        assertEquals(332, dynaOnly.size());
        assertEquals(1396, cltOnly.size());
        assertEquals(35, bumpOnly.size());
        assertEquals(223, stOnly.size());
        assertEquals(53, fmOnly.size());
        assertEquals(194, fnOnly.size());
        assertEquals(175, sfmOnly.size());
        assertEquals(23, fpOnly.size());
        assertEquals(8, etOnly.size());
        assertEquals(59, egOnly.size());
        assertTrue(sfOnly.stream().allMatch(e -> "slimefun".equals(e.item().addon())));
        assertTrue(supOnly.stream().allMatch(e -> "supreme".equals(e.item().addon())));
        assertTrue(mfOnly.stream().allMatch(e -> "magic_fishing".equals(e.item().addon())));
        assertTrue(ieOnly.stream().allMatch(e -> "infinity_expansion2".equals(e.item().addon())));
        assertTrue(ntwOnly.stream().allMatch(e -> "networks_expansion".equals(e.item().addon())));
        assertTrue(smgOnly.stream().allMatch(e -> "smg".equals(e.item().addon())));
        assertTrue(gceOnly.stream().allMatch(e -> "gce".equals(e.item().addon())));
        assertTrue(foxyOnly.stream().allMatch(e -> "foxy_machines".equals(e.item().addon())));
        assertTrue(fluffyOnly.stream().allMatch(e -> "fluffy_machines".equals(e.item().addon())));
        assertTrue(dynaOnly.stream().allMatch(e -> "dynatech".equals(e.item().addon())));
        assertTrue(cltOnly.stream().allMatch(e -> "cultivation".equals(e.item().addon())));
        assertTrue(bumpOnly.stream().allMatch(e -> "bump".equals(e.item().addon())));
        assertTrue(stOnly.stream().allMatch(e -> "slimetinker".equals(e.item().addon())));
        assertTrue(fmOnly.stream().allMatch(e -> "fast_machines".equals(e.item().addon())));
        assertTrue(fnOnly.stream().allMatch(e -> "fn_amplifications".equals(e.item().addon())));
        assertTrue(sfmOnly.stream().allMatch(e -> "slimeframe".equals(e.item().addon())));
        assertTrue(fpOnly.stream().allMatch(e -> "flowerpower".equals(e.item().addon())));
        assertTrue(etOnly.stream().allMatch(e -> "extratools".equals(e.item().addon())));
        assertTrue(egOnly.stream().allMatch(e -> "extragear".equals(e.item().addon())));

        var supQuarry = index.searchCatalog("quarry", "supreme");
        var sfQuarry = index.searchCatalog("quarry", "slimefun");
        assertEquals(9, supQuarry.size()); // 7 Quarries + Supreme Nugget + Thornium Bit (from SUPREME_QUARRY)
        assertTrue(sfQuarry.stream().noneMatch(e -> "supreme".equals(e.item().addon())));
        assertFalse(index.searchCatalog("thornerite", "supreme").isEmpty());
        assertTrue(index.searchCatalog("thornerite", "slimefun").isEmpty());
        assertTrue(index.searchCatalog("thornerite", "magic_fishing").isEmpty());
        assertFalse(index.searchCatalog("portable crafter", "slimefun").isEmpty());
        assertTrue(index.searchCatalog("portable crafter", "supreme").isEmpty());
        assertTrue(index.searchCatalog("portable crafter", "magic_fishing").isEmpty());
        assertFalse(index.searchCatalog("aqua core", "magic_fishing").isEmpty());
        assertTrue(index.searchCatalog("aqua core", "supreme").isEmpty());
        assertFalse(index.searchCatalog("world breaker", "infinity_expansion2").isEmpty());
        assertTrue(index.searchCatalog("world breaker", "supreme").isEmpty());
        assertFalse(index.searchCatalog("quantum storage", "networks_expansion").isEmpty());
        assertTrue(index.searchCatalog("quantum storage", "supreme").isEmpty());
        assertFalse(index.searchCatalog("cobblestone generator", "smg").isEmpty());
        assertTrue(index.searchCatalog("cobblestone generator", "supreme").isEmpty());
        assertFalse(index.searchCatalog("excitation chamber", "gce").isEmpty());
        assertTrue(index.searchCatalog("excitation chamber", "supreme").isEmpty());
        assertFalse(index.searchCatalog("improvement forge", "foxy_machines").isEmpty());
        assertTrue(index.searchCatalog("improvement forge", "supreme").isEmpty());
        assertFalse(index.searchCatalog("smart factory", "fluffy_machines").isEmpty());
        assertTrue(index.searchCatalog("smart factory", "supreme").isEmpty());
        assertFalse(index.searchCatalog("tesseract", "dynatech").isEmpty());
        assertTrue(index.searchCatalog("tesseract", "supreme").isEmpty());
        assertFalse(index.searchCatalog("garden cloche", "cultivation").isEmpty());
        assertTrue(index.searchCatalog("garden cloche", "supreme").isEmpty());
        assertFalse(index.searchCatalog("sky_devil_sword", "bump").isEmpty());
        assertFalse(index.searchCatalog("appraisal", "bump").isEmpty());
        assertTrue(index.searchCatalog("sky_devil_sword", "supreme").isEmpty());
        assertFalse(index.searchCatalog("smeltery", "slimetinker").isEmpty());
        assertFalse(index.searchCatalog("boomerite", "slimetinker").isEmpty());
        assertTrue(index.searchCatalog("boomerite", "supreme").isEmpty());
        assertFalse(index.searchCatalog("fast core", "fast_machines").isEmpty());
        assertFalse(index.searchCatalog("fast smeltery", "fast_machines").isEmpty());
        assertFalse(index.searchCatalog("bedrock", "fast_machines").isEmpty());
        assertTrue(index.searchCatalog("fast core", "supreme").isEmpty());
        assertFalse(index.searchCatalog("power xpansion", "fn_amplifications").isEmpty());
        assertFalse(index.searchCatalog("armor impair gem", "fn_amplifications").isEmpty());
        assertTrue(index.searchCatalog("power xpansion", "supreme").isEmpty());
        assertFalse(index.searchCatalog("nosam pickaxe", "slimeframe").isEmpty());
        assertFalse(index.searchCatalog("condensed plate", "slimeframe").isEmpty());
        assertTrue(index.searchCatalog("nosam pickaxe", "supreme").isEmpty());
        assertFalse(index.searchCatalog("magic basin", "flowerpower").isEmpty());
        assertFalse(index.searchCatalog("recall charm", "flowerpower").isEmpty());
        assertFalse(index.searchCatalog("infinity apple", "flowerpower").isEmpty());
        assertTrue(index.searchCatalog("magic basin", "supreme").isEmpty());
        assertFalse(index.searchCatalog("gold transmuter", "extratools").isEmpty());
        assertFalse(index.searchCatalog("vaporizer", "extratools").isEmpty());
        assertFalse(index.searchCatalog("concrete factory", "extratools").isEmpty());
        assertTrue(index.searchCatalog("gold transmuter", "supreme").isEmpty());
        assertFalse(index.searchCatalog("cobalt sword", "extragear").isEmpty());
        assertFalse(index.searchCatalog("copper helmet", "extragear").isEmpty());
        assertFalse(index.searchCatalog("reinforced sword", "extragear").isEmpty());
        assertTrue(index.searchCatalog("cobalt sword", "supreme").isEmpty());
    }

    @Test
    void supportsExtraGearSwordsArmorEnchantsAndToInfinity() {
        var copperSword = index.getItem("COPPER_SWORD");
        assertNotNull(copperSword);
        assertTrue(copperSword.enchants());
        assertNotNull(copperSword.whenComponent());
        assertTrue(copperSword.lore().stream().anyMatch(l -> "Smite II".equals(l.text())));
        var copperSwordRec = index.getRecipesFor("COPPER_SWORD").get(0);
        assertEquals("ENHANCED_CRAFTING_TABLE", copperSwordRec.recipeType());
        assertEquals("COPPER_INGOT", copperSwordRec.grid().get(1).id());
        assertEquals("COPPER_INGOT", copperSwordRec.grid().get(4).id());
        assertEquals("minecraft:stick", copperSwordRec.grid().get(7).id());

        var copperHelmet = index.getItem("COPPER_HELMET");
        assertEquals("minecraft:leather_helmet", copperHelmet.base());
        assertTrue(copperHelmet.lore().stream().anyMatch(l -> "Blast Protection II".equals(l.text())));
        var copperHelmetRec = index.getRecipesFor("COPPER_HELMET").get(0);
        assertEquals("ARMOR_FORGE", copperHelmetRec.recipeType());
        assertEquals(5, copperHelmetRec.grid().stream().filter(s -> s != null && "COPPER_INGOT".equals(s.id())).count());

        var gildedSword = index.getItem("GILDED_IRON_SWORD");
        assertEquals("minecraft:golden_sword", gildedSword.base());
        assertTrue(gildedSword.lore().stream().anyMatch(l -> "Bane of Arthropods VIII".equals(l.text())));
        assertTrue(gildedSword.lore().stream().anyMatch(l -> "Unbreaking X".equals(l.text())));

        var cobaltChest = index.getItem("COBALT_CHESTPLATE");
        assertEquals("minecraft:iron_chestplate", cobaltChest.base());
        assertNotNull(cobaltChest.whenComponent());
        assertTrue(cobaltChest.lore().stream().anyMatch(l -> "Protection VII".equals(l.text())));
        assertTrue(cobaltChest.lore().stream().anyMatch(l -> "Unbreaking VII".equals(l.text())));
        var cobaltChestRec = index.getRecipesFor("COBALT_CHESTPLATE").get(0);
        assertEquals("ARMOR_FORGE", cobaltChestRec.recipeType());
        assertEquals(8, cobaltChestRec.grid().stream().filter(s -> s != null && "COBALT_INGOT".equals(s.id())).count());

        var reinforcedSwordRec = index.getRecipesFor("REINFORCED_SWORD").get(0);
        assertEquals("ENHANCED_CRAFTING_TABLE", reinforcedSwordRec.recipeType());
        assertEquals("REINFORCED_ALLOY_INGOT", reinforcedSwordRec.grid().get(1).id());
    }

    @Test
    void supportsExtraToolsHammerAndMachineRecipes() {
        var hammerCraft = index.getRecipesFor("HAMMER").stream()
                .filter(r -> "MAGIC_WORKBENCH".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:iron_ingot", hammerCraft.grid().get(0).id());

        var ec2Craft = index.getRecipesFor("ELECTRIC_COMPOSTER_2").stream()
                .filter(r -> "ENHANCED_CRAFTING_TABLE".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("ELECTRIC_COMPOSTER", ec2Craft.grid().get(4).id());

        assertTrue(index.getRecipesFor("IRON_DUST").stream()
                .anyMatch(r -> "ET_HAMMER".equals(r.recipeType())
                        && "minecraft:iron_ore".equals(r.grid().get(5).id())));
        assertTrue(index.getRecipesFor("IRON_DUST").stream()
                .anyMatch(r -> "ET_HAMMER".equals(r.recipeType())
                        && "minecraft:deepslate_iron_ore".equals(r.grid().get(5).id())));
        assertTrue(index.getRecipesFor("minecraft:gravel").stream()
                .anyMatch(r -> "ET_HAMMER".equals(r.recipeType())
                        && "minecraft:cobblestone".equals(r.grid().get(5).id())));

        var gt24k = index.getRecipesFor("minecraft:gold_nugget").stream()
                .filter(r -> "ET_GOLD_TRANSMUTER".equals(r.recipeType())
                        && "GOLD_24K".equals(r.grid().get(0).id()))
                .findFirst()
                .orElseThrow();
        assertEquals(49, gt24k.output().count());
        assertTrue(index.getRecipesFor("GOLD_DUST").stream()
                .anyMatch(r -> "ET_GOLD_TRANSMUTER".equals(r.recipeType())
                        && "minecraft:gold_ingot".equals(r.grid().get(0).id())));

        assertTrue(index.getUsesFor("minecraft:oak_leaves").stream()
                .anyMatch(r -> "ET_ELECTRIC_COMPOSTER".equals(r.recipeType())
                        && r.grid().get(0).count() == 8
                        && "minecraft:dirt".equals(r.output().id())));
        assertTrue(index.getRecipesFor("minecraft:nether_wart").stream()
                .anyMatch(r -> "ET_ELECTRIC_COMPOSTER".equals(r.recipeType())
                        && "minecraft:wheat".equals(r.grid().get(0).id())
                        && r.grid().get(0).count() == 4));

        assertTrue(index.getRecipesFor("minecraft:cobblestone").stream()
                .anyMatch(r -> "ET_COBBLESTONE_GENERATOR".equals(r.recipeType())
                        && "COBBLESTONE_GENERATOR".equals(r.grid().get(0).id())));

        var vapSalt = index.getRecipesFor("SALT").stream()
                .filter(r -> "ET_VAPORIZER".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:water_bucket", vapSalt.grid().get(0).id());
        assertEquals(4, vapSalt.output().count());
        assertTrue(index.getRecipesFor("SULFATE").stream()
                .anyMatch(r -> "ET_VAPORIZER".equals(r.recipeType())
                        && "minecraft:lava_bucket".equals(r.grid().get(0).id())
                        && r.output().count() == 16));
        assertTrue(index.getRecipesFor("SULFATE").stream()
                .anyMatch(r -> "ET_VAPORIZER".equals(r.recipeType())
                        && "minecraft:magma_block".equals(r.grid().get(0).id())
                        && r.output().count() == 1));

        var blackConcrete = index.getRecipesFor("minecraft:black_concrete").stream()
                .filter(r -> "ET_CONCRETE_FACTORY".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:black_concrete_powder", blackConcrete.grid().get(0).id());
        assertEquals(8, blackConcrete.grid().get(0).count());
        assertEquals(8, blackConcrete.output().count());

        assertTrue(index.getRecipesFor("minecraft:sand").stream()
                .anyMatch(r -> "ET_PULVERIZER".equals(r.recipeType())
                        && "minecraft:stone".equals(r.grid().get(0).id())
                        && r.grid().get(0).count() == 4));
        assertTrue(index.getRecipesFor("minecraft:soul_sand").stream()
                .anyMatch(r -> "ET_PULVERIZER".equals(r.recipeType())
                        && "minecraft:netherrack".equals(r.grid().get(0).id())
                        && r.grid().get(0).count() == 4));
    }

    @Test
    void supportsFlowerPowerMagicBasinCharmsPotionsAndTome() {
        var basinRec = index.getRecipesFor("MAGIC_BASIN").stream()
                .filter(r -> "MULTIBLOCK".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals(4, basinRec.grid().stream().filter(s -> s != null && "minecraft:item_frame".equals(s.id())).count());
        assertEquals("EXPERIENCE_CAULDRON", basinRec.grid().get(4).id());

        var creamRec = index.getRecipesFor("MAGIC_CREAM").stream()
                .filter(r -> "MOB_DROP".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:slime_spawn_egg", creamRec.grid().get(4).id());

        var poppy = index.getItem("GLISTENING_POPPY");
        assertNotNull(poppy);
        assertTrue(poppy.enchants());
        var poppyRec = index.getRecipesFor("GLISTENING_POPPY").stream()
                .filter(r -> "FP_MAGIC_BASIN".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:poppy", poppyRec.grid().get(0).id());
        assertEquals("MAGIC_CREAM", poppyRec.grid().get(1).id());

        var redCrystalRec = index.getRecipesFor("RED_CRYSTAL").stream()
                .filter(r -> "FP_MAGIC_BASIN".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals(4, redCrystalRec.grid().stream().filter(java.util.Objects::nonNull).count());
        assertEquals("GLISTENING_POPPY", redCrystalRec.grid().get(0).id());
        assertEquals("minecraft:ghast_tear", redCrystalRec.grid().get(3).id());

        var speedCharm = index.getRecipesFor("MOVEMENT_SPEED_CHARM").get(0);
        assertEquals("minecraft:potion#strong_swiftness", speedCharm.grid().get(1).id());
        assertEquals("Potion of Swiftness II", index.getDisplayName("minecraft:potion#strong_swiftness"));

        var dmgCharm = index.getRecipesFor("DAMAGE_CHARM").get(0);
        assertEquals("minecraft:potion#strong_strength", dmgCharm.grid().get(1).id());
        assertEquals("Potion of Strength II", index.getDisplayName("minecraft:potion#strong_strength"));

        var hpCharm = index.getRecipesFor("HEALTH_CHARM").get(0);
        assertEquals("minecraft:potion#strong_healing", hpCharm.grid().get(1).id());
        assertEquals("Potion of Healing II", index.getDisplayName("minecraft:potion#strong_healing"));

        var kbCharm = index.getRecipesFor("KNOCKBACK_RESISTANCE_CHARM").get(0);
        assertEquals("minecraft:potion#strong_slowness", kbCharm.grid().get(1).id());
        assertEquals("Potion of Slowness IV", index.getDisplayName("minecraft:potion#strong_slowness"));

        var infApple = index.getItem("INFINITY_APPLE");
        assertNotNull(infApple);
        assertEquals(63, infApple.headHash().length());
        assertNotNull(infApple.whenComponent());
    }

    @Test
    void supportsSlimeFrameFoundryRelicsPrimeComponentsPlatesAndMachines() {
        assertTrue(index.getRecipesFor("WF_FOUNDRY").stream()
                .anyMatch(r -> "MULTIBLOCK".equals(r.recipeType())));

        var plateRec = index.getRecipesFor("WF_PYROTIC_ALLOY_PLATE").stream()
                .filter(r -> "ENHANCED_CRAFTING_TABLE".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("WF_PYROTIC_ALLOY", plateRec.grid().get(0).id());
        assertEquals("WF_ARGON_CRYSTAL", plateRec.grid().get(4).id());

        var condensedRec = index.getRecipesFor("WF_CONDENSED_PLATE").stream().findFirst().orElseThrow();
        assertEquals(9, condensedRec.grid().stream().filter(s -> s != null && s.id().endsWith("_PLATE")).count());

        var astralCore = index.getItem("WF_ASTRAL_PRIME_GEN_CORE");
        assertNotNull(astralCore);
        assertNotNull(astralCore.headHash());
        assertEquals(64, astralCore.headHash().length());
        assertTrue(index.getRecipesFor("WF_ASTRAL_PRIME_GEN_CORE").stream()
                .anyMatch(r -> "WF_RELIC_REWARD".equals(r.recipeType())
                        && r.grid().get(0) != null
                        && "WF_NEO_A1".equals(r.grid().get(0).id())));

        var primePick = index.getRecipesFor("WF_PRIME_NOSAM_PICK").stream().findFirst().orElseThrow();
        assertEquals("WF_PRIME_NOSAM_PICK_VSE", primePick.grid().get(3).id());
        assertEquals("WF_PRIME_NOSAM_PICK_TC", primePick.grid().get(5).id());
        assertEquals("WF_PRIME_NOSAM_PICK_NNC", primePick.grid().get(7).id());

        assertTrue(index.getRecipesFor("WF_PYROL").stream()
                .anyMatch(r -> "WF_NOSAM_MINING".equals(r.recipeType())
                        && r.grid().get(5) != null
                        && "minecraft:end_stone".equals(r.grid().get(5).id())));
        assertTrue(index.getRecipesFor("WF_OROKIN_CELL").stream()
                .anyMatch(r -> "WF_MOB_DROP".equals(r.recipeType())));
        assertEquals(0x0000FF, index.getItem("WF_CRYO_HELMET").leatherColor());
        assertTrue(index.getRecipesFor("SULFATE").stream()
                .anyMatch(r -> "WF_SULFATE_PRODUCER".equals(r.recipeType())));
    }

    @Test
    void supportsFnAmplificationsMultiblocksMachinesGemsStaffsAndLore() {
        assertTrue(index.getRecipesFor("FN_ASSEMBLY_STATION").stream()
                .anyMatch(r -> "MULTIBLOCK".equals(r.recipeType())));

        var r1 = index.getItem("FN_POWER_XPANSION_POWER_R1");
        assertNotNull(r1);
        assertTrue(r1.lore().stream().anyMatch(l -> l.text().contains("100,000 J Buffer")));
        assertTrue(r1.lore().stream().anyMatch(l -> l.text().contains("236 J/t (Day Rate)")));
        assertTrue(r1.lore().stream().anyMatch(l -> l.text().contains("138 J/t (Night Rate)")));
        var r1Rec = index.getRecipesFor("FN_POWER_XPANSION_POWER_R1").stream()
                .filter(r -> "FN_ASSEMBLY_STATION".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("TIN_INGOT", r1Rec.grid().get(1).id());
        assertEquals(8, r1Rec.grid().get(1).count());

        var clayGen = index.getItem("FMG_GENERATOR_CLAY");
        assertTrue(clayGen.lore().stream().anyMatch(l -> l.text().contains("32 ticks")));
        var clayGenRec = index.getRecipesFor("FMG_GENERATOR_CLAY").stream().findFirst().orElseThrow();
        assertEquals("SMG_GENERATOR_GRAVEL", clayGenRec.grid().get(3).id());

        var gem = index.getItem("FN_GEM_ARMOR_IMPAIR");
        assertTrue(gem.lore().stream().anyMatch(l -> l.text().contains("Tier I: 3%")));
        assertTrue(gem.lore().stream().anyMatch(l -> l.text().contains("Tier IV: 15%")));

        var staff = index.getItem("FN_STAFF_AIR_STRIDER");
        assertTrue(staff.lore().stream().anyMatch(l -> l.text().contains("10 left")));

        assertTrue(index.getRecipesFor("REINFORCED_PLATE").stream()
                .anyMatch(r -> "FN_ELECTRIC_COMPRESSOR".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("GOLD_24K").stream()
                .anyMatch(r -> "FN_ELECTRIC_INGOT_CONDENSER".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("GOLD_22K").stream()
                .anyMatch(r -> "FN_ELECTRIC_RECYCLER".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("AUTO_ENCHANTER_2").stream()
                .anyMatch(r -> "FN_ELECTRIC_TRANSFORMER".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("ELECTRIC_FURNACE").stream()
                .anyMatch(r -> "FN_ELECTRIC_DOWNGRADER".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("minecraft:clay").stream()
                .anyMatch(r -> "FN_MATERIAL_GENERATOR".equals(r.recipeType())));
    }

    @Test
    void supportsFastMachinesNormalBedrockAndAddonMachines() {
        var fastCore = index.getRecipesFor("FM_FAST_CORE").stream()
                .filter(r -> "ENHANCED_CRAFTING_TABLE".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("SMALL_CAPACITOR", fastCore.grid().get(4).id());
        assertEquals("REDSTONE_ALLOY", fastCore.grid().get(7).id());

        var altar = index.getRecipesFor("FM_FAST_ANCIENT_ALTAR").stream()
                .filter(r -> "MAGIC_WORKBENCH".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("FM_FAST_CORE", altar.grid().get(4).id());
        assertEquals("FM_STACKED_ANCIENT_PEDESTAL", altar.grid().get(6).id());
        assertEquals("ANCIENT_ALTAR", altar.grid().get(7).id());

        var inf2 = index.getRecipesFor("FM_FAST_INFINITY_WORKBENCH_2").stream().findFirst().orElseThrow();
        assertEquals("IE_INFINITY_WORKBENCH", inf2.grid().get(7).id());

        var ntw = index.getRecipesFor("FM_FAST_QUANTUM_WORKBENCH").stream().findFirst().orElseThrow();
        assertEquals("NTW_QUANTUM_WORKBENCH", ntw.grid().get(7).id());

        var bedrockEct = index.getRecipesFor("FM_FAST_ENHANCED_CRAFTING_TABLE_BEDROCK").stream().findFirst().orElseThrow();
        assertEquals("ELECTRIC_MOTOR", bedrockEct.grid().get(1).id());
        assertEquals("HEATING_COIL", bedrockEct.grid().get(3).id());
        assertEquals("FM_FAST_ENHANCED_CRAFTING_TABLE", bedrockEct.grid().get(4).id());
    }

    @Test
    void supportsSlimeTinkerWorkstationsCastsAlloysAndMods() {
        var alloy = index.getRecipesFor("REINFORCED_ALLOY_ALLOY").stream()
                .filter(r -> "ST_SMELTERY_ALLOY".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("DAMASCUS_STEEL_LIQUID", alloy.grid().get(0).id());
        assertEquals("HARDENED_METAL_LIQUID", alloy.grid().get(1).id());

        var castPick = index.getRecipesFor("CAST_PICKAXEHEAD").stream()
                .filter(r -> "ST_SMELTERY_CAST".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("BRASS_INGOT", castPick.grid().get(0).id());
        assertEquals("DIE_PICKAXE_HEAD", castPick.grid().get(1).id());

        var modRed = index.getRecipesFor("MOD_REDSTONE_DUMMY").stream()
                .filter(r -> "ST_MOD_STATION".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:redstone", modRed.grid().get(0).id());
        assertEquals(128, modRed.grid().get(0).count());

        assertTrue(index.getRecipesFor("IRON_LIQUID").stream()
                .anyMatch(r -> "ST_SMELTERY_MELT".equals(r.recipeType())));
    }

    @Test
    void supportsBumpItemsRecipesAndCompressedRandomEquipment() {
        var skyDevil = index.getRecipesFor("SKY_DEVIL_SWORD").stream()
                .filter(r -> "ENHANCED_CRAFTING_TABLE".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("SKY_SWORD", skyDevil.grid().get(3).id());
        assertEquals("UPDATE_POWER", skyDevil.grid().get(4).id());
        assertEquals("DEVIL_SWORD", skyDevil.grid().get(5).id());

        var appraisal = index.getRecipesFor("APPRAISAL").stream()
                .filter(r -> "ENHANCED_CRAFTING_TABLE".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("CPU", appraisal.grid().get(4).id());

        assertTrue(index.getRecipesFor("OLD_COIN").stream()
                .anyMatch(r -> "BUMP_GETGOLD_SPADE".equals(r.recipeType())));

        var compEquip = index.getItem("COMPRESSED_RANDOM_EQUIPMENT");
        assertNotNull(compEquip);
        assertEquals("bb82d5e2033ce8d9821d53e59d480f3dd60b4f9e555f67056c938c0240e16ffe", compEquip.headHash());
        var compRecipes = index.getRecipesFor("COMPRESSED_RANDOM_EQUIPMENT").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .toList();
        assertEquals(3, compRecipes.size());

        var qualId = index.getRecipesFor("QUALITY_IDENTIFIER").stream()
                .filter(r -> "SMELTERY".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("COMPRESSED_RANDOM_EQUIPMENT", qualId.grid().get(0).id());

        var boneSword = index.getRecipesFor("BONE_SWORD").stream().findFirst().orElseThrow();
        assertEquals("minecraft:bone_block", boneSword.grid().get(1).id());
        assertEquals(64, boneSword.grid().get(1).count());
    }

    @Test
    void supportsCultivationPlantsBreedingKitchenBushesTreesAndCompressed() {
        var dirtBreed = index.getRecipesFor("CLT_PLANT_DIRT").stream()
                .filter(r -> "CLT_PLANT_BREEDING".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("CLT_PLANT_EARTH", dirtBreed.grid().get(3).id());
        assertEquals("CLT_CROP_STICKS", dirtBreed.grid().get(4).id());
        assertEquals("CLT_PLANT_WATER", dirtBreed.grid().get(5).id());

        assertTrue(index.getRecipesFor("minecraft:diamond").stream()
                .anyMatch(r -> "CLT_PLANT_HARVEST".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("CLT_TOMATO").stream()
                .anyMatch(r -> "CLT_BUSH".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("CLT_BANANA").stream()
                .anyMatch(r -> "CLT_TREE".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("CLT_PEPPERONI").stream()
                .anyMatch(r -> "CLT_FINISHING".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("CLT_PIZZA_PEPPERONI").stream()
                .anyMatch(r -> "CLT_BAKING".equals(r.recipeType())));

        var clocheX64 = index.getRecipesFor("CLT_GARDEN_CLOCHE_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("CLT_GARDEN_CLOCHE_X32", clocheX64.grid().get(0).id());
        assertEquals(2, clocheX64.grid().get(0).count());

        assertEquals(16776960, index.getItem("CLT_ORANGE_JUICE").potionColor());
        assertEquals(16777215, index.getItem("CLT_SOYLENT").potionColor());
    }

    @Test
    void supportsDynaTechApiariesGrowthChambersVexCardOrechidAndCompressed() {
        var tesseract = index.getRecipesFor("DYNATECH_TESSERACT").stream()
                .filter(r -> "MAGIC_WORKBENCH".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, tesseract.output().count());

        assertEquals(8, index.getRecipesFor("DYNATECH_MACHINE_SCRAP").get(0).output().count());
        assertEquals(8, index.getRecipesFor("DYNATECH_ADVANCED_MACHINE_SCRAP").get(0).output().count());

        var lavaBottle = index.getItem("DYNATECH_LAVA_BOTTLE");
        var milkBottle = index.getItem("DYNATECH_MILK_BOTTLE");
        assertEquals(16753920, lavaBottle.potionColor());
        assertEquals(16777215, milkBottle.potionColor());

        assertTrue(index.getRecipesFor("DYNATECH_WITHER_SKELETON_GOLEM").stream()
                .anyMatch(r -> "MULTIBLOCK".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("STARDUST_METEOR").stream()
                .anyMatch(r -> "GEO_MINER".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("DYNATECH_STAR_DUST").stream()
                .anyMatch(r -> "GRIND_STONE".equals(r.recipeType())
                        && "STARDUST_METEOR".equals(r.grid().get(0).id())));

        var vexCardItem = index.getItem("IE_MOB_DATA_CARD_VEX");
        assertEquals("minecraft:netherite_chestplate", vexCardItem.base());
        var vexInfuse = index.getRecipesFor("IE_MOB_DATA_CARD_VEX").stream()
                .filter(r -> "IE_MOB_DATA_INFUSER".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("IE_MOB_DATA_CARD_EMPTY", vexInfuse.grid().get(4).id());
        assertEquals("DYNATECH_VEX_GEM", vexInfuse.grid().get(0).id());
        assertEquals(16, vexInfuse.grid().get(0).count());
        assertTrue(index.getUsesFor("IE_MOB_DATA_CARD_VEX").stream()
                .anyMatch(r -> "IE_MOB_SIMULATION_CHAMBER".equals(r.recipeType())
                        && "DYNATECH_VEX_GEM".equals(r.output().id())));
        assertTrue(index.getUsesFor("IE_MOB_DATA_CARD_VEX").stream()
                .anyMatch(r -> "IE_MOB_SIMULATION_CHAMBER".equals(r.recipeType())
                        && "DYNATECH_GHOSTLY_ESSENCE".equals(r.output().id())));

        var goldApiaryX64 = index.getRecipesFor("DYNATECH_GOLD_24KMINERALIZED_APIARY_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("DYNATECH_GOLD_24KMINERALIZED_APIARY_X32", goldApiaryX64.grid().get(0).id());
        assertEquals(2, goldApiaryX64.grid().get(0).count());
        assertTrue(index.getUsesFor("DYNATECH_GOLD_24KMINERALIZED_APIARY").stream()
                .anyMatch(r -> "DYNATECH_MINERALIZED_APIARY".equals(r.recipeType())
                        && "GOLD_24K".equals(r.output().id())));

        var endGcX64 = index.getRecipesFor("DYNATECH_END_GROWTH_CHAMBER_MARK_2_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("DYNATECH_END_GROWTH_CHAMBER_MARK_2_X32", endGcX64.grid().get(0).id());
        assertEquals(2, endGcX64.grid().get(0).count());

        assertTrue(index.getRecipesFor("minecraft:shroomlight").stream()
                .anyMatch(r -> "DYNATECH_GROWTH_CHAMBER_NETHER".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("minecraft:oak_leaves").stream()
                .anyMatch(r -> "DYNATECH_GROWTH_CHAMBER".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("minecraft:ancient_debris").stream()
                .anyMatch(r -> "DYNATECH_ORECHID".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("DYNATECH_COAL_COKE").stream()
                .anyMatch(r -> "DYNATECH_OVENING".equals(r.recipeType())));
    }

    @Test
    void supportsFluffyMachinesBarrelsMultiblocksMachinesAndCompressed() {
        var bottomless = index.getRecipesFor("BOTTOMLESS_FLUFFY_BARREL").stream()
                .filter(r -> "ENHANCED_CRAFTING_TABLE".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("MASSIVE_FLUFFY_BARREL", bottomless.grid().get(1).id());
        assertEquals("MASSIVE_FLUFFY_BARREL", bottomless.grid().get(4).id());

        var elevator = index.getRecipesFor("ALTERNATE_ELEVATOR_PLATE").get(0);
        assertEquals(2, elevator.output().count());

        assertTrue(index.getRecipesFor("ANCIENT_BOOK").stream()
                .anyMatch(r -> "ANCIENT_ALTAR".equals(r.recipeType()) && "altar_ring".equals(r.shapeMode())));

        var heli = index.getItem("HELICOPTER_HAT");
        assertNotNull(heli);
        assertEquals(65535, heli.leatherColor());

        var fpRune = index.getItem("FIREPROOF_RUNE");
        assertNotNull(fpRune);
        assertEquals(16753920, fpRune.fireworkColor());

        for (String mbKey : new String[]{"FOUNDRY", "CRANK_GENERATOR", "EXP_DISPENSER"}) {
            assertTrue(index.getRecipesFor(mbKey).stream()
                    .anyMatch(r -> "MULTIBLOCK".equals(r.recipeType())),
                    "Expected MULTIBLOCK recipe for " + mbKey);
        }

        var sfX64 = index.getRecipesFor("SMART_FACTORY_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("SMART_FACTORY_X32", sfX64.grid().get(0).id());
        assertEquals(2, sfX64.grid().get(0).count());

        var autoEctX8 = index.getRecipesFor("AUTO_ENHANCED_CRAFTING_TABLE_X8").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("AUTO_ENHANCED_CRAFTING_TABLE", autoEctX8.grid().get(0).id());
        assertEquals(8, autoEctX8.grid().get(0).count());

        var sfReinforced = index.getRecipesFor("REINFORCED_ALLOY_INGOT").stream()
                .filter(r -> "FLUFFY_SMART_FACTORY".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertTrue(sfReinforced.grid().stream().anyMatch(s -> s != null && "minecraft:coal".equals(s.id()) && s.count() == 64));

        var sfMotorRecipes = index.getRecipesFor("ELECTRIC_MOTOR").stream()
                .filter(r -> "FLUFFY_SMART_FACTORY".equals(r.recipeType()))
                .toList();
        assertEquals(2, sfMotorRecipes.size());
        assertTrue(sfMotorRecipes.stream().anyMatch(r -> r.grid().stream().anyMatch(s -> s != null && "minecraft:netherrack".equals(s.id()) && s.count() == 32)));
        assertTrue(sfMotorRecipes.stream().anyMatch(r -> r.grid().stream().anyMatch(s -> s != null && "minecraft:magma_block".equals(s.id()) && s.count() == 2)));

        assertTrue(index.getRecipesFor("IRON_DUST").stream()
                .anyMatch(r -> "FLUFFY_ELECTRIC_DUST_FABRICATOR".equals(r.recipeType())));
        assertTrue(index.getUsesFor("minecraft:granite").stream()
                .anyMatch(r -> "FLUFFY_ELECTRIC_DUST_FABRICATOR".equals(r.recipeType())));

        var siftedRec = index.getRecipesFor("SIFTED_ORE").stream()
                .filter(r -> "FLUFFY_ELECTRIC_DUST_RECYCLER".equals(r.recipeType())
                        && r.grid().get(0) != null && "COPPER_DUST".equals(r.grid().get(0).id()))
                .findFirst()
                .orElseThrow();
        assertEquals(8, siftedRec.grid().get(0).count());
    }

    @Test
    void supportsFoxyMachinesCraftingAltarBossesRefineryAndCompressed() {
        var elucidator = index.getRecipesFor("ELUCIDATOR").stream()
                .filter(r -> "ANCIENT_ALTAR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("PIXIE_QUEEN_HEART", elucidator.grid().get(4).id());

        assertTrue(index.getRecipesFor("HEALING_BOW").stream()
                .anyMatch(r -> "MAGIC_WORKBENCH".equals(r.recipeType())));

        var rune = index.getItem("UNBREAKABLE_RUNE");
        assertNotNull(rune);
        assertEquals(48128, rune.fireworkColor());

        var refX64 = index.getRecipesFor("ELECTRIC_GOLD_REFINERY_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("ELECTRIC_GOLD_REFINERY_X32", refX64.grid().get(0).id());
        assertEquals(2, refX64.grid().get(0).count());

        var gold24 = index.getRecipesFor("GOLD_24K").stream()
                .filter(r -> "FOXY_ELECTRIC_GOLD_REFINERY".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("GOLD_DUST", gold24.grid().get(0).id());
        assertEquals(11, gold24.grid().get(0).count());

        assertEquals(8, index.getRecipesFor("SACRIFICIAL_ALTAR_BLACKSTONE_BRICKS").get(0).output().count());
        assertEquals(8, index.getRecipesFor("PIXIE_DUST").get(0).output().count());
        assertNotNull(index.getItem("HELMET_FRAME"));
        assertTrue(index.getRecipesFor("AQUATIC_HELMET").stream()
                .anyMatch(r -> "HELMET_FRAME".equals(r.grid().get(4).id())));
    }

    @Test
    void supportsGceMachinesCompressedAndChickenDirectory() {
        var chamber = index.getRecipesFor("GCE_EXCITATION_CHAMBER").stream()
                .filter(r -> "ENHANCED_CRAFTING_TABLE".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:iron_chain", chamber.grid().get(3).id());
        assertEquals("minecraft:iron_chain", chamber.grid().get(5).id());
        assertEquals("SMALL_CAPACITOR", chamber.grid().get(1).id());
        assertEquals("ELECTRIC_MOTOR", chamber.grid().get(7).id());

        var chamberX64 = index.getRecipesFor("GCE_EXCITATION_CHAMBER_3_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("GCE_EXCITATION_CHAMBER_3_X32", chamberX64.grid().get(0).id());
        assertEquals(2, chamberX64.grid().get(0).count());

        var chamberX8 = index.getRecipesFor("GCE_EXCITATION_CHAMBER_3_X8").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("GCE_EXCITATION_CHAMBER_3", chamberX8.grid().get(0).id());
        assertEquals(8, chamberX8.grid().get(0).count());

        var ironDustChick = index.getItem("GCE_IRON_DUST_CHICKEN_ICON");
        assertNotNull(ironDustChick.whenComponent());
        assertEquals("Iron Dust Chicken", ironDustChick.name());
        assertTrue(index.getRecipesFor("IRON_DUST").stream()
                .anyMatch(r -> "GCE_FROM_CHICKEN".equals(r.recipeType())
                        && r.grid().get(0) != null
                        && "GCE_IRON_DUST_CHICKEN_ICON".equals(r.grid().get(0).id())));
        assertEquals("IRON_DUST",
                index.identifyItemKey("minecraft:gunpowder", "Iron Dust", List.of(), null));

        var netheriteChick = index.getItem("GCE_NETHERITE_CHICKEN_ICON");
        assertTrue(netheriteChick.lore().stream().anyMatch(l -> l.text().contains("bbccddffssww")));
        assertTrue(index.getRecipesFor("minecraft:netherite_ingot").stream()
                .anyMatch(r -> "GCE_FROM_CHICKEN".equals(r.recipeType())
                        && r.grid().get(0) != null
                        && "GCE_NETHERITE_CHICKEN_ICON".equals(r.grid().get(0).id())));

        assertTrue(index.getRecipesFor("GCE_WATER_EGG").stream()
                .anyMatch(r -> "GCE_FROM_CHICKEN".equals(r.recipeType())
                        && r.grid().get(0) != null
                        && "GCE_WATER_CHICKEN_ICON".equals(r.grid().get(0).id())));

        var coalBreed = index.getRecipesFor("GCE_COAL_CHICKEN_ICON").stream()
                .filter(r -> "GCE_GENETIC_BREEDING".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("GCE_BONE_CHICKEN_ICON", coalBreed.grid().get(3).id());
        assertEquals("GCE_PRIVATE_COOP", coalBreed.grid().get(4).id());
        assertEquals("GCE_COBBLESTONE_CHICKEN_ICON", coalBreed.grid().get(5).id());

        var nethBreeds = index.getRecipesFor("GCE_NETHERITE_CHICKEN_ICON").stream()
                .filter(r -> "GCE_GENETIC_BREEDING".equals(r.recipeType()))
                .toList();
        assertEquals(15, nethBreeds.size());
        assertTrue(nethBreeds.stream().anyMatch(r ->
                "GCE_DIAMOND_CHICKEN_ICON".equals(r.grid().get(3).id())
                        && "GCE_EMERALD_CHICKEN_ICON".equals(r.grid().get(5).id())));

        assertTrue(index.getUsesFor("GCE_BONE_CHICKEN_ICON").stream()
                .anyMatch(r -> "GCE_GENETIC_BREEDING".equals(r.recipeType())
                        && "GCE_COAL_CHICKEN_ICON".equals(r.output().id())));
    }

    @Test
    void supportsSmgGeneratorsAndCompressed() {
        var stoneBroken = index.getRecipesFor("SMG_GENERATOR_STONE_BROKEN").stream()
                .filter(r -> "SMELTERY".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("SMG_GENERATOR_COBBLESTONE", stoneBroken.grid().get(0).id());

        var cobbleX8 = index.getRecipesFor("SMG_GENERATOR_COBBLESTONE_X8").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("SMG_GENERATOR_COBBLESTONE", cobbleX8.grid().get(0).id());
        assertEquals(8, cobbleX8.grid().get(0).count());

        var cobbleX64 = index.getRecipesFor("SMG_GENERATOR_COBBLESTONE_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("SMG_GENERATOR_COBBLESTONE_X32", cobbleX64.grid().get(0).id());
        assertEquals(2, cobbleX64.grid().get(0).count());

        assertTrue(index.getRecipesFor("minecraft:blue_ice").stream()
                .anyMatch(r -> "SMG_MATERIAL_GENERATOR".equals(r.recipeType())
                        && "SMG_GENERATOR_BLUE_ICE".equals(r.grid().get(0).id())));
    }

    @Test
    void supportsNetworksExpansionRecipesAndUpgrades() {
        var qs14 = index.getRecipesFor("NTW_QUANTUM_STORAGE_14").stream()
                .filter(r -> "NTW_QUANTUM_WORKBENCH".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("NTW_QUANTUM_STORAGE_13", qs14.grid().get(4).id());

        var drawer6 = index.getRecipesFor("NTW_EXPANSION_CARGO_STORAGE_UNIT_6").stream()
                .filter(r -> "NTW_STORAGE_UNIT_UPGRADE_TABLE".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("NTW_EXPANSION_CARGO_STORAGE_UNIT_5", drawer6.grid().get(4).id());

        var drawer1Model = index.getItem("NTW_EXPANSION_CARGO_STORAGE_UNIT_1_MODEL");
        assertEquals("minecraft:player_head", drawer1Model.base());
        assertNotNull(drawer1Model.headHash());
        assertFalse(drawer1Model.headHash().isEmpty());

        var infCell = index.getRecipesFor("NTW_EXPANSION_CELL_INFINITY").stream()
                .filter(r -> "NTW_EXPANSION_WORKBENCH".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("NTW_EXPANSION_CELL_15", infCell.grid().get(4).id());

        var cable = index.getRecipesFor("NTW_OPTIC_CABLE").get(0);
        assertEquals(16, cable.output().count());

        var redBridge = index.getRecipesFor("NTW_EXPANSION_BRIDGE_RED").get(0);
        assertEquals(8, redBridge.output().count());
    }

    @Test
    void supportsInfinityExpansion2SixBySixSingularitiesCardsAndCompressed() {
        var pickRec = index.getRecipesFor("IE_INFINITY_PICKAXE").stream()
                .filter(r -> "IE_INFINITY_WORKBENCH".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("shaped_6x6", pickRec.shapeMode());
        assertEquals(36, pickRec.grid().size());

        var ironSingRecipes = index.getRecipesFor("IE_IRON_SINGULARITY").stream()
                .filter(r -> "IE_SINGULARITY_CONSTRUCTOR".equals(r.recipeType()))
                .toList();
        assertTrue(ironSingRecipes.size() >= 2);
        assertEquals("minecraft:iron_ingot", ironSingRecipes.get(0).grid().get(0).id());
        assertEquals(2000, ironSingRecipes.get(0).grid().get(0).count());
        assertTrue(ironSingRecipes.stream().anyMatch(r -> "minecraft:iron_block".equals(r.grid().get(0).id())));

        var witchCardRec = index.getRecipesFor("IE_MOB_DATA_CARD_WITCH").stream()
                .filter(r -> "IE_MOB_DATA_INFUSER".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("IE_MOB_DATA_CARD_EMPTY", witchCardRec.grid().get(4).id());
        assertTrue(index.getUsesFor("IE_MOB_DATA_CARD_WITCH").stream()
                .anyMatch(r -> "IE_MOB_SIMULATION_CHAMBER".equals(r.recipeType())));

        var quarryCompress = index.getRecipesFor("IE_QUARRY_4_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("IE_QUARRY_4_X32", quarryCompress.grid().get(0).id());
        assertEquals(2, quarryCompress.grid().get(0).count());

        assertTrue(index.getUsesFor("IE_QUARRY_4_X64").stream()
                .anyMatch(r -> "GRIND_STONE".equals(r.recipeType())
                        && "IE_QUARRY_4_X32".equals(r.output().id())
                        && r.output().count() == 2));
    }

    @Test
    void supportsMagicFishingCatchRefineryAndAquariumRecipes() {
        var coalCatch = index.getRecipesFor("MF_FISH_COAL").stream()
                .filter(r -> "MAGIC_FISHING_CATCH".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("MF_MAGIC_ROD", coalCatch.grid().get(4).id());
        assertEquals("MF_PELLET", coalCatch.grid().get(7).id());

        var coalBreed = index.getRecipesFor("MF_FISH_COAL").stream()
                .filter(r -> "MAGIC_AQUARIUM".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("MF_FISH_COAL", coalBreed.grid().get(3).id());
        assertEquals("MF_PELLET", coalBreed.grid().get(4).id());
        assertEquals(16, coalBreed.grid().get(4).count());
        assertEquals("MF_FISH_COAL", coalBreed.grid().get(5).id());

        assertTrue(index.getUsesFor("MF_FISH_COAL").stream()
                .anyMatch(r -> "MAGIC_FISH_REFINERY".equals(r.recipeType())
                        && "minecraft:coal".equals(r.output().id())));

        assertTrue(index.getRecipesFor("REINFORCED_ALLOY_INGOT").stream()
                .anyMatch(r -> "SMELTERY".equals(r.recipeType())));
        assertTrue(index.getRecipesFor("REINFORCED_ALLOY_INGOT").stream()
                .anyMatch(r -> "MAGIC_FISH_REFINERY".equals(r.recipeType())
                        && r.grid().get(0) != null
                        && "MF_FISH_SF_REINFORCED_ALLOY_INGOT".equals(r.grid().get(0).id())));

        assertEquals("Magic Tropical Fish", index.getItem("MF_FISH_TROPICAL_FISH").name());

        var pelletRec = index.getRecipesFor("MF_PELLET").stream().findFirst().orElseThrow();
        assertEquals(8, pelletRec.output().count());
    }

    @Test
    void supportsMyBezoGearAndCompressedItems() {
        for (String gearKey : new String[]{
                "SUPREME_MACE_SUPREME", "SUPREME_TRIDENT_SUPREME",
                "SUPREME_SPEAR_SUPREME", "SUPREME_FISHING_ROD_SUPREME"
        }) {
            assertTrue(index.getRecipesFor(gearKey).stream()
                    .anyMatch(r -> "SUPREME_MULTIBLOCK_GEAR".equals(r.recipeType())),
                    "Expected Gear Fabricator recipe for " + gearKey);
        }

        var gardenX64 = index.getRecipesFor("SUPREME_VIRTUAL_GARDEN_I_X64").stream()
                .filter(r -> "COMPRESSOR".equals(r.recipeType()))
                .findFirst()
                .orElseThrow();
        assertEquals("SUPREME_VIRTUAL_GARDEN_I_X32", gardenX64.grid().get(0).id());
        assertEquals(2, gardenX64.grid().get(0).count());

        assertEquals("SUPREME_VIRTUAL_GARDEN_I_X64",
                index.identifyItemKey("minecraft:stripped_warped_hyphae", "Virtual Garden (64)", List.of(), null));
    }
}
