package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class RecipeDataLoadTest {
    private static final Pattern CJK_PATTERN = Pattern.compile("[\\u4e00-\\u9fff\\u3400-\\u4dbf]");

    @Test
    void loadsAllSlimefunAndSupremeItemsAndRecipesFromClasspath() {
        SlimefunData.Database db = SlimefunData.loadFromClasspath();
        assertEquals(5097, db.items().size(), "Expected 552 core + 667 Supreme + 304 Magic Fishing + 411 IE2 + 315 Networks + 108 SMG + 87 GCE + 80 FoxyMachines + 75 FluffyMachines + 332 DynaTech + 1396 Cultivation + 35 Bump + 223 SlimeTinker + 53 FastMachines + 194 FN Amplifications + 175 SlimeFrame + 23 FlowerPower + 8 ExtraTools + 59 ExtraGear items");
        assertEquals(7997 + 32, db.recipes().size(), "Expected 32 vanilla tools + 855 core + 993 Supreme + 874 Magic Fishing + 888 IE2 + 313 Networks + 128 SMG + 332 GCE + 91 FoxyMachines + 128 FluffyMachines + 594 DynaTech + 1658 Cultivation + 37 Bump + 346 SlimeTinker + 53 FastMachines + 279 FN Amplifications + 272 SlimeFrame + 23 FlowerPower + 74 ExtraTools + 59 ExtraGear recipes");
        assertEquals(155, db.groups().size(), "Expected 25 core + 11 Supreme + 6 Magic Fishing + 14 IE2 + 13 Networks + 2 SMG + 3 GCE + 7 FoxyMachines + 10 FluffyMachines + 8 DynaTech + 10 Cultivation + 6 Bump + 8 SlimeTinker + 3 FastMachines + 15 FN Amplifications + 11 SlimeFrame + 1 FlowerPower + 1 ExtraTools + 1 ExtraGear groups");
        assertEquals(184 + 1, db.recipeTypes().size(), "Expected 1 crafting table + 52 core + 16 Supreme + 3 Magic Fishing + 20 IE2 + 3 Networks + 1 SMG + 3 GCE + 5 FoxyMachines + 3 FluffyMachines + 13 DynaTech + 20 Cultivation + 1 Bump + 7 SlimeTinker + 13 FN Amplifications + 16 SlimeFrame + 1 FlowerPower + 7 ExtraTools recipe types");
        assertEquals(19, db.addons().size(), "Expected Slimefun4 + Supreme + Magic Fishing + InfinityExpansion 2 + Networks Expansion + SMG + GCE + FoxyMachines + FluffyMachines + DynaTech + Cultivation + Bump + SlimeTinker + FastMachines + FN Amplifications + SlimeFrame + Flower Power + Extra Tools + ExtraGear addons");
        assertEquals("Supreme 2.0 (MyBezo)", db.addonById().get("supreme").name());
        assertEquals("Magic Fishing", db.addonById().get("magic_fishing").name());
        assertEquals("InfinityExpansion 2", db.addonById().get("infinity_expansion2").name());
        assertEquals("Networks Expansion", db.addonById().get("networks_expansion").name());
        assertEquals("Simple Material Generators", db.addonById().get("smg").name());
        assertEquals("Genetic Chickengineering", db.addonById().get("gce").name());
        assertEquals("FoxyMachines", db.addonById().get("foxy_machines").name());
        assertEquals("FluffyMachines", db.addonById().get("fluffy_machines").name());
        assertEquals("DynaTech", db.addonById().get("dynatech").name());
        assertEquals("Cultivation", db.addonById().get("cultivation").name());
        assertEquals("Bump", db.addonById().get("bump").name());
        assertEquals("SlimeTinker", db.addonById().get("slimetinker").name());
        assertEquals("FastMachines", db.addonById().get("fast_machines").name());
        assertEquals("FN Amplifications", db.addonById().get("fn_amplifications").name());
        assertEquals("SlimeFrame", db.addonById().get("slimeframe").name());
        assertEquals("Flower Power", db.addonById().get("flowerpower").name());
        assertEquals("Extra Tools", db.addonById().get("extratools").name());
        assertEquals("ExtraGear", db.addonById().get("extragear").name());

        long sfCount = db.items().values().stream().filter(i -> "slimefun".equals(i.addon())).count();
        long supCount = db.items().values().stream().filter(i -> "supreme".equals(i.addon())).count();
        long mfCount = db.items().values().stream().filter(i -> "magic_fishing".equals(i.addon())).count();
        long ieCount = db.items().values().stream().filter(i -> "infinity_expansion2".equals(i.addon())).count();
        long ntwCount = db.items().values().stream().filter(i -> "networks_expansion".equals(i.addon())).count();
        long smgCount = db.items().values().stream().filter(i -> "smg".equals(i.addon())).count();
        long gceCount = db.items().values().stream().filter(i -> "gce".equals(i.addon())).count();
        long foxyCount = db.items().values().stream().filter(i -> "foxy_machines".equals(i.addon())).count();
        long fluffyCount = db.items().values().stream().filter(i -> "fluffy_machines".equals(i.addon())).count();
        long dynaCount = db.items().values().stream().filter(i -> "dynatech".equals(i.addon())).count();
        long cltCount = db.items().values().stream().filter(i -> "cultivation".equals(i.addon())).count();
        long bumpCount = db.items().values().stream().filter(i -> "bump".equals(i.addon())).count();
        long stCount = db.items().values().stream().filter(i -> "slimetinker".equals(i.addon())).count();
        long fmCount = db.items().values().stream().filter(i -> "fast_machines".equals(i.addon())).count();
        long fnCount = db.items().values().stream().filter(i -> "fn_amplifications".equals(i.addon())).count();
        long sfmCount = db.items().values().stream().filter(i -> "slimeframe".equals(i.addon())).count();
        long fpCount = db.items().values().stream().filter(i -> "flowerpower".equals(i.addon())).count();
        long etCount = db.items().values().stream().filter(i -> "extratools".equals(i.addon())).count();
        long egCount = db.items().values().stream().filter(i -> "extragear".equals(i.addon())).count();
        assertEquals(552, sfCount);
        assertEquals(667, supCount);
        assertEquals(304, mfCount);
        assertEquals(411, ieCount);
        assertEquals(315, ntwCount);
        // [resep-guide] resep yang dibaca dari Guide server lewat tombol Export
        for (String key : java.util.List.of("NTW_EXPANSION_MACHINE_ASSEMBLY_DRIVE", "NTW_EXPANSION_MACHINE_CARD",
                "NTW_EXPANSION_MACHINE_CARD_WORKSHOP")) {
            var r = db.recipes().stream().filter(x -> x.output() != null && key.equals(x.output().id())).toList();
            assertEquals(1, r.size(), key);
            assertEquals("NTW_EXPANSION_WORKBENCH", r.getFirst().recipeType());
            assertEquals(9, r.getFirst().grid().stream().filter(java.util.Objects::nonNull).count());
        }
        assertEquals(108, smgCount);
        assertEquals(87, gceCount);
        assertEquals(80, foxyCount);
        assertEquals(75, fluffyCount);
        assertEquals(332, dynaCount);
        assertEquals(1396, cltCount);
        assertEquals(35, bumpCount);
        assertEquals(223, stCount);
        assertEquals(53, fmCount);
        assertEquals(194, fnCount);
        assertEquals(175, sfmCount);
        assertEquals(23, fpCount);
        assertEquals(8, etCount);
        assertEquals(59, egCount);

        long withWhen = db.items().values().stream().filter(i -> i.whenComponent() != null).count();
        assertEquals(846, withWhen, "Expected 846 items with exact To Infinity custom_name JSON");

        for (var it : db.items().values()) {
            assertFalse(CJK_PATTERN.matcher(it.name()).find(), "CJK in item name: " + it.key());
            for (var lore : it.lore()) {
                assertFalse(CJK_PATTERN.matcher(lore.text()).find(), "CJK in item lore: " + it.key());
            }
        }
        int sixBySixCount = 0;
        for (var r : db.recipes()) {
            assertTrue(r.grid().size() == 9 || r.grid().size() == 36,
                    "Grid must have 9 or 36 slots for " + r.id());
            if (r.grid().size() == 36) {
                sixBySixCount++;
            }
            assertNotNull(r.output(), "Output missing for " + r.id());
            assertTrue(r.output().count() >= 1, "Invalid output count for " + r.id());
            if (r.metaNote() != null) {
                assertFalse(CJK_PATTERN.matcher(r.metaNote()).find(), "CJK in meta_note: " + r.id());
            }
        }
        assertEquals(38, sixBySixCount, "Expected 38 6x6 Infinity Workbench recipes");
        for (var rt : db.recipeTypes().values()) {
            if (rt.icon() != null && "sf".equals(rt.icon().kind())) {
                assertTrue(db.items().containsKey(rt.icon().id()),
                        "Missing RecipeType icon SF item " + rt.icon().id() + " for " + rt.key());
            }
        }
        assertTrue(db.items().containsKey("CRAFTER_SMART_PORT"), "GuguProject item CRAFTER_SMART_PORT must exist");
        for (String supKey : new String[]{
                "SUPREME_CORE_STONE", "SUPREME_SUPREME", "SUPREME_PICKAXE_THORNIUM",
                "SUPREME_SIMPLE_BEE_0", "SUPREME_CARD_STONE", "SUPREME_MULTIBLOCK_CORE",
                "SUPREME_SUPREME_CAPACITOR",
                "SUPREME_TITANIUM_SPEAR", "SUPREME_SPEAR_SUPREME", "SUPREME_MACE_SUPREME",
                "SUPREME_TRIDENT_SUPREME", "SUPREME_FISHING_ROD_SUPREME",
                "SUPREME_VIRTUAL_GARDEN_III_X64", "SUPREME_SUPREME_GENERATOR_X64",
                "SUPREME_THORNIUM_CAPACITOR_X16", "MOB_TECH_COLLECTOR_MACHINE_X64",
                "MF_PELLET", "MF_AQUA_CORE", "MF_MAGIC_ROD",
                "MF_FISH_REFINERY_1", "MF_FISH_REFINERY_3", "MF_FISH_REFINERY_3_X64",
                "MF_MAGIC_AQUARIUM", "MF_FISH_COAL", "MF_FISH_NETHERITE",
                "MF_FISH_TROPICAL_FISH", "MF_FISH_SF_REINFORCED_ALLOY_INGOT", "MF_FISH_SF_OIL_BUCKET",
                "IE_IRON_SINGULARITY", "IE_INFINITY_INGOT", "IE_INFINITY_PICKAXE",
                "IE_VOID_ENCHANTER", "IE_VOID_DISENCHANTER", "IE_QUARRY_4_X64",
                "IE_INFINITY_CAPACITOR_X16", "IE_INFINITY_SINGULARITY_REACTOR_X32",
                "IE_OSCILLATOR_DIAMOND", "IE_MOB_DATA_CARD_ENDER_DRAGON",
                "IE_STORAGE_UNIT_1", "IE_URANIUM_INGOT_EXTRACTOR_PLUS_X64",
                "NTW_CONTROLLER", "NTW_QUANTUM_STORAGE_14", "NTW_EXPANSION_WORKBENCH",
                "NTW_EXPANSION_CARGO_STORAGE_UNIT_13", "NTW_EXPANSION_CARGO_STORAGE_UNIT_13_MODEL",
                "NTW_EXPANSION_CELL_1", "NTW_EXPANSION_CELL_15", "NTW_EXPANSION_CELL_INFINITY",
                "NTW_EXPANSION_ADVANCED_AUTO_CRAFTING", "NTW_EXPANSION_RUNE_COLLECT",
                "SMG_GENERATOR_COBBLESTONE", "SMG_GENERATOR_OBSIDIAN_BROKEN",
                "SMG_GENERATOR_BLUE_ICE", "SMG_GENERATOR_END_STONE",
                "SMG_GENERATOR_COBBLESTONE_X64", "SMG_GENERATOR_REDSTONE_X32",
                "GCE_POCKET_CHICKEN", "GCE_CHICKEN_NET", "GCE_WATER_EGG", "GCE_LAVA_EGG",
                "GCE_GENETIC_SEQUENCER", "GCE_EXCITATION_CHAMBER", "GCE_EXCITATION_CHAMBER_2",
                "GCE_EXCITATION_CHAMBER_3", "GCE_EXCITATION_CHAMBER_3_X64", "GCE_PRIVATE_COOP",
                "GCE_RESTORATION_CHAMBER", "GCE_GROWTH_CHAMBER", "GCE_FEATHER_CHICKEN_ICON",
                "GCE_IRON_DUST_CHICKEN_ICON", "GCE_WATER_CHICKEN_ICON", "GCE_NETHERITE_CHICKEN_ICON",
                "ELECTRIC_GOLD_REFINERY", "ELECTRIC_GOLD_REFINERY_X64", "IMPROVEMENT_FORGE",
                "IMPROVEMENT_CORE", "POTION_MIXER", "ELUCIDATOR", "ACRI_ARCUM",
                "UNBREAKABLE_RUNE", "HELMET_FRAME", "AQUATIC_HELMET", "PIXIE_QUEEN_SPAWN_EGG",
                "PIXIE_QUEEN_HEART", "HEADLESS_HORSEMAN_SPAWN_EGG", "VILE_PUMPKIN",
                "FILL_WAND", "SPONGE_WAND", "CHUNK_LOADER", "FORCEFIELD_DOME",
                "MINI_FLUFFY_BARREL", "SMALL_FLUFFY_BARREL", "BOTTOMLESS_FLUFFY_BARREL",
                "CARBONADO_PORTABLE_CHARGER", "ANCIENT_BOOK", "HELICOPTER_HAT",
                "FIREPROOF_RUNE", "FOUNDRY", "SUPERHEATED_FURNACE",
                "CRANK_GENERATOR", "EXP_DISPENSER", "SMART_FACTORY",
                "SMART_FACTORY_X64", "AUTO_ENHANCED_CRAFTING_TABLE_X64",
                "ELECTRIC_DUST_FABRICATOR", "ELECTRIC_DUST_RECYCLER",
                "ALTERNATE_ELEVATOR_PLATE", "CARBONADO_FLUFFY_WRENCH",
                "CARGO_MANIPULATOR", "PAXEL",
                "DYNATECH_ANCIENT_MACHINE_CORE", "DYNATECH_STAINLESS_STEEL_INGOT",
                "DYNATECH_VEX_GEM", "DYNATECH_GHOSTLY_ESSENCE", "STARDUST_METEOR",
                "DYNATECH_STAR_DUST", "DYNATECH_TESSERACTING_OBJECT", "DYNATECH_TESSERACT",
                "DYNATECH_PICNIC_BASKET", "DYNATECH_MATERIAL_HIVE", "DYNATECH_ORECHID",
                "DYNATECH_GROWTH_CHAMBER", "DYNATECH_GROWTH_CHAMBER_MARK_2_X64",
                "DYNATECH_END_GROWTH_CHAMBER_MARK_2_X64", "DYNATECH_IRONMINERALIZED_APIARY",
                "DYNATECH_GOLD_24KMINERALIZED_APIARY",
                "DYNATECH_REINFORCED_ALLOYMINERALIZED_APIARY_X64",
                "DYNATECH_AMETHYST_SHARDMINERALIZED_APIARY_X64",
                "IE_MOB_DATA_CARD_VEX", "DYNATECH_WITHER_SKELETON_GOLEM", "DYNATECH_LAVA_BOTTLE",
                "CLT_PLANT_DARKNESS", "CLT_PLANT_DIAMOND", "CLT_PLANT_ENDER_DRAGON",
                "CLT_BUSH_TOMATO", "CLT_TREE_BANANA", "CLT_BANANA",
                "CLT_CHOPPED_TOMATO", "CLT_GROUND_PORKCHOP", "CLT_BLENDED_COCOA_BEANS",
                "CLT_SLICED_PEPPERONI", "CLT_PIZZA_PEPPERONI", "CLT_MEATLOAF",
                "CLT_CROP_STICKS", "CLT_PLANT_ANALYSER", "CLT_RECORD_OF_BOTANIST",
                "CLT_RECIPE_UNLOCK", "CLT_GARDEN_CLOCHE", "CLT_GARDEN_CLOCHE_X64",
                "CLT_PROPAGATION", "CLT_GENETIC_RECOMBINATOR", "CLT_ANDROID_FINISHING",
                "SUN_ENERGY", "MECHA_GEAR", "OLD_COIN", "MAKE", "OLD_CPU", "CPU",
                "SOUL_PAPER", "UPDATE_POWER", "COMPRESSED_RANDOM_EQUIPMENT",
                "GETGOLD_SPADE", "QUALITY_IDENTIFIER", "APPRAISAL", "ATTRIBUTE_GRINDSTONE",
                "RANDOM_HELMET", "RANDOM_HORSE_ARMOR", "RANDOM_SWORD",
                "SKY_SWORD", "DEVIL_SWORD", "SKY_DEVIL_SWORD",
                "TINKERS_SMELTERY_CORE", "TINKERS_WORKBENCH", "TINKERS_TABLE",
                "TINKERS_ARMOUR_TABLE", "TINKERS_MOD_STATION", "MOD_PLATE",
                "CAST_PICKAXEHEAD", "DIE_PICKAXE_HEAD",
                "REINFORCED_ALLOY_LIQUID", "REINFORCED_ALLOY_ALLOY", "BOOMERITE_ALLOY",
                "STAINLESS_STEEL_ALLOY", "ULTIMANINIUM_ALLOY",
                "PART_PICKAXE_HEAD_DUMMY", "TOOL_PICKAXE_DUMMY", "MOD_REDSTONE_DUMMY",
                "FM_FAST_CORE", "FM_ETERNAL_FIRE", "FM_STACKED_ANCIENT_PEDESTAL",
                "FM_FAST_ENHANCED_CRAFTING_TABLE", "FM_FAST_ENHANCED_CRAFTING_TABLE_BEDROCK",
                "FM_FAST_ANCIENT_ALTAR", "FM_FAST_INFINITY_WORKBENCH_2",
                "FM_FAST_QUANTUM_WORKBENCH", "FM_FAST_CORE_FABRICATOR", "FM_FAST_SLIMEFRAME_FOUNDRY",
                "FN_ASSEMBLY_STATION", "FN_MAGIC_ALTAR", "FN_GEM_ALTAR", "FN_SCRAP_RECYCLER",
                "FN_POWER_XPANSION_POWER_R1", "FN_POWER_XPANSION_POWER_R12", "FN_FAL_GENERATOR_TIER1",
                "FMG_GENERATOR_CLAY", "FMG_GENERATOR_AMETHYST", "FN_MAT_GEN_UPGRADES_REPAIR_ITEM",
                "FN_FAL_COMPRESSOR_1", "FN_FAL_COMPRESSOR_3", "FN_FAL_DOWNGRADER", "FN_BLOCK_BREAKER_I",
                "FN_MACHINERY_BASIC_MACHINE_BLOCK", "FN_MAGICAL_ITEMS_UNBIND_RUNE", "FN_METAL_SCRAPS",
                "FN_MYSTERY_STICK_1", "FN_GEAR_CHESTPLATE", "FN_STAFF_AIR_STRIDER",
                "FN_UPGRADED_SPECTRAL_QUIVER", "FN_HOE_5X5_AUTO_PLANT",
                "FN_GEM_ARMOR_IMPAIR", "FN_GEM_FLAWLESS_UNBIND",
                "WF_FOUNDRY", "WF_LITH_A1", "WF_AXI_T1", "WF_PYROL", "WF_PYROTIC_ALLOY",
                "WF_PYROTIC_ALLOY_PLATE", "WF_CONDENSED_PLATE", "WF_CRYOTIC", "WF_COOLANT_CANISTER",
                "WF_OROKIN_CELL", "WF_NOSAM_PICK", "WF_PRIME_NOSAM_PICK", "WF_PRIME_NOSAM_PICK_NNC",
                "WF_CRYO_HELMET", "WF_ARTIFICIAL_MANGROVE", "WF_ASTRAL_PRIME_GEN",
                "WF_ASTRAL_PRIME_GEN_CORE", "WF_CHUNK_EATER_3_CORE",
                "MAGIC_BASIN", "EXPERIENCE_CAULDRON", "MAGICAL_WAND", "MAGIC_CREAM",
                "OVERGROWTH_SEED", "GLISTENING_POPPY", "GLISTENING_ALLIUM",
                "RED_CRYSTAL", "PURPLE_CRYSTAL", "MOVEMENT_SPEED_CHARM",
                "ATTACK_SPEED_CHARM", "FLY_SPEED_CHARM", "DAMAGE_CHARM",
                "HEALTH_CHARM", "KNOCKBACK_RESISTANCE_CHARM", "EXPERIENCE_TOME",
                "INFINITY_APPLE", "INFINITY_BANDAGE", "RECALL_CHARM",
                "HAMMER", "GOLD_TRANSMUTER", "ELECTRIC_COMPOSTER", "ELECTRIC_COMPOSTER_2",
                "COBBLESTONE_GENERATOR", "VAPORIZER", "CONCRETE_FACTORY", "PULVERIZER",
                "COPPER_SWORD", "COPPER_HELMET", "STEEL_SWORD", "STEEL_CHESTPLATE",
                "DAMASCUS_STEEL_SWORD", "REINFORCED_SWORD", "GILDED_IRON_SWORD",
                "COBALT_SWORD", "COBALT_BOOTS"
        }) {
            assertTrue(db.items().containsKey(supKey), "Missing addon item: " + supKey);
        }
        for (String absentKey : new String[]{
                "SUPREME_CHECK_INVENTORY", "SUPREME_THORNIUM_CAPACITOR_X32", "SUPREME_SUPREME_CAPACITOR_X8",
                "IE_INFINITY_CAPACITOR_X32", "IE_INFINITY_SINGULARITY_REACTOR_X64",
                "IE_OSCILLATOR", "IE_MOB_DATA_CARD",
                "NTW_DEBUG_STICK", "NTW_EXPANSION_PLACEHOLDER_ITEM",
                "NTW_EXPANSION_ANNOUNCE_1", "NTW_EXPANSION_AUTHOR_MYBEZO",
                "DYNATECH_AUTO_KITCHEN",
                "CLT_HARVESTING_TOOL_SIMPLE", "CLT_TRIMMING_TOOL_SIMPLE", "CLT_OIL", "CLT_LEAVES_TREE_BANANA",
                "APPRAISAL_PAPER_ARMOR", "APPRAISAL_PAPER_DAMAGE", "APPRAISAL_PAPER_HORSE_ARMOR",
                "INGOT_CAST_REINFORCED_DRACONIUM", "NUGGET_CAST_REINFORCED_DRACONIUM", "BLOCK_CAST_REINFORCED_DRACONIUM",
                "FM_FAST_INFINITY_WORKBENCH", "FM_FAST_MOB_DATA_INFUSER",
                "FM_FAST_INFINITY_WORKBENCH_BEDROCK", "FM_FAST_MOB_DATA_INFUSER_BEDROCK",
                "WF_CHUNK_EATER", "WF_CHUNK_EATER_2", "WF_CHUNK_EATER_3"
        }) {
            assertFalse(db.items().containsKey(absentKey), "Item should be absent in MyBezo fork: " + absentKey);
        }
    }

    @Test
    void modelIdsPointToKnownItemsAndAreExactAsFloat() {
        var ids = id.arunika.sfrecipes.data.SlimefunData.loadModelIds();
        var items = id.arunika.sfrecipes.data.SlimefunData.loadFromClasspath().items();
        assertTrue(ids.size() > 1200, "model ids: " + ids.size());
        assertEquals(2200096, ids.get("IRON_DUST"));
        ids.forEach((key, n) -> {
            assertTrue(items.containsKey(key), key);
            assertEquals(n.intValue(), (int) n.floatValue(), key);
        });
        assertEquals(ids.size(), new java.util.HashSet<>(ids.values()).size(), "one item per number");
    }
}
